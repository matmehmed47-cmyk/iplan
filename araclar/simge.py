# iPlan simgesi: mor degrade kare, beyaz "i" noktası + onay işareti
from PIL import Image, ImageDraw, ImageFilter
import sys, os
def ciz(N=1024, yuvarlak=True):
    img = Image.new('RGBA', (N, N), (0,0,0,0))
    g = Image.new('RGBA', (N, N))
    px = g.load()
    a, b = (79, 70, 229), (157, 108, 255)
    for y in range(N):
        for x in range(N):
            t = (x*0.45 + y*0.55)/N
            px[x,y] = tuple(int(a[i]+(b[i]-a[i])*t) for i in range(3)) + (255,)
    maske = Image.new('L', (N, N), 0)
    ImageDraw.Draw(maske).rounded_rectangle([0,0,N-1,N-1], radius=int(N*0.23) if yuvarlak else 0, fill=255)
    img.paste(g, (0,0), maske)
    # parıltı
    p = Image.new('L', (N, N), 0); ImageDraw.Draw(p).ellipse([-N*0.3, -N*0.55, N*0.9, N*0.35], fill=60)
    p = p.filter(ImageFilter.GaussianBlur(N*0.06))
    beyaz = Image.new('RGBA', (N,N), (255,255,255,255))
    img.paste(beyaz, (0,0), Image.composite(p, Image.new('L',(N,N),0), maske))
    d = ImageDraw.Draw(img)
    w = int(N*0.105)
    # "i" noktası
    cx, cy, r = N*0.33, N*0.30, N*0.075
    d.ellipse([cx-r, cy-r, cx+r, cy+r], fill='white')
    # onay işareti ("i"nin gövdesi gibi başlar)
    pts = [(N*0.33, N*0.47), (N*0.33, N*0.70), (N*0.74, N*0.33)]
    gol = Image.new('RGBA', (N,N), (0,0,0,0)); gd = ImageDraw.Draw(gol)
    gd.line(pts, fill=(30,20,90,110), width=w, joint='curve')
    gol = gol.filter(ImageFilter.GaussianBlur(N*0.02)); gol = gol.transform(gol.size, Image.AFFINE, (1,0,0,0,1,-N*0.02))
    img.alpha_composite(gol)
    d.line(pts, fill='white', width=w, joint='curve')
    for (x, y) in [pts[0], pts[2]]:
        d.ellipse([x-w/2, y-w/2, x+w/2, y+w/2], fill='white')
    return img
os.chdir(sys.argv[1])
b = ciz(1024)
for s in (512, 192):
    b.resize((s, s), Image.LANCZOS).save(f'simge-{s}.png')
b.resize((180,180), Image.LANCZOS).save('apple-touch.png')
print('tamam')
