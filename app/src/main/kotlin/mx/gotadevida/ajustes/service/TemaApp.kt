package mx.gotadevida.ajustes.service

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.edit

/** Cómo se ve la app: igual que el teléfono, siempre clara o siempre oscura. */
enum class ModoTema(val modoNocturno: Int) {
    SISTEMA(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM),
    CLARO(AppCompatDelegate.MODE_NIGHT_NO),
    OSCURO(AppCompatDelegate.MODE_NIGHT_YES)
}

/** Guarda el modo elegido en el teléfono y lo aplica a toda la app desde que abre. */
object TemaApp {
    private const val ARCHIVO = "ajustes_tema"
    private const val CLAVE = "modo"

    private fun preferencias(contexto: Context) = contexto.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE)

    fun actual(contexto: Context): ModoTema = preferencias(contexto).getString(CLAVE, null)
        ?.let { guardado -> ModoTema.entries.firstOrNull { it.name == guardado } }
        ?: ModoTema.SISTEMA

    fun aplicarGuardado(contexto: Context) = AppCompatDelegate.setDefaultNightMode(actual(contexto).modoNocturno)

    fun cambiar(contexto: Context, modo: ModoTema) {
        preferencias(contexto).edit { putString(CLAVE, modo.name) }
        AppCompatDelegate.setDefaultNightMode(modo.modoNocturno)
    }
}
