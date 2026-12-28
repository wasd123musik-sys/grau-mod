# Raender fuer weiche Uebergaenge: jedes Material laeuft ausgefranst ueber den Nachbarblock. Von malen.py eingelesen.
STOFFE='grass_block_top moss_block podzol_top mycelium_top snow crimson_nylium warped_nylium gravel sand red_sand coarse_dirt rooted_dirt dirt mud clay soul_sand soul_soil netherrack stone andesite diorite granite deepslate tuff calcite blackstone basalt_side sandstone'.split()
for nr,n in enumerate(STOFFE):
    b=np.asarray(tex[n].convert('RGB'),float); halme=n in('grass_block_top','moss_block','podzol_top','crimson_nylium','warped_nylium'); weich=n in('sand','red_sand','snow','dirt','mud','clay','soul_sand','soul_soil')
    if halme: f=fbm(3)*.13+fbm(6)*.08+fbm(7,46,2)*.17
    elif weich: f=fbm(3)*.15+fbm(9)*.09+rng.normal(0,.2,(N,N))
    else:
        e,i,m=zellen(196); f=fbm(3)*.15+(rng.random(m)[i]-.5)*.55+rng.normal(0,.07,(N,N))
    for art in('rand','ecke'):
        d=yy/98 if art=='rand' else np.hypot(xx,yy)/98
        k=(1-d+f)>.42; k&=d<1.35
        if art=='rand': k|=yy<2
        k=k.astype(float); z=sum(np.roll(k,(a,c),(0,1)) for a in(-1,0,1) for c in(-1,0,1)); k=np.where(z<=1,0,k)
        in_=np.clip(sum(np.roll(k,(-a,-a),(0,1)) for a in(1,2,3))/3,0,1); o=b*(.86+.14*in_)[...,None]
        im=np.dstack([o,k*255]).clip(0,255).astype('uint8'); tex[f'natur_{art}_{nr}']=Image.fromarray(im).quantize(200,Image.Quantize.FASTOCTREE,dither=Image.Dither.NONE)
