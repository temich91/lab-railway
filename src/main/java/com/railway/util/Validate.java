package com.railway.util;
import com.railway.model.*;import java.util.*;
public final class Validate {
 public static void check(SimulationConfig c){
  Set<String> ids=new HashSet<>();
  for(StationConfig s:c.getStations()){id(ids,s.getName());require(s.getTracksCount()>0&&s.getLoadingTime()>0&&s.getUnloadingTime()>0,"Station settings");}
  for(SegmentConfig s:c.getSegments()){id(ids,s.getId());require(c.getStation(s.getStationA())!=null&&c.getStation(s.getStationB())!=null&&Double.isFinite(s.getDistanceKm())&&s.getDistanceKm()>0&&s.getSafeInterval()>0,"Segment settings");}
  for(TrainConfig t:c.getTrains()){id(ids,t.getId());require(Double.isFinite(t.getSpeedKmH()) && t.getSpeedKmH()>0,"Invalid speedKmH for "+t.getId());require(c.getStation(t.getHomeStation())!=null&&t.getOperatingCostPerKm()>0&&t.getMaxTractionWeight()>=t.getTareWeight(),"Train settings");for(WagonConfig w:t.getWagons())require(w.getCapacity()>0&&w.getCompatibleType()!=null,"Wagon settings");}
  for(StationConfig s:c.getStations()){int n=0;for(TrainConfig t:c.getTrains())if(t.getHomeStation().equals(s.getName()))n++;require(n<=s.getTracksCount(),"Initial station capacity exceeded");}
  require(!c.getCargos().isEmpty(),"No cargos");
  for(CargoConfig x:c.getCargos()){id(ids,x.getId());require(x.getReadyTime()>=0&&x.getType()!=null&&x.getWeight()>0&&x.getDeadline()>0&&x.getDeadline()<10000&&c.getStation(x.getFromStation())!=null&&c.getStation(x.getToStation())!=null&&!x.getFromStation().equals(x.getToStation()),"Cargo settings");}
  for(FailureConfig f:c.getFailures()){require(f.getTriggerTime()>=0&&f.getDuration()>0,"Failure interval");require("TRACK_BLOCKED".equals(f.getType())||"LOCOMOTIVE_BREAKDOWN".equals(f.getType()),"Failure type");}
 }
 private static void id(Set<String> ids,String s){require(s!=null&&s.matches("[A-Za-z0-9_-]+")&&ids.add(s),"Invalid or duplicate agent identifier: "+s);}
 private static void require(boolean b,String s){if(!b)throw new IllegalArgumentException(s);}
}
