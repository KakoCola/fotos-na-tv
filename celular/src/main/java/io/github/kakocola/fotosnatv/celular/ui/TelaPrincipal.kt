package io.github.kakocola.fotosnatv.celular.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import io.github.kakocola.fotosnatv.celular.Estado
import io.github.kakocola.fotosnatv.celular.dados.Detalhes
import io.github.kakocola.fotosnatv.celular.dados.Foto
import io.github.kakocola.fotosnatv.celular.rede.EstadoTv

/** Ações que a tela pode pedir. */
class Acoes(
    val pedirPermissao: () -> Unit,
    val escolherMaisFotos: () -> Unit,
    val abrirPastas: () -> Unit,
    val irPara: (Int) -> Unit,
    val anterior: () -> Unit,
    val proxima: () -> Unit,
    val playPause: () -> Unit,
    val parar: () -> Unit,
    val trocarIntervalo: () -> Unit,
    val abrirSpotify: () -> Unit,
    val abrirTv: () -> Unit,
    val telaCheia: () -> Unit,
)

@Composable
fun TelaPrincipal(estado: Estado, acoes: Acoes) {
    var painelAberto by rememberSaveable { mutableStateOf(true) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Fundo),
    ) {
        BarraSuperior(estado, acoes)
        Row(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PainelInfo(
                aberto = painelAberto,
                detalhes = estado.detalhes,
                aoAlternar = { painelAberto = !painelAberto },
            )
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    !estado.temPermissao -> AvisoPermissao(acoes.pedirPermissao)
                    estado.carregando && estado.fotos.isEmpty() -> CircularProgressIndicator()
                    estado.fotos.isEmpty() -> AvisoSemFotos(estado, acoes)
                    else -> AreaFoto(
                        foto = estado.fotoAtual,
                        aoAnterior = acoes.anterior,
                        aoProxima = acoes.proxima,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black),
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            FitaMiniaturas(
                fotos = estado.fotos,
                indice = estado.indice,
                aoEscolher = acoes.irPara,
                aoAnterior = acoes.anterior,
                aoProxima = acoes.proxima,
            )
        }
        BarraComandos(estado, acoes)
    }
}

// ---------------------------------------------------------------------- barra superior

@Composable
private fun BarraSuperior(estado: Estado, acoes: Acoes) {
    val pasta = estado.pasta
    Row(
        Modifier
            .fillMaxWidth()
            .height(52.dp)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedButton(
            onClick = acoes.abrirPastas,
            enabled = estado.temPermissao,
            border = BorderStroke(1.dp, Destaque.copy(alpha = 0.6f)),
        ) {
            Icon(Icones.Pasta, contentDescription = null, tint = Destaque, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
            Text("Local das fotos", color = Color.White)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                pasta?.nome ?: "Nenhuma pasta escolhida",
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (pasta != null && pasta.caminho.isNotBlank()) {
                Text(
                    pasta.caminho,
                    fontSize = 12.sp,
                    color = TextoSecundario,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (pasta != null) {
            Column(horizontalAlignment = Alignment.End) {
                Text(periodo(pasta.dataMin, pasta.dataMax), fontSize = 13.sp, color = TextoSecundario)
                Text(
                    contagem(pasta.quantidadeFotos, pasta.quantidadeVideos),
                    fontSize = 13.sp,
                    color = TextoSecundario,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------- painel de informações

@Composable
private fun PainelInfo(aberto: Boolean, detalhes: Detalhes?, aoAlternar: () -> Unit) {
    Row(Modifier.fillMaxHeight()) {
        AnimatedVisibility(
            visible = aberto,
            enter = expandHorizontally(),
            exit = shrinkHorizontally(),
        ) {
            Surface(
                color = Superficie,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .width(190.dp)
                    .fillMaxHeight()
                    .clickable(onClick = aoAlternar),
            ) {
                Column(
                    Modifier
                        .padding(12.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (detalhes == null) {
                        Text("Sem foto selecionada", color = TextoSecundario, fontSize = 13.sp)
                    } else {
                        ItemInfo("Data", detalhes.data)
                        ItemInfo("Local", detalhes.local ?: "Sem localização")
                        ItemInfo("Aparelho", detalhes.aparelho ?: "—")
                        ItemInfo("Resolução", detalhes.resolucao)
                        ItemInfo("Tamanho", detalhes.tamanho)
                        ItemInfo("Arquivo", detalhes.nomeArquivo)
                    }
                }
            }
        }
        if (!aberto) {
            BotaoIcone(Icones.Info, "Mostrar informações da foto", aoAlternar, cor = TextoSecundario)
        }
    }
}

@Composable
private fun ItemInfo(titulo: String, valor: String) {
    Column {
        Text(titulo.uppercase(), fontSize = 10.sp, color = Destaque, fontWeight = FontWeight.SemiBold)
        Text(valor, fontSize = 13.sp, color = Color.White)
    }
}

// ---------------------------------------------------------------------- foto central

@Composable
fun AreaFoto(
    foto: Foto?,
    aoAnterior: () -> Unit,
    aoProxima: () -> Unit,
    modifier: Modifier = Modifier,
    aoTocar: (() -> Unit)? = null,
) {
    val limite = with(LocalDensity.current) { 60.dp.toPx() }
    var arrasto by remember { mutableFloatStateOf(0f) }
    Box(
        modifier
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { arrasto = 0f },
                    onDragEnd = {
                        if (arrasto > limite) aoAnterior() else if (arrasto < -limite) aoProxima()
                        arrasto = 0f
                    },
                    onHorizontalDrag = { _, d -> arrasto += d },
                )
            }
            .then(if (aoTocar != null) Modifier.clickable(onClick = aoTocar) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (foto != null) {
            AsyncImage(
                model = foto.uri,
                contentDescription = foto.nomeArquivo,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

// ---------------------------------------------------------------------- fita de miniaturas

@Composable
private fun FitaMiniaturas(
    fotos: List<Foto>,
    indice: Int,
    aoEscolher: (Int) -> Unit,
    aoAnterior: () -> Unit,
    aoProxima: () -> Unit,
) {
    val passo = with(LocalDensity.current) { 44.dp.toPx() }
    var arrasto by remember { mutableFloatStateOf(0f) }
    Surface(
        color = Superficie,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .width(118.dp)
            .fillMaxHeight()
            .pointerInput(Unit) {
                // Deslizar para cima/baixo navega: cada "passo" troca uma foto.
                detectVerticalDragGestures(
                    onDragStart = { arrasto = 0f },
                    onVerticalDrag = { _, d ->
                        arrasto += d
                        while (arrasto <= -passo) {
                            aoProxima()
                            arrasto += passo
                        }
                        while (arrasto >= passo) {
                            aoAnterior()
                            arrasto -= passo
                        }
                    },
                )
            },
    ) {
        BoxWithConstraints(Modifier.padding(vertical = 6.dp)) {
            // 4 miniaturas normais + 1 com 35% a mais, com espaços entre elas.
            val altura = (maxHeight - 4 * 6.dp) / 5.35f
            Column(
                Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                for (deslocamento in -2..2) {
                    val i = indice + deslocamento
                    val foto = fotos.getOrNull(i)
                    val atual = deslocamento == 0
                    val h = if (atual) altura * 1.35f else altura
                    val w = if (atual) 108.dp else 86.dp
                    Box(
                        Modifier
                            .size(w, h)
                            .clip(RoundedCornerShape(8.dp))
                            .then(
                                if (atual && foto != null) {
                                    Modifier.border(3.dp, Destaque, RoundedCornerShape(8.dp))
                                } else {
                                    Modifier
                                },
                            )
                            .background(if (foto != null) SuperficieAlta else Color.Transparent)
                            .then(if (foto != null) Modifier.clickable { aoEscolher(i) } else Modifier),
                    ) {
                        if (foto != null) {
                            AsyncImage(
                                model = foto.uri,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(if (atual) 3.dp else 0.dp)
                                    .clip(RoundedCornerShape(6.dp)),
                            )
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------- barra de comandos

@Composable
private fun BarraComandos(estado: Estado, acoes: Acoes) {
    val temFotos = estado.fotos.isNotEmpty()
    Box(
        Modifier
            .fillMaxWidth()
            .height(64.dp)
            .padding(horizontal = 12.dp),
    ) {
        // Esquerda: posição e tempo da apresentação.
        Row(Modifier.align(Alignment.CenterStart), verticalAlignment = Alignment.CenterVertically) {
            if (temFotos) {
                Text(
                    "${estado.indice + 1} de ${estado.fotos.size}",
                    color = TextoSecundario,
                    fontSize = 13.sp,
                )
                Spacer(Modifier.width(8.dp))
            }
            TextButton(onClick = acoes.trocarIntervalo) {
                Icon(Icones.Relogio, contentDescription = null, modifier = Modifier.size(18.dp), tint = TextoSecundario)
                Spacer(Modifier.width(4.dp))
                Text("${estado.intervaloSeg} s", color = Color.White)
            }
        }

        // Centro: Anterior · Play/Pause · Próxima · Stop
        Row(
            Modifier.align(Alignment.Center),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            BotaoIcone(Icones.Anterior, "Foto anterior", acoes.anterior)
            BotaoIcone(
                if (estado.tocando) Icones.Pause else Icones.Play,
                if (estado.tocando) "Pausar apresentação" else "Iniciar apresentação",
                acoes.playPause,
                cor = Color(0xFF1B1000),
                fundo = Destaque,
                tamanho = 54.dp,
                tamanhoIcone = 30.dp,
            )
            BotaoIcone(Icones.Proxima, "Próxima foto", acoes.proxima)
            BotaoIcone(Icones.Stop, "Parar e voltar para a primeira foto", acoes.parar)
        }

        // Direita: Spotify · TV · Tela cheia
        Row(
            Modifier.align(Alignment.CenterEnd),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            BotaoIcone(
                Icones.Musica,
                "Abrir o Spotify",
                acoes.abrirSpotify,
                cor = Color.Black,
                fundo = VerdeSpotify,
                tamanho = 44.dp,
                tamanhoIcone = 24.dp,
            )
            val tv = estado.tv
            BotaoIcone(
                if (tv is EstadoTv.Conectada) Icones.Transmitindo else Icones.Transmitir,
                when (tv) {
                    is EstadoTv.Conectada -> "Ligado a ${tv.nome}"
                    is EstadoTv.Conectando -> "Conectando a ${tv.nome}..."
                    EstadoTv.Desconectada -> "Conectar à TV"
                },
                acoes.abrirTv,
                cor = when (tv) {
                    is EstadoTv.Conectada -> Destaque
                    is EstadoTv.Conectando -> Destaque.copy(alpha = 0.5f)
                    EstadoTv.Desconectada -> Color.White
                },
            )
            BotaoIcone(Icones.TelaCheia, "Tela cheia", acoes.telaCheia)
        }
    }
}

// ---------------------------------------------------------------------- avisos

@Composable
private fun AvisoPermissao(aoPedir: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(24.dp),
    ) {
        Text(
            "Para mostrar suas fotos, o app precisa de acesso às fotos do celular.",
            textAlign = TextAlign.Center,
            fontSize = 16.sp,
        )
        Button(onClick = aoPedir) { Text("Permitir acesso às fotos") }
    }
}

@Composable
private fun AvisoSemFotos(estado: Estado, acoes: Acoes) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(24.dp),
    ) {
        Text(
            if (estado.pastas.isEmpty()) "Nenhuma foto encontrada no celular." else "Toque em “Local das fotos” para escolher uma pasta.",
            textAlign = TextAlign.Center,
            fontSize = 16.sp,
        )
        if (estado.acessoParcial) {
            Text(
                "Você liberou só algumas fotos para o app.",
                color = TextoSecundario,
                fontSize = 13.sp,
            )
            OutlinedButton(onClick = acoes.escolherMaisFotos) { Text("Escolher mais fotos") }
        }
    }
}
