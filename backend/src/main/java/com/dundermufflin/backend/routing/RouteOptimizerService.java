package com.dundermufflin.backend.routing;

import com.dundermufflin.backend.repository.LocationRepository;
import com.dundermufflin.backend.exception.ApiException;
import com.dundermufflin.backend.routing.RouteModels.*;
import org.springframework.stereotype.Service;
import java.time.*;
import java.util.*;

@Service
public class RouteOptimizerService {
    private final LocationRepository locations;
    private final RoadProvider provider;
    private record Key(Point from,Point to,Vehicle vehicle) {}
    private record Cached(Instant at,Roads roads) {}
    private final Map<Key,Cached> cache=new LinkedHashMap<>(16,.75f,true);
    public RouteOptimizerService(LocationRepository locations,RoadProvider provider){this.locations=locations;this.provider=provider;}
    private Point point(Long id){
        var loc=locations.findById(id).orElseThrow(()->ApiException.notFound("Location not found: "+id));
        if(loc.getLatitude()==null||loc.getLongitude()==null)throw ApiException.badRequest("Location is missing coordinates");
        Point p=new Point(loc.getLatitude(),loc.getLongitude());
        if(!p.valid())throw ApiException.badRequest("Location coordinates are invalid");
        return p;
    }
    public Result optimize(Request request){
        if(request.sourceId()==null||request.destinationId()==null||request.sourceId()<=0||request.destinationId()<=0)
            throw ApiException.badRequest("Positive sourceId and destinationId required");
        if(request.sourceId().equals(request.destinationId()))throw ApiException.badRequest("Source and destination must differ");
        var vehicle=RouteScoring.vehicle(request.vehicleType());
        var from=point(request.sourceId());var to=point(request.destinationId());
        if(from.equals(to))throw ApiException.badRequest("Source and destination coordinates must differ");
        var key=new Key(from,to,vehicle);
        var cached=fetch(key);
        var a=new Assumptions(92,103,90,vehicle.kmPerLitre(),vehicle.fuelType(),vehicle.tollPerKm());
        var routes=RouteScoring.score(cached.roads.routes(),a);
        List<String> notes=new ArrayList<>(cached.roads.notes());
        if(routes.stream().anyMatch(r->r.tollKm()==null))notes.add("Unknown tolls are excluded from estimated total costs; cheapest is provisional.");
        return new Result(cached.roads.provider(),cached.at(),request.sourceId(),request.destinationId(),vehicle,a,
            routes.stream().filter(Route::recommended).findFirst().orElseThrow().id(),List.copyOf(notes),routes);
    }
    // Small bounded cache, also coalesces concurrent lookups for the same route.
    private synchronized Cached fetch(Key key){
        var now=Instant.now();var old=cache.get(key);
        if(old!=null&&old.at().plusSeconds("estimate".equals(old.roads.provider())?60:600).isAfter(now))return old;
        var fresh=new Cached(now,provider.roads(key.from(),key.to(),key.vehicle()));
        cache.put(key,fresh);
        while(cache.size()>128)cache.remove(cache.keySet().iterator().next());
        return fresh;
    }
}
