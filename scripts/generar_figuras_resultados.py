# -*- coding: utf-8 -*-
import csv, numpy as np
import matplotlib
matplotlib.use('Agg')
import matplotlib.pyplot as plt

OUT = '/sessions/gallant-compassionate-gauss/mnt/Resultados/figuras_julio15/'
CSV = '/sessions/gallant-compassionate-gauss/mnt/Resultados/junio21/datos/resultados_finales_completo.csv'

rows = list(csv.DictReader(open(CSV)))
def get(tech, pol, scale, period, failure):
    for r in rows:
        if (r['Technology']==tech and r['Policy']==pol and int(r['Scale'])==scale
            and float(r['Period'])==period and r['Failure']==failure):
            return r
    raise KeyError((tech,pol,scale,period,failure))

plt.rcParams.update({'font.size': 13, 'axes.titlesize': 16, 'axes.labelsize': 14})
GRAYS = ['#3a3a3a', '#8a8a8a', '#d4d4d4']
DPI = 200; FIGSIZE = (16.5, 9)

# ---------- G: Escalabilidad (Tabla 7.3) ----------
scales = [12, 30, 60]
d = [get('LORAWAN','BIOINSPIRED',s,60.0,'false') for s in scales]
retx = [float(r['Retransmissions']) for r in d]
traf = [float(r['CloudTraffic']) for r in d]
pdr  = [float(r['PDR'])*100 for r in d]
lat  = [float(r['Latency']) for r in d]

fig, (a1, a2) = plt.subplots(1, 2, figsize=FIGSIZE)
a1b = a1.twinx()
l1, = a1.plot(scales, retx, 'o-', color='#3a3a3a', lw=2.5, ms=9, label='Retransmisiones')
l2, = a1b.plot(scales, traf, 's--', color='#8a8a8a', lw=2.5, ms=9, label='Tráfico a la nube (KB)')
a1.set_xlabel('Sistemas hidropónicos'); a1.set_ylabel('Retransmisiones por día')
a1b.set_ylabel('Tráfico a la nube (KB/día)')
a1.set_title('(a) Crecimiento lineal de las variables agregadas')
a1.set_xticks(scales); a1.grid(axis='y', ls='--', alpha=0.6)
for x,y in zip(scales,retx): a1.annotate(f'{y:,.0f}'.replace(',',' '), (x,y), textcoords='offset points', xytext=(-2,12), ha='center')
for x,y in zip(scales,traf): a1b.annotate(f'{y:,.0f}'.replace(',',' '), (x,y), textcoords='offset points', xytext=(2,-20), ha='center', color='#5a5a5a')
a1.set_ylim(0, 1800); a1b.set_ylim(0, 42000)
a1.legend(handles=[l1,l2], loc='upper left')

a2b = a2.twinx()
l3, = a2.plot(scales, pdr, 'o-', color='#3a3a3a', lw=2.5, ms=9, label='PDR (%)')
l4, = a2b.plot(scales, lat, 's--', color='#8a8a8a', lw=2.5, ms=9, label='Latencia (s)')
a2.set_xlabel('Sistemas hidropónicos'); a2.set_ylabel('PDR (%)'); a2b.set_ylabel('Latencia (s)')
a2.set_ylim(85, 95); a2b.set_ylim(3.5, 4.5)
a2.set_title('(b) Estabilidad de las métricas por nodo')
a2.set_xticks(scales); a2.grid(axis='y', ls='--', alpha=0.6)
for x,y in zip(scales,pdr): a2.annotate(f'{y:.2f}', (x,y), textcoords='offset points', xytext=(0,10), ha='center')
for x,y in zip(scales,lat): a2b.annotate(f'{y:.2f}', (x,y), textcoords='offset points', xytext=(0,-18), ha='center', color='#5a5a5a')
a2.legend(handles=[l3,l4], loc='upper left')
fig.suptitle('Escalabilidad de la infraestructura (LoRaWAN, política bioinspirada, período de 60 s)', y=0.98)
fig.tight_layout(rect=[0,0,1,0.95])
fig.savefig(OUT+'G_escalabilidad.png', dpi=DPI); plt.close(fig)

# ---------- H: Período de sensado (Tabla 7.4) ----------
periods = [30.0, 60.0, 300.0]
d = [get('LORAWAN','BIOINSPIRED',30,p,'false') for p in periods]
bat = [float(r['Battery']) for r in d]
aoi = [float(r['AoI']) for r in d]
ene = [float(r['Energy']) for r in d]

fig, ax = plt.subplots(figsize=FIGSIZE)
x = np.arange(3)
b = ax.bar(x, bat, 0.5, color=GRAYS[2], edgecolor='black', label='Autonomía de batería (días)')
ax.set_ylabel('Autonomía de batería (días)')
ax.set_xticks(x); ax.set_xticklabels(['30 s', '60 s', '300 s'])
ax.set_xlabel('Período de sensado')
for xi, yi, e in zip(x, bat, ene):
    ax.annotate(f'{yi:,.1f} días\n({e:,.1f} J)'.replace(',',' '), (xi, yi/2), ha='center', va='center',
                bbox=dict(boxstyle='round,pad=0.3', fc='white', ec='#999999'))
ax2 = ax.twinx()
l, = ax2.plot(x, aoi, 'o--', color='#3a3a3a', lw=2.5, ms=10, label='AoI (s)')
ax2.set_ylabel('Age of Information (s)')
for xi, yi in zip(x, aoi):
    ax2.annotate(f'{yi:.1f} s', (xi, yi), textcoords='offset points', xytext=(0,16), ha='center', color='#3a3a3a', fontweight='bold')
ax.set_ylim(0, max(bat)*1.25); ax2.set_ylim(0, max(aoi)*1.25)
ax.grid(axis='y', ls='--', alpha=0.6)
ax.set_title('Compromiso entre autonomía energética y frescura de la información\n(LoRaWAN, política bioinspirada, 30 sistemas)')
h1,_ = ax.get_legend_handles_labels(); ax.legend(handles=[b, l], loc='upper left')
fig.tight_layout(); fig.savefig(OUT+'H_periodo_sensado.png', dpi=DPI); plt.close(fig)

# ---------- I: Resiliencia (Tabla 7.5) ----------
techs = ['LORAWAN','SIGFOX','NBIOT']; labels = ['LoRaWAN','Sigfox','NB-IoT']
pn = [float(get(t,'BIOINSPIRED',30,60.0,'false')['PDR'])*100 for t in techs]
pf = [float(get(t,'BIOINSPIRED',30,60.0,'true' )['PDR'])*100 for t in techs]
fig, ax = plt.subplots(figsize=FIGSIZE)
x = np.arange(3); w = 0.35
b1 = ax.bar(x-w/2, pn, w, color=GRAYS[0], edgecolor='black', label='Operación normal')
b2 = ax.bar(x+w/2, pf, w, color=GRAYS[2], edgecolor='black', label='Con falla de gateway')
for xi, n, f in zip(x, pn, pf):
    ax.annotate(f'{n:.2f}', (xi-w/2, n), textcoords='offset points', xytext=(0,6), ha='center')
    ax.annotate(f'{f:.2f}', (xi+w/2, f), textcoords='offset points', xytext=(0,6), ha='center')
    ax.annotate(f'Δ = {f-n:+.2f} pp', (xi, min(n,f)-4), ha='center', fontsize=13, fontweight='bold', bbox=dict(boxstyle='round,pad=0.3', fc='white', ec='#999999'))
ax.set_xticks(x); ax.set_xticklabels(labels); ax.set_ylabel('PDR (%)'); ax.set_ylim(75, 100)
ax.grid(axis='y', ls='--', alpha=0.6); ax.legend(loc='upper left')
ax.set_title('Resiliencia ante la caída de un gateway (política bioinspirada, 30 sistemas, 60 s)')
fig.tight_layout(); fig.savefig(OUT+'I_resiliencia.png', dpi=DPI); plt.close(fig)

# ---------- J: Radar comparativo ----------
metrics = ['PDR', 'Rapidez\n(1/latencia)', 'Eficiencia\nenergética', 'Autonomía\nde batería', 'Economía\n(1/costo)']
raw = {}
for t in techs:
    r = get(t,'BIOINSPIRED',30,60.0,'false')
    cost = float(r['PDR'])*0  # placeholder
    raw[t] = [float(r['PDR']), 1/float(r['Latency']), 1/float(r['Energy']), float(r['Battery']), None]
# costo total desde CSV aco file (mismos valores) -> usar columnas del completo? no tiene costo; usar tabla 7.2
costos = {'LORAWAN':0.0970, 'SIGFOX':0.3970, 'NBIOT':0.2141}
for t in techs: raw[t][4] = 1/costos[t]
vals = np.array([raw[t] for t in techs], dtype=float)
vals = vals / vals.max(axis=0)  # normalizar por máximo
ang = np.linspace(0, 2*np.pi, len(metrics), endpoint=False).tolist(); ang += ang[:1]
fig, ax = plt.subplots(figsize=(11,10), subplot_kw=dict(polar=True))
styles = [('#3a3a3a','-','o'), ('#8a8a8a','--','s'), ('#000000',':','^')]
for (t, lab), (c, ls, m) in zip(zip(techs, labels), styles):
    v = vals[techs.index(t)].tolist(); v += v[:1]
    ax.plot(ang, v, ls, color=c, lw=2.5, marker=m, ms=8, label=lab)
    ax.fill(ang, v, color=c, alpha=0.08)
ax.set_xticks(ang[:-1]); ax.set_xticklabels(metrics)
ax.set_ylim(0, 1.05); ax.set_yticks([0.25,0.5,0.75,1.0]); ax.set_yticklabels(['0,25','0,50','0,75','1,00'], fontsize=10)
ax.set_title('Comparación multicriterio de las tecnologías LPWAN\n(política bioinspirada, valores normalizados al máximo)', pad=28)
ax.legend(loc='lower right', bbox_to_anchor=(1.15, -0.05))
fig.tight_layout(); fig.savefig(OUT+'J_radar_tecnologias.png', dpi=DPI); plt.close(fig)
print('OK')
