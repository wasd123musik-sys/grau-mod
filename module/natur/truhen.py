# Truhen von Hand. Jede Seite ist oben/unten gleich aufgebaut, weil Minecraft die Seiten teils auf dem Kopf benutzt.
Q=8
def feld(w,h,art,rahm=True):
    "eine Kistenseite, w mal h Einheiten, als Bild"
    W_,H_=w*Q,h*Q; y,x=np.mgrid[:H_,:W_].astype(float); g=lambda b:np.tile(np.asarray(b,float),(2,2,1))[:H_,:W_]
    ra=np.minimum(y,H_-1-y); 
    if rahm: ra=np.minimum(ra,np.minimum(x,W_-1-x))
    def rel(z,hh,k,gl=0,sp=(255,255,255)):
        gx=np.gradient(hh,axis=1)*2*k; gy=np.gradient(hh,axis=0)*2*k; n=1/np.sqrt(1+gx*gx+gy*gy); z=np.array(z,float); z=z if z.ndim==3 else z[None,None]
        return z*np.clip((gx*.45+gy*.55+.7)*n/.7,.3,1.5)[...,None]+np.array(sp,float)*(gl*np.clip((gx*.24+gy*.3+.92)*n,0,1)**22)[...,None]
    b=11
    if art=='holz':
        innen=g(tex['oak_planks'])*np.array((.98,.9,.8)); rm=g(tex['dark_oak_planks'])*1.35+np.array((14,8,2))
    elif art=='ender':
        innen=g(tex['obsidian'])*1.25+np.array((6,10,16)); rm=g(tex['polished_blackstone'])*np.array((.62,.78,.86))
    k=ra<b; hh=np.where(k,np.minimum(ra,b-ra).clip(0,4)*1.0,0.); o=rel(np.where(k[...,None],rm,innen*(1-.5*np.clip(1-(ra-b)/8,0,1))[...,None]),hh,.32)
    if art=='ender':
        # leuchtende Adern und in der Mitte ein Auge
        n1=np.tile(np.abs(fbm(3,o=4)),(2,2))[:H_,:W_]; gl=np.clip(1-n1/.07,0,1)*(ra>b+1); o=o+gl[...,None]*np.array((30,190,170))
        if min(W_,H_)>=70 or h==5:
            r=min(W_,H_)*(.27 if h>5 else .2); q=np.hypot((x-W_/2+.5)/1.5,y-H_/2+.5)
            if h>5:
                o=np.where((q<r+3)[...,None],np.array((10,20,26.)),o); iris=np.clip(1-q/r,0,1); o=np.where((q<r)[...,None],np.array((24,150,132))*(.45+.9*iris)[...,None]+np.array((120,255,210))*(iris**3)[...,None],o); sl=np.hypot((x-W_/2+.5)*2.1,(y-H_/2+.5)*.62)<r*.52; o=np.where(sl[...,None],np.array((6,16,22.)),o)
                gl=np.exp(-np.clip(q-r,0,None)/7)*(q>=r); o=o+gl[...,None]*np.array((20,110,96))
    # Beschlaege an den Ecken
    if rahm:
        e=np.maximum(np.minimum(x,W_-1-x),np.minimum(y,H_-1-y)); ec=(e<17)&(ra<b); me=(150,154,162) if art=='holz' else (44,132,120); o=np.where(ec[...,None],rel(np.array(me,float)*np.ones((H_,W_,3)),np.minimum(ra,b-ra).clip(0,3)*1.,.35,.35),o)
        for cy in(5.5,H_-6.5):
            for cx in(5.5,W_-6.5): q=np.hypot(x-cx,y-cy); o=np.where((q<2.6)[...,None],np.array(me)*(1.35-.16*q)[...,None],o)
    return o
def innenraum(w,h,art):
    W_,H_=w*Q,h*Q; y,x=np.mgrid[:H_,:W_]; ra=np.minimum(np.minimum(x,W_-1-x),np.minimum(y,H_-1-y)); f=feld(w,h,art); d=np.array((34,22,12.) if art=='holz' else (6,10,16.))
    return np.where((ra<9)[...,None],f,d*(.55+.6*np.exp(-(ra-9)/16))[...,None])
def saum(b,br,art,rahm):
    # Deckel und Unterteil liegen im Spiel eine Einheit uebereinander. Der oberste und unterste Streifen ist darum
    # ueberall genau gleich, sonst flackern die beiden Bilder gegeneinander.
    z=feld(br,10,art,rahm)[5]*.62; b=b.copy(); b[:Q]=z; b[-Q:]=z; return b
def truhe(art,w,rot=False):
    a=np.zeros((64*Q,64*Q,4)); 
    def setz(u,v,b): h_,w_=b.shape[:2]; a[v*Q:v*Q+h_,u*Q:u*Q+w_,:3]=b; a[v*Q:v*Q+h_,u*Q:u*Q+w_,3]=255
    fr=w==14; D=14
    for v0,hoch in((0,5),(19,10)):
        for u in(D,D+w): setz(u,v0,feld(w,D,art,fr) if v0==0 else innenraum(w,D,art))
        for u,br in((0,D),(D,w),(D+w,D),(D+w+D,w)): setz(u,v0+D,saum(feld(br,hoch,art,fr or br==D),br,art,fr or br==D))
    s=np.zeros((5*Q,6*Q,3)); y,x=np.mgrid[:5*Q,:6*Q]; me=np.array((178,182,190.) if art=='holz' else (60,200,176.)); me=np.array((196,60,48.)) if rot else me
    s[:]=me*(.82+.18*np.sin(x*.5))[...,None]; s*=np.where((y%(4*Q)<2)|(x%Q<1),.55,1.)[...,None]; k=(np.hypot(x%(2*Q)-Q+.5,y-Q*3)<3.2); s[k]=(20,18,20)
    a[:5*Q,:6*Q,:3]=s; a[:5*Q,:6*Q,3]=255
    # halb so gross reicht und flimmert in der Entfernung nicht
    return Image.fromarray(a.clip(0,255).astype('uint8')).resize((256,256),Image.BOX)
extra={}
for n,rot in(('normal',False),('trapped',True)):
    extra[n]=truhe('holz',14,rot)
    for s_ in('left','right'): extra[f'{n}_{s_}']=truhe('holz',15,rot)
extra['ender']=truhe('ender',14)
v_=Image.new('RGB',(1560,520),(90,110,90)); 
for j,n in enumerate(('normal','ender','normal_left')): v_.paste(extra[n].resize((512,512),0),(j*520,4),extra[n].resize((512,512),0))
v_.save('/tmp/truhe.png')
