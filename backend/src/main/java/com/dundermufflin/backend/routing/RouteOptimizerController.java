package com.dundermufflin.backend.routing;

import com.dundermufflin.backend.routing.RouteModels.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/routes")
public class RouteOptimizerController {
    private final RouteOptimizerService service;
    public RouteOptimizerController(RouteOptimizerService service){this.service=service;}
    @PostMapping("/optimize") public Result optimize(@RequestBody Request request){return service.optimize(request);}
}
