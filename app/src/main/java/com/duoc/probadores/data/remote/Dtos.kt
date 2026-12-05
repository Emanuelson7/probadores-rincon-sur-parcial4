
package com.duoc.probadores.data.remote

// ---------- AUTH SERVICE ----------

data class LoginDto(val correo: String, val clave: String)

data class RegistroDto(
    val nombre: String,
    val rut: String,
    val correo: String,
    val cargo: String,
    val clave: String,
    val aceptaTerminos: Boolean,
    val tiendaId: Int
)

data class CambiarTiendaDto(val tiendaId: Int)

data class UsuarioDto(
    val id: Int,
    val nombre: String,
    val rut: String,
    val correo: String,
    val cargo: String,
    val rol: String,
    val tiendaId: Int
)

// ---------- TIENDAS SERVICE ----------

data class TiendaResumenDto(
    val id: Int,
    val nombre: String,
    val total: Int,
    val fueraServicio: Int
)

data class TiendaDto(
    val id: Long,
    val nombre: String
)

data class CrearTiendaDto(
    val nombre: String,
    val cantidadProbadores: Int
)

data class ActualizarTiendaDto(
    val nombre: String
)

data class ProbadorDto(
    val id: Int,
    val tiendaId: Int,
    val numero: Int,
    val ocupado: Boolean,
    val horaInicio: Long?,
    val nota: String,
    val estadoServicio: String,
    val motivoServicio: String
)

data class ServicioDto(val estado: String, val motivo: String)
data class NotaDto(val nota: String)
data class ConfigDto(val tiempoLimiteMin: Int)
data class FilaDto(val clientesEsperando: Int)
data class FilaDeltaDto(val delta: Int)

data class MensajeDto(val mensaje: String)
