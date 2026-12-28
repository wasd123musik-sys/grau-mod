# Eigene Bilder und Modelle des PvP-Packs. Aufruf im Ordner module/pvp.
import zipfile, io, json, random
from PIL import Image
o={}; R=random.Random(4)
def png(i): b=io.BytesIO(); i.save(b,'PNG'); return b.getvalue()
def leer(n=16): return Image.new('RGBA',(n,n),(0,0,0,0))
M={'wooden':((74,50,24),(150,108,58),(190,146,88)),'stone':((62,62,64),(134,134,136),(178,178,180)),'copper':((110,48,34),(206,116,84),(246,170,136)),'iron':((92,92,98),(208,208,214),(255,255,255)),'golden':((140,84,8),(246,204,58),(255,250,170)),'diamond':((14,92,92),(72,222,210),(196,255,248)),'netherite':((30,26,30),(84,76,84),(134,122,134))}
bilder={}
for n,(d,m,h) in M.items():
    i=leer(); P=lambda x,y,c: i.putpixel((x,y),c+(255,))
    for k in range(6): P(5+k,10-k,m); P(5+k,9-k,h); P(6+k,10-k,d)
    P(11,4,h); P(4,9,d); P(5,10,d); P(6,11,d); P(4,10,d); P(5,11,d); P(3,8,d); P(7,12,d)
    for k,c in((3,(120,80,40)),(2,(84,54,26))): P(k,14-k+1,c)
    P(3,11,(84,54,26)); P(4,11,(120,80,40)); P(2,12,(120,80,40)); P(1,14,d)
    o[f'textures/item/{n}_sword.png']=png(i); bilder[n]=i
for n,F in(('fire',((255,240,150),(255,170,40),(224,80,14))),('soul_fire',((200,255,255),(70,220,230),(20,130,160)))):
    for t in(0,1):
        i=leer(); 
        for x in range(16):
            h=R.choice((2,3,3,4,5))
            for y in range(h): i.putpixel((x,15-y),(F[0] if y==0 else F[1] if y<h-1 else F[2])+(255,))
        o[f'textures/block/{n}_{t}.png']=png(i); bilder[n+str(t)]=i
o['textures/misc/underwater.png']=png(leer()); o['textures/misc/pumpkinblur.png']=png(leer())
D=lambda r,t,s:{'rotation':r,'translation':t,'scale':[s]*3}
o['models/item/handheld.json']=json.dumps({'parent':'item/generated','display':{
  'thirdperson_righthand':D([0,-90,55],[0,3,.5],.6),'thirdperson_lefthand':D([0,90,-55],[0,3,.5],.6),
  'firstperson_righthand':D([0,-90,25],[2.2,1.7,1.1],.42),'firstperson_lefthand':D([0,90,-25],[2.2,1.7,1.1],.42)}})
o['models/item/totem_of_undying.json']=json.dumps({'parent':'item/generated','textures':{'layer0':'item/totem_of_undying'},'display':{
  'firstperson_righthand':D([0,-90,25],[2.4,1.2,1.1],.34),'firstperson_lefthand':D([0,90,-25],[2.4,1.2,1.1],.34)}})
with zipfile.ZipFile('res/pack.zip','w',zipfile.ZIP_DEFLATED) as z:
    for k in sorted(o): z.writestr(zipfile.ZipInfo('assets/minecraft/'+k,(2026,1,1,0,0,0)),o[k],zipfile.ZIP_DEFLATED)
v=Image.new('RGB',(9*132,132),(110,130,110))
for j,n in enumerate([*M,'fire0','soul_fire1']): i=bilder[n].resize((128,128),0); v.paste(i,(j*132,2),i)
v.save('/tmp/pvp.png')
