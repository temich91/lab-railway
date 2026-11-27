package com.railway.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public class FailureConfig {
    private String type;         // "TRACK_BLOCKED", "LOCOMOTIVE_BREAKDOWN"
    private String target;       // ID перегона или поезда
    private int triggerTime;     // Время наступления аварии (минуты)
    private int duration;        // Продолжительность сбоя (минуты)
    private String description;

    public FailureConfig() {}

    public FailureConfig(String type, String target, int triggerTime, int duration, String description) {
        this.type = type;
        this.target = target;
        this.triggerTime = triggerTime;
        this.duration = duration;
        this.description = description;
    }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getTarget() { return target; }
    public void setTarget(String target) { this.target = target; }

    public int getTriggerTime() { return triggerTime; }
    public void setTriggerTime(int triggerTime) { this.triggerTime = triggerTime; }

    public int getDuration() { return duration; }
    public void setDuration(int duration) { this.duration = duration; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
}
