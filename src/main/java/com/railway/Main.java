package com.railway;

import com.railway.agents.*;
import com.railway.model.*;
import com.railway.util.JsonUtils;
import jade.core.Profile;
import jade.core.ProfileImpl;
import jade.core.Runtime;
import jade.wrapper.AgentController;
import jade.wrapper.ContainerController;

import java.io.File;

public class Main {
    private static int clientIndex=0, clientCount=1;
    public static void main(String[] args) {
        String mode = "all"; // "all", "server", "client"
        String configFile = "input/config.json";
        String outputDir = "output";
        String serverHost = System.getenv("SERVER_HOST") != null ? System.getenv("SERVER_HOST") : "localhost";
        int port = System.getenv("JADE_PORT") != null ? Integer.parseInt(System.getenv("JADE_PORT")) : 1099;
        boolean enableGui = false;

        // Разбор аргументов командной строки
        for (int i = 0; i < args.length; i++) {
            if ("--client-index".equals(args[i]) && i+1<args.length) { clientIndex=Integer.parseInt(args[++i]);
            } else if ("--client-count".equals(args[i]) && i+1<args.length) { clientCount=Integer.parseInt(args[++i]);
            } else if ("--mode".equalsIgnoreCase(args[i]) && i + 1 < args.length) {
                mode = args[++i];
            } else if ("--config".equalsIgnoreCase(args[i]) && i + 1 < args.length) {
                configFile = args[++i];
            } else if ("--output".equalsIgnoreCase(args[i]) && i + 1 < args.length) {
                outputDir = args[++i];
            } else if ("--server-host".equalsIgnoreCase(args[i]) && i + 1 < args.length) {
                serverHost = args[++i];
            } else if ("--port".equalsIgnoreCase(args[i]) && i + 1 < args.length) {
                port = Integer.parseInt(args[++i]);
            } else if ("--gui".equalsIgnoreCase(args[i])) {
                enableGui = true;
            }
        }

        System.out.println("==========================================================================");
        System.out.println("   МУЛЬТИАГЕНТНАЯ СИСТЕМА ЖЕЛЕЗНОДОРОЖНЫХ ПЕРЕВОЗОК (JADE MAS)           ");
        System.out.println("==========================================================================");
        System.out.printf("Режим работы: %s\n", mode.toUpperCase());
        System.out.printf("Конфигурационный файл: %s\n", configFile);
        System.out.printf("Хост сервера: %s, Порт: %d\n", serverHost, port);
        System.out.println("--------------------------------------------------------------------------");

        // Загрузка конфигурации из файла
        SimulationConfig config;
        try {
            config = JsonUtils.readFromFile(configFile, SimulationConfig.class);
            com.railway.util.Validate.check(config);
            System.out.printf("Конфигурация успешно загружена: сценарий \"%s\"\n", config.getScenarioName());
            System.out.printf("Станций: %d, Перегонов: %d, Поездов: %d, Заявок на грузы: %d\n\n",
                    config.getStations().size(), config.getSegments().size(),
                    config.getTrains().size(), config.getCargos().size());
        } catch (Exception e) {
            System.err.println("ОШИБКА загрузки конфигурационного файла: " + e.getMessage());
            e.printStackTrace();
            return;
        }

        Runtime rt = Runtime.instance();

        try {
            if ("all".equalsIgnoreCase(mode) || "server".equalsIgnoreCase(mode)) {
                // ЗАПУСК СЕРВЕРА (Main-Container)
                System.out.println("[СИСТЕМА] Запуск Main-Container (Серверная платформа JADE)...");
                Profile profile = new ProfileImpl();
                profile.setParameter(Profile.MAIN_PORT, String.valueOf(port));
                profile.setParameter(Profile.GUI, String.valueOf(enableGui));

                // Настройка JICP и RMI для работы между разными физическими машинами и в Docker
                String hostIp = System.getenv("HOST_IP");
                if (hostIp != null && !hostIp.isEmpty() && !"0.0.0.0".equals(hostIp) && !"localhost".equalsIgnoreCase(hostIp)) {
                    profile.setParameter("jade_imtp_leap_JICP_JICPServer_unchecklocalhost", "true");
                    profile.setParameter(Profile.LOCAL_HOST, hostIp);
                    System.setProperty("java.rmi.server.hostname", hostIp);
                }

                ContainerController mainContainer = rt.createMainContainer(profile);
                if (mainContainer == null) {
                    System.err.println("[ОШИБКА] Не удалось инициализировать Main Container JADE. Проверьте сетевые настройки.");
                    return;
                }

                // 1. Создание агентов станций
                for (StationConfig sc : config.getStations()) {
                    AgentController stationCtrl = mainContainer.createNewAgent(
                            sc.getName(), StationAgent.class.getName(),
                            new Object[]{sc.getName(), sc.getTracksCount(), sc.getLoadingTime(), sc.getUnloadingTime(), config, sc==config.getStations().get(0)?outputDir:null}
                    );
                    stationCtrl.start();
                }

                // 2. Создание агентов перегонов
                for (SegmentConfig seg : config.getSegments()) {
                    AgentController segCtrl = mainContainer.createNewAgent(
                            seg.getId(), TrackSegmentAgent.class.getName(),
                            new Object[]{seg.getId(), seg.getStationA(), seg.getStationB(),
                                    seg.getSafeInterval(), seg.isDoubleTrack()}
                    );
                    segCtrl.start();
                }

                // 3. Создание агентов поездов
                for (TrainConfig tc : config.getTrains()) {
                    AgentController trainCtrl = mainContainer.createNewAgent(
                            tc.getId(), TrainAgent.class.getName(), new Object[]{tc, config}
                    );
                    trainCtrl.start();
                }

                System.out.println("[СИСТЕМА] Серверные агенты (Станции, Перегоны, Поезда) успешно созданы и запущены в коде программы!\n");
            }

            if ("all".equalsIgnoreCase(mode)) {
                // Если режим ALL (одно устройство) - создаем клиентов в том же приложении
                Thread.sleep(1500); // Даем серверам зарегистрироваться в DF
                Profile localClientProfile = new ProfileImpl(false);
                localClientProfile.setParameter(Profile.MAIN_HOST, serverHost);
                localClientProfile.setParameter(Profile.MAIN_PORT, String.valueOf(port));
                ContainerController localContainer = rt.createAgentContainer(localClientProfile);
                if (localContainer != null) {
                    launchClientCargoAgents(localContainer, config);
                }
            } else if ("client".equalsIgnoreCase(mode)) {
                // ЗАПУСК КЛИЕНТА (Remote Container на 2-й машине или в Docker-клиенте)
                System.out.printf("[СИСТЕМА] Подключение Клиентского контейнера к серверу %s:%d...\n", serverHost, port);
                Profile clientProfile = new ProfileImpl(false);
                String clientIp=System.getenv("HOST_IP");
                if(clientIp!=null&&!clientIp.isEmpty()){clientProfile.setParameter(Profile.LOCAL_HOST,clientIp);System.setProperty("java.rmi.server.hostname",clientIp);}
                clientProfile.setParameter(Profile.MAIN_HOST, serverHost);
                clientProfile.setParameter(Profile.MAIN_PORT, String.valueOf(port));
                clientProfile.setParameter(Profile.CONTAINER_NAME, "Client-Cargo-Container");

                ContainerController clientContainer = null;
                int maxRetries = 15;
                for (int attempt = 1; attempt <= maxRetries; attempt++) {
                    try {
                        System.out.printf("[СИСТЕМА] Попытка %d/%d подключения к серверу JADE на %s:%d...\n", attempt, maxRetries, serverHost, port);
                        clientContainer = rt.createAgentContainer(clientProfile);
                        if (clientContainer != null) {
                            break;
                        }
                    } catch (Throwable t) {
                        System.out.printf("[СИСТЕМА] Сервер еще инициализируется: %s. Ожидание 2 сек...\n", t.getMessage());
                    }
                    Thread.sleep(2000);
                }

                if (clientContainer == null) {
                    System.err.println("\n==========================================================================");
                    System.err.printf("[ОШИБКА] Не удалось подключиться к серверу JADE на %s:%d!\n", serverHost, port);
                    System.err.println("Проверьте:");
                    System.err.println("1. Запущен ли сервер на первой машине (run_server_machine1.bat)?");
                    System.err.println("2. Правильно ли указан реальный IP первой машины (например 192.168.1.45, а не localhost)?");
                    System.err.println("3. Подключены ли обе машины к одной сети (Wi-Fi) и разрешен ли порт 1099 в Брандмауэре Windows?");
                    System.err.println("==========================================================================\n");
                    return;
                }
                System.out.println("[СИСТЕМА] Клиентский контейнер успешно подключен к удаленному серверу JADE!");

                launchClientCargoAgents(clientContainer, config);
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static void launchClientCargoAgents(ContainerController container, SimulationConfig config) {
        try {
            System.out.println("[КЛИЕНТ] Программное создание агентов грузов (CargoAgents)...");
            if(clientCount<1 || clientIndex<0 || clientIndex>=clientCount) throw new IllegalArgumentException("Invalid client partition");
            int index=0;
            for (CargoConfig cc : config.getCargos()) {
                if(index++ % clientCount != clientIndex) continue;
                AgentController cargoCtrl = container.createNewAgent(
                        cc.getId(), CargoAgent.class.getName(), new Object[]{cc, config.getStations().get(0).getName()}
                );
                cargoCtrl.start();
                Thread.sleep(500); // Интервал подачи заявок
            }
            System.out.println("[КЛИЕНТ] Все агенты грузов созданы и начали взаимодействие с поездами напрямую!");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
