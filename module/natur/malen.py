# Malt alle Texturen des Natur-Packs (eigene Bilder, nichts von Mojang). Aufruf im Ordner module/natur.
import numpy as np, zipfile, io, math, random, json
from PIL import Image, ImageDraw
N=128; S=3; W=N*S; TAU=2*math.pi
rng=np.random.default_rng(11); R=random.Random(11)
yy,xx=np.mgrid[:N,:N].astype(float)
def noise(cy,cx=None):
    cx=cx or cy; g=rng.random((cy,cx))
    def ax(c):
        p=np.arange(N)/N*c; i=p.astype(int); f=p-i; return i%c,(i+1)%c,f*f*(3-2*f)
    a,b,u=ax(cy); c,d,v=ax(cx); u=u[:,None]
    return (g[a][:,c]*(1-v)+g[a][:,d]*v)*(1-u)+(g[b][:,c]*(1-v)+g[b][:,d]*v)*u
def fbm(cy,cx=None,o=4,p=.5):
    cx=cx or cy; s=sum(noise(min(N,cy*2**i),min(N,cx*2**i))*p**i for i in range(o)); return (s-s.mean())/s.std()
def licht(h,k=1.):
    "Licht von oben links auf eine Hoehenkarte"
    return 1+np.clip(((h-np.roll(h,1,0))+(h-np.roll(h,1,1)))*k,-.45,.4)
def farbig(f,v): return np.array(f,float)*v[...,None]
def fertig(b,ziel): b=b+(np.array(ziel,float)-b.reshape(-1,b.shape[-1]).mean(0)); return Image.fromarray(np.clip(b,0,255).astype('uint8'))
def grau(v,a=None):
    v=np.clip(v,0,255).astype('uint8')
    return Image.fromarray(np.dstack([v]*3) if a is None else np.dstack([v,v,v,(a*255).astype('uint8')]))
def zellen(n,sq=1.):
    "Voronoi, kachelbar: Abstand zum Rand und Zellnummer"
    m=int(math.sqrt(n)); P=np.array([((i+.5+R.uniform(-.38,.38))*N/m,(j+.5+R.uniform(-.38,.38))*N/m) for i in range(m) for j in range(m)])
    wx,wy=fbm(8)*1.3,fbm(8)*1.3
    dx=(xx+wx)[...,None]-P[:,0]; dy=(yy+wy)[...,None]-P[:,1]; dx-=N*np.round(dx/N); dy-=N*np.round(dy/N)
    d=np.hypot(dx,dy*sq); o=np.sort(d,-1); return o[...,1]-o[...,0],d.argmin(-1),len(P)
tex={}; meta={}
# ---------- Halme
def halm(d,x,y,L,a,k,w,v):
    n=5; p=[]
    for i in range(n+1):
        t=i/n; p.append((x,y,w*(1-t)**.7)); b=a+k*t; x+=math.cos(b)*L/n; y+=math.sin(b)*L/n
    for i in range(n):
        (x0,y0,w0),(x1,y1,w1)=p[i],p[i+1]; q=math.atan2(y1-y0,x1-x0); s,c=math.sin(q),math.cos(q); t=v*(.68+.5*i/n)
        d.polygon([(x0-s*w0/2,y0+c*w0/2),(x1-s*w1/2,y1+c*w1/2),(x1,y1),(x0,y0)],fill=(int(min(255,t*1.1)),255))
        d.polygon([(x0+s*w0/2,y0-c*w0/2),(x1+s*w1/2,y1-c*w1/2),(x1,y1),(x0,y0)],fill=(int(t*.86),255))
def klein(im,hart=False):
    a=np.asarray(im,float).reshape(N,S,N,S,2); al=a[...,1]/255; A=al.mean((1,3)); c=(a[...,0]*al).sum((1,3))/np.maximum(al.sum((1,3)),1e-6)
    return c,((A>.4)*1. if hart else A)
def leer(): im=Image.new('LA',(W,W),(0,0)); return im,ImageDraw.Draw(im)
im,d=leer(); n=2600
for i in range(n):
    t=i/n; x,y=R.uniform(0,W),R.uniform(0,W); L=R.uniform(16,34)*S*(.7+.3*t); a=R.uniform(0,TAU) if t<.5 else -math.pi/2+R.gauss(0,.9); k=R.uniform(-1,1); w=R.uniform(1.5,3)*S; v=62+118*t**.8+R.uniform(-16,16)
    for ox in(-W,0,W):
        for oy in(-W,0,W):
            if -L<x+ox<W+L and -L<y+oy<W+L: halm(d,x+ox,y+oy,L,a,k,w,v)
c,a=klein(im); top=(c*a+40*(1-a))*(1+fbm(3)*.035); tex['grass_block_top']=grau(top+146-top.mean())
# ---------- Erde, Sand, Kies, Schnee
def boden(f,ziel,kr,st,gr,wt=.05):
    h=fbm(10,o=4)*kr; ton=1+fbm(5)*wt+rng.normal(0,.035,(N,N)); far=np.ones((N,N,1))*np.array(f,float)
    for _ in range(st):
        x,y,r,q,w,t=R.uniform(0,N),R.uniform(0,N),R.uniform(*gr),R.uniform(.6,1),R.uniform(0,3),R.uniform(.8,1.2)
        dx=(xx-x+N/2)%N-N/2; dy=(yy-y+N/2)%N-N/2; u=dx*math.cos(w)+dy*math.sin(w); z=(dy*math.cos(w)-dx*math.sin(w))/q; e=np.hypot(u,z)/r
        sch=np.clip(1-np.hypot(dx-r*.35,dy-r*.35)/(r*1.25),0,1); ton=ton*(1-.45*sch*(e>=1)); m=e<1; h[m]=(np.sqrt(1-e[m]**2)*r*.42)+kr; ton[m]=t
        far[m]=np.array(f)*.55+np.array([ziel[0]*.5+60]*3)*.42
    return fertig(far*(ton*licht(h,.16))[...,None],ziel)
dirt=boden((134,96,67),(130,93,65),.9,26,(1.5,5)); tex['dirt']=dirt
tex['gravel']=boden((128,124,120),(130,126,124),.8,420,(3,8),.03)
h=np.sin(TAU*(yy/N*7)+fbm(3)*1.2)*.9+fbm(16)*.35; tex['sand']=fertig(farbig((219,207,163),licht(h,.09)*(1+rng.normal(0,.03,(N,N)))),(219,207,163))
tex['snow']=fertig(farbig((246,250,254),licht(fbm(5),.09)*(1+(rng.random((N,N))>.985)*.03)),(243,248,252))
# ---------- Grasseite
im,d=leer(); d.rectangle((0,0,W,12*S),fill=(96,255))
for i in range(520):
    t=i/520; x=R.uniform(0,W); L=R.uniform(16,46)*S*(1-.5*t); k=R.uniform(-.5,.5)
    for o in(-W,0,W): halm(d,x+o,R.uniform(-6,2)*S,L,math.pi/2+k*.5,k,R.uniform(1.8,3.2)*S,96+88*t+R.uniform(-14,14))
c,a=klein(im,True); c=c*(146/c[a>0].mean()); tex['grass_block_side_overlay']=grau(c,a)
D=np.asarray(dirt,float); sch=np.clip(np.roll(a,5,0)+np.roll(a,3,0)*.5,0,1)[...,None]
tex['grass_block_side']=Image.fromarray(np.where(a[...,None]>0,np.dstack([c*.55,c*.75,c*.35]),D*(1-.35*sch)).clip(0,255).astype('uint8'))
def bueschel(name,n,lo,hi,sp,breit):
    im,d=leer()
    for i in range(n):
        t=i/n; x=W/2+R.gauss(0,breit)*W; x=min(W*.94,max(W*.06,x)); q=(x-W/2)/W; halm(d,x,W+2,R.uniform(lo,hi)*W,-math.pi/2+q*sp+R.uniform(-.12,.12),q*1.6+R.uniform(-.35,.35),R.uniform(3,5.2)*S,84+100*t+R.uniform(-14,14))
    c,a=klein(im,True); tex[name]=grau(c,a)
bueschel('short_grass',80,.45,.92,.9,.2); bueschel('tall_grass_bottom',95,.95,1.35,.35,.24); bueschel('tall_grass_top',52,.45,.95,.8,.2)
# ---------- Blaetter mit Mittelrippe; "busch" = ausgefranster Rand fuer die 3D-Flaechen
def blatt(d,x,y,L,b,a,v):
    ca,sa=math.cos(a),math.sin(a); P=lambda u,w:(x+ca*u-sa*w,y+sa*u+ca*w)
    o=[(-.5,0),(-.3,.32),(0,.5),(.25,.36),(.5,0)]
    d.polygon([P(u*L+.05*L,w*b+S) for u,w in o]+[P(u*L+.05*L,-w*b+S) for u,w in o[::-1]],fill=(int(v*.42),255))
    d.polygon([P(u*L,w*b) for u,w in o],fill=(int(v),255)); d.polygon([P(u*L,-w*b) for u,w in o],fill=(int(v*.82),255))
    d.line([P(-.5*L,0),P(.42*L,0)],fill=(int(min(255,v*1.22)),255),width=max(1,S//2))
def laub(name,n,mittel,L0,B0):
    for busch in(False,True):
        im,d=leer(); m=int(n*(1.15 if busch else 1))
        for i in range(m):
            t=i/m; L=L0*S*R.uniform(.7,1.2); b=B0*S*R.uniform(.8,1.15); a=R.uniform(0,TAU); v=58+128*t+R.uniform(-15,15)
            if busch:
                r=W*.44*math.sqrt(R.random())*R.uniform(.8,1.06); w=R.uniform(0,TAU); blatt(d,W/2+math.cos(w)*r,W/2+math.sin(w)*r,L,b,a,v); continue
            x,y=R.uniform(0,W),R.uniform(0,W)
            for ox in(-W,0,W):
                for oy in(-W,0,W):
                    if -L<x+ox<W+L and -L<y+oy<W+L: blatt(d,x+ox,y+oy,L,b,a,v)
        c,a=klein(im,True); tex[name+('_busch' if busch else '')]=grau(c*(mittel/c[a>0].mean()),a)
LAUB={'oak_leaves':(420,148,17,10),'birch_leaves':(520,134,13.5,9.5),'spruce_leaves':(1250,130,20,2.6),'jungle_leaves':(380,154,20,10.5),'acacia_leaves':(900,150,11.5,5.5),'dark_oak_leaves':(420,152,18,11.5),'mangrove_leaves':(430,144,17,8.5)}
for k,v in LAUB.items(): laub(k,*v)
# ---------- Stein und Erze
sh=fbm(4,3,5,.62)*1.1; riss=np.abs(fbm(3,o=4)); risse=np.clip(1-riss/.05,0,1)*np.clip(fbm(3)+.2,0,1)
stein=lambda f,z,k=.16,sp=.03:fertig(farbig(f,licht(sh-risse*1.3,k)*(1+fbm(3)*.045+rng.normal(0,sp,(N,N)))*(1-risse*.28)),z)
tex['stone']=stein((125,125,125),(125,125,125))
def gefleckt(n,z,fl):
    e,i,m=zellen(900); w=rng.random(m); b=farbig(z,licht(fbm(12),.06)*(1+rng.normal(0,.03,(N,N))))
    for s,f in fl: k=(w>s[0])&(w<=s[1]); b=np.where(k[i][...,None],b*.35+np.array(f)*.65,b)
    tex[n]=fertig(b,z)
gefleckt('andesite',(136,136,137),[((0,.25),(105,106,108)),((.8,1),(172,172,174))])
gefleckt('diorite',(189,188,189),[((0,.2),(120,120,124)),((.6,1),(222,222,224))])
gefleckt('granite',(149,103,86),[((0,.2),(98,66,56)),((.75,1),(196,148,128))])
def pflaster(z,n):
    e,i,m=zellen(n); t=rng.uniform(.8,1.18,m)[i]; h=np.minimum(e,7)*.55+fbm(10)*.45; f=np.clip(e/3.2,0,1)
    return farbig(z,licht(h,.17)*t*(.42+.58*f)*(1+rng.normal(0,.03,(N,N))))
tex['cobblestone']=fertig(pflaster((127,127,127),30),(127,127,127))
mo=np.clip(fbm(4)*1.4+.1,0,1)[...,None]; tex['mossy_cobblestone']=fertig(pflaster((127,127,127),30)*(1-mo*.8)+farbig((92,116,52),licht(fbm(26),.2))*mo*.8,(110,118,94))
def ziegel(z,rh,br,vers):
    r=(yy//rh).astype(int); x=(xx+r%2*vers)%N; q=(x//br).astype(int); u,v=x%br,yy%rh; e=np.minimum(np.minimum(u,br-u-1),np.minimum(v,rh-v-1))+fbm(12)*.5
    t=rng.uniform(.88,1.1,(16,16))[r,q]; return farbig(z,licht(np.clip(e,0,4)*.6+sh*.6,.16)*t*(.45+.55*np.clip(e/2.5,0,1))*(1+rng.normal(0,.025,(N,N))))
tex['stone_bricks']=fertig(ziegel((122,122,122),64,128,64),(122,122,122))
base=np.asarray(tex['stone'],float)
for name,f in {'coal':(38,38,40),'iron':(214,172,144),'copper':(196,116,80),'gold':(250,208,70),'redstone':(206,24,18),'lapis':(38,76,176),'diamond':(104,232,226),'emerald':(34,204,92)}.items():
    b=base.copy(); e,i,m=zellen(400); t=rng.uniform(.62,1.35,m); P=[]
    while len(P)<7:
        p=(R.uniform(16,N-16),R.uniform(16,N-16))
        if all(math.dist(p,q)>30 for q in P): P.append(p)
    k=np.full((N,N),-99.)
    for x,y in P: k=np.maximum(k,R.uniform(9,14)-np.hypot(xx-x,(yy-y)*R.uniform(.9,1.3))+fbm(10)*2)
    b*=(1-.45*np.clip((k+5)/5,0,1))[...,None]; er=farbig(f,licht(np.minimum(e,5)*.7,.18)*t[i])+((t[i]>1.22)*45)[...,None]
    tex[name+'_ore']=Image.fromarray(np.where((k>0)[...,None],er,b).clip(0,255).astype('uint8'))
# ---------- Holz
def bretter(z):
    r=(yy//32).astype(int); m=np.zeros((N,N)); st=np.array([20,84,52,108]); ast=np.zeros((N,N))
    for b in range(4):
        k=yy.astype(int)//32==b; g=fbm(24,2,3)*1.0+np.sin(yy*.75+fbm(3,1)*3.2)*.7
        ax,ay=R.uniform(15,113),b*32+R.uniform(10,22); q=np.hypot(((xx-ax+64)%128-64)*.55,yy-ay); g=g+np.sin(q*1.5)*np.exp(-q/7)*2.2; ast+=np.exp(-(q/3.2)**2)*k; m[k]=g[k]
    v=yy%32; u=np.abs((xx-st[r]+64)%128-64); fu=np.minimum(np.minimum(v,31-v),u)
    t=np.array([1.05,.94,1.0,.91])[r]; return fertig(farbig(z,licht(m*.55+np.clip(fu,0,3)*.6,.13)*(1+m*.055)*t*(.5+.5*np.clip(fu/2,0,1))*(1-ast*.42)),z)
def rinde(z,birke=False):
    if birke:
        b=farbig(z,licht(fbm(4,10),.05)*(1+fbm(20,3)*.025))
        for _ in range(26):
            x,y,l,h=R.uniform(0,N),R.uniform(0,N),R.uniform(5,24),R.uniform(1,3.6); dx=(xx-x+N/2)%N-N/2; dy=(yy-y+N/2)%N-N/2; k=np.clip((1-(dx/l)**2-((dy+fbm(12)*.4)/h)**2)*2.5,0,1)[...,None]; b=b*(1-k*.85)+np.array([52,48,44])*k*.85
        return fertig(b,z)
    h=np.abs(fbm(3,11,4))*1.6; h=np.minimum(h,1.9)+fbm(12,24,2)*.22; return fertig(farbig(z,licht(h*1.5,.2)*(.58+.32*h)*(1+rng.normal(0,.03,(N,N)))),z)
HOLZ={'oak':((162,130,78),(109,85,50)),'spruce':((114,84,48),(64,43,22)),'birch':((192,175,121),(216,215,210)),'jungle':((160,115,80),(88,70,30)),'acacia':((168,90,50),(103,96,86)),'dark_oak':((70,46,23),(60,46,26))}
for n,(b,r) in HOLZ.items():
    tex[n+'_planks']=bretter(b); s=rinde(r,n=='birch'); tex[n+'_log']=s
    q=np.hypot(xx-64+fbm(2)*2,yy-62+fbm(2)*2); g=np.sin(q*.82+fbm(4)*.7); w=np.arctan2(yy-62,xx-64); rs=np.clip(np.cos(w*9+fbm(4)*.7)-.985,0,1)*60*np.clip(q/50,0,1)
    k=farbig([min(255,c*1.08) for c in b],(1+g*.1+rng.normal(0,.02,(N,N)))*(1-np.clip(rs,0,.45))*licht(g*.4,.1)); e=np.minimum(np.minimum(xx,N-1-xx),np.minimum(yy,N-1-yy))+fbm(12)*.8
    tex[n+'_log_top']=Image.fromarray(np.where((e<9)[...,None],np.asarray(s,float)*np.clip(.6+e/20,.5,1)[...,None],k).clip(0,255).astype('uint8'))
# ---------- Wasser: laeuft ohne Sprung im Kreis und kachelt
def wasser(M,F,fluss):
    y,x=np.mgrid[:M,:M]/M; wel=[(R.randint(-4,4),R.randint(-4,4),R.choice([-2,-1,1,2]),R.uniform(0,6)) for _ in range(11)]; out=[]
    for f in range(F):
        t=f/F; yt=(y-t) if fluss else y; h=0; w=.35*np.sin(TAU*(x+yt+t)); 
        for a,b,c,p in wel: h=h+np.sin(TAU*(a*x+b*yt+c*t)+p+w)/(1+.25*math.hypot(a,b))
        k=np.exp(-np.abs(h)*2.1); v=138+62*k+h*5; out.append(np.dstack([v,v,v,168+30*k]))
    return Image.fromarray(np.vstack(out).clip(0,255).astype('uint8'))
tex['water_still']=wasser(64,32,False); tex['water_flow']=wasser(128,32,True); meta['water_still']=meta['water_flow']={'animation':{'frametime':2,'interpolate':True}}
# ---------- einpacken
fl=lambda c='':{s:({'uv':[0,0,16,16],'texture':c,'tintindex':0}) for s in('north','south')}
wuerfel={'from':[0,0,0],'to':[16,16,16],'faces':{s:{'uv':[0,0,16,16],'texture':'#all','tintindex':0,'cullface':s} for s in('down','up','north','south','west','east')}}
kreuz=[{'from':[-4,-4,8],'to':[20,20,8],'rotation':{'origin':[8,8,8],'axis':'y','angle':w},'shade':False,'faces':fl('#busch')} for w in(45,-45)]
def packen(ziel,d):
    with zipfile.ZipFile(ziel,'w',zipfile.ZIP_DEFLATED) as z:
        for k in sorted(d): z.writestr(zipfile.ZipInfo('assets/minecraft/'+k,(2026,1,1,0,0,0)),d[k],zipfile.ZIP_DEFLATED)
o={}
for k,i in tex.items(): b=io.BytesIO(); i.save(b,'PNG'); o[f'textures/block/{k}.png']=b.getvalue()
for k,m in meta.items(): o[f'textures/block/{k}.png.mcmeta']=json.dumps(m)
packen('res/pack.zip',o)
o={'models/block/natur_leaves.json':json.dumps({'parent':'block/block','textures':{'particle':'#all'},'elements':[wuerfel]+kreuz})}
for k in LAUB: o[f'models/block/{k}.json']=json.dumps({'parent':'minecraft:block/natur_leaves','textures':{'all':f'minecraft:block/{k}','busch':f'minecraft:block/{k}_busch'}})
packen('res/busch.zip',o)
# ---------- Vorschau
def farbe(i,t): a=np.asarray(i.convert('RGBA'),float).copy(); a[...,:3]*=np.array(t)/255; return Image.fromarray(a.astype('uint8'))
G=(145,189,89); L=(119,171,47); zeig=[('grass_block_top',G),('grass_block_side',None),('short_grass',G),('tall_grass_bottom',G)]+[(k,L) for k in('oak_leaves','oak_leaves_busch','spruce_leaves','birch_leaves')]+[(k,None) for k in('dirt','sand','gravel','stone','cobblestone','mossy_cobblestone','stone_bricks','andesite','granite','coal_ore','iron_ore','gold_ore','diamond_ore','redstone_ore','oak_log','oak_log_top','birch_log','spruce_log','oak_planks','spruce_planks','birch_planks','dark_oak_planks')]+[('water_still',(63,118,228))]
v=Image.new('RGB',(8*260,4*260),(150,190,250))
for j,(k,t) in enumerate(zeig):
    i=tex[k]; i=i.crop((0,0,i.width,i.width)); i=farbe(i,t) if t else i
    if k=='grass_block_side': i=i.convert('RGBA'); q=farbe(tex['grass_block_side_overlay'],G); i.alpha_composite(q)
    i=i.convert('RGBA'); m=256//i.width
    for a in range(m):
        for b in range(m): v.paste(i,(j%8*260+a*i.width,j//8*260+b*i.width),i)
v.save('/tmp/natur.png'); print(len(tex))
