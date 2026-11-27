package com.railway.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public class SegmentConfig {
    private String id;
    private String stationA;
    private String stationB;
    private double distanceKm;
    private int safeInterval;      // Интервал попутного следования (минуты)
    private boolean doubleTrack;   // true = два пути, false = однопутный (встречные запрещены)

    public SegmentConfig() {}

    public SegmentConfig(String id, String stationA, String stationB, double distanceKm, int safeInterval, boolean doubleTrack) {
        this.id = id;
        this.stationA = stationA;
        this.stationB = stationB;
        this.distanceKm = distanceKm;
        this.safeInterval = safeInterval;
        this.doubleTrack = doubleTrack;
    }

    public boolean connects(String s1, String s2) {
        return (stationA.equalsIgnoreCase(s1) && stationB.equalsIgnoreCase(s2)) ||
               (stationA.equalsIgnoreCase(s2) && stationB.equalsIgnoreCase(s1));
    }

    public String getDirection(String from, String to) {
        if (stationA.equalsIgnoreCase(from) && stationB.equalsIgnoreCase(to)) return "A_TO_B";
        if (stationB.equalsIgnoreCase(from) && stationA.equalsIgnoreCase(to)) return "B_TO_A";
        return "UNKNOWN";
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getStationA() { return stationA; }
    public void setStationA(String stationA) { this.stationA = stationA; }

    public String getStationB() { return stationB; }
    public void setStationB(String stationB) { this.stationB = stationB; }

    public double getDistanceKm() { return distanceKm; }
    public void setDistanceKm(double distanceKm) { this.distanceKm = distanceKm; }

    public int minutesAt(double speedKmH) {
        return Math.toIntExact((long) Math.ceil(60.0 * distanceKm / speedKmH));
    }

    public int getSafeInterval() { return safeInterval; }
    public void setSafeInterval(int safeInterval) { this.safeInterval = safeInterval; }

    public boolean isDoubleTrack() { return doubleTrack; }
    public void setDoubleTrack(boolean doubleTrack) { this.doubleTrack = doubleTrack; }
}
