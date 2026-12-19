package io.github.kakocola.fotosnatv.celular

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import io.github.kakocola.fotosnatv.celular.dados.Detalhes
import io.github.kakocola.fotosnatv.celular.dados.Foto
import io.github.kakocola.fotosnatv.celular.dados.LeitorMetadados
import io.github.kakocola.fotosnatv.celular.dados.Pasta
import io.github.kakocola.fotosnatv.celular.dados.RepositorioMidia
import io.github.kakocola.fotosnatv.celular.rede.Alvo
import io.github.kakocola.fotosnatv.celular.rede.ConexaoTv
import io.github.kakocola.fotosnatv.celular.rede.DescobertaTv
import io.github.kakocola.fotosnatv.celular.rede.EstadoTv
import io.github.kakocola.fotosnatv.celular.rede.PreparadorImagem
import io.github.kakocola.fotosnatv.comum.Mensagem
import io.github.kakocola.fotosnatv.comum.Protocolo
import io.github.kakocola.fotosnatv.comum.Tecla
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

data class Estado(
    val temPermissao: Boolean = false,
    val acessoParcial: Boolean = false,
    val carregando: Boolean = false,
    val pastas: List<Pasta> = emptyList(),
    val pasta: Pasta? = null,
    val fotos: List<Foto> = emptyList(),
    val indice: Int = 0,
    val tocando: Boolean = false,
    val intervaloSeg: Int = 5,
    val detalhes: Detalhes? = null,
    val tv: EstadoTv = EstadoTv.Desconectada,
) {
    val fotoAtual: Foto? get() = fotos.getOrNull(indice)
}

/**
 * O "cérebro" do app do celular: guarda a pasta, a foto atual, a
 * apresentação automática e a conversa com a TV. Vive enquanto o app
 * estiver aberto (e o serviço de transmissão mantém o app vivo com a
 * tela do celular apagada).
 */
class Controlador(private val contexto: Context) {

    companion object {
        val INTERVALOS = listOf(3, 5, 10, 15)
    }

    private val escopo = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val prefs = contexto.getSharedPreferences("app", Context.MODE_PRIVATE)
    private val repositorio = RepositorioMidia(contexto)
    private val leitor = LeitorMetadados(contexto)
    val descoberta = DescobertaTv(contexto)

    private val _estado = MutableStateFlow(Estado(intervaloSeg = prefs.getInt("intervalo", 5)))
    val estado: StateFlow<Estado> = _estado

    private val conexao = ConexaoTv(
        escopo = escopo,
        nomeCelular = nomeDoCelular(),
        aoReceber = { m -> escopo.launch { receberDaTv(m) } },
        aoMudar = { e -> escopo.launch { mudouTv(e) } },
    )

    private var tarefaApresentacao: Job? = null
    private var tarefaDetalhes: Job? = null
    private var tarefaEnvio: Job? = null

    /** Ids que a TV provavelmente ainda tem na memória (ela guarda 4). */
    private val naTv = LinkedHashSet<Long>()

    /** JPEGs já preparados, para não refazer o trabalho ao ir e voltar. */
    private val jpegs = object : LinkedHashMap<Long, ByteArray>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, ByteArray>?) = size > 6
    }

    private var wakeLock: PowerManager.WakeLock? = null

    // ------------------------------------------------------------------ fotos

    fun permissaoMudou(temAcesso: Boolean, parcial: Boolean) {
        val antes = _estado.value
        _estado.update { it.copy(temPermissao = temAcesso, acessoParcial = parcial) }
        if (temAcesso && (!antes.temPermissao || antes.acessoParcial != parcial || antes.pastas.isEmpty())) {
            carregarPastas()
        }
    }

    fun carregarPastas() {
        escopo.launch {
            _estado.update { it.copy(carregando = true) }
            val pastas = withContext(Dispatchers.IO) {
                runCatching { repositorio.listarPastas() }.getOrDefault(emptyList())
            }
            _estado.update { it.copy(pastas = pastas, carregando = false) }
            val atual = _estado.value.pasta
            val escolhida = pastas.firstOrNull { it.id == atual?.id }
                ?: pastas.firstOrNull { it.id == prefs.getString("pasta", null) }
                ?: pastas.firstOrNull { it.nome.equals("Camera", true) || it.nome.equals("Câmera", true) }
                ?: pastas.firstOrNull()
            if (escolhida != null && escolhida.id != atual?.id) escolherPasta(escolhida)
            if (escolhida != null && escolhida.id == atual?.id) {
                // Atualiza contagens sem perder a posição.
                _estado.update { it.copy(pasta = escolhida) }
            }
        }
    }

    fun escolherPasta(pasta: Pasta) {
        prefs.edit().putString("pasta", pasta.id).apply()
        escopo.launch {
            pararApresentacaoInterna()
            val fotos = withContext(Dispatchers.IO) {
                runCatching { repositorio.listarFotos(pasta.id) }.getOrDefault(emptyList())
            }
            jpegs.clear()
            _estado.update { it.copy(pasta = pasta, fotos = fotos, indice = 0, detalhes = null) }
            aoMudarFoto()
        }
    }

    fun irPara(indice: Int) {
        val e = _estado.value
        if (e.fotos.isEmpty()) return
        val novo = indice.coerceIn(0, e.fotos.lastIndex)
        if (novo == e.indice && e.detalhes?.fotoId == e.fotoAtual?.id) return
        _estado.update { it.copy(indice = novo) }
        aoMudarFoto()
        if (_estado.value.tocando) reiniciarCronometro()
    }

    fun proxima() {
        val e = _estado.value
        if (e.fotos.isEmpty()) return
        irPara(if (e.indice >= e.fotos.lastIndex) 0 else e.indice + 1)
    }

    fun anterior() {
        val e = _estado.value
        if (e.fotos.isEmpty()) return
        irPara(if (e.indice <= 0) e.fotos.lastIndex else e.indice - 1)
    }

    // ------------------------------------------------------------------ apresentação

    fun playPause() {
        if (_estado.value.tocando) {
            pararApresentacaoInterna()
        } else {
            if (_estado.value.fotos.isEmpty()) return
            _estado.update { it.copy(tocando = true) }
            reiniciarCronometro()
            // Se a TV estava em espera (depois do Stop), mostra a foto atual de novo.
            enviarParaTv()
            atualizarTravas()
        }
    }

    /** Stop: para, volta para a primeira foto e deixa a TV em espera. */
    fun parar() {
        pararApresentacaoInterna()
        val e = _estado.value
        if (e.fotos.isNotEmpty()) {
            _estado.update { it.copy(indice = 0) }
            atualizarDetalhes()
        }
        tarefaEnvio?.cancel()
        naTv.clear()
        escopo.launch { conexao.enviar(Mensagem.Espera) }
    }

    fun trocarIntervalo() {
        val atual = _estado.value.intervaloSeg
        val i = INTERVALOS.indexOf(atual)
        val novo = INTERVALOS[(i + 1) % INTERVALOS.size]
        prefs.edit().putInt("intervalo", novo).apply()
        _estado.update { it.copy(intervaloSeg = novo) }
        if (_estado.value.tocando) reiniciarCronometro()
    }

    private fun pararApresentacaoInterna() {
        tarefaApresentacao?.cancel()
        tarefaApresentacao = null
        _estado.update { it.copy(tocando = false) }
        atualizarTravas()
    }

    private fun reiniciarCronometro() {
        tarefaApresentacao?.cancel()
        tarefaApresentacao = escopo.launch {
            while (true) {
                delay(_estado.value.intervaloSeg * 1000L)
                proxima()
            }
        }
    }

    // ------------------------------------------------------------------ foto atual -> painel e TV

    private fun aoMudarFoto() {
        atualizarDetalhes()
        enviarParaTv()
    }

    private fun atualizarDetalhes() {
        val foto = _estado.value.fotoAtual ?: run {
            _estado.update { it.copy(detalhes = null) }
            return
        }
        tarefaDetalhes?.cancel()
        tarefaDetalhes = escopo.launch {
            val d = withContext(Dispatchers.IO) { leitor.ler(foto) }
            if (_estado.value.fotoAtual?.id == foto.id) _estado.update { it.copy(detalhes = d) }
        }
    }

    private fun enviarParaTv() {
        val tv = _estado.value.tv as? EstadoTv.Conectada ?: return
        val e = _estado.value
        val foto = e.fotoAtual ?: return
        tarefaEnvio?.cancel()
        tarefaEnvio = escopo.launch {
            val largura = minOf(tv.largura, Protocolo.LARGURA_MAX)
            val altura = minOf(tv.altura, Protocolo.ALTURA_MAX)
            val legenda = async(Dispatchers.IO) {
                withTimeoutOrNull(1500) { leitor.ler(foto).legendaTv } ?: ""
            }
            if (!enviarImagem(foto, largura, altura)) return@launch
            conexao.enviar(Mensagem.Mostrar(foto.id, legenda.await()))
            // Pré-carrega a próxima e a anterior para a troca ser instantânea.
            val vizinhas = listOfNotNull(
                e.fotos.getOrNull(if (e.indice >= e.fotos.lastIndex) 0 else e.indice + 1),
                e.fotos.getOrNull(if (e.indice <= 0) e.fotos.lastIndex else e.indice - 1),
            ).distinctBy { it.id }.filter { it.id != foto.id }
            for (v in vizinhas) enviarImagem(v, largura, altura)
        }
    }

    private suspend fun enviarImagem(foto: Foto, largura: Int, altura: Int, forcar: Boolean = false): Boolean {
        if (!forcar && foto.id in naTv) {
            // Marca como usada recentemente.
            naTv.remove(foto.id)
            naTv.add(foto.id)
            return true
        }
        val bytes = jpegs[foto.id] ?: withContext(Dispatchers.Default) {
            runCatching { PreparadorImagem.jpegParaTv(contexto, foto.uri, largura, altura) }.getOrNull()
        }?.also { jpegs[foto.id] = it } ?: return false
        val ok = conexao.enviar(Mensagem.Imagem(foto.id, bytes))
        if (ok) {
            naTv.remove(foto.id)
            naTv.add(foto.id)
            while (naTv.size > 3) naTv.remove(naTv.first())
        }
        return ok
    }

    private fun receberDaTv(m: Mensagem) {
        when (m) {
            is Mensagem.Comando -> when (m.tecla) {
                Tecla.ANTERIOR -> anterior()
                Tecla.PROXIMA -> proxima()
                Tecla.PLAY_PAUSE -> playPause()
                Tecla.STOP -> parar()
            }
            is Mensagem.Precisa -> {
                val tv = _estado.value.tv as? EstadoTv.Conectada ?: return
                val foto = _estado.value.fotos.firstOrNull { it.id == m.id } ?: return
                naTv.remove(m.id)
                escopo.launch {
                    enviarImagem(
                        foto,
                        minOf(tv.largura, Protocolo.LARGURA_MAX),
                        minOf(tv.altura, Protocolo.ALTURA_MAX),
                        forcar = true,
                    )
                }
            }
            else -> Unit
        }
    }

    // ------------------------------------------------------------------ TV

    fun conectar(alvo: Alvo) {
        prefs.edit().putString("tv_host", alvo.host).putString("tv_nome", alvo.nome).apply()
        naTv.clear()
        conexao.conectar(alvo)
    }

    fun desconectar() {
        conexao.desconectar()
        mudouTv(EstadoTv.Desconectada)
    }

    /** Reconecta à última TV usada, ao abrir o app. */
    fun reconectarUltimaTv() {
        if (_estado.value.tv !is EstadoTv.Desconectada) return
        val host = prefs.getString("tv_host", null) ?: return
        val nome = prefs.getString("tv_nome", null) ?: "TV"
        conectar(Alvo(host = host, nome = nome))
    }

    private fun mudouTv(novo: EstadoTv) {
        val antes = _estado.value.tv
        _estado.update { it.copy(tv = novo) }
        if (novo is EstadoTv.Conectada && antes !is EstadoTv.Conectada) {
            naTv.clear()
            enviarParaTv()
        }
        if (novo !is EstadoTv.Conectada) naTv.clear()
        // Mantém o app vivo (notificação fixa) enquanto houver uma TV ligada a ele.
        val intencao = Intent(contexto, ServicoTransmissao::class.java)
        if (novo is EstadoTv.Desconectada) {
            contexto.stopService(intencao)
        } else if (antes is EstadoTv.Desconectada) {
            runCatching { ContextCompat.startForegroundService(contexto, intencao) }
        }
        atualizarTravas()
    }

    /** Impede o celular de "dormir" a CPU enquanto a apresentação roda na TV. */
    private fun atualizarTravas() {
        val precisa = _estado.value.tocando && _estado.value.tv is EstadoTv.Conectada
        if (precisa && wakeLock == null) {
            val pm = contexto.getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "fotosnatv:apresentacao").apply {
                setReferenceCounted(false)
                acquire(4 * 60 * 60 * 1000L)
            }
        } else if (!precisa) {
            wakeLock?.let { if (it.isHeld) it.release() }
            wakeLock = null
        }
    }

    private fun nomeDoCelular(): String {
        val nome = runCatching {
            Settings.Global.getString(contexto.contentResolver, Settings.Global.DEVICE_NAME)
        }.getOrNull()
        return if (nome.isNullOrBlank()) Build.MODEL ?: "celular" else nome
    }
}
