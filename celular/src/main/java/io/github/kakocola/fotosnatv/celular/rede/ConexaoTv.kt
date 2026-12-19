package io.github.kakocola.fotosnatv.celular.rede

import io.github.kakocola.fotosnatv.comum.Codec
import io.github.kakocola.fotosnatv.comum.Mensagem
import io.github.kakocola.fotosnatv.comum.Protocolo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket

/** Endereço de uma TV na rede. */
data class Alvo(val host: String, val porta: Int = Protocolo.PORTA, val nome: String)

sealed class EstadoTv {
    object Desconectada : EstadoTv()
    data class Conectando(val nome: String, val tentativa: Int = 1) : EstadoTv()
    data class Conectada(val nome: String, val host: String, val largura: Int, val altura: Int) : EstadoTv()
}

/**
 * Mantém a conexão com o app da TV: conecta, avisa quando cai, tenta
 * reconectar sozinha por um tempo e manda um "ping" a cada 5 segundos.
 */
class ConexaoTv(
    private val escopo: CoroutineScope,
    private val nomeCelular: String,
    private val aoReceber: (Mensagem) -> Unit,
    private val aoMudar: (EstadoTv) -> Unit,
) {
    private var tarefa: Job? = null

    @Volatile
    private var socket: Socket? = null

    @Volatile
    private var saida: DataOutputStream? = null

    val conectada: Boolean get() = saida != null

    fun conectar(alvo: Alvo) {
        desconectar()
        tarefa = escopo.launch(Dispatchers.IO) {
            var tentativa = 1
            // Tenta por cerca de 1 minuto; depois desiste e mostra "desconectada".
            while (isActive && tentativa <= 20) {
                aoMudar(EstadoTv.Conectando(alvo.nome, tentativa))
                val funcionou = sessao(alvo)
                if (!isActive) break
                if (funcionou) tentativa = 1 else tentativa++
                delay(3000)
            }
            if (isActive) aoMudar(EstadoTv.Desconectada)
        }
    }

    /** Uma conexão do começo ao fim. Devolve true se chegou a ficar conectada. */
    private suspend fun sessao(alvo: Alvo): Boolean {
        val s = Socket()
        var chegouAConectar = false
        var ping: Job? = null
        try {
            s.connect(InetSocketAddress(alvo.host, alvo.porta), 5000)
            s.tcpNoDelay = true
            s.soTimeout = 20_000
            val entrada = DataInputStream(BufferedInputStream(s.getInputStream()))
            val out = DataOutputStream(BufferedOutputStream(s.getOutputStream(), 64 * 1024))
            val info = Codec.ler(entrada) as? Mensagem.Info ?: throw IOException("Resposta inesperada da TV")
            Codec.escrever(out, Mensagem.Ola(nomeCelular))
            socket = s
            saida = out
            chegouAConectar = true
            aoMudar(EstadoTv.Conectada(info.nome, alvo.host, info.largura, info.altura))

            ping = escopo.launch(Dispatchers.IO) {
                while (isActive) {
                    delay(5000)
                    if (!enviarAgora(Mensagem.Ping)) break
                }
            }
            while (true) {
                val m = Codec.ler(entrada)
                if (m != Mensagem.Ping) aoReceber(m)
            }
        } catch (_: Exception) {
            // Caiu: o laço de fora decide se tenta de novo.
        } finally {
            ping?.cancel()
            if (socket === s) {
                socket = null
                saida = null
            }
            try {
                s.close()
            } catch (_: IOException) {
            }
        }
        return chegouAConectar
    }

    private fun enviarAgora(m: Mensagem): Boolean {
        val out = saida ?: return false
        return try {
            Codec.escrever(out, m)
            true
        } catch (_: IOException) {
            try {
                socket?.close()
            } catch (_: IOException) {
            }
            false
        }
    }

    /** Envia uma mensagem para a TV. Devolve false se não está conectada. */
    suspend fun enviar(m: Mensagem): Boolean = withContext(Dispatchers.IO) { enviarAgora(m) }

    fun desconectar() {
        tarefa?.cancel()
        tarefa = null
        val s = socket
        socket = null
        saida = null
        try {
            s?.close()
        } catch (_: IOException) {
        }
    }
}
