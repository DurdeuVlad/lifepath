import math
from lib import *
from px import S

def bg_radial(img,inner,outer,cx=16,cy=16,R=22,steps=4):
    px=img.load(); a=hx(inner); b=hx(outer)
    for y in range(N):
        for x in range(N):
            t=min(1,math.hypot(x+.5-cx,y+.5-cy)/R); t=round(t*steps)/steps
            px[x,y]=mix(a,b,t)

def face8(img,x0,y0,rs,key,sc=3):
    px=img.load()
    for j,r in enumerate(rs):
        for i,ch in enumerate(r):
            c=key.get(ch)
            if c is None: continue
            for a in range(sc):
                for b in range(sc): px[x0+i*sc+a,y0+j*sc+b]=hx(c)

HUM={'H':'#4a2c17','h':'#6b4024','S':'#e2ad86','s':'#c98d66','W':'#f4f4f4','E':'#2f58b0','M':'#9a5a44','B':'#3a2412'}
DRA={'R':'#9b1b2e','r':'#c9354a','q':'#ef6f7f','Y':'#ffd166','K':'#1c0a0a','m':'#64101f'}

def l_split():
    img=canvas(); bg_radial(img,'#2f7d74','#0d2129',cy=17,R=23,steps=5)
    rs=['HHHHHHRRRRRR',
        'HHHHHHRRqRRR',
        'HhHHhHrRRqRR',
        'SSSSSSrrrrrr',
        'SbbSSSrBBBrr',
        'SWESSSYKYrrr',
        'SSSSsSrrrrqr',
        'SSSSnsrqrrrr',
        'SSSSSSrrrrrr',
        'SSSMMMmmmrrr',
        'SSSSSSrFrFrr',
        'sSSSSSrrrrrR']
    key=dict(HUM); key.update(DRA); key.update({'b':'#3a2412','n':'#c98d66','B':'#64101f','F':'#fbf8f0','m':'#350611'})
    lay=Image.new('RGBA',(N,N),(0,0,0,0)); face8(lay,4,7,rs,key,sc=2)
    paste(img,lay,outline='#071014')
    hl=Image.new('RGBA',(N,N),(0,0,0,0))
    rows(hl,20,0,['.........YY',
                  '........YYw',
                  '.......YYYw',
                  '......YYYw.',
                  '....YYYYw..',
                  '..YYYYYw...',
                  'YYYYYY.....'],{'Y':'#d8ad3c','w':'#fff08a'})
    paste(img,hl,outline='#3a2205')
    px=img.load()
    for y in range(7,31): px[16,y]=mix(px[16,y],hx('#e8fffb'),.35)
    return img

def l_sign():
    img=canvas(); vbands(img,['#1d3557','#2e5e8a','#4f8fbf','#8cc6e6'],0,22,dither=False)
    px=img.load()
    for y in range(22,N):
        for x in range(N):
            px[x,y]=hx('#5fa63c' if y==22 else ('#4d8c2f' if (x+y)%3 else '#3f7a2a'))
    # dirt path into distance
    for y in range(22,N):
        k=y-22; l=15-k; r=16+k
        for x in range(max(0,l),min(N-1,r)+1): px[x,y]=hx('#a8865a' if (x+y)%4 else '#8c6c44')
    s=S(32)
    s.rect(15,6,16,29,'dwood')
    # three boards
    def board(x0,x1,y0,mat,left):
        s.rect(x0,y0,x1,y0+3,mat)
        if left:
            for k in range(3): s.rect(x0-1-k,y0+k-1+1 if k else y0, x0-1-k, y0+3-(k if k else 0),mat)
        else:
            for k in range(3): s.rect(x1+1+k,y0+k-1+1 if k else y0, x1+1+k, y0+3-(k if k else 0),mat)
    board(6,14,6,'red',True); board(17,25,11,'blueink',False); board(6,14,16,'verdant',True)
    paste(img,s.render(),outline='#0b0f16')
    # glyphs on boards: tiny white marks
    rows(img,7,8,['W.W.W'],{'W':'#ffffff'}); rows(img,20,12,['W.W.W'],{'W':'#ffffff'}); rows(img,7,17,['W.W.W'],{'W':'#ffffff'})
    return img

def l_trio():
    img=canvas(); bg_radial(img,'#6b4aa6','#1a1230',cy=14,R=25,steps=5)
    heads=[
     (1,13,['HHHHH','HSSSH','WESEW','SSSSS','SMMMS'],{'H':'#4a2c17','S':'#e2ad86','W':'#f4f4f4','E':'#2f58b0','M':'#9a5a44'}),
     (21,13,['IIIII','iiiii','CiiiC','iIIIi','iiiii'],{'I':'#4d505a','i':'#a7adb8','C':'#4fd0c9'}),
     (11,6,['RRRRR','rrrrr','YKrKY','rrrrr','rFrFr'],{'R':'#9b1b2e','r':'#c9354a','Y':'#ffd166','K':'#1c0a0a','F':'#fbf8f0'}),
    ]
    for x0,y0,rs,key in heads:
        lay=Image.new('RGBA',(N,N),(0,0,0,0)); face8(lay,x0,y0,rs,key,sc=2); paste(img,lay,outline='#0a0d12')
    hl=Image.new('RGBA',(N,N),(0,0,0,0))
    rows(hl,10,1,['YY........YY','.YY......YY.','..Y......Y..','..YY....YY..'],{'Y':'#d8ad3c'})
    paste(img,hl,outline='#3a2205')
    # labels: three pillars under the heads
    px=img.load()
    for y in range(25,N):
        for x in range(N): px[x,y]=hx('#2a1f44' if y>25 else '#3d2d63')
    for (x,y) in [(4,4),(27,5),(6,9),(25,9),(15,20),(16,22)]:
        px[x,y]=hx('#fff08a')
    return img

if __name__=='__main__':
    for n,f in [('l1_split',l_split),('l2_sign',l_sign),('l3_trio',l_trio)]:
        im=f(); export(im,f'out_{n}.png'); im.save(f'raw_{n}.png')
    from PIL import Image as I
    W=I.new('RGB',(266*3+10,276),(29,29,29))
    for i,n in enumerate(['l1_split','l2_sign','l3_trio']): W.paste(I.open(f'out_{n}.png').resize((256,256),I.NEAREST),(10+i*266,10))
    W.save('prev_life.png')
