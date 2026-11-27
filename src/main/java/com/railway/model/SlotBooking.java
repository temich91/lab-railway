package com.railway.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public class SlotBooking {
    private String trainId;
    private String fromStation;
    private String toStation;
    private String direction; // "A_TO_B" or "B_TO_A"
    private int tEnter;       // Время входа на перегон (минуты)
    private int tExit;        // Время выхода с перегона (минуты)
    private int priority;     // Приоритет груза/поезда для разрешения конфликтов
    private String cargoId;

    public SlotBooking() {}

    public SlotBooking(String trainId, String fromStation, String toStation, String direction, int tEnter, int tExit, int priority, String cargoId) {
        this.trainId = trainId;
        this.fromStation = fromStation;
        this.toStation = toStation;
        this.direction = direction;
        this.tEnter = tEnter;
        this.tExit = tExit;
        this.priority = priority;
        this.cargoId = cargoId;
    }

    public boolean overlaps(int start, int end) {
        return Math.max(this.tEnter, start) < Math.min(this.tExit, end);
    }

    public String getTrainId() { return trainId; }
    public void setTrainId(String trainId) { this.trainId = trainId; }

    public String getFromStation() { return fromStation; }
    public void setFromStation(String fromStation) { this.fromStation = fromStation; }

    public String getToStation() { return toStation; }
    public void setToStation(String toStation) { this.toStation = toStation; }

    public String getDirection() { return direction; }
    public void setDirection(String direction) { this.direction = direction; }

    public int gettEnter() { return tEnter; }
    public void settEnter(int tEnter) { this.tEnter = tEnter; }

    public int gettExit() { return tExit; }
    public void settExit(int tExit) { this.tExit = tExit; }

    public int getPriority() { return priority; }
    public void setPriority(int priority) { this.priority = priority; }

    public String getCargoId() { return cargoId; }
    public void setCargoId(String cargoId) { this.cargoId = cargoId; }

    @Override
    public String toString() {
        return "[" + trainId + " " + direction + " " + tEnter + "->" + tExit + "m prio=" + priority + "]";
    }
}
