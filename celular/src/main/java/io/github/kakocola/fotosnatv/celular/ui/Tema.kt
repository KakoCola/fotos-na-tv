package io.github.kakocola.fotosnatv.celular.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Cor de destaque única (laranja), usada só no que está ativo. */
val Destaque = Color(0xFFFF9F43)
val Fundo = Color(0xFF0E0E10)
val Superficie = Color(0xFF1A1A1E)
val SuperficieAlta = Color(0xFF26262B)
val TextoSecundario = Color(0xFFB0B0B8)
val VerdeSpotify = Color(0xFF1DB954)

private val esquema = darkColorScheme(
    primary = Destaque,
    onPrimary = Color(0xFF1B1000),
    secondary = Destaque,
    background = Fundo,
    onBackground = Color.White,
    surface = Superficie,
    onSurface = Color.White,
    surfaceVariant = SuperficieAlta,
    onSurfaceVariant = TextoSecundario,
    surfaceContainer = Superficie,
    surfaceContainerHigh = SuperficieAlta,
    surfaceContainerHighest = SuperficieAlta,
)

@Composable
fun TemaFotos(conteudo: @Composable () -> Unit) {
    MaterialTheme(colorScheme = esquema, content = conteudo)
}
