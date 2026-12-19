package io.github.kakocola.fotosnatv.comum

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException

/**
 * A "língua" que o celular e a TV falam entre si.
 *
 * O celular abre uma conexão TCP com a TV (porta [PORTA]). Pela mesma conexão
 * passam mensagens nos dois sentidos. Cada mensagem começa com um byte de tipo,
 * seguido dos campos dela. A TV é anunciada na rede pelo serviço [TIPO_SERVICO]
 * (NSD / mDNS), e mostra na tela um código de 4 dígitos para o caso de o
 * celular não a encontrar sozinho.
 */
object Protocolo {
    const val PORTA = 47800
    const val TIPO_SERVICO = "_fotosnatv._tcp"
    const val VERSAO = 1

    /** Limite de segurança para uma foto (a foto real tem ~300-600 KB). */
    const val MAX_IMAGEM = 16 * 1024 * 1024

    /** Resolução máxima que o celular envia para a TV. */
    const val LARGURA_MAX = 1920
    const val ALTURA_MAX = 1080
}

/** Botões do controle remoto da TV que o celular precisa saber. */
enum class Tecla { ANTERIOR, PROXIMA, PLAY_PAUSE, STOP }

sealed class Mensagem {
    /** TV -> celular, logo ao conectar. */
    data class Info(
        val nome: String,
        val codigo: String,
        val largura: Int,
        val altura: Int,
        val versao: Int = Protocolo.VERSAO,
    ) : Mensagem()

    /** Celular -> TV, primeira mensagem depois de aceitar a TV. */
    data class Ola(val nomeCelular: String) : Mensagem()

    /** Celular -> TV: uma foto já no tamanho da tela, em JPEG. A TV guarda poucas na memória. */
    class Imagem(val id: Long, val jpeg: ByteArray) : Mensagem()

    /** Celular -> TV: mostre esta foto (com transição) e esta legenda. */
    data class Mostrar(val id: Long, val legenda: String) : Mensagem()

    /** Celular -> TV: volte para a tela de espera. */
    object Espera : Mensagem()

    /** TV -> celular: recebi "Mostrar" de uma foto que não tenho; mande de novo. */
    data class Precisa(val id: Long) : Mensagem()

    /** TV -> celular: botão apertado no controle remoto da TV. */
    data class Comando(val tecla: Tecla) : Mensagem()

    /** Nos dois sentidos, para saber que a conexão continua viva. */
    object Ping : Mensagem()
}

object Codec {
    private const val T_INFO = 1
    private const val T_OLA = 2
    private const val T_IMAGEM = 3
    private const val T_MOSTRAR = 4
    private const val T_ESPERA = 5
    private const val T_PRECISA = 6
    private const val T_COMANDO = 7
    private const val T_PING = 8

    /** Escreve uma mensagem inteira. Seguro para chamar de várias threads. */
    @Throws(IOException::class)
    fun escrever(saida: DataOutputStream, m: Mensagem) {
        synchronized(saida) {
            when (m) {
                is Mensagem.Info -> {
                    saida.writeByte(T_INFO)
                    saida.writeUTF(m.nome)
                    saida.writeUTF(m.codigo)
                    saida.writeInt(m.largura)
                    saida.writeInt(m.altura)
                    saida.writeInt(m.versao)
                }
                is Mensagem.Ola -> {
                    saida.writeByte(T_OLA)
                    saida.writeUTF(m.nomeCelular)
                }
                is Mensagem.Imagem -> {
                    saida.writeByte(T_IMAGEM)
                    saida.writeLong(m.id)
                    saida.writeInt(m.jpeg.size)
                    saida.write(m.jpeg)
                }
                is Mensagem.Mostrar -> {
                    saida.writeByte(T_MOSTRAR)
                    saida.writeLong(m.id)
                    saida.writeUTF(m.legenda)
                }
                Mensagem.Espera -> saida.writeByte(T_ESPERA)
                is Mensagem.Precisa -> {
                    saida.writeByte(T_PRECISA)
                    saida.writeLong(m.id)
                }
                is Mensagem.Comando -> {
                    saida.writeByte(T_COMANDO)
                    saida.writeByte(m.tecla.ordinal)
                }
                Mensagem.Ping -> saida.writeByte(T_PING)
            }
            saida.flush()
        }
    }

    /** Lê a próxima mensagem (bloqueia até chegar). */
    @Throws(IOException::class)
    fun ler(entrada: DataInputStream): Mensagem {
        return when (val tipo = entrada.readUnsignedByte()) {
            T_INFO -> Mensagem.Info(
                nome = entrada.readUTF(),
                codigo = entrada.readUTF(),
                largura = entrada.readInt(),
                altura = entrada.readInt(),
                versao = entrada.readInt(),
            )
            T_OLA -> Mensagem.Ola(entrada.readUTF())
            T_IMAGEM -> {
                val id = entrada.readLong()
                val tamanho = entrada.readInt()
                if (tamanho < 0 || tamanho > Protocolo.MAX_IMAGEM) {
                    throw IOException("Imagem com tamanho inválido: $tamanho")
                }
                val bytes = ByteArray(tamanho)
                entrada.readFully(bytes)
                Mensagem.Imagem(id, bytes)
            }
            T_MOSTRAR -> Mensagem.Mostrar(entrada.readLong(), entrada.readUTF())
            T_ESPERA -> Mensagem.Espera
            T_PRECISA -> Mensagem.Precisa(entrada.readLong())
            T_COMANDO -> {
                val n = entrada.readUnsignedByte()
                val tecla = Tecla.values().getOrNull(n) ?: throw IOException("Tecla desconhecida: $n")
                Mensagem.Comando(tecla)
            }
            T_PING -> Mensagem.Ping
            else -> throw IOException("Mensagem desconhecida: $tipo")
        }
    }
}
