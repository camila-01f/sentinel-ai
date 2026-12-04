package com.sentinelai.dto;

import com.sentinelai.model.Bitacora;

import java.time.LocalDateTime;

/** Registro de la bitácora. La app Android muestra accion, detalle, usuarioNombre y fecha. */
public record BitacoraDTO(
        Integer id,
        String accion,
        String detalle,
        String usuarioNombre,
        LocalDateTime fecha,
        String estadoAnterior,
        String estadoNuevo
) {
    public static BitacoraDTO from(Bitacora b) {
        String anterior = b.getEstadoAnterior() == null ? null : b.getEstadoAnterior().getNombre();
        String nuevo = b.getEstadoNuevo().getNombre();
        String accion;
        if (anterior == null) {
            accion = "Incidente registrado";
        } else if (!anterior.equals(nuevo)) {
            accion = "Estado: " + anterior + " → " + nuevo;
        } else {
            accion = "Seguimiento";
        }
        return new BitacoraDTO(b.getId(), accion, b.getComentario(), b.getUsuario().getNombre(),
                b.getFecha(), anterior, nuevo);
    }
}
