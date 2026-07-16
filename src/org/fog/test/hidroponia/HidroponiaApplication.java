package org.fog.test.hidroponia;

import org.fog.application.AppEdge;
import org.fog.application.AppLoop;
import org.fog.application.Application;
import org.fog.application.selectivity.FractionalSelectivity;
import org.fog.entities.Tuple;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class HidroponiaApplication {
    public static Application createApplication(String appId, int userId, int numSystems) {
        Application application = Application.createApplication(appId, userId);
        
        // 1. Añadir el módulo de control local que procesará las tuplas en el nodo Fog
        application.addAppModule("modulo_control_local", 20);
        
        List<AppLoop> loops = new ArrayList<>();
        
        // 2. Definir aristas, mapeos de tuplas y lazos para cada sistema hidropónico
        for (int i = 1; i <= numSystems; i++) {
            // Sensores (Tipos de tupla de entrada)
            String sensorPHType = "DATOS_PH_" + i;
            String sensorECType = "DATOS_EC_" + i;
            String sensorTempAguaType = "DATOS_TEMP_AGUA_" + i;
            String sensorNivelType = "DATOS_NIVEL_TANQUE_" + i;
            String sensorTempAmbType = "DATOS_TEMP_AMBIENTE_" + i;
            String sensorHumType = "DATOS_HUMEDAD_AMBIENTE_" + i;
            String sensorLuzType = "DATOS_LUMINOSIDAD_" + i;
            String sensorCaudalType = "DATOS_CAUDAL_" + i;
            
            // Actuadores (Tipos de destino de arista)
            String actuatorPHType = "CONTROL_PH_" + i;
            String actuatorECType = "CONTROL_EC_" + i;
            String actuatorCalentadorType = "CONTROL_CALENTADOR_" + i;
            String actuatorValvulaType = "CONTROL_VALVULA_" + i;
            String actuatorExtractorType = "CONTROL_EXTRACTOR_" + i;
            String actuatorHumType = "CONTROL_HUM_" + i;
            String actuatorLucesType = "CONTROL_LUCES_" + i;
            String actuatorAguaType = "CONTROL_AGUA_" + i;
            
            // Tipos de tupla de salida unívocos para evitar sobreescritura de tasas en el planificador
            String tuplePHOut = "CONTROL_PH_" + i;
            String tupleECOut = "CONTROL_EC_" + i;
            String tupleCalentadorOut = "CONTROL_CALENTADOR_" + i;
            String tupleValvulaOut = "CONTROL_VALVULA_" + i;
            String tupleExtractorOut = "CONTROL_EXTRACTOR_" + i;
            String tupleHumOut = "CONTROL_HUM_" + i;
            String tupleLucesOut = "CONTROL_LUCES_" + i;
            String tupleAguaOut = "CONTROL_AGUA_" + i;

            // Determinar tamaño de tupla heterogénea según tecnología de acceso del sistema
            double tupleSize = SimulationConfig.LORAWAN_TUPLE_SIZE;
            if (i == 2) {
                tupleSize = SimulationConfig.SIGFOX_TUPLE_SIZE;
            } else if (i == 3) {
                tupleSize = SimulationConfig.NBIOT_TUPLE_SIZE;
            }
            
            // --- ARISTAS DE ENTRADA (UP: SENSOR -> MODULE) ---
            application.addAppEdge(sensorPHType, "modulo_control_local", 1000, tupleSize, sensorPHType, Tuple.UP, AppEdge.SENSOR);
            application.addAppEdge(sensorECType, "modulo_control_local", 1000, tupleSize, sensorECType, Tuple.UP, AppEdge.SENSOR);
            application.addAppEdge(sensorTempAguaType, "modulo_control_local", 1000, tupleSize, sensorTempAguaType, Tuple.UP, AppEdge.SENSOR);
            application.addAppEdge(sensorNivelType, "modulo_control_local", 1000, tupleSize, sensorNivelType, Tuple.UP, AppEdge.SENSOR);
            application.addAppEdge(sensorTempAmbType, "modulo_control_local", 1000, tupleSize, sensorTempAmbType, Tuple.UP, AppEdge.SENSOR);
            application.addAppEdge(sensorHumType, "modulo_control_local", 1000, tupleSize, sensorHumType, Tuple.UP, AppEdge.SENSOR);
            application.addAppEdge(sensorLuzType, "modulo_control_local", 1000, tupleSize, sensorLuzType, Tuple.UP, AppEdge.SENSOR);
            application.addAppEdge(sensorCaudalType, "modulo_control_local", 1000, tupleSize, sensorCaudalType, Tuple.UP, AppEdge.SENSOR);
            
            // --- ARISTAS DE SALIDA (DOWN: MODULE -> ACTUATOR) ---
            application.addAppEdge("modulo_control_local", actuatorPHType, 1000, tupleSize, tuplePHOut, Tuple.DOWN, AppEdge.ACTUATOR);
            application.addAppEdge("modulo_control_local", actuatorECType, 1000, tupleSize, tupleECOut, Tuple.DOWN, AppEdge.ACTUATOR);
            application.addAppEdge("modulo_control_local", actuatorCalentadorType, 1000, tupleSize, tupleCalentadorOut, Tuple.DOWN, AppEdge.ACTUATOR);
            application.addAppEdge("modulo_control_local", actuatorValvulaType, 1000, tupleSize, tupleValvulaOut, Tuple.DOWN, AppEdge.ACTUATOR);
            application.addAppEdge("modulo_control_local", actuatorExtractorType, 1000, tupleSize, tupleExtractorOut, Tuple.DOWN, AppEdge.ACTUATOR);
            application.addAppEdge("modulo_control_local", actuatorHumType, 1000, tupleSize, tupleHumOut, Tuple.DOWN, AppEdge.ACTUATOR);
            application.addAppEdge("modulo_control_local", actuatorLucesType, 1000, tupleSize, tupleLucesOut, Tuple.DOWN, AppEdge.ACTUATOR);
            application.addAppEdge("modulo_control_local", actuatorAguaType, 1000, tupleSize, tupleAguaOut, Tuple.DOWN, AppEdge.ACTUATOR);
            
            // --- SELECTIVIDADES / TUPLE MAPPINGS ---
            application.addTupleMapping("modulo_control_local", sensorPHType, tuplePHOut, new FractionalSelectivity(1.0));
            application.addTupleMapping("modulo_control_local", sensorECType, tupleECOut, new FractionalSelectivity(1.0));
            application.addTupleMapping("modulo_control_local", sensorTempAguaType, tupleCalentadorOut, new FractionalSelectivity(1.0));
            application.addTupleMapping("modulo_control_local", sensorNivelType, tupleValvulaOut, new FractionalSelectivity(1.0));
            application.addTupleMapping("modulo_control_local", sensorTempAmbType, tupleExtractorOut, new FractionalSelectivity(1.0));
            application.addTupleMapping("modulo_control_local", sensorHumType, tupleHumOut, new FractionalSelectivity(1.0));
            application.addTupleMapping("modulo_control_local", sensorLuzType, tupleLucesOut, new FractionalSelectivity(1.0));
            application.addTupleMapping("modulo_control_local", sensorCaudalType, tupleAguaOut, new FractionalSelectivity(1.0));
            
            // --- LAZOS DE CONTROL (APP LOOPS) ---
            loops.add(new AppLoop(new ArrayList<>(Arrays.asList(sensorPHType, "modulo_control_local", tuplePHOut))));
            loops.add(new AppLoop(new ArrayList<>(Arrays.asList(sensorECType, "modulo_control_local", tupleECOut))));
            loops.add(new AppLoop(new ArrayList<>(Arrays.asList(sensorTempAguaType, "modulo_control_local", tupleCalentadorOut))));
            loops.add(new AppLoop(new ArrayList<>(Arrays.asList(sensorNivelType, "modulo_control_local", tupleValvulaOut))));
            loops.add(new AppLoop(new ArrayList<>(Arrays.asList(sensorTempAmbType, "modulo_control_local", tupleExtractorOut))));
            loops.add(new AppLoop(new ArrayList<>(Arrays.asList(sensorHumType, "modulo_control_local", tupleHumOut))));
            loops.add(new AppLoop(new ArrayList<>(Arrays.asList(sensorLuzType, "modulo_control_local", tupleLucesOut))));
            loops.add(new AppLoop(new ArrayList<>(Arrays.asList(sensorCaudalType, "modulo_control_local", tupleAguaOut))));
        }
        
        application.setLoops(loops);
        
        return application;
    }
}
