package mx.gotadevida.hospital.service

import java.time.Clock
import java.util.UUID
import mx.gotadevida.core.dominio.DirectorioHospitales
import mx.gotadevida.core.dominio.HospitalResumen
import mx.gotadevida.core.dominio.PuntoGeo
import mx.gotadevida.core.errores.NoEncontrado
import mx.gotadevida.core.errores.validar
import mx.gotadevida.hospital.entity.CrearHospitalSolicitud
import mx.gotadevida.hospital.entity.Hospital
import mx.gotadevida.hospital.entity.HospitalRespuesta
import mx.gotadevida.hospital.entity.aRespuesta
import mx.gotadevida.hospital.repository.HospitalRepository

class HospitalService(private val repositorio: HospitalRepository, private val reloj: Clock = Clock.systemUTC()) :
    DirectorioHospitales {
    suspend fun crear(solicitud: CrearHospitalSolicitud, esDemostracion: Boolean = false): HospitalRespuesta {
        validarDatos(solicitud)
        val hospital = Hospital(
            id = UUID.randomUUID().toString(),
            nombre = solicitud.nombre.trim(),
            direccion = solicitud.direccion.trim(),
            municipio = solicitud.municipio.trim(),
            // El hospital es un lugar público: su ubicación se guarda completa.
            ubicacion = PuntoGeo.de(solicitud.latitud, solicitud.longitud),
            creadoEn = reloj.instant().toString(),
            telefono = solicitud.telefono?.trim()?.takeIf { it.isNotEmpty() },
            esDemostracion = esDemostracion
        )
        repositorio.crear(hospital)
        return hospital.aRespuesta()
    }

    /** El ADMIN corrige los datos de un hospital. */
    suspend fun actualizar(id: String, solicitud: CrearHospitalSolicitud): HospitalRespuesta {
        val actual = repositorio.buscarPorId(id) ?: throw NoEncontrado("No existe ese hospital.")
        validarDatos(solicitud)
        val hospital = actual.copy(
            nombre = solicitud.nombre.trim(),
            direccion = solicitud.direccion.trim(),
            municipio = solicitud.municipio.trim(),
            ubicacion = PuntoGeo.de(solicitud.latitud, solicitud.longitud),
            telefono = solicitud.telefono?.trim()?.takeIf { it.isNotEmpty() }
        )
        repositorio.actualizar(hospital)
        return hospital.aRespuesta()
    }

    suspend fun borrar(id: String) = repositorio.borrar(id)

    private fun validarDatos(solicitud: CrearHospitalSolicitud) {
        validar(solicitud.nombre.trim().length in 3..120) { "El nombre del hospital debe tener entre 3 y 120 caracteres." }
        validar(solicitud.direccion.isNotBlank()) { "Escribe la dirección del hospital." }
        validar(solicitud.municipio.isNotBlank()) { "Escribe el municipio del hospital." }
        validar(solicitud.latitud in -90.0..90.0 && solicitud.longitud in -180.0..180.0) { "La ubicación no es válida." }
    }

    suspend fun listar(): List<HospitalRespuesta> = repositorio.listar().map { it.aRespuesta() }

    suspend fun obtener(id: String): HospitalRespuesta =
        (repositorio.buscarPorId(id) ?: throw NoEncontrado("No existe ese hospital.")).aRespuesta()

    suspend fun hayHospitales(): Boolean = repositorio.contar() > 0

    suspend fun existe(id: String): Boolean = repositorio.buscarPorId(id) != null

    override suspend fun resumen(id: String): HospitalResumen? = repositorio.buscarPorId(id)?.let {
        HospitalResumen(it.id, it.nombre, it.direccion, it.ubicacion, it.telefono)
    }
}
