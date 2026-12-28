# Zweiter Teil der Texturen, wird von malen.py eingelesen (benutzt dessen Hilfen).
def relief(z,h,k=.5,gl=0.,p=24,sp=(255,255,255)):
    "Hoehenkarte mit richtigem Licht und Glanz"
    gx=(np.roll(h,-1,1)-np.roll(h,1,1))*k; gy=(np.roll(h,-1,0)-np.roll(h,1,0))*k; n=1/np.sqrt(1+gx*gx+gy*gy)
    dif=np.clip((gx*.45+gy*.55+.7)*n/.7,.25,1.5); s=np.clip((gx*.24+gy*.3+.92)*n,0,1)**p
    z=np.array(z,float); z=z if z.ndim==3 else z[None,None]
    return z*dif[...,None]+np.array(sp,float)*(gl*s)[...,None]
def rampe(v,*st):
    x=[a for a,_ in st]; return np.dstack([np.interp(v,x,[c[i] for _,c in st]) for i in range(3)])
def bild(b): return Image.fromarray(np.clip(b,0,255).astype('uint8'))
rand1=np.minimum(np.minimum(xx,N-1-xx),np.minimum(yy,N-1-yy))
def norm(h): return (h-h.min())/(h.max()-h.min())
korn=lambda s=.03:(1+rng.normal(0,s,(N,N)))[...,None]
# ---------- Nether
def fels(st,ks=.62,risse=.09):
    a,b=fbm(3)*7,fbm(3)*7; g=fbm(5,o=5); ix=((xx+a*2).astype(int))%N; iy=((yy+b*2).astype(int))%N; g=g[iy,ix]
    r=np.abs(fbm(3,o=4)[iy,ix]); r2=np.abs(fbm(6,o=3)); h=g*1.3+fbm(18)*.5-np.clip(1-r/risse,0,1)*3-np.clip(1-r2/.05,0,1)*1.1
    v=norm(np.clip(g,-2.2,2.2))*.7+norm(fbm(2))*.3; return relief(rampe(v,*st),h,ks)*(1-.5*np.clip(1-r/(risse*1.3),0,1))[...,None]*korn(.035)
NR=((0,(58,16,20)),(.4,(98,34,34)),(.75,(126,50,46)),(1,(160,84,70)))
var={}
tex['netherrack']=bild(fels(NR))
for i in(1,2): tex[f'natur_netherrack{i}']=bild(fels(NR))
var['netherrack']=2
for i in(1,2):
    sh=fbm(4,3,5,.62)*1.1; riss=np.abs(fbm(3,o=4)); risse=np.clip(1-riss/.05,0,1)*np.clip(fbm(3)+.2,0,1); tex[f'natur_stone{i}']=stein((125,125,125),(125,125,125)); tex[f'natur_dirt{i}']=boden((134,96,67),(130,93,65),.9,[8,44][i-1],(1.5,5))
var['stone']=var['dirt']=2
def mauer(z,rh=32,br=64,dunkel=.35,ks=.5,fleck=.12):
    r=(yy//rh).astype(int); x=(xx+r%2*br/2)%N; q=(x//br).astype(int); w=fbm(9)*.8; u,v=x%br,yy%rh; e=np.minimum(np.minimum(u,br-1-u),np.minimum(v,rh-1-v))+w
    t=rng.uniform(1-fleck,1+fleck,(32,32))[r,q]; h=np.clip(e,0,5)*.9+fbm(10)*.5; return relief(np.array(z,float)*(t*(dunkel+(1-dunkel)*np.clip(e/2.6,0,1)))[...,None],h,ks)*korn(.03)
tex['nether_bricks']=fertig(mauer((52,26,31),32,64),(44,22,26)); tex['red_nether_bricks']=fertig(mauer((84,10,12),32,64),(70,8,10))
def basalt():
    h=np.abs(fbm(2,8,4)); return relief(rampe(norm(h),(0,(40,40,46)),(1,(104,104,110))),h*2.6+fbm(14,28)*.4,.55)*korn()
tex['basalt_side']=fertig(basalt(),(74,74,80)); tex['polished_basalt_side']=fertig(relief((95,95,98),np.sin(xx/N*TAU*8)*1.4+fbm(6)*.3,.5)*korn(),(90,89,92))
e,i,m=zellen(25); tex['basalt_top']=fertig(relief((82,82,86),np.minimum(e,6)+fbm(10)*.5,.5)*rng.uniform(.8,1.2,m)[i][...,None]*(.5+.5*np.clip(e/3,0,1))[...,None],(81,81,86)); tex['polished_basalt_top']=tex['basalt_top']; tex['smooth_basalt']=fertig(relief((72,72,78),fbm(5)*1.4,.5)*korn(),(72,72,78))
BS=((0,(18,16,22)),(.5,(44,38,48)),(1,(84,76,88))); tex['blackstone']=fertig(fels(BS),(43,37,44)); tex['blackstone_top']=fertig(fels(BS),(43,37,44)); tex['polished_blackstone_bricks']=fertig(mauer((50,44,52),32,64),(49,43,51)); tex['polished_blackstone']=fertig(relief((54,49,57),np.clip(rand1,0,6)*.8+fbm(5)*.6,.5)*korn(),(54,49,57))
def seele(ges):
    h=fbm(5)*1.3+fbm(16)*.4; d=np.zeros((N,N))
    if ges:
        for _ in range(5):
            x,y,r=R.uniform(0,N),R.uniform(0,N),R.uniform(13,19); dx=(xx-x+N/2)%N-N/2; dy=(yy-y+N/2)%N-N/2
            for ox,oy,a,b in((-.36,-.12,.2,.26),(.36,-.12,.2,.26),(0,.5,.3,.2)): d=np.maximum(d,np.clip(1.4-np.hypot((dx-ox*r)/(a*r),(dy-oy*r)/(b*r)),0,1))
    return relief(rampe(norm(h),(0,(58,42,33)),(1,(108,84,68))),h-d*3.5,.5)*(1-.62*d)[...,None]*korn(.05)
tex['soul_sand']=fertig(seele(True),(81,62,51)); tex['soul_soil']=fertig(seele(False),(76,58,47))
def kristall(st,n=100,gl=.5):
    e,i,m=zellen(n); a=rng.uniform(0,TAU,m)[i]; t=rng.uniform(.12,.8,m)[i]; h=(np.cos(a)*xx+np.sin(a)*yy); l=t+.16*np.sin(h*.16)+np.clip(1-e/1.4,0,1)*.32; b=rampe(np.clip(l,0,1),*st)
    f=np.clip(1-np.abs(np.sin(h*.05+a))*9,0,1)*.45; return b+255*gl*(f*(e>1.5))[...,None]*.5
tex['glowstone']=bild(kristall(((0,(104,62,28)),(.35,(180,122,54)),(.7,(246,206,110)),(1,(255,248,206))),196,.7))
e,i,m=zellen(64); q=norm(fbm(6)); tex['shroomlight']=fertig(relief(rampe(np.clip(e/14+q*.4,0,1),(0,(190,84,30)),(.5,(246,152,72)),(1,(255,226,160))),np.minimum(e,7)*.5,.4),(241,147,71))
for n,a,b,c in(('nether_wart_block',(74,0,2),(120,4,6),(176,34,28)),('warped_wart_block',(4,78,80),(22,122,122),(60,176,166))):
    e,i,m=zellen(196); tex[n]=bild(relief(rampe(np.clip(e/11,0,1)*.7+rng.random(m)[i]*.3,(0,a),(.5,b),(1,c)),np.sqrt(np.clip(e,0,12))*2.2,.55,.22,18)*korn(.03))
NRB=np.asarray(tex['netherrack'],float)
for n,a,b,c in(('crimson',(84,6,10),(142,22,26),(198,56,50)),('warped',(12,74,72),(26,122,112),(78,184,160))):
    e,i,m=zellen(400); w=norm(fbm(6))[...,None]; o=relief(rampe(np.clip(e/8,0,1)*.6+rng.random(m)[i]*.4,(0,a),(.5,b),(1,c)),np.minimum(e,5)*.8+fbm(12)*.5,.5); tex[n+'_nylium']=bild(o)
    ka=16+fbm(3,12)[0]*4+np.maximum(0,np.sin(xx[0]*.55+fbm(2,5)[0]))**6*15; k=(yy<ka)[...,None]; sch=np.clip(1-(yy-ka)/8,0,1)[...,None]*.45; tex[n+'_nylium_side']=bild(np.where(k,o*(1.1-.016*yy)[...,None],NRB*(1-sch)))
    h=np.abs(fbm(2,9,4)); g=np.clip(1-np.abs(fbm(2,5,3))/.1,0,1); f={'crimson':((60,22,34),(112,44,64),(206,34,44)),'warped':((34,48,56),(56,94,96),(36,196,176))}[n]
    tex[n+'_stem']=bild(relief(rampe(norm(h),(0,f[0]),(1,f[1]))*(1-g[...,None])+np.array(f[2])*g[...,None],h*2+g*1.2,.5)*korn())
    pl=(101,48,70) if n=='crimson' else (43,104,99); tex[n+'_planks']=bretter(pl); q=np.hypot(xx-64+fbm(2)*2,yy-64+fbm(2)*2); inn=farbig(pl,(1+np.sin(q*.8+fbm(4)*.7)*.13)*1.05); tex[n+'_stem_top']=bild(np.where((rand1+fbm(12)*.8<9)[...,None],np.asarray(tex[n+'_stem'],float),inn)); tex['stripped_'+n+'_stem']=fertig(farbig(pl,licht(fbm(2,22,4)*.7,.16)),pl)
def adern(base,f,anz,gl=.35):
    b=np.asarray(base,float).copy(); e,i,m=zellen(400); t=rng.uniform(.6,1.35,m)[i]; k=np.full((N,N),-99.)
    for _ in range(anz):
        x,y=R.uniform(14,N-14),R.uniform(14,N-14); k=np.maximum(k,R.uniform(6,13)-np.hypot(xx-x,(yy-y)*R.uniform(.8,1.5))+fbm(9)*2.4)
    b*=(1-.5*np.clip((k+5)/5,0,1))[...,None]; er=relief(np.array(f,float)*t[...,None],np.minimum(e,5),.5,gl,14); return bild(np.where((k>0)[...,None],er,b))
tex['nether_gold_ore']=adern(tex['natur_netherrack1'],(248,196,52),9,.6); tex['nether_quartz_ore']=adern(tex['natur_netherrack2'],(232,224,214),9,.4)
q=np.hypot(xx-64,yy-64); tex['ancient_debris_side']=fertig(relief(rampe(norm(np.abs(fbm(8,2,4))),(0,(62,44,38)),(1,(130,98,86))),np.abs(fbm(8,2,4))*2.4,.5)*korn(),(96,64,56)); tex['ancient_debris_top']=fertig(relief(rampe(norm(np.sin(q*.33+np.arctan2(yy-64,xx-64)+fbm(4)*.5)),(0,(58,42,36)),(1,(138,108,94))),np.sin(q*.33+np.arctan2(yy-64,xx-64)+fbm(4)*.5)*2,.5)*korn(),(95,66,58))
def glut(M,F,hell):
    y,x=np.mgrid[:M,:M]/M; wel=[(R.randint(-3,3),R.randint(-3,3),R.choice([-1,1]),R.uniform(0,6)) for _ in range(9)]; out=[]
    st=((0,(70,10,4)),(.3,(168,40,8)),(.62,(236,104,16)),(.85,(255,184,48)),(1,(255,244,170)))
    for f in range(F):
        t=f/F; w=.5*np.sin(TAU*(x+y+t)); h=sum(np.sin(TAU*(a*x+b*y+c*t)+p+w)/(1+.3*math.hypot(a,b)) for a,b,c,p in wel); out.append(rampe(np.clip(np.exp(-np.abs(h)*hell)*.8+.12+h*.05,0,1),*st))
    return out
tex['lava_still']=bild(np.vstack(glut(64,32,.75))); tex['lava_flow']=bild(np.vstack(glut(128,16,.75))); meta['lava_still']={'animation':{'frametime':3,'interpolate':True}}; meta['lava_flow']={'animation':{'frametime':4,'interpolate':True}}
e,i,m=zellen(36); kr=np.clip((e-2)/3,0,1)[...,None]; plat=relief(rampe(rng.random(m)[i]*.5+norm(fbm(6))*.5,(0,(44,20,16)),(1,(96,48,36))),np.minimum(e,7)*.6+fbm(12)*.5,.5)
tex['magma']=bild(np.vstack([plat*kr+np.asarray(Image.fromarray(g.astype('uint8')).resize((N,N),Image.BICUBIC),float)*(1-kr) for g in glut(64,8,.4)])); meta['magma']={'animation':{'frametime':8,'interpolate':True}}
# ---------- Metalle, Edelsteine
def metall(z,gl,beulen=1.,sp=(255,255,255),art='platte'):
    ra=np.clip(rand1,0,7)*1.1; nut=np.exp(-((rand1-15)/1.6)**2)*3.2
    if art=='barren':
        r=(yy//32).astype(int); x=(xx+r%2*32)%N; u,v=x%64,yy%32; e=np.minimum(np.minimum(u,63-u),np.minimum(v,31-v)); h=np.clip(e,0,8)*1.0+fbm(5)*.35*beulen; dk=.35+.65*np.clip(e/2,0,1); t=rng.uniform(.92,1.08,(9,9))[r,(x//64).astype(int)]
    else: h=ra-nut+fbm(4)*.55*beulen+fbm(2,40)*.12; dk=.6+.4*np.clip(rand1/2,0,1); t=1
    streif=1+.13*np.sin((xx+yy)/N*TAU*1+.6)+.07*np.sin((xx+yy)/N*TAU*3); return relief(np.array(z,float)*(dk*t*streif)[...,None],h,.42,gl,30,sp)*korn(.012)
tex['gold_block']=bild(metall((242,186,44),.62,1,(255,246,190),'barren')); tex['iron_block']=bild(metall((196,198,202),.4,.7)); tex['netherite_block']=bild(metall((70,63,68),.32,1.2,(214,196,206),'barren')); tex['copper_block']=bild(metall((198,110,80),.42,1,(255,220,196)))
for n,z,f in(('exposed_copper',(168,122,100),.35),('weathered_copper',(112,148,110),.62),('oxidized_copper',(84,166,136),.95)):
    q=np.clip(norm(fbm(4))*1.6-1+f*1.2,0,1)[...,None]; tex[n]=bild(metall((190,108,80),.2)*(1-q)+relief((82,164,134),np.clip(rand1,0,7)*.8+fbm(9)*.8,.45)*q)
for n,st in{'diamond_block':((0,(20,132,140)),(.45,(84,218,214)),(1,(232,255,255))),'emerald_block':((0,(6,96,40)),(.45,(36,196,92)),(1,(200,255,220))),'lapis_block':((0,(14,34,106)),(.5,(34,72,170)),(1,(108,150,232))),'redstone_block':((0,(92,2,0)),(.5,(180,20,8)),(1,(255,104,70))),'amethyst_block':((0,(70,44,120)),(.5,(136,98,194)),(1,(232,206,255)))}.items():
    tex[n]=bild(kristall(st,64,.6)*(.6+.4*np.clip(rand1/3,0,1))[...,None])
tex['coal_block']=fertig(relief(rampe(rng.random(400)[zellen(100)[1]],(0,(10,10,12)),(1,(44,44,48))),np.minimum(zellen(100)[0],6)*.8,.6,.3,16),(20,20,22))
for n,st in{'raw_iron_block':((0,(110,84,62)),(1,(226,192,158))),'raw_gold_block':((0,(160,98,18)),(1,(255,214,86))),'raw_copper_block':((0,(110,58,40)),(.7,(196,116,86)),(1,(90,150,120)))}.items():
    e,i,m=zellen(64); tex[n]=bild(relief(rampe(rng.random(m)[i]*.6+norm(fbm(6))*.4,*st),np.sqrt(np.clip(e,0,14))*2+fbm(10)*.6,.5,.25,16)*(.55+.45*np.clip(e/3,0,1))[...,None])
for n in('top','side','bottom'): tex['quartz_block_'+n]=fertig(relief((236,230,224),np.clip(rand1,0,3)*.5+fbm(3)*.35,.4,.08)*(1-.05*np.clip(1-np.abs(fbm(2))/.09,0,1))[...,None],(236,230,224))
# ---------- Heu, Wolle, Beton, Terrakotta
def stroh(n,steil,L0,st=((0,(84,58,8)),(.45,(176,136,28)),(.8,(224,186,62)),(1,(252,228,130)))):
    im,d=leer()
    for i in range(n):
        x,y=R.uniform(0,W),R.uniform(0,W); L=R.uniform(.5,1)*L0*S; a=(-math.pi/2 if steil else R.uniform(0,TAU))+R.gauss(0,.13 if steil else .2); v=40+185*i/n+R.uniform(-34,34); w=R.uniform(1.4,2.8)*S
        for ox in(-W,0,W):
            for oy in(-W,0,W):
                if -L<x+ox<W+L and -L<y+oy<W+L: halm(d,x+ox,y+oy,L,a,R.uniform(-.15,.15),w,v)
    c,a=klein(im); return rampe((c*a+20*(1-a))/235,*st)
b=stroh(1500,True,46)
for y0 in(28,100):
    dy=yy-y0-np.sin(xx*TAU/64)*1; k=np.clip((6.5-np.abs(dy))*1.2,0,1)[...,None]; b=b*(1-.5*np.clip(1-np.abs(dy-3)/12,0,1)[...,None]); dr=np.sin((xx*2+dy*3)*TAU/32); b=b*(1-k)+relief(farbig((150,34,22),1+dr*.22),dr*1.3-np.abs(dy)*.35,.5)*k
tex['hay_block_side']=bild(b); b=stroh(2300,False,17); q=np.hypot(xx-64,yy-64); tex['hay_block_top']=bild(b*(1+.12*np.sin(q*.36))[...,None])
FA='white orange magenta light_blue yellow lime pink gray light_gray cyan purple blue brown green red black'.split()
WO=((234,236,237),(241,118,20),(190,69,180),(58,175,217),(249,198,40),(112,185,26),(238,141,172),(63,68,72),(142,142,135),(21,138,145),(122,42,173),(53,57,157),(114,72,41),(85,110,28),(161,39,35),(24,24,29))
BE=((207,213,214),(224,97,1),(169,48,159),(36,137,199),(241,175,21),(94,169,24),(214,101,143),(55,58,62),(125,125,115),(21,119,136),(100,32,156),(45,47,143),(96,60,32),(73,91,36),(142,33,33),(12,14,19))
TE=((210,178,161),(162,84,38),(150,88,109),(113,109,138),(186,133,35),(104,118,53),(162,78,79),(58,42,36),(135,107,98),(87,91,91),(118,70,86),(74,60,91),(77,51,36),(76,83,42),(143,61,47),(37,23,16))
u=xx%8-3.5; vv=(yy-np.abs(u)*1.5)%8; mas=np.cos((vv-4)/8*TAU*.98)*-1.1-np.abs(np.abs(u)-2)*.45; hh=mas+fbm(30,14,2)*.35; dunk=(.68+.32*np.clip((mas+1.6)/1.9,0,1))
por=np.clip(fbm(26)-1.7,0,1); hb=fbm(4)*.5-por*2.4; ht=fbm(3,2,5)*.9; hp=fbm(28,o=2)*1.1
for n,w,c,t in zip(FA,WO,BE,TE):
    tex[n+'_wool']=fertig(relief(farbig(w,dunk),hh,.36)*korn(.03),w); tex[n+'_concrete']=fertig(relief(farbig(c,1+fbm(3)*.022),hb,.26)*korn(.014),c); p=tuple(min(255,q+16) for q in c); tex[n+'_concrete_powder']=fertig(relief(p,hp,.12)*korn(.04),p); tex[n+'_terracotta']=fertig(relief(farbig(t,1+fbm(6,1,3)*.04),ht,.36)*korn(.022),t)
tex['terracotta']=fertig(relief(farbig((152,94,68),1+fbm(6,1,3)*.05),ht,.36)*korn(.022),(152,94,68))
# ---------- Gebaut
EI=np.asarray(tex['oak_planks'],float); DU=np.asarray(tex['dark_oak_planks'],float)*1.25
def rahmen(b,f,br=10,innen=None):
    k=(rand1<br)[...,None]; o=np.where(k,f,b); h=np.where(rand1<br,np.minimum(rand1,br-rand1).clip(0,4),0.); o=relief(o,h,.4); return o*(1-.45*np.clip(1-(rand1-br)/7,0,1)*(rand1>=br))[...,None]
b=DU.copy()
for r0 in(8,68):
    b[r0:r0+52]=np.array((30,20,12)); x=6
    while x<N-8:
        w=min(R.randint(8,15),N-6-x); hoch=R.randint(38,49); f=np.array(R.choice([(142,34,30),(34,74,130),(40,104,56),(170,126,40),(98,52,120),(120,76,44),(188,176,150),(38,110,116)]),float); y0=r0+52-hoch; uu=(np.arange(w)-(w-1)/2)/(w/2); s=(1.12-.55*uu**2)[None,:,None]
        t=np.ones((hoch,1,1)); 
        for z in(5,8,hoch-9,hoch-6): t[z]=1.0
        fl=f*s*rng.normal(1,.03,(hoch,w,1)); g=np.array((226,184,84.))*s
        for z in(5,8,hoch-9,hoch-6): fl[z]=g[0]
        if w>10: fl[14:20,3:w-3]=np.array((222,206,170.))*s[:,3:w-3]
        fl[:,0]*=.5; b[y0:y0+hoch,x:x+w]=fl; x+=w
tex['bookshelf']=bild(b)
tex['crafting_table_top']=bild(rahmen(EI*(1-.45*((np.minimum(np.abs(xx-42),np.abs(xx-85))<1.6)|(np.minimum(np.abs(yy-42),np.abs(yy-85))<1.6))*(rand1>12))[...,None],DU,12))
def werkzeug(art):
    im=Image.fromarray(rahmen(EI,DU,9).clip(0,255).astype('uint8')).resize((W,W),Image.BICUBIC); d=ImageDraw.Draw(im); P=lambda *a:[(x*S,y*S) for x,y in a]
    if art: # Saege und Hammer
        for o,g,m,l in((3,(40,26,14),(40,26,14),(40,26,14)),(0,(112,70,34),(172,176,182),(224,228,232))):
            d.polygon(P((30+o,30+o),(46+o,30+o),(56+o,98+o),(30+o,98+o)),fill=m); d.polygon(P((30+o,30+o),(34+o,30+o),(34+o,98+o),(30+o,98+o)),fill=l); d.rounded_rectangle([(26+o)*S,(18+o)*S,(50+o)*S,(34+o)*S],5*S,fill=g)
            d.rectangle([(84+o)*S,(40+o)*S,(91+o)*S,(100+o)*S],fill=g); d.rounded_rectangle([(70+o)*S,(28+o)*S,(105+o)*S,(46+o)*S],3*S,fill=m); d.rectangle([(72+o)*S,(30+o)*S,(103+o)*S,(33+o)*S],fill=l)
    else:
        for o,g,m,l in((3,(40,26,14),(40,26,14),(40,26,14)),(0,(112,70,34),(166,170,176),(220,224,228))):
            d.line(P((34+o,96+o),(84+o,42+o)),fill=g,width=8*S); d.line(P((92+o,96+o),(44+o,44+o)),fill=g,width=8*S); d.polygon(P((76+o,28+o),(98+o,50+o),(90+o,58+o),(68+o,36+o)),fill=m); d.polygon(P((28+o,40+o),(48+o,24+o),(56+o,44+o),(42+o,56+o)),fill=m); d.line(P((29+o,40+o),(48+o,25+o)),fill=l,width=2*S)
    return im.resize((N,N),Image.LANCZOS)
tex['crafting_table_front']=werkzeug(True); tex['crafting_table_side']=werkzeug(False)
of=np.asarray(fertig(mauer((116,116,116),32,64),(112,112,112)),float); gl_=relief((122,122,122),np.clip(rand1,0,6)*.9+fbm(5)*.5,.5)*korn(); tex['furnace_side']=bild(of); tex['furnace_top']=bild(gl_)
def ofen(an):
    b=of.copy(); k=(xx>26)&(xx<101)&(yy>66)&(yy<114)&~((yy<78)&(np.hypot(np.maximum(0,np.abs(xx-63.5)-25),yy-78)>12)); e=np.clip((yy-66)/48,0,1)
    f=rampe(np.clip(e*1.05+fbm(5)*.13-.1,0,1),(0,(30,8,4)),(.4,(170,50,10)),(.75,(250,150,34)),(1,(255,236,150))) if an else rampe(e,(0,(14,13,14)),(1,(44,40,38)))
    r=(xx>20)&(xx<107)&(yy>60)&(yy<120); b=np.where(r[...,None],b*.62,b); b=np.where(k[...,None],f,b); g=k&((xx-26)%15<3.5)&(yy>84); b=np.where(g[...,None],np.array((52,52,56.)),b)
    s=(xx>30)&(xx<97)&(yy>20)&(yy<46); b=np.where(s[...,None],np.where(((yy-20)%9<4)[...,None],np.array((34,33,35.)),of*.95),b); return bild(b)
tex['furnace_front']=ofen(False); tex['furnace_front_on']=ofen(True)
fa=np.asarray(tex['spruce_planks'],float); senk=np.asarray(tex['spruce_planks'].rotate(90),float); b=senk*1.02
for y0 in(16,112): k=np.abs(yy-y0)<7; b=np.where(k[...,None],relief((96,98,104),-np.abs(yy-y0)*.35+fbm(8)*.2,.5,.2),b*(1-.4*np.clip(1-np.abs(yy-y0-3)/12,0,1))[...,None])
tex['barrel_side']=bild(b); q=np.hypot(xx-63.5,yy-63.5)
for n in('top','bottom','top_open'):
    b=rahmen(fa,np.array((98,100,106.)),8)
    if n=='top': b=np.where((q<9)[...,None],np.array((40,26,16.)),b)
    if n=='top_open': b=np.where((rand1>14)[...,None],np.array((26,18,12.))*(1+.4*fbm(6))[...,None],b)
    tex['barrel_'+n]=bild(b)
def tnt():
    s=np.cos((xx%32-15.5)/16*1.45); b=farbig((206,44,32),.45+.62*s)*korn(.03); k=(yy>42)&(yy<86); b=np.where(k[...,None],np.array((236,230,216.))*(.82+.2*s)[...,None],b); im=Image.fromarray(b.clip(0,255).astype('uint8')).resize((W,W)); d=ImageDraw.Draw(im); g=S; f=(34,30,30)
    for x0 in(20,84): d.rectangle([x0*g,50*g,(x0+24)*g,56*g],fill=f); d.rectangle([(x0+9)*g,50*g,(x0+15)*g,79*g],fill=f)
    d.rectangle([52*g,50*g,58*g,79*g],fill=f); d.rectangle([70*g,50*g,76*g,79*g],fill=f); d.polygon([(52*g,50*g),(59*g,50*g),(76*g,79*g),(69*g,79*g)],fill=f); return im.resize((N,N),Image.LANCZOS)
tex['tnt_side']=tnt(); qq=np.hypot(xx%32-15.5,yy%32-15.5)
for n in('top','bottom'): b=np.where((qq<15)[...,None],relief((206,48,36),np.sqrt(np.clip(15**2-qq**2,0,None))*.3,.5),np.array((46,14,12.))); b=np.where((qq<(4 if n=='top' else 0))[...,None],np.array((222,206,170.)),b); tex['tnt_'+n]=bild(b)
def rippen(st,n,ver=1.): s=np.abs(np.sin((xx/N)*math.pi*n+fbm(2)*.12)); return relief(rampe(s*.75+norm(fbm(5))*.25,*st),np.sqrt(s)*5*ver,.4,.1,20)*korn(.02)
KU=((0,(140,62,8)),(.5,(208,112,20)),(1,(244,160,54))); ks=rippen(KU,4); tex['pumpkin_side']=bild(ks); w=np.arctan2(yy-64,xx-64); s=np.abs(np.sin(w*5)); b=relief(rampe(s,*KU),np.sqrt(s)*3*np.clip(q/30,0,1),.4); tex['pumpkin_top']=bild(np.where((q<13+fbm(6)*1.5)[...,None],relief((94,104,42),fbm(8)*1.2-q*.2,.5),b))
def gesicht(an):
    im=Image.new('L',(W,W),0); d=ImageDraw.Draw(im); P=lambda *a:[(x*S,y*S) for x,y in a]; d.polygon(P((24,54),(40,28),(54,54)),fill=255); d.polygon(P((74,54),(88,28),(104,54)),fill=255); d.polygon(P((18,70),(34,78),(42,72),(50,82),(64,76),(78,82),(86,72),(94,78),(110,70),(98,98),(82,106),(74,96),(62,110),(50,98),(42,106),(28,96)),fill=255); k=np.asarray(im.resize((N,N),Image.LANCZOS),float)[...,None]/255; r=np.clip(np.roll(k,(-4,-4),(0,1))-k,0,1)
    f=rampe(np.clip(1-np.hypot(xx-64,yy-84)/70,0,1),(0,(236,120,18)),(1,(255,246,160))) if an else np.ones((N,N,3))*np.array((46,20,6.)); return bild((ks*(1-r*.0))*(1-k)+f*k)
tex['carved_pumpkin']=gesicht(False); tex['jack_o_lantern']=gesicht(True)
ME=((0,(40,66,14)),(.5,(98,136,30)),(1,(166,192,72))); s=norm(np.sin(xx/N*TAU*5+fbm(3,6)*.9)+fbm(8)*.3); tex['melon_side']=bild(relief(rampe(s,*ME),fbm(4)*.7,.4,.08)*korn(.02)); tex['melon_top']=bild(relief(rampe(norm(np.sin(w*8+fbm(4)*.7)+fbm(8)*.3),*ME),fbm(4)*.7,.4)*korn(.02))
# ---------- Eis, Ziegel, Polierte
for n,st in{'packed_ice':((0,(108,150,216)),(1,(178,208,252))),'blue_ice':((0,(66,128,226)),(1,(150,200,255)))}.items(): r=np.clip(1-np.abs(fbm(2,o=5))/.07,0,1)*.6+np.clip(1-np.abs(fbm(4))/.04,0,1)*.4; tex[n]=bild(relief(rampe(norm(fbm(2)),*st),fbm(3)*.8,.3,.12)+60*r[...,None])
a=np.asarray(tex['packed_ice'].convert('RGBA')).copy(); a[...,3]=165; tex['ice']=Image.fromarray(a)
for n,z,rh,br in(('end_stone_bricks',(218,224,162),32,64),('mud_bricks',(137,104,79),32,64),('deepslate_bricks',(72,72,74),32,64),('deepslate_tiles',(56,56,58),32,32),('quartz_bricks',(234,229,221),32,64),('tuff_bricks',(98,102,96),32,64)): tex[n]=fertig(mauer(z,rh,br,.5),z)
for n,v,z in(('polished_andesite','andesite',(132,135,134)),('polished_diorite','diorite',(193,193,195)),('polished_granite','granite',(154,107,89)),('polished_deepslate','deepslate_top',(73,73,74)),('polished_tuff','tuff',(98,104,100))): tex[n]=fertig(relief(np.asarray(tex[v],float),np.clip(rand1,0,5)*.9,.42,.08)*(.7+.3*np.clip(rand1/2,0,1))[...,None],z)
tex['calcite']=fertig(relief((223,224,220),fbm(5)*1.1-np.clip(1-np.abs(fbm(3))/.06,0,1)*1.5,.4),(223,224,220)); tex['dripstone_block']=fertig(relief(rampe(norm(fbm(9,2)),(0,(104,80,66)),(1,(162,134,114))),fbm(9,2)*1.4,.45)*korn(),(134,107,92))
e,i,m=zellen(16); v2=np.sin(fbm(4)*2.4+(xx+yy)*.02); tex['prismarine']=fertig(relief(rampe(rng.random(m)[i]*.4+norm(v2)*.6,(0,(66,128,122)),(1,(134,190,168))),np.minimum(e,6)*.7,.5),(99,156,151)); tex['prismarine_bricks']=fertig(mauer((99,171,158),32,32,.55),(99,171,158)); tex['dark_prismarine']=fertig(mauer((51,91,75),32,32,.5),(51,91,75)); tex['purpur_block']=fertig(mauer((169,125,169),32,32,.6),(169,125,169))
qs=np.minimum(xx%64,63-xx%64); qt=np.minimum(yy%64,63-yy%64); tex['sea_lantern']=bild(kristall(((0,(120,168,164)),(.5,(188,222,212)),(1,(250,255,250))),64,.5)*(.72+.28*np.clip(rand1/6,0,1))[...,None])

# ---------- Feines, weiches Laub: kleine Blaetter, grosse Hell-Dunkel-Polster, ausgefranste Bueschel
def fein(name,n,z,L0,B0,nadel=False):
    pol=fbm(3); pol=np.clip(pol,-1.6,1.6)
    for busch in(False,True):
        im,d=leer(); m=int(n*(1.0 if busch else 1.12)); kn=[((k+R.uniform(-.3,.3))*TAU/11,R.uniform(.25,.37)*W) for k in range(11)]+[((k+R.random())*TAU/6,R.uniform(.08,.17)*W) for k in range(6)]
        for i in range(m):
            t=i/m; L=L0*S*R.uniform(.65,1.25); b=B0*S*R.uniform(.8,1.2); v=92+88*t**1.1+R.uniform(-13,13)
            if busch:
                w,r=R.choice(kn); q=abs(R.gauss(0,.062))*W; p=R.uniform(0,TAU); x=W/2+math.cos(w)*r+math.cos(p)*q; y=W/2+math.sin(w)*r+math.sin(p)*q
                a=math.atan2(y-W/2,x-W/2)+R.gauss(0,.75); 
                if not(L*.6<x<W-L*.6 and L*.6<y<W-L*.6): continue
                blatt(d,x,y,L,b,a,v); continue
            x,y=R.uniform(0,W),R.uniform(0,W); a=R.uniform(0,TAU)
            for ox in(-W,0,W):
                for oy in(-W,0,W):
                    if -L<x+ox<W+L and -L<y+oy<W+L: blatt(d,x+ox,y+oy,L,b,a,v)
        c,a=klein(im,True); g=max(1,c[a>0].mean()); q=np.hypot(xx-64,yy-64)/64
        c=c/g*(1+(.10*pol if not busch else .16-.22*q)); c=1+(c-1)*.8
        if isinstance(z,tuple): o=np.array(z,float)*c[...,None]; tex[name+('_busch' if busch else '')]=Image.fromarray(np.dstack([o,a*255]).clip(0,255).astype('uint8'))
        else: tex[name+('_busch' if busch else '')]=grau(c*z,a)
for n,p in{'oak_leaves':(1250,150,8.5,5),'birch_leaves':(1350,138,7.5,5),'spruce_leaves':(2600,132,11,1.7),'jungle_leaves':(1100,156,9.5,5.2),'acacia_leaves':(2000,152,6.5,3.2),'dark_oak_leaves':(1150,152,9,5.6),'mangrove_leaves':(1250,148,8.5,4.6),
    'cherry_leaves':(1500,(236,176,202),7,5.2),'azalea_leaves':(1300,(96,120,48),8,4.8),'pale_oak_leaves':(1250,(122,132,120),8.5,5)}.items(): fein(n,*p)
# Ranken: Stiele mit kleinen Blaettern, kachelt nach oben und unten
im,d=leer()
for st in range(9):
    x0=(st+.5)*W/9+R.uniform(-9,9)*S; a1,p1=R.uniform(3,8)*S,R.uniform(0,TAU); fx=lambda y: x0+math.sin(y/W*TAU+p1)*a1
    d.line([(fx(y),y) for y in range(-8,W+9,8)],fill=(84,255),width=int(1.4*S))
    for i in range(30):
        y=(i+R.random())*W/30; v=R.uniform(98,190); w=R.choice((-1,1)); a=math.pi/2+w*R.uniform(.5,1.15); L=R.uniform(10,15)*S
        for o in(-W,0,W): blatt(d,fx(y)+math.cos(a)*L*.5,y+o+math.sin(a)*L*.5,L,7.5*S,a,v)
c,a=klein(im,True); tex['vine']=grau(c*(150/c[a>0].mean()),a)

# ---------- Lava: abgekuehlte Schollen, dazwischen Glut. Laeuft ohne Sprung im Kreis und kachelt.
def wellen(n,k0,k1,M,ct=1):
    o=[]
    while len(o)<n:
        a,b=R.randint(-k1,k1),R.randint(-k1,k1); q=math.hypot(a,b)
        if k0<=q<=k1: o.append((a,b,R.choice([-ct,0,ct]),R.uniform(0,TAU),1/q**.6))
    s=math.sqrt(sum(w[4]**2 for w in o)/2); return lambda x,y,t: sum(w*np.sin(TAU*(a*x+b*y+c*t)+p) for a,b,c,p,w in o)/s
def lava(M,F,fluss):
    y,x=np.mgrid[:M,:M]/M; m=2 if fluss else 1; wx,wy,g,r1,r2,f1=wellen(12,1,3*m,M),wellen(12,1,3*m,M),wellen(10,1,2*m,M),wellen(26,2*m,4*m,M),wellen(30,5*m,9*m,M),wellen(70,10*m,24*m,M,0); out=[]
    for f in range(F):
        t=f/F; yt=(y-t) if fluss else y; X=x+wx(x,yt,t)*.022/m; Y=yt+wy(x,yt,t)*.022/m
        a,b=np.abs(r1(X,Y,t)),np.abs(r2(X,Y,t)); k=f1(X,Y,0); h=np.clip(1-a/.85,0,1)**1.25+.36*np.clip(1-b/.5,0,1)**1.6+.13*g(x,yt,t)+.045*k
        o=rampe(np.clip(h,0,1.15),(0,(40,15,12)),(.16,(74,22,12)),(.36,(158,40,8)),(.58,(230,92,14)),(.8,(255,168,44)),(1.15,(255,240,168)))
        kr=np.clip(1-h/.42,0,1); q=(k*.55+b*1.1); li=np.clip(1+((q-np.roll(q,1,0))+(q-np.roll(q,1,1)))*.55,.55,1.7); out.append(o*(1-kr[...,None]+(kr*li)[...,None]))
    return bild(np.vstack(out))
tex['lava_still']=lava(128,20,False); tex['lava_flow']=lava(128,16,True); meta['lava_still']={'animation':{'frametime':6,'interpolate':True}}; meta['lava_flow']={'animation':{'frametime':4,'interpolate':True}}

# ---------- Wolle: weiche Polster mit feinen, wirren Fasern (kein regelmaessiges Muster, sonst flimmert es)
im,d=leer(); d.rectangle((0,0,W,W),fill=(128,255))
for i in range(1500):
    x,y,a,L,k=R.uniform(0,W),R.uniform(0,W),R.uniform(0,TAU),R.uniform(12,30)*S,R.uniform(-2.6,2.6); v=128+R.uniform(-46,46)
    for ox in(-W,0,W):
        for oy in(-W,0,W):
            if -L<x+ox<W+L and -L<y+oy<W+L: halm(d,x+ox,y+oy,L,a,k,R.uniform(1.6,3.4)*S,v)
fas,_=klein(im); fas=(fas-fas.mean())/fas.std(); pol=norm(fbm(6,o=2)); hw=pol*4.2+fas*.75+fbm(14,o=2)*.45
for n,w in zip(FA,WO):
    h=sum(w)/765; z=np.array(w,float); tief=z*(.84 if h>.25 else .74); hoch=z+(255-z)*(.10 if h<.85 else .5)
    v=np.clip(.45+fas*.13+(pol-.5)*.5,0,1)[...,None]; tex[n+'_wool']=fertig(relief(tief*(1-v)+hoch*v,hw,.085),w)

# ---------- Azaleen (die kleinen Baeumchen in den ueppigen Hoehlen) und Hoehlenranken
def bluete(d,x,y,r,a0,f=((226,104,176),(250,160,214))):
    for k in range(5):
        a=a0+k*TAU/5; cx,cy=x+math.cos(a)*r*.62,y+math.sin(a)*r*.62; d.ellipse([cx-r*.5,cy-r*.5,cx+r*.5,cy+r*.5],fill=f[0]+(255,)); d.ellipse([cx-r*.36,cy-r*.4,cx+r*.32,cy+r*.3],fill=f[1]+(255,))
    d.ellipse([x-r*.24,y-r*.24,x+r*.24,y+r*.24],fill=(252,226,120,255))
def mit_blueten(i,n,r=(5,8)):
    g=i.convert('RGBA').resize((W,W),Image.NEAREST); al=np.asarray(i)[...,3]>0; d=ImageDraw.Draw(g); P=[]; v=0
    while len(P)<n and v<4000:
        v+=1; x,y=R.uniform(8,120),R.uniform(8,120)
        if al[int(y),int(x)] and all(math.dist((x,y),p)>17 for p in P): P.append((x,y)); bluete(d,x*S,y*S,R.uniform(*r)*S,R.uniform(0,TAU))
    a=np.asarray(g.resize((N,N),Image.BOX),float).copy(); a[...,3]=np.where(a[...,3]>110,255,0); return Image.fromarray(a.astype('uint8'))
al_=np.asarray(tex['azalea_leaves'],float).copy(); dicht=al_.copy(); lo=al_[...,3]<128; dicht[lo]=np.append(np.array((96,120,48))*.42,255)
def az(maske,hell): b=dicht.copy(); b[...,:3]*=hell[...,None] if hasattr(hell,'ndim') else hell; b[...,3]=maske*255; return Image.fromarray(b.clip(0,255).astype('uint8'))
ma=(rand1+fbm(7)*2.6+fbm(22)*1.4)>4.5; tex['azalea_top']=az(ma,1.08+.1*np.clip(fbm(3),-1,1))
ms=(yy<80+fbm(6)[0]*5+fbm(18)*3.5)&((np.minimum(xx,N-1-xx)+fbm(12)*2)>1); tex['azalea_side']=az(ms,1.1-.0048*yy)
im,d=leer()
for k in(-1,1,-.35,.4,0): halm(d,W/2+k*3*S,W+3,R.uniform(80,96)*S,-math.pi/2+k*.34,k*.45,(7 if k==0 else 5)*S,150)
c,a=klein(im,True); st=np.dstack([rampe(np.clip(c/190+rng.normal(0,.05,(N,N)),0,1),(0,(44,30,18)),(1,(148,112,72))),a*255]); lm=(yy<58+fbm(5)[0]*7+fbm(16)*4)&(np.abs(xx-64)<58+fbm(6)*4); u=dicht.copy(); u[...,:3]*=.62; tex['azalea_plant']=Image.fromarray(np.where(lm[...,None],np.dstack([u[...,:3],np.full((N,N),255.)]),st).clip(0,255).astype('uint8'))
for q,n in(('azalea_top',11),('azalea_side',7),('azalea_leaves',8),('azalea_leaves_busch',7)): tex['flowering_'+q]=mit_blueten(tex[q],n)
def hoehlenranke(ende,licht):
    im=Image.new('RGBA',(W,W),(0,0,0,0)); d=ImageDraw.Draw(im); bis=.8 if ende else 1.02
    for st,(x0,p) in enumerate(((.38,.4),(.62,2.6))):
        fx=lambda y:(x0+.045*math.sin(y/W*TAU+p))*W; b=bis-(.12 if st and ende else 0); P=[(fx(y),y) for y in range(-6,int(W*b),8)]; d.line(P,fill=(74,96,40,255),width=int(2.2*S))
        for i in range(int(17*b)):
            y=(i+.5)*W/17; w=(-1)**i; a=math.pi/2+w*R.uniform(.7,1.15); L=R.uniform(14,20)*S; v=R.uniform(.75,1.2); q=Image.new('LA',(W,W),(0,0)); blatt(ImageDraw.Draw(q),fx(y)+math.cos(a)*L*.5,y+math.sin(a)*L*.5,L,9*S,a,150*v); z=np.asarray(q,float); im.alpha_composite(Image.fromarray(np.dstack([z[...,:1]*np.array((96,130,52))/150,z[...,1:]]).clip(0,255).astype('uint8')))
        d=ImageDraw.Draw(im)
        if licht:
            for y in((.3,.68) if not st else (.5,)): x=fx(y*W); r=8*S; d.ellipse([x-r,y*W-r,x+r,y*W+r*1.15],fill=(206,104,20,255)); d.ellipse([x-r*.78,y*W-r*.8,x+r*.7,y*W+r*.8],fill=(252,176,52,255)); d.ellipse([x-r*.5,y*W-r*.55,x+r*.1,y*W+r*.05],fill=(255,240,170,255))
    a=np.asarray(im.resize((N,N),Image.BOX),float).copy(); a[...,3]=np.where(a[...,3]>110,255,0); return Image.fromarray(a.astype('uint8'))
for n,e_,l_ in(('cave_vines',1,0),('cave_vines_lit',1,1),('cave_vines_plant',0,0),('cave_vines_plant_lit',0,1)): tex[n]=hoehlenranke(e_,l_)
