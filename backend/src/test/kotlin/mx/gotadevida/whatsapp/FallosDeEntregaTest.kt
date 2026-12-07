package mx.gotadevida.whatsapp

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import mx.gotadevida.whatsapp.service.extraerFallosDeEntrega

class FallosDeEntregaTest {
    private fun json(texto: String) = Json.parseToJsonElement(texto).jsonObject

    @Test
    fun `saca el codigo y el titulo de los mensajes que Meta no entrego`() {
        val cuerpo = json(
            """
            {"entry":[{"changes":[{"value":{"statuses":[
              {"id":"wamid.1","status":"failed","errors":[{"code":131031,"title":"Business Account locked"}]},
              {"id":"wamid.2","status":"delivered"}
            ]}}]}]}
            """.trimIndent()
        )
        assertEquals(listOf("131031: Business Account locked"), extraerFallosDeEntrega(cuerpo))
    }

    @Test
    fun `un mensaje entrante no es un fallo`() {
        val cuerpo = json("""{"entry":[{"changes":[{"value":{"messages":[{"id":"m1","from":"528711234567","text":{"body":"hola"}}]}}]}]}""")
        assertTrue(extraerFallosDeEntrega(cuerpo).isEmpty())
    }
}
