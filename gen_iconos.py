from PIL import Image, ImageDraw, ImageFont
F='/workspace/tv-multipantalla/app/assets/fonts/'
AMB=(255,176,32); TIN=(17,19,23); PAP=(243,238,228); GR=(48,52,60)
def plano(d, x, y, s, sel=0):
    g=max(2,s//28); c=(s-g)//2
    cols=[AMB,GR,GR,GR]
    pos=[(0,0),(1,0),(0,1),(1,1)]
    for i,(cx,cy) in enumerate(pos):
        x0=x+cx*(c+g); y0=y+cy*(c+g)
        d.rounded_rectangle([x0,y0,x0+c,y0+c*0.62*0+c], radius=max(2,s//22), fill=cols[i])
def banner(W=320,H=180,out='res/drawable-xhdpi/banner.png'):
    im=Image.new('RGB',(W,H),TIN); d=ImageDraw.Draw(im)
    s=int(H*0.42); x=int(W*0.065); y=(H-s)//2
    g=max(3,s//20); cw=(s*4//3-g)//2; ch=(s-g)//2
    tot=cw*2+g
    cols=[AMB,(58,63,72),(58,63,72),(58,63,72)]
    for i in range(4):
        cx=i%2; cy=i//2
        x0=x+cx*(cw+g); y0=y+cy*(ch+g)
        d.rounded_rectangle([x0,y0,x0+cw,y0+ch], radius=4, fill=cols[i])
    # ejes
    d.line([x+tot/2, y-H*0.04, x+tot/2, y+s+H*0.04], fill=PAP, width=max(1,H//90))
    d.line([x-H*0.04, y+s/2, x+tot+H*0.04, y+s/2], fill=PAP, width=max(1,H//90))
    f=ImageFont.truetype(F+'BarlowCondensed-SemiBold.ttf', int(H*0.205))
    f2=ImageFont.truetype(F+'Barlow-SemiBold.ttf', int(H*0.074))
    tx=x+tot+int(W*0.055)
    d.text((tx, H*0.31), 'Cuadrantes', font=f, fill=PAP)
    d.text((tx+1, H*0.57), 'cuatro pantallas en una', font=f2, fill=(154,160,166))
    im.save(out)
def icono(S,out):
    im=Image.new('RGBA',(S,S),(0,0,0,0)); d=ImageDraw.Draw(im)
    d.rounded_rectangle([0,0,S-1,S-1], radius=S//5, fill=TIN)
    m=S//5; g=max(2,S//24); c=(S-2*m-g)//2
    cols=[AMB,(58,63,72),(58,63,72),(58,63,72)]
    for i in range(4):
        x0=m+(i%2)*(c+g); y0=m+(i//2)*(c+g)
        d.rounded_rectangle([x0,y0,x0+c,y0+c], radius=max(2,S//28), fill=cols[i])
    im.save(out)
banner()
banner(1280,720,'../capturas/banner_grande.png')
icono(96,'res/mipmap-xhdpi/ic_launcher.png')
import os; os.makedirs('res/mipmap-xxhdpi',exist_ok=True); icono(144,'res/mipmap-xxhdpi/ic_launcher.png')
