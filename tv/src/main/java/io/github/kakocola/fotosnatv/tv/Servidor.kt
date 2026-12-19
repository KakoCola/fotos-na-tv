package io.github.kakocola.fotosnatv.tv

import io.github.kakocola.fotosnatv.comum.Codec
import io.github.kakocola.fotosnatv.comum.Mensagem
import io.github.kakocola.fotosnatv.comum.Protocolo
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Servidor bem simples que espera o celular se conectar.
 *
 * Só uma conexão vale por vez. Uma conexão nova só substitui a anterior depois
 * de mandar a primeira mensagem (assim a busca por código, que só "espia" o
 * nome e o código da TV, não derruba quem já está conectado).
 *
 * Os métodos do [Ouvinte] são chamados em threads de fundo.
 */
class Servidor(
    private val info: () -> Mensagem.Info,
    private val ouvinte: Ouvinte,
) {
    interface Ouvinte {
        fun conectado(nomeCelular: String)
        fun desconectado()
        fun mensagem(m: Mensagem)
    }

    private var serverSocket: ServerSocket? = null
    private val trava = Any()
    private var conexaoAtiva: Socket? = null
    private var saidaAtiva: DataOutputStream? = null
    private val envio: ExecutorService = Executors.newSingleThreadExecutor()

    @Volatile
    private var parado = false

    fun iniciar() {
        Thread({ aceitar() }, "fotos-aceitar").start()
    }

    private fun aceitar() {
        while (!parado) {
            try {
                val ss = ServerSocket()
                ss.reuseAddress = true
                ss.bind(InetSocketAddress(Protocolo.PORTA))
                serverSocket = ss
                while (!parado) {
                    val s = ss.accept()
                    Thread({ atender(s) }, "fotos-conexao").start()
                }
            } catch (e: IOException) {
                if (parado) return
                // Porta ainda ocupada (app reaberto rápido demais): tenta de novo.
                try {
                    Thread.sleep(1000)
                } catch (_: InterruptedException) {
                    return
                }
            }
        }
    }

    private fun atender(s: Socket) {
        var ativa = false
        try {
            s.tcpNoDelay = true
            s.soTimeout = 20_000
            val saida = DataOutputStream(BufferedOutputStream(s.getOutputStream(), 8 * 1024))
            val entrada = DataInputStream(BufferedInputStream(s.getInputStream(), 64 * 1024))
            Codec.escrever(saida, info())

            while (!parado) {
                val m = Codec.ler(entrada)
                if (!ativa) {
                    // Primeira mensagem: esta conexão passa a ser a principal.
                    val anterior: Socket?
                    synchronized(trava) {
                        anterior = conexaoAtiva
                        conexaoAtiva = s
                        saidaAtiva = saida
                    }
                    fecharQuieto(anterior)
                    ativa = true
                    ouvinte.conectado((m as? Mensagem.Ola)?.nomeCelular ?: "celular")
                }
                when (m) {
                    Mensagem.Ping -> enviar(Mensagem.Ping)
                    is Mensagem.Ola -> Unit
                    else -> ouvinte.mensagem(m)
                }
            }
        } catch (_: Exception) {
            // Conexão caiu ou mensagem estranha: encerra esta conexão.
        } finally {
            fecharQuieto(s)
            var eraAtiva = false
            synchronized(trava) {
                if (conexaoAtiva === s) {
                    conexaoAtiva = null
                    saidaAtiva = null
                    eraAtiva = true
                }
            }
            if (eraAtiva && !parado) ouvinte.desconectado()
        }
    }

    /** Envia uma mensagem ao celular conectado (se houver), sem travar a tela. */
    fun enviar(m: Mensagem) {
        if (parado) return
        try {
            envio.execute {
                val saida = synchronized(trava) { saidaAtiva } ?: return@execute
                try {
                    Codec.escrever(saida, m)
                } catch (_: IOException) {
                    // A thread de leitura percebe a queda e avisa.
                }
            }
        } catch (_: Exception) {
            // Executor já encerrado.
        }
    }

    fun parar() {
        parado = true
        try {
            serverSocket?.close()
        } catch (_: IOException) {
        }
        val c = synchronized(trava) { conexaoAtiva }
        fecharQuieto(c)
        envio.shutdownNow()
    }

    private fun fecharQuieto(s: Socket?) {
        try {
            s?.close()
        } catch (_: IOException) {
        }
    }
}
