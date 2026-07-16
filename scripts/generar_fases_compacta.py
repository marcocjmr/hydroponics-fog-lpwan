# -*- coding: utf-8 -*-
import matplotlib
matplotlib.use('Agg')
import matplotlib.pyplot as plt
from matplotlib.patches import FancyBboxPatch

fig, ax = plt.subplots(figsize=(16.5, 7.2))
ax.set_xlim(0, 100); ax.set_ylim(0, 44); ax.axis('off')

TITLE = '#1f3864'; BORDER = '#2e5395'
FILLS = ['#e9f0f8', '#dfe9f5', '#d5e2f2', '#cbdcef', '#c1d5ec', '#b7cfe9']

fases = [
    ("Fase 1 · Escenario mínimo",
     "1 sistema hidropónico · 2 sensores (pH,\ntemp. del agua) · 1 actuador (bomba) ·\n1 gateway · 1 nodo Fog (2 800 MIPS).\nLazo de control local ≈ 31 ms."),
    ("Fase 2 · Variables completas",
     "8 variables del sistema real (pH, EC,\ntemp. agua, nivel, temp. y humedad\nambiente, luminosidad, caudal) con 7\nactuadores lógicos. Estable ≈ 29–34 ms."),
    ("Fase 3 · Multi-sistema y sobrecarga",
     "3 sistemas concurrentes (24 sensores,\n21 actuadores). Demanda de 2 950 MIPS\n> 2 800 MIPS → migración a la Nube:\n+200 ms de WAN RTT (≈ 450 ms)."),
    ("Fase 4 · Red Fog multi-nodo en clúster",
     "3 nodos Fog (Centro, Ejido y Baños) en\nclúster mesh (2 ms inter-nodo), cada\nsistema en su nodo más cercano (35 %\nde carga). Retorno al borde: ≈ 31 ms."),
    ("Fase 5 · LPWAN heterogéneas",
     "3 gateways heterogéneos: LoRaWAN,\nSigfox y NB-IoT (ancho de banda, trama\ny latencia física). Lazos: LoRaWAN ≈ 31 ms,\nNB-IoT ≈ 210 ms, Sigfox ≈ 1 010 ms."),
    ("Fase 6 · Política bioinspirada",
     "selectBioInspiredGateway: función de\naptitud multicriterio (RSSI, SNR, PDR,\nestabilidad, energía, CPU) para la\nasociación dinámica sensor–gateway."),
]

W, H = 28, 15
XS = [3, 36, 69]; YS = [26, 4]   # fila superior / inferior (y del borde inferior)

def caja(i, x, y):
    t, cuerpo = fases[i]
    ax.add_patch(FancyBboxPatch((x, y), W, H, boxstyle='round,pad=0.55,rounding_size=1.2',
                                facecolor=FILLS[i], edgecolor=BORDER, lw=1.8, zorder=2))
    ax.text(x + W/2, y + H - 1.9, t, ha='center', va='center', fontsize=12.5, fontweight='bold', color=TITLE, zorder=3)
    ax.plot([x+1.5, x+W-1.5], [y+H-3.6, y+H-3.6], color=BORDER, lw=0.9, alpha=0.55, zorder=3)
    ax.text(x + W/2, y + (H-3.6)/2 - 0.1, cuerpo, ha='center', va='center', fontsize=10.3, color='#1a1a2e', linespacing=1.45, zorder=3)

for c in range(3): caja(c, XS[c], YS[0])
for c in range(3): caja(3+c, XS[c], YS[1])

def flecha(p1, p2, conn='arc3,rad=0'):
    ax.annotate('', xy=p2, xytext=p1,
        arrowprops=dict(arrowstyle='-|>,head_width=0.45,head_length=0.9', color=BORDER, lw=2.4,
                        connectionstyle=conn, shrinkA=0, shrinkB=0), zorder=1)

fy1 = YS[0] + H/2
flecha((XS[0]+W+0.7, fy1), (XS[1]-0.7, fy1))
flecha((XS[1]+W+0.7, fy1), (XS[2]-0.7, fy1))
fy2 = YS[1] + H/2
flecha((XS[0]+W+0.7, fy2), (XS[1]-0.7, fy2))
flecha((XS[1]+W+0.7, fy2), (XS[2]-0.7, fy2))
# Fase 3 (arriba derecha) -> Fase 4 (abajo izquierda): bajada, cruce y entrada vertical
x3 = XS[2] + W/2; x4 = XS[0] + W/2; ymid = (YS[0] + YS[1] + H) / 2
ax.plot([x3, x3, x4], [YS[0]-0.6, ymid, ymid], color=BORDER, lw=2.4, zorder=1, solid_capstyle='round')
ax.annotate('', xy=(x4, YS[1]+H+0.6), xytext=(x4, ymid),
    arrowprops=dict(arrowstyle='-|>,head_width=0.45,head_length=0.9', color=BORDER, lw=2.4, shrinkA=0, shrinkB=0), zorder=1)

fig.tight_layout()
fig.savefig('/sessions/gallant-compassionate-gauss/mnt/Resultados/figuras_julio15/Figura2_fases_compacta.png', dpi=200, bbox_inches='tight')
print('OK')
