package com.railway.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.ArrayList;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public class DeliveryReport {
    private String scenarioName;
    private long executionTimestamp = System.currentTimeMillis();
    private List<CargoResult> cargoResults = new ArrayList<>();
    private List<TrainLeg> trainLegs = new ArrayList<>();
    private List<NegotiationEvent> negotiationEvents = new ArrayList<>();
    private List<IncidentEvent> incidentEvents = new ArrayList<>();

    public List<TrainOffer> trainOffers = new ArrayList<>();

    public static class TrainOffer {
        public String trainId, cargoId, station;
        public int readyTime, availableAt, waitMinutes;
        public double cost;

        public String describe() {
            return String.format("%s → %s. Груз готов на %d мин. Поезд доступен на %s с %d мин. Ожидание: %d мин.",
                    trainId, cargoId, readyTime, station, availableAt, waitMinutes);
        }
    }

    public static class CargoResult {
        public String cargoId;
        public CargoType type;
        public double weight;
        public String from;
        public String to;
        public String trainId;
        public int departTime;
        public int arrivalTime;
        public int deadline;
        public boolean onTime;
        public double cost;
        public String status; // "DELIVERED", "NO_TRAIN_FOUND", "DEADLINE_EXCEEDED"

        public CargoResult() {}

        public CargoResult(String cargoId, CargoType type, double weight, String from, String to, String trainId, int departTime, int arrivalTime, int deadline, boolean onTime, double cost, String status) {
            this.cargoId = cargoId;
            this.type = type;
            this.weight = weight;
            this.from = from;
            this.to = to;
            this.trainId = trainId;
            this.departTime = departTime;
            this.arrivalTime = arrivalTime;
            this.deadline = deadline;
            this.onTime = onTime;
            this.cost = cost;
            this.status = status;
        }
    }

    public static class TrainLeg {
        public String trainId;
        public String from;
        public String to;
        public int departTime;
        public int arrivalTime;
        public List<String> cargos = new ArrayList<>();

        public TrainLeg() {}

        public TrainLeg(String trainId, String from, String to, int departTime, int arrivalTime, List<String> cargos) {
            this.trainId = trainId;
            this.from = from;
            this.to = to;
            this.departTime = departTime;
            this.arrivalTime = arrivalTime;
            this.cargos = cargos;
        }
    }

    public List<ConflictEvent> conflictEvents = new ArrayList<>();
    public static class ConflictEvent {
        public String requestingTrain, blockingTrain, segmentId, cargoId, occupiedSlot;
        public int requestedStart, requestedEnd, nextFree;
    }

    public static class NegotiationEvent {
        public String requestingTrain;
        public String targetTrain;
        public String segmentId;
        public int slotEnter;
        public int slotExit;
        public boolean conceded;
        public String notes;

        public NegotiationEvent() {}

        public NegotiationEvent(String requestingTrain, String targetTrain, String segmentId, int slotEnter, int slotExit, boolean conceded, String notes) {
            this.requestingTrain = requestingTrain;
            this.targetTrain = targetTrain;
            this.segmentId = segmentId;
            this.slotEnter = slotEnter;
            this.slotExit = slotExit;
            this.conceded = conceded;
            this.notes = notes;
        }
    }

    public static class IncidentEvent {
        public String type;
        public String target;
        public int triggerTime;
        public int duration;
        public String description;
        public String resolution;

        public IncidentEvent() {}

        public IncidentEvent(String type, String target, int triggerTime, int duration, String description, String resolution) {
            this.type = type;
            this.target = target;
            this.triggerTime = triggerTime;
            this.duration = duration;
            this.description = description;
            this.resolution = resolution;
        }
    }

    public String getScenarioName() { return scenarioName; }
    public void setScenarioName(String scenarioName) { this.scenarioName = scenarioName; }

    public long getExecutionTimestamp() { return executionTimestamp; }
    public void setExecutionTimestamp(long executionTimestamp) { this.executionTimestamp = executionTimestamp; }

    public List<CargoResult> getCargoResults() { return cargoResults; }
    public void setCargoResults(List<CargoResult> cargoResults) { this.cargoResults = cargoResults; }

    public List<TrainLeg> getTrainLegs() { return trainLegs; }
    public void setTrainLegs(List<TrainLeg> trainLegs) { this.trainLegs = trainLegs; }

    public List<NegotiationEvent> getNegotiationEvents() { return negotiationEvents; }
    public void setNegotiationEvents(List<NegotiationEvent> negotiationEvents) { this.negotiationEvents = negotiationEvents; }

    public List<IncidentEvent> getIncidentEvents() { return incidentEvents; }
    public void setIncidentEvents(List<IncidentEvent> incidentEvents) { this.incidentEvents = incidentEvents; }
}
