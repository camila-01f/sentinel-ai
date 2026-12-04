package com.ujmd.sentinelai.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ujmd.sentinelai.data.AsistenteIaApi
import com.ujmd.sentinelai.data.AsistenteRequest
import com.ujmd.sentinelai.data.AsistenteResponse
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException

@Composable
fun AsistenteScreen(
    api: AsistenteIaApi,
    onVolver: () -> Unit
) {
    var pregunta by remember { mutableStateOf("") }
    var resultado by remember {
        mutableStateOf<AsistenteResponse?>(null)
    }
    var cargando by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val scope = rememberCoroutineScope()

    val ejemplos = listOf(
        "Cuantos incidentes criticos hay abiertos?",
        "Cuantos recursos estan disponibles?",
        "Cuantos incidentes hay por categoria?",
        "Cuantos incidentes hay por prioridad?",
        "Cuantos incidentes estan resueltos?",
        "Cuantos incidentes estan pendientes de atencion?"
    )

    fun consultar() {
        val texto = pregunta.trim()

        if (cargando || texto.length !in 3..500) return

        cargando = true
        error = null
        resultado = null

        scope.launch {
            try {
                resultado = api.consultarAsistente(
                    AsistenteRequest(texto)
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                error = when (e.code()) {
                    400 -> "Pregunta invalida."
                    401 -> "Tu sesion ha expirado."
                    403 -> "Acceso exclusivo del supervisor."
                    else -> "Error del servidor. Intenta nuevamente."
                }
            } catch (e: Exception) {
                error = "No se pudo conectar con el servidor."
            } finally {
                cargando = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedButton(onClick = onVolver) {
            Text("Volver")
        }

        Text(
            "Asistente inteligente",
            style = MaterialTheme.typography.headlineSmall
        )

        Text("Consulta los datos operativos de Sentinel AI.")

        OutlinedTextField(
            value = pregunta,
            onValueChange = {
                if (it.length <= 500) {
                    pregunta = it
                    resultado = null
                    error = null
                }
            },
            label = { Text("Escribe tu pregunta") },
            supportingText = {
                Text("${pregunta.length}/500")
            },
            enabled = !cargando,
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = { consultar() },
            enabled = !cargando &&
                pregunta.trim().length in 3..500,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Consultar")
        }

        if (cargando) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth()
            )
            Text("Consultando datos...")
        }

        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error)
        }

        resultado?.let { respuesta ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement =
                        Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        if (respuesta.soportada)
                            "Resultado"
                        else "Consulta no soportada",
                        style = MaterialTheme.typography.titleMedium
                    )

                    Text(respuesta.respuesta)
                    HorizontalDivider()
                    Text("Fuente: ${respuesta.fuente}")
                }
            }
        }

        Text(
            "Preguntas sugeridas",
            style = MaterialTheme.typography.titleMedium
        )

        ejemplos.forEach { ejemplo ->
            OutlinedButton(
                onClick = {
                    pregunta = ejemplo
                    resultado = null
                    error = null
                },
                enabled = !cargando,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(ejemplo)
            }
        }
    }
}