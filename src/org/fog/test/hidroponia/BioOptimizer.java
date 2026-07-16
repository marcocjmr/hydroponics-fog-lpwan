package org.fog.test.hidroponia;

import java.util.Random;

public class BioOptimizer {
    private static final int NUM_SENSORS = 24;
    private static final int NUM_GATEWAYS = 3;
    private static final int POP_SIZE = 50;
    private static final int ITERATIONS = 100;
    
    // Hyperparameters
    private static final double W = 0.7; // inertia
    private static final double C1 = 1.5; // cognitive constant
    private static final double C2 = 1.5; // social constant

    // System intervals mapping (8 sensors repeated for 3 systems)
    private static final double[] SENSOR_INTERVALS = {
        5.0,  // pH
        5.0,  // EC
        10.0, // TempAgua
        10.0, // Nivel
        15.0, // TempAmb
        15.0, // Humedad
        20.0, // Luz
        5.0   // Caudal
    };

    private static final double[] GW_AIR_LATENCY = {
        SimulationConfig.LORAWAN_LATENCY,
        SimulationConfig.SIGFOX_LATENCY,
        SimulationConfig.NBIOT_LATENCY
    };

    private static final double[] GW_BW = {
        SimulationConfig.LORAWAN_GW_UP_BW,
        SimulationConfig.SIGFOX_GW_UP_BW,
        SimulationConfig.NBIOT_GW_UP_BW
    };

    private static final double[] TUPLE_SIZES = {
        SimulationConfig.LORAWAN_TUPLE_SIZE,
        SimulationConfig.SIGFOX_TUPLE_SIZE,
        SimulationConfig.NBIOT_TUPLE_SIZE
    };

    private static final double BACKHAUL_LATENCY = SimulationConfig.GW_UPLINK_LATENCY;
    private static final double CPU_EXEC_DELAY = 0.35; // base CPU execution delay

    private final Random rand = new Random();

    public int[] optimize() {
        int[][] positions = new int[POP_SIZE][NUM_SENSORS];
        double[][] velocities = new double[POP_SIZE][NUM_SENSORS];
        int[][] pbests = new int[POP_SIZE][NUM_SENSORS];
        double[] pbestScores = new double[POP_SIZE];

        int[] gbest = new int[NUM_SENSORS];
        double gbestScore = Double.MAX_VALUE;

        // Initialize particles
        for (int p = 0; p < POP_SIZE; p++) {
            for (int s = 0; s < NUM_SENSORS; s++) {
                positions[p][s] = rand.nextInt(NUM_GATEWAYS);
                velocities[p][s] = (rand.nextDouble() * 2.0) - 1.0;
                pbests[p][s] = positions[p][s];
            }
            pbestScores[p] = evaluateFitness(positions[p]);
            if (pbestScores[p] < gbestScore) {
                gbestScore = pbestScores[p];
                System.arraycopy(positions[p], 0, gbest, 0, NUM_SENSORS);
            }
        }

        // Run PSO optimization loop
        for (int iter = 0; iter < ITERATIONS; iter++) {
            for (int p = 0; p < POP_SIZE; p++) {
                for (int s = 0; s < NUM_SENSORS; s++) {
                    double r1 = rand.nextDouble();
                    double r2 = rand.nextDouble();

                    velocities[p][s] = W * velocities[p][s] 
                                       + C1 * r1 * (pbests[p][s] - positions[p][s])
                                       + C2 * r2 * (gbest[s] - positions[p][s]);

                    // Update position
                    positions[p][s] = positions[p][s] + (int) Math.round(velocities[p][s]);

                    // Boundary checking
                    if (positions[p][s] < 0) {
                        positions[p][s] = 0;
                        velocities[p][s] = 0.0;
                    } else if (positions[p][s] >= NUM_GATEWAYS) {
                        positions[p][s] = NUM_GATEWAYS - 1;
                        velocities[p][s] = 0.0;
                    }
                }

                double fitness = evaluateFitness(positions[p]);
                if (fitness < pbestScores[p]) {
                    pbestScores[p] = fitness;
                    System.arraycopy(positions[p], 0, pbests[p], 0, NUM_SENSORS);
                }

                if (fitness < gbestScore) {
                    gbestScore = fitness;
                    System.arraycopy(positions[p], 0, gbest, 0, NUM_SENSORS);
                }
            }
        }

        return gbest;
    }

    private double evaluateFitness(int[] assignment) {
        double[] fogLoadMips = new double[NUM_GATEWAYS];
        boolean[] isFogSaturated = new boolean[NUM_GATEWAYS];

        // 1. Calculate CPU loads on the 3 Fog Nodes (each gateway maps to its local node)
        for (int s = 0; s < NUM_SENSORS; s++) {
            int gw = assignment[s];
            double interval = SENSOR_INTERVALS[s % 8];
            double tupleRate = 1.0 / interval;
            double mipsDemand = tupleRate * 1000.0; // 1000 MIPS per tuple
            fogLoadMips[gw] += mipsDemand;
        }

        // Check for node saturation (each Fog Node capacity = 2800 MIPS)
        for (int g = 0; g < NUM_GATEWAYS; g++) {
            if (fogLoadMips[g] > 2800.0) {
                isFogSaturated[g] = true;
            }
        }

        // 2. Calculate latency for each sensor
        double totalLatency = 0.0;
        for (int s = 0; s < NUM_SENSORS; s++) {
            int g = assignment[s];
            
            // Channel delays
            double airLatency = GW_AIR_LATENCY[g];
            double txDelay = TUPLE_SIZES[g] / GW_BW[g];
            
            // Loop delay calculation (RTT)
            double latency = 2 * airLatency + 2 * BACKHAUL_LATENCY + 2 * txDelay + CPU_EXEC_DELAY;
            
            // Add WAN latency penalty if the local Fog Node is saturated and VM migrates to Cloud
            if (isFogSaturated[g]) {
                latency += 200.0; // RTT cloud penalty (100 ms up + 100 ms down)
            }
            
            totalLatency += latency;
        }

        // Return average loop delay
        return totalLatency / NUM_SENSORS;
    }
}
