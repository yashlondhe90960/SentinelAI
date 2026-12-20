package com.sentinel.observability.service;

import com.sentinel.observability.domain.ServiceDependency;
import com.sentinel.observability.domain.ServiceNode;
import com.sentinel.observability.dto.TopologyDtos.*;
import com.sentinel.observability.repository.ServiceDependencyRepository;
import com.sentinel.observability.repository.ServiceNodeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class ServiceTopologyService {

    private final ServiceNodeRepository nodeRepository;
    private final ServiceDependencyRepository dependencyRepository;

    public ServiceTopologyService(ServiceNodeRepository nodeRepository, ServiceDependencyRepository dependencyRepository) {
        this.nodeRepository = nodeRepository;
        this.dependencyRepository = dependencyRepository;
    }

    @Transactional
    public ServiceNodeDto registerService(RegisterServiceRequest req) {
        ServiceNode node = nodeRepository.findByServiceName(req.serviceName())
                .map(existing -> {
                    existing.touchLastSeen(Instant.now());
                    return nodeRepository.save(existing);
                })
                .orElseGet(() -> nodeRepository.save(new ServiceNode(
                        UUID.randomUUID(), req.serviceName(), req.environment(), req.serviceType(), req.ownerTeam()
                )));
        return toNodeDto(node);
    }

    @Transactional
    public ServiceNode ensureServiceExists(String serviceName, String environment, Instant seenAt) {
        return nodeRepository.findByServiceName(serviceName)
                .map(existing -> {
                    existing.touchLastSeen(seenAt);
                    return nodeRepository.save(existing);
                })
                .orElseGet(() -> nodeRepository.save(new ServiceNode(
                        UUID.randomUUID(), serviceName, environment, "SERVICE", null
                )));
    }

    @Transactional
    public DependencyEdgeDto createDependency(CreateDependencyRequest req) {
        if (req.sourceService().equalsIgnoreCase(req.targetService())) {
            throw new IllegalArgumentException("A service cannot depend on itself");
        }
        ServiceNode source = ensureServiceExists(req.sourceService(), "prod", Instant.now());
        ServiceNode target = ensureServiceExists(req.targetService(), "prod", Instant.now());
        String depType = req.dependencyType() != null ? req.dependencyType() : "SYNC_HTTP";

        if (dependencyRepository.existsBySourceService_IdAndTargetService_IdAndDependencyType(source.getId(), target.getId(), depType)) {
            throw new IllegalArgumentException("Dependency already exists");
        }
        ServiceDependency dep = dependencyRepository.save(new ServiceDependency(UUID.randomUUID(), source, target, depType));
        return toEdgeDto(dep);
    }

    @Transactional(readOnly = true)
    public List<ServiceNodeDto> listServices() {
        return nodeRepository.findAll().stream().map(this::toNodeDto).toList();
    }

    @Transactional(readOnly = true)
    public TopologyGraphDto getTopologyGraph() {
        List<ServiceNodeDto> nodes = nodeRepository.findAll().stream().map(this::toNodeDto).toList();
        List<DependencyEdgeDto> edges = dependencyRepository.findAll().stream().map(this::toEdgeDto).toList();
        return new TopologyGraphDto(nodes, edges);
    }

    @Transactional(readOnly = true)
    public List<DependencyEdgeDto> getDependenciesForService(String serviceName) {
        return dependencyRepository.findBySourceService_ServiceNameOrTargetService_ServiceName(serviceName, serviceName)
                .stream().map(this::toEdgeDto).toList();
    }

    private ServiceNodeDto toNodeDto(ServiceNode n) {
        return new ServiceNodeDto(n.getId(), n.getServiceName(), n.getEnvironment(), n.getServiceType(), n.getHealthStatus(), n.getOwnerTeam(), n.getLastSeenAt());
    }

    private DependencyEdgeDto toEdgeDto(ServiceDependency d) {
        return new DependencyEdgeDto(d.getId(), d.getSourceService().getServiceName(), d.getTargetService().getServiceName(), d.getDependencyType(), d.getStatus());
    }
}
