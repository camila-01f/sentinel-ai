package com.sentinelai.repository;

import com.sentinelai.model.Bitacora;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BitacoraRepository extends JpaRepository<Bitacora, Integer> {

    @EntityGraph(attributePaths = {"usuario", "estadoAnterior", "estadoNuevo"})
    List<Bitacora> findByIncidenteIdOrderByFechaAscIdAsc(Integer incidenteId);
}
