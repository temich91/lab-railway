package com.railway.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.ArrayList;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public class TrainConfig {
    private String id;
    private double operatingCostPerKm=10.0;
    public double getOperatingCostPerKm(){return operatingCostPerKm;}
    public void setOperatingCostPerKm(double v){operatingCostPerKm=v;}
    private String homeStation;
    private double locomotivePower;   // Мощность локомотива (кВт)
    private double maxTractionWeight; // Максимальная суммарная масса состава (тонн)
    private double tareWeight;        // Вес порожнего состава (собственный вес локомотива + вагонов)
    private double speedKmH;          // Средняя скорость движения (км/ч)
    private List<WagonConfig> wagons = new ArrayList<>();
    private List<String> route = new ArrayList<>(); // Доступные станции маршрута (A, B...)

    public TrainConfig() {}

    public TrainConfig(String id, String homeStation, double locomotivePower, double maxTractionWeight, double tareWeight, double speedKmH) {
        this.id = id;
        this.homeStation = homeStation;
        this.locomotivePower = locomotivePower;
        this.maxTractionWeight = maxTractionWeight;
        this.tareWeight = tareWeight;
        this.speedKmH = speedKmH;
    }

    public double getCurrentTotalWeight() {
        double payload = 0;
        for (WagonConfig w : wagons) {
            payload += w.getCurrentLoad();
        }
        return tareWeight + payload;
    }

    public boolean canPullAdditionalWeight(double weight) {
        return (getCurrentTotalWeight() + weight) <= maxTractionWeight;
    }

    public WagonConfig findAvailableWagon(CargoType type, double weight) {
        for (WagonConfig w : wagons) {
            if (w.canAccept(type, weight)) {
                return w;
            }
        }
        return null;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getHomeStation() { return homeStation; }
    public void setHomeStation(String homeStation) { this.homeStation = homeStation; }

    public double getLocomotivePower() { return locomotivePower; }
    public void setLocomotivePower(double locomotivePower) { this.locomotivePower = locomotivePower; }

    public double getMaxTractionWeight() { return maxTractionWeight; }
    public void setMaxTractionWeight(double maxTractionWeight) { this.maxTractionWeight = maxTractionWeight; }

    public double getTareWeight() { return tareWeight; }
    public void setTareWeight(double tareWeight) { this.tareWeight = tareWeight; }

    public double getSpeedKmH() { return speedKmH; }
    public void setSpeedKmH(double speedKmH) { this.speedKmH = speedKmH; }

    public List<WagonConfig> getWagons() { return wagons; }
    public void setWagons(List<WagonConfig> wagons) { this.wagons = wagons; }

    public List<String> getRoute() { return route; }
    public void setRoute(List<String> route) { this.route = route; }
}
