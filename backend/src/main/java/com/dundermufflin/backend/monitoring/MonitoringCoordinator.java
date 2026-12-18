package com.dundermufflin.backend.monitoring;

import com.dundermufflin.backend.exception.ApiException;
import com.dundermufflin.backend.monitoring.MonitoringDtos.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicBoolean;

@Component
public class MonitoringCoordinator {
    private static final Logger log=LoggerFactory.getLogger(MonitoringCoordinator.class);
    private final InventoryMonitoringService service;
    private final MonitoringStore store;
    private final boolean enabled;
    private final long intervalMs;
    private final AtomicBoolean dirty=new AtomicBoolean(true);
    private volatile long nextScan;
    public MonitoringCoordinator(InventoryMonitoringService service,MonitoringStore store,
                                 @Value("${app.monitoring.enabled:true}") boolean enabled,
                                 @Value("${app.monitoring.interval-ms:30000}") long intervalMs){
        this.service=service;this.store=store;this.enabled=enabled;this.intervalMs=Math.max(5000,intervalMs);
    }
    // A dirty flag coalesces bursts; no unbounded executor queue.
    public void changed(){if(enabled) dirty.set(true);}
    @Scheduled(fixedDelay=1000,initialDelay=1000)
    public void tick(){
        if(!enabled) return;
        boolean changed=dirty.getAndSet(false);
        if(!changed&&System.currentTimeMillis()<nextScan) return;
        try {run(changed?"CHANGE":"SCHEDULED");}
        catch(ApiException busy){dirty.set(true);}
        catch(RuntimeException ex){log.warn("Inventory monitoring scan failed; will retry on next interval",ex);}
        finally {nextScan=System.currentTimeMillis()+intervalMs;}
    }
    public Run run(String trigger){
        Instant start=Instant.now();
        try{return service.scan(trigger,start);}
        catch(ApiException busy){throw busy;}
        catch(RuntimeException ex){
            // Failed scan transaction rolls back. Record a separate failure without exposing DB details.
            try {store.record(trigger,start,"FAILED",0,0,0,"Monitoring scan failed; inspect server logs");}
            catch(RuntimeException historyError){log.warn("Unable to persist monitoring failure",historyError);}
            throw ex;
        }
    }
    public Status status(){return new Status(enabled,intervalMs,store.history(1).stream().findFirst().orElse(null),store.countAlerts(),store.countPending());}
}
