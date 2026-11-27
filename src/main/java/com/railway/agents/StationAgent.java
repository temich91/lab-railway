package com.railway.agents;

import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.domain.DFService;
import jade.domain.FIPAAgentManagement.DFAgentDescription;
import jade.domain.FIPAAgentManagement.ServiceDescription;
import jade.domain.FIPAException;
import jade.lang.acl.ACLMessage;
import java.util.ArrayList;
import java.util.List;

public class StationAgent extends Agent {
    private StationPlanning planning;
    private String stationName;
    private int tracksCount; // K путей
    private int loadingTime;
    private int unloadingTime;

    // Занятость путей: список интервалов [start, end, trainId]
    public static class TrackOccupation {
        public int start;
        public int end;
        public String trainId;
        public String purpose; // "LOADING" or "ARRIVAL"

        public TrackOccupation(int start, int end, String trainId, String purpose) {
            this.start = start;
            this.end = end;
            this.trainId = trainId;
            this.purpose = purpose;
        }

        public boolean overlaps(int s, int e) {
            return Math.max(this.start, s) < Math.min(this.end, e);
        }
    }

    private final List<TrackOccupation> occupations = new ArrayList<>();
    private int maxConcurrentTracksObserved = 0;
    private final java.util.Map<String,TrackOccupation> departures = new java.util.HashMap<>();
    private static final int HORIZON=1000000;

    @Override
    protected void setup() {
        Object[] args = getArguments();
        if (args != null && args.length >= 4) {
            stationName = (String) args[0];
            tracksCount = (Integer) args[1];
            loadingTime = (Integer) args[2];
            unloadingTime = (Integer) args[3];
        } else {
            stationName = getLocalName();
            tracksCount = 2;
            loadingTime = 15;
            unloadingTime = 15;
        }

        if(args!=null && args.length>4){
            com.railway.model.SimulationConfig cfg=(com.railway.model.SimulationConfig)args[4];
            for(com.railway.model.TrainConfig t:cfg.getTrains())if(stationName.equals(t.getHomeStation()))occupations.add(new TrackOccupation(0,HORIZON,t.getId(),"PARKED"));
            if(occupations.size()>tracksCount)throw new IllegalArgumentException("Initial trains exceed station tracks: "+stationName);
        }
        if(args!=null && args.length>5 && args[5]!=null)
            planning=new StationPlanning(this,(com.railway.model.SimulationConfig)args[4],(String)args[5]);
        // Регистрация в Желтых страницах (DF)
        DFAgentDescription dfd = new DFAgentDescription();
        dfd.setName(getAID());
        ServiceDescription sd = new ServiceDescription();
        sd.setType("railway-station");
        sd.setName(stationName);
        dfd.addServices(sd);
        try {
            DFService.register(this, dfd);
            System.out.printf("[Станция %s] Запущена. Путей K=%d, время погр./выгр.=%d/%d мин.\n",
                    stationName, tracksCount, loadingTime, unloadingTime);
        } catch (FIPAException fe) {
            fe.printStackTrace();
        }

        addBehaviour(new CyclicBehaviour() {
            @Override
            public void action() {
                ACLMessage msg = receive();
                if (msg != null) {
                    handleMessage(msg);
                } else {
                    block();
                }
            }
        });
    }

    private void handleMessage(ACLMessage msg) {
        if(planning!=null && ("PLANNING_TURN".equals(msg.getConversationId()) || msg.getConversationId()!=null && msg.getConversationId().startsWith("RECORD_"))) {
            planning.handleReportMessage(msg);return;
        }
        String content = msg.getContent();
        String convId = msg.getConversationId();

        if ("LIST_TRAINS".equals(convId)) {
            int time=Integer.parseInt(content);
            java.util.Set<String> ids=new java.util.TreeSet<>();
            for(TrackOccupation o:occupations) if(o.start<=time && time<o.end) ids.add(o.trainId);
            com.railway.protocol.Rpc.reply(this,msg,true,String.join(",",ids));
            return;
        }

        // Запрос брони пути на погрузку (Станция отправления А)
        if ("REQUEST_TRACK_LOADING".equals(convId)) {
            // Формат: "trainId;startTime;duration"
            String[] parts = content.split(";");
            String trainId = parts[0];
            int start = Integer.parseInt(parts[1]);
            int duration = parts.length > 2 ? Integer.parseInt(parts[2]) : loadingTime;
            int end = start + duration;

            TrackOccupation own=null;
            for(TrackOccupation o:occupations)if(o.trainId.equals(trainId)&&o.end==HORIZON&&o.start<=start){own=o;break;}
            if(own==null){com.railway.protocol.Rpc.reply(this,msg,false,"TRAIN_NOT_AT_STATION");return;}
            own.end=end; departures.put(trainId+";"+start,own);
            com.railway.protocol.Rpc.reply(this,msg,true,"DEPARTURE_RESERVED");
        }

        // Запрос брони прибытия на станцию назначения В (Сквозная бронь)
        else if ("REQUEST_TRACK_ARRIVAL".equals(convId)) {
            // Формат: "trainId;arrivalTime;duration"
            String[] parts = content.split(";");
            String trainId = parts[0];
            int arrivalTime = Integer.parseInt(parts[1]);
            int duration = parts.length > 2 ? Integer.parseInt(parts[2]) : unloadingTime;
            int end = HORIZON;

            if (canOccupyTrack(arrivalTime, end)) {
                occupyTrack(arrivalTime, end, trainId, "ARRIVAL");
                ACLMessage reply = msg.createReply();
                reply.setPerformative(ACLMessage.INFORM);
                reply.setContent("ARRIVAL_TRACK_GRANTED;" + arrivalTime + ";" + end);
                send(reply);
                System.out.printf("[Станция %s] Путь прибытия и разгрузки ЗАБРОНИРОВАН для %s на [%d, %d] мин.\n",
                        stationName, trainId, arrivalTime, end);
            } else {
                int nextFree = findNextFreeTime(arrivalTime, duration);
                ACLMessage reply = msg.createReply();
                reply.setPerformative(ACLMessage.REFUSE);
                reply.setContent("ARRIVAL_TRACK_BUSY;NEXT_FREE=" + nextFree);
                send(reply);
                System.out.printf("[Станция %s] Нет свободного пути для прибытия поезда %s в %d мин. Предложено: %d мин.\n",
                        stationName, trainId, arrivalTime, nextFree);
            }
        }
        // Откат брони (если сквозная бронь не удалась)
        else if ("CANCEL_TRACK".equals(convId)) {
            String[] parts = content.split(";");
            String trainId = parts[0];
            int start = Integer.parseInt(parts[1]);
            TrackOccupation departure=departures.remove(trainId+";"+start);
            if(departure!=null)departure.end=HORIZON;
            else occupations.removeIf(o -> o.trainId.equals(trainId) && o.start == start);
            ACLMessage reply = msg.createReply();
            reply.setPerformative(ACLMessage.INFORM);
            reply.setContent("TRACK_CANCELLED");
            send(reply);
        }
    }

    private synchronized boolean canOccupyTrack(int start, int end) {
        java.util.TreeMap<Integer,Integer> events=new java.util.TreeMap<>();
        events.put(start,1);events.put(end,-1);
        for(TrackOccupation o:occupations){events.merge(o.start,1,Integer::sum);events.merge(o.end,-1,Integer::sum);}
        int count=0;for(java.util.Map.Entry<Integer,Integer> e:events.entrySet()){count+=e.getValue();if(count>tracksCount)return false;}return true;
    }
    private synchronized void occupyTrack(int start,int end,String trainId,String purpose){occupations.add(new TrackOccupation(start,end,trainId,purpose));}

    private synchronized int findNextFreeTime(int requestedStart, int duration) {
        int candidate = requestedStart + 5;
        while (!canOccupyTrack(candidate, candidate + duration) && candidate < 1000) {
            candidate += 5;
        }
        return candidate;
    }

    @Override
    protected void takeDown() {
        try {
            DFService.deregister(this);
        } catch (FIPAException fe) {
            // ignore on exit
        }
        System.out.printf("[Станция %s] Остановлена.\n", stationName);
    }
}
