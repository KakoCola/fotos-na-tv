package io.github.kakocola.fotosnatv.celular.dados

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.os.Build
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** Informações mostradas no painel da esquerda e na legenda da TV. */
data class Detalhes(
    val fotoId: Long,
    val data: String,
    val dataCurta: String,
    val local: String?,
    val aparelho: String?,
    val resolucao: String,
    val tamanho: String,
    val nomeArquivo: String,
) {
    /** Texto curto que aparece por alguns segundos no canto da TV. */
    val legendaTv: String get() = listOfNotNull(dataCurta, local).joinToString("  ·  ")
}

class LeitorMetadados(private val contexto: Context) {

    private val brasil = Locale("pt", "BR")
    private val formatoLongo = SimpleDateFormat("d 'de' MMMM 'de' yyyy, HH:mm", brasil)
    private val formatoCurto = SimpleDateFormat("d 'de' MMM 'de' yyyy", brasil)
    private val formatoExif = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US)
    private val locais = ConcurrentHashMap<String, String>()

    /** Lê os dados da foto. Chame fora da thread da tela (pode demorar um pouco). */
    fun ler(foto: Foto): Detalhes {
        var dataMs = foto.data
        var aparelho: String? = null
        var latLong: DoubleArray? = null
        var largura = foto.largura
        var altura = foto.altura

        try {
            var uri = foto.uri
            if (Build.VERSION.SDK_INT >= 29 &&
                contexto.checkSelfPermission(Manifest.permission.ACCESS_MEDIA_LOCATION) == PackageManager.PERMISSION_GRANTED
            ) {
                // Sem isto o Android apaga a localização (GPS) da foto antes de entregar.
                uri = MediaStore.setRequireOriginal(uri)
            }
            contexto.contentResolver.openInputStream(uri)?.use { entrada ->
                val exif = ExifInterface(entrada)
                val textoData = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                    ?: exif.getAttribute(ExifInterface.TAG_DATETIME)
                textoData?.let { t ->
                    runCatching { formatoExif.parse(t)?.time }.getOrNull()?.let { dataMs = it }
                }
                val marca = exif.getAttribute(ExifInterface.TAG_MAKE)?.trim().orEmpty()
                val modelo = exif.getAttribute(ExifInterface.TAG_MODEL)?.trim().orEmpty()
                aparelho = when {
                    modelo.isEmpty() -> marca.ifEmpty { null }
                    marca.isEmpty() || modelo.startsWith(marca, ignoreCase = true) -> modelo
                    else -> "$marca $modelo"
                }
                latLong = exif.latLong
                if (largura <= 0 || altura <= 0) {
                    largura = exif.getAttributeInt(ExifInterface.TAG_IMAGE_WIDTH, 0)
                    altura = exif.getAttributeInt(ExifInterface.TAG_IMAGE_LENGTH, 0)
                }
                if (exif.rotationDegrees == 90 || exif.rotationDegrees == 270) {
                    val t = largura
                    largura = altura
                    altura = t
                }
            }
        } catch (_: Exception) {
            // Foto sem EXIF ou ilegível: usa só o que o MediaStore já informou.
        }

        val local = latLong?.let { nomeDoLocal(it[0], it[1]) }
        val data = Date(dataMs)
        return Detalhes(
            fotoId = foto.id,
            data = if (dataMs > 0) formatoLongo.format(data) else "Data desconhecida",
            dataCurta = if (dataMs > 0) formatoCurto.format(data) else "",
            local = local,
            aparelho = aparelho,
            resolucao = if (largura > 0 && altura > 0) {
                "$largura × $altura (${String.format(brasil, "%.1f", largura * altura / 1_000_000.0)} MP)"
            } else {
                "—"
            },
            tamanho = tamanhoLegivel(foto.tamanhoBytes),
            nomeArquivo = foto.nomeArquivo,
        )
    }

    @Suppress("DEPRECATION")
    private fun nomeDoLocal(lat: Double, lon: Double): String {
        val chave = String.format(Locale.US, "%.3f,%.3f", lat, lon)
        locais[chave]?.let { return it }
        val coordenadas = String.format(Locale.US, "%.4f, %.4f", lat, lon)
        val nome = try {
            if (!Geocoder.isPresent()) {
                coordenadas
            } else {
                val endereco = Geocoder(contexto, brasil).getFromLocation(lat, lon, 1)?.firstOrNull()
                if (endereco == null) {
                    coordenadas
                } else {
                    val cidade = endereco.locality ?: endereco.subAdminArea
                    val bairro = endereco.subLocality
                    listOfNotNull(bairro, cidade, endereco.adminArea)
                        .distinct()
                        .take(2)
                        .joinToString(", ")
                        .ifBlank { endereco.countryName ?: coordenadas }
                }
            }
        } catch (_: Exception) {
            coordenadas // Sem internet: mostra as coordenadas.
        }
        locais[chave] = nome
        return nome
    }

    private fun tamanhoLegivel(bytes: Long): String = when {
        bytes <= 0 -> "—"
        bytes < 1024 * 1024 -> "${bytes / 1024} KB"
        else -> String.format(brasil, "%.1f MB", bytes / (1024.0 * 1024.0))
    }
}
