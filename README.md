# Hidroponía Fog LPWAN — iFogSim2

Modelado y evaluación del impacto de arquitecturas Cloud y Fog Computing sobre la latencia y el consumo energético en entornos IoT mediante iFogSim2.

Trabajo de titulación (Proyecto Técnico) — Ingeniería en Ciencias de la Computación, Universidad Politécnica Salesiana, Sede Cuenca, Ecuador (2026).

**Autor:** Marco Antonio Cajamarca Carangui · **Tutor:** Ing. Erwin Jairo Sacoto Cabrera, PhD

## Descripción

Simulación de una infraestructura jerárquica de Fog Computing para el monitoreo y control en tiempo real de sistemas hidropónicos urbanos en Cuenca, integrando tres tecnologías LPWAN (LoRaWAN, Sigfox y NB-IoT) y una política de selección de gateway bioinspirada basada en una función de aptitud multicriterio, comparada frente a las metaheurísticas ACO y PSO.

Resultados principales (30 sistemas, período de 60 s, 24 h simuladas):

| Tecnología | PDR (política bioinspirada) | Latencia | Autonomía |
|---|---|---|---|
| NB-IoT | 96,81 % | 2,46 s | 48 días |
| LoRaWAN | 91,25 % | 4,09 s | 156 días |
| Sigfox | 86,56 % | 7,31 s | 225 días |

## Estructura del repositorio

```
src/org/fog/test/hidroponia/   Código fuente Java (paquete iFogSim2)
resultados/datos/              CSV con las 54 combinaciones experimentales
resultados/logs/               Log de ejecución del motor de simulación
resultados/figuras/            Figuras generadas para el documento
scripts/                       Scripts Python de generación de figuras
```

### Clases principales

- `HidroponiaCuencaComparison.java` — **clase final de orquestación**: topología (Nube, 3 nodos Fog, 4 gateways, 30 sistemas), políticas Bioinspirada/ACO/PSO y motor de métricas.
- `SimulationConfig.java` — parámetros de dispositivos y canales LPWAN.
- `HidroponiaTopology.java` — construcción de la red y clustering de nodos Fog.
- `BioOptimizer.java` / `AntColonyOptimizer.java` — metaheurísticas PSO y ACO.
- `HidroponiaFase1.java` … `HidroponiaFase6.java` — desarrollo incremental documentado en la memoria (escenario mínimo → política bioinspirada).
- `HidroponiaCuenca.java`, `HidroponiaCuencaFogSimulation.java` — versiones intermedias del desarrollo.

## Ejecución

Este paquete se ejecuta sobre [iFogSim2](https://github.com/Cloudslab/iFogSim):

1. Clonar iFogSim2 e importarlo como proyecto Java (JDK 8+, Eclipse o IntelliJ).
2. Copiar la carpeta `src/org/fog/test/hidroponia/` dentro de `src/` del proyecto iFogSim2.
3. Ejecutar `HidroponiaCuencaComparison` (sin argumentos corre las 18 combinaciones tecnología × política × falla):

```
java org.fog.test.hidroponia.HidroponiaCuencaComparison [TECNOLOGIA] [POLITICA] [SISTEMAS] [PERIODO] [FALLA]
# Ejemplo: LORAWAN BIOINSPIRED 30 60 false
```

Los resultados se registran en consola (`RESULT_METRIC:...`) y se consolidaron en `resultados/datos/`.

## Reproducir las figuras

```
pip install matplotlib
python3 scripts/generar_figuras_resultados.py
```

## Licencia

El código de este repositorio se distribuye bajo licencia MIT (ver `LICENSE`). iFogSim2 y CloudSim conservan sus licencias respectivas.
