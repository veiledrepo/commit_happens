package com.dundermufflin.backend.routing;

import com.dundermufflin.backend.routing.RouteModels.*;
import com.dundermufflin.backend.entity.Location;
import com.dundermufflin.backend.repository.LocationRepository;
import com.dundermufflin.backend.exception.ApiException;
import com.sun.net.httpserver.HttpServer;
import tools.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.Test;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

class RouteOptimizerTest {
    @Test void costRankingAndUnknownToll(){
        var a=new Assumptions(92,103,90,12,"diesel",1.2);
        var routes=RouteScoring.score(List.of(
            new Road("fast","fastest",100,90,0.0,20.0,List.of()),
            new Road("short","shortest",80,100,null,null,List.of())),a);
        assertTrue(routes.get(0).labels().contains("FASTEST"));
        assertTrue(routes.get(1).labels().contains("SHORTEST"));
        assertTrue(routes.get(1).recommended());
        assertNull(routes.get(1).tollCost());
        assertEquals(763.33,routes.get(1).totalCost(),.01);
        assertEquals(1,RouteScoring.unique(List.of(new Road("a","fastest",100,100,null,0.0,List.of()),
            new Road("b","shortest",100.1,100.2,null,0.0,List.of()))).size());
    }
    @Test void tomTomGeometryAndTollSections() throws Exception {
        var raw=JsonMapper.builder().build().readTree("""
            {"summary":{"lengthInMeters":2000,"travelTimeInSeconds":180,"trafficDelayInSeconds":30},
             "legs":[{"points":[{"latitude":12,"longitude":77},{"latitude":12,"longitude":77.01},{"latitude":12,"longitude":77.02}]}],
             "sections":[{"sectionType":"TOLL_ROAD","startPointIndex":0,"endPointIndex":1}]}
            """);
        var road=RoadProvider.parseTomTom(raw,"fastest");
        assertEquals(2,road.distanceKm());assertEquals(3,road.durationMin());assertEquals(.5,road.trafficDelayMin());
        assertEquals(3,road.geometry().size());assertEquals(12,road.geometry().get(0).get(0));
        assertTrue(road.tollKm()>1&&road.tollKm()<1.2);
    }
    @Test void osrmTransportAndCoordinateOrder() throws Exception {
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/route/v1/driving/",exchange->{
            byte[] data="""
              {"code":"Ok","routes":[{"distance":100000,"duration":7200,"geometry":{"coordinates":[[77,12],[78,13]]}}]}
              """.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200,data.length);exchange.getResponseBody().write(data);exchange.close();
        });
        server.start();
        try{
            var provider=new RoadProvider("",true,"http://127.0.0.1:"+server.getAddress().getPort());
            var roads=provider.roads(new Point(12,77),new Point(13,78),RouteScoring.vehicle("Truck"));
            assertEquals("osrm",roads.provider());assertEquals(List.of(12.0,77.0),roads.routes().get(0).geometry().get(0));
            assertNull(roads.routes().get(0).trafficDelayMin());assertNull(roads.routes().get(0).tollKm());
        }finally{server.stop(0);}
    }
    @Test void endpointServiceValidationCacheAndFallback() {
        var repo=mock(LocationRepository.class);
        Location a=new Location();a.setLatitude(12.0);a.setLongitude(77.0);
        Location b=new Location();b.setLatitude(13.0);b.setLongitude(78.0);
        when(repo.findById(1L)).thenReturn(Optional.of(a));when(repo.findById(2L)).thenReturn(Optional.of(b));
        var provider=spy(new RoadProvider("",false,"http://127.0.0.1"));
        var service=new RouteOptimizerService(repo,provider);
        assertThrows(ApiException.class,()->service.optimize(new Request(1L,1L,"Truck")));
        assertThrows(ApiException.class,()->service.optimize(new Request(1L,2L,"Invalid")));
        assertThrows(ApiException.class,()->service.optimize(new Request(1L,3L,"Truck")));
        var result=service.optimize(new Request(1L,2L,"Truck"));
        assertEquals("estimate",result.provider());assertEquals(1,result.routes().size());
        assertTrue(result.routes().get(0).geometry().isEmpty());
        assertEquals("estimate",result.recommendedRouteId());
        service.optimize(new Request(1L,2L,"Truck"));
        verify(provider,times(1)).roads(any(),any(),any());
    }
}
