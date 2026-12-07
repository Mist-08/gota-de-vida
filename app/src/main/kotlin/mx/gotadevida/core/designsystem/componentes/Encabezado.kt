package mx.gotadevida.core.designsystem.componentes

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import mx.gotadevida.R
import mx.gotadevida.core.designsystem.Espacio
import mx.gotadevida.core.designsystem.GotaTema

/** Cuánto se encima la hoja de contenido sobre el bloque rojo. */
val EncimadoHoja = 28.dp

/** Colores del bloque rojo: rojo pleno en modo claro y rojo profundo en modo oscuro. */
object ColoresEncabezado {
    val fondo: Color
        @Composable get() = GotaTema.colores.let { if (it.esOscuro) it.sangreSoft else it.sangre }

    val tinta: Color
        @Composable get() = GotaTema.colores.let { if (it.esOscuro) it.onSangreSoft else it.onSangre }
}

/**
 * Plantilla de las pantallas principales, con el mismo lenguaje que la bienvenida:
 * un bloque rojo con el título y, encima, una hoja clara con el contenido.
 *
 * @param antesDelTitulo texto pequeño sobre el título (por ejemplo "Hola,").
 * @param enEncabezado contenido extra dentro del bloque rojo, debajo del título.
 * @param conDesplazamiento false cuando el contenido ya se desplaza solo (listas o chat).
 */
@Composable
fun PantallaConEncabezado(
    titulo: String,
    modifier: Modifier = Modifier,
    antesDelTitulo: String? = null,
    alRegresar: (() -> Unit)? = null,
    acciones: @Composable RowScope.() -> Unit = {},
    enEncabezado: @Composable ColumnScope.() -> Unit = {},
    conDesplazamiento: Boolean = true,
    alineacion: Alignment.Horizontal = Alignment.Start,
    contenido: @Composable ColumnScope.() -> Unit
) {
    val colores = GotaTema.colores
    val tinta = ColoresEncabezado.tinta
    Column(
        modifier
            .fillMaxSize()
            .background(colores.surface)
            .then(if (conDesplazamiento) Modifier.verticalScroll(rememberScrollState()) else Modifier)
            .imePadding()
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(ColoresEncabezado.fondo)
                .statusBarsPadding()
                .padding(start = Espacio.x4, end = Espacio.x4, bottom = Espacio.x6 + EncimadoHoja),
            verticalArrangement = Arrangement.spacedBy(Espacio.x2)
        ) {
            CompositionLocalProvider(LocalContentColor provides tinta) {
                Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (alRegresar != null) {
                        IconButton(onClick = alRegresar) {
                            Icono(R.drawable.ic_atras, stringResource(R.string.accion_regresar), color = tinta)
                        }
                    }
                    Box(Modifier.weight(1f))
                    acciones()
                }
                Column(Modifier.padding(horizontal = Espacio.x2), verticalArrangement = Arrangement.spacedBy(Espacio.x1)) {
                    antesDelTitulo?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = tinta.copy(alpha = 0.85f)) }
                    Text(
                        titulo,
                        style = MaterialTheme.typography.headlineLarge,
                        color = tinta,
                        modifier = Modifier.semantics { heading() }
                    )
                    enEncabezado()
                }
            }
        }
        Column(
            Modifier
                .offset(y = -EncimadoHoja)
                .fillMaxWidth()
                .then(if (conDesplazamiento) Modifier else Modifier.weight(1f))
                .background(colores.surface, RoundedCornerShape(topStart = EncimadoHoja, topEnd = EncimadoHoja))
                .navigationBarsPadding()
                .padding(start = Espacio.x6, end = Espacio.x6, top = Espacio.x6, bottom = Espacio.x4),
            verticalArrangement = Arrangement.spacedBy(Espacio.x4),
            horizontalAlignment = alineacion,
            content = contenido
        )
    }
}

/** Barra roja compacta para pantallas que no se desplazan como página (el chat). */
@Composable
fun BarraRoja(titulo: String, alRegresar: () -> Unit) {
    val tinta = ColoresEncabezado.tinta
    Row(
        Modifier
            .fillMaxWidth()
            .background(ColoresEncabezado.fondo)
            .statusBarsPadding()
            .height(64.dp)
            .padding(horizontal = Espacio.x2),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Espacio.x1)
    ) {
        IconButton(onClick = alRegresar) {
            Icono(R.drawable.ic_atras, stringResource(R.string.accion_regresar), color = tinta)
        }
        Text(titulo, style = MaterialTheme.typography.titleLarge, color = tinta, modifier = Modifier.semantics { heading() })
    }
}
