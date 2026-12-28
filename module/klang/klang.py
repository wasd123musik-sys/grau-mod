# Eigene Geraeusche, komplett berechnet: Laubrascheln, Schritte im Gras, Wind in den Blaettern.
import numpy as np, subprocess, zipfile, json, tempfile, pathlib
SR=44100; g=np.random.default_rng(23)
def band(x,lo,hi):
    f=np.fft.rfft(x); q=np.fft.rfftfreq(len(x),1/SR); m=1/(1+(lo/np.maximum(q,1))**6)/(1+(q/hi)**6); return np.fft.irfft(f*np.sqrt(m),len(x))
def knistern(d,n,huelle,lo=1800,hi=8500):
    "viele winzige Blatt-Knackser, dichter wo die Huellkurve hoch ist"
    N=int(SR*d); o=np.zeros(N+4000); t=np.arange(N)/N; p=huelle(t); p=p/p.sum()
    for s in g.choice(N,n,p=p):
        L=int(SR*g.uniform(.002,.014)); k=g.normal(0,1,L)*np.exp(-np.arange(L)/L*g.uniform(3,7)); o[s:s+L]+=k*g.lognormal(-1,.7)
    return band(o[:N],lo,hi)
def rauschen(d,huelle,lo,hi): N=int(SR*d); x=band(g.normal(0,1,N),lo,hi); return x/x.std()*huelle(np.arange(N)/N)
def fertig(x,laut):
    r=int(SR*.004); x=x.copy(); x[:r]*=np.linspace(0,1,r); x[-r*3:]*=np.linspace(1,0,r*3); return x/np.abs(x).max()*laut
H=lambda a,b,c=0: (lambda t: np.exp(-((t-a)/b)**2)+c)
klaenge={}
for i in range(1,7):
    d=g.uniform(.32,.5); h=H(g.uniform(.2,.35),g.uniform(.16,.26)); k=knistern(d,int(g.uniform(110,190)),h); s=rauschen(d,h,2200,7000)
    klaenge[f'natur/laub{i}']=fertig(k/k.std()+s*.5,.8)
for i in range(1,7):
    d=g.uniform(.2,.27); h1,h2=H(.16,.1),H(.52,.2); s=rauschen(d,h1,500,2600)*1.0+rauschen(d,h2,1500,5200)*.55; k=knistern(d,45,lambda t:h1(t)+.8*h2(t),1200,5500); b=rauschen(d,H(.12,.07),70,240)*1.1
    klaenge[f'step/grass{i}']=fertig(s+k/k.std()*.45+b,.62)
for i in range(1,4):
    d=g.uniform(3.2,4.4); a,b=g.uniform(.3,.5),g.uniform(.17,.24); h=lambda t: H(a,b)(t)*(1+.35*np.sin(t*TA+PH)); TA,PH=g.uniform(14,26),g.uniform(0,6); s=rauschen(d,h,700,4200); k=knistern(d,1500,H(a,b),2000,7500)
    klaenge[f'natur/wind{i}']=fertig(s+k/k.std()*.4,.55)
for i in range(1,6):
    d=g.uniform(.22,.3); h1,h2=H(.15,.09),H(.5,.22); s=rauschen(d,h1,900,5200)+rauschen(d,h2,1800,8000)*.6; b=rauschen(d,H(.11,.06),60,200)*1.0
    klaenge[f'step/sand{i}']=fertig(s+b,.5)
for i in range(1,5):
    d=g.uniform(.24,.32); h=lambda t:H(.14,.08)(t)+.75*H(.48,.16)(t); k=knistern(d,120,h,700,5200); kl=np.zeros(int(SR*d)); 
    for _ in range(16):
        p=int(g.choice(len(kl)-1500,p=(lambda q:q/q.sum())(h(np.arange(len(kl)-1500)/len(kl))))); L=1400; f=g.uniform(900,3200); kl[p:p+L]+=np.sin(2*np.pi*f*np.arange(L)/SR)*np.exp(-np.arange(L)/g.uniform(60,200))*g.uniform(.3,1)
    klaenge[f'step/gravel{i}']=fertig(k/k.std()+kl*2.2+rauschen(d,H(.12,.06),80,260)*.9,.6)
for i in range(1,5):
    d=g.uniform(.3,.38); h=lambda t:np.clip(H(.34,.26)(t),0,1); N=int(SR*d); t=np.arange(N)/SR; kn=rauschen(d,h,350,1900)*(.55+.45*np.sign(np.sin(2*np.pi*(95*t+90*t*t)+g.uniform(0,6)))*.8); k=knistern(d,260,h,1500,6000)
    klaenge[f'step/snow{i}']=fertig(kn+k/k.std()*.5,.55)
def ogg(x):
    with tempfile.TemporaryDirectory() as t:
        p=pathlib.Path(t)/'a.ogg'; subprocess.run(['ffmpeg','-v','error','-f','s16le','-ar',str(SR),'-ac','1','-i','-','-c:a','libvorbis','-q:a','3','-map_metadata','-1',str(p)],input=(x*32767).astype('<i2').tobytes(),check=True); return p.read_bytes()
def packen(ziel,d):
    with zipfile.ZipFile(ziel,'w',zipfile.ZIP_DEFLATED) as z:
        for k in sorted(d): z.writestr(zipfile.ZipInfo('assets/minecraft/'+k,(2026,1,1,0,0,0)),d[k],zipfile.ZIP_DEFLATED)
o={f'sounds/{k}.ogg':ogg(x) for k,x in klaenge.items()}
o['sounds.json']=json.dumps({'natur.laub':{'sounds':[f'natur/laub{i}' for i in range(1,7)]},'natur.wind':{'sounds':[f'natur/wind{i}' for i in range(1,4)]}})
packen('res/klang.zip',o)
for k,x in klaenge.items():
    f=np.abs(np.fft.rfft(x))**2; q=np.fft.rfftfreq(len(x),1/SR); print(k,round(len(x)/SR,2),'s  Schwerpunkt',int((f*q).sum()/f.sum()),'Hz  laut',round(float(np.sqrt((x**2).mean())),3))
