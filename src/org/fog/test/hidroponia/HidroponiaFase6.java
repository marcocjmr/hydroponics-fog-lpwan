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

public class HidroponiaFase6 {
    public static void main(String[] args) {
        System.out.println("\n--- INICIALIZANDO SIMULACIÓN - FASE 6 (Comparación de Heurísticas PSO vs ACO) ---");
        
        try {
            // 1. Ejecutar el Optimizador PSO
            System.out.println("Ejecutando optimizador por Enjambre de Partículas (PSO)...");
            BioOptimizer pso = new BioOptimizer();
            int[] psoAssignment = pso.optimize();
            
            // 2. Ejecutar el Optimizador ACO (Colonia de Hormigas)
            System.out.println("Ejecutando optimizador por Colonia de Hormigas (ACO)...");
            AntColonyOptimizer aco = new AntColonyOptimizer();
            int[] acoAssignment = aco.optimize();
            
            // 3. Imprimir Tabla Comparativa de Decisiones de Asociación
            System.out.println("\n==================================================================================");
            System.out.println(">>> TABLA COMPARATIVA DE ENRUTAMIENTO: PSO vs COLONIA DE HORMIGAS (ACO) <<<");
            System.out.println("==================================================================================");
            System.out.printf("%-12s %-18s %-25s %-25s\n", "Sistema", "Sensor", "Asociación PSO", "Asociación ACO");
            System.out.println("----------------------------------------------------------------------------------");
            
            String[] gwNames = {
                "Gateway_LoRaWAN (Centro)", 
                "Gateway_Sigfox (Ejido)", 
                "Gateway_NB-IoT (Baños)"
            };
            String[] sensorNames = {
                "pH", "EC", "TempAgua", "NivelTanque", "TempAmbiente", "HumedadAmbiente", "Luminosidad", "Caudal"
            };

            int psoCountLoRa = 0, psoCountSigfox = 0, psoCountNBIot = 0;
            int acoCountLoRa = 0, acoCountSigfox = 0, acoCountNBIot = 0;

            for (int s = 0; s < 24; s++) {
                int systemId = (s / 8) + 1;
                int varIdx = s % 8;
                
                int psoGw = psoAssignment[s];
                int acoGw = acoAssignment[s];
                
                if (psoGw == 0) psoCountLoRa++; else if (psoGw == 1) psoCountSigfox++; else psoCountNBIot++;
                if (acoGw == 0) acoCountLoRa++; else if (acoGw == 1) acoCountSigfox++; else acoCountNBIot++;

                System.out.printf("Sistema %-4d %-18s %-25s %-25s\n", 
                    systemId, sensorNames[varIdx], gwNames[psoGw], gwNames[acoGw]);
            }
            
            System.out.println("----------------------------------------------------------------------------------");
            System.out.println("RESUMEN DE CONEXIONES:");
            System.out.printf("  - LoRaWAN:   PSO = %d sensores | ACO = %d sensores\n", psoCountLoRa, acoCountLoRa);
            System.out.printf("  - Sigfox:    PSO = %d sensores | ACO = %d sensores\n", psoCountSigfox, acoCountSigfox);
            System.out.printf("  - NB-IoT:    PSO = %d sensores | ACO = %d sensores\n", psoCountNBIot, acoCountNBIot);
            System.out.println("==================================================================================\n");

            // 4. Inicializar CloudSim
            int numUser = SimulationConfig.NUM_USERS;
            Calendar calendar = Calendar.getInstance();
            boolean traceFlag = false;
            CloudSim.init(numUser, calendar, traceFlag);
            
            String appId = "hidroponia_app_fase6_aco";
            
            // 5. Crear la topología física utilizando el mapeo óptimo de ACO
            System.out.println("Creando topología física con asignación optimizada por ACO...");
            HidroponiaTopology topology = new HidroponiaTopology(numUser, appId, acoAssignment);
            
            // 6. Crear la aplicación lógica
            System.out.println("Creando aplicación lógica (3 sistemas, 24 sensores, 21 actuadores)...");
            Application app = HidroponiaApplication.createApplication(appId, numUser, 3);
            
            // Vincular aplicación con sensores y actuadores
            for (Sensor sensor : topology.getSensors()) {
                sensor.setApp(app);
            }
            for (Actuator actuator : topology.getActuators()) {
                actuator.setApp(app);
            }
            
            // 7. Mapeo de Módulos (Definir ubicación de modulo_control_local en los 3 Nodos Fog)
            System.out.println("Definiendo mapeo de módulos lógicos a dispositivos físicos...");
            ModuleMapping moduleMapping = ModuleMapping.createModuleMapping();
            moduleMapping.addModuleToDevice("modulo_control_local", SimulationConfig.FOG_CENTRO_NAME);
            moduleMapping.addModuleToDevice("modulo_control_local", SimulationConfig.FOG_EJIDO_NAME);
            moduleMapping.addModuleToDevice("modulo_control_local", SimulationConfig.FOG_BANOS_NAME);
            
            // 8. Instanciar el Controlador Master
            System.out.println("Instanciando el Controlador Master...");
            Controller controller = new Controller(
                "master_controller",
                topology.getFogDevices(),
                topology.getSensors(),
                topology.getActuators()
            );
            System.out.println("Controlador Master instanciado.");
            
            // 9. Configurar la política de ubicación (Placement Policy)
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
            
            // 10. Iniciar la Simulación
            System.out.println("Iniciando la simulación en CloudSim usando enrutamiento ACO...\n");
            CloudSim.startSimulation();
            
            System.out.println("\nSimulación finalizada exitosamente.");
            
        } catch (Exception e) {
            e.printStackTrace();
            System.err.println("Error crítico ejecutando la simulación.");
        }
    }
}
