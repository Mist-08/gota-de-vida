package mx.gotadevida.capturas

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import mx.gotadevida.administracion.ui.AdministracionScreen
import mx.gotadevida.autenticacion.ui.BienvenidaScreen
import mx.gotadevida.autenticacion.ui.InicioSesionScreen
import mx.gotadevida.autenticacion.viewmodel.InicioSesionViewModel
import mx.gotadevida.core.designsystem.GotaDeVidaTema
import mx.gotadevida.donador.entity.Elegibilidad
import mx.gotadevida.donador.ui.InicioScreen
import mx.gotadevida.donador.viewmodel.InicioViewModel
import mx.gotadevida.hospital.ui.PanelHospitalScreen
import mx.gotadevida.hospital.viewmodel.PanelHospitalViewModel
import mx.gotadevida.prueba.AutenticacionFalsa
import mx.gotadevida.prueba.DonadorFalso
import mx.gotadevida.prueba.HospitalFalso
import mx.gotadevida.prueba.perfilDePrueba
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Hasta 1 % de píxeles distintos se tolera (suavizado de letras entre computadoras). */
private val OPCIONES = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01f))

/**
 * Capturas de las pantallas principales en un teléfono de 411×891 dp, en modo claro y oscuro.
 * Se guardan en src/test/capturas: `./gradlew recordRoborazziDebug` las genera y
 * `./gradlew verifyRoborazziDebug` avisa si alguna cambió sin querer.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "es-rMX-w411dp-h891dp-xxhdpi", application = Application::class)
class CapturasTest {
    @get:Rule val compose = createComposeRule()

    private fun capturar(nombre: String, oscuro: Boolean = false, pantalla: @Composable () -> Unit) {
        compose.mainClock.autoAdvance = false
        compose.setContent { GotaDeVidaTema(oscuro = oscuro) { pantalla() } }
        // Deja terminar la animación de la bienvenida y las cargas de los ViewModels de prueba.
        compose.mainClock.advanceTimeBy(4_000)
        compose.onRoot().captureRoboImage("src/test/capturas/$nombre.png", roborazziOptions = OPCIONES)
    }

    @Test
    fun bienvenida() = capturar("bienvenida") { BienvenidaScreen(alCrearCuenta = {}, alIniciarSesion = {}) }

    @Test
    fun bienvenidaOscura() = capturar("bienvenida_oscuro", oscuro = true) { BienvenidaScreen(alCrearCuenta = {}, alIniciarSesion = {}) }

    @Test
    fun inicioSesion() {
        val vm = InicioSesionViewModel(AutenticacionFalsa())
        capturar("inicio_sesion") { InicioSesionScreen(alRegresar = {}, alEntrar = {}, viewModel = vm) }
    }

    @Test
    fun inicioDonador() {
        val vm = InicioViewModel(DonadorFalso(perfilDePrueba(), Elegibilidad(true, false, emptyList(), aviso = "")))
        capturar("inicio_donador") { InicioScreen(alAbrirAjustes = {}, alEditarPerfil = {}, viewModel = vm) }
    }

    @Test
    fun inicioDonadorOscuro() {
        val vm = InicioViewModel(DonadorFalso(perfilDePrueba(), Elegibilidad(true, false, emptyList(), aviso = "")))
        capturar("inicio_donador_oscuro", oscuro = true) { InicioScreen(alAbrirAjustes = {}, alEditarPerfil = {}, viewModel = vm) }
    }

    @Test
    fun panelHospital() {
        val vm = PanelHospitalViewModel(HospitalFalso())
        capturar("panel_hospital") { PanelHospitalScreen(alNuevaUrgencia = {}, alAbrir = {}, alAjustes = {}, viewModel = vm) }
    }

    @Test
    fun administracion() = capturar("administracion") {
        AdministracionScreen(alRegresar = {}, alHospitales = {}, alReglas = {}, alDonadores = {})
    }

    @Test
    fun administracionOscura() = capturar("administracion_oscuro", oscuro = true) {
        AdministracionScreen(alRegresar = {}, alHospitales = {}, alReglas = {}, alDonadores = {})
    }

    @Test
    fun panelHospitalOscuro() {
        val vm = PanelHospitalViewModel(HospitalFalso())
        capturar("panel_hospital_oscuro", oscuro = true) {
            PanelHospitalScreen(alNuevaUrgencia = {}, alAbrir = {}, alAjustes = {}, viewModel = vm)
        }
    }
}
