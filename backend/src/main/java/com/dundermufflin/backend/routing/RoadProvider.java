package com.dundermufflin.backend.routing;

import com.dundermufflin.backend.routing.RouteModels.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;

@Component
public class RoadProvider {
    private final String key,osrmBase;
    private final boolean osrmEnabled;
    private final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    private final JsonMapper json=JsonMapper.builder().build();
    public RoadProvider(@Value("${app.routing.tomtom-key:}") String key,
                        @Value("${app.routing.osrm-enabled:true}") boolean osrmEnabled,
                        @Value("${app.routing.osrm-url:https://router.project-osrm.org}") String osrmBase) {
        this.key=key.trim();this.osrmEnabled=osrmEnabled;this.osrmBase=osrmBase.replaceAll("/+$","");
    }
    public Roads roads(Point a,Point b,Vehicle vehicle) {
        List<String> notes=new ArrayList<>();
        if(!key.isBlank()){
            List<Road> found=new ArrayList<>();
            for(String kind:List.of("fastest","shortest","eco")) {
                try {
                    String url="https://api.tomtom.com/routing/1/calculateRoute/"+a.lat()+","+a.lng()+":"+b.lat()+","+b.lng()
                        +"/json?key="+URLEncoder.encode(key,StandardCharsets.UTF_8)+"&routeType="+kind
                        +"&traffic=true&travelMode="+vehicle.travelMode()+"&sectionType=tollRoad&routeRepresentation=polyline";
                    var data=get(url);
                    if(data!=null && data.path("routes").isArray() && data.path("routes").size()>0)
                        found.add(parseTomTom(data.path("routes").get(0),kind));
                } catch(RuntimeException ex) { /* Never log the request URL or credential. */ }
            }
            var unique=RouteScoring.unique(found);
            if(!unique.isEmpty()){
                if(found.size()<3)notes.add("Some TomTom route types were unavailable; comparison uses returned candidates only.");
                if(unique.size()<found.size())notes.add("Duplicate road candidates were removed.");
                return new Roads("tomtom",unique,List.copyOf(notes));
            }
            notes.add("TomTom unavailable for requested vehicle; trying fallback.");
        } else notes.add("TomTom key not configured.");
        if(osrmEnabled){
            try {
                var root=get(osrmBase+"/route/v1/driving/"+a.lng()+","+a.lat()+";"+b.lng()+","+b.lat()
                    +"?alternatives=true&overview=full&geometries=geojson&steps=false");
                var found=new ArrayList<Road>();
                if(root!=null&&"Ok".equals(root.path("code").asString())) {
                    int i=0;
                    for(var route:root.path("routes")) {
                        var points=new ArrayList<List<Double>>();
                        for(var p:route.path("geometry").path("coordinates")) {
                            Point point=new Point(p.get(1).asDouble(),p.get(0).asDouble());
                            if(!point.valid())throw new IllegalArgumentException("Invalid coordinate");
                            points.add(point.coordinates());
                        }
                        if(points.size()<2)continue;
                        found.add(new Road("osm-"+(++i),"alternative",route.path("distance").asDouble()/1000,
                            route.path("duration").asDouble()/60,null,null,List.copyOf(points)));
                        if(i==3)break;
                    }
                }
                var unique=RouteScoring.unique(found);
                if(!unique.isEmpty()){
                    notes.add("OpenStreetMap/OSRM driving routes: no live traffic, toll data or vehicle-specific restrictions. Verify suitability before dispatch.");
                    return new Roads("osrm",unique,List.copyOf(notes));
                }
            } catch(RuntimeException ex) { /* Fallback remains explicitly labelled. */ }
            notes.add("OSRM unavailable.");
        }
        double km=Math.max(.01,RouteScoring.distance(a,b)*1.3);
        notes.add("Estimate only: straight-line distance adjusted by 1.3, assumed 50 km/h. No verified road, traffic or toll data.");
        return new Roads("estimate",List.of(new Road("estimate","estimate",km,km/50*60,null,null,List.of())),List.copyOf(notes));
    }
    private JsonNode get(String url) {
        try {
            var request=HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(5)).header("User-Agent","CommitHappens-Hackathon/1.0").GET().build();
            var response=http.send(request,HttpResponse.BodyHandlers.ofString());
            if(response.statusCode()!=200||response.body().length()>8_000_000)return null;
            return json.readTree(response.body());
        } catch(InterruptedException e){Thread.currentThread().interrupt();return null;}
        catch(Exception e){return null;}
    }
    static Road parseTomTom(JsonNode route,String kind) {
        var summary=route.path("summary");
        double km=summary.path("lengthInMeters").asDouble()/1000, min=summary.path("travelTimeInSeconds").asDouble()/60;
        Double delay=summary.hasNonNull("trafficDelayInSeconds")?summary.path("trafficDelayInSeconds").asDouble()/60:null;
        List<Point> points=new ArrayList<>();
        for(var leg:route.path("legs"))for(var p:leg.path("points")){
            Point point=new Point(p.path("latitude").asDouble(Double.NaN),p.path("longitude").asDouble(Double.NaN));
            if(!point.valid())throw new IllegalArgumentException("Invalid geometry");
            points.add(point);
        }
        if(points.size()<2)throw new IllegalArgumentException("Missing geometry");
        Double toll=null;
        if(route.path("sections").isArray()){
            toll=0.0;
            BitSet edges=new BitSet(points.size());
            for(var section:route.path("sections"))if("TOLL_ROAD".equalsIgnoreCase(section.path("sectionType").asString())){
                int start=section.path("startPointIndex").asInt(-1), end=section.path("endPointIndex").asInt(-1);
                if(start<0||end<start||end>=points.size()){toll=null;break;}
                edges.set(start,end);
            }
            if(toll!=null){
                for(int i=edges.nextSetBit(0);i>=0;i=edges.nextSetBit(i+1))toll+=RouteScoring.distance(points.get(i),points.get(i+1));
                toll=Math.min(km,toll);
            }
        }
        return new Road(kind,kind,km,min,delay,toll,points.stream().map(Point::coordinates).toList());
    }
}
