package com.sentinel.observability.controller;

import com.sentinel.observability.dto.TopologyDtos.*;
import com.sentinel.observability.service.ServiceTopologyService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class TopologyController {

    private final ServiceTopologyService topologyService;

    public TopologyController(ServiceTopologyService topologyService) {
        this.topologyService = topologyService;
    }

    @PostMapping("/services")
    public ResponseEntity<ServiceNodeDto> registerService(@Valid @RequestBody RegisterServiceRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(topologyService.registerService(req));
    }

    @GetMapping("/services")
    public List<ServiceNodeDto> listServices() {
        return topologyService.listServices();
    }

    @PostMapping("/services/dependencies")
    public ResponseEntity<DependencyEdgeDto> createDependency(@Valid @RequestBody CreateDependencyRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(topologyService.createDependency(req));
    }

    @GetMapping("/services/{serviceName}/dependencies")
    public List<DependencyEdgeDto> getServiceDependencies(@PathVariable String serviceName) {
        return topologyService.getDependenciesForService(serviceName);
    }

    @GetMapping("/topology")
    public TopologyGraphDto getTopology() {
        return topologyService.getTopologyGraph();
    }
}
