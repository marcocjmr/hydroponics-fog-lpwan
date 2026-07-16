package org.fog.test.hidroponia;

import org.cloudbus.cloudsim.core.CloudSim;
import org.fog.entities.FogDevice;
import org.fog.entities.FogDeviceCharacteristics;
import org.fog.utils.FogLinearPowerModel;
import org.fog.utils.FogUtils;
import org.fog.application.Application;
import org.fog.application.AppEdge;
import org.fog.application.AppLoop;
import org.fog.application.selectivity.FractionalSelectivity;
import org.fog.entities.Tuple;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import java.util.Calendar;
import java.util.LinkedList;
import java.io.FileWriter;
import java.io.IOException;

public class HidroponiaCuenca {

    public static void main(String[] args) {
        System.out.println("\n Inicializando...");

        try {
            // 1. Inicializar el motor de CloudSim (Requisito fundamental antes de crear nodos)
            int num_user = 1; 
            Calendar calendar = Calendar.getInstance();
            boolean trace_flag = false; 
            CloudSim.init(num_user, calendar, trace_flag);

            // 2. Crear la Nube (Cloud)
            // Le damos capacidades masivas: 40,000 MIPS de procesamiento y 40,000 de RAM.
            FogDevice cloud = createFogDevice("cloud", 40000, 40000, 10000, 10000, 0, 0.01, 16.48, 13.32);
            cloud.setParentId(-1); // Nivel 0: La nube es el nivel superior, no tiene padre.

            // 3. Crear el Nodo Fog Urbano (Ej. Zona Centro/Universidad)
            // Capacidades menores simulando un servidor local o gateway potente: 2800 MIPS.
            FogDevice nodoFogCentro = createFogDevice("Nodo_Fog_Centro", 2800, 4000, 10000, 10000, 1, 0.0, 107.339, 83.4333);
            nodoFogCentro.setParentId(cloud.getId()); // El padre de este nodo es la Nube.
            nodoFogCentro.setUplinkLatency(100); // Simulamos 100ms de latencia desde Cuenca a la nube.

            
            System.out.println("Topología física creada exitosamente.");
            System.out.println("-> Nivel 0: " + cloud.getName());
            System.out.println("   -> Nivel 1: " + nodoFogCentro.getName() + " (Conectado a la nube con 100ms de latencia)\n");

            // 4. Crear el Actuador (Ej. Bomba de agua o válvula)
            // Recibirá las órdenes desde el nodo Fog urbano
            org.fog.entities.Actuator bomba = new org.fog.entities.Actuator("Bomba_Agua", num_user, "hidroponia_app", "CONTROL_BOMBA");
            bomba.setGatewayDeviceId(nodoFogCentro.getId());
            bomba.setLatency(10.0);
            
            // 5. Crear el Sensor (Ej. Medidor de pH)
            // Enviará datos al nodo Fog urbano usando una distribución determinística (ej. cada cierto tiempo exacto)
            org.fog.entities.Sensor sensorPH = new org.fog.entities.Sensor("Sensor_pH", "DATOS_PH", num_user, "hidroponia_app", new org.fog.utils.distribution.DeterministicDistribution(5.0));
            sensorPH.setGatewayDeviceId(nodoFogCentro.getId());
            sensorPH.setLatency(10.0);
            
            System.out.println("   -> Nivel 2: " + sensorPH.getName() + " (Enviando datos al nodo Fog)");
            System.out.println("   -> Nivel 2: " + bomba.getName() + " (Esperando comandos del nodo Fog)");

            // 6. Crear la Aplicación Lógica
            Application app = createApplication("hidroponia_app", num_user);
            System.out.println("Aplicación lógica '" + app.getAppId() + "' creada con éxito.");
            
            // Conectar sensor y actuador con la aplicación
            sensorPH.setApp(app);
            bomba.setApp(app);

            // 7. Crear ModuleMapping y asignar el módulo al Nodo Fog
            org.fog.placement.ModuleMapping moduleMapping = org.fog.placement.ModuleMapping.createModuleMapping();
            moduleMapping.addModuleToDevice("modulo_control_ph", "Nodo_Fog_Centro");
            
            // 8. Crear el Controlador (Master Controller)
            org.fog.placement.Controller controller = new org.fog.placement.Controller(
                "master_controller",
                Arrays.asList(cloud, nodoFogCentro),
                Arrays.asList(sensorPH),
                Arrays.asList(bomba)
            );
            
            // 9. Enviar la aplicación al controlador con la estrategia ModulePlacementEdgewards
            org.fog.placement.ModulePlacement placement = new org.fog.placement.ModulePlacementEdgewards(
                Arrays.asList(cloud, nodoFogCentro),
                Arrays.asList(sensorPH),
                Arrays.asList(bomba),
                app,
                moduleMapping
            );
            controller.submitApplication(app, placement);
            
            // Generar visualización de la topología en SVG
            generateTopologySVG(cloud, nodoFogCentro, sensorPH, bomba);
            
            // 10. Iniciar la simulación
            CloudSim.startSimulation();
            
            System.out.println("\nSimulación completada.");

        } catch (Exception e) {
            e.printStackTrace();
            System.out.println("Error fatal en la configuración de la topología.");
        }
    }

    /**
     * Método auxiliar obligatorio en iFogSim para instanciar dispositivos físicos (Nube o Fog Nodes).
     * Te abstrae de la complejidad de asignar políticas de memoria y almacenamiento manualmente.
     */
    private static FogDevice createFogDevice(String nodeName, long mips, int ram, long upBw, long downBw, int level, double ratePerMips, double busyPower, double idlePower) {
        try {
            java.util.List<org.cloudbus.cloudsim.Pe> peList = new java.util.ArrayList<org.cloudbus.cloudsim.Pe>();
            peList.add(new org.cloudbus.cloudsim.Pe(0, new org.cloudbus.cloudsim.sdn.overbooking.PeProvisionerOverbooking(mips)));

            int hostId = FogUtils.generateEntityId();
            long storage = 1000000;
            int bw = 10000;

            org.cloudbus.cloudsim.power.PowerHost host = new org.cloudbus.cloudsim.power.PowerHost(
                    hostId,
                    new org.cloudbus.cloudsim.provisioners.RamProvisionerSimple(ram),
                    new org.cloudbus.cloudsim.sdn.overbooking.BwProvisionerOverbooking(bw),
                    storage,
                    peList,
                    new org.fog.scheduler.StreamOperatorScheduler(peList),
                    new FogLinearPowerModel(busyPower, idlePower)
            );

            java.util.List<org.cloudbus.cloudsim.Host> hostList = new java.util.ArrayList<org.cloudbus.cloudsim.Host>();
            hostList.add(host);

            FogDeviceCharacteristics characteristics = new FogDeviceCharacteristics(
                    "x86", "Linux", "Xen", host, 10.0, 3.0, 0.05, 0.001, 0.0);
            
            FogDevice fogdevice = new FogDevice(nodeName, characteristics, 
                    new org.fog.policy.AppModuleAllocationPolicy(hostList), 
                    new LinkedList<org.cloudbus.cloudsim.Storage>(), 10, upBw, downBw, 0, ratePerMips);
            
            fogdevice.setLevel(level);
            return fogdevice;
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    /**
     * Crea el modelo lógico de la aplicación (Módulos, aristas y flujos de datos)
     */
    private static Application createApplication(String appId, int userId) {
        Application application = Application.createApplication(appId, userId);
        
        // 1. Añadir el módulo de control (requiere poca RAM)
        application.addAppModule("modulo_control_ph", 10);
        
        // 2. Crear los bordes (AppEdge) de flujo de datos
        // Borde UP: Sensor -> Módulo (usar el tupleType del sensor: "DATOS_PH")
        application.addAppEdge("DATOS_PH", "modulo_control_ph", 1000, 2000, "DATOS_PH", Tuple.UP, AppEdge.SENSOR);
        
        // Borde DOWN: Módulo -> Actuador (usar el actuatorType del actuador: "CONTROL_BOMBA")
        application.addAppEdge("modulo_control_ph", "CONTROL_BOMBA", 1000, 2000, "CONTROL_BOMBA", Tuple.DOWN, AppEdge.ACTUATOR);
        
        // 3. Definir TupleMapping (El procesamiento/transformación)
        // Cuando llega "DATOS_PH", se emite "CONTROL_BOMBA".
        application.addTupleMapping("modulo_control_ph", "DATOS_PH", "CONTROL_BOMBA", new FractionalSelectivity(1.0));
        
        // 4. Definir el lazo de control (AppLoop)
        List<AppLoop> loops = new ArrayList<>();
        loops.add(new AppLoop(new ArrayList<String>(Arrays.asList("DATOS_PH", "modulo_control_ph", "CONTROL_BOMBA"))));
        application.setLoops(loops);
        
        return application;
    }
    
    /**
     * Genera un archivo SVG que visualiza la topología de la simulación
     */
    private static void generateTopologySVG(FogDevice cloud, FogDevice nodoFogCentro, 
                                           org.fog.entities.Sensor sensor, 
                                           org.fog.entities.Actuator actuator) {
        try {
            StringBuilder svg = new StringBuilder();
            
            // Encabezado SVG
            svg.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
            svg.append("<svg width=\"1000\" height=\"700\" xmlns=\"http://www.w3.org/2000/svg\" ");
            svg.append("style=\"border: 1px solid #ccc; background-color: #f9f9f9;\">\n");
            
            // Título
            svg.append("<text x=\"500\" y=\"30\" font-size=\"24\" font-weight=\"bold\" ");
            svg.append("text-anchor=\"middle\" fill=\"#333\">Topología de Agricultura Inteligente - Cuenca</text>\n\n");
            
            // Nivel 0: Cloud
            int cloudX = 500, cloudY = 100;
            drawNode(svg, cloudX, cloudY, 80, 60, "cloud", "#FF6B6B", "#FFFFFF");
            svg.append("<text x=\"" + cloudX + "\" y=\"" + (cloudY + 80) + "\" font-size=\"12\" ");
            svg.append("text-anchor=\"middle\" fill=\"#333\">Nivel 0: Nube Central</text>\n");
            svg.append("<text x=\"" + cloudX + "\" y=\"" + (cloudY + 100) + "\" font-size=\"10\" ");
            svg.append("text-anchor=\"middle\" fill=\"#666\">(40,000 MIPS, 40,000 MB RAM)</text>\n\n");
            
            // Nivel 1: Fog Device
            int fogX = 500, fogY = 250;
            drawNode(svg, fogX, fogY, 100, 60, "Nodo_Fog_Centro", "#4ECDC4", "#FFFFFF");
            svg.append("<text x=\"" + fogX + "\" y=\"" + (fogY + 85) + "\" font-size=\"12\" ");
            svg.append("text-anchor=\"middle\" fill=\"#333\">Nivel 1: Fog Device</text>\n");
            svg.append("<text x=\"" + fogX + "\" y=\"" + (fogY + 105) + "\" font-size=\"10\" ");
            svg.append("text-anchor=\"middle\" fill=\"#666\">(2,800 MIPS, 4,000 MB RAM)</text>\n\n");
            
            // Línea de conexión Cloud -> Fog (con latencia)
            drawConnection(svg, cloudX, cloudY + 30, fogX, fogY - 30, "100ms latencia");
            
            // Nivel 2: Sensor y Actuador
            int sensorX = 250, sensorY = 450;
            int actuatorX = 750, actuatorY = 450;
            
            drawNode(svg, sensorX, sensorY, 80, 60, "Sensor_pH", "#95E1D3", "#000000");
            svg.append("<text x=\"" + sensorX + "\" y=\"" + (sensorY + 85) + "\" font-size=\"11\" ");
            svg.append("text-anchor=\"middle\" fill=\"#333\">Nivel 2: Sensor</text>\n");
            svg.append("<text x=\"" + sensorX + "\" y=\"" + (sensorY + 105) + "\" font-size=\"9\" ");
            svg.append("text-anchor=\"middle\" fill=\"#666\">Medidor de pH</text>\n\n");
            
            drawNode(svg, actuatorX, actuatorY, 80, 60, "Bomba_Agua", "#FFE66D", "#000000");
            svg.append("<text x=\"" + actuatorX + "\" y=\"" + (actuatorY + 85) + "\" font-size=\"11\" ");
            svg.append("text-anchor=\"middle\" fill=\"#333\">Nivel 2: Actuador</text>\n");
            svg.append("<text x=\"" + actuatorX + "\" y=\"" + (actuatorY + 105) + "\" font-size=\"9\" ");
            svg.append("text-anchor=\"middle\" fill=\"#666\">Bomba de agua</text>\n\n");
            
            // Conexiones Sensor -> Fog -> Actuador
            drawConnection(svg, sensorX, sensorY - 20, fogX - 40, fogY + 30, "DATOS_PH (↑)");
            drawConnection(svg, fogX + 40, fogY + 30, actuatorX, actuatorY - 20, "CONTROL_BOMBA (↓)");
            
            // Leyenda
            int legendY = 620;
            svg.append("<rect x=\"50\" y=\"" + legendY + "\" width=\"900\" height=\"60\" ");
            svg.append("fill=\"#f0f0f0\" stroke=\"#999\" stroke-width=\"1\"/>\n");
            svg.append("<text x=\"70\" y=\"" + (legendY + 20) + "\" font-size=\"12\" font-weight=\"bold\" fill=\"#333\">Leyenda:</text>\n");
            svg.append("<circle cx=\"70\" cy=\"" + (legendY + 40) + "\" r=\"5\" fill=\"#FF6B6B\"/> ");
            svg.append("<text x=\"85\" y=\"" + (legendY + 45) + "\" font-size=\"10\" fill=\"#333\">Cloud</text>\n");
            svg.append("<circle cx=\"180\" cy=\"" + (legendY + 40) + "\" r=\"5\" fill=\"#4ECDC4\"/> ");
            svg.append("<text x=\"195\" y=\"" + (legendY + 45) + "\" font-size=\"10\" fill=\"#333\">Fog Device</text>\n");
            svg.append("<circle cx=\"340\" cy=\"" + (legendY + 40) + "\" r=\"5\" fill=\"#95E1D3\"/> ");
            svg.append("<text x=\"355\" y=\"" + (legendY + 45) + "\" font-size=\"10\" fill=\"#333\">Sensor</text>\n");
            svg.append("<circle cx=\"460\" cy=\"" + (legendY + 40) + "\" r=\"5\" fill=\"#FFE66D\"/> ");
            svg.append("<text x=\"475\" y=\"" + (legendY + 45) + "\" font-size=\"10\" fill=\"#333\">Actuador</text>\n");
            
            svg.append("</svg>");
            
            // Guardar archivo
            FileWriter writer = new FileWriter("topologia_hidroponia.svg");
            writer.write(svg.toString());
            writer.close();
            
            System.out.println("✓ Visualización de topología generada: topologia_hidroponia.svg");
            
        } catch (IOException e) {
            System.err.println("Error al generar SVG: " + e.getMessage());
        }
    }
    
    /**
     * Dibuja un nodo circular en el SVG
     */
    private static void drawNode(StringBuilder svg, int x, int y, int width, int height, 
                                 String label, String fillColor, String textColor) {
        svg.append("<rect x=\"" + (x - width/2) + "\" y=\"" + (y - height/2) + "\" ");
        svg.append("width=\"" + width + "\" height=\"" + height + "\" ");
        svg.append("rx=\"8\" ry=\"8\" fill=\"" + fillColor + "\" stroke=\"#333\" stroke-width=\"2\"/>\n");
        svg.append("<text x=\"" + x + "\" y=\"" + (y + 5) + "\" font-size=\"11\" font-weight=\"bold\" ");
        svg.append("text-anchor=\"middle\" fill=\"" + textColor + "\">" + label + "</text>\n");
    }
    
    /**
     * Dibuja una conexión entre dos nodos con etiqueta
     */
    private static void drawConnection(StringBuilder svg, int x1, int y1, int x2, int y2, String label) {
        svg.append("<line x1=\"" + x1 + "\" y1=\"" + y1 + "\" x2=\"" + x2 + "\" y2=\"" + y2 + "\" ");
        svg.append("stroke=\"#666\" stroke-width=\"2\" stroke-dasharray=\"5,5\"/>\n");
        
        // Calcular punto medio para etiqueta
        int midX = (x1 + x2) / 2;
        int midY = (y1 + y2) / 2;
        
        svg.append("<rect x=\"" + (midX - 45) + "\" y=\"" + (midY - 10) + "\" ");
        svg.append("width=\"90\" height=\"16\" fill=\"white\" stroke=\"#999\" stroke-width=\"1\"/>\n");
        svg.append("<text x=\"" + midX + "\" y=\"" + (midY + 3) + "\" font-size=\"9\" ");
        svg.append("text-anchor=\"middle\" fill=\"#333\">" + label + "</text>\n");
    }
    
}