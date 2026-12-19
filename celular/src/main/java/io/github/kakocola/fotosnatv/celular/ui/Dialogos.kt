package io.github.kakocola.fotosnatv.celular.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import io.github.kakocola.fotosnatv.celular.dados.Pasta
import io.github.kakocola.fotosnatv.celular.rede.Alvo
import io.github.kakocola.fotosnatv.celular.rede.EstadoTv
import kotlinx.coroutines.launch

// ---------------------------------------------------------------------- escolher pasta

@Composable
fun SeletorPasta(
    pastas: List<Pasta>,
    atual: Pasta?,
    aoEscolher: (Pasta) -> Unit,
    aoFechar: () -> Unit,
) {
    Dialog(onDismissRequest = aoFechar, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            color = Fundo,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.92f),
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Local das fotos", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    BotaoIcone(Icones.Fechar, "Fechar", aoFechar)
                }
                Spacer(Modifier.height(8.dp))
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(150.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(pastas, key = { it.id }) { p ->
                        val escolhida = p.id == atual?.id
                        Column(
                            Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { aoEscolher(p) }
                                .padding(4.dp),
                        ) {
                            AsyncImage(
                                model = p.capa,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1.4f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(SuperficieAlta)
                                    .then(
                                        if (escolhida) Modifier.border(3.dp, Destaque, RoundedCornerShape(10.dp)) else Modifier,
                                    ),
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                p.nome,
                                fontWeight = FontWeight.SemiBold,
                                color = if (escolhida) Destaque else Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                contagem(p.quantidadeFotos, p.quantidadeVideos),
                                fontSize = 12.sp,
                                color = TextoSecundario,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------- conectar à TV

@Composable
fun DialogoTv(
    estadoTv: EstadoTv,
    tvsEncontradas: List<Alvo>,
    bateriaSemRestricao: Boolean,
    aoConectar: (Alvo) -> Unit,
    aoBuscarCodigo: suspend (String) -> Alvo?,
    aoDesconectar: () -> Unit,
    aoLiberarBateria: () -> Unit,
    aoFechar: () -> Unit,
) {
    val escopo = rememberCoroutineScope()
    var codigo by remember { mutableStateOf("") }
    var buscando by remember { mutableStateOf(false) }
    var erro by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = aoFechar, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            color = Fundo,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .width(560.dp)
                .fillMaxHeight(0.94f),
        ) {
            Column(
                Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Conectar à TV", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    BotaoIcone(Icones.Fechar, "Fechar", aoFechar)
                }

                when (estadoTv) {
                    is EstadoTv.Conectada -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icones.Transmitindo, null, tint = Destaque)
                        Spacer(Modifier.width(8.dp))
                        Text("Ligado a ${estadoTv.nome}", modifier = Modifier.weight(1f))
                        OutlinedButton(onClick = aoDesconectar) { Text("Desconectar") }
                    }
                    is EstadoTv.Conectando -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (estadoTv.tentativa > 1) {
                                "Tentando falar com ${estadoTv.nome} (tentativa ${estadoTv.tentativa})..."
                            } else {
                                "Conectando a ${estadoTv.nome}..."
                            },
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = aoDesconectar) { Text("Cancelar") }
                    }
                    EstadoTv.Desconectada -> Text(
                        "Abra o app Fotos na TV no Fire TV Stick. Ele aparece aqui sozinho.",
                        color = TextoSecundario,
                    )
                }

                Text("TVs encontradas no Wi-Fi", fontWeight = FontWeight.SemiBold)
                if (tvsEncontradas.isEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Procurando...", color = TextoSecundario)
                    }
                } else {
                    for (tv in tvsEncontradas) {
                        val ligada = (estadoTv as? EstadoTv.Conectada)?.host == tv.host
                        Surface(
                            color = if (ligada) Destaque.copy(alpha = 0.18f) else Superficie,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    aoConectar(tv)
                                },
                        ) {
                            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icones.Transmitir, null, tint = if (ligada) Destaque else Color.White)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(tv.nome, fontWeight = FontWeight.SemiBold)
                                    Text(tv.host, fontSize = 12.sp, color = TextoSecundario)
                                }
                                if (ligada) Text("Ligado", color = Destaque)
                            }
                        }
                    }
                }

                Text("A TV não apareceu?", fontWeight = FontWeight.SemiBold)
                Text(
                    "Digite o código de 4 dígitos que aparece na tela da TV.",
                    color = TextoSecundario,
                    fontSize = 13.sp,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = codigo,
                        onValueChange = { novo -> codigo = novo.filter { it.isDigit() || it == '.' }.take(15) },
                        label = { Text("Código da TV") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(10.dp))
                    Button(
                        enabled = !buscando && codigo.length >= 4,
                        onClick = {
                            buscando = true
                            erro = null
                            escopo.launch {
                                val achada = aoBuscarCodigo(codigo)
                                buscando = false
                                if (achada != null) {
                                    aoConectar(achada)
                                } else {
                                    erro = "Não achei uma TV com esse código. Confira se o celular e o Fire TV estão no mesmo Wi-Fi."
                                }
                            }
                        },
                    ) {
                        if (buscando) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.Black)
                        } else {
                            Text("Buscar")
                        }
                    }
                }
                erro?.let { Text(it, color = Color(0xFFFF6B6B), fontSize = 13.sp) }

                if (!bateriaSemRestricao) {
                    Surface(color = Superficie, shape = RoundedCornerShape(10.dp)) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Para a apresentação não parar com a tela apagada", fontWeight = FontWeight.SemiBold)
                            Text(
                                "O celular economiza bateria fechando apps. Libere este app para rodar sem restrições.",
                                color = TextoSecundario,
                                fontSize = 13.sp,
                            )
                            OutlinedButton(onClick = aoLiberarBateria) { Text("Liberar bateria do app") }
                        }
                    }
                }
            }
        }
    }
}
