package com.railway.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.ArrayList;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public class SimulationConfig {
    private String scenarioName;
    private List<StationConfig> stations = new ArrayList<>();
    private List<SegmentConfig> segments = new ArrayList<>();
    private List<TrainConfig> trains = new ArrayList<>();
    private List<CargoConfig> cargos = new ArrayList<>();
    private List<FailureConfig> failures = new ArrayList<>();

    public SimulationConfig() {}

    public StationConfig getStation(String name) {
        for (StationConfig s : stations) {
            if (s.getName().equalsIgnoreCase(name)) return s;
        }
        return null;
    }

    public SegmentConfig findSegment(String from, String to) {
        for (SegmentConfig s : segments) {
            if (s.connects(from, to)) return s;
        }
        return null;
    }

    public TrainConfig getTrain(String id) {
        for (TrainConfig t : trains) {
            if (t.getId().equalsIgnoreCase(id)) return t;
        }
        return null;
    }

    public String getScenarioName() { return scenarioName; }
    public void setScenarioName(String scenarioName) { this.scenarioName = scenarioName; }

    public List<StationConfig> getStations() { return stations; }
    public void setStations(List<StationConfig> stations) { this.stations = stations; }

    public List<SegmentConfig> getSegments() { return segments; }
    public void setSegments(List<SegmentConfig> segments) { this.segments = segments; }

    public List<TrainConfig> getTrains() { return trains; }
    public void setTrains(List<TrainConfig> trains) { this.trains = trains; }

    public List<CargoConfig> getCargos() { return cargos; }
    public void setCargos(List<CargoConfig> cargos) { this.cargos = cargos; }

    public List<FailureConfig> getFailures() { return failures; }
    public void setFailures(List<FailureConfig> failures) { this.failures = failures; }
}
