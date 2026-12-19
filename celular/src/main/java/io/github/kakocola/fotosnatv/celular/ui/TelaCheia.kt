package io.github.kakocola.fotosnatv.celular.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.kakocola.fotosnatv.celular.Estado
import kotlinx.coroutines.delay

/**
 * Só a foto, ocupando a tela toda. Um toque mostra a barra de comandos
 * translúcida, que some sozinha depois de 3 segundos sem toque.
 */
@Composable
fun TelaCheia(estado: Estado, acoes: Acoes, aoSair: () -> Unit) {
    var comandosVisiveis by remember { mutableStateOf(true) }
    var toques by remember { mutableIntStateOf(0) }

    BackHandler(onBack = aoSair)

    LaunchedEffect(comandosVisiveis, toques) {
        if (comandosVisiveis) {
            delay(3000)
            comandosVisiveis = false
        }
    }

    fun mexeu(acao: () -> Unit): () -> Unit = {
        toques++
        acao()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        AreaFoto(
            foto = estado.fotoAtual,
            aoAnterior = mexeu(acoes.anterior),
            aoProxima = mexeu(acoes.proxima),
            aoTocar = {
                comandosVisiveis = !comandosVisiveis
                toques++
            },
            modifier = Modifier.fillMaxSize(),
        )
        AnimatedVisibility(
            visible = comandosVisiveis,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 20.dp),
        ) {
            Row(
                Modifier
                    .clip(RoundedCornerShape(32.dp))
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BotaoIcone(Icones.SairTelaCheia, "Sair da tela cheia", aoSair)
                BotaoIcone(Icones.Anterior, "Foto anterior", mexeu(acoes.anterior))
                BotaoIcone(
                    if (estado.tocando) Icones.Pause else Icones.Play,
                    if (estado.tocando) "Pausar apresentação" else "Iniciar apresentação",
                    mexeu(acoes.playPause),
                    cor = Color(0xFF1B1000),
                    fundo = Destaque,
                    tamanho = 54.dp,
                    tamanhoIcone = 30.dp,
                )
                BotaoIcone(Icones.Proxima, "Próxima foto", mexeu(acoes.proxima))
                BotaoIcone(Icones.Stop, "Parar e voltar para a primeira foto", mexeu(acoes.parar))
            }
        }
    }
}
