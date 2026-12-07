package mx.gotadevida.autenticacion.ui

import android.app.Activity
import android.provider.Settings
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import mx.gotadevida.R
import mx.gotadevida.core.designsystem.Bricolage
import mx.gotadevida.core.designsystem.Espacio
import mx.gotadevida.core.designsystem.GotaTema
import mx.gotadevida.core.designsystem.componentes.BotonPrincipal
import mx.gotadevida.core.designsystem.componentes.BotonSecundario
import mx.gotadevida.core.designsystem.componentes.Icono

/** Los ocho tipos, en el orden en que se leen en la cuadrícula. O− va primero: es el que se resalta. */
private val TIPOS = listOf("O−", "O+", "A−", "A+", "B−", "B+", "AB−", "AB+")

private const val ALFA_TENUE = 0.3f

/** Cuánto se encima la hoja blanca sobre el bloque rojo. */
private val ENCIMADO = 28.dp

@Composable
fun BienvenidaScreen(alCrearCuenta: () -> Unit, alIniciarSesion: () -> Unit) {
    val colores = GotaTema.colores
    var acepto by rememberSaveable { mutableStateOf(false) }
    var verAviso by rememberSaveable { mutableStateOf(false) }
    // En modo oscuro el rojo pleno deslumbra: se usa el rojo profundo del tema.
    val fondo = if (colores.esOscuro) colores.sangreSoft else colores.sangre
    val tinta = if (colores.esOscuro) colores.onSangreSoft else colores.onSangre
    IconosClarosEnBarraDeEstado()

    Column(
        Modifier
            .fillMaxSize()
            .background(colores.surface)
            .verticalScroll(rememberScrollState())
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(fondo)
                .statusBarsPadding()
                .padding(start = Espacio.x6, end = Espacio.x6, top = Espacio.x4, bottom = Espacio.x8 + ENCIMADO),
            verticalArrangement = Arrangement.spacedBy(Espacio.x6)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Espacio.x2)) {
                Icono(R.drawable.ic_gota, null, color = tinta, tamano = 26.dp)
                Text(
                    stringResource(R.string.app_name),
                    style = TextStyle(fontFamily = Bricolage, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp),
                    color = tinta
                )
            }
            TiposDeSangre(tinta)
            Text(
                stringResource(R.string.bienvenida_subtitulo),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold, lineHeight = 30.sp),
                color = tinta
            )
        }

        Column(
            Modifier
                .offset(y = -ENCIMADO)
                .fillMaxWidth()
                .background(colores.surface, RoundedCornerShape(topStart = ENCIMADO, topEnd = ENCIMADO))
                .navigationBarsPadding()
                .padding(start = Espacio.x6, end = Espacio.x6, top = Espacio.x8),
            verticalArrangement = Arrangement.spacedBy(Espacio.x6)
        ) {
            Punto(R.drawable.ic_campana, R.string.bienvenida_punto1_titulo, R.string.bienvenida_punto1_texto)
            Punto(R.drawable.ic_chat, R.string.bienvenida_punto2_titulo, R.string.bienvenida_punto2_texto)
            Punto(R.drawable.ic_escudo, R.string.bienvenida_punto3_titulo, R.string.bienvenida_punto3_texto)

            Column(verticalArrangement = Arrangement.spacedBy(Espacio.x2)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(value = acepto, role = Role.Checkbox, onValueChange = { acepto = it }),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(Espacio.x3)
                ) {
                    Checkbox(
                        checked = acepto,
                        onCheckedChange = null,
                        colors = CheckboxDefaults.colors(checkedColor = colores.sangre, uncheckedColor = colores.outlineStrong)
                    )
                    Text(stringResource(R.string.bienvenida_consentimiento), style = MaterialTheme.typography.bodyMedium)
                }
                TextButton(onClick = { verAviso = true }) {
                    Text(stringResource(R.string.bienvenida_leer_aviso), color = colores.info)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(Espacio.x3)) {
                BotonPrincipal(stringResource(R.string.bienvenida_crear_cuenta), alCrearCuenta, habilitado = acepto)
                BotonSecundario(stringResource(R.string.bienvenida_ya_tengo_cuenta), alIniciarSesion)
            }
        }
    }
    if (verAviso) DialogoAvisoPrivacidad(alCerrar = { verAviso = false })
}

/**
 * La cuadrícula de los ocho tipos de sangre. Al abrir aparecen uno por uno, tenues, y al final
 * O− se enciende junto al ejemplo: la idea de la app es avisar solo a quien es compatible.
 */
@Composable
private fun TiposDeSangre(tinta: Color) {
    val contexto = LocalContext.current
    val sinAnimacion = remember {
        Settings.Global.getFloat(contexto.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val alfas = remember { TIPOS.map { Animatable(0f) } }
    val alfaEjemplo = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (sinAnimacion) {
            alfas.forEachIndexed { i, a -> a.snapTo(if (i == 0) 1f else ALFA_TENUE) }
            alfaEjemplo.snapTo(1f)
            return@LaunchedEffect
        }
        alfas.forEachIndexed { i, a ->
            launch {
                delay(i * 70L)
                a.animateTo(ALFA_TENUE, tween(420))
            }
        }
        delay(TIPOS.size * 70L + 450L)
        launch { alfas.first().animateTo(1f, tween(520)) }
        alfaEjemplo.animateTo(1f, tween(520))
    }

    val ejemplo = stringResource(R.string.bienvenida_ejemplo)
    Column(
        modifier = Modifier.clearAndSetSemantics { contentDescription = ejemplo },
        verticalArrangement = Arrangement.spacedBy(Espacio.x3)
    ) {
        TIPOS.chunked(4).forEachIndexed { fila, tipos ->
            Row(Modifier.fillMaxWidth()) {
                tipos.forEachIndexed { columna, tipo ->
                    Text(
                        tipo,
                        modifier = Modifier
                            .weight(1f)
                            .graphicsLayer { alpha = alfas[fila * 4 + columna].value },
                        style = TextStyle(
                            fontFamily = Bricolage,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 36.sp,
                            lineHeight = 40.sp,
                            letterSpacing = (-1).sp
                        ),
                        color = tinta,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
        Text(
            ejemplo,
            modifier = Modifier.graphicsLayer { alpha = alfaEjemplo.value },
            style = MaterialTheme.typography.bodyMedium,
            color = tinta
        )
    }
}

@Composable
private fun Punto(@DrawableRes icono: Int, @StringRes titulo: Int, @StringRes texto: Int) {
    val colores = GotaTema.colores
    Row(horizontalArrangement = Arrangement.spacedBy(Espacio.x4)) {
        Icono(icono, null, color = colores.sangre, tamano = 24.dp)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(titulo), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(texto), style = MaterialTheme.typography.bodyMedium, color = colores.inkMuted)
        }
    }
}

/** Sobre el bloque rojo, los íconos de la barra de estado van en blanco; al salir se restauran. */
@Composable
private fun IconosClarosEnBarraDeEstado() {
    val vista = LocalView.current
    if (vista.isInEditMode) return
    DisposableEffect(vista) {
        val ventana = (vista.context as? Activity)?.window ?: return@DisposableEffect onDispose {}
        val controlador = WindowCompat.getInsetsController(ventana, vista)
        val antes = controlador.isAppearanceLightStatusBars
        controlador.isAppearanceLightStatusBars = false
        onDispose { controlador.isAppearanceLightStatusBars = antes }
    }
}
