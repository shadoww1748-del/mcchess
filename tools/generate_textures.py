from PIL import Image, ImageDraw, ImageFilter, ImageChops
import os, json
S=512; OUT='src/main/resources/assets/mcchess/textures/gui'
os.makedirs(OUT+'/pieces',exist_ok=True); os.makedirs('build',exist_ok=True)
def mask(): 
    m=Image.new('L',(S,S),0); return m,ImageDraw.Draw(m)
def E(d,cx,cy,rx,ry,f=255): d.ellipse([cx-rx,cy-ry,cx+rx,cy+ry],fill=f)
def R(d,x0,y0,x1,y1,r=14,f=255): d.rounded_rectangle([x0,y0,x1,y1],r,fill=f)
def P(d,pts,f=255): d.polygon(pts,fill=f)
def base(d,w):
    R(d,256-w,420,256+w,464,20); R(d,256-w+28,390,256+w-28,430,16)
def shape(kind):
    m,d=mask(); lines=[]
    if kind=='p':
        base(d,128); P(d,[(214,230),(298,230),(344,394),(168,394)]); R(d,188,218,324,252,16); E(d,256,160,66,66)
    if kind=='r':
        base(d,148); P(d,[(188,210),(324,210),(346,394),(166,394)]); R(d,150,150,362,224,10)
        for x in (150,230,314): R(d,x,88,x+48,170,8)
        lines=[((176,224),(336,224)),((176,390),(336,390))]
    if kind=='n':
        base(d,146)
        P(d,[(160,394),(372,394),(380,300),(366,220),(330,150),(276,108),(262,62),(232,104),(204,68),(196,126),(150,178),(96,262),(92,304),(120,336),(160,330),(196,292),(256,276),(232,326),(182,364)])
        lines=[((300,160),(338,240)),((338,240),(340,370))]
    if kind=='b':
        base(d,140); P(d,[(216,300),(296,300),(336,394),(176,394)]); R(d,184,292,328,326,15)
        E(d,256,210,78,100); P(d,[(196,160),(256,82),(316,160)]); E(d,256,82,28,28)
        lines=[((256,166),(256,250)),((220,206),(292,206))]
    if kind=='q':
        base(d,156); P(d,[(172,394),(340,394),(330,300),(406,142),(326,246),(320,104),(280,238),(256,82),(232,238),(192,104),(186,246),(106,142),(182,300)])
        for x,y in ((106,136),(192,98),(256,74),(320,98),(406,136)): E(d,x,y,27,27)
        lines=[((184,312),(328,312)),((176,390),(336,390))]
    if kind=='k':
        base(d,156); P(d,[(178,394),(334,394),(322,290),(182,290)])
        E(d,188,236,74,66); E(d,324,236,74,66); P(d,[(116,244),(186,314),(326,314),(396,244),(256,190)]); E(d,256,206,54,62)
        R(d,238,48,274,170,8); R(d,204,78,308,114,8)
        lines=[((184,308),(328,308)),((256,200),(256,290)),((176,390),(336,390))]
    return m,lines
def vgrad(a,b):
    g=Image.new('RGB',(1,S))
    for y in range(S): g.putpixel((0,y),tuple(int(a[i]+(b[i]-a[i])*y/S) for i in range(3)))
    return g.resize((S,S))
def piece(kind,white):
    m,lines=shape(kind)
    outline=m.filter(ImageFilter.MaxFilter(21))
    ink=(62,40,28) if white else (14,10,9)
    img=Image.new('RGBA',(S,S),(0,0,0,0))
    sh=Image.new('L',(S,S),0); sh.paste(outline,(10,16)); sh=sh.filter(ImageFilter.GaussianBlur(13)).point(lambda v:int(v*.42))
    img.paste((0,0,0,255),(0,0),sh)
    img.alpha_composite(Image.composite(Image.new('RGBA',(S,S),ink+(255,)),Image.new('RGBA',(S,S),(0,0,0,0)),outline))
    fill=vgrad((255,251,238),(216,192,150)) if white else vgrad((92,80,76),(32,26,26))
    img.paste(fill,(0,0),m)
    # блик слева
    shifted=Image.new('L',(S,S),0); shifted.paste(m,(20,8))
    rim=ImageChops.subtract(m,shifted).filter(ImageFilter.GaussianBlur(4))
    img.paste((255,255,255) if white else (156,140,132),(0,0),ImageChops.multiply(rim,m))
    d=ImageDraw.Draw(img)
    line=ink if white else (178,162,150)
    for a,b in lines: d.line([a,b],fill=line+(255,),width=13)
    if kind=='n': d.ellipse([192,164,218,190],fill=line+(255,))
    return img.resize((128,128),Image.LANCZOS)
def save(img,name):
    img.save(f'{OUT}/{name}.png')
    json.dump({"texture":{"blur":True,"clamp":True}},open(f'{OUT}/{name}.png.mcmeta','w'))
for k in 'prnbqk':
    for c in 'wb': save(piece(k,c=='w'),f'pieces/{c}{k}')
def marker(draw,blur=2):
    a=Image.new('L',(S,S),0); draw(ImageDraw.Draw(a)); a=a.filter(ImageFilter.GaussianBlur(blur))
    return a
def solid(rgb,a):
    i=Image.new('RGBA',(S,S),rgb+(0,)); i.putalpha(a); return i.resize((128,128),Image.LANCZOS)
save(solid((30,70,35),marker(lambda d:d.ellipse([180,180,332,332],fill=130))),'dot')
save(solid((30,70,35),marker(lambda d:d.ellipse([18,18,494,494],outline=150,width=46))),'ring')
def glow(d):
    for r in range(250,0,-5): d.ellipse([256-r,256-r,256+r,256+r],fill=int(235*min(1,(250-r)/150)))
save(solid((214,36,30),marker(glow,12)),'check')
# превью для проверки: начальная расстановка
T=128; board=Image.new('RGBA',(T*8,T*8))
d=ImageDraw.Draw(board)
for r in range(8):
    for f in range(8): d.rectangle([f*T,r*T,f*T+T,r*T+T],fill=(236,214,172) if (r+f)%2==0 else (164,111,72))
def put(n,f,r): board.alpha_composite(Image.open(f'{OUT}/{n}.png').convert('RGBA'),(f*T,r*T))
def tint(f,r,c): o=Image.new('RGBA',(T,T),c); board.alpha_composite(o,(f*T,r*T))
tint(4,6,(245,205,60,120)); tint(4,4,(245,205,60,120)); tint(6,7,(80,160,90,140))
for f,k in enumerate('rnbqkbnr'):
    put('pieces/b'+k,f,0); put('pieces/bp',f,1); put('pieces/w'+k,f,7)
    if f!=4: put('pieces/wp',f,6)
put('pieces/wp',4,4); put('dot',5,5); put('dot',7,5)
board.convert('RGB').save('build/preview.png')
