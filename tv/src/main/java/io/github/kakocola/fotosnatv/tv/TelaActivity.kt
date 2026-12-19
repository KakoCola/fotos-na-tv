package io.github.kakocola.fotosnatv.tv

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import io.github.kakocola.fotosnatv.comum.Mensagem
import io.github.kakocola.fotosnatv.comum.Protocolo
import io.github.kakocola.fotosnatv.comum.Tecla
import java.util.Random

/**
 * Única tela do app da TV: mostra a foto escolhida no celular em tela cheia,
 * ou a tela de espera com o nome e o código desta TV.
 */
class TelaActivity : Activity() {

    private val principal = Handler(Looper.getMainLooper())

    private lateinit var fotoA: ImageView
    private lateinit var fotoB: ImageView
    private lateinit var legenda: TextView
    private lateinit var espera: LinearLayout
    private lateinit var textoStatus: TextView
    private lateinit var textoCodigo: TextView
    private lateinit var textoEndereco: TextView
    private lateinit var textoNome: TextView

    private var frenteEhA = true

    /** Fotos já decodificadas, guardadas só na memória (nunca em disco). */
    private val cache = LinkedHashMap<Long, Bitmap>()
    private var idAtual = -1L
    private var idPendente = -1L
    private var legendaPendente = ""

    private var servidor: Servidor? = null
    private var nsd: NsdManager? = null
    private var registroNsd: NsdManager.RegistrationListener? = null
    private var multicast: WifiManager.MulticastLock? = null

    private var celularConectado: String? = null

    private lateinit var codigo: String
    private lateinit var nomeTv: String
    private var larguraTela = Protocolo.LARGURA_MAX
    private var alturaTela = Protocolo.ALTURA_MAX

    private val esconderLegenda = Runnable {
        legenda.animate().alpha(0f).setDuration(800).start()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or WindowManager.LayoutParams.FLAG_FULLSCREEN)

        codigo = codigoDaTv()
        nomeTv = nomeDaTv()
        val dm = DisplayMetrics()
        @Suppress("DEPRECATION")
        windowManager.defaultDisplay.getRealMetrics(dm)
        larguraTela = minOf(maxOf(dm.widthPixels, dm.heightPixels), Protocolo.LARGURA_MAX)
        alturaTela = minOf(minOf(dm.widthPixels, dm.heightPixels), Protocolo.ALTURA_MAX)

        montarTela()
        mostrarEspera()
    }

    override fun onStart() {
        super.onStart()
        val s = Servidor(
            info = { Mensagem.Info(nomeTv, codigo, larguraTela, alturaTela) },
            ouvinte = object : Servidor.Ouvinte {
                override fun conectado(nomeCelular: String) {
                    principal.post {
                        celularConectado = nomeCelular
                        atualizarStatus()
                    }
                }

                override fun desconectado() {
                    principal.post {
                        celularConectado = null
                        mostrarEspera()
                    }
                }

                override fun mensagem(m: Mensagem) = receber(m)
            },
        )
        servidor = s
        s.iniciar()
        anunciarNaRede()
        textoEndereco.text = "Endereço: ${enderecoIp() ?: "sem Wi-Fi"}"
    }

    override fun onStop() {
        super.onStop()
        pararAnuncio()
        servidor?.parar()
        servidor = null
        celularConectado = null
        principal.removeCallbacksAndMessages(null)
        cache.clear()
        idAtual = -1L
        idPendente = -1L
        mostrarEspera()
    }

    // ---------------------------------------------------------------- mensagens

    /** Chamado na thread da conexão. A decodificação da foto acontece aqui, fora da tela. */
    private fun receber(m: Mensagem) {
        when (m) {
            is Mensagem.Imagem -> {
                val bmp = decodificar(m.jpeg) ?: return
                principal.post { guardar(m.id, bmp) }
            }
            is Mensagem.Mostrar -> principal.post { pedirParaMostrar(m.id, m.legenda) }
            Mensagem.Espera -> principal.post {
                cache.clear()
                idAtual = -1L
                idPendente = -1L
                mostrarEspera()
            }
            else -> Unit
        }
    }

    private fun decodificar(jpeg: ByteArray): Bitmap? {
        return try {
            val limites = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, limites)
            var amostra = 1
            while (limites.outWidth / (amostra * 2) >= larguraTela || limites.outHeight / (amostra * 2) >= alturaTela) {
                amostra *= 2
            }
            val opcoes = BitmapFactory.Options().apply {
                inSampleSize = amostra
                // Metade da memória por foto; no Fire Stick de 1 GB isso faz diferença.
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, opcoes)
        } catch (_: OutOfMemoryError) {
            cache.clear()
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun guardar(id: Long, bmp: Bitmap) {
        cache.remove(id)
        cache[id] = bmp
        // Guarda no máximo 4 fotos: a atual, a anterior, a próxima e uma folga.
        val iterador = cache.keys.iterator()
        while (cache.size > 4 && iterador.hasNext()) {
            val chave = iterador.next()
            if (chave != idAtual && chave != idPendente) iterador.remove()
        }
        if (id == idPendente) exibir(id, legendaPendente)
    }

    private fun pedirParaMostrar(id: Long, texto: String) {
        if (cache.containsKey(id)) {
            idPendente = -1L
            exibir(id, texto)
        } else {
            idPendente = id
            legendaPendente = texto
            servidor?.enviar(Mensagem.Precisa(id))
        }
    }

    // ---------------------------------------------------------------- tela

    private fun exibir(id: Long, texto: String) {
        val bmp = cache[id] ?: return
        idAtual = id
        if (idPendente == id) idPendente = -1L
        espera.visibility = View.GONE

        val chegando = if (frenteEhA) fotoB else fotoA
        val saindo = if (frenteEhA) fotoA else fotoB
        chegando.animate().cancel()
        saindo.animate().cancel()
        chegando.setImageBitmap(bmp)
        chegando.alpha = 0f
        chegando.bringToFront()
        legenda.bringToFront()
        chegando.animate().alpha(1f).setDuration(600).withEndAction {
            saindo.setImageDrawable(null)
        }.start()
        frenteEhA = !frenteEhA

        principal.removeCallbacks(esconderLegenda)
        if (texto.isBlank()) {
            legenda.alpha = 0f
        } else {
            legenda.text = texto
            legenda.animate().cancel()
            legenda.alpha = 1f
            principal.postDelayed(esconderLegenda, 5000)
        }
    }

    private fun mostrarEspera() {
        fotoA.setImageDrawable(null)
        fotoB.setImageDrawable(null)
        legenda.alpha = 0f
        espera.visibility = View.VISIBLE
        espera.bringToFront()
        atualizarStatus()
    }

    private fun atualizarStatus() {
        val nome = celularConectado
        textoStatus.text = if (nome == null) {
            "Abra o app Fotos na TV no celular e toque no ícone de transmitir."
        } else {
            "Conectado ao $nome. Escolha uma foto no celular."
        }
    }

    // ---------------------------------------------------------------- controle remoto

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val tecla = when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_MEDIA_PREVIOUS, KeyEvent.KEYCODE_MEDIA_REWIND -> Tecla.ANTERIOR
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_MEDIA_NEXT, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> Tecla.PROXIMA
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
            KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE -> Tecla.PLAY_PAUSE
            KeyEvent.KEYCODE_MEDIA_STOP -> Tecla.STOP
            else -> null
        }
        if (tecla != null && celularConectado != null) {
            if (event.repeatCount == 0) servidor?.enviar(Mensagem.Comando(tecla))
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    // ---------------------------------------------------------------- rede

    private fun anunciarNaRede() {
        try {
            val wifi = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            multicast = wifi.createMulticastLock("fotosnatv").apply {
                setReferenceCounted(false)
                acquire()
            }
        } catch (_: Exception) {
        }
        try {
            val gerenciador = getSystemService(Context.NSD_SERVICE) as NsdManager
            val info = NsdServiceInfo().apply {
                serviceName = nomeTv
                serviceType = Protocolo.TIPO_SERVICO
                port = Protocolo.PORTA
                setAttribute("codigo", codigo)
            }
            val ouvinte = object : NsdManager.RegistrationListener {
                override fun onServiceRegistered(info: NsdServiceInfo) {}
                override fun onRegistrationFailed(info: NsdServiceInfo, erro: Int) {}
                override fun onServiceUnregistered(info: NsdServiceInfo) {}
                override fun onUnregistrationFailed(info: NsdServiceInfo, erro: Int) {}
            }
            gerenciador.registerService(info, NsdManager.PROTOCOL_DNS_SD, ouvinte)
            nsd = gerenciador
            registroNsd = ouvinte
        } catch (_: Exception) {
            // Sem anúncio automático: ainda dá para achar a TV pelo código.
        }
    }

    private fun pararAnuncio() {
        try {
            registroNsd?.let { nsd?.unregisterService(it) }
        } catch (_: Exception) {
        }
        registroNsd = null
        try {
            multicast?.release()
        } catch (_: Exception) {
        }
        multicast = null
    }

    @Suppress("DEPRECATION")
    private fun enderecoIp(): String? {
        return try {
            val wifi = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val ip = wifi.connectionInfo?.ipAddress ?: 0
            if (ip == 0) null else "${ip and 0xff}.${ip shr 8 and 0xff}.${ip shr 16 and 0xff}.${ip shr 24 and 0xff}"
        } catch (_: Exception) {
            null
        }
    }

    /** Código de 4 dígitos, sorteado uma vez e guardado para não mudar. */
    private fun codigoDaTv(): String {
        val prefs = getSharedPreferences("tv", Context.MODE_PRIVATE)
        prefs.getString("codigo", null)?.let { return it }
        val novo = String.format("%04d", Random().nextInt(10000))
        prefs.edit().putString("codigo", novo).apply()
        return novo
    }

    private fun nomeDaTv(): String {
        val nome = try {
            Settings.Global.getString(contentResolver, "device_name")
        } catch (_: Exception) {
            null
        }
        return when {
            !nome.isNullOrBlank() -> nome
            Build.MANUFACTURER.equals("Amazon", ignoreCase = true) -> "Fire TV"
            else -> Build.MODEL ?: "TV"
        }.take(40)
    }

    // ---------------------------------------------------------------- montagem dos componentes

    private fun dp(valor: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, valor, resources.displayMetrics).toInt()

    private fun montarTela() {
        val raiz = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }

        fun novaFoto() = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            setBackgroundColor(Color.BLACK)
        }
        fotoA = novaFoto()
        fotoB = novaFoto()
        raiz.addView(fotoA, FrameLayout.LayoutParams(-1, -1))
        raiz.addView(fotoB, FrameLayout.LayoutParams(-1, -1))

        // Margem de segurança de 5%: algumas TVs cortam a borda da imagem.
        val margemH = (resources.displayMetrics.widthPixels * 0.05f).toInt()
        val margemV = (resources.displayMetrics.heightPixels * 0.05f).toInt()

        legenda = TextView(this).apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            setPadding(dp(14f), dp(8f), dp(14f), dp(8f))
            background = GradientDrawable().apply {
                setColor(0x99000000.toInt())
                cornerRadius = dp(10f).toFloat()
            }
            alpha = 0f
        }
        raiz.addView(
            legenda,
            FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.START).apply {
                setMargins(margemH, margemV, margemH, margemV)
            },
        )

        espera = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(0xFF0E0E10.toInt())
            setPadding(margemH, margemV, margemH, margemV)
        }
        fun texto(tamanho: Float, cor: Int, negrito: Boolean = false) = TextView(this).apply {
            setTextColor(cor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, tamanho)
            gravity = Gravity.CENTER
            if (negrito) setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(6f), 0, dp(6f))
        }
        val titulo = texto(40f, 0xFFFF9F43.toInt(), negrito = true).apply { text = "Fotos na TV" }
        textoStatus = texto(20f, Color.WHITE)
        textoNome = texto(18f, 0xFFB0B0B8.toInt()).apply { text = "Nome desta TV: $nomeTv" }
        textoCodigo = texto(30f, Color.WHITE, negrito = true).apply { text = "Código: $codigo" }
        textoEndereco = texto(16f, 0xFF8A8A92.toInt())
        espera.addView(titulo)
        espera.addView(textoStatus)
        espera.addView(textoNome)
        espera.addView(textoCodigo)
        espera.addView(textoEndereco)
        raiz.addView(espera, FrameLayout.LayoutParams(-1, -1))

        setContentView(raiz)
    }
}
