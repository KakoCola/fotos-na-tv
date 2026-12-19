package io.github.kakocola.fotosnatv.celular.dados

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import java.io.File

data class Pasta(
    val id: String,
    val nome: String,
    val caminho: String,
    val quantidadeFotos: Int,
    val quantidadeVideos: Int,
    val capa: Uri,
    val dataMin: Long,
    val dataMax: Long,
)

data class Foto(
    val id: Long,
    val uri: Uri,
    val nomeArquivo: String,
    /** Data em milissegundos (data em que a foto foi tirada, ou do arquivo). */
    val data: Long,
    val largura: Int,
    val altura: Int,
    val tamanhoBytes: Long,
)

/** Lê pastas e fotos pelo MediaStore do Android (rápido, sem varrer o armazenamento). */
class RepositorioMidia(private val contexto: Context) {

    private val uriFotos: Uri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI

    fun listarPastas(): List<Pasta> {
        val colunas = mutableListOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.BUCKET_ID,
            MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Images.Media.DATE_TAKEN,
            MediaStore.Images.Media.DATE_MODIFIED,
        )
        val colunaCaminho = if (Build.VERSION.SDK_INT >= 29) {
            MediaStore.Images.Media.RELATIVE_PATH
        } else {
            @Suppress("DEPRECATION")
            MediaStore.Images.Media.DATA
        }
        colunas += colunaCaminho

        class Acumulador(val id: String, val nome: String, val caminho: String, val capa: Uri, val dataCapa: Long) {
            var quantidade = 0
            var min = Long.MAX_VALUE
            var max = Long.MIN_VALUE
            var capaAtual = capa
            var dataCapaAtual = dataCapa
        }

        val mapa = LinkedHashMap<String, Acumulador>()
        contexto.contentResolver.query(uriFotos, colunas.toTypedArray(), null, null, null)?.use { c ->
            val iId = c.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val iBucket = c.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_ID)
            val iNome = c.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
            val iTomada = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN)
            val iModificada = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)
            val iCaminho = c.getColumnIndexOrThrow(colunaCaminho)
            while (c.moveToNext()) {
                val bucket = c.getString(iBucket) ?: continue
                val id = c.getLong(iId)
                val data = dataDe(c.getLong(iTomada), c.getLong(iModificada))
                val uri = ContentUris.withAppendedId(uriFotos, id)
                val acc = mapa.getOrPut(bucket) {
                    Acumulador(
                        id = bucket,
                        nome = c.getString(iNome) ?: "Sem nome",
                        caminho = caminhoLegivel(c.getString(iCaminho)),
                        capa = uri,
                        dataCapa = data,
                    )
                }
                acc.quantidade++
                if (data in 1 until acc.min) acc.min = data
                if (data > acc.max) acc.max = data
                if (data > acc.dataCapaAtual) {
                    acc.capaAtual = uri
                    acc.dataCapaAtual = data
                }
            }
        }

        val videos = contarVideosPorPasta()
        return mapa.values
            .map {
                Pasta(
                    id = it.id,
                    nome = it.nome,
                    caminho = it.caminho,
                    quantidadeFotos = it.quantidade,
                    quantidadeVideos = videos[it.id] ?: 0,
                    capa = it.capaAtual,
                    dataMin = if (it.min == Long.MAX_VALUE) 0 else it.min,
                    dataMax = if (it.max == Long.MIN_VALUE) 0 else it.max,
                )
            }
            .sortedByDescending { it.dataMax }
    }

    private fun contarVideosPorPasta(): Map<String, Int> {
        val resultado = HashMap<String, Int>()
        try {
            contexto.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Video.Media.BUCKET_ID),
                null, null, null,
            )?.use { c ->
                val i = c.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_ID)
                while (c.moveToNext()) {
                    val b = c.getString(i) ?: continue
                    resultado[b] = (resultado[b] ?: 0) + 1
                }
            }
        } catch (_: Exception) {
            // Sem permissão de vídeos: só não mostra a contagem.
        }
        return resultado
    }

    /** Fotos da pasta em ordem cronológica (da mais antiga para a mais nova). */
    fun listarFotos(pastaId: String): List<Foto> {
        val colunas = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.DATE_TAKEN,
            MediaStore.Images.Media.DATE_MODIFIED,
            MediaStore.Images.Media.WIDTH,
            MediaStore.Images.Media.HEIGHT,
            MediaStore.Images.Media.SIZE,
        )
        val lista = ArrayList<Foto>()
        contexto.contentResolver.query(
            uriFotos,
            colunas,
            "${MediaStore.Images.Media.BUCKET_ID} = ?",
            arrayOf(pastaId),
            null,
        )?.use { c ->
            val iId = c.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val iNome = c.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
            val iTomada = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN)
            val iModificada = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)
            val iLargura = c.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
            val iAltura = c.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)
            val iTamanho = c.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
            while (c.moveToNext()) {
                val id = c.getLong(iId)
                lista += Foto(
                    id = id,
                    uri = ContentUris.withAppendedId(uriFotos, id),
                    nomeArquivo = c.getString(iNome) ?: "",
                    data = dataDe(c.getLong(iTomada), c.getLong(iModificada)),
                    largura = c.getInt(iLargura),
                    altura = c.getInt(iAltura),
                    tamanhoBytes = c.getLong(iTamanho),
                )
            }
        }
        lista.sortWith(compareBy<Foto> { it.data }.thenBy { it.id })
        return lista
    }

    private fun dataDe(tomada: Long, modificadaSegundos: Long): Long =
        if (tomada > 0) tomada else modificadaSegundos * 1000

    private fun caminhoLegivel(bruto: String?): String {
        if (bruto.isNullOrBlank()) return ""
        return if (Build.VERSION.SDK_INT >= 29) {
            "/" + bruto.trimEnd('/')
        } else {
            File(bruto).parent?.removePrefix("/storage/emulated/0") ?: ""
        }
    }
}
