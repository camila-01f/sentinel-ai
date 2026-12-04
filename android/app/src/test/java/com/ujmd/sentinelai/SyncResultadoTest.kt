package com.ujmd.sentinelai

import org.junit.Assert.assertEquals
import org.junit.Test

class SyncResultadoTest {

    @Test
    fun confirmaSoloIncidentesProcesados() {
        val respuesta = SyncResponse(
            detalle = listOf(
                SyncResultado("a", "CREADO", 1L, null),
                SyncResultado("b", "DUPLICADO", 2L, null),
                SyncResultado("c", "RECHAZADO", null, "Error"),
                SyncResultado("d", "DUPLICADO", null, null),
                SyncResultado("externo", "CREADO", 3L, null)
            )
        )

        assertEquals(
            listOf("a", "b"),
            respuesta.uuidsConfirmados(listOf("a", "b", "c", "d"))
        )
    }

    @Test
    fun respuestaSinDetalleNoConfirmaNada() {
        assertEquals(
            emptyList<String>(),
            SyncResponse().uuidsConfirmados(listOf("a"))
        )
    }
}