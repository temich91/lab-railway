package com.railway.agents;

import com.railway.model.*;
import com.railway.util.JsonUtils;
import com.railway.util.ReportGenerator;
import jade.core.AID;
import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.core.behaviours.WakerBehaviour;
import jade.lang.acl.ACLMessage;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class StationPlanning {
    private final Agent owner;
    private SimulationConfig config;
    private final DeliveryReport report = new DeliveryReport();
    private int totalCargosExpected = 0;
    private int cargosReported = 0;
    private final java.util.Queue<ACLMessage> queue = new java.util.LinkedList<>();
    private boolean planning = false;
    private void grantNext(){
        if(planning || cargosReported>=config.getCargos().size())return;
        String expected=config.getCargos().get(cargosReported).getId();
        java.util.Iterator<ACLMessage> it=queue.iterator();
        while(it.hasNext()){ACLMessage m=it.next();if(m.getSender().getLocalName().equals(expected)){it.remove();planning=true;com.railway.protocol.Rpc.reply(owner,m,true,"TURN");return;}}
    }
    private String outputDir = "output";

    public StationPlanning(Agent owner, SimulationConfig config, String outputDir) {
        this.owner=owner;this.config=config;this.outputDir=outputDir;
        if (config != null) {
            report.setScenarioName(config.getScenarioName());
            totalCargosExpected = config.getCargos().size();
        } else {
            report.setScenarioName("Стандартный сценарий перевозки");
            totalCargosExpected = 3;
        }

        System.out.printf("[Станция: планирование] Запущен. Ожидается обработка %d грузов. Вывод отчетов в: %s\n",
                totalCargosExpected, outputDir);

        // Обработка нештатных ситуаций (Бонусный блок)
        scheduleFailureEvents();

        // Тайм-аут ожидания завершения моделирования (10 минут, чтобы успеть подключить вторую машину)
        owner.addBehaviour(new WakerBehaviour(owner, 600000) {
            @Override
            protected void onWake() {
                if (cargosReported < totalCargosExpected) {
                    System.out.println("[Станция: планирование] Сработал 10-минутный тайм-аут симуляции. Формирование итогового отчета...");
                    finalizeSimulation();
                }
            }
        });
    }

    private void scheduleFailureEvents() {
        if (config == null || config.getFailures() == null) return;
        for (FailureConfig fc : config.getFailures()) {
            owner.addBehaviour(new WakerBehaviour(owner, 300) {
                @Override
                protected void onWake() {
                    System.out.printf("\n[Станция: планирование] >>> ИНИЦИАЛИЗАЦИЯ СБОЯ: %s для объекта %s (длительность: %d мин) <<<\n",
                            fc.getType(), fc.getTarget(), fc.getDuration());

                    if ("TRACK_BLOCKED".equalsIgnoreCase(fc.getType())) {
                        ACLMessage alert = new ACLMessage(ACLMessage.INFORM);
                        alert.addReceiver(new AID(fc.getTarget(), AID.ISLOCALNAME));
                        alert.setConversationId("INJECT_BLOCKAGE");
                        alert.setContent(fc.getTriggerTime() + ";" + fc.getDuration());
                        owner.send(alert);

                        report.getIncidentEvents().add(new DeliveryReport.IncidentEvent(
                                fc.getType(), fc.getTarget(), fc.getTriggerTime(), fc.getDuration(),
                                fc.getDescription(), "Перегон заблокирован. Поезда запрашивают объезд или сдвиг слотов."
                        ));
                    } else if ("LOCOMOTIVE_BREAKDOWN".equalsIgnoreCase(fc.getType())) {
                        ACLMessage alert = new ACLMessage(ACLMessage.INFORM);
                        alert.addReceiver(new AID(fc.getTarget(), AID.ISLOCALNAME));
                        alert.setConversationId("LOCOMOTIVE_BREAKDOWN");
                        alert.setContent(fc.getTriggerTime() + ";" + fc.getDuration());
                        owner.send(alert);

                        report.getIncidentEvents().add(new DeliveryReport.IncidentEvent(
                                fc.getType(), fc.getTarget(), fc.getTriggerTime(), fc.getDuration(),
                                fc.getDescription(), "Учтён интервал ремонта. Выбор другого поезда либо ожидание восстановления до дедлайна."
                        ));
                    }
                }
            });
        }
    }

    public void handleReportMessage(ACLMessage msg) {
        String convId = msg.getConversationId();
        String content = msg.getContent();

        if ("PLANNING_TURN".equals(convId)) { if(planning && cargosReported<config.getCargos().size() && msg.getSender().getLocalName().equals(config.getCargos().get(cargosReported).getId()))return;
            queue.removeIf(q -> q.getSender().equals(msg.getSender())); queue.add(msg); grantNext(); return; }
        if ("RECORD_OFFER".equals(convId)) {
            try {
                DeliveryReport.TrainOffer offer = JsonUtils.fromJson(content, DeliveryReport.TrainOffer.class);
                report.trainOffers.add(offer);
                System.out.println("[Предложение] " + offer.describe());
                com.railway.protocol.Rpc.reply(owner, msg, true, "RECORDED");
            } catch (IOException e) {
                com.railway.protocol.Rpc.reply(owner, msg, false, "INVALID_OFFER");
            }
            return;
        }
        if ("RECORD_CARGO_RESULT".equals(convId)) {
            // "cargoId;type;weight;from;to;trainId;dep;arr;deadline;onTime;cost;status"
            String[] p = content.split(";");
            DeliveryReport.CargoResult cr = new DeliveryReport.CargoResult(
                    p[0], CargoType.valueOf(p[1]), Double.parseDouble(p[2]),
                    p[3], p[4], p[5], Integer.parseInt(p[6]), Integer.parseInt(p[7]),
                    Integer.parseInt(p[8]), Boolean.parseBoolean(p[9]),
                    Double.parseDouble(p[10]), p[11]
            );
            report.getCargoResults().add(cr);
            cargosReported++;
            String outcome = "DELIVERED".equals(cr.status)
                    ? String.format("%s, отправление %d мин, прибытие %d мин", cr.trainId, cr.departTime, cr.arrivalTime)
                    : "рейс не назначен (" + cr.status + ")";
            System.out.printf("[Итог %d/%d] %s | %s, %.1f т | %s → %s | %s%n",
                    cargosReported, totalCargosExpected, cr.cargoId, cr.type, cr.weight, cr.from, cr.to, outcome);
            planning=false; grantNext();

            if (cargosReported >= totalCargosExpected) {
                System.out.println("[Станция: планирование] Все грузы обработаны! Формирование итогового отчета...");
                finalizeSimulation();
            }
        } else if ("RECORD_TRAIN_LEG".equals(convId)) {
            com.railway.protocol.Rpc.reply(owner,msg,true,"RECORDED");
            // "trainId;from;to;dep;arr;cargoId"
            String[] p = content.split(";");
            List<String> carried = new ArrayList<>();
            if (p.length > 5 && !p[5].isEmpty()) {
                carried.add(p[5]);
            }
            report.getTrainLegs().add(new DeliveryReport.TrainLeg(
                    p[0], p[1], p[2], Integer.parseInt(p[3]), Integer.parseInt(p[4]), carried
            ));
        } else if ("RECORD_CONFLICT".equals(convId)) {
            String[] fields = content.split(";");
            DeliveryReport.ConflictEvent e = new DeliveryReport.ConflictEvent();
            e.requestingTrain = fields[0];
            e.blockingTrain = fields[1];
            e.segmentId = fields[2];
            e.requestedStart = Integer.parseInt(fields[3]);
            e.requestedEnd = Integer.parseInt(fields[4]);
            e.nextFree = Integer.parseInt(fields[5]);
            e.cargoId = fields[6];
            e.occupiedSlot = fields[7];
            report.conflictEvents.add(e);
            com.railway.protocol.Rpc.reply(owner,msg,true,"RECORDED");
        } else if ("RECORD_NEGOTIATION".equals(convId)) {
            // "req;target;seg;s;e;ok;notes"
            String[] p = content.split(";");
            report.getNegotiationEvents().add(new DeliveryReport.NegotiationEvent(
                    p[0], p[1], p[2], Integer.parseInt(p[3]), Integer.parseInt(p[4]),
                    Boolean.parseBoolean(p[5]), p[6]
            ));
        }
    }

    private synchronized void finalizeSimulation() {
        try {
            File dir = new File(outputDir);
            if (!dir.exists()) dir.mkdirs();

            String txtPath = outputDir + File.separator + "report.txt";
            String jsonPath = outputDir + File.separator + "schedule.json";

            ReportGenerator.generateTextReport(report, txtPath);
            JsonUtils.writeToFile(jsonPath, report);

            System.out.println("\n==========================================================================");
            System.out.printf("   МОДЕЛИРОВАНИЕ ЗАВЕРШЕНО! ОТЧЕТЫ СОХРАНЕНЫ:\n");
            System.out.printf("   -> Текстовый отчет: %s\n", new File(txtPath).getAbsolutePath());
            System.out.printf("   -> JSON расписание: %s\n", new File(jsonPath).getAbsolutePath());
            System.out.println("==========================================================================\n");

            // Завершение контейнера после сохранения отчетов
            new Thread(() -> {
                try {
                    Thread.sleep(2000);
                    System.out.println("[Станция: планирование] Завершение работы сервера JADE.");
                    System.exit(0);
                } catch (InterruptedException ignored) {}
            }).start();

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
