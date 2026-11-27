package com.railway.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public class WagonConfig {
    private String id;
    private CargoType compatibleType;
    private double capacity;       // Максимальная вместимость (тонн)
    private double currentLoad;    // Текущая загрузка
    private String loadedCargoId;  // ID груза в вагоне

    public WagonConfig() {}

    public WagonConfig(String id, CargoType compatibleType, double capacity) {
        this.id = id;
        this.compatibleType = compatibleType;
        this.capacity = capacity;
        this.currentLoad = 0;
        this.loadedCargoId = null;
    }

    public boolean canAccept(CargoType cargoType, double weight) {
        if (this.compatibleType != cargoType) {
            return false;
        }
        return (this.currentLoad + weight) <= this.capacity;
    }

    public void load(String cargoId, double weight) {
        this.loadedCargoId = cargoId;
        this.currentLoad += weight;
    }

    public void unload() {
        this.loadedCargoId = null;
        this.currentLoad = 0;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public CargoType getCompatibleType() { return compatibleType; }
    public void setCompatibleType(CargoType compatibleType) { this.compatibleType = compatibleType; }

    public double getCapacity() { return capacity; }
    public void setCapacity(double capacity) { this.capacity = capacity; }

    public double getCurrentLoad() { return currentLoad; }
    public void setCurrentLoad(double currentLoad) { this.currentLoad = currentLoad; }

    public String getLoadedCargoId() { return loadedCargoId; }
    public void setLoadedCargoId(String loadedCargoId) { this.loadedCargoId = loadedCargoId; }
}
