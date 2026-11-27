package com.railway.agents;
import com.railway.model.*;
import com.railway.util.*;
import com.railway.protocol.Rpc;
import jade.core.*;
import jade.core.behaviours.*;
import jade.domain.*;
import jade.domain.FIPAAgentManagement.*;
import jade.lang.acl.*;
import java.util.*;

/** Sequential contract-net carrier. All trial reservations are rolled back on refusal. */
public class TrainAgent extends Agent {
 private TrainConfig train; private SimulationConfig net; private String position; private int clock;
 private static class Leg {String from,to,segment,cargo; int start,dep,arr,end;}
 protected void setup(){train=(TrainConfig)getArguments()[0];net=(SimulationConfig)getArguments()[1];position=train.getHomeStation();
  try{DFAgentDescription d=new DFAgentDescription();d.setName(getAID());ServiceDescription s=new ServiceDescription();s.setType("railway-train");s.setName(train.getId());d.addServices(s);DFService.register(this,d);}catch(Exception e){throw new RuntimeException(e);}
  addBehaviour(new CyclicBehaviour(){public void action(){ACLMessage m=receive();if(m==null){block();return;}try{TrainAgent.this.handle(m);}catch(Exception e){e.printStackTrace();Rpc.reply(myAgent,m,false,"ERROR: "+e.getMessage());}}});
 }
 private List<String> path(String from,String to){
  Map<String,Double> dist=new HashMap<>();Map<String,String> prev=new HashMap<>();Set<String> done=new HashSet<>();dist.put(from,0.0);
  while(true){String u=null;double best=Double.POSITIVE_INFINITY;for(String k:dist.keySet())if(!done.contains(k)&&dist.get(k)<best){best=dist.get(k);u=k;}if(u==null)return null;if(u.equals(to))break;done.add(u);
   for(SegmentConfig s:net.getSegments()){String v=s.getStationA().equals(u)?s.getStationB():s.getStationB().equals(u)?s.getStationA():null;
    if(v==null||(!train.getRoute().isEmpty()&&!train.getRoute().contains(v)))continue;double n=best+s.getDistanceKm();if(n<dist.getOrDefault(v,Double.POSITIVE_INFINITY)){dist.put(v,n);prev.put(v,u);}}
  }List<String> p=new ArrayList<>();for(String u=to;u!=null;u=prev.get(u)){p.add(u);if(u.equals(from))break;}Collections.reverse(p);return p;
 }
 private double distance(List<String> p){double d=0;for(int i=1;i<p.size();i++)d+=net.findSegment(p.get(i-1),p.get(i)).getDistanceKm();return d;}
 private double price(CargoConfig c,List<String> empty,List<String> loaded){double rate=train.getOperatingCostPerKm();return Math.round((distance(empty)*rate+distance(loaded)*(rate+c.getWeight()*0.01))*100.0)/100.0;}
 private void handle(ACLMessage m)throws Exception{
  if("YIELD_SLOT".equals(m.getConversationId())) {
   // Committed deliveries are binding: moving one leg alone would invalidate stations and later legs.
   Rpc.reply(this,m,false,"COMMITTED_DELIVERY: no verified replacement for the complete itinerary");return;
  }
  if(!"QUOTE".equals(m.getConversationId())&&!"BOOK".equals(m.getConversationId()))return;
  CargoConfig c=JsonUtils.fromJson(m.getContent(),CargoConfig.class);WagonConfig w=train.findAvailableWagon(c.getType(),c.getWeight());
  List<String> empty=path(position,c.getFromStation()),loaded=path(c.getFromStation(),c.getToStation());
  if(w==null||!train.canPullAdditionalWeight(c.getWeight())||empty==null||loaded==null||loaded.size()<2){Rpc.reply(this,m,false,"INCOMPATIBLE");return;}
  double cost=price(c,empty,loaded);
  if ("QUOTE".equals(m.getConversationId())) {
   DeliveryReport.TrainOffer offer = new DeliveryReport.TrainOffer();
   offer.trainId = train.getId();
   offer.cargoId = c.getId();
   offer.station = position;
   offer.readyTime = c.getReadyTime();
   offer.availableAt = Math.max(clock, offer.readyTime);
   offer.waitMinutes = offer.availableAt - offer.readyTime;
   offer.cost = cost;
   Rpc.reply(this, m, true, JsonUtils.toJson(offer));
   return;
  }
  List<Leg> booked=new ArrayList<>();int t=clock;boolean success=true;
  for(int phase=0;phase<2&&success;phase++){
   List<String> p=phase==0?empty:loaded;
   if(phase==1)t=Math.max(t,c.getReadyTime());
   for(int i=1;i<p.size();i++){
    String from=p.get(i-1),to=p.get(i);int load=phase==1&&i==1?net.getStation(from).getLoadingTime():0;
    int unload=phase==1&&i==p.size()-1?net.getStation(to).getUnloadingTime():0;
    Leg l=reserve(from,to,t,load,unload,c,phase==1?c.getId():"");if(l==null){success=false;break;}booked.add(l);t=l.end;
   }
  }
  if(!success||t>c.getDeadline()){rollback(booked);Rpc.reply(this,m,false,"NO_FEASIBLE_SCHEDULE_BEFORE_DEADLINE");return;}
  w.load(c.getId(),c.getWeight());position=c.getToStation();clock=t;w.unload();
  int depart=-1,arrival=-1;for(Leg l:booked){if(!l.cargo.isEmpty()){if(depart<0)depart=l.dep;arrival=l.arr;}Rpc.call(this,net.getStations().get(0).getName(),"RECORD_TRAIN_LEG",train.getId()+";"+l.from+";"+l.to+";"+l.dep+";"+l.arr+";"+l.cargo);}
  Rpc.reply(this,m,true,depart+";"+arrival+";"+t+";"+cost);
 }
 private boolean broken(int start,int end){for(FailureConfig f:net.getFailures())if("LOCOMOTIVE_BREAKDOWN".equals(f.getType())&&train.getId().equals(f.getTarget())&&Math.max(start,f.getTriggerTime())<Math.min(end,f.getTriggerTime()+f.getDuration()))return true;return false;}
 private Leg reserve(String from,String to,int earliest,int load,int unload,CargoConfig c,String carried){
  SegmentConfig seg=net.findSegment(from,to);
  int travelMinutes = seg.minutesAt(train.getSpeedKmH());
  for(int dep=earliest+load;dep+travelMinutes+unload<=c.getDeadline();dep++){
   int arr=dep+travelMinutes,end=arr+unload;if(broken(earliest,end)){
    int repair=earliest;for(FailureConfig f:net.getFailures())if("LOCOMOTIVE_BREAKDOWN".equals(f.getType())&&train.getId().equals(f.getTarget())&&Math.max(earliest,f.getTriggerTime())<Math.min(end,f.getTriggerTime()+f.getDuration()))repair=Math.max(repair,f.getTriggerTime()+f.getDuration());
    earliest=repair;dep=Math.max(dep,repair+load-1);continue;
   }
   String body=train.getId()+";"+from+";"+to+";"+dep+";"+c.getPriority()+";"+c.getId()+";"+arr;
   ACLMessage slot=Rpc.call(this,seg.getId(),"REQUEST_SLOT",body);
   if(!Rpc.ok(slot)) {
    String detail=slot==null?"":slot.getContent();
    int next=dep+1;String other=null;
    for(String part:detail.split(";")){if(part.startsWith("NEXT_FREE="))next=Integer.parseInt(part.substring(10));if(part.startsWith("CONFLICT_TRAIN="))other=part.substring(15);}
    if (other != null) {
     Rpc.call(this, net.getStations().get(0).getName(), "RECORD_CONFLICT",
       train.getId()+";"+other+";"+seg.getId()+";"+dep+";"+arr+";"+next+";"+c.getId()+";"+detail.split("CONFLICT_SLOT=")[1].split(";")[0]);
    }
    if(other!=null && !other.equals(train.getId()) && next+travelMinutes+unload>c.getDeadline()) {
     ACLMessage answer=Rpc.call(this,other,"YIELD_SLOT",body);
     ACLMessage event=new ACLMessage(ACLMessage.INFORM);event.addReceiver(new AID(net.getStations().get(0).getName(),AID.ISLOCALNAME));event.setConversationId("RECORD_NEGOTIATION");
     event.setContent(train.getId()+";"+other+";"+seg.getId()+";"+dep+";"+arr+";false;"+(answer==null?"TIMEOUT":answer.getContent()));send(event);
     return null;
    }
    dep=Math.max(dep,next-1);continue;
   }
   int start=earliest;int duration=Math.max(1,dep-start);
   if(!Rpc.ok(Rpc.call(this,from,"REQUEST_TRACK_LOADING",train.getId()+";"+start+";"+duration)))continue;
   if(!Rpc.ok(Rpc.call(this,to,"REQUEST_TRACK_ARRIVAL",train.getId()+";"+arr+";"+Math.max(1,unload)))){cancel(from,start);continue;}
   if(!Rpc.ok(Rpc.call(this,seg.getId(),"CONFIRM_SLOT",body))){cancel(from,start);cancel(to,arr);continue;}
   Leg l=new Leg();l.from=from;l.to=to;l.segment=seg.getId();l.start=start;l.dep=dep;l.arr=arr;l.end=arr+Math.max(1,unload);l.cargo=carried;return l;
  }return null;
 }
 private void cancel(String s,int t){Rpc.call(this,s,"CANCEL_TRACK",train.getId()+";"+t);}
 private void rollback(List<Leg> legs){Collections.reverse(legs);for(Leg l:legs){cancel(l.from,l.start);cancel(l.to,l.arr);Rpc.call(this,l.segment,"CANCEL_SLOT",train.getId()+";"+l.dep);}}
 protected void takeDown(){try{DFService.deregister(this);}catch(Exception ignored){}}
}

