package com.sentinelai.repository;

import com.sentinelai.model.Asignacion;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AsignacionRepository extends JpaRepository<Asignacion, Integer> {

    @EntityGraph(attributePaths = {"recurso", "recurso.tipoRecurso", "asignadoPor"})
    List<Asignacion> findByIncidenteIdOrderByFechaAsignacionAsc(Integer incidenteId);

    @EntityGraph(attributePaths = {"recurso"})
    List<Asignacion> findByIncidenteIdAndFechaLiberacionIsNull(Integer incidenteId);

    boolean existsByIncidenteIdAndFechaLiberacionIsNull(Integer incidenteId);
}
