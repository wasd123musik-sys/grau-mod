import numpy as np, zipfile, io, math, random
from PIL import Image, ImageFilter
N=64; S=4
rng=np.random.default_rng(7); R=random.Random(7)
def noise(cells,n=N):
    "kachelbares weiches Rauschen 0..1"
    g=rng.random((cells,cells)); im=Image.fromarray((np.tile(g,(3,3))*255).astype('uint8')).resize((3*n,3*n),Image.BICUBIC)
    return np.asarray(im,float)[n:2*n,n:2*n]/255
def fbm(c): 
    a=noise(c)*.5+noise(c*2)*.3+noise(c*4)*.2; return (a-a.mean())/a.std()
def rgb(a): return np.clip(a,0,255).astype('uint8')
def blades(n,lo,hi,length,tilt,wrap=True,size=N,h0=None):
    "Halme (Grauwert+Alpha), dunkle zuerst, helle oben; 4-fach gemalt und verkleinert"
    from PIL import ImageDraw
    W=size*S; im=Image.new('LA',(W,W),(0,0)); d=ImageDraw.Draw(im)
    for i in range(n):
        t=i/n; v=int(lo+(hi-lo)*t+R.uniform(-14,14)); x=R.uniform(0,W); y=R.uniform(0,W) if h0 is None else W
        L=R.uniform(.55,1)*length*S; a=-math.pi/2+R.uniform(-tilt,tilt); b=a+R.uniform(-.5,.5)
        w=R.uniform(.9,1.7)*S
        pts=[(x,y),(x+math.cos(a)*L*.5,y+math.sin(a)*L*.5),(x+math.cos(a)*L*.5+math.cos(b)*L*.5,y+math.sin(a)*L*.5+math.sin(b)*L*.5)]
        for ox in ((-W,0,W) if wrap else (0,)):
            for oy in ((-W,0,W) if wrap else (0,)):
                p=[(q[0]+ox,q[1]+oy) for q in pts]
                nx,ny=-math.sin(a)*w/2,math.cos(a)*w/2
                d.polygon([(p[0][0]-nx,p[0][1]-ny),(p[1][0]-nx*.8,p[1][1]-ny*.8),p[2],(p[1][0]+nx*.8,p[1][1]+ny*.8),(p[0][0]+nx,p[0][1]+ny)],fill=(v,255))
    return im
def klein(im,hart=False):
    a=np.asarray(im,float).reshape(N,S,N,S,2); al=a[...,1:]/255
    c=(a[...,:1]*al).sum((1,3))/np.maximum(al.sum((1,3)),1e-6); A=al.mean((1,3))
    if hart: A=(A>.42)*1.
    return c[...,0],A[...,0]
tex={}
def grau(v,a=None):
    v=rgb(v); 
    if a is None: return Image.fromarray(np.dstack([v]*3))
    return Image.fromarray(np.dstack([v,v,v,rgb(a*255)]))
# Gras von oben (grau, Minecraft faerbt es je nach Biom)
c,a=klein(blades(1500,88,178,13,1.2)); top=c*a+92*(1-a)+fbm(4)*3; top+=147-top.mean()
tex['grass_block_top']=grau(top)
def koernig(farbe,weich,korn,steine,hell):
    b=np.array(farbe,float)[None,None]+(fbm(4)*weich+rng.normal(0,korn,(N,N)))[...,None]*np.array([1,.86,.72])
    yy,xx=np.mgrid[:N,:N]
    for _ in range(steine):
        x,y,r,q,t=R.uniform(0,N),R.uniform(0,N),R.uniform(1.2,3.2),R.uniform(.6,1),R.uniform(-hell,hell)
        dx=(xx-x+N/2)%N-N/2; dy=(yy-y+N/2)%N-N/2; m=np.clip((r-np.hypot(dx,dy/q))*1.2,0,1)[...,None]
        b=b*(1-m)+(np.array(farbe)*(1+t/100)-(dx+dy)[...,None]*3.2+rng.normal(0,2,(N,N))[...,None])*m
    return b
dirt=koernig((134,96,67),7,6,16,18); tex['dirt']=Image.fromarray(rgb(dirt))
tex['sand']=Image.fromarray(rgb(np.array([219,207,163.])+(np.sin((np.mgrid[:N,:N][0]*2*np.pi/16)+fbm(4)*1.1)*3.2+rng.normal(0,4,(N,N))+fbm(8)*2)[...,None]*np.array([1,1,.9])))
tex['gravel']=Image.fromarray(rgb(koernig((126,122,120),6,5,190,24)))
# Seite: Erde mit herunterhaengenden Halmen
from PIL import ImageDraw
W=N*S; im=Image.new('LA',(W,W),(0,0)); d=ImageDraw.Draw(im); d.rectangle((0,0,W,7*S),fill=(112,255))
for i in range(230):
    v=int(84+92*i/230+R.uniform(-12,12)); x=R.uniform(0,W); L=R.uniform(6,19)*S*(1-.35*i/230); w=R.uniform(1,1.9)*S; k=R.uniform(-3,3)*S; y0=R.uniform(-4,3)*S
    for o in(-W,0,W): d.polygon([(x+o-w/2,y0),(x+o+w/2,y0),(x+o+k,y0+L)],fill=(v,255))
c,a=klein(im,True); tex['grass_block_side_overlay']=grau(c*(147/max(1,c[a>0].mean())),a)
g=np.dstack([c*.55,c*.78,c*.36]); tex['grass_block_side']=Image.fromarray(rgb(np.where(a[...,None]>0,g,dirt)))
# Grasbueschel
def bueschel(n,L,name,tilt=.33):
    c,a=klein(blades(n,96,196,L,tilt,False,h0=1),True); tex[name]=grau(c*(1),a)
bueschel(46,50,'short_grass')
bueschel(60,84,'tall_grass_bottom',.16)
c,a=klein(blades(34,120,200,54,.3,False,h0=1),True); tex['tall_grass_top']=grau(c,a)
# Blaetter
def laub(name,n,mittel,lg,br,nadel=False):
    W=N*S; im=Image.new('LA',(W,W),(0,0)); d=ImageDraw.Draw(im)
    for i in range(n):
        t=i/n; v=62+120*t+R.uniform(-12,12); x,y=R.uniform(0,W),R.uniform(0,W); a=R.uniform(0,2*math.pi); L=lg*S*R.uniform(.7,1.15); b=br*S*R.uniform(.8,1.1)
        ca,sa=math.cos(a),math.sin(a)
        P=lambda u,w:(x+ca*u-sa*w,y+sa*u+ca*w)
        o1=[P(-L/2,0),P(-L/5,b/2),P(L/6,b/2.2),P(L/2,0)]; o2=[P(-L/2,0),P(-L/5,-b/2),P(L/6,-b/2.2),P(L/2,0)]
        for ox in(-W,0,W):
            for oy in(-W,0,W):
                f=lambda o:[(p[0]+ox,p[1]+oy) for p in o]
                d.polygon(f(o1),fill=(int(v),255)); d.polygon(f(o2),fill=(int(v*.86),255))
    c,a=klein(im,True); c=c*(mittel/c[a>0].mean()); tex[name]=grau(c,a)
laub('oak_leaves',330,144,9,5.2); laub('birch_leaves',360,130,7.5,5); laub('spruce_leaves',620,126,11,1.9)
laub('jungle_leaves',300,152,11,5.5); laub('acacia_leaves',520,148,6.5,3.2); laub('dark_oak_leaves',330,150,9.5,6); laub('mangrove_leaves',320,140,9,4.6)
with zipfile.ZipFile('res/pack.zip','w',zipfile.ZIP_DEFLATED) as z:
    for k,i in tex.items():
        b=io.BytesIO(); i.save(b,'PNG'); z.writestr(zipfile.ZipInfo(f'assets/minecraft/textures/block/{k}.png',(2026,1,1,0,0,0)),b.getvalue())
# Vorschau mit Ebenen-Farbe
def farbe(i,t):
    a=np.asarray(i.convert('RGBA'),float).copy(); a[...,:3]*=np.array(t)/255; return Image.fromarray(a.astype('uint8'))
G=(145,189,89); B=(119,171,47); T=N*2; v=Image.new('RGB',(T*5,T*3),(120,167,255)); 
def leg(i,x,y): 
    for ox in(0,N):
        for oy in(0,N): v.paste(i,(x*T+ox,y*T+oy),i if i.mode=='RGBA' else None)
leg(farbe(tex['grass_block_top'],G),0,0); leg(tex['dirt'],1,0); leg(tex['sand'],2,0); leg(tex['gravel'],3,0); leg(farbe(tex['oak_leaves'],B),4,0)
for ox in(0,N):
    v.paste(tex['dirt'],(ox,T+N)); s=tex['grass_block_side'].copy(); o=farbe(tex['grass_block_side_overlay'],G); s.paste(o,(0,0),o); v.paste(s,(ox,T)); q=farbe(tex['short_grass'],G); v.paste(q,(T+ox,T+N),q); 
    for n,yy in(('tall_grass_top',0),('tall_grass_bottom',N)): q=farbe(tex[n],G); v.paste(q,(2*T+ox,T+yy),q)
leg(farbe(tex['birch_leaves'],(128,167,85)),3,1); leg(farbe(tex['spruce_leaves'],(97,153,97)),4,1)
for i,n in enumerate(('jungle','acacia','dark_oak','mangrove')): leg(farbe(tex[n+'_leaves'],B),i,2)
v.resize((T*10,T*6),Image.NEAREST).save('/tmp/natur.png')
