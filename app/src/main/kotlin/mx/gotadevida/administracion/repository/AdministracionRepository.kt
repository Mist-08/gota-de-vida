package mx.gotadevida.administracion.repository

import javax.inject.Inject
import mx.gotadevida.administracion.entity.CuentaAdmin
import mx.gotadevida.administracion.entity.DatosHospital
import mx.gotadevida.administracion.entity.HospitalAdmin
import mx.gotadevida.administracion.entity.NuevaContrasena
import mx.gotadevida.administracion.entity.NuevaCuentaHospital
import mx.gotadevida.administracion.entity.ReglasAdmin
import mx.gotadevida.core.network.Resultado
import mx.gotadevida.core.network.llamarApi
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface AdministracionApi {
    @GET("api/v1/hospitales")
    suspend fun hospitales(): List<HospitalAdmin>

    @POST("api/v1/hospitales")
    suspend fun crearHospital(@Body datos: DatosHospital): HospitalAdmin

    @PUT("api/v1/hospitales/{id}")
    suspend fun editarHospital(@Path("id") id: String, @Body datos: DatosHospital): HospitalAdmin

    @DELETE("api/v1/hospitales/{id}")
    suspend fun eliminarHospital(@Path("id") id: String)

    @GET("api/v1/hospitales/{id}/usuarios")
    suspend fun cuentasDeHospital(@Path("id") id: String): List<CuentaAdmin>

    @POST("api/v1/hospitales/{id}/usuarios")
    suspend fun crearCuenta(@Path("id") id: String, @Body cuenta: NuevaCuentaHospital): CuentaAdmin

    @GET("api/v1/usuarios")
    suspend fun usuarios(@Query("rol") rol: String): List<CuentaAdmin>

    @DELETE("api/v1/usuarios/{id}")
    suspend fun eliminarUsuario(@Path("id") id: String)

    @PUT("api/v1/usuarios/{id}/password")
    suspend fun restablecerContrasena(@Path("id") id: String, @Body contrasena: NuevaContrasena)

    @GET("api/v1/reglas-elegibilidad")
    suspend fun reglas(): ReglasAdmin

    @PUT("api/v1/reglas-elegibilidad")
    suspend fun guardarReglas(@Body reglas: ReglasAdmin): ReglasAdmin
}

/** Todo lo que administra la cuenta ADMIN. Siempre en línea: son cambios que no deben quedarse a medias. */
interface AdministracionRepository {
    suspend fun hospitales(): Resultado<List<HospitalAdmin>>

    suspend fun crearHospital(datos: DatosHospital): Resultado<HospitalAdmin>

    suspend fun editarHospital(id: String, datos: DatosHospital): Resultado<HospitalAdmin>

    suspend fun eliminarHospital(id: String): Resultado<Unit>

    suspend fun cuentasDeHospital(id: String): Resultado<List<CuentaAdmin>>

    suspend fun crearCuenta(hospitalId: String, cuenta: NuevaCuentaHospital): Resultado<CuentaAdmin>

    suspend fun donadores(): Resultado<List<CuentaAdmin>>

    /** Quita una cuenta de donador o de hospital. */
    suspend fun eliminarCuenta(id: String): Resultado<Unit>

    /** Le pone una contraseña nueva a cualquier cuenta. */
    suspend fun restablecerContrasena(id: String, password: String): Resultado<Unit>

    suspend fun reglas(): Resultado<ReglasAdmin>

    suspend fun guardarReglas(reglas: ReglasAdmin): Resultado<ReglasAdmin>
}

class AdministracionRepositoryRed @Inject constructor(private val api: AdministracionApi) : AdministracionRepository {
    override suspend fun hospitales() = llamarApi { api.hospitales() }

    override suspend fun crearHospital(datos: DatosHospital) = llamarApi { api.crearHospital(datos) }

    override suspend fun editarHospital(id: String, datos: DatosHospital) = llamarApi { api.editarHospital(id, datos) }

    override suspend fun eliminarHospital(id: String) = llamarApi { api.eliminarHospital(id) }

    override suspend fun cuentasDeHospital(id: String) = llamarApi { api.cuentasDeHospital(id) }

    override suspend fun crearCuenta(hospitalId: String, cuenta: NuevaCuentaHospital) = llamarApi { api.crearCuenta(hospitalId, cuenta) }

    override suspend fun donadores() = llamarApi { api.usuarios("DONADOR") }

    override suspend fun eliminarCuenta(id: String) = llamarApi { api.eliminarUsuario(id) }

    override suspend fun restablecerContrasena(id: String, password: String) =
        llamarApi { api.restablecerContrasena(id, NuevaContrasena(password)) }

    override suspend fun reglas() = llamarApi { api.reglas() }

    override suspend fun guardarReglas(reglas: ReglasAdmin) = llamarApi { api.guardarReglas(reglas) }
}
