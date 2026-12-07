package mx.gotadevida.core.di

import android.content.Context
import androidx.room.Room
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import java.util.concurrent.TimeUnit
import javax.inject.Singleton
import kotlinx.serialization.json.Json
import mx.gotadevida.BuildConfig
import mx.gotadevida.administracion.repository.AdministracionApi
import mx.gotadevida.administracion.repository.AdministracionRepository
import mx.gotadevida.administracion.repository.AdministracionRepositoryRed
import mx.gotadevida.ajustes.repository.AjustesApi
import mx.gotadevida.ajustes.repository.AjustesRepository
import mx.gotadevida.ajustes.repository.AjustesRepositoryRed
import mx.gotadevida.autenticacion.repository.AutenticacionApi
import mx.gotadevida.autenticacion.repository.AutenticacionRepository
import mx.gotadevida.autenticacion.repository.AutenticacionRepositoryRed
import mx.gotadevida.chatbot.repository.ChatApi
import mx.gotadevida.chatbot.repository.ChatDao
import mx.gotadevida.chatbot.repository.ChatRepository
import mx.gotadevida.chatbot.repository.ChatRepositoryLocalYRed
import mx.gotadevida.cita.repository.CitaApi
import mx.gotadevida.cita.repository.CitaDao
import mx.gotadevida.cita.repository.CitaRepository
import mx.gotadevida.cita.repository.CitaRepositoryLocalYRed
import mx.gotadevida.cita.repository.EjecutorAgendarCita
import mx.gotadevida.core.database.GotaDatabase
import mx.gotadevida.core.network.InterceptorToken
import mx.gotadevida.core.network.RenovadorSesion
import mx.gotadevida.core.sesion.AlmacenSesion
import mx.gotadevida.core.sesion.AlmacenSesionDataStore
import mx.gotadevida.core.sync.AccionPendienteDao
import mx.gotadevida.core.sync.ColaDeSalida
import mx.gotadevida.core.sync.ColaDeSalidaRoom
import mx.gotadevida.core.sync.EjecutorDeAccion
import mx.gotadevida.donador.repository.DonadorApi
import mx.gotadevida.donador.repository.DonadorDao
import mx.gotadevida.donador.repository.DonadorRepository
import mx.gotadevida.donador.repository.DonadorRepositoryLocalYRed
import mx.gotadevida.donador.service.ActualizadorWidget
import mx.gotadevida.donador.ui.ActualizadorWidgetGlance
import mx.gotadevida.historial.repository.HistorialApi
import mx.gotadevida.historial.repository.HistorialDao
import mx.gotadevida.historial.repository.HistorialRepository
import mx.gotadevida.historial.repository.HistorialRepositoryLocalYRed
import mx.gotadevida.hospital.repository.HospitalApi
import mx.gotadevida.hospital.repository.HospitalRepository
import mx.gotadevida.hospital.repository.HospitalRepositoryRed
import mx.gotadevida.notificaciones.repository.DispositivoApi
import mx.gotadevida.solicitud.repository.EjecutorResponderUrgencia
import mx.gotadevida.solicitud.repository.SolicitudApi
import mx.gotadevida.solicitud.repository.SolicitudDao
import mx.gotadevida.solicitud.repository.SolicitudRepository
import mx.gotadevida.solicitud.repository.SolicitudRepositoryLocalYRed
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/** Red: un solo Retrofit para toda la app, con token y renovación automática. */
@Module
@InstallIn(SingletonComponent::class)
object ModuloRed {

    @Provides
    @Singleton
    fun json(): Json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    @Provides
    @Singleton
    fun clienteHttp(almacen: AlmacenSesion, json: Json): OkHttpClient {
        val registro = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
        }
        // Render gratis tarda cerca de un minuto en despertar: tiempos de espera generosos.
        return OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(70, TimeUnit.SECONDS)
            .addInterceptor(InterceptorToken(almacen))
            .addInterceptor(registro)
            .authenticator(RenovadorSesion(almacen, BuildConfig.API_BASE_URL, json))
            .build()
    }

    @Provides
    @Singleton
    fun retrofit(cliente: OkHttpClient, json: Json): Retrofit = Retrofit.Builder()
        .baseUrl(BuildConfig.API_BASE_URL)
        .client(cliente)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    @Provides
    @Singleton
    fun autenticacionApi(retrofit: Retrofit): AutenticacionApi = retrofit.create(AutenticacionApi::class.java)

    @Provides
    @Singleton
    fun donadorApi(retrofit: Retrofit): DonadorApi = retrofit.create(DonadorApi::class.java)

    @Provides
    @Singleton
    fun solicitudApi(retrofit: Retrofit): SolicitudApi = retrofit.create(SolicitudApi::class.java)

    @Provides
    @Singleton
    fun hospitalApi(retrofit: Retrofit): HospitalApi = retrofit.create(HospitalApi::class.java)

    @Provides
    @Singleton
    fun administracionApi(retrofit: Retrofit): AdministracionApi = retrofit.create(AdministracionApi::class.java)

    @Provides
    @Singleton
    fun dispositivoApi(retrofit: Retrofit): DispositivoApi = retrofit.create(DispositivoApi::class.java)

    @Provides
    @Singleton
    fun citaApi(retrofit: Retrofit): CitaApi = retrofit.create(CitaApi::class.java)

    @Provides
    @Singleton
    fun historialApi(retrofit: Retrofit): HistorialApi = retrofit.create(HistorialApi::class.java)

    @Provides
    @Singleton
    fun chatApi(retrofit: Retrofit): ChatApi = retrofit.create(ChatApi::class.java)

    @Provides
    @Singleton
    fun ajustesApi(retrofit: Retrofit): AjustesApi = retrofit.create(AjustesApi::class.java)
}

@Module
@InstallIn(SingletonComponent::class)
object ModuloBaseDeDatos {

    @Provides
    @Singleton
    fun baseDeDatos(@ApplicationContext contexto: Context): GotaDatabase =
        Room.databaseBuilder(contexto, GotaDatabase::class.java, GotaDatabase.NOMBRE)
            // Prototipo: si cambia el esquema se reconstruye la copia local (todo se vuelve a bajar de la API).
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides
    fun donadorDao(baseDeDatos: GotaDatabase): DonadorDao = baseDeDatos.donadorDao()

    @Provides
    fun solicitudDao(baseDeDatos: GotaDatabase): SolicitudDao = baseDeDatos.solicitudDao()

    @Provides
    fun accionPendienteDao(baseDeDatos: GotaDatabase): AccionPendienteDao = baseDeDatos.accionPendienteDao()

    @Provides
    fun citaDao(baseDeDatos: GotaDatabase): CitaDao = baseDeDatos.citaDao()

    @Provides
    fun historialDao(baseDeDatos: GotaDatabase): HistorialDao = baseDeDatos.historialDao()

    @Provides
    fun chatDao(baseDeDatos: GotaDatabase): ChatDao = baseDeDatos.chatDao()
}

/** Une cada interfaz con su implementación. Las pruebas usan versiones falsas de las mismas interfaces. */
@Module
@InstallIn(SingletonComponent::class)
abstract class ModuloEnlaces {

    @Binds
    @Singleton
    abstract fun almacenSesion(implementacion: AlmacenSesionDataStore): AlmacenSesion

    @Binds
    abstract fun autenticacionRepository(implementacion: AutenticacionRepositoryRed): AutenticacionRepository

    @Binds
    abstract fun donadorRepository(implementacion: DonadorRepositoryLocalYRed): DonadorRepository

    @Binds
    abstract fun solicitudRepository(implementacion: SolicitudRepositoryLocalYRed): SolicitudRepository

    @Binds
    abstract fun hospitalRepository(implementacion: HospitalRepositoryRed): HospitalRepository

    @Binds
    abstract fun administracionRepository(implementacion: AdministracionRepositoryRed): AdministracionRepository

    @Binds
    abstract fun colaDeSalida(implementacion: ColaDeSalidaRoom): ColaDeSalida

    /** Cada funcionalidad agrega aquí cómo mandar sus acciones guardadas sin conexión. */
    @Binds
    @IntoSet
    abstract fun ejecutorResponderUrgencia(implementacion: EjecutorResponderUrgencia): EjecutorDeAccion

    @Binds
    @IntoSet
    abstract fun ejecutorAgendarCita(implementacion: EjecutorAgendarCita): EjecutorDeAccion

    @Binds
    abstract fun citaRepository(implementacion: CitaRepositoryLocalYRed): CitaRepository

    @Binds
    abstract fun historialRepository(implementacion: HistorialRepositoryLocalYRed): HistorialRepository

    @Binds
    abstract fun chatRepository(implementacion: ChatRepositoryLocalYRed): ChatRepository

    @Binds
    abstract fun ajustesRepository(implementacion: AjustesRepositoryRed): AjustesRepository

    @Binds
    abstract fun actualizadorWidget(implementacion: ActualizadorWidgetGlance): ActualizadorWidget
}
