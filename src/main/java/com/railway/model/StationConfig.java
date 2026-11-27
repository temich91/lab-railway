package com.railway.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public class StationConfig {
    private String name;
    private int tracksCount;     // Ограничение: K путей
    private int loadingTime;     // Время погрузки (минуты)
    private int unloadingTime;   // Время выгрузки (минуты)

    public StationConfig() {}

    public StationConfig(String name, int tracksCount, int loadingTime, int unloadingTime) {
        this.name = name;
        this.tracksCount = tracksCount;
        this.loadingTime = loadingTime;
        this.unloadingTime = unloadingTime;
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public int getTracksCount() { return tracksCount; }
    public void setTracksCount(int tracksCount) { this.tracksCount = tracksCount; }

    public int getLoadingTime() { return loadingTime; }
    public void setLoadingTime(int loadingTime) { this.loadingTime = loadingTime; }

    public int getUnloadingTime() { return unloadingTime; }
    public void setUnloadingTime(int unloadingTime) { this.unloadingTime = unloadingTime; }
}
