package com.sentinelai.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/** Recurso asignado a un incidente. fechaLiberacion = null mientras la asignación está activa. */
@Entity
@Table(name = "asignaciones")
public class Asignacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "incidente_id", nullable = false)
    private Incidente incidente;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recurso_id", nullable = false)
    private Recurso recurso;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "asignado_por", nullable = false)
    private Usuario asignadoPor;

    @Column(name = "fecha_asignacion", nullable = false)
    private LocalDateTime fechaAsignacion;

    @Column(name = "fecha_liberacion")
    private LocalDateTime fechaLiberacion;

    protected Asignacion() { }

    public Asignacion(Incidente incidente, Recurso recurso, Usuario asignadoPor) {
        this.incidente = incidente;
        this.recurso = recurso;
        this.asignadoPor = asignadoPor;
        this.fechaAsignacion = LocalDateTime.now();
    }

    public void liberar() {
        this.fechaLiberacion = LocalDateTime.now();
        this.recurso.setDisponible(true);
    }

    public boolean isActiva() { return fechaLiberacion == null; }

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public Incidente getIncidente() { return incidente; }
    public Recurso getRecurso() { return recurso; }
    public Usuario getAsignadoPor() { return asignadoPor; }
    public LocalDateTime getFechaAsignacion() { return fechaAsignacion; }
    public LocalDateTime getFechaLiberacion() { return fechaLiberacion; }
}
