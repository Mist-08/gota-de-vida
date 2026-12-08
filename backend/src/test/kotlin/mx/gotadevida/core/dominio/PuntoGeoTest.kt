package mx.gotadevida.core.dominio

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import mx.gotadevida.core.errores.DatosInvalidos

class PuntoGeoTest {

    private val torreon = PuntoGeo.de(latitud = 25.5428, longitud = -103.4068)
    private val gomezPalacio = PuntoGeo.de(latitud = 25.5611, longitud = -103.4983)
    private val lerdo = PuntoGeo.de(latitud = 25.5378, longitud = -103.5247)

    @Test
    fun `guarda primero la longitud y luego la latitud como pide GeoJSON`() {
        assertEquals("Point", torreon.type)
        assertEquals(listOf(-103.4068, 25.5428), torreon.coordinates)
        assertEquals(25.5428, torreon.latitud)
        assertEquals(-103.4068, torreon.longitud)
    }

    @Test
    fun `la distancia a uno mismo es cero`() {
        assertEquals(0.0, torreon.distanciaKmA(torreon))
    }

    @Test
    fun `la distancia es la misma en los dos sentidos`() {
        val ida = torreon.distanciaKmA(lerdo)
        val vuelta = lerdo.distanciaKmA(torreon)
        assertTrue(abs(ida - vuelta) < 1e-9)
    }

    @Test
    fun `de Torreon a Gomez Palacio hay entre 9 y 10 km en linea recta`() {
        val km = torreon.distanciaKmA(gomezPalacio)
        assertTrue(km in 9.0..10.0, "Se esperaban 9 a 10 km y salieron $km")
    }

    @Test
    fun `con tres decimales redondea a unos 100 metros`() {
        val punto = PuntoGeo.de(latitud = 25.54287, longitud = -103.40681, decimales = 3)
        assertEquals(listOf(-103.407, 25.543), punto.coordinates)
    }

    @Test
    fun `rechaza latitudes y longitudes fuera de rango`() {
        assertFailsWith<DatosInvalidos> { PuntoGeo.de(latitud = 91.0, longitud = 0.0) }
        assertFailsWith<DatosInvalidos> { PuntoGeo.de(latitud = 0.0, longitud = -181.0) }
    }
}
