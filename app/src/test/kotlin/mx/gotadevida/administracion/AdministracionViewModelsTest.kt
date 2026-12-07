package mx.gotadevida.administracion

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.test.runTest
import mx.gotadevida.administracion.entity.CuentaAdmin
import mx.gotadevida.administracion.entity.DatosHospital
import mx.gotadevida.administracion.entity.HospitalAdmin
import mx.gotadevida.administracion.entity.NuevaCuentaHospital
import mx.gotadevida.administracion.entity.ReglasAdmin
import mx.gotadevida.administracion.repository.AdministracionRepository
import mx.gotadevida.administracion.viewmodel.CampoCuentaHospital
import mx.gotadevida.administracion.viewmodel.CampoHospital
import mx.gotadevida.administracion.viewmodel.CampoRegla
import mx.gotadevida.administracion.viewmodel.DonadoresAdminViewModel
import mx.gotadevida.administracion.viewmodel.EditarHospitalViewModel
import mx.gotadevida.administracion.viewmodel.HospitalesAdminViewModel
import mx.gotadevida.administracion.viewmodel.ReglasAdminViewModel
import mx.gotadevida.autenticacion.entity.ErrorCampo
import mx.gotadevida.core.network.Resultado
import mx.gotadevida.prueba.ReglaDespachadorPrincipal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private class AdministracionFalsa : AdministracionRepository {
    val hospitales = mutableListOf(HospitalAdmin("h1", "Hospital General", "Av. Juárez 1", "Gómez Palacio", 25.56, -103.49))
    val cuentas = mutableListOf(CuentaAdmin("c1", "Banco HG", "banco@hg.mx", "HOSPITAL", "h1"))
    val donadores = mutableListOf(CuentaAdmin("d1", "Ana", "ana@correo.mx", "DONADOR"))
    var reglas = ReglasAdmin(18, 65, 50.0, 60, 4, 12, 12, listOf("Llevar INE."))
    val borradas = mutableListOf<String>()

    override suspend fun hospitales() = Resultado.Exito(hospitales.toList())

    override suspend fun crearHospital(datos: DatosHospital): Resultado<HospitalAdmin> {
        val h = HospitalAdmin("h2", datos.nombre, datos.direccion, datos.municipio, datos.latitud, datos.longitud, datos.telefono)
        hospitales += h
        return Resultado.Exito(h)
    }

    override suspend fun editarHospital(id: String, datos: DatosHospital): Resultado<HospitalAdmin> {
        val h = HospitalAdmin(id, datos.nombre, datos.direccion, datos.municipio, datos.latitud, datos.longitud, datos.telefono)
        hospitales.replaceAll { if (it.id == id) h else it }
        return Resultado.Exito(h)
    }

    override suspend fun eliminarHospital(id: String): Resultado<Unit> {
        hospitales.removeAll { it.id == id }
        return Resultado.Exito(Unit)
    }

    override suspend fun cuentasDeHospital(id: String) = Resultado.Exito(cuentas.filter { it.hospitalId == id })

    override suspend fun crearCuenta(hospitalId: String, cuenta: NuevaCuentaHospital): Resultado<CuentaAdmin> {
        val c = CuentaAdmin("c${cuentas.size + 1}", cuenta.nombre, cuenta.email, "HOSPITAL", hospitalId)
        cuentas += c
        return Resultado.Exito(c)
    }

    override suspend fun donadores() = Resultado.Exito(donadores.toList())

    override suspend fun eliminarCuenta(id: String): Resultado<Unit> {
        borradas += id
        cuentas.removeAll { it.id == id }
        donadores.removeAll { it.id == id }
        return Resultado.Exito(Unit)
    }

    val contrasenas = mutableMapOf<String, String>()

    override suspend fun restablecerContrasena(id: String, password: String): Resultado<Unit> {
        contrasenas[id] = password
        return Resultado.Exito(Unit)
    }

    override suspend fun reglas() = Resultado.Exito(reglas)

    override suspend fun guardarReglas(reglas: ReglasAdmin): Resultado<ReglasAdmin> {
        this.reglas = reglas
        return Resultado.Exito(reglas)
    }
}

class AdministracionViewModelsTest {
    @get:Rule val regla = ReglaDespachadorPrincipal()

    @Test
    fun `la lista trae los hospitales`() = runTest {
        val vm = HospitalesAdminViewModel(AdministracionFalsa())
        vm.actualizar()
        assertEquals(listOf("Hospital General"), vm.estado.value.hospitales.map { it.nombre })
        assertFalse(vm.estado.value.cargando)
    }

    @Test
    fun `editar carga los datos y las cuentas, guarda y elimina`() = runTest {
        val repo = AdministracionFalsa()
        val vm = EditarHospitalViewModel(repo, SavedStateHandle(mapOf("id" to "h1")))
        assertEquals("Hospital General", vm.estado.value.campo(CampoHospital.NOMBRE))
        assertEquals(1, vm.estado.value.cuentas.size)

        vm.onCampo(CampoHospital.NOMBRE, "Hospital General de Zona")
        vm.guardar()
        assertTrue(vm.estado.value.guardado)
        assertEquals("Hospital General de Zona", repo.hospitales.single().nombre)

        vm.eliminar()
        assertTrue(vm.estado.value.eliminado)
        assertTrue(repo.hospitales.isEmpty())
    }

    @Test
    fun `un hospital nuevo no se guarda con coordenadas invalidas y despues permite crear cuentas`() = runTest {
        val repo = AdministracionFalsa()
        val vm = EditarHospitalViewModel(repo, SavedStateHandle())
        assertTrue(vm.estado.value.esNuevo)
        vm.onCampo(CampoHospital.NOMBRE, "Cruz Roja")
        vm.onCampo(CampoHospital.DIRECCION, "Calle 1")
        vm.onCampo(CampoHospital.MUNICIPIO, "Lerdo")
        vm.onCampo(CampoHospital.LATITUD, "abc")
        vm.onCampo(CampoHospital.LONGITUD, "-103,52")
        vm.guardar()
        assertEquals(setOf(CampoHospital.LATITUD), vm.estado.value.camposInvalidos)
        assertEquals(1, repo.hospitales.size)

        vm.onCampo(CampoHospital.LATITUD, "25.53")
        vm.guardar()
        assertEquals("h2", vm.estado.value.hospitalId)
        assertEquals(-103.52, repo.hospitales.last().longitud, 0.0001)

        vm.onCuenta(CampoCuentaHospital.NOMBRE, "Banco CR")
        vm.onCuenta(CampoCuentaHospital.EMAIL, "banco@cr")
        vm.onCuenta(CampoCuentaHospital.PASSWORD, "corta")
        vm.agregarCuenta()
        assertEquals(ErrorCampo.EMAIL_INVALIDO, vm.estado.value.erroresCuenta[CampoCuentaHospital.EMAIL])
        assertEquals(ErrorCampo.PASSWORD_CORTA, vm.estado.value.erroresCuenta[CampoCuentaHospital.PASSWORD])

        vm.onCuenta(CampoCuentaHospital.EMAIL, "Banco@CR.mx")
        vm.onCuenta(CampoCuentaHospital.PASSWORD, "banco-seguro-123")
        vm.agregarCuenta()
        assertEquals(listOf("banco@cr.mx"), vm.estado.value.cuentas.map { it.email })
        assertTrue(vm.estado.value.nuevaCuenta.isEmpty())

        vm.quitarCuenta(vm.estado.value.cuentas.single().id)
        assertTrue(vm.estado.value.cuentas.isEmpty())
    }

    @Test
    fun `las reglas se cargan, se validan y se guardan`() = runTest {
        val repo = AdministracionFalsa()
        val vm = ReglasAdminViewModel(repo)
        assertEquals("50", vm.estado.value.campo(CampoRegla.PESO_MINIMO))
        assertEquals("Llevar INE.", vm.estado.value.requisitos)

        vm.onCampo(CampoRegla.EDAD_MINIMA, "")
        vm.guardar()
        assertEquals(setOf(CampoRegla.EDAD_MINIMA), vm.estado.value.camposInvalidos)

        vm.onCampo(CampoRegla.EDAD_MINIMA, "18")
        vm.onCampo(CampoRegla.DIAS_ENTRE_DONACIONES, "90")
        vm.onRequisitos("Llevar INE.\n\n  Desayunar ligero. ")
        vm.guardar()
        assertTrue(vm.estado.value.guardado)
        assertEquals(90, repo.reglas.diasEntreDonaciones)
        assertEquals(listOf("Llevar INE.", "Desayunar ligero."), repo.reglas.requisitos)
    }

    @Test
    fun `eliminar un donador lo quita de la lista`() = runTest {
        val repo = AdministracionFalsa()
        val vm = DonadoresAdminViewModel(repo)
        vm.actualizar()
        vm.eliminar("d1")
        assertEquals(listOf("d1"), repo.borradas)
        assertTrue(vm.estado.value.donadores.isEmpty())
        assertNull(vm.estado.value.fallo)
    }

    @Test
    fun `el admin le pone contrasena nueva a un donador y a una cuenta de hospital`() = runTest {
        val repo = AdministracionFalsa()
        val donadores = DonadoresAdminViewModel(repo)
        donadores.actualizar()
        donadores.restablecerContrasena("d1", "nueva-segura-1")
        assertEquals("nueva-segura-1", repo.contrasenas["d1"])
        assertEquals("Ana", donadores.estado.value.contrasenaCambiadaDe)

        val hospital = EditarHospitalViewModel(repo, SavedStateHandle(mapOf("id" to "h1")))
        hospital.restablecerContrasena("c1", "otra-segura-1")
        assertEquals("otra-segura-1", repo.contrasenas["c1"])
        assertEquals("Banco HG", hospital.estado.value.contrasenaCambiadaDe)
    }
}
