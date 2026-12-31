"""Paints the skin of the pilot in the trailer: short dark hair, goggles on the forehead, a grey work suit with orange and blue marks."""
import pathlib, random
from PIL import Image
R=random.Random(7); im=Image.new('RGBA',(64,64),(0,0,0,0)); px=im.load()
SKIN=(214,160,122); HAIR=(58,42,34); SUIT=(74,82,94); DARK=(46,52,62); ORANGE=(232,126,42); BLUE=(96,214,255); GLOVE=(52,46,44); BOOT=(40,38,40); METAL=(150,160,172)
def box(x,y,w,h,c,n=6):
    for i in range(x,x+w):
        for j in range(y,y+h):
            d=R.randint(-n,n); px[i,j]=tuple(max(0,min(255,v+d)) for v in c)+(255,)
def faces(u,v,w,h,d): return {'top':(u+d,v,w,d),'bottom':(u+d+w,v,w,d),'right':(u,v+d,d,h),'front':(u+d,v+d,w,h),'left':(u+d+w,v+d,d,h),'back':(u+2*d+w,v+d,w,h)}
def part(u,v,w,h,d,c):
    f=faces(u,v,w,h,d)
    for a in f.values(): box(*a,c)
    return f
# head
f=part(0,0,8,8,8,SKIN); box(*f['top'],HAIR)
for s in ('right','left'): x,y,w,h=f[s]; box(x,y,w,3,HAIR); box(x+(0 if s=='right' else 4),y+3,4,2,HAIR)
x,y,w,h=f['back']; box(x,y,w,6,HAIR)
x,y,w,h=f['front']; box(x,y,w,2,HAIR); box(x,y+2,1,1,HAIR); box(x+7,y+2,1,1,HAIR)
for e in (1,5): px[x+e,y+4]=(245,245,245,255); px[x+e+1,y+4]=(62,98,120,255); 
px[x+2,y+4]=(62,98,120,255); px[x+1,y+4]=(245,245,245,255); px[x+5,y+4]=(62,98,120,255); px[x+6,y+4]=(245,245,245,255)
for e in (1,2,5,6): px[x+e,y+3]=(70,50,40,255)
for e in (3,4): px[x+e,y+6]=(168,104,84,255)
# goggles on the second layer, pushed up
g=faces(32,0,8,8,8); 
for s in ('right','left','back'): x,y,w,h=g[s]; box(x,y+1,w,1,(38,34,34),3)
x,y,w,h=g['front']; box(x,y,w,3,(38,34,34),3)
for a in (1,5): box(x+a,y,2,2,BLUE,8); 
px[x+1,y]=(214,246,255,255); px[x+5,y]=(214,246,255,255)
# body
f=part(16,16,8,12,4,SUIT); x,y,w,h=f['front']
box(x+3,y,2,1,SKIN); box(x+2,y,1,2,DARK); box(x+5,y,1,2,DARK); box(x+3,y+1,2,8,DARK,3)
box(x+1,y+3,2,2,DARK); box(x+5,y+3,2,1,ORANGE); box(x,y+9,w,1,(60,44,34)); box(x+3,y+9,2,1,METAL)
for s in ('right','left','back'): a,b,c,d=f[s]; box(a,b+9,c,1,(60,44,34))
a,b,c,d=f['back']; box(a+1,b+2,6,1,ORANGE); box(a+2,b+4,4,3,DARK)
# arms
for u,v in ((40,16),(32,48)):
    f=part(u,v,4,12,4,SUIT)
    for s in ('right','front','left','back'): a,b,c,d=f[s]; box(a,b,c,1,ORANGE); box(a,b+8,c,1,DARK); box(a,b+9,c,3,GLOVE)
    box(*f['bottom'],GLOVE)
# legs
for u,v in ((0,16),(16,48)):
    f=part(u,v,4,12,4,DARK)
    for s in ('right','front','left','back'): a,b,c,d=f[s]; box(a,b+8,c,4,BOOT); box(a,b+8,c,1,(70,66,66))
    a,b,c,d=f['front']; box(a,b+4,c,2,SUIT)
    box(*f['bottom'],BOOT)
im.save(pathlib.Path(__file__).resolve().parent.parent/'src/harness/resources/pilot.png')
