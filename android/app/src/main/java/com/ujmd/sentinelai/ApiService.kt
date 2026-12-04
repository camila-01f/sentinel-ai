package com.ujmd.sentinelai

import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.*

interface SentinelApi : com.ujmd.sentinelai.data.SugerenciaIaApi, com.ujmd.sentinelai.data.ClasificacionIaApi, com.ujmd.sentinelai.data.AsistenteIaApi {
    // Entrega 2
    @POST("api/auth/login")
    suspend fun login(@Body request: LoginRequest): Response<LoginResponse>

    @GET("api/categorias")
    suspend fun getCategorias(): List<CatalogoItem>

    @GET("api/incidentes")
    suspend fun getIncidentes(): List<Incidente>

    @POST("api/incidentes")
    suspend fun crearIncidente(@Body request: IncidenteRequest): Response<Incidente>

    @GET("api/recursos")
    suspend fun getRecursos(): List<Recurso>

    @POST("api/recursos")
    suspend fun crearRecurso(@Body request: RecursoRequest): Response<Recurso>

    @PUT("api/recursos/{id}")
    suspend fun actualizarRecurso(@Path("id") id: Long, @Body request: RecursoRequest): Response<Recurso>

    @DELETE("api/recursos/{id}")
    suspend fun eliminarRecurso(@Path("id") id: Long): Response<Unit>

    // Entrega 3
    @POST("api/asignaciones")
    suspend fun asignarRecurso(@Body request: AsignacionRequest): Response<Unit>

    @PATCH("api/incidentes/{id}/estado")
    suspend fun cambiarEstadoIncidente(
        @Path("id") id: Long,
        @Body request: CambioEstadoRequest
    ): Response<Unit>

    @GET("api/incidentes/{id}/bitacora")
    suspend fun getBitacora(@Path("id") id: Long): List<BitacoraItem>

    @POST("api/incidentes/sincronizar")
    suspend fun sincronizarIncidentes(@Body request: SyncRequest): Response<SyncResponse>

    @GET("api/dashboard/indicadores")
    suspend fun getIndicadores(): DashboardIndicadores
}

object RetrofitClient {
    fun create(storage: TokenStorage): SentinelApi {
        val client = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .callTimeout(45, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val builder = chain.request().newBuilder()
                    .addHeader("ngrok-skip-browser-warning", "true")
                val token = storage.getToken()
                if (!token.isNullOrBlank()) {
                    builder.addHeader("Authorization", "Bearer $token")
                }
                chain.proceed(builder.build())
            }
            .build()

        val baseUrl = try {
            val saved = storage.getBaseUrl()
            if (saved.startsWith("http")) saved else "http://10.0.2.2:8080/"
        } catch (_: Exception) {
            "http://10.0.2.2:8080/"
        }

        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(SentinelApi::class.java)
    }
}