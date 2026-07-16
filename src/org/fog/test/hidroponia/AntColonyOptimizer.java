package org.fog.test.hidroponia;

import java.util.Random;

public class AntColonyOptimizer {
    private static final int NUM_SENSORS = 24;
    private static final int NUM_GATEWAYS = 3;
    private static final int NUM_ANTS = 20;
    private static final int ITERATIONS = 100;
    
    // ACO Parameters
    private static final double ALPHA = 1.0;  // Pheromone importance
    private static final double BETA = 2.0;   // Heuristic importance
    private static final double RHO = 0.1;    // Pheromone evaporation rate
    private static final double Q = 100.0;    // Pheromone deposit amount
    private static final double MIN_PHEROMONE = 0.01;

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
    private static final double CPU_EXEC_DELAY = 0.35;

    private final double[][] pheromones = new double[NUM_SENSORS][NUM_GATEWAYS];
    private final double[][] visibility = new double[NUM_SENSORS][NUM_GATEWAYS];
    private final Random rand = new Random();

    public AntColonyOptimizer() {
        // Initialize pheromones and visibility heuristics
        for (int s = 0; s < NUM_SENSORS; s++) {
            for (int g = 0; g < NUM_GATEWAYS; g++) {
                pheromones[s][g] = 1.0;
                // Visibility is inversely proportional to static gateway delay
                double airLat = GW_AIR_LATENCY[g];
                visibility[s][g] = 1.0 / airLat;
            }
        }
    }

    public int[] optimize() {
        int[] gbest = new int[NUM_SENSORS];
        double gbestScore = Double.MAX_VALUE;

        for (int iter = 0; iter < ITERATIONS; iter++) {
            int[][] antSolutions = new int[NUM_ANTS][NUM_SENSORS];
            double[] antScores = new double[NUM_ANTS];

            int bestAntIdx = -1;
            double bestIterScore = Double.MAX_VALUE;

            // 1. Ants build solutions probabilistically
            for (int a = 0; a < NUM_ANTS; a++) {
                for (int s = 0; s < NUM_SENSORS; s++) {
                    antSolutions[a][s] = selectGateway(s);
                }
                
                // Evaluate solution
                antScores[a] = evaluateFitness(antSolutions[a]);

                if (antScores[a] < bestIterScore) {
                    bestIterScore = antScores[a];
                    bestAntIdx = a;
                }
            }

            // Update global best
            if (bestIterScore < gbestScore) {
                gbestScore = bestIterScore;
                System.arraycopy(antSolutions[bestAntIdx], 0, gbest, 0, NUM_SENSORS);
            }

            // 2. Evaporate pheromones
            for (int s = 0; s < NUM_SENSORS; s++) {
                for (int g = 0; g < NUM_GATEWAYS; g++) {
                    pheromones[s][g] = (1.0 - RHO) * pheromones[s][g];
                    if (pheromones[s][g] < MIN_PHEROMONE) {
                        pheromones[s][g] = MIN_PHEROMONE;
                    }
                }
            }

            // 3. Deposit pheromones (best ant of the iteration deposits)
            if (bestAntIdx != -1) {
                int[] bestIterationSol = antSolutions[bestAntIdx];
                double depositAmount = Q / bestIterScore;
                for (int s = 0; s < NUM_SENSORS; s++) {
                    int gw = bestIterationSol[s];
                    pheromones[s][gw] += depositAmount;
                }
            }
        }

        return gbest;
    }

    private int selectGateway(int sensorIdx) {
        double[] probs = new double[NUM_GATEWAYS];
        double sum = 0.0;

        for (int g = 0; g < NUM_GATEWAYS; g++) {
            double pheroPart = Math.pow(pheromones[sensorIdx][g], ALPHA);
            double heuristicPart = Math.pow(visibility[sensorIdx][g], BETA);
            probs[g] = pheroPart * heuristicPart;
            sum += probs[g];
        }

        // Generate probability cumulative distribution and pick
        double r = rand.nextDouble() * sum;
        double currentSum = 0.0;
        for (int g = 0; g < NUM_GATEWAYS; g++) {
            currentSum += probs[g];
            if (r <= currentSum) {
                return g;
            }
        }
        return NUM_GATEWAYS - 1;
    }

    private double evaluateFitness(int[] assignment) {
        double[] fogLoadMips = new double[NUM_GATEWAYS];
        boolean[] isFogSaturated = new boolean[NUM_GATEWAYS];

        // 1. Calculate CPU loads on the 3 Fog Nodes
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
            
            // Add WAN latency penalty if local Fog Node is saturated
            if (isFogSaturated[g]) {
                latency += 200.0; // RTT cloud penalty (100 ms up + 100 ms down)
            }
            
            totalLatency += latency;
        }

        // Return average loop delay
        return totalLatency / NUM_SENSORS;
    }
}
