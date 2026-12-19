package io.github.kakocola.fotosnatv.celular.rede

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Transforma a foto original (12 MP, HEIC, girada...) num JPEG leve, já no
 * tamanho da tela da TV. Todo o trabalho pesado fica no celular.
 */
object PreparadorImagem {

    fun jpegParaTv(contexto: Context, uri: Uri, largura: Int, altura: Int): ByteArray {
        val bmp = if (Build.VERSION.SDK_INT >= 28) {
            decodificarNovo(contexto, uri, largura, altura)
        } else {
            decodificarAntigo(contexto, uri, largura, altura)
        }
        val final = ajustar(bmp, largura, altura)
        val saida = ByteArrayOutputStream(512 * 1024)
        final.compress(Bitmap.CompressFormat.JPEG, 85, saida)
        if (final !== bmp) final.recycle()
        bmp.recycle()
        return saida.toByteArray()
    }

    private fun escala(w: Int, h: Int, largura: Int, altura: Int): Float =
        min(1f, min(largura / w.toFloat(), altura / h.toFloat()))

    private fun decodificarNovo(contexto: Context, uri: Uri, largura: Int, altura: Int): Bitmap {
        val fonte = ImageDecoder.createSource(contexto.contentResolver, uri)
        return ImageDecoder.decodeBitmap(fonte) { decoder, info, _ ->
            val w = info.size.width
            val h = info.size.height
            val e = escala(w, h, largura, altura)
            decoder.setTargetSize(max(1, (w * e).roundToInt()), max(1, (h * e).roundToInt()))
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    }

    private fun decodificarAntigo(contexto: Context, uri: Uri, largura: Int, altura: Int): Bitmap {
        val cr = contexto.contentResolver
        val limites = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, limites) }
        var amostra = 1
        while (limites.outWidth / (amostra * 2) >= largura && limites.outHeight / (amostra * 2) >= altura) {
            amostra *= 2
        }
        val opcoes = BitmapFactory.Options().apply { inSampleSize = amostra }
        val bmp = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opcoes) }
            ?: error("Não foi possível abrir a foto")
        val graus = try {
            cr.openInputStream(uri)?.use { ExifInterface(it).rotationDegrees } ?: 0
        } catch (_: Exception) {
            0
        }
        if (graus == 0) return bmp
        val m = Matrix().apply { postRotate(graus.toFloat()) }
        val girada = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
        if (girada !== bmp) bmp.recycle()
        return girada
    }

    /** Garante que a foto cabe na tela da TV (mantendo a proporção). */
    private fun ajustar(bmp: Bitmap, largura: Int, altura: Int): Bitmap {
        val e = escala(bmp.width, bmp.height, largura, altura)
        if (e >= 0.999f) return bmp
        return Bitmap.createScaledBitmap(
            bmp,
            max(1, (bmp.width * e).roundToInt()),
            max(1, (bmp.height * e).roundToInt()),
            true,
        )
    }
}
