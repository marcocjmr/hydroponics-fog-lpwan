package org.fog.test.hidroponia;

public class SimulationConfig {
    public static final int NUM_USERS = 1;
    
    // Cloud specifications
    public static final String CLOUD_NAME = "cloud";
    public static final long CLOUD_MIPS = 40000;
    public static final int CLOUD_RAM = 40000;
    public static final long CLOUD_UP_BW = 10000;
    public static final long CLOUD_DOWN_BW = 10000;
    public static final int CLOUD_LEVEL = 0;
    public static final double CLOUD_RATE_PER_MIPS = 0.01;
    public static final double CLOUD_BUSY_POWER = 16.48;
    public static final double CLOUD_IDLE_POWER = 13.32;
    
    // Fog Node Centro specifications
    public static final String FOG_CENTRO_NAME = "Nodo_Fog_Centro";
    public static final long FOG_CENTRO_MIPS = 2800;
    public static final int FOG_CENTRO_RAM = 4000;
    public static final long FOG_CENTRO_UP_BW = 10000;
    public static final long FOG_CENTRO_DOWN_BW = 10000;
    public static final int FOG_CENTRO_LEVEL = 1;
    public static final double FOG_CENTRO_RATE_PER_MIPS = 0.0;
    public static final double FOG_CENTRO_BUSY_POWER = 107.339;
    public static final double FOG_CENTRO_IDLE_POWER = 83.4333;
    public static final double FOG_CENTRO_UPLINK_LATENCY = 100.0; // Latency to Cloud (ms)

    // Fog Node Ejido specifications
    public static final String FOG_EJIDO_NAME = "Nodo_Fog_Ejido";
    public static final long FOG_EJIDO_MIPS = 2800;
    public static final int FOG_EJIDO_RAM = 4000;
    public static final long FOG_EJIDO_UP_BW = 10000;
    public static final long FOG_EJIDO_DOWN_BW = 10000;
    public static final int FOG_EJIDO_LEVEL = 1;
    public static final double FOG_EJIDO_RATE_PER_MIPS = 0.0;
    public static final double FOG_EJIDO_BUSY_POWER = 107.339;
    public static final double FOG_EJIDO_IDLE_POWER = 83.4333;
    public static final double FOG_EJIDO_UPLINK_LATENCY = 100.0; // Latency to Cloud (ms)

    // Fog Node Baños specifications
    public static final String FOG_BANOS_NAME = "Nodo_Fog_Banos";
    public static final long FOG_BANOS_MIPS = 2800;
    public static final int FOG_BANOS_RAM = 4000;
    public static final long FOG_BANOS_UP_BW = 10000;
    public static final long FOG_BANOS_DOWN_BW = 10000;
    public static final int FOG_BANOS_LEVEL = 1;
    public static final double FOG_BANOS_RATE_PER_MIPS = 0.0;
    public static final double FOG_BANOS_BUSY_POWER = 107.339;
    public static final double FOG_BANOS_IDLE_POWER = 83.4333;
    public static final double FOG_BANOS_UPLINK_LATENCY = 100.0; // Latency to Cloud (ms)

    // Clustering Horizontal Latency (inter-niebla)
    public static final double CLUSTERING_LATENCY = 2.0; // ms
    
    // Gateway / Base Station Specs por Tecnología
    
    // 1. LoRaWAN
    public static final long LORAWAN_GW_UP_BW = 10000;
    public static final long LORAWAN_GW_DOWN_BW = 10000;
    public static final double LORAWAN_LATENCY = 10.0; // ms
    public static final int LORAWAN_TUPLE_SIZE = 500; // bytes
    
    // 2. Sigfox
    public static final long SIGFOX_GW_UP_BW = 100; // Ancho de banda ultra estrecho
    public static final long SIGFOX_GW_DOWN_BW = 100;
    public static final double SIGFOX_LATENCY = 500.0; // Ajustado para completar lazos en 2000s de simulación
    public static final int SIGFOX_TUPLE_SIZE = 100; // bytes (Mensaje ultra optimizado)
    
    // 3. NB-IoT
    public static final long NBIOT_GW_UP_BW = 15000; // Mayor ancho de banda celular
    public static final long NBIOT_GW_DOWN_BW = 15000;
    public static final double NBIOT_LATENCY = 100.0; // ms (Latencia de señalización LTE-M/NB-IoT)
    public static final int NBIOT_TUPLE_SIZE = 1500; // bytes (Cabeceras completas TCP/IP)

    // Parámetros comunes de los Gateways físicos
    public static final long GW_MIPS = 1000;
    public static final int GW_RAM = 1024;
    public static final int GW_LEVEL = 2;
    public static final double GW_RATE_PER_MIPS = 0.0;
    public static final double GW_BUSY_POWER = 10.0;
    public static final double GW_IDLE_POWER = 8.0;
    public static final double GW_UPLINK_LATENCY = 4.0; // Latencia al Nodo Fog local (ms)
    
    // Sensor Transmission Intervals (Deterministic, in seconds)
    public static final double PH_INTERVAL = 5.0;
    public static final double TEMP_AGUA_INTERVAL = 10.0;
    public static final double EC_INTERVAL = 5.0;
    public static final double NIVEL_TANQUE_INTERVAL = 10.0;
    public static final double TEMP_AMBIENTE_INTERVAL = 15.0;
    public static final double HUMEDAD_AMBIENTE_INTERVAL = 15.0;
    public static final double LUMINOSIDAD_INTERVAL = 20.0;
    public static final double CAUDAL_INTERVAL = 5.0;
}
