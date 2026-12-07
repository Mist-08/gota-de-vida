package mx.gotadevida.administracion.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mx.gotadevida.administracion.entity.CuentaAdmin
import mx.gotadevida.administracion.entity.DatosHospital
import mx.gotadevida.administracion.entity.HospitalAdmin
import mx.gotadevida.administracion.entity.NuevaCuentaHospital
import mx.gotadevida.administracion.entity.ReglasAdmin
import mx.gotadevida.administracion.repository.AdministracionRepository
import mx.gotadevida.autenticacion.entity.ErrorCampo
import mx.gotadevida.autenticacion.service.ValidadorCuenta
import mx.gotadevida.core.network.FalloApp
import mx.gotadevida.core.network.Resultado

// ---------- Lista de hospitales ----------

data class HospitalesAdminUiState(
    val hospitales: List<HospitalAdmin> = emptyList(),
    val cargando: Boolean = true,
    val fallo: FalloApp? = null
)

@HiltViewModel
class HospitalesAdminViewModel @Inject constructor(private val repositorio: AdministracionRepository) : ViewModel() {
    private val _estado = MutableStateFlow(HospitalesAdminUiState())
    val estado: StateFlow<HospitalesAdminUiState> = _estado.asStateFlow()

    fun actualizar() {
        viewModelScope.launch {
            when (val r = repositorio.hospitales()) {
                is Resultado.Exito -> _estado.update { it.copy(hospitales = r.valor, cargando = false, fallo = null) }
                is Resultado.Fallo -> _estado.update { it.copy(cargando = false, fallo = r.fallo) }
            }
        }
    }
}

// ---------- Crear / editar un hospital y sus cuentas ----------

enum class CampoHospital { NOMBRE, DIRECCION, MUNICIPIO, LATITUD, LONGITUD, TELEFONO }

enum class CampoCuentaHospital { NOMBRE, EMAIL, PASSWORD }

data class EditarHospitalUiState(
    val hospitalId: String? = null,
    val campos: Map<CampoHospital, String> = emptyMap(),
    val camposInvalidos: Set<CampoHospital> = emptySet(),
    val cuentas: List<CuentaAdmin> = emptyList(),
    val nuevaCuenta: Map<CampoCuentaHospital, String> = emptyMap(),
    val erroresCuenta: Map<CampoCuentaHospital, ErrorCampo> = emptyMap(),
    val cargando: Boolean = false,
    val guardando: Boolean = false,
    val guardado: Boolean = false,
    val eliminado: Boolean = false,
    val contrasenaCambiadaDe: String? = null,
    val fallo: FalloApp? = null
) {
    val esNuevo: Boolean get() = hospitalId == null

    fun campo(c: CampoHospital) = campos[c].orEmpty()

    fun cuenta(c: CampoCuentaHospital) = nuevaCuenta[c].orEmpty()
}

@HiltViewModel
class EditarHospitalViewModel @Inject constructor(private val repositorio: AdministracionRepository, estadoGuardado: SavedStateHandle) :
    ViewModel() {
    private val _estado = MutableStateFlow(EditarHospitalUiState(hospitalId = estadoGuardado.get<String>("id")))
    val estado: StateFlow<EditarHospitalUiState> = _estado.asStateFlow()

    init {
        _estado.value.hospitalId?.let(::cargar)
    }

    private fun cargar(id: String) {
        _estado.update { it.copy(cargando = true) }
        viewModelScope.launch {
            val hospital = (repositorio.hospitales() as? Resultado.Exito)?.valor?.firstOrNull { it.id == id }
            if (hospital != null) {
                _estado.update {
                    it.copy(
                        campos = mapOf(
                            CampoHospital.NOMBRE to hospital.nombre,
                            CampoHospital.DIRECCION to hospital.direccion,
                            CampoHospital.MUNICIPIO to hospital.municipio,
                            CampoHospital.LATITUD to hospital.latitud.toString(),
                            CampoHospital.LONGITUD to hospital.longitud.toString(),
                            CampoHospital.TELEFONO to hospital.telefono.orEmpty()
                        )
                    )
                }
            }
            cargarCuentas(id)
            _estado.update { it.copy(cargando = false) }
        }
    }

    private suspend fun cargarCuentas(id: String) {
        when (val r = repositorio.cuentasDeHospital(id)) {
            is Resultado.Exito -> _estado.update { it.copy(cuentas = r.valor) }
            is Resultado.Fallo -> _estado.update { it.copy(fallo = r.fallo) }
        }
    }

    fun onCampo(campo: CampoHospital, valor: String) = _estado.update {
        it.copy(campos = it.campos + (campo to valor), camposInvalidos = it.camposInvalidos - campo, fallo = null, guardado = false)
    }

    fun onCuenta(campo: CampoCuentaHospital, valor: String) = _estado.update {
        it.copy(nuevaCuenta = it.nuevaCuenta + (campo to valor), erroresCuenta = it.erroresCuenta - campo, fallo = null)
    }

    fun guardar() {
        val actual = _estado.value
        if (actual.guardando) return
        val latitud = actual.campo(CampoHospital.LATITUD).replace(',', '.').trim().toDoubleOrNull()
        val longitud = actual.campo(CampoHospital.LONGITUD).replace(',', '.').trim().toDoubleOrNull()
        val invalidos = buildSet {
            if (actual.campo(CampoHospital.NOMBRE).trim().length < 3) add(CampoHospital.NOMBRE)
            if (actual.campo(CampoHospital.DIRECCION).isBlank()) add(CampoHospital.DIRECCION)
            if (actual.campo(CampoHospital.MUNICIPIO).isBlank()) add(CampoHospital.MUNICIPIO)
            if (latitud == null || latitud !in -90.0..90.0) add(CampoHospital.LATITUD)
            if (longitud == null || longitud !in -180.0..180.0) add(CampoHospital.LONGITUD)
        }
        if (invalidos.isNotEmpty() || latitud == null || longitud == null) {
            _estado.update { it.copy(camposInvalidos = invalidos) }
            return
        }
        val datos = DatosHospital(
            nombre = actual.campo(CampoHospital.NOMBRE).trim(),
            direccion = actual.campo(CampoHospital.DIRECCION).trim(),
            municipio = actual.campo(CampoHospital.MUNICIPIO).trim(),
            latitud = latitud,
            longitud = longitud,
            telefono = actual.campo(CampoHospital.TELEFONO).trim().takeIf { it.isNotEmpty() }
        )
        _estado.update { it.copy(guardando = true, fallo = null, guardado = false) }
        viewModelScope.launch {
            val id = actual.hospitalId
            val r = if (id == null) repositorio.crearHospital(datos) else repositorio.editarHospital(id, datos)
            when (r) {
                is Resultado.Exito -> _estado.update { it.copy(guardando = false, guardado = true, hospitalId = r.valor.id) }
                is Resultado.Fallo -> _estado.update { it.copy(guardando = false, fallo = r.fallo) }
            }
        }
    }

    fun eliminar() {
        val id = _estado.value.hospitalId ?: return
        if (_estado.value.guardando) return
        _estado.update { it.copy(guardando = true, fallo = null) }
        viewModelScope.launch {
            when (val r = repositorio.eliminarHospital(id)) {
                is Resultado.Exito -> _estado.update { it.copy(guardando = false, eliminado = true) }
                is Resultado.Fallo -> _estado.update { it.copy(guardando = false, fallo = r.fallo) }
            }
        }
    }

    fun agregarCuenta() {
        val actual = _estado.value
        val id = actual.hospitalId ?: return
        if (actual.guardando) return
        val errores = buildMap {
            ValidadorCuenta.nombre(actual.cuenta(CampoCuentaHospital.NOMBRE))?.let { put(CampoCuentaHospital.NOMBRE, it) }
            ValidadorCuenta.email(actual.cuenta(CampoCuentaHospital.EMAIL))?.let { put(CampoCuentaHospital.EMAIL, it) }
            ValidadorCuenta.password(actual.cuenta(CampoCuentaHospital.PASSWORD))?.let { put(CampoCuentaHospital.PASSWORD, it) }
        }
        if (errores.isNotEmpty()) {
            _estado.update { it.copy(erroresCuenta = errores) }
            return
        }
        val cuenta = NuevaCuentaHospital(
            nombre = actual.cuenta(CampoCuentaHospital.NOMBRE).trim(),
            email = actual.cuenta(CampoCuentaHospital.EMAIL).trim().lowercase(),
            password = actual.cuenta(CampoCuentaHospital.PASSWORD)
        )
        _estado.update { it.copy(guardando = true, fallo = null) }
        viewModelScope.launch {
            when (val r = repositorio.crearCuenta(id, cuenta)) {
                is Resultado.Exito -> {
                    _estado.update { it.copy(guardando = false, nuevaCuenta = emptyMap()) }
                    cargarCuentas(id)
                }

                is Resultado.Fallo -> _estado.update { it.copy(guardando = false, fallo = r.fallo) }
            }
        }
    }

    fun restablecerContrasena(cuentaId: String, password: String) {
        val nombre = _estado.value.cuentas.firstOrNull { it.id == cuentaId }?.nombre ?: return
        viewModelScope.launch {
            when (val r = repositorio.restablecerContrasena(cuentaId, password)) {
                is Resultado.Exito -> _estado.update { it.copy(contrasenaCambiadaDe = nombre, fallo = null) }
                is Resultado.Fallo -> _estado.update { it.copy(fallo = r.fallo) }
            }
        }
    }

    fun quitarCuenta(cuentaId: String) {
        val id = _estado.value.hospitalId ?: return
        viewModelScope.launch {
            when (val r = repositorio.eliminarCuenta(cuentaId)) {
                is Resultado.Exito -> cargarCuentas(id)
                is Resultado.Fallo -> _estado.update { it.copy(fallo = r.fallo) }
            }
        }
    }
}

// ---------- Reglas para donar ----------

enum class CampoRegla { EDAD_MINIMA, EDAD_MAXIMA, PESO_MINIMO, DIAS_ENTRE_DONACIONES, AYUNO_MINIMO, AYUNO_MAXIMO, MESES_TATUAJE }

data class ReglasAdminUiState(
    val campos: Map<CampoRegla, String> = emptyMap(),
    val requisitos: String = "",
    val camposInvalidos: Set<CampoRegla> = emptySet(),
    val cargando: Boolean = true,
    val guardando: Boolean = false,
    val guardado: Boolean = false,
    val fallo: FalloApp? = null
) {
    fun campo(c: CampoRegla) = campos[c].orEmpty()
}

@HiltViewModel
class ReglasAdminViewModel @Inject constructor(private val repositorio: AdministracionRepository) : ViewModel() {
    private val _estado = MutableStateFlow(ReglasAdminUiState())
    val estado: StateFlow<ReglasAdminUiState> = _estado.asStateFlow()

    init {
        viewModelScope.launch {
            when (val r = repositorio.reglas()) {
                is Resultado.Exito -> mostrar(r.valor)
                is Resultado.Fallo -> _estado.update { it.copy(cargando = false, fallo = r.fallo) }
            }
        }
    }

    private fun mostrar(reglas: ReglasAdmin) = _estado.update {
        it.copy(
            campos = mapOf(
                CampoRegla.EDAD_MINIMA to reglas.edadMinima.toString(),
                CampoRegla.EDAD_MAXIMA to reglas.edadMaxima.toString(),
                CampoRegla.PESO_MINIMO to reglas.pesoMinimoKg.toString().removeSuffix(".0"),
                CampoRegla.DIAS_ENTRE_DONACIONES to reglas.diasEntreDonaciones.toString(),
                CampoRegla.AYUNO_MINIMO to reglas.horasAyunoMinimo.toString(),
                CampoRegla.AYUNO_MAXIMO to reglas.horasAyunoMaximo.toString(),
                CampoRegla.MESES_TATUAJE to reglas.mesesEsperaTatuaje.toString()
            ),
            requisitos = reglas.requisitos.joinToString("\n"),
            cargando = false
        )
    }

    fun onCampo(campo: CampoRegla, valor: String) = _estado.update {
        it.copy(
            campos = it.campos + (campo to valor.filter { c -> c.isDigit() || c == '.' }),
            camposInvalidos = it.camposInvalidos - campo,
            guardado = false,
            fallo = null
        )
    }

    fun onRequisitos(valor: String) = _estado.update { it.copy(requisitos = valor, guardado = false, fallo = null) }

    fun guardar() {
        val actual = _estado.value
        if (actual.guardando || actual.cargando) return
        val enteros = CampoRegla.entries.filter { it != CampoRegla.PESO_MINIMO }.associateWith { actual.campo(it).toIntOrNull() }
        val peso = actual.campo(CampoRegla.PESO_MINIMO).toDoubleOrNull()
        val invalidos = enteros.filterValues { it == null }.keys + if (peso == null) setOf(CampoRegla.PESO_MINIMO) else emptySet()
        if (invalidos.isNotEmpty() || peso == null) {
            _estado.update { it.copy(camposInvalidos = invalidos) }
            return
        }
        val reglas = ReglasAdmin(
            edadMinima = enteros.getValue(CampoRegla.EDAD_MINIMA)!!,
            edadMaxima = enteros.getValue(CampoRegla.EDAD_MAXIMA)!!,
            pesoMinimoKg = peso,
            diasEntreDonaciones = enteros.getValue(CampoRegla.DIAS_ENTRE_DONACIONES)!!,
            horasAyunoMinimo = enteros.getValue(CampoRegla.AYUNO_MINIMO)!!,
            horasAyunoMaximo = enteros.getValue(CampoRegla.AYUNO_MAXIMO)!!,
            mesesEsperaTatuaje = enteros.getValue(CampoRegla.MESES_TATUAJE)!!,
            requisitos = actual.requisitos.lines().map { it.trim() }.filter { it.isNotEmpty() }
        )
        _estado.update { it.copy(guardando = true, fallo = null, guardado = false) }
        viewModelScope.launch {
            when (val r = repositorio.guardarReglas(reglas)) {
                is Resultado.Exito -> {
                    mostrar(r.valor)
                    _estado.update { it.copy(guardando = false, guardado = true) }
                }

                is Resultado.Fallo -> _estado.update { it.copy(guardando = false, fallo = r.fallo) }
            }
        }
    }
}

// ---------- Donadores ----------

data class DonadoresAdminUiState(
    val donadores: List<CuentaAdmin> = emptyList(),
    val cargando: Boolean = true,
    val contrasenaCambiadaDe: String? = null,
    val fallo: FalloApp? = null
)

@HiltViewModel
class DonadoresAdminViewModel @Inject constructor(private val repositorio: AdministracionRepository) : ViewModel() {
    private val _estado = MutableStateFlow(DonadoresAdminUiState())
    val estado: StateFlow<DonadoresAdminUiState> = _estado.asStateFlow()

    fun actualizar() {
        viewModelScope.launch {
            when (val r = repositorio.donadores()) {
                is Resultado.Exito -> _estado.update { it.copy(donadores = r.valor, cargando = false, fallo = null) }
                is Resultado.Fallo -> _estado.update { it.copy(cargando = false, fallo = r.fallo) }
            }
        }
    }

    fun restablecerContrasena(id: String, password: String) {
        val nombre = _estado.value.donadores.firstOrNull { it.id == id }?.nombre ?: return
        viewModelScope.launch {
            when (val r = repositorio.restablecerContrasena(id, password)) {
                is Resultado.Exito -> _estado.update { it.copy(contrasenaCambiadaDe = nombre, fallo = null) }
                is Resultado.Fallo -> _estado.update { it.copy(fallo = r.fallo) }
            }
        }
    }

    fun eliminar(id: String) {
        viewModelScope.launch {
            when (val r = repositorio.eliminarCuenta(id)) {
                is Resultado.Exito -> _estado.update { e -> e.copy(donadores = e.donadores.filterNot { it.id == id }, fallo = null) }
                is Resultado.Fallo -> _estado.update { it.copy(fallo = r.fallo) }
            }
        }
    }
}
