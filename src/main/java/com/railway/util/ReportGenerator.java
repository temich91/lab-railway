package com.railway.util;

import com.railway.model.DeliveryReport;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.text.SimpleDateFormat;
import java.util.Date;

public class ReportGenerator {

    public static void generateTextReport(DeliveryReport report, String filePath) throws IOException {
        try (PrintWriter out = new PrintWriter(new java.io.OutputStreamWriter(new java.io.FileOutputStream(filePath), java.nio.charset.StandardCharsets.UTF_8))) {
            out.println("=========================================================================================================");
            out.println("                       ОТЧЕТ О РАБОТЕ МУЛЬТИАГЕНТНОЙ СИСТЕМЫ Ж/Д ПЕРЕВОЗОК                               ");
            out.println("=========================================================================================================");
            out.printf("Сценарий: %s\n", report.getScenarioName());
            out.printf("Дата генерации: %s\n", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date(report.getExecutionTimestamp())));
            out.println("---------------------------------------------------------------------------------------------------------");

            out.println("\n1. ИТОГИ ДОСТАВКИ ГРУЗОВ:");
            out.println("+-------------------+-----------+--------+-------------------+---------+--------+--------+----------+--------+");
            out.println("| ID Груза          | Тип       | Вес (т)| Маршрут           | Поезд   | Отпр.  | Приб.  | Дедлайн  | Статус |");
            out.println("+-------------------+-----------+--------+-------------------+---------+--------+--------+----------+--------+");
            for (DeliveryReport.CargoResult cr : report.getCargoResults()) {
                String route = cr.from + " -> " + cr.to;
                String train = cr.trainId != null ? cr.trainId : "-";
                String depart = cr.departTime >= 0 ? cr.departTime + " мин" : "-";
                String arrival = cr.arrivalTime >= 0 ? cr.arrivalTime + " мин" : "-";
                String deadline = cr.deadline + " мин";
                String status = cr.status;
                if ("DELIVERED".equals(status)) {
                    status = cr.onTime ? "ДОСТАВЛЕН [В СРОК]" : "ДОСТАВЛЕН [ОПОЗДАНИЕ]";
                }
                out.printf("| %-17s | %-9s | %6.1f | %-17s | %-7s | %-6s | %-6s | %-8s | %-6s |\n",
                        cr.cargoId, cr.type, cr.weight, route, train, depart, arrival, deadline, status);
            }
            out.println("+-------------------+-----------+--------+-------------------+---------+--------+--------+----------+--------+");

            out.println("\nДОСТУПНОСТЬ ПОЕЗДОВ ПО ЗАЯВКАМ");
            for (DeliveryReport.TrainOffer offer : report.trainOffers) out.println(offer.describe());
            out.printf("Суммарные затраты: %.2f усл. ед.%n", report.getCargoResults().stream().mapToDouble(c -> c.cost).sum());
            out.println("\n2. ГРАФИК ДВИЖЕНИЯ ПОЕЗДОВ (РАСПИСАНИЕ СОСТАВОВ):");
            out.println("+---------+-------------------+---------------+---------------+-----------------------------------------+");
            out.println("| Поезд   | Маршрут рейса     | Время отпр.   | Время приб.   | Перевезенные грузы                      |");
            out.println("+---------+-------------------+---------------+---------------+-----------------------------------------+");
            for (DeliveryReport.TrainLeg leg : report.getTrainLegs()) {
                String route = leg.from + " -> " + leg.to;
                String cargos = String.join(", ", leg.cargos);
                if (cargos.isEmpty()) cargos = "(порожний состав)";
                out.printf("| %-7s | %-17s | %-13s | %-13s | %-39s |\n",
                        leg.trainId, route, leg.departTime + " мин", leg.arrivalTime + " мин", cargos);
            }
            out.println("+---------+-------------------+---------------+---------------+-----------------------------------------+");

            out.println("\nКОНФЛИКТЫ ПРИ БРОНИРОВАНИИ ПЕРЕГОНОВ");
            if (report.conflictEvents.isEmpty()) out.println("Конфликтов между поездами не было.");
            for (DeliveryReport.ConflictEvent e : report.conflictEvents) {
                out.printf("%s, %s: %s запросил %d–%d мин. Бронь %s: %s мин. Ближайший свободный вход: %d мин.%n",
                        e.segmentId, e.cargoId, e.requestingTrain, e.requestedStart, e.requestedEnd,
                        e.blockingTrain, e.occupiedSlot, e.nextFree);
            }
            out.println("\n3. ПЕРЕГОВОРЫ ПОЕЗДОВ (МЕХАНИЗМ РАЗРЕШЕНИЯ КОНФЛИКТОВ И УСТУПКИ СЛОТОВ):");
            if (report.getNegotiationEvents().isEmpty()) {
                out.println("Перенос подтверждённых рейсов не выполнялся; свободные интервалы подбирались при бронировании.");
            } else {
                out.println("+-------------------+-------------------+-------------------+-------------+--------------+------------------------------------+");
                out.println("| Инициатор запроса | Запрашиваемый     | Перегон           | Слот (мин)  | Уступил?     | Примечания                         |");
                out.println("+-------------------+-------------------+-------------------+-------------+--------------+------------------------------------+");
                for (DeliveryReport.NegotiationEvent ne : report.getNegotiationEvents()) {
                    String slotStr = ne.slotEnter + " -> " + ne.slotExit;
                    String result = ne.conceded ? "ДА (Уступил)" : "НЕТ (Отказ)";
                    out.printf("| %-17s | %-17s | %-17s | %-11s | %-12s | %-34s |\n",
                            ne.requestingTrain, ne.targetTrain, ne.segmentId, slotStr, result, ne.notes);
                }
                out.println("+-------------------+-------------------+-------------------+-------------+--------------+------------------------------------+");
            }

            out.println("\n4. НЕШТАТНЫЕ СИТУАЦИИ И АВАРИЙНЫЕ СОБЫТИЯ (БОНУСНЫЙ БЛОК):");
            if (report.getIncidentEvents().isEmpty()) {
                out.println("Сценарий выполнен в штатном режиме без сбоев инфраструктуры.");
            } else {
                for (DeliveryReport.IncidentEvent ie : report.getIncidentEvents()) {
                    out.printf("[СОБЫТИЕ] Время: %d мин | Тип: %s | Объект: %s | Длительность: %d мин\n",
                            ie.triggerTime, ie.type, ie.target, ie.duration);
                    out.printf("          Описание: %s\n", ie.description);
                    out.printf("          Решение МАС: %s\n\n", ie.resolution);
                }
            }

            out.println("=========================================================================================================");
            out.println("Отчет сгенерирован автоматически программными агентами платформы JADE.");
        }
    }
}
