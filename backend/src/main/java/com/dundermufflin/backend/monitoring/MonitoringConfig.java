package com.dundermufflin.backend.monitoring;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.*;

@Configuration
@EnableScheduling
public class MonitoringConfig implements WebMvcConfigurer {
    private final MonitoringCoordinator coordinator;
    public MonitoringConfig(MonitoringCoordinator coordinator){this.coordinator=coordinator;}
    @Override public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor(){
            @Override public void afterCompletion(HttpServletRequest request,HttpServletResponse response,Object handler,Exception failure){
                // Controller/service transactions have finished; never scan uncommitted mutations.
                if(failure==null&&response.getStatus()<300&&response.getStatus()>=200
                    && switch(request.getMethod()){case "POST","PUT","PATCH","DELETE"->true;default->false;})
                    coordinator.changed();
            }
        }).addPathPatterns("/api/products/**","/api/inventory/**","/api/stock-movements/**","/api/shipments/**",
            "/api/restock-shipments/**","/api/orders/**","/api/purchase-orders/**","/api/suppliers/**",
            "/api/drivers/**","/api/vehicles/**","/api/monitoring/recommendations/**");
    }
}
