package mx.gotadevida.administracion

import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.put
import mx.gotadevida.autenticacion.entity.NuevaContrasenaSolicitud
import mx.gotadevida.autenticacion.service.AutenticacionService
import mx.gotadevida.cita.service.CitaService
import mx.gotadevida.core.errores.DatosInvalidos
import mx.gotadevida.core.seguridad.AUTH_JWT
import mx.gotadevida.core.seguridad.Rol
import mx.gotadevida.core.seguridad.exigirRol
import mx.gotadevida.hospital.entity.CrearHospitalSolicitud
import mx.gotadevida.hospital.service.HospitalService
import mx.gotadevida.solicitud.service.SolicitudService

/**
 * Lo que solo hace el ADMIN: editar y eliminar hospitales, ver y quitar las cuentas de su personal,
 * ver o eliminar cuentas de donadores y ponerle contraseña nueva a cualquier cuenta. Crear hospitales y cuentas de hospital, y cambiar las reglas,
 * siguen en sus propias rutas.
 */
fun Route.administracionRoutes(
    hospitales: HospitalService,
    autenticacion: AutenticacionService,
    solicitudes: SolicitudService,
    citas: CitaService,
    borrarDatosDelDonador: suspend (String) -> Unit
) {
    authenticate(AUTH_JWT) {
        put("/api/v1/hospitales/{id}") {
            call.exigirRol(Rol.ADMIN)
            call.respond(hospitales.actualizar(call.id(), call.receive<CrearHospitalSolicitud>()))
        }
        delete("/api/v1/hospitales/{id}") {
            call.exigirRol(Rol.ADMIN)
            val id = call.id()
            hospitales.obtener(id)
            // Lo pendiente del hospital se cancela; el historial de donaciones guarda el nombre y se conserva.
            solicitudes.cancelarAbiertasDe(id)
            citas.cancelarPendientesDeHospital(id)
            autenticacion.borrarCuentasDeHospital(id)
            hospitales.borrar(id)
            call.respond(HttpStatusCode.NoContent)
        }
        get("/api/v1/hospitales/{id}/usuarios") {
            call.exigirRol(Rol.ADMIN)
            val id = call.id()
            hospitales.obtener(id)
            call.respond(autenticacion.cuentasDeHospital(id))
        }
        get("/api/v1/usuarios") {
            call.exigirRol(Rol.ADMIN)
            val rol = call.request.queryParameters["rol"]?.let { texto ->
                Rol.entries.firstOrNull { it.name == texto.uppercase() } ?: throw DatosInvalidos("Ese rol no existe.")
            } ?: Rol.DONADOR
            call.respond(autenticacion.listar(rol))
        }
        put("/api/v1/usuarios/{id}/password") {
            call.exigirRol(Rol.ADMIN)
            autenticacion.restablecerPorAdmin(call.id(), call.receive<NuevaContrasenaSolicitud>().password)
            call.respond(HttpStatusCode.NoContent)
        }
        delete("/api/v1/usuarios/{id}") {
            call.exigirRol(Rol.ADMIN)
            autenticacion.eliminarPorAdmin(call.id(), borrarDatosDelDonador)
            call.respond(HttpStatusCode.NoContent)
        }
    }
}

private fun io.ktor.server.application.ApplicationCall.id(): String =
    parameters["id"]?.takeIf { it.isNotBlank() } ?: throw DatosInvalidos("Falta el id.")
