package com.dundermufflin.backend.config;

import com.dundermufflin.backend.entity.ShipmentStatus;
import com.dundermufflin.backend.repository.ShipmentRepository;
import com.dundermufflin.backend.service.ShipmentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

@Configuration
@EnableScheduling
@ConditionalOnExpression("${app.demo.compatibility:false} && ${app.demo.auto-move:false}")
public class DemoAutoMove {
    private static final Logger log=LoggerFactory.getLogger(DemoAutoMove.class);
    private final ShipmentRepository repository;
    private final ShipmentService shipments;
    public DemoAutoMove(ShipmentRepository repository,ShipmentService shipments) { this.repository=repository; this.shipments=shipments; }
    @Scheduled(fixedDelay=3000)
    public void tick() {
        for (var s : repository.findByTrackingNumberStartingWithAndStatusNot("DEMO-",ShipmentStatus.DELIVERED)) {
            try { shipments.simulateStep(s.getId()); }
            catch (RuntimeException ex) { log.warn("Demo step failed for shipment {}: {}",s.getId(),ex.getMessage()); }
        }
    }
}
