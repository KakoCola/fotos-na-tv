package io.github.kakocola.fotosnatv.celular.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Ícones do Material Design (licença Apache 2.0), desenhados a partir do
 * caminho vetorial, para não depender da biblioteca grande de ícones.
 */
object Icones {
    private fun icone(nome: String, vararg caminhos: String): ImageVector {
        val b = ImageVector.Builder(
            name = nome,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        )
        for (c in caminhos) {
            b.addPath(pathData = addPathNodes(c), fill = SolidColor(Color.Black))
        }
        return b.build()
    }

    val Play = icone("play", "M8,5v14l11,-7z")
    val Pause = icone("pause", "M6,19h4L10,5L6,5v14zM14,5v14h4L18,5h-4z")
    val Stop = icone("stop", "M6,6h12v12H6z")
    val Anterior = icone("anterior", "M6,6h2v12L6,18zM9.5,12l8.5,6L18,6z")
    val Proxima = icone("proxima", "M6,18l8.5,-6L6,6v12zM16,6v12h2V6h-2z")
    val Transmitir = icone(
        "transmitir",
        "M21,3L3,3c-1.1,0 -2,0.9 -2,2v3h2L3,5h18v14h-7v2h7c1.1,0 2,-0.9 2,-2L23,5c0,-1.1 -0.9,-2 -2,-2zM1,18v3h3c0,-1.66 -1.34,-3 -3,-3zM1,14v2c2.76,0 5,2.24 5,5h2c0,-3.87 -3.13,-7 -7,-7zM1,10v2c4.97,0 9,4.03 9,9h2c0,-6.08 -4.93,-11 -11,-11z",
    )
    val Transmitindo = icone(
        "transmitindo",
        "M1,18v3h3c0,-1.66 -1.34,-3 -3,-3zM1,14v2c2.76,0 5,2.24 5,5h2c0,-3.87 -3.13,-7 -7,-7zM19,7L5,7v1.63c3.96,1.28 7.09,4.41 8.37,8.37L19,17L19,7zM1,10v2c4.97,0 9,4.03 9,9h2c0,-6.08 -4.93,-11 -11,-11zM21,3L3,3c-1.1,0 -2,0.9 -2,2v3h2L3,5h18v14h-7v2h7c1.1,0 2,-0.9 2,-2L23,5c0,-1.1 -0.9,-2 -2,-2z",
    )
    val TelaCheia = icone(
        "tela_cheia",
        "M7,14L5,14v5h5v-2L7,17v-3zM5,10h2L7,7h3L10,5L5,5v5zM17,17h-3v2h5v-5h-2v3zM14,5v2h3v3h2L19,5h-5z",
    )
    val SairTelaCheia = icone(
        "sair_tela_cheia",
        "M5,16h3v3h2v-5L5,14v2zM8,8L5,8v2h5L10,5L8,5v3zM14,19h2v-3h3v-2h-5v5zM16,5v3h3v2h-5L14,5h2z",
    )
    val Pasta = icone(
        "pasta",
        "M10,4H4c-1.1,0 -1.99,0.9 -1.99,2L2,18c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V8c0,-1.1 -0.9,-2 -2,-2h-8l-2,-2z",
    )
    val Musica = icone(
        "musica",
        "M12,3v10.55c-0.59,-0.34 -1.27,-0.55 -2,-0.55 -2.21,0 -4,1.79 -4,4s1.79,4 4,4 4,-1.79 4,-4V7h4V3h-6z",
    )
    val Info = icone(
        "info",
        "M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2zM13,17h-2v-6h2v6zM13,9h-2L11,7h2v2z",
    )
    val Voltar = icone("voltar", "M20,11H7.83l5.59,-5.59L12,4l-8,8 8,8 1.41,-1.41L7.83,13H20v-2z")
    val Fechar = icone(
        "fechar",
        "M19,6.41L17.59,5 12,10.59 6.41,5 5,6.41 10.59,12 5,17.59 6.41,19 12,13.41 17.59,19 19,17.59 13.41,12z",
    )
    val Esquerda = icone("esquerda", "M15.41,7.41L14,6l-6,6 6,6 1.41,-1.41L10.83,12z")
    val Relogio = icone(
        "relogio",
        "M11.99,2C6.47,2 2,6.48 2,12s4.47,10 9.99,10C17.52,22 22,17.52 22,12S17.52,2 11.99,2zM12,20c-4.42,0 -8,-3.58 -8,-8s3.58,-8 8,-8 8,3.58 8,8 -3.58,8 -8,8zM12.5,7H11v6l5.25,3.15 0.75,-1.23 -4.5,-2.67z",
    )
}
