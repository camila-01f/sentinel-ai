package com.ujmd.sentinelai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class SentinelViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeStorage : TokenStorage {
        private var token: String? = null
        override fun saveSession(token: String, rol: String, nombre: String) { this.token = token }
        override fun getToken(): String? = token
        override fun getRol(): String = "AGENTE"
        override fun getNombre(): String = "Test"
        override fun getBaseUrl(): String = "http://localhost:8080/"
        override fun saveBaseUrl(url: String) {}
        override fun clear() { token = null }
    }

    private class FakeOfflineQueue : OfflineQueueStorage {
        val guardados = mutableListOf<IncidenteRequest>()
        var syncProgramado = false
        private val countFlow = MutableStateFlow(0)

        override val pendientesCount: Flow<Int> = countFlow

        override suspend fun guardarPendiente(req: IncidenteRequest) {
            guardados.add(req)
            countFlow.value = guardados.size
        }

        override suspend fun obtenerPendientes(): List<IncidenteRequest> = guardados.toList()

        override suspend fun marcarSincronizados(uuids: List<String>) {
            guardados.removeAll { it.uuid in uuids }
            countFlow.value = guardados.size
        }

        override fun programarSyncBackground() {
            syncProgramado = true
        }
    }

    @Test
    fun loginConCamposVacios_muestraErrorValidacion() {
        val vm = LoginViewModel({ throw IllegalStateException("No debe llamar red") }, FakeStorage())
        vm.iniciarSesion("", "") {}
        assertEquals("Ingrese correo y contraseña", vm.error)
    }

    @Test
    fun incidenteConDescripcionCorta_rechazaRegistro() {
        val vm = IncidentesViewModel({ throw IllegalStateException("No debe llamar red") })
        vm.registrarIncidente("Fuego", "TEXTO", 13.6, -89.2, "", null) { _, _ -> }
        assertNotNull(vm.error)
        assertEquals("La descripción debe tener al menos 10 caracteres (HU-02)", vm.error)
    }

    @Test
    fun incidenteSinInternet_guardaEnColaOfflineConUuid() {
        val fakeQueue = FakeOfflineQueue()
        val offlineApi = object : SentinelApi by DummyApi() {
            override suspend fun crearIncidente(request: IncidenteRequest): retrofit2.Response<Incidente> {
                throw IOException("Sin conexión")
            }
        }
        val vm = IncidentesViewModel({ offlineApi }, fakeQueue)
        var guardadoOfflineResultado = false

        vm.registrarIncidente(
            descripcion = "Poste eléctrico caído en avenida principal",
            origen = "TEXTO",
            latitud = 13.69,
            longitud = -89.21,
            referencia = "Frente a parque",
            categoriaId = null
        ) { _, guardadoOffline ->
            guardadoOfflineResultado = guardadoOffline
        }

        assertTrue(guardadoOfflineResultado)
        assertTrue(fakeQueue.syncProgramado)
        assertEquals(1, fakeQueue.guardados.size)
        assertTrue(fakeQueue.guardados.first().uuid.isNotBlank())
    }

    @Test
    fun recursoConNombreVacio_rechazaGuardado() {
        val vm = RecursosViewModel { throw IllegalStateException("No debe llamar red") }
        vm.guardarRecurso(null, "   ", 1L, true) {}
        assertEquals("El nombre del recurso es obligatorio", vm.error)
    }

    private open class DummyApi : SentinelApi {

        override suspend fun obtenerPorIncidente(
            incidenteId: Long
        ): com.ujmd.sentinelai.data.SugerenciaIaResponse =
            error("IA no utilizada en esta prueba")

        override suspend fun guardar(
            request: com.ujmd.sentinelai.data.SugerenciaIaRequest
        ): com.ujmd.sentinelai.data.SugerenciaIaResponse =
            error("IA no utilizada en esta prueba")

        override suspend fun consultar(
            id: Long
        ): com.ujmd.sentinelai.data.SugerenciaIaResponse =
            error("IA no utilizada en esta prueba")

        override suspend fun validar(
            id: Long,
            request: com.ujmd.sentinelai.data.ValidacionIaRequest
        ): com.ujmd.sentinelai.data.SugerenciaIaResponse =
            error("IA no utilizada en esta prueba")

        override suspend fun clasificar(
            request: com.ujmd.sentinelai.data.ClasificacionRequest
        ): com.ujmd.sentinelai.data.ClasificacionResponse =
            error("IA no utilizada en esta prueba")

        override suspend fun consultarAsistente(
            request: com.ujmd.sentinelai.data.AsistenteRequest
        ): com.ujmd.sentinelai.data.AsistenteResponse =
            error("IA no utilizada en esta prueba")

        override suspend fun login(request: LoginRequest) = throw NotImplementedError()
        override suspend fun getCategorias() = emptyList<CatalogoItem>()
        override suspend fun getIncidentes() = emptyList<Incidente>()
        override suspend fun crearIncidente(request: IncidenteRequest) = throw NotImplementedError()
        override suspend fun getRecursos() = emptyList<Recurso>()
        override suspend fun crearRecurso(request: RecursoRequest) = throw NotImplementedError()
        override suspend fun actualizarRecurso(id: Long, request: RecursoRequest) = throw NotImplementedError()
        override suspend fun eliminarRecurso(id: Long) = throw NotImplementedError()
        override suspend fun asignarRecurso(request: AsignacionRequest) = throw NotImplementedError()
        override suspend fun cambiarEstadoIncidente(id: Long, request: CambioEstadoRequest) = throw NotImplementedError()
        override suspend fun getBitacora(id: Long) = emptyList<BitacoraItem>()
        override suspend fun sincronizarIncidentes(request: SyncRequest) = throw NotImplementedError()
        override suspend fun getIndicadores() = DashboardIndicadores()
    }
}