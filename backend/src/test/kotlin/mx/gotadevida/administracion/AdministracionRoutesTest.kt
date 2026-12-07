package mx.gotadevida.administracion

import io.ktor.client.call.body
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import mx.gotadevida.autenticacion.entity.LoginSolicitud
import mx.gotadevida.autenticacion.entity.NuevaContrasenaSolicitud
import mx.gotadevida.autenticacion.entity.UsuarioHospitalSolicitud
import mx.gotadevida.autenticacion.entity.UsuarioPublico
import mx.gotadevida.core.dominio.TipoSangre
import mx.gotadevida.core.seguridad.Rol
import mx.gotadevida.hospital.entity.CrearHospitalSolicitud
import mx.gotadevida.hospital.entity.HospitalRespuesta
import mx.gotadevida.solicitud.SolicitudRoutesTest
import mx.gotadevida.solicitud.entity.EstadoSolicitud
import mx.gotadevida.solicitud.entity.SolicitudRespuesta
import mx.gotadevida.soporte.conToken
import mx.gotadevida.soporte.iniciarComoAdmin
import mx.gotadevida.soporte.probarApi
import mx.gotadevida.soporte.registrar

class AdministracionRoutesTest {
    private val ayuda = SolicitudRoutesTest()

    private val datosHospital = CrearHospitalSolicitud("Cruz Roja Lerdo", "Calle Juárez 10", "Lerdo", 25.53, -103.52)

    @Test
    fun `el admin edita un hospital y lo elimina con sus cuentas y pendientes`() = probarApi { cliente, entorno ->
        val hospitalToken = with(ayuda) { cliente.crearHospitalYCuenta() }
        val urgencia = with(ayuda) { cliente.publicar(hospitalToken, TipoSangre.O_NEGATIVO, 1) }.body<SolicitudRespuesta>()
        val admin = cliente.iniciarComoAdmin()
        val hospitalId = entorno.hospitales.datos.keys.single()

        val editado = cliente.put("/api/v1/hospitales/$hospitalId") {
            conToken(admin)
            contentType(ContentType.Application.Json)
            setBody(datosHospital)
        }.body<HospitalRespuesta>()
        assertEquals("Cruz Roja Lerdo", editado.nombre)

        val cuentas = cliente.get("/api/v1/hospitales/$hospitalId/usuarios") { conToken(admin) }.body<List<UsuarioPublico>>()
        assertEquals(listOf("banco@hu.mx"), cuentas.map { it.email })

        assertEquals(HttpStatusCode.NoContent, cliente.delete("/api/v1/hospitales/$hospitalId") { conToken(admin) }.status)
        assertTrue(entorno.hospitales.datos.isEmpty())
        assertTrue(entorno.usuarios.datos.values.none { it.email == "banco@hu.mx" })
        assertEquals(EstadoSolicitud.CANCELADA, entorno.solicitudes.datos.getValue(urgencia.id).estado)
        assertEquals(HttpStatusCode.NotFound, cliente.delete("/api/v1/hospitales/$hospitalId") { conToken(admin) }.status)
    }

    @Test
    fun `el admin quita una cuenta de hospital`() = probarApi { cliente, entorno ->
        val admin = cliente.iniciarComoAdmin()
        val hospital = cliente.post("/api/v1/hospitales") {
            conToken(admin)
            contentType(ContentType.Application.Json)
            setBody(datosHospital)
        }.body<HospitalRespuesta>()
        val cuenta = cliente.post("/api/v1/hospitales/${hospital.id}/usuarios") {
            conToken(admin)
            contentType(ContentType.Application.Json)
            setBody(UsuarioHospitalSolicitud("Banco CR", "banco@cr.mx", "banco-seguro-123"))
        }.body<UsuarioPublico>()

        assertEquals(HttpStatusCode.NoContent, cliente.delete("/api/v1/usuarios/${cuenta.id}") { conToken(admin) }.status)

        val login = cliente.post("/api/v1/auth/login") {
            contentType(ContentType.Application.Json)
            setBody(LoginSolicitud("banco@cr.mx", "banco-seguro-123"))
        }
        assertEquals(HttpStatusCode.Unauthorized, login.status)
        assertTrue(entorno.hospitales.datos.containsKey(hospital.id))
    }

    @Test
    fun `el admin ve y elimina donadores pero no se puede borrar a si mismo`() = probarApi { cliente, entorno ->
        val donador = cliente.registrar("mariana@correo.mx")
        val admin = cliente.iniciarComoAdmin()

        val lista = cliente.get("/api/v1/usuarios?rol=DONADOR") { conToken(admin) }.body<List<UsuarioPublico>>()
        assertEquals(listOf("mariana@correo.mx"), lista.map { it.email })

        assertEquals(HttpStatusCode.NoContent, cliente.delete("/api/v1/usuarios/${donador.usuario.id}") { conToken(admin) }.status)
        assertTrue(entorno.donadores.datos.isEmpty())
        assertTrue(entorno.usuarios.datos.values.none { it.email == "mariana@correo.mx" })

        val adminId = entorno.usuarios.datos.values.single { it.rol == Rol.ADMIN }.id
        assertEquals(HttpStatusCode.Forbidden, cliente.delete("/api/v1/usuarios/$adminId") { conToken(admin) }.status)
    }

    @Test
    fun `un donador no puede administrar`() = probarApi { cliente, _ ->
        val donador = cliente.registrar("mariana@correo.mx").tokens.tokenAcceso

        assertEquals(HttpStatusCode.Forbidden, cliente.get("/api/v1/usuarios") { conToken(donador) }.status)
        assertEquals(HttpStatusCode.Forbidden, cliente.delete("/api/v1/hospitales/x") { conToken(donador) }.status)
        assertEquals(HttpStatusCode.Forbidden, cliente.delete("/api/v1/usuarios/x") { conToken(donador) }.status)
    }

    @Test
    fun `el admin le pone contrasena nueva a una cuenta`() = probarApi { cliente, _ ->
        val donador = cliente.registrar("mariana@correo.mx")
        val admin = cliente.iniciarComoAdmin()

        val corta = cliente.put("/api/v1/usuarios/${donador.usuario.id}/password") {
            conToken(admin)
            contentType(ContentType.Application.Json)
            setBody(NuevaContrasenaSolicitud("corta"))
        }
        assertEquals(HttpStatusCode.BadRequest, corta.status)

        val cambio = cliente.put("/api/v1/usuarios/${donador.usuario.id}/password") {
            conToken(admin)
            contentType(ContentType.Application.Json)
            setBody(NuevaContrasenaSolicitud("nueva-contrasena-1"))
        }
        assertEquals(HttpStatusCode.NoContent, cambio.status)
        val login = cliente.post("/api/v1/auth/login") {
            contentType(ContentType.Application.Json)
            setBody(LoginSolicitud("mariana@correo.mx", "nueva-contrasena-1"))
        }
        assertEquals(HttpStatusCode.OK, login.status)

        val ajeno = cliente.put("/api/v1/usuarios/${donador.usuario.id}/password") {
            conToken(donador.tokens.tokenAcceso)
            contentType(ContentType.Application.Json)
            setBody(NuevaContrasenaSolicitud("otra-contrasena-1"))
        }
        assertEquals(HttpStatusCode.Forbidden, ajeno.status)
    }
}
