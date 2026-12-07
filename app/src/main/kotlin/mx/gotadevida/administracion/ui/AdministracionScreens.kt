package mx.gotadevida.administracion.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import mx.gotadevida.R
import mx.gotadevida.administracion.viewmodel.CampoCuentaHospital
import mx.gotadevida.administracion.viewmodel.CampoHospital
import mx.gotadevida.administracion.viewmodel.CampoRegla
import mx.gotadevida.administracion.viewmodel.DonadoresAdminViewModel
import mx.gotadevida.administracion.viewmodel.EditarHospitalViewModel
import mx.gotadevida.administracion.viewmodel.HospitalesAdminViewModel
import mx.gotadevida.administracion.viewmodel.ReglasAdminViewModel
import mx.gotadevida.autenticacion.ui.texto
import mx.gotadevida.core.designsystem.Espacio
import mx.gotadevida.core.designsystem.GotaTema
import mx.gotadevida.core.designsystem.Radio
import mx.gotadevida.core.designsystem.componentes.BarraRoja
import mx.gotadevida.core.designsystem.componentes.BarraSuperior
import mx.gotadevida.core.designsystem.componentes.BotonPrincipal
import mx.gotadevida.core.designsystem.componentes.BotonSecundario
import mx.gotadevida.core.designsystem.componentes.BotonTexto
import mx.gotadevida.core.designsystem.componentes.CampoTexto
import mx.gotadevida.core.designsystem.componentes.ColoresEncabezado
import mx.gotadevida.core.designsystem.componentes.EstadoVacio
import mx.gotadevida.core.designsystem.componentes.MensajeError
import mx.gotadevida.core.designsystem.componentes.PantallaConEncabezado
import mx.gotadevida.core.designsystem.componentes.texto

/** Pantalla con desplazamiento, barra para regresar y título: la base de todas las de administración. */
@Composable
private fun PantallaAdmin(titulo: String, alRegresar: () -> Unit, contenido: @Composable ColumnScope.() -> Unit) =
    PantallaConEncabezado(titulo = titulo, alRegresar = alRegresar, contenido = contenido)

/** Renglón que se puede tocar, con título y detalle. */
@Composable
private fun Renglon(titulo: String, detalle: String?, alPulsar: (() -> Unit)? = null, accion: @Composable () -> Unit = {}) {
    val colores = GotaTema.colores
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colores.surfaceSunken, Radio.lg)
            .then(if (alPulsar != null) Modifier.clickable(role = Role.Button, onClick = alPulsar) else Modifier)
            .padding(Espacio.x4),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(titulo, style = MaterialTheme.typography.titleMedium)
            detalle?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = colores.inkMuted) }
        }
        accion()
    }
}

/** Pide confirmar antes de borrar algo que no se puede deshacer. */
@Composable
private fun ConfirmarBorrado(titulo: String, texto: String, alConfirmar: () -> Unit, alCancelar: () -> Unit) {
    AlertDialog(
        onDismissRequest = alCancelar,
        title = { Text(titulo) },
        text = { Text(texto) },
        confirmButton = {
            TextButton(onClick = alConfirmar) { Text(stringResource(R.string.admin_eliminar), color = GotaTema.colores.error) }
        },
        dismissButton = { TextButton(onClick = alCancelar) { Text(stringResource(R.string.accion_cancelar)) } }
    )
}

/** Pide la contraseña nueva de una cuenta. Mínimo 8 caracteres, igual que al registrarse. */
@Composable
private fun DialogoNuevaContrasena(nombre: String, alGuardar: (String) -> Unit, alCancelar: () -> Unit) {
    var contrasena by rememberSaveable { mutableStateOf("") }
    var corta by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = alCancelar,
        title = { Text(stringResource(R.string.admin_nueva_contrasena)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Espacio.x3)) {
                Text(stringResource(R.string.admin_nueva_contrasena_texto, nombre), style = MaterialTheme.typography.bodyMedium)
                CampoTexto(
                    contrasena,
                    {
                        contrasena = it
                        corta = false
                    },
                    stringResource(R.string.campo_contrasena),
                    ayuda = stringResource(R.string.campo_contrasena_ayuda),
                    error = if (corta) stringResource(R.string.error_password_corta) else null,
                    tipoTeclado = KeyboardType.Password,
                    accionTeclado = ImeAction.Done,
                    esContrasena = true
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { if (contrasena.length < 8) corta = true else alGuardar(contrasena) }) {
                Text(stringResource(R.string.admin_guardar))
            }
        },
        dismissButton = { TextButton(onClick = alCancelar) { Text(stringResource(R.string.accion_cancelar)) } }
    )
}

@Composable
private fun AvisoContrasena(nombre: String?) {
    nombre?.let {
        Text(
            stringResource(R.string.admin_contrasena_cambiada, it),
            color = GotaTema.colores.vida,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun Cargando() {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) { CircularProgressIndicator() }
}

// ---------- Menú ----------

@Composable
fun AdministracionScreen(alRegresar: () -> Unit, alHospitales: () -> Unit, alReglas: () -> Unit, alDonadores: () -> Unit) {
    PantallaAdmin(stringResource(R.string.admin_titulo), alRegresar) {
        Text(
            stringResource(R.string.admin_subtitulo),
            style = MaterialTheme.typography.bodyLarge,
            color = GotaTema.colores.inkMuted
        )
        Renglon(stringResource(R.string.admin_hospitales), stringResource(R.string.admin_hospitales_detalle), alHospitales)
        Renglon(stringResource(R.string.admin_reglas), stringResource(R.string.admin_reglas_detalle), alReglas)
        Renglon(stringResource(R.string.admin_donadores), stringResource(R.string.admin_donadores_detalle), alDonadores)
    }
}

// ---------- Hospitales ----------

@Composable
fun HospitalesAdminScreen(
    alRegresar: () -> Unit,
    alAbrir: (String) -> Unit,
    alAgregar: () -> Unit,
    viewModel: HospitalesAdminViewModel = hiltViewModel()
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.actualizar() }
    PantallaAdmin(stringResource(R.string.admin_hospitales), alRegresar) {
        BotonPrincipal(stringResource(R.string.admin_agregar_hospital), alPulsar = alAgregar)
        estado.fallo?.let { MensajeError(it.texto()) }
        when {
            estado.cargando -> Cargando()

            estado.hospitales.isEmpty() -> EstadoVacio(stringResource(R.string.admin_sin_hospitales), R.drawable.ic_info)

            else -> estado.hospitales.forEach { h ->
                Renglon(h.nombre, "${h.municipio} · ${h.direccion}", { alAbrir(h.id) })
            }
        }
    }
}

@Composable
fun EditarHospitalScreen(alRegresar: () -> Unit, viewModel: EditarHospitalViewModel = hiltViewModel()) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    var confirmarHospital by rememberSaveable { mutableStateOf(false) }
    var cuentaPorQuitar by rememberSaveable { mutableStateOf<String?>(null) }
    var cuentaContrasena by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(estado.eliminado) { if (estado.eliminado) alRegresar() }

    val titulo = if (estado.esNuevo) R.string.admin_nuevo_hospital else R.string.admin_editar_hospital
    PantallaAdmin(stringResource(titulo), alRegresar) {
        if (estado.cargando) Cargando()
        val error = stringResource(R.string.admin_dato_invalido)
        fun errorDe(c: CampoHospital) = if (c in estado.camposInvalidos) error else null
        CampoTexto(
            estado.campo(CampoHospital.NOMBRE),
            { viewModel.onCampo(CampoHospital.NOMBRE, it) },
            stringResource(R.string.admin_campo_nombre),
            error = errorDe(CampoHospital.NOMBRE)
        )
        CampoTexto(
            estado.campo(CampoHospital.DIRECCION),
            { viewModel.onCampo(CampoHospital.DIRECCION, it) },
            stringResource(R.string.admin_campo_direccion),
            error = errorDe(CampoHospital.DIRECCION)
        )
        CampoTexto(
            estado.campo(CampoHospital.MUNICIPIO),
            { viewModel.onCampo(CampoHospital.MUNICIPIO, it) },
            stringResource(R.string.admin_campo_municipio),
            error = errorDe(CampoHospital.MUNICIPIO)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Espacio.x2)) {
            CampoTexto(
                estado.campo(CampoHospital.LATITUD),
                { viewModel.onCampo(CampoHospital.LATITUD, it) },
                stringResource(R.string.admin_campo_latitud),
                modifier = Modifier.weight(1f),
                error = errorDe(CampoHospital.LATITUD),
                tipoTeclado = KeyboardType.Decimal
            )
            CampoTexto(
                estado.campo(CampoHospital.LONGITUD),
                { viewModel.onCampo(CampoHospital.LONGITUD, it) },
                stringResource(R.string.admin_campo_longitud),
                modifier = Modifier.weight(1f),
                error = errorDe(CampoHospital.LONGITUD),
                tipoTeclado = KeyboardType.Decimal
            )
        }
        Text(
            stringResource(R.string.admin_ayuda_coordenadas),
            style = MaterialTheme.typography.bodyMedium,
            color = GotaTema.colores.inkMuted
        )
        CampoTexto(
            estado.campo(CampoHospital.TELEFONO),
            { viewModel.onCampo(CampoHospital.TELEFONO, it) },
            stringResource(R.string.admin_campo_telefono),
            tipoTeclado = KeyboardType.Phone,
            accionTeclado = ImeAction.Done
        )
        estado.fallo?.let { MensajeError(it.texto()) }
        if (estado.guardado) {
            Text(stringResource(R.string.admin_guardado), color = GotaTema.colores.vida, style = MaterialTheme.typography.bodyMedium)
        }
        BotonPrincipal(stringResource(R.string.admin_guardar), alPulsar = viewModel::guardar, cargando = estado.guardando)

        val id = estado.hospitalId
        if (id != null) {
            Text(
                stringResource(R.string.admin_cuentas),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() }
            )
            if (estado.cuentas.isEmpty()) {
                EstadoVacio(stringResource(R.string.admin_sin_cuentas), R.drawable.ic_persona)
            }
            AvisoContrasena(estado.contrasenaCambiadaDe)
            estado.cuentas.forEach { c ->
                Renglon(c.nombre, c.email) {
                    Column(horizontalAlignment = Alignment.End) {
                        BotonTexto(stringResource(R.string.admin_contrasena), alPulsar = { cuentaContrasena = c.id })
                        BotonTexto(stringResource(R.string.admin_quitar), alPulsar = { cuentaPorQuitar = c.id }, peligroso = true)
                    }
                }
            }
            Text(stringResource(R.string.admin_agregar_cuenta), style = MaterialTheme.typography.titleMedium)
            CampoTexto(
                estado.cuenta(CampoCuentaHospital.NOMBRE),
                { viewModel.onCuenta(CampoCuentaHospital.NOMBRE, it) },
                stringResource(R.string.campo_nombre),
                error = estado.erroresCuenta[CampoCuentaHospital.NOMBRE]?.texto()
            )
            CampoTexto(
                estado.cuenta(CampoCuentaHospital.EMAIL),
                { viewModel.onCuenta(CampoCuentaHospital.EMAIL, it) },
                stringResource(R.string.campo_correo),
                error = estado.erroresCuenta[CampoCuentaHospital.EMAIL]?.texto(),
                tipoTeclado = KeyboardType.Email
            )
            CampoTexto(
                estado.cuenta(CampoCuentaHospital.PASSWORD),
                { viewModel.onCuenta(CampoCuentaHospital.PASSWORD, it) },
                stringResource(R.string.campo_contrasena),
                ayuda = stringResource(R.string.campo_contrasena_ayuda),
                error = estado.erroresCuenta[CampoCuentaHospital.PASSWORD]?.texto(),
                tipoTeclado = KeyboardType.Password,
                accionTeclado = ImeAction.Done,
                alConfirmar = viewModel::agregarCuenta,
                esContrasena = true
            )
            BotonSecundario(stringResource(R.string.admin_crear_cuenta), alPulsar = viewModel::agregarCuenta)
            BotonTexto(stringResource(R.string.admin_eliminar_hospital), alPulsar = { confirmarHospital = true }, peligroso = true)
        }
    }

    if (confirmarHospital) {
        ConfirmarBorrado(
            stringResource(R.string.admin_eliminar_hospital),
            stringResource(R.string.admin_eliminar_hospital_texto),
            alConfirmar = {
                confirmarHospital = false
                viewModel.eliminar()
            },
            alCancelar = { confirmarHospital = false }
        )
    }
    cuentaContrasena?.let { cuentaId ->
        DialogoNuevaContrasena(
            nombre = estado.cuentas.firstOrNull { it.id == cuentaId }?.nombre.orEmpty(),
            alGuardar = {
                cuentaContrasena = null
                viewModel.restablecerContrasena(cuentaId, it)
            },
            alCancelar = { cuentaContrasena = null }
        )
    }
    cuentaPorQuitar?.let { cuentaId ->
        ConfirmarBorrado(
            stringResource(R.string.admin_quitar_cuenta),
            stringResource(R.string.admin_quitar_cuenta_texto),
            alConfirmar = {
                cuentaPorQuitar = null
                viewModel.quitarCuenta(cuentaId)
            },
            alCancelar = { cuentaPorQuitar = null }
        )
    }
}

// ---------- Reglas ----------

@Composable
fun ReglasAdminScreen(alRegresar: () -> Unit, viewModel: ReglasAdminViewModel = hiltViewModel()) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    PantallaAdmin(stringResource(R.string.admin_reglas), alRegresar) {
        if (estado.cargando) {
            Cargando()
            return@PantallaAdmin
        }
        val error = stringResource(R.string.admin_dato_invalido)
        listOf(
            CampoRegla.EDAD_MINIMA to R.string.admin_regla_edad_minima,
            CampoRegla.EDAD_MAXIMA to R.string.admin_regla_edad_maxima,
            CampoRegla.PESO_MINIMO to R.string.admin_regla_peso,
            CampoRegla.DIAS_ENTRE_DONACIONES to R.string.admin_regla_dias,
            CampoRegla.AYUNO_MINIMO to R.string.admin_regla_ayuno_min,
            CampoRegla.AYUNO_MAXIMO to R.string.admin_regla_ayuno_max,
            CampoRegla.MESES_TATUAJE to R.string.admin_regla_tatuaje
        ).forEach { (campo, etiqueta) ->
            CampoTexto(
                estado.campo(campo),
                { viewModel.onCampo(campo, it) },
                stringResource(etiqueta),
                error = if (campo in estado.camposInvalidos) error else null,
                tipoTeclado = if (campo == CampoRegla.PESO_MINIMO) KeyboardType.Decimal else KeyboardType.Number
            )
        }
        CampoTexto(
            estado.requisitos,
            viewModel::onRequisitos,
            stringResource(R.string.admin_regla_requisitos),
            ayuda = stringResource(R.string.admin_regla_requisitos_ayuda),
            accionTeclado = ImeAction.Default
        )
        estado.fallo?.let { MensajeError(it.texto()) }
        if (estado.guardado) {
            Text(stringResource(R.string.admin_guardado), color = GotaTema.colores.vida, style = MaterialTheme.typography.bodyMedium)
        }
        BotonPrincipal(stringResource(R.string.admin_guardar), alPulsar = viewModel::guardar, cargando = estado.guardando)
    }
}

// ---------- Donadores ----------

@Composable
fun DonadoresAdminScreen(alRegresar: () -> Unit, viewModel: DonadoresAdminViewModel = hiltViewModel()) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    var porEliminar by rememberSaveable { mutableStateOf<String?>(null) }
    var paraContrasena by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { viewModel.actualizar() }
    PantallaAdmin(stringResource(R.string.admin_donadores), alRegresar) {
        estado.fallo?.let { MensajeError(it.texto()) }
        when {
            estado.cargando -> Cargando()

            estado.donadores.isEmpty() -> EstadoVacio(stringResource(R.string.admin_sin_donadores), R.drawable.ic_persona)

            else -> {
                Text(
                    pluralStringResource(R.plurals.admin_total_donadores, estado.donadores.size, estado.donadores.size),
                    style = MaterialTheme.typography.bodyMedium,
                    color = GotaTema.colores.inkMuted
                )
                AvisoContrasena(estado.contrasenaCambiadaDe)
                estado.donadores.forEach { d ->
                    Renglon(d.nombre, d.email) {
                        Column(horizontalAlignment = Alignment.End) {
                            BotonTexto(stringResource(R.string.admin_contrasena), alPulsar = { paraContrasena = d.id })
                            BotonTexto(stringResource(R.string.admin_eliminar), alPulsar = { porEliminar = d.id }, peligroso = true)
                        }
                    }
                }
            }
        }
    }
    paraContrasena?.let { id ->
        DialogoNuevaContrasena(
            nombre = estado.donadores.firstOrNull { it.id == id }?.nombre.orEmpty(),
            alGuardar = {
                paraContrasena = null
                viewModel.restablecerContrasena(id, it)
            },
            alCancelar = { paraContrasena = null }
        )
    }
    porEliminar?.let { id ->
        ConfirmarBorrado(
            stringResource(R.string.admin_eliminar_donador),
            stringResource(R.string.admin_eliminar_donador_texto),
            alConfirmar = {
                porEliminar = null
                viewModel.eliminar(id)
            },
            alCancelar = { porEliminar = null }
        )
    }
}
