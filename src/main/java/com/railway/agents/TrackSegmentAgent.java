package com.railway.agents;

import com.railway.model.SlotBooking;
import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.domain.DFService;
import jade.domain.FIPAAgentManagement.DFAgentDescription;
import jade.domain.FIPAAgentManagement.Property;
import jade.domain.FIPAAgentManagement.ServiceDescription;
import jade.domain.FIPAException;
import jade.lang.acl.ACLMessage;
import java.util.ArrayList;
import java.util.List;

public class TrackSegmentAgent extends Agent {
    private String segmentId;
    private String stationA;
    private String stationB;
    private int safeInterval;
    private boolean doubleTrack;

    private final List<SlotBooking> confirmedSlots = new ArrayList<>();
    private final List<int[]> blockedIntervals = new ArrayList<>(); // Для моделирования аварий [start, end]

    @Override
    protected void setup() {
        Object[] args = getArguments();
        if (args != null && args.length >= 5) {
            segmentId = (String) args[0];
            stationA = (String) args[1];
            stationB = (String) args[2];
            safeInterval = (Integer) args[3];
            doubleTrack = (Boolean) args[4];
        } else {
            segmentId = getLocalName();
            stationA = "Station-A";
            stationB = "Station-B";
            safeInterval = 10;
            doubleTrack = false;
        }

        // Регистрация в DF
        DFAgentDescription dfd = new DFAgentDescription();
        dfd.setName(getAID());
        ServiceDescription sd = new ServiceDescription();
        sd.setType("railway-segment");
        sd.setName(segmentId);
        dfd.addServices(sd);
        try {
            DFService.register(this, dfd);
            System.out.printf("[Перегон %s (%s <-> %s)] Запущен. Безопасный интервал: %d мин, 2-путный: %b\n",
                    segmentId, stationA, stationB, safeInterval, doubleTrack);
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
        String convId = msg.getConversationId();
        String content = msg.getContent();

        // 1. Запрос проверки/бронирования слота [tEnter, tExit, direction, trainId, priority, cargoId]
        if ("CANCEL_SLOT".equals(convId)) {
            String[] p=content.split(";"); confirmedSlots.removeIf(b -> b.getTrainId().equals(p[0]) && b.gettEnter()==Integer.parseInt(p[1]));
            com.railway.protocol.Rpc.reply(this,msg,true,"CANCELLED"); return;
        }
        if ("REQUEST_SLOT".equals(convId)) {
            String[] parts = content.split(";");
            String trainId = parts[0];
            String from = parts[1];
            String to = parts[2];
            int tEnter = Integer.parseInt(parts[3]);
            int tExit = Integer.parseInt(parts[6]);
            int priority = parts.length > 4 ? Integer.parseInt(parts[4]) : 5;
            String cargoId = parts.length > 5 ? parts[5] : "";
            String direction = getDirection(from, to);

            // Проверка на блокировку из-за аварии/ремонта
            if (isBlockedByIncident(tEnter, tExit)) {
                int nextFree = findNextFreeAfterIncident(tEnter);
                ACLMessage reply = msg.createReply();
                reply.setPerformative(ACLMessage.REFUSE);
                reply.setContent("BLOCKED_BY_INCIDENT;NEXT_FREE=" + nextFree);
                send(reply);
                System.out.printf("[Перегон %s] Путь закрыт на ремонт в интервале [%d, %d]! Отказ поезду %s.\n",
                        segmentId, tEnter, tExit, trainId);
                return;
            }

            // Проверка конфликтов с другими поездами
            SlotBooking conflict = findConflictingSlot(tEnter, tExit, direction);
            if (conflict == null) {
                // Слот свободен! Отправляем предварительное согласие
                ACLMessage reply = msg.createReply();
                reply.setPerformative(ACLMessage.INFORM);
                reply.setContent("SLOT_AVAILABLE;" + tEnter + ";" + tExit);
                send(reply);
                System.out.printf("[Перегон %s] Слот [%d, %d] мин (%s) СВОБОДЕН для поезда %s.\n",
                        segmentId, tEnter, tExit, direction, trainId);
            } else {
                // Конфликт! Предлагаем другое время и сообщаем ID поезда-соперника для возможных переговоров
                int nextFree = findNextFreeSlot(tEnter, tExit - tEnter, direction);
                ACLMessage reply = msg.createReply();
                reply.setPerformative(ACLMessage.REFUSE);
                reply.setContent("SLOT_BUSY;CONFLICT_TRAIN=" + conflict.getTrainId() +
                        ";NEXT_FREE=" + nextFree +
                        ";CONFLICT_SLOT=" + conflict.gettEnter() + "-" + conflict.gettExit() +
                        ";CONFLICT_PRIO=" + conflict.getPriority());
                send(reply);
                System.out.printf("[Перегон %s] Конфликт на слоте [%d, %d] мин! Занят поездом %s. Предложено: %d мин.\n",
                        segmentId, tEnter, tExit, conflict.getTrainId(), nextFree);
            }
        }
        // 2. Окончательное подтверждение слота (после подтверждения станции прибытия)
        else if ("CONFIRM_SLOT".equals(convId)) {
            String[] parts = content.split(";");
            String trainId = parts[0];
            String from = parts[1];
            String to = parts[2];
            int tEnter = Integer.parseInt(parts[3]);
            int tExit = Integer.parseInt(parts[6]);
            int priority = Integer.parseInt(parts[4]);
            String cargoId = parts.length > 5 ? parts[5] : "";
            String direction = getDirection(from, to);

            if (isBlockedByIncident(tEnter, tExit) || findConflictingSlot(tEnter, tExit, direction) != null) {
                ACLMessage refused = msg.createReply();
                refused.setPerformative(ACLMessage.REFUSE);
                refused.setContent("SLOT_NO_LONGER_AVAILABLE");
                send(refused);
                return;
            }
            SlotBooking booking = new SlotBooking(trainId, from, to, direction, tEnter, tExit, priority, cargoId);
            confirmedSlots.add(booking);

            ACLMessage reply = msg.createReply();
            reply.setPerformative(ACLMessage.INFORM);
            reply.setContent("SLOT_CONFIRMED;" + tEnter + ";" + tExit);
            send(reply);
            System.out.printf("[Перегон %s] Слот [%d, %d] мин ОКОНЧАТЕЛЬНО ЗАКРЕПЛЕН за поездом %s.\n",
                    segmentId, tEnter, tExit, trainId);
        }
        // 3. Смещение слота в результате переговоров (поезд уступил)
        else if ("SHIFT_SLOT".equals(convId)) {
            com.railway.protocol.Rpc.reply(this,msg,false,"FULL_ITINERARY_REBOOK_REQUIRED");
        }
        // 4. Ввод аварии / блокировки перегона (Нештатная ситуация)
        else if ("INJECT_BLOCKAGE".equals(convId)) {
            String[] parts = content.split(";");
            int start = Integer.parseInt(parts[0]);
            int duration = Integer.parseInt(parts[1]);
            blockedIntervals.add(new int[]{start, start + duration});
            System.out.printf("[Перегон %s] !!! АВАРИЯ/РЕМОНТ ПУТИ: закрыт на [%d, %d] мин !!!\n",
                    segmentId, start, start + duration);
        }
    }

    private String getDirection(String from, String to) {
        if (stationA.equalsIgnoreCase(from) && stationB.equalsIgnoreCase(to)) return "A_TO_B";
        return "B_TO_A";
    }

    private boolean isBlockedByIncident(int start, int end) {
        for (int[] b : blockedIntervals) {
            if (Math.max(b[0], start) < Math.min(b[1], end)) {
                return true;
            }
        }
        return false;
    }

    private int findNextFreeAfterIncident(int requested) {
        int maxBlocked = requested;
        for (int[] b : blockedIntervals) {
            if (b[1] > maxBlocked) maxBlocked = b[1];
        }
        return maxBlocked + 5;
    }

    private SlotBooking findConflictingSlot(int tEnter, int tExit, String direction) {
        for (SlotBooking sb : confirmedSlots) {
            if (sb.getDirection().equals(direction)) {
                // При постоянной скорости достаточно проверить интервал на обоих концах.
                boolean before = tEnter + safeInterval <= sb.gettEnter()
                        && tExit + safeInterval <= sb.gettExit();
                boolean after = tEnter >= sb.gettEnter() + safeInterval
                        && tExit >= sb.gettExit() + safeInterval;
                if (!before && !after) return sb;
            } else if (!doubleTrack && Math.max(sb.gettEnter(), tEnter) < Math.min(sb.gettExit(), tExit)) {
                return sb;
            }
        }
        return null;
    }

    private int findNextFreeSlot(int requestedEnter, int travelMinutes, String direction) {
        int candidate = requestedEnter + 1;
        while (findConflictingSlot(candidate, candidate + travelMinutes, direction) != null
                || isBlockedByIncident(candidate, candidate + travelMinutes)) {
            candidate++;
        }
        return candidate;
    }

    @Override
    protected void takeDown() {
        try {
            DFService.deregister(this);
        } catch (FIPAException fe) {
            // ignore
        }
        System.out.printf("[Перегон %s] Остановлен.\n", segmentId);
    }
}
