package com.dundermufflin.backend.routing;

import com.dundermufflin.backend.exception.ApiException;
import com.dundermufflin.backend.routing.RouteModels.*;
import java.util.*;

final class RouteScoring {
    private RouteScoring() {}
    static Vehicle vehicle(String type) {
        String value=type==null?"truck":type.trim().toLowerCase(Locale.ROOT).replace('_',' ');
        return switch(value) {
            case "bike" -> new Vehicle("Bike",40,"petrol",0,"motorcycle");
            case "goods carrier" -> new Vehicle("Goods carrier",20,"diesel",1.2,"van");
            case "van" -> new Vehicle("Van",12,"diesel",1.2,"van");
            case "mini truck" -> new Vehicle("Mini truck",14,"diesel",1.9,"truck");
            case "truck" -> new Vehicle("Truck",6,"diesel",3.8,"truck");
            default -> throw ApiException.badRequest("Unknown vehicle type");
        };
    }
    static double distance(Point a,Point b) {
        double lat=Math.toRadians(b.lat()-a.lat()), lon=Math.toRadians(b.lng()-a.lng());
        double h=Math.pow(Math.sin(lat/2),2)+Math.cos(Math.toRadians(a.lat()))*Math.cos(Math.toRadians(b.lat()))*Math.pow(Math.sin(lon/2),2);
        return 6371*2*Math.asin(Math.sqrt(Math.min(1,Math.max(0,h))));
    }
    static double round(double n){return Math.round(n*100.0)/100.0;}
    static List<Road> unique(List<Road> candidates) {
        List<Road> result=new ArrayList<>();
        for(var r:candidates) {
            if(!Double.isFinite(r.distanceKm())||!Double.isFinite(r.durationMin())||r.distanceKm()<=0||r.durationMin()<=0) continue;
            if(result.stream().noneMatch(a->Math.abs(a.distanceKm()-r.distanceKm())<=a.distanceKm()*.005
                &&Math.abs(a.durationMin()-r.durationMin())<=a.durationMin()*.01)) result.add(r);
        }
        return List.copyOf(result);
    }
    static List<Route> score(List<Road> roads,Assumptions a) {
        List<Route> costs=new ArrayList<>();
        for(Road r:roads) {
            double speed=r.distanceKm()/(r.durationMin()/60);
            double factor=speed<=30?1.25:speed<=45?1.10:speed<=75?1:1.08;
            double litres=r.distanceKm()/a.kmPerLitre()*factor;
            double fuel=litres*("petrol".equals(a.fuelType())?a.petrolPricePerLitre():a.dieselPricePerLitre());
            Double toll=r.tollKm()==null?null:r.tollKm()*a.tollPerKm();
            double driver=r.durationMin()/60*a.driverCostPerHour();
            costs.add(new Route(r.id(),r.kind(),r.distanceKm(),r.durationMin(),r.trafficDelayMin(),r.tollKm(),r.geometry(),
                round(litres),round(fuel),toll==null?null:round(toll),round(driver),round(fuel+(toll==null?0:toll)+driver),List.of(),false));
        }
        if(costs.isEmpty()) return List.of();
        Route fastest=costs.stream().min(Comparator.comparingDouble(Route::durationMin).thenComparingDouble(Route::distanceKm)).orElseThrow();
        Route shortest=costs.stream().min(Comparator.comparingDouble(Route::distanceKm).thenComparingDouble(Route::durationMin)).orElseThrow();
        Route fuel=costs.stream().min(Comparator.comparingDouble(Route::fuelLitres).thenComparingDouble(Route::durationMin)).orElseThrow();
        Route cheapest=costs.stream().min(Comparator.comparingDouble(Route::totalCost).thenComparingDouble(Route::durationMin)).orElseThrow();
        return costs.stream().map(r->{
            List<String> labels=new ArrayList<>();
            if(r==fastest)labels.add("FASTEST");
            if(r==shortest)labels.add("SHORTEST");
            if(r==fuel)labels.add("MOST_FUEL_EFFICIENT");
            if(r==cheapest)labels.add("CHEAPEST");
            return new Route(r.id(),r.kind(),r.distanceKm(),r.durationMin(),r.trafficDelayMin(),r.tollKm(),r.geometry(),
                r.fuelLitres(),r.fuelCost(),r.tollCost(),r.driverCost(),r.totalCost(),List.copyOf(labels),r==cheapest);
        }).toList();
    }
}
