package mx.gotadevida.autenticacion.service

import java.time.Clock
import java.util.UUID
import mx.gotadevida.autenticacion.entity.GoogleSolicitud
import mx.gotadevida.autenticacion.entity.LoginSolicitud
import mx.gotadevida.autenticacion.entity.RefrescoSolicitud
import mx.gotadevida.autenticacion.entity.RegistroSolicitud
import mx.gotadevida.autenticacion.entity.SesionRespuesta
import mx.gotadevida.autenticacion.entity.Usuario
import mx.gotadevida.autenticacion.entity.UsuarioHospitalSolicitud
import mx.gotadevida.autenticacion.entity.UsuarioPublico
import mx.gotadevida.autenticacion.entity.aPublico
import mx.gotadevida.autenticacion.repository.UsuarioRepository
import mx.gotadevida.core.dominio.DirectorioUsuarios
import mx.gotadevida.core.errores.Conflicto
import mx.gotadevida.core.errores.DatosInvalidos
import mx.gotadevida.core.errores.NoAutorizado
import mx.gotadevida.core.errores.NoEncontrado
import mx.gotadevida.core.errores.Prohibido
import mx.gotadevida.core.errores.validar
import mx.gotadevida.core.seguridad.HasherContrasenas
import mx.gotadevida.core.seguridad.JwtServicio
import mx.gotadevida.core.seguridad.Rol
import mx.gotadevida.core.validacion.Validaciones.normalizarEmail
import mx.gotadevida.core.validacion.Validaciones.normalizarTelefono
import mx.gotadevida.core.validacion.Validaciones.validarContrasena
import mx.gotadevida.core.validacion.Validaciones.validarNombre
import org.slf4j.LoggerFactory

/**
 * Registro e inicio de sesión. Al registrar un donador también se crea su perfil
 * vacío por medio de [crearPerfilDonador] (lo provee la funcionalidad donador).
 */
class AutenticacionService(
    private val usuarios: UsuarioRepository,
    private val jwt: JwtServicio,
    private val hasher: HasherContrasenas,
    private val verificadorGoogle: VerificadorGoogle?,
    private val crearPerfilDonador: suspend (usuarioId: String, nombre: String, telefono: String?) -> Unit,
    private val reloj: Clock = Clock.systemUTC()
) : DirectorioUsuarios {
    private val log = LoggerFactory.getLogger(AutenticacionService::class.java)

    suspend fun registrarDonador(solicitud: RegistroSolicitud): SesionRespuesta {
        validar(solicitud.aceptaAvisoPrivacidad) { "Debes aceptar el aviso de privacidad para crear tu cuenta." }
        val nombre = validarNombre(solicitud.nombre)
        val email = normalizarEmail(solicitud.email)
        validarContrasena(solicitud.password)
        val telefono = normalizarTelefono(solicitud.telefono)

        if (usuarios.buscarPorEmail(email) != null) throw Conflicto("Ya existe una cuenta con ese correo.")
        val usuario = Usuario(
            id = UUID.randomUUID().toString(),
            email = email,
            nombre = nombre,
            rol = Rol.DONADOR,
            creadoEn = reloj.instant().toString(),
            passwordHash = hasher.hashear(solicitud.password)
        )
        usuarios.crear(usuario)
        crearPerfilDonador(usuario.id, nombre, telefono)
        return sesion(usuario)
    }

    suspend fun iniciarSesion(solicitud: LoginSolicitud): SesionRespuesta {
        val usuario = usuarios.buscarPorEmail(solicitud.email.trim().lowercase()) ?: throw NoAutorizado()
        val hash = usuario.passwordHash ?: throw NoAutorizado("Esta cuenta inicia sesión con Google.")
        if (!hasher.verificar(solicitud.password, hash)) throw NoAutorizado()
        return sesion(usuario)
    }

    suspend fun iniciarSesionConGoogle(solicitud: GoogleSolicitud): SesionRespuesta {
        val verificador = verificadorGoogle
            ?: throw DatosInvalidos("El inicio de sesión con Google no está configurado en el servidor.")
        val cuenta = verificador.verificar(solicitud.idToken)
            ?: throw NoAutorizado("No pudimos verificar tu cuenta de Google.")

        usuarios.buscarPorGoogleId(cuenta.googleId)?.let { return sesion(it) }

        val email = cuenta.email.lowercase()
        val existente = usuarios.buscarPorEmail(email)
        if (existente != null) {
            // Vincula la cuenta de Google a la cuenta que ya tenía ese correo.
            val vinculado = existente.copy(googleId = cuenta.googleId)
            usuarios.actualizar(vinculado)
            return sesion(vinculado)
        }

        val nuevo = Usuario(
            id = UUID.randomUUID().toString(),
            email = email,
            nombre = cuenta.nombre,
            rol = Rol.DONADOR,
            creadoEn = reloj.instant().toString(),
            googleId = cuenta.googleId
        )
        usuarios.crear(nuevo)
        crearPerfilDonador(nuevo.id, nuevo.nombre, null)
        return sesion(nuevo)
    }

    suspend fun refrescar(solicitud: RefrescoSolicitud): SesionRespuesta {
        val usuarioId = jwt.verificarRefresco(solicitud.tokenRefresco)
        val usuario = usuarios.buscarPorId(usuarioId) ?: throw NoAutorizado("Tu sesión expiró. Inicia sesión de nuevo.")
        return sesion(usuario)
    }

    /** Crea la cuenta con la que el personal de un banco de sangre entra a la app. */
    suspend fun crearUsuarioHospital(hospitalId: String, solicitud: UsuarioHospitalSolicitud): UsuarioPublico {
        val email = normalizarEmail(solicitud.email)
        validarContrasena(solicitud.password)
        val usuario = Usuario(
            id = UUID.randomUUID().toString(),
            email = email,
            nombre = validarNombre(solicitud.nombre),
            rol = Rol.HOSPITAL,
            creadoEn = reloj.instant().toString(),
            passwordHash = hasher.hashear(solicitud.password),
            hospitalId = hospitalId
        )
        usuarios.crear(usuario)
        return usuario.aPublico()
    }

    /**
     * Deja la cuenta de administrador igual a ADMIN_EMAIL y ADMIN_PASSWORD (se llama al arrancar):
     * la crea si no hay ninguna y, si ya existe, le pone ese correo y esa contraseña.
     */
    suspend fun asegurarAdministrador(email: String, password: String) {
        val correo = normalizarEmail(email)
        val conCorreo = usuarios.buscarPorEmail(correo)
        if (conCorreo != null && conCorreo.rol != Rol.ADMIN) {
            log.warn("ADMIN_EMAIL ya pertenece a una cuenta que no es de administrador; no se cambió nada.")
            return
        }
        val admin = conCorreo ?: usuarios.conRol(Rol.ADMIN).firstOrNull()
        if (admin != null) {
            val mismaContrasena = admin.passwordHash?.let { hasher.verificar(password, it) } == true
            if (admin.email == correo && mismaContrasena) return
            usuarios.actualizar(
                admin.copy(
                    email = correo,
                    passwordHash = if (mismaContrasena) admin.passwordHash else hasher.hashear(password)
                )
            )
            log.info("Cuenta de administrador actualizada con ADMIN_EMAIL y ADMIN_PASSWORD.")
            return
        }
        usuarios.crear(
            Usuario(
                id = UUID.randomUUID().toString(),
                email = correo,
                nombre = "Administración Gota de Vida",
                rol = Rol.ADMIN,
                creadoEn = reloj.instant().toString(),
                passwordHash = hasher.hashear(password)
            )
        )
    }

    /** Guarda el token de notificaciones del teléfono (máximo 5 teléfonos por cuenta). */
    suspend fun registrarDispositivo(usuarioId: String, token: String) {
        val limpio = token.trim()
        validar(limpio.length in 20..4096) { "El token del dispositivo no es válido." }
        val usuario = usuarios.buscarPorId(usuarioId) ?: throw NoAutorizado("Tu sesión expiró. Inicia sesión de nuevo.")
        if (limpio in usuario.tokensFcm) return
        // Un token pertenece a un solo teléfono: si otra cuenta lo tenía, se le quita.
        usuarios.conTokenFcm(limpio).filter { it.id != usuarioId }.forEach {
            usuarios.actualizar(it.copy(tokensFcm = it.tokensFcm - limpio))
        }
        usuarios.actualizar(usuario.copy(tokensFcm = (usuario.tokensFcm + limpio).takeLast(5)))
    }

    /**
     * Derecho de cancelación (ARCO): borra la cuenta del donador, su perfil, su conversación
     * y sus citas pendientes. Las donaciones ya confirmadas quedan solo con un id interno
     * como registro del banco de sangre.
     */
    suspend fun eliminarCuenta(usuarioId: String, borrarDatosRelacionados: suspend (String) -> Unit) {
        val usuario = usuarios.buscarPorId(usuarioId) ?: return
        if (usuario.rol != Rol.DONADOR) throw Prohibido("Las cuentas de hospital las administra el ADMIN.")
        borrarDatosRelacionados(usuarioId)
        usuarios.borrar(usuarioId)
    }

    suspend fun hospitalDe(usuarioId: String): String? = usuarios.buscarPorId(usuarioId)?.hospitalId

    /** Para el ADMIN: todas las cuentas de un rol, por nombre. */
    suspend fun listar(rol: Rol): List<UsuarioPublico> = usuarios.conRol(rol).sortedBy { it.nombre.lowercase() }.map { it.aPublico() }

    /** Para el ADMIN: las cuentas del personal de un hospital. */
    suspend fun cuentasDeHospital(hospitalId: String): List<UsuarioPublico> =
        usuarios.deHospital(hospitalId).sortedBy { it.nombre.lowercase() }.map { it.aPublico() }

    /** El ADMIN borra una cuenta de donador o de hospital. La del administrador no se puede borrar. */
    suspend fun eliminarPorAdmin(usuarioId: String, borrarDatosDelDonador: suspend (String) -> Unit) {
        val usuario = usuarios.buscarPorId(usuarioId) ?: throw NoEncontrado("No existe esa cuenta.")
        if (usuario.rol == Rol.ADMIN) throw Prohibido("La cuenta de administrador no se puede eliminar.")
        if (usuario.rol == Rol.DONADOR) borrarDatosDelDonador(usuarioId)
        usuarios.borrar(usuarioId)
    }

    /** El ADMIN le pone una contraseña nueva a cualquier cuenta (por ejemplo, si alguien la olvidó). */
    suspend fun restablecerPorAdmin(usuarioId: String, password: String) {
        validarContrasena(password)
        val usuario = usuarios.buscarPorId(usuarioId) ?: throw NoEncontrado("No existe esa cuenta.")
        usuarios.actualizar(usuario.copy(passwordHash = hasher.hashear(password)))
    }

    /** Al eliminar un hospital se borran las cuentas de su personal. */
    suspend fun borrarCuentasDeHospital(hospitalId: String) {
        usuarios.deHospital(hospitalId).forEach { usuarios.borrar(it.id) }
    }

    override suspend fun tokensFcm(usuarioIds: Collection<String>): List<String> =
        if (usuarioIds.isEmpty()) emptyList() else usuarios.buscarPorIds(usuarioIds).flatMap { it.tokensFcm }.distinct()

    override suspend fun usuariosDeHospital(hospitalId: String): List<String> = usuarios.deHospital(hospitalId).map {
        it.id
    }

    override suspend fun quitarTokenFcm(token: String) {
        usuarios.conTokenFcm(token).forEach { usuarios.actualizar(it.copy(tokensFcm = it.tokensFcm - token)) }
    }

    private fun sesion(usuario: Usuario) = SesionRespuesta(
        usuario = usuario.aPublico(),
        tokens = jwt.crearTokens(usuario.id, usuario.rol)
    )
}
