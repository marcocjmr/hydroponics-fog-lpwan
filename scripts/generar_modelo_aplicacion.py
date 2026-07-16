# -*- coding: utf-8 -*-
import matplotlib
matplotlib.use('Agg')
import matplotlib.pyplot as plt
from matplotlib.patches import FancyBboxPatch, Rectangle, Ellipse

fig, ax = plt.subplots(figsize=(16.5, 8))
ax.set_xlim(0, 100); ax.set_ylim(0, 52); ax.axis('off')
TITLE='#1f3864'; BORDER='#2e5395'; MOD='#dce6f1'; DEV='#f5e9d5'

# Bandas por nivel de la jerarquía
bands = [(1, 16.5, 'Capa de sensado\n(Nivel 3)', '#fbfbfb'),
         (17, 19, 'Gateway LPWAN\n(Nivel 2)', '#f4f6fa'),
         (36.5, 37.5, 'Nodo Fog — Centro / Ejido / Baños\n(Nivel 1)', '#eef2f8'),
         (74.5, 24.5, 'Nube\n(Nivel 0)', '#e8edf5')]
for x0, w, t, c in bands:
    ax.add_patch(Rectangle((x0, 1), w, 45, facecolor=c, edgecolor='#aab4c4', lw=1.0, ls='--', zorder=0))
    ax.text(x0 + w/2, 43.6, t, ha='center', va='center', fontsize=10.5, style='italic', color='#444444', zorder=1)

nodes = {}
def module(name, xc, yc, title, sub, w=13.5, h=7, fc=MOD, shape='box'):
    if shape == 'ell':
        ax.add_patch(Ellipse((xc, yc), w, h, facecolor=fc, edgecolor=BORDER, lw=1.6, zorder=3))
    else:
        ax.add_patch(FancyBboxPatch((xc-w/2, yc-h/2), w, h, boxstyle='round,pad=0.4,rounding_size=0.9',
                                    facecolor=fc, edgecolor=BORDER, lw=1.6, zorder=3))
    ax.text(xc, yc+1.1, title, ha='center', va='center', fontsize=10.5, fontweight='bold', color=TITLE, zorder=4)
    ax.text(xc, yc-1.5, sub, ha='center', va='center', fontsize=9, color='#333333', zorder=4)
    nodes[name] = (xc, yc, w, h)

module('sensor',  9, 33, 'Sensor', 'HYDRO_SENSOR\n(pH, EC, caudal…)', fc=DEV, shape='ell', w=14, h=9)
module('act',     9, 13, 'Actuator', 'HYDRO_ACTUATOR\n(bomba / alerta)', fc=DEV, shape='ell', w=14, h=9)
module('gw',     26.5, 33, 'sensor_gateway', 'AppModule · 10 MIPS')
module('filter', 45, 33, 'fog_filter', 'AppModule · 120 MIPS')
module('ana',    63, 33, 'local_analyzer', 'AppModule · 250 MIPS')
module('alert',  63, 13, 'alert_engine', 'AppModule · 100 MIPS')
module('cloud',  86.5, 33, 'cloud_storage', 'AppModule · 500 MIPS')

def edge(a, b, label, frac=None, dashed=False, dir='h'):
    x1,y1,w1,h1 = nodes[a]; x2,y2,w2,h2 = nodes[b]
    ls = (0,(4,3)) if dashed else 'solid'
    if dir=='h':
        p1=(x1+w1/2, y1); p2=(x2-w2/2, y2)
    elif dir=='v':
        p1=(x1, y1-h1/2); p2=(x2, y2+h2/2)
    else:  # left (retorno)
        p1=(x1-w1/2, y1); p2=(x2+w2/2, y2)
    ax.annotate('', xy=p2, xytext=p1, zorder=2,
        arrowprops=dict(arrowstyle='-|>,head_width=0.4,head_length=0.8', color=BORDER, lw=2.0, ls=ls, shrinkA=1, shrinkB=1))
    xm, ym = (p1[0]+p2[0])/2, (p1[1]+p2[1])/2
    txt = label + (f'\n(selectividad {frac})' if frac else '')
    off = 3.4 if dir!='left' else -3.4
    ax.text(xm, ym + off, txt, ha='center', va='center', fontsize=8.8, color='#1a1a2e', zorder=5,
            bbox=dict(boxstyle='round,pad=0.2', fc='white', ec='#bbbbbb', alpha=0.95))

edge('sensor','gw','SENSOR_DATA · 500 B')
edge('gw','filter','RAW_HYDRO_DATA', '1,0')
edge('filter','ana','FILTERED_HYDRO_DATA', '0,70')
edge('ana','alert','ANOMALY_EVENT', '0,10', dir='v')
edge('ana','cloud','AGGREGATED_DATA', '0,35', dashed=True)
edge('alert','act','ALERT_COMMAND (Tuple.DOWN)', '1,0', dir='left')

# Lazos
ax.plot([2.5,5.5],[7.2,7.2], color=BORDER, lw=2.0); 
ax.text(6.5, 7.2, 'AppLoop 1 — lazo de control cerrado: Sensor → sensor_gateway → fog_filter → local_analyzer → alert_engine → Actuator', fontsize=9.5, va='center', ha='left')
ax.plot([2.5,5.5],[4.2,4.2], color=BORDER, lw=2.0, ls=(0,(4,3)))
ax.text(6.5, 4.2, 'AppLoop 2 — lazo de monitoreo: Sensor → sensor_gateway → fog_filter → local_analyzer → cloud_storage', fontsize=9.5, va='center', ha='left')

ax.set_title('Modelado de la aplicación hidropónica en iFogSim2: módulos, aristas de tuplas y lazos de aplicación',
             fontsize=13.5, color=TITLE, fontweight='bold', pad=12)
fig.tight_layout()
fig.savefig('/sessions/gallant-compassionate-gauss/mnt/Resultados/figuras_julio15/L_modelo_aplicacion_ifogsim2.png', dpi=200, bbox_inches='tight')
print('OK')
