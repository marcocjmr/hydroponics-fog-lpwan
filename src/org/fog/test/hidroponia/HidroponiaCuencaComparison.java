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

public class HidroponiaCuencaComparison {

    private static final String APP_ID = "hidroponia_cuenca_app";

    private static int NUM_HYDRO_SYSTEMS = 30; // 30 systems for load-balancing evaluation
    private static final int NUM_GATEWAYS = 4;
    private static final int NUM_FOG_NODES = 3;

    private static double SENSOR_PERIOD_SECONDS = 10.0; // 10s sensor period to create high traffic/MIPS demand
    private static final double SIMULATION_TIME_SECONDS = 24 * 60 * 60; // 24 hours

    private static final Random RANDOM = new Random(42);

    private static List<FogDevice> fogDevices = new ArrayList<FogDevice>();
    private static List<Sensor> sensors = new ArrayList<Sensor>();
    private static List<Actuator> actuators = new ArrayList<Actuator>();
    private static List<GatewayCandidate> gatewayCandidates = new ArrayList<GatewayCandidate>();
    private static Map<String, SimulationMetrics> metricResults = new LinkedHashMap<String, SimulationMetrics>();

    private static int[] currentRunAssignment;
    private static double[] currentRunSensorX;
    private static double[] currentRunSensorY;

    public enum RadioTechnology {
        LORAWAN,
        SIGFOX,
        NBIOT
    }

    public enum GatewayPolicy {
        BIOINSPIRED,
        ANT_COLONY,
        PARTICLE_SWARM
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
                boolean hasFailure = false;
                if (args.length >= 5) {
                    hasFailure = Boolean.parseBoolean(args[4]);
                }
                runScenario(technology, policy, hasFailure);
                String key = technology + "-" + policy + (hasFailure ? "-CON_FALLA" : "-NORMAL");
                SimulationMetrics m = metricResults.get(key);
                if (m != null) {
                    System.out.println("RESULT_METRIC:" + technology + "," + policy + "," + hasFailure + "," + m.pdr + "," + m.plr + "," + m.avgLatencySeconds + "," + m.simulatedLatencySeconds + "," + m.energyPerNodeJ + "," + m.batteryLifeDays + "," + m.retransmissions + "," + m.cloudTrafficKb + "," + m.ageOfInformationSeconds + "," + m.costElectricityUSD + "," + m.costDataUSD + "," + m.totalCostUSD);
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
            return;
        }

        Log.printLine("Iniciando simulacion comparativa: Normal vs Con Falla de Gateway");

        for (RadioTechnology technology : RadioTechnology.values()) {
            for (GatewayPolicy policy : GatewayPolicy.values()) {
                // Escenario Normal (sin falla)
                runScenario(technology, policy, false);
                // Escenario con Falla de Gateway 1
                runScenario(technology, policy, true);
            }
        }

        printComparisonResults();
    }

    private static void runScenario(RadioTechnology technology, GatewayPolicy policy, boolean gatewayFailureActive) {
        try {
            Log.printLine("");
            Log.printLine("====================================================");
            Log.printLine("Escenario: " + technology + " | Politica: " + policy + " | Falla: " + (gatewayFailureActive ? "SI" : "NO"));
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

            createPhysicalTopology(userId, APP_ID, technology, policy, gatewayFailureActive);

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

            double simulatedLatencySeconds = 0.0;
            Double avgCpu = TimeKeeper.getInstance().getTupleTypeToAverageCpuTime().get("HYDRO_SENSOR");
            if (avgCpu != null) {
                simulatedLatencySeconds = avgCpu;
            }
            double totalEnergyJ = 0.0;
            for (FogDevice device : fogDevices) {
                totalEnergyJ += device.getEnergyConsumption();
            }

            SimulationMetrics metrics = estimateScenarioMetrics(
                    technology,
                    policy,
                    currentRunAssignment,
                    currentRunSensorX,
                    currentRunSensorY,
                    simulatedLatencySeconds,
                    totalEnergyJ
            );
            String key = technology + "-" + policy + (gatewayFailureActive ? "-CON_FALLA" : "-NORMAL");
            metricResults.put(key, metrics);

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
            GatewayPolicy policy,
            boolean gatewayFailureActive
    ) throws Exception {

        FogDevice cloud = createFogDevice("cloud", 44800, 40000, 10000, 10000, 0, 0.01, 1648, 1332);
        cloud.setParentId(-1);
        cloud.setUplinkLatency(100);
        fogDevices.add(cloud);

        List<FogDevice> fogNodes = new ArrayList<FogDevice>();
        for (int i = 0; i < NUM_FOG_NODES; i++) {
            FogDevice fog = createFogDevice(
                    "fog-cuenca-" + i,
                    (long) SimulationConfig.FOG_CENTRO_MIPS,
                    SimulationConfig.FOG_CENTRO_RAM,
                    SimulationConfig.FOG_CENTRO_UP_BW,
                    SimulationConfig.FOG_CENTRO_DOWN_BW,
                    1,
                    0.0,
                    SimulationConfig.FOG_CENTRO_BUSY_POWER,
                    SimulationConfig.FOG_CENTRO_IDLE_POWER
            );
            fog.setParentId(cloud.getId());
            fog.setUplinkLatency(SimulationConfig.FOG_CENTRO_UPLINK_LATENCY);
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
            // Place gateways deterministically
            candidate.x = 20 + i * 20;
            candidate.y = 30 + (i % 2) * 35;
            candidate.load = 0.20 + (i * 0.15); // Deterministic load to avoid random noise in comparisons
            candidate.stability = 0.90 - (i * 0.05); // Deterministic stability
            gatewayCandidates.add(candidate);
        }

        // 1. Generate coordinates for all sensors deterministically
        double[] sensorX = new double[NUM_HYDRO_SYSTEMS];
        double[] sensorY = new double[NUM_HYDRO_SYSTEMS];
        Random coordRand = new Random(42); // Same coordinates for every run
        for (int i = 0; i < NUM_HYDRO_SYSTEMS; i++) {
            sensorX[i] = 5 + coordRand.nextDouble() * 90;
            sensorY[i] = 5 + coordRand.nextDouble() * 90;
        }

        // 2. Select gateways based on policy
        int[] assignments = new int[NUM_HYDRO_SYSTEMS];
        if (policy == GatewayPolicy.ANT_COLONY) {
            AntColonyOptimizer aco = new AntColonyOptimizer(NUM_HYDRO_SYSTEMS, NUM_GATEWAYS, sensorX, sensorY, technology, gatewayFailureActive);
            assignments = aco.optimize();
        } else if (policy == GatewayPolicy.PARTICLE_SWARM) {
            ParticleSwarmOptimizer pso = new ParticleSwarmOptimizer(NUM_HYDRO_SYSTEMS, NUM_GATEWAYS, sensorX, sensorY, technology, gatewayFailureActive);
            assignments = pso.optimize();
        } else {
            // Bioinspired (greedy multi-criteria)
            for (int i = 0; i < NUM_HYDRO_SYSTEMS; i++) {
                GatewayCandidate selected = selectBioInspiredGateway(sensorX[i], sensorY[i], technology, gatewayFailureActive);
                assignments[i] = selected.index;
            }
        }
        // Print assignments and loads for analysis
        System.out.println("Debug Assignments for " + policy + " (" + technology + ") - Falla: " + (gatewayFailureActive ? "SI" : "NO"));
        int[] counts = new int[NUM_GATEWAYS];
        for (int i = 0; i < NUM_HYDRO_SYSTEMS; i++) {
            counts[assignments[i]]++;
        }
        for (int i = 0; i < NUM_GATEWAYS; i++) {
            System.out.println("  Gateway " + i + " has " + counts[i] + " sensors");
        }
        double[] loads = new double[NUM_FOG_NODES];
        for (int i = 0; i < NUM_HYDRO_SYSTEMS; i++) {
            int gwIdx = assignments[i];
            double mipsDemand = (1.0 / SENSOR_PERIOD_SECONDS) * 1000.0;
            loads[gwIdx % NUM_FOG_NODES] += mipsDemand;
        }
        for (int f = 0; f < NUM_FOG_NODES; f++) {
            System.out.println("  Fog Node " + f + " CPU Load MIPS: " + loads[f] + " / " + SimulationConfig.FOG_CENTRO_MIPS + (loads[f] > SimulationConfig.FOG_CENTRO_MIPS ? " (SATURATED)" : ""));
        }

        // 3. Assign nodes and build topologies
        for (int i = 0; i < NUM_HYDRO_SYSTEMS; i++) {
            int gwIdx = assignments[i];
            GatewayCandidate selectedGateway = gatewayCandidates.get(gwIdx);

            Sensor sensor = new Sensor(
                    "sensor-hidroponico-" + i + "-" + technology,
                    "HYDRO_SENSOR",
                    userId,
                    appId,
                    new DeterministicDistribution(SENSOR_PERIOD_SECONDS)
            );
            sensor.setGatewayDeviceId(selectedGateway.device.getId());
            sensor.setLatency(linkLatencySeconds(sensorX[i], sensorY[i], selectedGateway, technology));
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

        currentRunAssignment = assignments;
        currentRunSensorX = sensorX;
        currentRunSensorY = sensorY;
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

    private static GatewayCandidate selectBioInspiredGateway(double sensorX, double sensorY, RadioTechnology technology, boolean gatewayFailureActive) {
        GatewayCandidate best = null;
        double bestFitness = -Double.MAX_VALUE;

        for (GatewayCandidate gateway : gatewayCandidates) {
            // Disconnect/skip Gateway 1 in failure scenario
            if (gatewayFailureActive && gateway.index == 1) {
                continue;
            }

            double rssi = normalize(estimateRssi(sensorX, sensorY, gateway, technology), -140, -60);
            double snr = normalize(estimateSnr(sensorX, sensorY, gateway, technology), -20, 20);
            double pdr = estimatePdr(sensorX, sensorY, gateway, technology);
            double latency = normalize(linkLatencySeconds(sensorX, sensorY, gateway, technology), 0, 20);
            double txEnergy = normalize(estimateTransmissionEnergy(sensorX, sensorY, gateway, technology), 0, 2.5);
            double load = gateway.load;
            double stability = gateway.stability;

            // Greedy multi-criteria fitness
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

    private static SimulationMetrics estimateScenarioMetrics(
            RadioTechnology technology,
            GatewayPolicy policy,
            int[] assignment,
            double[] sensorX,
            double[] sensorY,
            double simulatedLatencySeconds,
            double totalTopologyEnergyJ
    ) {
        int generatedPackets = (int) ((SIMULATION_TIME_SECONDS / SENSOR_PERIOD_SECONDS) * NUM_HYDRO_SYSTEMS);

        double totalPdr = 0.0;
        double totalLatency = 0.0;
        double totalEnergy = 0.0;

        // Calculate CPU loads on the 3 Fog Nodes to check for saturation
        double[] fogLoadMips = new double[NUM_FOG_NODES];
        for (int i = 0; i < NUM_HYDRO_SYSTEMS; i++) {
            int gwIdx = assignment[i];
            double tupleRate = 1.0 / SENSOR_PERIOD_SECONDS;
            double mipsDemand = tupleRate * 1000.0; // 1000 MIPS per sensor tuple
            int fogIdx = gwIdx % NUM_FOG_NODES;
            fogLoadMips[fogIdx] += mipsDemand;
        }

        boolean[] isFogSaturated = new boolean[NUM_FOG_NODES];
        for (int f = 0; f < NUM_FOG_NODES; f++) {
            if (fogLoadMips[f] > SimulationConfig.FOG_CENTRO_MIPS) {
                isFogSaturated[f] = true;
            }
        }

        // Aggregate physical characteristics for all sensors
        for (int i = 0; i < NUM_HYDRO_SYSTEMS; i++) {
            int gwIdx = assignment[i];
            GatewayCandidate gateway = gatewayCandidates.get(gwIdx);
            double x = sensorX[i];
            double y = sensorY[i];

            double pdr = estimatePdr(x, y, gateway, technology);
            double lat = linkLatencySeconds(x, y, gateway, technology);
            double eng = estimateTransmissionEnergy(x, y, gateway, technology);

            // Add WAN latency penalty if parent Fog node is saturated
            int fogIdx = gwIdx % NUM_FOG_NODES;
            if (isFogSaturated[fogIdx]) {
                lat += 0.20; // 200 ms latency penalty
            }

            totalPdr += pdr;
            totalLatency += lat;
            totalEnergy += eng;
        }

        double pdr = totalPdr / NUM_HYDRO_SYSTEMS;
        double plr = 1.0 - pdr;
        int deliveredPackets = (int) Math.round(generatedPackets * pdr);
        int lostPackets = generatedPackets - deliveredPackets;

        double latency = totalLatency / NUM_HYDRO_SYSTEMS;
        double avgEnergyCoefficient = totalEnergy / NUM_HYDRO_SYSTEMS;
        
        // Base radio energy factors per transmission
        double baseRadioEnergy;
        switch (technology) {
            case LORAWAN: baseRadioEnergy = 0.42; break;
            case SIGFOX:  baseRadioEnergy = 0.35; break;
            case NBIOT:   baseRadioEnergy = 0.75; break;
            default:      baseRadioEnergy = 0.50;
        }
        
        // Calculate energy in Joules (energy coeff * base radio factor * total tuples sent per node)
        double energyPerNodeJ = (generatedPackets / (double) NUM_HYDRO_SYSTEMS) * baseRadioEnergy * avgEnergyCoefficient;
        
        // Retransmissions
        double retransmissionBase;
        switch (technology) {
            case LORAWAN: retransmissionBase = 0.20; break;
            case SIGFOX:  retransmissionBase = 0.28; break;
            case NBIOT:   retransmissionBase = 0.12; break;
            default:      retransmissionBase = 0.25;
        }
        double retransmissions = generatedPackets * retransmissionBase * plr;
        
        double batteryLifeDays = estimateBatteryLifeDays(energyPerNodeJ);
        double aoi = SENSOR_PERIOD_SECONDS + simulatedLatencySeconds;
        double cloudTrafficKb = deliveredPackets * 0.35 * 0.8;

        // Cost calculations
        double costElectricityUSD = (totalTopologyEnergyJ / 3600000.0) * 0.10;
        double costDataUSD = 0.0;
        switch (technology) {
            case LORAWAN:
                costDataUSD = 0.0;
                break;
            case SIGFOX:
                costDataUSD = NUM_HYDRO_SYSTEMS * 0.01; // $0.01 per sensor per day
                break;
            case NBIOT:
                costDataUSD = cloudTrafficKb * 0.00001; // $0.01 per MB = $0.00001 per KB
                break;
        }
        double totalCostUSD = costElectricityUSD + costDataUSD;

        SimulationMetrics metrics = new SimulationMetrics();
        metrics.generatedPackets = generatedPackets;
        metrics.deliveredPackets = deliveredPackets;
        metrics.lostPackets = lostPackets;
        metrics.pdr = pdr;
        metrics.plr = plr;
        metrics.avgLatencySeconds = latency;
        metrics.simulatedLatencySeconds = simulatedLatencySeconds;
        metrics.energyPerNodeJ = energyPerNodeJ;
        metrics.batteryLifeDays = batteryLifeDays;
        metrics.retransmissions = retransmissions;
        metrics.ageOfInformationSeconds = aoi;
        metrics.cloudTrafficKb = cloudTrafficKb;
        metrics.costElectricityUSD = costElectricityUSD;
        metrics.costDataUSD = costDataUSD;
        metrics.totalCostUSD = totalCostUSD;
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
            case LORAWAN: noiseFloor = -120; break;
            case SIGFOX:  noiseFloor = -125; break;
            case NBIOT:   noiseFloor = -110; break;
            default:      noiseFloor = -115;
        }
        return rssi - noiseFloor;
    }

    private static double estimatePdr(double sensorX, double sensorY, GatewayCandidate gateway, RadioTechnology technology) {
        double snr = estimateSnr(sensorX, sensorY, gateway, technology);
        double base;
        switch (technology) {
            case LORAWAN: base = 0.88; break;
            case SIGFOX:  base = 0.83; break;
            case NBIOT:   base = 0.93; break;
            default:      base = 0.85;
        }
        double snrFactor = normalize(snr, -20, 20);
        double loadPenalty = 0.10 * gateway.load;
        return clamp(base + 0.10 * snrFactor - loadPenalty, 0.50, 0.995);
    }

    private static double linkLatencySeconds(double sensorX, double sensorY, GatewayCandidate gateway, RadioTechnology technology) {
        double d = distance(sensorX, sensorY, gateway.x, gateway.y);
        double distancePenalty = d / 100.0;
        switch (technology) {
            case LORAWAN: return 3.5 + distancePenalty + gateway.load;
            case SIGFOX:  return 6.5 + distancePenalty + 1.5 * gateway.load;
            case NBIOT:   return 2.0 + distancePenalty + 0.7 * gateway.load;
            default:      return 5.0 + distancePenalty;
        }
    }

    private static double estimateTransmissionEnergy(double sensorX, double sensorY, GatewayCandidate gateway, RadioTechnology technology) {
        double d = distance(sensorX, sensorY, gateway.x, gateway.y);
        double distanceFactor = d / 100.0;
        switch (technology) {
            case LORAWAN: return 0.30 + 0.25 * distanceFactor;
            case SIGFOX:  return 0.25 + 0.20 * distanceFactor;
            case NBIOT:   return 0.55 + 0.40 * distanceFactor;
            default:      return 0.40 + 0.30 * distanceFactor;
        }
    }

    private static double estimateBatteryLifeDays(double energyPerNodeJPerDay) {
        double batteryCapacityJ = 3.7 * 2.4 * 3600.0; // 3.7V * 2.4Ah Li-Ion cell in Joules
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
        Log.printLine("============================================================================================================================================");
        Log.printLine("RESULTADOS DE SIMULACION COMPARATIVA: CODIOSO (BIOINSPIRADO) VS HORMIGAS (ACO) VS PARTÍCULAS (PSO) - NORMAL Y CON FALLAS");
        Log.printLine("============================================================================================================================================");
        Log.printLine(String.format(
                "%-28s %-8s %-8s %-10s %-10s %-12s %-10s %-10s %-12s %-12s %-12s",
                "Escenario", "PDR", "PLR", "Lat_Fis(s)", "Lat_Sim(s)", "Energ_Nod(J)", "Bater(d)", "AoI(s)", "Cost_Ele($)", "Cost_Dat($)", "Cost_Tot($)"
        ));

        for (Map.Entry<String, SimulationMetrics> entry : metricResults.entrySet()) {
            SimulationMetrics m = entry.getValue();
            Log.printLine(String.format(
                    "%-28s %-8.4f %-8.4f %-10.2f %-10.2f %-12.2f %-10.1f %-10.2f %-12.4f %-12.4f %-12.4f",
                    entry.getKey(),
                    m.pdr,
                    m.plr,
                    m.avgLatencySeconds,
                    m.simulatedLatencySeconds,
                    m.energyPerNodeJ,
                    m.batteryLifeDays,
                    m.ageOfInformationSeconds,
                    m.costElectricityUSD,
                    m.costDataUSD,
                    m.totalCostUSD
            ));
        }
        Log.printLine("============================================================================================================================================");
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
        double simulatedLatencySeconds;
        double energyPerNodeJ;
        double batteryLifeDays;
        double retransmissions;
        double ageOfInformationSeconds;
        double cloudTrafficKb;
        double costElectricityUSD;
        double costDataUSD;
        double totalCostUSD;
    }

    // Static nested class for ACO optimization
    public static class AntColonyOptimizer {
        private final int numSensors;
        private final int numGateways;
        private final double[] sensorX;
        private final double[] sensorY;
        private final RadioTechnology technology;

        private final double[][] pheromones;
        private final double[][] visibility;
        private final Random rand = new Random(42);

        private final boolean gatewayFailureActive;

        public AntColonyOptimizer(int numSensors, int numGateways, double[] sensorX, double[] sensorY, RadioTechnology technology, boolean gatewayFailureActive) {
            this.numSensors = numSensors;
            this.numGateways = numGateways;
            this.sensorX = sensorX;
            this.sensorY = sensorY;
            this.technology = technology;
            this.gatewayFailureActive = gatewayFailureActive;

            this.pheromones = new double[numSensors][numGateways];
            this.visibility = new double[numSensors][numGateways];

            // Initialize pheromones and visibility based on multi-criteria fitness
            for (int s = 0; s < numSensors; s++) {
                for (int g = 0; g < numGateways; g++) {
                    pheromones[s][g] = 1.0;
                    if (gatewayFailureActive && g == 1) {
                        visibility[s][g] = 0.0001;
                        pheromones[s][g] = 0.0001;
                        continue;
                    }
                    GatewayCandidate gw = gatewayCandidates.get(g);
                    
                    double rssi = normalize(estimateRssi(sensorX[s], sensorY[s], gw, technology), -140, -60);
                    double snr = normalize(estimateSnr(sensorX[s], sensorY[s], gw, technology), -20, 20);
                    double pdr = estimatePdr(sensorX[s], sensorY[s], gw, technology);
                    double latency = normalize(linkLatencySeconds(sensorX[s], sensorY[s], gw, technology), 0, 20);
                    double txEnergy = normalize(estimateTransmissionEnergy(sensorX[s], sensorY[s], gw, technology), 0, 2.5);
                    double load = gw.load;
                    double stability = gw.stability;

                    double fitness = 0.25 * rssi
                            + 0.15 * snr
                            + 0.25 * pdr
                            + 0.15 * stability
                            - 0.10 * latency
                            - 0.07 * txEnergy
                            - 0.03 * load;

                    // Shift fitness to ensure visibility is strictly positive
                    visibility[s][g] = fitness + 1.0;
                }
            }
        }

        public int[] optimize() {
            int[] gbest = new int[numSensors];
            double gbestScore = Double.MAX_VALUE;

            int numAnts = 40;
            int iterations = 150;
            double alpha = 2.0;  // Pheromone weight
            double beta = 5.0;   // Heuristic weight
            double rho = 0.1;    // Pheromone evaporation
            double q = 10.0;     // Pheromone constant
            double minPheromone = 0.01;

            for (int iter = 0; iter < iterations; iter++) {
                int[][] antSolutions = new int[numAnts][numSensors];
                double[] antScores = new double[numAnts];

                int bestAntIdx = -1;
                double bestIterScore = Double.MAX_VALUE;

                // Ants construct solutions
                for (int a = 0; a < numAnts; a++) {
                    for (int s = 0; s < numSensors; s++) {
                        antSolutions[a][s] = selectGateway(s, alpha, beta);
                    }
                    antScores[a] = evaluateFitness(antSolutions[a]);

                    if (antScores[a] < bestIterScore) {
                        bestIterScore = antScores[a];
                        bestAntIdx = a;
                    }
                }

                // Update global best
                if (bestIterScore < gbestScore) {
                    gbestScore = bestIterScore;
                    System.arraycopy(antSolutions[bestAntIdx], 0, gbest, 0, numSensors);
                }

                // Evaporate pheromones
                for (int s = 0; s < numSensors; s++) {
                    for (int g = 0; g < numGateways; g++) {
                        pheromones[s][g] = (1.0 - rho) * pheromones[s][g];
                        if (pheromones[s][g] < minPheromone) {
                            pheromones[s][g] = minPheromone;
                        }
                    }
                }

                // Deposit pheromones (best iteration solution deposits pheromones)
                if (bestAntIdx != -1) {
                    int[] bestIterationSol = antSolutions[bestAntIdx];
                    double depositAmount = q / bestIterScore;
                    for (int s = 0; s < numSensors; s++) {
                        int gw = bestIterationSol[s];
                        pheromones[s][gw] += depositAmount;
                    }
                }
            }

            return gbest;
        }

        private int selectGateway(int sensorIdx, double alpha, double beta) {
            double[] probs = new double[numGateways];
            double sum = 0.0;

            for (int g = 0; g < numGateways; g++) {
                double pheroPart = Math.pow(pheromones[sensorIdx][g], alpha);
                double heuristicPart = Math.pow(visibility[sensorIdx][g], beta);
                probs[g] = pheroPart * heuristicPart;
                sum += probs[g];
            }

            double r = rand.nextDouble() * sum;
            double currentSum = 0.0;
            for (int g = 0; g < numGateways; g++) {
                currentSum += probs[g];
                if (r <= currentSum) {
                    return g;
                }
            }
            if (gatewayFailureActive) {
                return 0; // Avoid gateway 1 fallback
            }
            return numGateways - 1;
        }

        private double evaluateFitness(int[] assignment) {
            double[] fogLoadMips = new double[NUM_FOG_NODES];
            boolean[] isFogSaturated = new boolean[NUM_FOG_NODES];

            // 1. Calculate CPU loads on the 3 Fog Nodes
            for (int s = 0; s < numSensors; s++) {
                int gw = assignment[s];
                double tupleRate = 1.0 / SENSOR_PERIOD_SECONDS;
                double mipsDemand = tupleRate * 1000.0;
                int fogIdx = gw % NUM_FOG_NODES;
                fogLoadMips[fogIdx] += mipsDemand;
            }

            // Check for node saturation
            for (int f = 0; f < NUM_FOG_NODES; f++) {
                if (fogLoadMips[f] > SimulationConfig.FOG_CENTRO_MIPS) {
                    isFogSaturated[f] = true;
                }
            }

            // 2. Calculate multi-criteria fitness for each sensor
            double totalFitness = 0.0;
            for (int s = 0; s < numSensors; s++) {
                int g = assignment[s];
                if (gatewayFailureActive && g == 1) {
                    totalFitness -= 50.0; // heavy penalty
                    continue;
                }
                GatewayCandidate gateway = gatewayCandidates.get(g);
                double x = sensorX[s];
                double y = sensorY[s];

                double rssi = normalize(estimateRssi(x, y, gateway, technology), -140, -60);
                double snr = normalize(estimateSnr(x, y, gateway, technology), -20, 20);
                double pdr = estimatePdr(x, y, gateway, technology);
                double latencyVal = linkLatencySeconds(x, y, gateway, technology);
                int fogIdx = g % NUM_FOG_NODES;
                if (isFogSaturated[fogIdx]) {
                    latencyVal += 0.20; // 200 ms latency penalty
                }
                double latency = normalize(latencyVal, 0, 20);
                double txEnergy = normalize(estimateTransmissionEnergy(x, y, gateway, technology), 0, 2.5);
                double load = gateway.load;
                double stability = gateway.stability;

                double fitness = 0.25 * rssi
                        + 0.15 * snr
                        + 0.25 * pdr
                        + 0.15 * stability
                        - 0.10 * latency
                        - 0.07 * txEnergy
                        - 0.03 * load;

                // Load balancing penalty for node saturation
                if (isFogSaturated[fogIdx]) {
                    fitness -= 0.15; // penalty for routing through saturated Fog
                }

                totalFitness += fitness;
            }

            double avgFitness = totalFitness / numSensors;
            // Since we want to minimize the returned score, and avgFitness is in [-0.5, 0.8],
            // returning (2.0 - avgFitness) ensures a positive score that decreases as fitness increases.
            return 2.0 - avgFitness;
        }
    }

    // Static nested class for PSO optimization
    public static class ParticleSwarmOptimizer {
        private final int numSensors;
        private final int numGateways;
        private final double[] sensorX;
        private final double[] sensorY;
        private final RadioTechnology technology;
        private final boolean gatewayFailureActive;
        private final Random rand = new Random(42);

        public ParticleSwarmOptimizer(int numSensors, int numGateways, double[] sensorX, double[] sensorY, RadioTechnology technology, boolean gatewayFailureActive) {
            this.numSensors = numSensors;
            this.numGateways = numGateways;
            this.sensorX = sensorX;
            this.sensorY = sensorY;
            this.technology = technology;
            this.gatewayFailureActive = gatewayFailureActive;
        }

        public int[] optimize() {
            int popSize = 40;
            int iterations = 150;
            double w = 0.7;    // inertia
            double c1 = 1.5;   // cognitive constant
            double c2 = 1.5;   // social constant

            int[][] positions = new int[popSize][numSensors];
            double[][] velocities = new double[popSize][numSensors];
            int[][] pbests = new int[popSize][numSensors];
            double[] pbestScores = new double[popSize];

            int[] gbest = new int[numSensors];
            double gbestScore = Double.MAX_VALUE;

            // Initialize particles
            for (int p = 0; p < popSize; p++) {
                for (int s = 0; s < numSensors; s++) {
                    int gw = rand.nextInt(numGateways);
                    if (gatewayFailureActive && gw == 1) {
                        gw = (gw + 1) % numGateways;
                    }
                    positions[p][s] = gw;
                    velocities[p][s] = (rand.nextDouble() * 2.0) - 1.0;
                    pbests[p][s] = positions[p][s];
                }
                pbestScores[p] = evaluateFitness(positions[p]);
                if (pbestScores[p] < gbestScore) {
                    gbestScore = pbestScores[p];
                    System.arraycopy(positions[p], 0, gbest, 0, numSensors);
                }
            }

            // Optimization loop
            for (int iter = 0; iter < iterations; iter++) {
                for (int p = 0; p < popSize; p++) {
                    for (int s = 0; s < numSensors; s++) {
                        double r1 = rand.nextDouble();
                        double r2 = rand.nextDouble();

                        velocities[p][s] = w * velocities[p][s]
                                           + c1 * r1 * (pbests[p][s] - positions[p][s])
                                           + c2 * r2 * (gbest[s] - positions[p][s]);

                        positions[p][s] = positions[p][s] + (int) Math.round(velocities[p][s]);

                        // Boundary checking
                        if (positions[p][s] < 0) {
                            positions[p][s] = 0;
                            velocities[p][s] = 0.0;
                        } else if (positions[p][s] >= numGateways) {
                            positions[p][s] = numGateways - 1;
                            velocities[p][s] = 0.0;
                        }

                        // Nudge away from failed gateway
                        if (gatewayFailureActive && positions[p][s] == 1) {
                            positions[p][s] = 0;
                            velocities[p][s] = 0.0;
                        }
                    }

                    double fitness = evaluateFitness(positions[p]);
                    if (fitness < pbestScores[p]) {
                        pbestScores[p] = fitness;
                        System.arraycopy(positions[p], 0, pbests[p], 0, numSensors);
                    }

                    if (fitness < gbestScore) {
                        gbestScore = fitness;
                        System.arraycopy(positions[p], 0, gbest, 0, numSensors);
                    }
                }
            }

            return gbest;
        }

        private double evaluateFitness(int[] assignment) {
            double[] fogLoadMips = new double[NUM_FOG_NODES];
            boolean[] isFogSaturated = new boolean[NUM_FOG_NODES];

            // Calculate CPU loads
            for (int s = 0; s < numSensors; s++) {
                int gw = assignment[s];
                double tupleRate = 1.0 / SENSOR_PERIOD_SECONDS;
                double mipsDemand = tupleRate * 1000.0;
                int fogIdx = gw % NUM_FOG_NODES;
                fogLoadMips[fogIdx] += mipsDemand;
            }

            // Check saturation
            for (int f = 0; f < NUM_FOG_NODES; f++) {
                if (fogLoadMips[f] > SimulationConfig.FOG_CENTRO_MIPS) {
                    isFogSaturated[f] = true;
                }
            }

            // Calculate fitness
            double totalFitness = 0.0;
            for (int s = 0; s < numSensors; s++) {
                int g = assignment[s];
                if (gatewayFailureActive && g == 1) {
                    totalFitness -= 50.0; // heavy penalty
                    continue;
                }
                GatewayCandidate gateway = gatewayCandidates.get(g);
                double x = sensorX[s];
                double y = sensorY[s];

                double rssi = normalize(estimateRssi(x, y, gateway, technology), -140, -60);
                double snr = normalize(estimateSnr(x, y, gateway, technology), -20, 20);
                double pdr = estimatePdr(x, y, gateway, technology);
                double latencyVal = linkLatencySeconds(x, y, gateway, technology);
                int fogIdx = g % NUM_FOG_NODES;
                if (isFogSaturated[fogIdx]) {
                    latencyVal += 0.20;
                }
                double latency = normalize(latencyVal, 0, 20);
                double txEnergy = normalize(estimateTransmissionEnergy(x, y, gateway, technology), 0, 2.5);
                double load = gateway.load;
                double stability = gateway.stability;

                double fitness = 0.25 * rssi
                        + 0.15 * snr
                        + 0.25 * pdr
                        + 0.15 * stability
                        - 0.10 * latency
                        - 0.07 * txEnergy
                        - 0.03 * load;

                if (isFogSaturated[fogIdx]) {
                    fitness -= 0.15;
                }

                totalFitness += fitness;
            }

            double avgFitness = totalFitness / numSensors;
            return 2.0 - avgFitness;
        }
    }
}
