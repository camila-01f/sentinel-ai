package com.ujmd.sentinelai.data

import retrofit2.http.Body
import retrofit2.http.POST

data class AsistenteRequest(
    val pregunta: String
)

data class AsistenteResponse(
    val pregunta: String,
    val respuesta: String,
    val intencion: String,
    val fuente: String,
    val soportada: Boolean,
    val datos: List<Map<String, Any?>>
)

interface AsistenteIaApi {
    @POST("api/ia/asistente")
    suspend fun consultarAsistente(
        @Body request: AsistenteRequest
    ): AsistenteResponse
}