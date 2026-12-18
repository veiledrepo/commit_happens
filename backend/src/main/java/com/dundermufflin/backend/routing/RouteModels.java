package com.dundermufflin.backend.routing;

import java.time.Instant;
import java.util.*;

public final class RouteModels {
    private RouteModels() {}
    public record Request(Long sourceId, Long destinationId, String vehicleType) {}
    public record Vehicle(String type, double kmPerLitre, String fuelType, double tollPerKm, String travelMode) {}
    public record Assumptions(double dieselPricePerLitre, double petrolPricePerLitre, double driverCostPerHour,
                              double kmPerLitre, String fuelType, double tollPerKm) {}
    public record Point(double lat, double lng) {
        public boolean valid(){return Double.isFinite(lat)&&Double.isFinite(lng)&&Math.abs(lat)<=90&&Math.abs(lng)<=180;}
        public List<Double> coordinates(){return List.of(lat,lng);}
    }
    public record Road(String id, String kind, double distanceKm, double durationMin, Double trafficDelayMin,
                       Double tollKm, List<List<Double>> geometry) {}
    public record Route(String id, String kind, double distanceKm, double durationMin, Double trafficDelayMin,
                        Double tollKm, List<List<Double>> geometry, double fuelLitres, double fuelCost, Double tollCost,
                        double driverCost, double totalCost, List<String> labels, boolean recommended) {}
    public record Result(String provider, Instant generatedAt, Long sourceId, Long destinationId, Vehicle vehicle,
                         Assumptions assumptions, String recommendedRouteId, List<String> notes, List<Route> routes) {}
    public record Roads(String provider,List<Road> routes,List<String> notes) {}
}
