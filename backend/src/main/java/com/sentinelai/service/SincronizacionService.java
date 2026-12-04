package com.sentinelai.service;

import com.sentinelai.dto.IncidenteRequest;
import com.sentinelai.dto.SyncResponse;
import com.sentinelai.dto.SyncResultado;
import com.sentinelai.exception.SolicitudInvalidaException;
import com.sentinelai.security.UsuarioAutenticado;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Recibe los incidentes que la app guardó sin conexión.
 * Cada uno se registra en su propia transacción (IncidenteService), de modo que:
 *  - un uuid que ya existe se omite sin duplicarlo (reenvío seguro),
 *  - un incidente inválido se rechaza sin afectar a los demás.
 */
@Service
public class SincronizacionService {

    private final IncidenteService incidenteService;
    private final Validator validator;
    private final SugerenciaIaService sugerenciasIa;

    public SincronizacionService(IncidenteService incidenteService, Validator validator, SugerenciaIaService sugerenciasIa) {
        this.incidenteService = incidenteService;
        this.validator = validator;
        this.sugerenciasIa = sugerenciasIa;
    }

    public SyncResponse sincronizar(List<IncidenteRequest> lote, UsuarioAutenticado usuario) {
        List<SyncResultado> detalle = new ArrayList<>();
        int creados = 0, duplicados = 0, rechazados = 0;

        for (IncidenteRequest item : lote) {
            String uuid = item == null || item.uuid() == null ? null : item.uuid().toString();
            if (item == null) {
                detalle.add(new SyncResultado(null, "RECHAZADO", null, "Elemento vacío"));
                rechazados++;
                continue;
            }
            Set<ConstraintViolation<IncidenteRequest>> errores = validator.validate(item);
            if (!errores.isEmpty()) {
                String mensaje = errores.stream().map(ConstraintViolation::getMessage).sorted()
                        .collect(Collectors.joining("; "));
                detalle.add(new SyncResultado(uuid, "RECHAZADO", null, mensaje));
                rechazados++;
                continue;
            }
            try {
                ResultadoRegistro r = incidenteService.registrar(item, usuario);

                if (!java.util.Objects.equals(r.incidente().reportadoPorId(), usuario.id())) {
                    rechazados++;
                    detalle.add(new SyncResultado(uuid, "RECHAZADO", null,
                            "El incidente pertenece a otro usuario"));
                    continue;
                }

                try {
                    sugerenciasIa.obtenerPorIncidente(r.incidente().id().longValue());
                } catch (RuntimeException e) {
                    rechazados++;
                    detalle.add(new SyncResultado(uuid, "RECHAZADO", null,
                            "Clasificacion pendiente. Reintente la sincronizacion"));
                    continue;
                }
                if (r.creado()) {
                    creados++;
                    detalle.add(new SyncResultado(uuid, "CREADO", r.incidente().id(), null));
                } else {
                    duplicados++;
                    detalle.add(new SyncResultado(uuid, "DUPLICADO", r.incidente().id(), "Ya estaba registrado"));
                }
            } catch (SolicitudInvalidaException e) {
                rechazados++;
                detalle.add(new SyncResultado(uuid, "RECHAZADO", null, e.getMessage()));
            } catch (DataIntegrityViolationException e) {
                // Dos envíos simultáneos del mismo uuid: el índice único evitó el duplicado.
                rechazados++; detalle.add(new SyncResultado(uuid, "RECHAZADO", null, "Conflicto de integridad. Reintente la sincronizacion"));
            }
        }

        String mensaje = String.format("Sincronización completada: %d nuevos, %d duplicados omitidos, %d rechazados",
                creados, duplicados, rechazados);
        return new SyncResponse(creados, duplicados, rechazados, mensaje, detalle);
    }
}
