package io.github.kakocola.fotosnatv.celular

import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kakocola.fotosnatv.celular.ui.Acoes
import io.github.kakocola.fotosnatv.celular.ui.DialogoTv
import io.github.kakocola.fotosnatv.celular.ui.Fundo
import io.github.kakocola.fotosnatv.celular.ui.SeletorPasta
import io.github.kakocola.fotosnatv.celular.ui.TelaCheia
import io.github.kakocola.fotosnatv.celular.ui.TelaPrincipal
import io.github.kakocola.fotosnatv.celular.ui.TemaFotos

class MainActivity : ComponentActivity() {

    private val controlador: Controlador get() = (application as FotosApp).controlador

    private var bateriaLiberada by mutableStateOf(true)

    private val pedirPermissoes = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { verificarPermissoes() }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        esconderBarrasDoSistema()

        setContent {
            TemaFotos {
                val estado by controlador.estado.collectAsStateWithLifecycle()
                val tvs by controlador.descoberta.tvs.collectAsStateWithLifecycle()
                var telaCheia by rememberSaveable { mutableStateOf(false) }
                var mostrarPastas by rememberSaveable { mutableStateOf(false) }
                var mostrarTv by rememberSaveable { mutableStateOf(false) }

                val acoes = Acoes(
                    pedirPermissao = ::pedirAcessoAsFotos,
                    escolherMaisFotos = ::pedirAcessoAsFotos,
                    abrirPastas = { mostrarPastas = true },
                    irPara = controlador::irPara,
                    anterior = controlador::anterior,
                    proxima = controlador::proxima,
                    playPause = controlador::playPause,
                    parar = controlador::parar,
                    trocarIntervalo = controlador::trocarIntervalo,
                    abrirSpotify = ::abrirSpotify,
                    abrirTv = { mostrarTv = true },
                    telaCheia = { telaCheia = true },
                )

                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Fundo),
                ) {
                    if (telaCheia) {
                        TelaCheia(estado, acoes, aoSair = { telaCheia = false })
                    } else {
                        Box(Modifier.safeDrawingPadding()) {
                            TelaPrincipal(estado, acoes)
                        }
                    }
                }

                if (mostrarPastas) {
                    SeletorPasta(
                        pastas = estado.pastas,
                        atual = estado.pasta,
                        aoEscolher = {
                            controlador.escolherPasta(it)
                            mostrarPastas = false
                        },
                        aoFechar = { mostrarPastas = false },
                    )
                }

                if (mostrarTv) {
                    DisposableEffect(Unit) {
                        controlador.descoberta.iniciar()
                        verificarBateria()
                        onDispose { controlador.descoberta.parar() }
                    }
                    DialogoTv(
                        estadoTv = estado.tv,
                        tvsEncontradas = tvs,
                        bateriaSemRestricao = bateriaLiberada,
                        aoConectar = {
                            controlador.conectar(it)
                            mostrarTv = false
                        },
                        aoBuscarCodigo = { controlador.descoberta.buscarPorCodigo(it) },
                        aoDesconectar = controlador::desconectar,
                        aoLiberarBateria = ::liberarBateria,
                        aoFechar = { mostrarTv = false },
                    )
                }
            }
        }

        if (!temAlgumAcesso()) pedirAcessoAsFotos()
        controlador.reconectarUltimaTv()
    }

    override fun onResume() {
        super.onResume()
        verificarPermissoes()
        verificarBateria()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) esconderBarrasDoSistema()
    }

    /** Tela inteira para as fotos: as barras do Android aparecem ao deslizar da borda. */
    private fun esconderBarrasDoSistema() {
        val controle = WindowCompat.getInsetsController(window, window.decorView)
        controle.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controle.hide(WindowInsetsCompat.Type.systemBars())
    }

    // ------------------------------------------------------------------ permissões

    private fun concedida(p: String) = ContextCompat.checkSelfPermission(this, p) == PackageManager.PERMISSION_GRANTED

    private fun acessoTotal(): Boolean = if (Build.VERSION.SDK_INT >= 33) {
        concedida(Manifest.permission.READ_MEDIA_IMAGES)
    } else {
        concedida(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    /** Android 14+: o usuário pode liberar só algumas fotos. */
    private fun acessoParcial(): Boolean =
        Build.VERSION.SDK_INT >= 34 && !acessoTotal() &&
            concedida(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)

    private fun temAlgumAcesso() = acessoTotal() || acessoParcial()

    private fun verificarPermissoes() {
        controlador.permissaoMudou(temAlgumAcesso(), acessoParcial())
    }

    private fun pedirAcessoAsFotos() {
        val lista = mutableListOf<String>()
        when {
            Build.VERSION.SDK_INT >= 34 -> {
                lista += Manifest.permission.READ_MEDIA_IMAGES
                lista += Manifest.permission.READ_MEDIA_VIDEO
                lista += Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
            }
            Build.VERSION.SDK_INT >= 33 -> {
                lista += Manifest.permission.READ_MEDIA_IMAGES
                lista += Manifest.permission.READ_MEDIA_VIDEO
            }
            else -> lista += Manifest.permission.READ_EXTERNAL_STORAGE
        }
        if (Build.VERSION.SDK_INT >= 29) lista += Manifest.permission.ACCESS_MEDIA_LOCATION
        if (Build.VERSION.SDK_INT >= 33) lista += Manifest.permission.POST_NOTIFICATIONS
        pedirPermissoes.launch(lista.toTypedArray())
    }

    // ------------------------------------------------------------------ bateria (MIUI)

    private fun verificarBateria() {
        val pm = getSystemService(PowerManager::class.java)
        bateriaLiberada = pm.isIgnoringBatteryOptimizations(packageName)
    }

    @SuppressLint("BatteryLife")
    private fun liberarBateria() {
        try {
            startActivity(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")),
            )
        } catch (_: ActivityNotFoundException) {
            // MIUI às vezes não tem essa tela: abre as informações do app (Economia de bateria > Sem restrições).
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
        }
    }

    // ------------------------------------------------------------------ Spotify

    private fun abrirSpotify() {
        val intencao = packageManager.getLaunchIntentForPackage("com.spotify.music")
        if (intencao != null) {
            startActivity(intencao)
            return
        }
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=com.spotify.music")))
        } catch (_: ActivityNotFoundException) {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://open.spotify.com")))
        }
    }
}
