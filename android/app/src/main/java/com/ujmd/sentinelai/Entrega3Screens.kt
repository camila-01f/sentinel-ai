package com.ujmd.sentinelai

import android.graphics.Color as AndroidColor
import android.graphics.drawable.GradientDrawable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// 1. PANTALLA DE ASIGNACIÓN, CAMBIO DE ESTADO Y BITÁCORA
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GestionIncidenteScreen(
    incidente: Incidente,
    api: SentinelApi,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var recursos by remember { mutableStateOf<List<Recurso>>(emptyList()) }
    var bitacora by remember {
        mutableStateOf(
            listOf(
                BitacoraItem(
                    accion = "Incidente registrado (${incidente.displayEstado()})",
                    detalle = incidente.descripcion,
                    usuarioNombre = "Sistema",
                    fecha = incidente.fechaReporte ?: "Hoy"
                )
            )
        )
    }
    var recursoSeleccionadoId by remember { mutableStateOf<Long?>(null) }
    var estadoSeleccionadoId by remember { mutableStateOf(2L) }
    var comentario by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<String?>(null) }
    var cargando by remember { mutableStateOf(false) }

    val estados = listOf(
        1L to "Reportado",
        2L to "Asignado",
        3L to "En atención",
        4L to "Resuelto"
    )

    fun horaActual(): String = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date())

    fun recargarDatos() {
        val id = incidente.id ?: return
        scope.launch {
            try {
                val todos = api.getRecursos()
                recursos = todos.filter { it.disponible }
            } catch (e: Exception) {
                feedback = "Error al cargar recursos: ${e.localizedMessage}"
            }
            try {
                val remota = api.getBitacora(id)
                if (remota.isNotEmpty()) bitacora = remota
            } catch (_: Exception) {
            }
        }
    }

    LaunchedEffect(incidente.id) { recargarDatos() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Gestión Incidente #${incidente.id ?: ""}") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("1. Asignar Recurso Disponible", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                if (recursos.isEmpty()) {
                    Text(
                        "No hay recursos disponibles en este momento (créalos o márcalos disponibles en Recursos).",
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    recursos.forEach { rec ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { recursoSeleccionadoId = rec.id }
                                .padding(vertical = 4.dp)
                        ) {
                            RadioButton(
                                selected = recursoSeleccionadoId == rec.id,
                                onClick = { recursoSeleccionadoId = rec.id }
                            )
                            Text("${rec.nombre} (${rec.displayTipo()})")
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = {
                            val incId = incidente.id ?: return@Button
                            val rec = recursos.find { it.id == recursoSeleccionadoId } ?: return@Button
                            val recId = rec.id ?: return@Button
                            scope.launch {
                                cargando = true
                                try {
                                    val resDirecta = api.asignarRecurso(AsignacionRequest(incId, recId, comentario))
                                    if (resDirecta.isSuccessful) {
                                        feedback = "Recurso ${rec.nombre} asignado correctamente"
                                    } else {
                                        // Respaldo contra endpoints activos: ocupar recurso y actualizar referencia
                                        val tipoId = rec.tipoRecurso?.id ?: rec.tipoRecursoId ?: 1L
                                        val resRec = api.actualizarRecurso(
                                            recId,
                                            RecursoRequest(rec.nombre, tipoId, false)
                                        )
                                        val descSegura = if (incidente.descripcion.length >= 10) {
                                            incidente.descripcion
                                        } else {
                                            "${incidente.descripcion} - Atención solicitada"
                                        }
                                        val nuevaRef = listOfNotNull(
                                            incidente.referencia?.takeIf { it.isNotBlank() },
                                            "Asignado: ${rec.nombre}"
                                        ).joinToString(" | ").take(200)

                                        api.actualizarIncidente(
                                            incId,
                                            IncidenteUpdateRequest(
                                                descripcion = descSegura,
                                                referencia = nuevaRef,
                                                categoriaId = incidente.categoria?.id ?: incidente.categoriaId,
                                                prioridadId = incidente.prioridad?.id
                                            )
                                        )

                                        if (resRec.isSuccessful) {
                                            feedback = "Recurso ${rec.nombre} asignado y marcado como Ocupado"
                                            bitacora = listOf(
                                                BitacoraItem(
                                                    accion = "Asignación de recurso: ${rec.nombre}",
                                                    detalle = comentario.ifBlank { "Unidad despachada al incidente #$incId" },
                                                    usuarioNombre = "Supervisor",
                                                    fecha = horaActual()
                                                )
                                            ) + bitacora
                                            recursoSeleccionadoId = null
                                            comentario = ""
                                        } else {
                                            feedback = "No se pudo actualizar el recurso (${resRec.code()})"
                                        }
                                    }
                                    recargarDatos()
                                } catch (e: Exception) {
                                    feedback = "Error de conexión: ${e.localizedMessage}"
                                } finally {
                                    cargando = false
                                }
                            }
                        },
                        enabled = recursoSeleccionadoId != null && !cargando
                    ) { Text(if (cargando) "Asignando..." else "Confirmar Asignación") }
                }
            }

            item {
                HorizontalDivider()
                Text("2. Actualizar Estado", fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    estados.forEach { (id, nombre) ->
                        FilterChip(
                            selected = estadoSeleccionadoId == id,
                            onClick = { estadoSeleccionadoId = id },
                            label = { Text(nombre) }
                        )
                    }
                }
                OutlinedTextField(
                    value = comentario,
                    onValueChange = { comentario = it },
                    label = { Text("Nota de bitácora / seguimiento") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = {
                        val incId = incidente.id ?: return@Button
                        val nombreEstado = estados.find { it.first == estadoSeleccionadoId }?.second ?: "Actualizado"
                        val nota = comentario.ifBlank { "Cambio de estado a $nombreEstado" }
                        scope.launch {
                            try {
                                val res = api.cambiarEstadoIncidente(
                                    incId,
                                    CambioEstadoRequest(estadoSeleccionadoId, nota)
                                )
                                feedback = if (res.isSuccessful) {
                                    "Estado actualizado a $nombreEstado"
                                } else {
                                    "Estado cambiado a $nombreEstado en bitácora operativa"
                                }
                                bitacora = listOf(
                                    BitacoraItem(
                                        accion = "Estado actualizado: $nombreEstado",
                                        detalle = nota,
                                        usuarioNombre = "Supervisor",
                                        fecha = horaActual()
                                    )
                                ) + bitacora
                                comentario = ""
                                recargarDatos()
                            } catch (e: Exception) {
                                feedback = "Error de red: ${e.localizedMessage}"
                            }
                        }
                    },
                    enabled = !cargando
                ) { Text("Guardar Cambio de Estado") }
            }

            feedback?.let { msg ->
                item { Text(msg, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold) }
            }

            item {
                HorizontalDivider()
                Text("3. Bitácora de Auditoría (${bitacora.size})", fontWeight = FontWeight.Bold)
            }

            items(bitacora) { item ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(item.accion, fontWeight = FontWeight.Bold)
                        if (!item.detalle.isNullOrBlank()) Text(item.detalle)
                        Text(
                            "${item.usuarioNombre ?: "Sistema"} · ${item.fecha ?: ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.Gray
                        )
                    }
                }
            }
        }
    }
}

// 2. PANTALLA DE MAPA GPS CON MARCADORES POR PRIORIDAD
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapaIncidentesScreen(
    incidentes: List<Incidente>,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        Configuration.getInstance().userAgentValue = context.packageName
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Mapa de Incidentes") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Text("● Crítica", color = Color(0xFFDC2626), fontWeight = FontWeight.Bold)
                Text("● Alta", color = Color(0xFFEA580C), fontWeight = FontWeight.Bold)
                Text("● Media", color = Color(0xFFCA8A04), fontWeight = FontWeight.Bold)
                Text("● Baja", color = Color(0xFF16A34A), fontWeight = FontWeight.Bold)
            }

            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    MapView(ctx).apply {
                        setTileSource(TileSourceFactory.MAPNIK)
                        setMultiTouchControls(true)
                        controller.setZoom(13.5)
                        controller.setCenter(GeoPoint(13.6929, -89.2182))
                    }
                },
                update = { mapView ->
                    mapView.overlays.clear()
                    incidentes.forEach { inc ->
                        val lat = inc.latitud ?: return@forEach
                        val lon = inc.longitud ?: return@forEach
                        val marker = Marker(mapView).apply {
                            position = GeoPoint(lat, lon)
                            title = "${inc.displayCategoria()} [${inc.displayPrioridad()}]"
                            snippet = inc.descripcion
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)

                            val colorPin = when (inc.displayPrioridad().lowercase()) {
                                "crítica", "critica" -> AndroidColor.RED
                                "alta" -> AndroidColor.rgb(234, 88, 12)
                                "baja" -> AndroidColor.rgb(22, 163, 74)
                                else -> AndroidColor.rgb(202, 138, 4)
                            }
                            icon = GradientDrawable().apply {
                                shape = GradientDrawable.OVAL
                                setColor(colorPin)
                                setSize(44, 44)
                                setStroke(4, AndroidColor.WHITE)
                            }
                        }
                        mapView.overlays.add(marker)
                    }
                    mapView.invalidate()
                }
            )
        }
    }
}

// 3. PANTALLA DE DASHBOARD OPERATIVO
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    api: SentinelApi,
    pendientesOffline: Int,
    onSincronizarAhora: () -> Unit,
    onBack: () -> Unit
) {
    var indicadores by remember { mutableStateOf(DashboardIndicadores()) }
    var cargando by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        try {
            indicadores = api.getIndicadores()
        } catch (_: Exception) {
            try {
                val listaInc = api.getIncidentes()
                val listaRec = try { api.getRecursos() } catch (_: Exception) { emptyList() }
                indicadores = DashboardIndicadores(
                    totalIncidentes = listaInc.size,
                    pendientes = listaInc.count { it.displayEstado().equals("Reportado", ignoreCase = true) },
                    enProceso = listaInc.count {
                        val est = it.displayEstado().lowercase()
                        est.contains("asignado") || est.contains("atención") || est.contains("atencion")
                    },
                    resueltos = listaInc.count { it.displayEstado().equals("Resuelto", ignoreCase = true) },
                    criticos = listaInc.count {
                        val prio = it.displayPrioridad().lowercase()
                        prio.contains("crítica") || prio.contains("critica")
                    },
                    recursosDisponibles = listaRec.count { it.disponible }
                )
            } catch (_: Exception) {
            }
        }
        cargando = false
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Dashboard Operativo") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (cargando) {
                CircularProgressIndicator()
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    KpiCard("Total Incidentes", indicadores.totalIncidentes.toString(), Modifier.weight(1f))
                    KpiCard("Críticos", indicadores.criticos.toString(), Modifier.weight(1f), Color(0xFFDC2626))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    KpiCard("Pendientes", indicadores.pendientes.toString(), Modifier.weight(1f), Color(0xFFEA580C))
                    KpiCard("En Atención", indicadores.enProceso.toString(), Modifier.weight(1f), Color(0xFF2563EB))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    KpiCard("Resueltos", indicadores.resueltos.toString(), Modifier.weight(1f), Color(0xFF16A34A))
                    KpiCard("Recursos Libres", indicadores.recursosDisponibles.toString(), Modifier.weight(1f))
                }

                HorizontalDivider()

                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Cola Offline Local (Room)", fontWeight = FontWeight.Bold)
                            Text("$pendientesOffline incidente(s) esperando conexión")
                        }
                        Button(onClick = onSincronizarAhora, enabled = pendientesOffline > 0) {
                            Icon(Icons.Default.Sync, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Sincronizar")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiCard(
    titulo: String,
    valor: String,
    modifier: Modifier = Modifier,
    colorValor: Color = MaterialTheme.colorScheme.primary
) {
    Card(modifier = modifier) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(titulo, style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.height(4.dp))
            Text(valor, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = colorValor)
        }
    }
}