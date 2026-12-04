package com.sentinelai.controller;

import com.sentinelai.dto.DashboardDTO;
import com.sentinelai.service.DashboardService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DashboardController {

    private final DashboardService service;

    public DashboardController(DashboardService service) {
        this.service = service;
    }

    /** GET /api/dashboard/indicadores -> indicadores operativos (cualquier usuario autenticado) */
    @GetMapping("/api/dashboard/indicadores")
    public DashboardDTO indicadores() {
        return service.indicadores();
    }
}
