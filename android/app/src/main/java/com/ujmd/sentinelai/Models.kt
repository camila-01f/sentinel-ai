package com.ujmd.sentinelai

import com.google.gson.annotations.SerializedName

// --- AUTENTICACIÓN ---
data class LoginRequest(
    val correo: String,
    val password: String
)

data class LoginResponse(
    val token: String? = null,
    val accessToken: String? = null,
    val rol: String? = null,
    val nombre: String? = null,
    val usuario: UsuarioDto? = null
) {
    fun resolvedToken(): String = token ?: accessToken ?: ""
    fun resolvedRol(): String = rol ?: usuario?.rol ?: "AGENTE"
    fun resolvedNombre(): String = nombre ?: usuario?.nombre ?: "Usuario"
}

data class UsuarioDto(
    val id: Long? = null,
    val nombre: String? = null,
    val correo: String? = null,
    val rol: String? = null
)

// --- CATÁLOGOS ---
data class CatalogoItem(
    val id: Long,
    val nombre: String,
    val descripcion: String? = null
)

// --- INCIDENTES ---
data class Incidente(
    val id: Long? = null,
    val uuid: String? = null,
    val descripcion: String = "",
    val origen: String? = "TEXTO",
    val latitud: Double? = null,
    val longitud: Double? = null,
    val referencia: String? = null,
    @SerializedName("categoriaId") val categoriaId: Long? = null,
    @SerializedName("categoriaNombre") val categoriaNombre: String? = null,
    val categoria: CatalogoItem? = null,
    @SerializedName("prioridadNombre") val prioridadNombre: String? = null,
    val prioridad: CatalogoItem? = null,
    @SerializedName("estadoNombre") val estadoNombre: String? = null,
    val estado: CatalogoItem? = null,
    val fechaReporte: String? = null
) {
    fun displayCategoria(): String = categoria?.nombre ?: categoriaNombre ?: "Sin clasificar"
    fun displayPrioridad(): String = prioridad?.nombre ?: prioridadNombre ?: "Media"
    fun displayEstado(): String = estado?.nombre ?: estadoNombre ?: "Reportado"
}

data class IncidenteRequest(
    val uuid: String,
    val descripcion: String,
    val origen: String,
    val latitud: Double,
    val longitud: Double,
    val referencia: String,
    val categoriaId: Long? = null
)

// --- RECURSOS ---
data class Recurso(
    val id: Long? = null,
    val nombre: String = "",
    @SerializedName("tipoRecursoId") val tipoRecursoId: Long? = null,
    @SerializedName("tipoNombre") val tipoNombre: String? = null,
    val tipoRecurso: CatalogoItem? = null,
    val disponible: Boolean = true
) {
    fun displayTipo(): String = tipoRecurso?.nombre ?: tipoNombre ?: "Unidad Municipal"
}

data class RecursoRequest(
    val nombre: String,
    val tipoRecursoId: Long,
    val disponible: Boolean
)

// --- ENTREGA 3: ASIGNACIÓN, ESTADO Y BITÁCORA ---
data class AsignacionRequest(
    val incidenteId: Long,
    val recursoId: Long,
    val observaciones: String? = null
)

data class CambioEstadoRequest(
    val estadoId: Long,
    val comentario: String
)

data class BitacoraItem(
    val id: Long? = null,
    val accion: String = "",
    val detalle: String? = null,
    val usuarioNombre: String? = null,
    val fecha: String? = null
)

// --- ENTREGA 3: SINCRONIZACIÓN OFFLINE (UUID) ---
data class SyncRequest(
    val incidentes: List<IncidenteRequest>
)

data class SyncResultado(
    val uuid: String?,
    val resultado: String,
    val incidenteId: Long?,
    val mensaje: String?
)

data class SyncResponse(
    val detalle: List<SyncResultado>? = null,
    val procesados: Int = 0,
    val duplicadosOmitidos: Int = 0,
    val mensaje: String? = null
)

// --- ENTREGA 3: DASHBOARD OPERATIVO ---
data class DashboardIndicadores(
    val totalIncidentes: Int = 0,
    val pendientes: Int = 0,
    val enProceso: Int = 0,
    val resueltos: Int = 0,
    val criticos: Int = 0,
    val recursosDisponibles: Int = 0
)

fun SyncResponse.uuidsConfirmados(enviados: List<String>): List<String> {
    return detalle.orEmpty()
        .filter {
            it.resultado in listOf("CREADO", "DUPLICADO") &&
                it.incidenteId != null
        }
        .mapNotNull { it.uuid }
        .filter { it in enviados }
        .distinct()
}