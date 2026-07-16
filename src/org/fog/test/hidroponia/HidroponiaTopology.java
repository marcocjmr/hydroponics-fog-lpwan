package org.fog.test.hidroponia;

import org.cloudbus.cloudsim.Host;
import org.cloudbus.cloudsim.Pe;
import org.cloudbus.cloudsim.Storage;
import org.cloudbus.cloudsim.power.PowerHost;
import org.cloudbus.cloudsim.provisioners.RamProvisionerSimple;
import org.cloudbus.cloudsim.sdn.overbooking.BwProvisionerOverbooking;
import org.cloudbus.cloudsim.sdn.overbooking.PeProvisionerOverbooking;
import org.fog.entities.Actuator;
import org.fog.entities.FogDevice;
import org.fog.entities.FogDeviceCharacteristics;
import org.fog.entities.Sensor;
import org.fog.policy.AppModuleAllocationPolicy;
import org.fog.scheduler.StreamOperatorScheduler;
import org.fog.utils.FogLinearPowerModel;
import org.fog.utils.FogUtils;
import org.fog.utils.distribution.DeterministicDistribution;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

public class HidroponiaTopology {
    private List<FogDevice> fogDevices = new ArrayList<>();
    private List<Sensor> sensors = new ArrayList<>();
    private List<Actuator> actuators = new ArrayList<>();

    private int[] gatewayAssignment;

    public HidroponiaTopology(int userId, String appId) {
        // Asignación por defecto: Sensor 0-7 -> Gateway 0, 8-15 -> Gateway 1, 16-23 -> Gateway 2
        this.gatewayAssignment = new int[24];
        for (int s = 0; s < 24; s++) {
            this.gatewayAssignment[s] = s / 8;
        }
        buildTopology(userId, appId);
    }

    public HidroponiaTopology(int userId, String appId, int[] gatewayAssignment) {
        this.gatewayAssignment = gatewayAssignment;
        buildTopology(userId, appId);
    }

    private void buildTopology(int userId, String appId) {
        // 1. Crear Nube (Nivel 0)
        FogDevice cloud = createFogDevice(
            SimulationConfig.CLOUD_NAME,
            SimulationConfig.CLOUD_MIPS,
            SimulationConfig.CLOUD_RAM,
            SimulationConfig.CLOUD_UP_BW,
            SimulationConfig.CLOUD_DOWN_BW,
            SimulationConfig.CLOUD_LEVEL,
            SimulationConfig.CLOUD_RATE_PER_MIPS,
            SimulationConfig.CLOUD_BUSY_POWER,
            SimulationConfig.CLOUD_IDLE_POWER
        );
        if (cloud != null) {
            cloud.setParentId(-1);
            fogDevices.add(cloud);
        }

        // 2. Crear Nodos Fog Urbanos (Nivel 1)
        
        // 2a. Nodo Fog Centro
        FogDevice nodoFogCentro = createFogDevice(
            SimulationConfig.FOG_CENTRO_NAME,
            SimulationConfig.FOG_CENTRO_MIPS,
            SimulationConfig.FOG_CENTRO_RAM,
            SimulationConfig.FOG_CENTRO_UP_BW,
            SimulationConfig.FOG_CENTRO_DOWN_BW,
            SimulationConfig.FOG_CENTRO_LEVEL,
            SimulationConfig.FOG_CENTRO_RATE_PER_MIPS,
            SimulationConfig.FOG_CENTRO_BUSY_POWER,
            SimulationConfig.FOG_CENTRO_IDLE_POWER
        );
        if (nodoFogCentro != null && cloud != null) {
            nodoFogCentro.setParentId(cloud.getId());
            nodoFogCentro.setUplinkLatency(SimulationConfig.FOG_CENTRO_UPLINK_LATENCY);
            fogDevices.add(nodoFogCentro);
        }

        // 2b. Nodo Fog Ejido
        FogDevice nodoFogEjido = createFogDevice(
            SimulationConfig.FOG_EJIDO_NAME,
            SimulationConfig.FOG_EJIDO_MIPS,
            SimulationConfig.FOG_EJIDO_RAM,
            SimulationConfig.FOG_EJIDO_UP_BW,
            SimulationConfig.FOG_EJIDO_DOWN_BW,
            SimulationConfig.FOG_EJIDO_LEVEL,
            SimulationConfig.FOG_EJIDO_RATE_PER_MIPS,
            SimulationConfig.FOG_EJIDO_BUSY_POWER,
            SimulationConfig.FOG_EJIDO_IDLE_POWER
        );
        if (nodoFogEjido != null && cloud != null) {
            nodoFogEjido.setParentId(cloud.getId());
            nodoFogEjido.setUplinkLatency(SimulationConfig.FOG_EJIDO_UPLINK_LATENCY);
            fogDevices.add(nodoFogEjido);
        }

        // 2c. Nodo Fog Baños
        FogDevice nodoFogBanos = createFogDevice(
            SimulationConfig.FOG_BANOS_NAME,
            SimulationConfig.FOG_BANOS_MIPS,
            SimulationConfig.FOG_BANOS_RAM,
            SimulationConfig.FOG_BANOS_UP_BW,
            SimulationConfig.FOG_BANOS_DOWN_BW,
            SimulationConfig.FOG_BANOS_LEVEL,
            SimulationConfig.FOG_BANOS_RATE_PER_MIPS,
            SimulationConfig.FOG_BANOS_BUSY_POWER,
            SimulationConfig.FOG_BANOS_IDLE_POWER
        );
        if (nodoFogBanos != null && cloud != null) {
            nodoFogBanos.setParentId(cloud.getId());
            nodoFogBanos.setUplinkLatency(SimulationConfig.FOG_BANOS_UPLINK_LATENCY);
            fogDevices.add(nodoFogBanos);
        }

        // 3. Configurar Conexión Horizontal (Clustering Mesh) entre los 3 Nodos Fog
        if (nodoFogCentro != null && nodoFogEjido != null && nodoFogBanos != null) {
            // Centro -> Ejido, Baños
            List<Integer> centroMembers = new ArrayList<>();
            centroMembers.add(nodoFogEjido.getId());
            centroMembers.add(nodoFogBanos.getId());
            nodoFogCentro.setClusterMembers(centroMembers);
            nodoFogCentro.setIsInCluster(true);
            nodoFogCentro.setSelfCluster(false);
            java.util.Map<Integer, Double> centroLatencyMap = new java.util.HashMap<>();
            centroLatencyMap.put(nodoFogEjido.getId(), SimulationConfig.CLUSTERING_LATENCY);
            centroLatencyMap.put(nodoFogBanos.getId(), SimulationConfig.CLUSTERING_LATENCY);
            nodoFogCentro.setClusterMembersToLatencyMap(centroLatencyMap);

            // Ejido -> Centro, Baños
            List<Integer> ejidoMembers = new ArrayList<>();
            ejidoMembers.add(nodoFogCentro.getId());
            ejidoMembers.add(nodoFogBanos.getId());
            nodoFogEjido.setClusterMembers(ejidoMembers);
            nodoFogEjido.setIsInCluster(true);
            nodoFogEjido.setSelfCluster(false);
            java.util.Map<Integer, Double> ejidoLatencyMap = new java.util.HashMap<>();
            ejidoLatencyMap.put(nodoFogCentro.getId(), SimulationConfig.CLUSTERING_LATENCY);
            ejidoLatencyMap.put(nodoFogBanos.getId(), SimulationConfig.CLUSTERING_LATENCY);
            nodoFogEjido.setClusterMembersToLatencyMap(ejidoLatencyMap);

            // Baños -> Centro, Ejido
            List<Integer> banosMembers = new ArrayList<>();
            banosMembers.add(nodoFogCentro.getId());
            banosMembers.add(nodoFogEjido.getId());
            nodoFogBanos.setClusterMembers(banosMembers);
            nodoFogBanos.setIsInCluster(true);
            nodoFogBanos.setSelfCluster(false);
            java.util.Map<Integer, Double> banosLatencyMap = new java.util.HashMap<>();
            banosLatencyMap.put(nodoFogCentro.getId(), SimulationConfig.CLUSTERING_LATENCY);
            banosLatencyMap.put(nodoFogEjido.getId(), SimulationConfig.CLUSTERING_LATENCY);
            nodoFogBanos.setClusterMembersToLatencyMap(banosLatencyMap);
        }

        // 4. Crear Gateways Heterogéneos (Nivel 2) y sus respectivos sistemas hidropónicos (Nivel 3)
        // Distribución: 
        // i = 1 -> Gateway LoRaWAN (Centro)
        // i = 2 -> Gateway Sigfox (Ejido)
        // i = 3 -> Gateway NB-IoT (Baños)
        List<FogDevice> gateways = new ArrayList<>();
        for (int i = 1; i <= 3; i++) {
            FogDevice parentNode = null;
            String gwName = "";
            long upBw = 0;
            long downBw = 0;
            
            if (i == 1) {
                parentNode = nodoFogCentro;
                gwName = "Gateway_LoRaWAN_1";
                upBw = SimulationConfig.LORAWAN_GW_UP_BW;
                downBw = SimulationConfig.LORAWAN_GW_DOWN_BW;
            } else if (i == 2) {
                parentNode = nodoFogEjido;
                gwName = "Gateway_Sigfox_2";
                upBw = SimulationConfig.SIGFOX_GW_UP_BW;
                downBw = SimulationConfig.SIGFOX_GW_DOWN_BW;
            } else if (i == 3) {
                parentNode = nodoFogBanos;
                gwName = "Gateway_NBIoT_3";
                upBw = SimulationConfig.NBIOT_GW_UP_BW;
                downBw = SimulationConfig.NBIOT_GW_DOWN_BW;
            }

            FogDevice gateway = createFogDevice(
                gwName,
                SimulationConfig.GW_MIPS,
                SimulationConfig.GW_RAM,
                upBw,
                downBw,
                SimulationConfig.GW_LEVEL,
                SimulationConfig.GW_RATE_PER_MIPS,
                SimulationConfig.GW_BUSY_POWER,
                SimulationConfig.GW_IDLE_POWER
            );
            if (gateway != null && parentNode != null) {
                gateway.setParentId(parentNode.getId());
                gateway.setUplinkLatency(SimulationConfig.GW_UPLINK_LATENCY);
                fogDevices.add(gateway);
                gateways.add(gateway);
            }
        }

        // Agregar los sistemas hidropónicos usando la lista completa de gateways disponibles
        for (int i = 1; i <= 3; i++) {
            addHydroponicSystem(i, gateways, userId, appId);
        }
    }

    public void addHydroponicSystem(int systemId, List<FogDevice> gateways, int userId, String appId) {
        // Cada variable v (0 a 7) se asocia dinámicamente según el array gatewayAssignment
        // pH=0, EC=1, TempAgua=2, Nivel=3, TempAmb=4, Humedad=5, Luz=6, Caudal=7
        
        // 1. pH Sensor
        int indexPH = (systemId - 1) * 8 + 0;
        int gwPHIdx = gatewayAssignment[indexPH];
        FogDevice gatewayPH = gateways.get(gwPHIdx);
        double latencyPH = getAccessLatency(gwPHIdx);
        
        Sensor sensorPH = new Sensor(
            "Sensor_pH_" + systemId,
            "DATOS_PH_" + systemId,
            userId,
            appId,
            new DeterministicDistribution(SimulationConfig.PH_INTERVAL)
        );
        sensorPH.setGatewayDeviceId(gatewayPH.getId());
        sensorPH.setLatency(latencyPH);
        sensors.add(sensorPH);

        // 2. EC Sensor (Conductividad)
        int indexEC = (systemId - 1) * 8 + 1;
        int gwECIdx = gatewayAssignment[indexEC];
        FogDevice gatewayEC = gateways.get(gwECIdx);
        double latencyEC = getAccessLatency(gwECIdx);

        Sensor sensorEC = new Sensor(
            "Sensor_EC_" + systemId,
            "DATOS_EC_" + systemId,
            userId,
            appId,
            new DeterministicDistribution(SimulationConfig.EC_INTERVAL)
        );
        sensorEC.setGatewayDeviceId(gatewayEC.getId());
        sensorEC.setLatency(latencyEC);
        sensors.add(sensorEC);

        // 3. TempAgua Sensor
        int indexTempAgua = (systemId - 1) * 8 + 2;
        int gwTempAguaIdx = gatewayAssignment[indexTempAgua];
        FogDevice gatewayTempAgua = gateways.get(gwTempAguaIdx);
        double latencyTempAgua = getAccessLatency(gwTempAguaIdx);

        Sensor sensorTempAgua = new Sensor(
            "Sensor_TempAgua_" + systemId,
            "DATOS_TEMP_AGUA_" + systemId,
            userId,
            appId,
            new DeterministicDistribution(SimulationConfig.TEMP_AGUA_INTERVAL)
        );
        sensorTempAgua.setGatewayDeviceId(gatewayTempAgua.getId());
        sensorTempAgua.setLatency(latencyTempAgua);
        sensors.add(sensorTempAgua);

        // 4. NivelTanque Sensor
        int indexNivel = (systemId - 1) * 8 + 3;
        int gwNivelIdx = gatewayAssignment[indexNivel];
        FogDevice gatewayNivel = gateways.get(gwNivelIdx);
        double latencyNivel = getAccessLatency(gwNivelIdx);

        Sensor sensorNivel = new Sensor(
            "Sensor_NivelTanque_" + systemId,
            "DATOS_NIVEL_TANQUE_" + systemId,
            userId,
            appId,
            new DeterministicDistribution(SimulationConfig.NIVEL_TANQUE_INTERVAL)
        );
        sensorNivel.setGatewayDeviceId(gatewayNivel.getId());
        sensorNivel.setLatency(latencyNivel);
        sensors.add(sensorNivel);

        // 5. TempAmbiente Sensor
        int indexTempAmb = (systemId - 1) * 8 + 4;
        int gwTempAmbIdx = gatewayAssignment[indexTempAmb];
        FogDevice gatewayTempAmb = gateways.get(gwTempAmbIdx);
        double latencyTempAmb = getAccessLatency(gwTempAmbIdx);

        Sensor sensorTempAmb = new Sensor(
            "Sensor_TempAmbiente_" + systemId,
            "DATOS_TEMP_AMBIENTE_" + systemId,
            userId,
            appId,
            new DeterministicDistribution(SimulationConfig.TEMP_AMBIENTE_INTERVAL)
        );
        sensorTempAmb.setGatewayDeviceId(gatewayTempAmb.getId());
        sensorTempAmb.setLatency(latencyTempAmb);
        sensors.add(sensorTempAmb);

        // 6. HumedadAmbiente Sensor
        int indexHum = (systemId - 1) * 8 + 5;
        int gwHumIdx = gatewayAssignment[indexHum];
        FogDevice gatewayHum = gateways.get(gwHumIdx);
        double latencyHum = getAccessLatency(gwHumIdx);

        Sensor sensorHum = new Sensor(
            "Sensor_HumedadAmbiente_" + systemId,
            "DATOS_HUMEDAD_AMBIENTE_" + systemId,
            userId,
            appId,
            new DeterministicDistribution(SimulationConfig.HUMEDAD_AMBIENTE_INTERVAL)
        );
        sensorHum.setGatewayDeviceId(gatewayHum.getId());
        sensorHum.setLatency(latencyHum);
        sensors.add(sensorHum);

        // 7. Luminosidad Sensor
        int indexLuz = (systemId - 1) * 8 + 6;
        int gwLuzIdx = gatewayAssignment[indexLuz];
        FogDevice gatewayLuz = gateways.get(gwLuzIdx);
        double latencyLuz = getAccessLatency(gwLuzIdx);

        Sensor sensorLuz = new Sensor(
            "Sensor_Luminosidad_" + systemId,
            "DATOS_LUMINOSIDAD_" + systemId,
            userId,
            appId,
            new DeterministicDistribution(SimulationConfig.LUMINOSIDAD_INTERVAL)
        );
        sensorLuz.setGatewayDeviceId(gatewayLuz.getId());
        sensorLuz.setLatency(latencyLuz);
        sensors.add(sensorLuz);

        // 8. Caudal Sensor
        int indexCaudal = (systemId - 1) * 8 + 7;
        int gwCaudalIdx = gatewayAssignment[indexCaudal];
        FogDevice gatewayCaudal = gateways.get(gwCaudalIdx);
        double latencyCaudal = getAccessLatency(gwCaudalIdx);

        Sensor sensorCaudal = new Sensor(
            "Sensor_Caudal_" + systemId,
            "DATOS_CAUDAL_" + systemId,
            userId,
            appId,
            new DeterministicDistribution(SimulationConfig.CAUDAL_INTERVAL)
        );
        sensorCaudal.setGatewayDeviceId(gatewayCaudal.getId());
        sensorCaudal.setLatency(latencyCaudal);
        sensors.add(sensorCaudal);

        // --- ACTUADORES ---

        // 1. Bomba pH (type: CONTROL_PH)
        Actuator bombaPH = new Actuator(
            "Bomba_pH_" + systemId,
            userId,
            appId,
            "CONTROL_PH_" + systemId
        );
        bombaPH.setGatewayDeviceId(gatewayPH.getId());
        bombaPH.setLatency(latencyPH);
        actuators.add(bombaPH);

        // 2. Bomba Nutrientes (type: CONTROL_EC)
        Actuator bombaNutrientes = new Actuator(
            "Bomba_Nutrientes_" + systemId,
            userId,
            appId,
            "CONTROL_EC_" + systemId
        );
        bombaNutrientes.setGatewayDeviceId(gatewayEC.getId());
        bombaNutrientes.setLatency(latencyEC);
        actuators.add(bombaNutrientes);

        // 3. Calentador Agua (type: CONTROL_CALENTADOR)
        Actuator calentador = new Actuator(
            "Calentador_Agua_" + systemId,
            userId,
            appId,
            "CONTROL_CALENTADOR_" + systemId
        );
        calentador.setGatewayDeviceId(gatewayTempAgua.getId());
        calentador.setLatency(latencyTempAgua);
        actuators.add(calentador);

        // 4. Válvula Llenado (type: CONTROL_VALVULA)
        Actuator valvula = new Actuator(
            "Valvula_Llenado_" + systemId,
            userId,
            appId,
            "CONTROL_VALVULA_" + systemId
        );
        valvula.setGatewayDeviceId(gatewayNivel.getId());
        valvula.setLatency(latencyNivel);
        actuators.add(valvula);

        // 5. Extractor Clima (Temperatura - type: CONTROL_EXTRACTOR)
        Actuator extractor = new Actuator(
            "Extractor_Clima_" + systemId,
            userId,
            appId,
            "CONTROL_EXTRACTOR_" + systemId
        );
        extractor.setGatewayDeviceId(gatewayTempAmb.getId());
        extractor.setLatency(latencyTempAmb);
        actuators.add(extractor);

        // 5b. Humidificador (Humedad - type: CONTROL_HUM)
        Actuator humidificador = new Actuator(
            "Humidificador_" + systemId,
            userId,
            appId,
            "CONTROL_HUM_" + systemId
        );
        humidificador.setGatewayDeviceId(gatewayHum.getId());
        humidificador.setLatency(latencyHum);
        actuators.add(humidificador);

        // 6. Luces LED (type: CONTROL_LUCES)
        Actuator luces = new Actuator(
            "Luces_LED_" + systemId,
            userId,
            appId,
            "CONTROL_LUCES_" + systemId
        );
        luces.setGatewayDeviceId(gatewayLuz.getId());
        luces.setLatency(latencyLuz);
        actuators.add(luces);

        // 7. Bomba Agua (type: CONTROL_AGUA)
        Actuator bombaAgua = new Actuator(
            "Bomba_Agua_" + systemId,
            userId,
            appId,
            "CONTROL_AGUA_" + systemId
        );
        bombaAgua.setGatewayDeviceId(gatewayCaudal.getId());
        bombaAgua.setLatency(latencyCaudal);
        actuators.add(bombaAgua);
    }

    private double getAccessLatency(int gwIdx) {
        if (gwIdx == 0) return SimulationConfig.LORAWAN_LATENCY;
        if (gwIdx == 1) return SimulationConfig.SIGFOX_LATENCY;
        return SimulationConfig.NBIOT_LATENCY;
    }

    private FogDevice createFogDevice(String nodeName, long mips, int ram, long upBw, long downBw, int level, double ratePerMips, double busyPower, double idlePower) {
        try {
            List<Pe> peList = new ArrayList<>();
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

            List<Host> hostList = new ArrayList<>();
            hostList.add(host);

            FogDeviceCharacteristics characteristics = new FogDeviceCharacteristics(
                "x86", "Linux", "Xen", host, 10.0, 3.0, 0.05, 0.001, 0.0
            );

            FogDevice fogdevice = new FogDevice(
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

            fogdevice.setLevel(level);
            return fogdevice;
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    // Getters
    public List<FogDevice> getFogDevices() { return fogDevices; }
    public List<Sensor> getSensors() { return sensors; }
    public List<Actuator> getActuators() { return actuators; }
}
