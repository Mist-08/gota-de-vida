package mx.gotadevida.administracion.entity

import kotlinx.serialization.Serializable

/** Hospital o banco de sangre, como lo ve el administrador. */
@Serializable
data class HospitalAdmin(
    val id: String,
    val nombre: String,
    val direccion: String,
    val municipio: String,
    val latitud: Double,
    val longitud: Double,
    val telefono: String? = null,
    val esDemostracion: Boolean = false
)

/** Datos para crear o editar un hospital. */
@Serializable
data class DatosHospital(
    val nombre: String,
    val direccion: String,
    val municipio: String,
    val latitud: Double,
    val longitud: Double,
    val telefono: String? = null
)

/** Una cuenta (donador, personal de hospital o administrador). */
@Serializable
data class CuentaAdmin(val id: String, val nombre: String, val email: String, val rol: String, val hospitalId: String? = null)

@Serializable
data class NuevaContrasena(val password: String)

@Serializable
data class NuevaCuentaHospital(val nombre: String, val email: String, val password: String)

/** Reglas para poder donar que el administrador puede cambiar. */
@Serializable
data class ReglasAdmin(
    val edadMinima: Int,
    val edadMaxima: Int,
    val pesoMinimoKg: Double,
    val diasEntreDonaciones: Int,
    val horasAyunoMinimo: Int,
    val horasAyunoMaximo: Int,
    val mesesEsperaTatuaje: Int,
    val requisitos: List<String> = emptyList()
)
