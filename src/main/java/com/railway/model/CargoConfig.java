package com.railway.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public class CargoConfig {
    private String id;
    private int readyTime;
    public int getReadyTime(){return readyTime;}
    public void setReadyTime(int v){readyTime=v;}
    private CargoType type;
    private double weight;
    private String fromStation;
    private String toStation;
    private int deadline;    // Директивный срок доставки (минуты от старта)
    private int priority;    // 1-10 (высокий приоритет дает преимущество на торгах)
    private double value;    // Стоимость груза / базовый бюджет

    public CargoConfig() {}

    public CargoConfig(String id, CargoType type, double weight, String fromStation, String toStation, int deadline, int priority, double value) {
        this.id = id;
        this.type = type;
        this.weight = weight;
        this.fromStation = fromStation;
        this.toStation = toStation;
        this.deadline = deadline;
        this.priority = priority;
        this.value = value;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public CargoType getType() { return type; }
    public void setType(CargoType type) { this.type = type; }

    public double getWeight() { return weight; }
    public void setWeight(double weight) { this.weight = weight; }

    public String getFromStation() { return fromStation; }
    public void setFromStation(String fromStation) { this.fromStation = fromStation; }

    public String getToStation() { return toStation; }
    public void setToStation(String toStation) { this.toStation = toStation; }

    public int getDeadline() { return deadline; }
    public void setDeadline(int deadline) { this.deadline = deadline; }

    public int getPriority() { return priority; }
    public void setPriority(int priority) { this.priority = priority; }

    public double getValue() { return value; }
    public void setValue(double value) { this.value = value; }

    @Override
    public String toString() {
        return "Cargo[" + id + " " + type + " " + weight + "t " + fromStation + "->" + toStation + " dl=" + deadline + " prio=" + priority + "]";
    }
}
