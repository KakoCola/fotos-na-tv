package io.github.kakocola.fotosnatv.celular.rede

import android.content.Context
import android.net.ConnectivityManager
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import io.github.kakocola.fotosnatv.comum.Codec
import io.github.kakocola.fotosnatv.comum.Mensagem
import io.github.kakocola.fotosnatv.comum.Protocolo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.DataInputStream
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.atomic.AtomicReference

/**
 * Acha as TVs com o app aberto na mesma rede Wi-Fi.
 *
 * 1. Automático: NSD (mDNS), o mesmo tipo de anúncio que impressoras usam.
 * 2. Plano B: o usuário digita o código de 4 dígitos que aparece na TV e o
 *    celular pergunta a cada endereço da rede local (só leva alguns segundos).
 */
class DescobertaTv(contexto: Context) {

    private val app = contexto.applicationContext
    private val nsd = app.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val _tvs = MutableStateFlow<List<Alvo>>(emptyList())
    val tvs: StateFlow<List<Alvo>> = _tvs

    private var ouvinte: NsdManager.DiscoveryListener? = null
    private var multicast: WifiManager.MulticastLock? = null
    private val filaResolver = ArrayDeque<NsdServiceInfo>()
    private var resolvendo = false

    fun iniciar() {
        if (ouvinte != null) return
        try {
            val wifi = app.getSystemService(Context.WIFI_SERVICE) as WifiManager
            multicast = wifi.createMulticastLock("fotosnatv-busca").apply {
                setReferenceCounted(false)
                acquire()
            }
        } catch (_: Exception) {
        }
        val novo = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(tipo: String) {}
            override fun onDiscoveryStopped(tipo: String) {}
            override fun onStartDiscoveryFailed(tipo: String, erro: Int) {}
            override fun onStopDiscoveryFailed(tipo: String, erro: Int) {}

            override fun onServiceFound(info: NsdServiceInfo) {
                synchronized(filaResolver) { filaResolver.addLast(info) }
                resolverProximo()
            }

            override fun onServiceLost(info: NsdServiceInfo) {
                _tvs.value = _tvs.value.filterNot { it.nome == info.serviceName }
            }
        }
        try {
            nsd.discoverServices(Protocolo.TIPO_SERVICO, NsdManager.PROTOCOL_DNS_SD, novo)
            ouvinte = novo
        } catch (_: Exception) {
        }
    }

    /** O Android antigo só resolve um serviço por vez; por isso a fila. */
    @Suppress("DEPRECATION")
    private fun resolverProximo() {
        val proximo = synchronized(filaResolver) {
            if (resolvendo) return
            val p = filaResolver.removeFirstOrNull() ?: return
            resolvendo = true
            p
        }
        try {
            nsd.resolveService(proximo, object : NsdManager.ResolveListener {
                override fun onResolveFailed(info: NsdServiceInfo, erro: Int) = terminou()

                override fun onServiceResolved(info: NsdServiceInfo) {
                    val host = info.host?.hostAddress
                    if (host != null) {
                        val alvo = Alvo(host, info.port, info.serviceName)
                        _tvs.value = (_tvs.value.filterNot { it.nome == alvo.nome || it.host == alvo.host } + alvo)
                            .sortedBy { it.nome }
                    }
                    terminou()
                }

                private fun terminou() {
                    synchronized(filaResolver) { resolvendo = false }
                    resolverProximo()
                }
            })
        } catch (_: Exception) {
            synchronized(filaResolver) { resolvendo = false }
        }
    }

    fun parar() {
        ouvinte?.let {
            try {
                nsd.stopServiceDiscovery(it)
            } catch (_: Exception) {
            }
        }
        ouvinte = null
        try {
            multicast?.release()
        } catch (_: Exception) {
        }
        multicast = null
    }

    /**
     * Procura a TV pelo código mostrado na tela dela. Também aceita o endereço
     * (por exemplo 192.168.0.15), que a TV mostra embaixo do código.
     */
    suspend fun buscarPorCodigo(texto: String): Alvo? = withContext(Dispatchers.IO) {
        val digitado = texto.trim()
        if (digitado.count { it == '.' } == 3) {
            return@withContext perguntar(digitado, null, 3000)
        }
        val base = prefixoDaRede() ?: return@withContext null
        val achado = AtomicReference<Alvo?>(null)
        val limite = Semaphore(48)
        coroutineScope {
            (1..254).map { n ->
                async {
                    if (achado.get() != null) return@async
                    limite.withPermit {
                        if (achado.get() == null) {
                            perguntar("$base.$n", digitado, 600)?.let { achado.compareAndSet(null, it) }
                        }
                    }
                }
            }.awaitAll()
        }
        achado.get()
    }

    /** Conecta rapidinho, lê nome e código da TV e fecha. */
    private fun perguntar(host: String, codigo: String?, tempo: Int): Alvo? {
        return try {
            Socket().use { s ->
                s.connect(InetSocketAddress(host, Protocolo.PORTA), tempo)
                s.soTimeout = 1500
                val info = Codec.ler(DataInputStream(s.getInputStream())) as? Mensagem.Info ?: return null
                if (codigo == null || info.codigo == codigo) Alvo(host, Protocolo.PORTA, info.nome) else null
            }
        } catch (_: Exception) {
            null
        }
    }

    /** "192.168.0" a partir do endereço do celular no Wi-Fi. */
    private fun prefixoDaRede(): String? {
        val cm = app.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val rede = cm.activeNetwork ?: return null
        val enderecos = cm.getLinkProperties(rede)?.linkAddresses ?: return null
        val ipv4 = enderecos.map { it.address }.firstOrNull { it is Inet4Address && !it.isLoopbackAddress }
            ?: return null
        return ipv4.hostAddress?.substringBeforeLast('.')
    }
}
