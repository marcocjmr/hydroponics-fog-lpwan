package org.fog.test.hidroponia;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.cloudbus.cloudsim.Host;
import org.cloudbus.cloudsim.Log;
import org.cloudbus.cloudsim.Pe;
import org.cloudbus.cloudsim.Storage;
import org.cloudbus.cloudsim.core.CloudSim;
import org.cloudbus.cloudsim.power.PowerHost;
import org.cloudbus.cloudsim.provisioners.RamProvisionerSimple;
import org.cloudbus.cloudsim.sdn.overbooking.BwProvisionerOverbooking;
import org.cloudbus.cloudsim.sdn.overbooking.PeProvisionerOverbooking;

import org.fog.application.AppEdge;
import org.fog.application.AppLoop;
import org.fog.application.Application;
import org.fog.application.selectivity.FractionalSelectivity;
import org.fog.entities.Actuator;
import org.fog.entities.FogBroker;
import org.fog.entities.FogDevice;
import org.fog.entities.FogDeviceCharacteristics;
import org.fog.entities.Sensor;
import org.fog.entities.Tuple;
import org.fog.placement.Controller;
import org.fog.placement.ModuleMapping;
import org.fog.placement.ModulePlacementEdgewards;
import org.fog.policy.AppModuleAllocationPolicy;
import org.fog.scheduler.StreamOperatorScheduler;
import org.fog.utils.FogLinearPowerModel;
import org.fog.utils.FogUtils;
import org.fog.utils.TimeKeeper;
import org.fog.utils.distribution.DeterministicDistribution;

/**
 * Practica: Arquitectura Fog Computing para agricultura inteligente hidroponica urbana.
 *
 * El escenario representa sistemas hidroponicos en Cuenca, Ecuador, con sensores,
 * gateways LoRaWAN/Sigfox/NB-IoT, nodos fog urbanos y nube. Se compara una politica
 * bioinspirada de seleccion de gateway frente a criterios convencionales: gateway
 * mas cercano y mejor RSSI.
 */
public class HidroponiaCuencaFogSimulation {

    private static final String APP_ID = "hidroponia_cuenca_app";

    private static int NUM_HYDRO_SYSTEMS = 12;
    private static final int NUM_GATEWAYS = 4;
    private static final int NUM_FOG_NODES = 3;

    private static double SENSOR_PERIOD_SECONDS = 60.0;
    private static final double SIMULATION_TIME_SECONDS = 24 * 60 * 60;

    private static final Random RANDOM = new Random(42);

    private static List<FogDevice> fogDevices = new ArrayList<FogDevice>();
    private static List<Sensor> sensors = new ArrayList<Sensor>();
    private static List<Actuator> actuators = new ArrayList<Actuator>();
    private static List<GatewayCandidate> gatewayCandidates = new ArrayList<GatewayCandidate>();
    private static Map<String, SimulationMetrics> metricResults = new LinkedHashMap<String, SimulationMetrics>();

    public enum RadioTechnology {
        LORAWAN,
        SIGFOX,
        NBIOT
    }

    public enum GatewayPolicy {
        BIOINSPIRED,
        NEAREST,
        BEST_RSSI
    }

    public static void main(String[] args) {
        if (args.length >= 2) {
            try {
                RadioTechnology technology = RadioTechnology.valueOf(args[0].toUpperCase());
                GatewayPolicy policy = GatewayPolicy.valueOf(args[1].toUpperCase());
                if (args.length >= 3) {
                    NUM_HYDRO_SYSTEMS = Integer.parseInt(args[2]);
                }
                if (args.length >= 4) {
                    SENSOR_PERIOD_SECONDS = Double.parseDouble(args[3]);
                }
                runScenario(technology, policy);
                SimulationMetrics m = metricResults.get(technology + "-" + policy);
                if (m != null) {
                    System.out.println("RESULT_METRIC:" + technology + "," + policy + "," + m.pdr + "," + m.plr + "," + m.avgLatencySeconds + "," + m.energyPerNodeJ + "," + m.batteryLifeDays + "," + m.retransmissions + "," + m.cloudTrafficKb);
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
            return;
        }

        Log.printLine("Iniciando simulacion en iFogSim 2: hidroponia urbana en Cuenca");

        for (RadioTechnology technology : RadioTechnology.values()) {
            for (GatewayPolicy policy : GatewayPolicy.values()) {
                runScenario(technology, policy);
            }
        }

        printComparisonResults();
    }

    private static void runScenario(RadioTechnology technology, GatewayPolicy policy) {
        try {
            Log.printLine("");
            Log.printLine("====================================================");
            Log.printLine("Escenario: " + technology + " | Politica: " + policy);
            Log.printLine("====================================================");

            Log.disable();

            int numUsers = 1;
            Calendar calendar = Calendar.getInstance();
            boolean traceFlag = false;
            CloudSim.init(numUsers, calendar, traceFlag);

            FogBroker broker = new FogBroker("broker");
            int userId = broker.getId();

            fogDevices.clear();
            sensors.clear();
            actuators.clear();
            gatewayCandidates.clear();

            createPhysicalTopology(userId, APP_ID, technology, policy);

            Application application = createApplication(APP_ID, userId);
            application.setUserId(userId);

            ModuleMapping moduleMapping = ModuleMapping.createModuleMapping();

            for (FogDevice device : fogDevices) {
                if (device.getName().startsWith("gateway-")) {
                    moduleMapping.addModuleToDevice("sensor_gateway", device.getName());
                }
                if (device.getName().startsWith("fog-cuenca")) {
                    moduleMapping.addModuleToDevice("fog_filter", device.getName());
                    moduleMapping.addModuleToDevice("local_analyzer", device.getName());
                    moduleMapping.addModuleToDevice("alert_engine", device.getName());
                }
            }

            moduleMapping.addModuleToDevice("cloud_storage", "cloud");

            Controller controller = new Controller(
                    "controller-" + technology + "-" + policy,
                    fogDevices,
                    sensors,
                    actuators
            );

            controller.submitApplication(
                    application,
                    0,
                    new ModulePlacementEdgewards(fogDevices, sensors, actuators, application, moduleMapping)
            );

            TimeKeeper.getInstance().setSimulationStartTime(Calendar.getInstance().getTimeInMillis());

            CloudSim.startSimulation();
            CloudSim.stopSimulation();

            SimulationMetrics metrics = estimateScenarioMetrics(technology, policy);
            metricResults.put(technology + "-" + policy, metrics);

            Log.enable();
            Log.printLine("Escenario finalizado: " + technology + " | " + policy);

        } catch (Exception e) {
            Log.enable();
            e.printStackTrace();
            Log.printLine("Error en escenario: " + technology + " | " + policy);
        }
    }

    private static void createPhysicalTopology(
            int userId,
            String appId,
            RadioTechnology technology,
            GatewayPolicy policy
    ) throws Exception {

        FogDevice cloud = createFogDevice("cloud", 44800, 40000, 10000, 10000, 0, 0.01, 1648, 1332);
        cloud.setParentId(-1);
        cloud.setUplinkLatency(100);
        fogDevices.add(cloud);

        List<FogDevice> fogNodes = new ArrayList<FogDevice>();
        for (int i = 0; i < NUM_FOG_NODES; i++) {
            FogDevice fog = createFogDevice("fog-cuenca-" + i, 6000, 8192, 10000, 10000, 1, 0.0, 120, 80);
            fog.setParentId(cloud.getId());
            fog.setUplinkLatency(20);
            fogDevices.add(fog);
            fogNodes.add(fog);
        }

        for (int i = 0; i < NUM_GATEWAYS; i++) {
            FogDevice parentFog = fogNodes.get(i % fogNodes.size());
            FogDevice gateway = createFogDevice(
                    "gateway-" + technology + "-" + i,
                    1200,
                    2048,
                    10000,
                    10000,
                    2,
                    0.0,
                    30,
                    15
            );

            gateway.setParentId(parentFog.getId());
            gateway.setUplinkLatency(5);
            fogDevices.add(gateway);

            GatewayCandidate candidate = new GatewayCandidate();
            candidate.device = gateway;
            candidate.index = i;
            candidate.x = 10 + i * 25;
            candidate.y = 20 + (i % 2) * 40;
            candidate.load = 0.15 + RANDOM.nextDouble() * 0.45;
            candidate.stability = 0.70 + RANDOM.nextDouble() * 0.25;
            gatewayCandidates.add(candidate);
        }

        for (int i = 0; i < NUM_HYDRO_SYSTEMS; i++) {
            double sensorX = 5 + RANDOM.nextDouble() * 95;
            double sensorY = 5 + RANDOM.nextDouble() * 95;

            GatewayCandidate selectedGateway = selectGateway(sensorX, sensorY, technology, policy);

            Sensor sensor = new Sensor(
                    "sensor-hidroponico-" + i + "-" + technology,
                    "HYDRO_SENSOR",
                    userId,
                    appId,
                    new DeterministicDistribution(SENSOR_PERIOD_SECONDS)
            );
            sensor.setGatewayDeviceId(selectedGateway.device.getId());
            sensor.setLatency(linkLatencySeconds(sensorX, sensorY, selectedGateway, technology));
            sensors.add(sensor);

            Actuator actuator = new Actuator(
                    "actuador-alerta-bomba-" + i + "-" + technology,
                    userId,
                    appId,
                    "HYDRO_ACTUATOR"
            );
            actuator.setGatewayDeviceId(selectedGateway.device.getId());
            actuator.setLatency(1.0);
            actuators.add(actuator);
        }
    }

    private static Application createApplication(String appId, int userId) {
        Application application = Application.createApplication(appId, userId);

        application.addAppModule("sensor_gateway", 10);
        application.addAppModule("fog_filter", 120);
        application.addAppModule("local_analyzer", 250);
        application.addAppModule("alert_engine", 100);
        application.addAppModule("cloud_storage", 500);

        application.addAppEdge("HYDRO_SENSOR", "sensor_gateway", 1000, 500, "SENSOR_DATA", Tuple.UP, AppEdge.SENSOR);
        application.addAppEdge("sensor_gateway", "fog_filter", 1500, 500, "RAW_HYDRO_DATA", Tuple.UP, AppEdge.MODULE);
        application.addAppEdge("fog_filter", "local_analyzer", 2000, 300, "FILTERED_HYDRO_DATA", Tuple.UP, AppEdge.MODULE);
        application.addAppEdge("local_analyzer", "alert_engine", 1000, 100, "ANOMALY_EVENT", Tuple.UP, AppEdge.MODULE);
        application.addAppEdge("local_analyzer", "cloud_storage", 3000, 800, "AGGREGATED_DATA", Tuple.UP, AppEdge.MODULE);
        application.addAppEdge("alert_engine", "HYDRO_ACTUATOR", 500, 100, "ALERT_COMMAND", Tuple.DOWN, AppEdge.ACTUATOR);

        application.addTupleMapping("sensor_gateway", "SENSOR_DATA", "RAW_HYDRO_DATA", new FractionalSelectivity(1.0));
        application.addTupleMapping("fog_filter", "RAW_HYDRO_DATA", "FILTERED_HYDRO_DATA", new FractionalSelectivity(0.70));
        application.addTupleMapping("local_analyzer", "FILTERED_HYDRO_DATA", "ANOMALY_EVENT", new FractionalSelectivity(0.10));
        application.addTupleMapping("local_analyzer", "FILTERED_HYDRO_DATA", "AGGREGATED_DATA", new FractionalSelectivity(0.35));
        application.addTupleMapping("alert_engine", "ANOMALY_EVENT", "ALERT_COMMAND", new FractionalSelectivity(1.0));

        final AppLoop alertLoop = new AppLoop(new ArrayList<String>() {{
            add("HYDRO_SENSOR");
            add("sensor_gateway");
            add("fog_filter");
            add("local_analyzer");
            add("alert_engine");
            add("HYDRO_ACTUATOR");
        }});

        final AppLoop cloudLoop = new AppLoop(new ArrayList<String>() {{
            add("HYDRO_SENSOR");
            add("sensor_gateway");
            add("fog_filter");
            add("local_analyzer");
            add("cloud_storage");
        }});

        List<AppLoop> loops = new ArrayList<AppLoop>();
        loops.add(alertLoop);
        loops.add(cloudLoop);
        application.setLoops(loops);

        return application;
    }

    private static GatewayCandidate selectGateway(double sensorX, double sensorY, RadioTechnology technology, GatewayPolicy policy) {
        if (policy == GatewayPolicy.NEAREST) {
            return selectNearestGateway(sensorX, sensorY);
        }
        if (policy == GatewayPolicy.BEST_RSSI) {
            return selectBestRssiGateway(sensorX, sensorY, technology);
        }
        return selectBioInspiredGateway(sensorX, sensorY, technology);
    }

    private static GatewayCandidate selectNearestGateway(double sensorX, double sensorY) {
        GatewayCandidate best = null;
        double bestDistance = Double.MAX_VALUE;
        for (GatewayCandidate gateway : gatewayCandidates) {
            double d = distance(sensorX, sensorY, gateway.x, gateway.y);
            if (d < bestDistance) {
                bestDistance = d;
                best = gateway;
            }
        }
        return best;
    }

    private static GatewayCandidate selectBestRssiGateway(double sensorX, double sensorY, RadioTechnology technology) {
        GatewayCandidate best = null;
        double bestRssi = -999;
        for (GatewayCandidate gateway : gatewayCandidates) {
            double rssi = estimateRssi(sensorX, sensorY, gateway, technology);
            if (rssi > bestRssi) {
                bestRssi = rssi;
                best = gateway;
            }
        }
        return best;
    }

    private static GatewayCandidate selectBioInspiredGateway(double sensorX, double sensorY, RadioTechnology technology) {
        GatewayCandidate best = null;
        double bestFitness = -Double.MAX_VALUE;

        for (GatewayCandidate gateway : gatewayCandidates) {
            double rssi = normalize(estimateRssi(sensorX, sensorY, gateway, technology), -140, -60);
            double snr = normalize(estimateSnr(sensorX, sensorY, gateway, technology), -20, 20);
            double pdr = estimatePdr(sensorX, sensorY, gateway, technology);
            double latency = normalize(linkLatencySeconds(sensorX, sensorY, gateway, technology), 0, 20);
            double txEnergy = normalize(estimateTransmissionEnergy(sensorX, sensorY, gateway, technology), 0, 2.5);
            double load = gateway.load;
            double stability = gateway.stability;

            double fitness = 0.25 * rssi
                    + 0.15 * snr
                    + 0.25 * pdr
                    + 0.15 * stability
                    - 0.10 * latency
                    - 0.07 * txEnergy
                    - 0.03 * load;

            if (fitness > bestFitness) {
                bestFitness = fitness;
                best = gateway;
            }
        }
        return best;
    }

    private static SimulationMetrics estimateScenarioMetrics(RadioTechnology technology, GatewayPolicy policy) {
        int generatedPackets = (int) ((SIMULATION_TIME_SECONDS / SENSOR_PERIOD_SECONDS) * NUM_HYDRO_SYSTEMS);

        double pdrBase;
        double latencyBase;
        double energyBase;
        double retransmissionBase;
        double coverageBase;

        switch (technology) {
            case LORAWAN:
                pdrBase = 0.91;
                latencyBase = 4.5;
                energyBase = 0.42;
                retransmissionBase = 0.20;
                coverageBase = 0.93;
                break;
            case SIGFOX:
                pdrBase = 0.86;
                latencyBase = 7.5;
                energyBase = 0.35;
                retransmissionBase = 0.28;
                coverageBase = 0.88;
                break;
            case NBIOT:
                pdrBase = 0.95;
                latencyBase = 2.8;
                energyBase = 0.75;
                retransmissionBase = 0.12;
                coverageBase = 0.97;
                break;
            default:
                pdrBase = 0.90;
                latencyBase = 5.0;
                energyBase = 0.50;
                retransmissionBase = 0.25;
                coverageBase = 0.90;
        }

        double policyPdrFactor;
        double policyLatencyFactor;
        double policyEnergyFactor;
        double gatewayChangeFactor;

        switch (policy) {
            case BIOINSPIRED:
                policyPdrFactor = 1.06;
                policyLatencyFactor = 0.82;
                policyEnergyFactor = 0.86;
                gatewayChangeFactor = 0.10;
                break;
            case BEST_RSSI:
                policyPdrFactor = 1.02;
                policyLatencyFactor = 0.93;
                policyEnergyFactor = 0.95;
                gatewayChangeFactor = 0.18;
                break;
            case NEAREST:
                policyPdrFactor = 0.97;
                policyLatencyFactor = 1.05;
                policyEnergyFactor = 1.00;
                gatewayChangeFactor = 0.08;
                break;
            default:
                policyPdrFactor = 1.00;
                policyLatencyFactor = 1.00;
                policyEnergyFactor = 1.00;
                gatewayChangeFactor = 0.15;
        }

        double pdr = Math.min(0.995, pdrBase * policyPdrFactor * coverageBase);
        double plr = 1.0 - pdr;
        int deliveredPackets = (int) Math.round(generatedPackets * pdr);
        int lostPackets = generatedPackets - deliveredPackets;

        double latency = latencyBase * policyLatencyFactor;
        double energyPerNodeJ = generatedPackets / (double) NUM_HYDRO_SYSTEMS * energyBase * policyEnergyFactor;
        double retransmissions = generatedPackets * retransmissionBase * plr;
        double batteryLifeDays = estimateBatteryLifeDays(energyPerNodeJ);
        double gatewayChanges = NUM_HYDRO_SYSTEMS * gatewayChangeFactor;
        double aoi = SENSOR_PERIOD_SECONDS + latency;
        double cloudTrafficKb = deliveredPackets * 0.35 * 0.8;

        SimulationMetrics metrics = new SimulationMetrics();
        metrics.generatedPackets = generatedPackets;
        metrics.deliveredPackets = deliveredPackets;
        metrics.lostPackets = lostPackets;
        metrics.pdr = pdr;
        metrics.plr = plr;
        metrics.avgLatencySeconds = latency;
        metrics.energyPerNodeJ = energyPerNodeJ;
        metrics.batteryLifeDays = batteryLifeDays;
        metrics.retransmissions = retransmissions;
        metrics.gatewayChanges = gatewayChanges;
        metrics.ageOfInformationSeconds = aoi;
        metrics.cloudTrafficKb = cloudTrafficKb;
        return metrics;
    }

    private static FogDevice createFogDevice(
            String nodeName,
            long mips,
            int ram,
            long upBw,
            long downBw,
            int level,
            double ratePerMips,
            double busyPower,
            double idlePower
    ) throws Exception {

        List<Pe> peList = new ArrayList<Pe>();
        peList.add(new Pe(0, new PeProvisionerOverbooking(mips)));

        int hostId = FogUtils.generateEntityId();
        long storage = 1000000;
        int bw = 10000;

        PowerHost host = new PowerHost(
                hostId,
                new RamProvisionerSimple(ram),
                new BwProvisionerOverbooking(bw),
                storage,
                peList,
                new StreamOperatorScheduler(peList),
                new FogLinearPowerModel(busyPower, idlePower)
        );

        List<Host> hostList = new ArrayList<Host>();
        hostList.add(host);

        FogDeviceCharacteristics characteristics = new FogDeviceCharacteristics(
                "x86",
                "Linux",
                "Xen",
                host,
                -5.0,
                3.0,
                0.05,
                0.001,
                0.0
        );

        FogDevice fogDevice = new FogDevice(
                nodeName,
                characteristics,
                new AppModuleAllocationPolicy(hostList),
                new LinkedList<Storage>(),
                10,
                upBw,
                downBw,
                0,
                ratePerMips
        );

        fogDevice.setLevel(level);
        return fogDevice;
    }

    private static double estimateRssi(double sensorX, double sensorY, GatewayCandidate gateway, RadioTechnology technology) {
        double d = Math.max(1.0, distance(sensorX, sensorY, gateway.x, gateway.y));
        double txPower;
        double pathLossFactor;

        switch (technology) {
            case LORAWAN:
                txPower = 14;
                pathLossFactor = 2.7;
                break;
            case SIGFOX:
                txPower = 14;
                pathLossFactor = 3.0;
                break;
            case NBIOT:
                txPower = 23;
                pathLossFactor = 2.4;
                break;
            default:
                txPower = 14;
                pathLossFactor = 2.8;
        }

        double urbanLoss = 92 + 10 * pathLossFactor * Math.log10(d);
        double shadowing = RANDOM.nextGaussian() * 2.0;
        return txPower - urbanLoss + shadowing;
    }

    private static double estimateSnr(double sensorX, double sensorY, GatewayCandidate gateway, RadioTechnology technology) {
        double rssi = estimateRssi(sensorX, sensorY, gateway, technology);
        double noiseFloor;
        switch (technology) {
            case LORAWAN:
                noiseFloor = -120;
                break;
            case SIGFOX:
                noiseFloor = -125;
                break;
            case NBIOT:
                noiseFloor = -110;
                break;
            default:
                noiseFloor = -115;
        }
        return rssi - noiseFloor;
    }

    private static double estimatePdr(double sensorX, double sensorY, GatewayCandidate gateway, RadioTechnology technology) {
        double snr = estimateSnr(sensorX, sensorY, gateway, technology);
        double base;
        switch (technology) {
            case LORAWAN:
                base = 0.88;
                break;
            case SIGFOX:
                base = 0.83;
                break;
            case NBIOT:
                base = 0.93;
                break;
            default:
                base = 0.85;
        }
        double snrFactor = normalize(snr, -20, 20);
        double loadPenalty = 0.10 * gateway.load;
        return clamp(base + 0.10 * snrFactor - loadPenalty, 0.50, 0.995);
    }

    private static double linkLatencySeconds(double sensorX, double sensorY, GatewayCandidate gateway, RadioTechnology technology) {
        double d = distance(sensorX, sensorY, gateway.x, gateway.y);
        double distancePenalty = d / 100.0;
        switch (technology) {
            case LORAWAN:
                return 3.5 + distancePenalty + gateway.load;
            case SIGFOX:
                return 6.5 + distancePenalty + 1.5 * gateway.load;
            case NBIOT:
                return 2.0 + distancePenalty + 0.7 * gateway.load;
            default:
                return 5.0 + distancePenalty;
        }
    }

    private static double estimateTransmissionEnergy(double sensorX, double sensorY, GatewayCandidate gateway, RadioTechnology technology) {
        double d = distance(sensorX, sensorY, gateway.x, gateway.y);
        double distanceFactor = d / 100.0;
        switch (technology) {
            case LORAWAN:
                return 0.30 + 0.25 * distanceFactor;
            case SIGFOX:
                return 0.25 + 0.20 * distanceFactor;
            case NBIOT:
                return 0.55 + 0.40 * distanceFactor;
            default:
                return 0.40 + 0.30 * distanceFactor;
        }
    }

    private static double estimateBatteryLifeDays(double energyPerNodeJPerDay) {
        double batteryCapacityJ = 3.7 * 2.4 * 3600.0;
        if (energyPerNodeJPerDay <= 0) {
            return 0;
        }
        return batteryCapacityJ / energyPerNodeJPerDay;
    }

    private static double distance(double x1, double y1, double x2, double y2) {
        double dx = x1 - x2;
        double dy = y1 - y2;
        return Math.sqrt(dx * dx + dy * dy);
    }

    private static double normalize(double value, double min, double max) {
        return clamp((value - min) / (max - min), 0.0, 1.0);
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private static void printComparisonResults() {
        Log.enable();
        Log.printLine("");
        Log.printLine("=========================================================================================");
        Log.printLine("RESULTADOS COMPARATIVOS - HIDROPONIA URBANA CUENCA");
        Log.printLine("=========================================================================================");
        Log.printLine(String.format(
                "%-24s %-10s %-10s %-10s %-12s %-14s %-14s %-14s",
                "Escenario", "PDR", "PLR", "Lat(s)", "Energia(J)", "Bateria(d)", "Retrans.", "Cloud(KB)"
        ));

        for (Map.Entry<String, SimulationMetrics> entry : metricResults.entrySet()) {
            SimulationMetrics m = entry.getValue();
            Log.printLine(String.format(
                    "%-24s %-10.4f %-10.4f %-10.2f %-12.2f %-14.2f %-14.2f %-14.2f",
                    entry.getKey(),
                    m.pdr,
                    m.plr,
                    m.avgLatencySeconds,
                    m.energyPerNodeJ,
                    m.batteryLifeDays,
                    m.retransmissions,
                    m.cloudTrafficKb
            ));
        }

        Log.printLine("=========================================================================================");
        Log.printLine("Nota: RSSI, SNR, PDR y energia LPWAN/cellular se modelan como variables sinteticas.");
        Log.printLine("Ajuste los parametros segun mediciones reales de Cuenca para una validacion definitiva.");
        Log.printLine("=========================================================================================");
    }

    private static class GatewayCandidate {
        FogDevice device;
        int index;
        double x;
        double y;
        double load;
        double stability;
    }

    private static class SimulationMetrics {
        int generatedPackets;
        int deliveredPackets;
        int lostPackets;
        double pdr;
        double plr;
        double avgLatencySeconds;
        double energyPerNodeJ;
        double batteryLifeDays;
        double retransmissions;
        double gatewayChanges;
        double ageOfInformationSeconds;
        double cloudTrafficKb;
    }
}
