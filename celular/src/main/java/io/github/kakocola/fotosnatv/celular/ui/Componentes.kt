package io.github.kakocola.fotosnatv.celular.ui

import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Botão redondo com ícone. Tem no mínimo 48 dp (tamanho bom para o dedo) e,
 * ao segurar o dedo, mostra o nome do botão.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BotaoIcone(
    icone: ImageVector,
    legenda: String,
    aoTocar: () -> Unit,
    modifier: Modifier = Modifier,
    cor: Color = Color.White,
    fundo: Color = Color.Transparent,
    tamanho: Dp = 48.dp,
    tamanhoIcone: Dp = 26.dp,
) {
    val contexto = LocalContext.current
    Box(
        modifier = modifier
            .size(tamanho)
            .clip(CircleShape)
            .background(fundo)
            .combinedClickable(
                role = Role.Button,
                onClickLabel = legenda,
                onLongClick = { Toast.makeText(contexto, legenda, Toast.LENGTH_SHORT).show() },
                onClick = aoTocar,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icone, contentDescription = legenda, tint = cor, modifier = Modifier.size(tamanhoIcone))
    }
}

private val brasil = Locale("pt", "BR")

/** "jun a out/2026" ou "mar/2025 a jan/2026". */
fun periodo(inicio: Long, fim: Long): String {
    if (inicio <= 0 || fim <= 0) return ""
    val mes = SimpleDateFormat("MMM", brasil)
    val mesAno = SimpleDateFormat("MMM/yyyy", brasil)
    val ano = SimpleDateFormat("yyyy", brasil)
    val a = Date(inicio)
    val b = Date(fim)
    fun limpo(s: String) = s.replace(".", "")
    return when {
        limpo(mesAno.format(a)) == limpo(mesAno.format(b)) -> limpo(mesAno.format(b))
        ano.format(a) == ano.format(b) -> "${limpo(mes.format(a))} a ${limpo(mesAno.format(b))}"
        else -> "${limpo(mesAno.format(a))} a ${limpo(mesAno.format(b))}"
    }
}

fun contagem(fotos: Int, videos: Int): String {
    val f = if (fotos == 1) "1 foto" else "${"%,d".format(brasil, fotos)} fotos"
    if (videos == 0) return f
    val v = if (videos == 1) "1 vídeo" else "${"%,d".format(brasil, videos)} vídeos"
    return "$f · $v"
}
