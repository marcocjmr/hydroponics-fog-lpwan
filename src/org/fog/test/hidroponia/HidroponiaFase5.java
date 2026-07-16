package org.fog.test.hidroponia;

import org.cloudbus.cloudsim.core.CloudSim;
import org.fog.application.Application;
import org.fog.entities.Actuator;
import org.fog.entities.Sensor;
import org.fog.placement.Controller;
import org.fog.placement.ModuleMapping;
import org.fog.placement.ModulePlacement;
import org.fog.placement.ModulePlacementEdgewards;

import java.util.Calendar;

public class HidroponiaFase5 {
    public static void main(String[] args) {
        System.out.println("\n--- INICIALIZANDO SIMULACIÓN - FASE 5 (Tecnologías de Acceso Heterogéneas) ---");
        
        try {
            // 1. Inicializar CloudSim
            int numUser = SimulationConfig.NUM_USERS;
            Calendar calendar = Calendar.getInstance();
            boolean traceFlag = false;
            CloudSim.init(numUser, calendar, traceFlag);
            
            String appId = "hidroponia_app_fase5";
            
            // 2. Crear la topología física (3 Gateways Heterogéneos, 3 Nodos Fog en Cluster, 3 Sistemas Hidropónicos)
            System.out.println("Creando topología física...");
            HidroponiaTopology topology = new HidroponiaTopology(numUser, appId);
            
            // 3. Crear la aplicación lógica (3 sistemas hidropónicos lógicos con tamaños de tuplas heterogéneas)
            System.out.println("Creando aplicación lógica (3 sistemas, 24 sensores, 21 actuadores)...");
            Application app = HidroponiaApplication.createApplication(appId, numUser, 3);
            
            // Vincular aplicación con sensores y actuadores
            for (Sensor sensor : topology.getSensors()) {
                sensor.setApp(app);
            }
            for (Actuator actuator : topology.getActuators()) {
                actuator.setApp(app);
            }
            
            // 4. Mapeo de Módulos (Definir ubicación de modulo_control_local en los 3 Nodos Fog)
            System.out.println("Definiendo mapeo de módulos lógicos a dispositivos físicos...");
            ModuleMapping moduleMapping = ModuleMapping.createModuleMapping();
            moduleMapping.addModuleToDevice("modulo_control_local", SimulationConfig.FOG_CENTRO_NAME);
            moduleMapping.addModuleToDevice("modulo_control_local", SimulationConfig.FOG_EJIDO_NAME);
            moduleMapping.addModuleToDevice("modulo_control_local", SimulationConfig.FOG_BANOS_NAME);
            
            // 5. Instanciar el Controlador Master
            System.out.println("Instanciando el Controlador Master...");
            Controller controller = new Controller(
                "master_controller",
                topology.getFogDevices(),
                topology.getSensors(),
                topology.getActuators()
            );
            System.out.println("Controlador Master instanciado.");
            
            // 6. Configurar la política de ubicación (Placement Policy)
            System.out.println("Instanciando política de ubicación ModulePlacementEdgewards...");
            ModulePlacement placement = new ModulePlacementEdgewards(
                topology.getFogDevices(),
                topology.getSensors(),
                topology.getActuators(),
                app,
                moduleMapping
            );
            System.out.println("Política de ubicación instanciada.");
            
            System.out.println("Enviando aplicación al controlador...");
            controller.submitApplication(app, placement);
            System.out.println("Aplicación enviada al controlador.");
            
            // 7. Iniciar la Simulación
            System.out.println("Iniciando la simulación en CloudSim...\n");
            CloudSim.startSimulation();
            
            System.out.println("\nSimulación finalizada exitosamente.");
            
        } catch (Exception e) {
            e.printStackTrace();
            System.err.println("Error crítico ejecutando la simulación.");
        }
    }
}
