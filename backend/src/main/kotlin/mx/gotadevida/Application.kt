package mx.gotadevida

import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopped
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.swagger.swaggerUI
import io.ktor.server.routing.routing
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import mx.gotadevida.administracion.administracionRoutes
import mx.gotadevida.autenticacion.routes.autenticacionRoutes
import mx.gotadevida.chatbot.routes.chatRoutes
import mx.gotadevida.cita.routes.citaRoutes
import mx.gotadevida.core.config.Configuracion
import mx.gotadevida.core.di.Dependencias
import mx.gotadevida.core.errores.configurarErrores
import mx.gotadevida.core.privacidad.privacidadRoutes
import mx.gotadevida.core.salud.saludRoutes
import mx.gotadevida.core.seguridad.configurarSeguridad
import mx.gotadevida.donacion.routes.donacionRoutes
import mx.gotadevida.donador.routes.donadorRoutes
import mx.gotadevida.hospital.routes.hospitalRoutes
import mx.gotadevida.reglas.routes.reglasRoutes
import mx.gotadevida.solicitud.routes.solicitudRoutes
import mx.gotadevida.whatsapp.routes.webhookRoutes

/**
 * Arranca el servidor. Render asigna el puerto en la variable PORT; en local se usa 8080.
 */
fun main() {
    val config = Configuracion.cargar()
    val dependencias = Dependencias.produccion(config)
    runBlocking { dependencias.preparar() }
    embeddedServer(Netty, port = config.puerto, host = "0.0.0.0") {
        module(dependencias)
    }.start(wait = true)
}

/** JSON de la API: ignora campos desconocidos y no manda los nulos. */
val JsonApi = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
}

/**
 * Configura la API: JSON, errores, seguridad, rutas y Swagger.
 * Cada funcionalidad nueva agrega aquí sus rutas.
 */
fun Application.module(dependencias: Dependencias) {
    install(ContentNegotiation) {
        json(JsonApi)
    }
    install(CallLogging)
    configurarErrores()
    configurarSeguridad(dependencias.jwt)

    routing {
        saludRoutes()
        privacidadRoutes()
        swaggerUI(path = "swagger", swaggerFile = "openapi/documentation.yaml")
        val borrarDatosDelDonador: suspend (String) -> Unit = { id ->
            dependencias.citas.cancelarPendientesDe(id)
            dependencias.asistente.olvidar(id)
            dependencias.donadores.borrar(id)
        }
        autenticacionRoutes(dependencias.autenticacion, dependencias.hospitales::existe, borrarDatosDelDonador)
        administracionRoutes(
            dependencias.hospitales,
            dependencias.autenticacion,
            dependencias.solicitudes,
            dependencias.citas,
            borrarDatosDelDonador
        )
        donadorRoutes(dependencias.donadores)
        hospitalRoutes(dependencias.hospitales, dependencias.estadisticas)
        reglasRoutes(dependencias.reglas)
        solicitudRoutes(dependencias.solicitudes)
        citaRoutes(dependencias.citas)
        donacionRoutes(dependencias.historial)
        chatRoutes(dependencias.asistente)
        webhookRoutes(dependencias.whatsappVerificacion, dependencias.whatsappSecreto, dependencias.bus)
    }
    monitor.subscribe(ApplicationStopped) { dependencias.bus.cerrar() }
}
