package mx.gotadevida.autenticacion

import io.ktor.client.HttpClient
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlin.test.Test
import kotlin.test.assertEquals
import mx.gotadevida.autenticacion.entity.LoginSolicitud
import mx.gotadevida.core.seguridad.Rol
import mx.gotadevida.soporte.ADMIN_EMAIL
import mx.gotadevida.soporte.ADMIN_PASSWORD
import mx.gotadevida.soporte.probarApi
import mx.gotadevida.soporte.registrar

class AdministradorTest {

    private suspend fun HttpClient.login(email: String, password: String) = post("/api/v1/auth/login") {
        contentType(ContentType.Application.Json)
        setBody(LoginSolicitud(email, password))
    }

    @Test
    fun `al arrancar con otra contrasena el admin queda con la nueva`() = probarApi { cliente, entorno ->
        entorno.dependencias.autenticacion.asegurarAdministrador(ADMIN_EMAIL, "otra-contrasena-123")

        assertEquals(HttpStatusCode.OK, cliente.login(ADMIN_EMAIL, "otra-contrasena-123").status)
        assertEquals(HttpStatusCode.Unauthorized, cliente.login(ADMIN_EMAIL, ADMIN_PASSWORD).status)
    }

    @Test
    fun `al arrancar con otro correo se cambia el correo del mismo admin`() = probarApi { cliente, entorno ->
        entorno.dependencias.autenticacion.asegurarAdministrador("Jefa@GotaDeVida.mx", ADMIN_PASSWORD)

        val admins = entorno.usuarios.datos.values.filter { it.rol == Rol.ADMIN }
        assertEquals(listOf("jefa@gotadevida.mx"), admins.map { it.email })
        assertEquals(HttpStatusCode.OK, cliente.login("jefa@gotadevida.mx", ADMIN_PASSWORD).status)
    }

    @Test
    fun `si el correo es de un donador no lo convierte en admin`() = probarApi { cliente, entorno ->
        cliente.registrar("mariana@correo.mx")

        entorno.dependencias.autenticacion.asegurarAdministrador("mariana@correo.mx", "otra-contrasena-123")

        assertEquals(Rol.DONADOR, entorno.usuarios.datos.values.single { it.email == "mariana@correo.mx" }.rol)
        assertEquals(HttpStatusCode.OK, cliente.login(ADMIN_EMAIL, ADMIN_PASSWORD).status)
    }
}
