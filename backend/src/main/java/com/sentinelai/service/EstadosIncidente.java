package com.sentinelai.service;

/** Nombres de los estados tal como están en la tabla estados (ver sql/02_datos.sql). */
public final class EstadosIncidente {

    public static final String REPORTADO = "Reportado";
    public static final String ASIGNADO = "Asignado";
    public static final String EN_ATENCION = "En atención";
    public static final String RESUELTO = "Resuelto";
    public static final String CERRADO = "Cerrado";

    public static final String ORDEN = "Reportado → Asignado → En atención → Resuelto → Cerrado";

    private EstadosIncidente() { }

    /** Estados en los que el incidente ya no admite asignaciones ni cambios de atención. */
    public static boolean esFinal(String nombre) {
        return RESUELTO.equalsIgnoreCase(nombre) || CERRADO.equalsIgnoreCase(nombre);
    }
}
