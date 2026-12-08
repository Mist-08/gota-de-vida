package mx.gotadevida.core.validacion

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import mx.gotadevida.core.errores.DatosInvalidos

class ValidacionesTest {

    @Test
    fun `el correo se guarda sin espacios y en minusculas`() {
        assertEquals("ana.lopez@gmail.com", Validaciones.normalizarEmail("  Ana.Lopez@Gmail.com "))
    }

    @Test
    fun `rechaza correos sin arroba o sin dominio`() {
        assertFailsWith<DatosInvalidos> { Validaciones.normalizarEmail("ana.gmail.com") }
        assertFailsWith<DatosInvalidos> { Validaciones.normalizarEmail("ana@gmail") }
        assertFailsWith<DatosInvalidos> { Validaciones.normalizarEmail("ana lopez@gmail.com") }
    }

    @Test
    fun `el nombre se recorta y debe tener de 2 a 80 caracteres`() {
        assertEquals("Ana López", Validaciones.validarNombre("  Ana López "))
        assertFailsWith<DatosInvalidos> { Validaciones.validarNombre("A") }
        assertFailsWith<DatosInvalidos> { Validaciones.validarNombre("a".repeat(81)) }
    }

    @Test
    fun `la contrasena necesita al menos 8 caracteres`() {
        Validaciones.validarContrasena("12345678")
        assertFailsWith<DatosInvalidos> { Validaciones.validarContrasena("1234567") }
    }

    @Test
    fun `el celular acepta espacios, guiones y el prefijo +52`() {
        assertEquals("8711234567", Validaciones.normalizarTelefono("871 123 4567"))
        assertEquals("8711234567", Validaciones.normalizarTelefono("871-123-45-67"))
        assertEquals("8711234567", Validaciones.normalizarTelefono("+52 871 123 4567"))
    }

    @Test
    fun `el celular debe tener 10 digitos`() {
        assertFailsWith<DatosInvalidos> { Validaciones.normalizarTelefono("871 123 456") }
        assertFailsWith<DatosInvalidos> { Validaciones.normalizarTelefono("+1 871 123 4567") }
    }
}
