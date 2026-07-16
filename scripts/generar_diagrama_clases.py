# -*- coding: utf-8 -*-
import matplotlib
matplotlib.use('Agg')
import matplotlib.pyplot as plt
from matplotlib.patches import FancyBboxPatch, Rectangle

fig, ax = plt.subplots(figsize=(14, 11))
ax.set_xlim(0, 100); ax.set_ylim(0, 79); ax.axis('off')
OWN = '#dce6f1'; FW = '#ececec'; EDGE = '#222222'

boxes = {}
def draw_class(name, xc, ytop, title, attrs, meths, color, w=21):
    lh = 1.55; pad = 0.9
    tlines = title.split('\n'); h_title = 2.4 + 1.8*(len(tlines)-1)
    h_attr = len(attrs)*lh + (pad if attrs else 0)
    h_meth = len(meths)*lh + (pad if meths else 0)
    h = h_title + h_attr + h_meth + 0.6
    x0 = xc - w/2; y0 = ytop - h
    ax.add_patch(Rectangle((x0, y0), w, h, facecolor=color, edgecolor=EDGE, lw=1.3, zorder=3))
    for i, t in enumerate(tlines):
        ax.text(xc, ytop - 1.3 - 1.8*i, t, ha='center', va='center', fontsize=10.5, fontweight='bold', zorder=4)
    y = ytop - h_title
    if attrs:
        ax.plot([x0, x0+w], [y, y], color=EDGE, lw=1.0, zorder=4)
        for i, a in enumerate(attrs):
            ax.text(x0+0.8, y - pad/2 - lh*(i+0.5), a, ha='left', va='center', fontsize=9.2, zorder=4)
        y -= h_attr
    if meths:
        ax.plot([x0, x0+w], [y, y], color=EDGE, lw=1.0, zorder=4)
        for i, m in enumerate(meths):
            ax.text(x0+0.8, y - pad/2 - lh*(i+0.5), m, ha='left', va='center', fontsize=9.2, zorder=4)
    boxes[name] = dict(x0=x0, x1=x0+w, y0=y0, y1=ytop, xc=xc)

# zonas
ax.add_patch(FancyBboxPatch((1.2, 24.2), 97.6, 53.1, boxstyle='round,pad=0.5', facecolor='none', edgecolor='#555555', lw=1.2, zorder=1))
ax.text(3, 76.0, 'Paquete org.fog.test.hidroponia (implementación propia)', fontsize=11, style='italic', color='#333333', zorder=2)
ax.add_patch(FancyBboxPatch((1.2, 1.2), 97.6, 21.8, boxstyle='round,pad=0.5', facecolor='#f8f8f8', edgecolor='#777777', lw=1.2, ls='--', zorder=1))
ax.text(97, 21.6, 'Framework iFogSim2 (org.fog)', fontsize=11, style='italic', color='#333333', ha='right', zorder=2)

# clases propias
draw_class('Main', 50, 74, 'HidroponiaCuencaComparison',
    ['NUM_HYDRO_SYSTEMS = 30', 'NUM_GATEWAYS = 4 · NUM_FOG_NODES = 3'],
    ['runScenario()', 'createPhysicalTopology()', 'createApplication()', 'selectBioInspiredGateway()', 'estimateScenarioMetrics()'], OWN, w=27)
draw_class('Config', 12, 55.5, 'SimulationConfig', ['parámetros Cloud / Fog / GW', 'parámetros LPWAN'], [], OWN, w=20)
draw_class('Enums', 37.5, 55.5, '«enum» RadioTechnology\n«enum» GatewayPolicy', ['LORAWAN · SIGFOX · NBIOT', 'BIOINSPIRED · ACO · PSO'], [], OWN, w=24)
draw_class('GwCand', 64, 55.5, 'GatewayCandidate', ['device, index, x, y', 'load, stability'], [], OWN)
draw_class('Metrics', 87, 55.5, 'SimulationMetrics', ['pdr, latencia, energía, batería', 'AoI, retransmisiones, costos'], [], OWN, w=20)
draw_class('ACO', 13.5, 42, 'AntColonyOptimizer', ['matriz de feromonas τ'], ['optimize() : int[]'], OWN, w=20)
draw_class('PSO', 39.5, 42, 'ParticleSwarmOptimizer', ['posición X, velocidad V'], ['optimize() : int[]'], OWN, w=20)
draw_class('Ant', 13.5, 31.8, 'Ant', ['solución de asignación', 'fitness · ruleta de selección'], [], OWN, w=20)

# framework
draw_class('FogDevice', 13.5, 19.5, 'FogDevice', ['mips, ram, upBw, downBw', 'uplinkLatency, powerModel'], [], FW)
draw_class('Sensor', 37, 19.5, 'Sensor', ['tupleType, distribution', 'gatewayDeviceId, latency'], [], FW)
draw_class('Actuator', 59.5, 19.5, 'Actuator', ['actuatorType', 'gatewayDeviceId'], [], FW, w=17)
draw_class('Controller', 86, 19.5, 'Controller', [], ['submitApplication()'], FW, w=18)
draw_class('Application', 48, 10, 'Application', [], ['addAppModule() · addAppEdge()', 'addTupleMapping()'], FW, w=24)
draw_class('AppLoop', 76, 10, 'AppLoop', ['lazo Sense–Process–Act'], [], FW, w=19)

def route(pts, dashed=False, comp=False):
    ls = (0, (5, 4)) if dashed else 'solid'
    xs = [p[0] for p in pts]; ys = [p[1] for p in pts]
    ax.plot(xs[:-1], ys[:-1], color=EDGE, lw=1.3, ls=ls, zorder=2, solid_capstyle='round')
    ax.annotate('', xy=pts[-1], xytext=pts[-2], zorder=2,
        arrowprops=dict(arrowstyle='-|>', color=EDGE, lw=1.3, ls=ls, shrinkA=0, shrinkB=1))
    if comp:
        ax.plot([pts[0][0]], [pts[0][1]-0.55], marker='D', ms=8, color='white', markeredgecolor=EDGE, zorder=5)

def lab(x, y, t, rot=0, fs=8.8):
    ax.text(x, y, t, fontsize=fs, ha='center', va='center', rotation=rot, zorder=6,
            bbox=dict(boxstyle='round,pad=0.15', fc='white', ec='none', alpha=0.92))

MB = boxes['Main']['y0']  # 58.35
route([(boxes['Main']['x0'], 63.5), (12, 63.5), (12, 55.5)], dashed=True); lab(24, 64.6, 'lee parámetros')
route([(38.6, MB), (38.6, 55.5)], dashed=True); lab(40.2, 57.1, 'usa')
route([(37.0, MB), (37.0, 57.4), (24.1, 57.4), (24.1, 44.7), (13.5, 44.7), (13.5, 42)]); lab(19, 45.9, 'invoca')
route([(43, MB), (43, 57.0), (50.8, 57.0), (50.8, 44.6), (39.5, 44.6), (39.5, 42)]); lab(45, 45.7, 'invoca')
route([(58, MB), (58, 56.7), (64, 56.7), (64, 55.5)], comp=True); lab(61, 56.0, 'gestiona 4')
route([(62.5, MB), (62.5, 57.5), (87, 57.5), (87, 55.5)], dashed=True); lab(80, 58.3, 'produce')
route([(13.5, boxes['ACO']['y0']), (13.5, 31.8)], comp=True); lab(15.4, 33.1, '1..*')
route([(55, boxes['GwCand']['y0']), (55, 21.0), (16.5, 21.0), (16.5, 19.5)], dashed=True); lab(46, 21.9, 'referencia')
route([(37.8, MB), (37.8, 57.8), (24.9, 57.8), (24.9, 22.4), (13.5, 22.4), (13.5, 19.5)]); lab(26.2, 34, '1 Cloud · 3 Fog · 4 GW', rot=90)
route([(51.6, MB), (51.6, 26.0), (37, 26.0), (37, 19.5)]); lab(44, 26.9, 'instancia 30')
route([(61.5, MB), (61.5, 58.05), (75.6, 58.05), (75.6, 26.8), (59.5, 26.8), (59.5, 19.5)]); lab(68.5, 27.7, 'instancia 30')
route([(boxes['Main']['x1'], 63.5), (98.15, 63.5), (98.15, 26.2), (86, 26.2), (86, 19.5)]); lab(81, 64.6, 'lanza simulación')
route([(50.0, MB), (50.0, 10)]); lab(48.9, 31.5, 'define módulos y aristas', rot=90, fs=8.5)
route([(boxes['Application']['x1'], 7.0), (boxes['AppLoop']['x0'], 7.0)], comp=True)
ax.plot([boxes['Application']['x1']+0.55], [7.0], marker='D', ms=8, color='white', markeredgecolor=EDGE, zorder=5)
lab(63.2, 8.1, 'contiene 2')

fig.tight_layout()
fig.savefig('/sessions/gallant-compassionate-gauss/mnt/Resultados/figuras_julio15/K_diagrama_clases.png', dpi=200, bbox_inches='tight')
print('OK')
