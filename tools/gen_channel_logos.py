import glob,os,sys,json
from PIL import Image,ImageDraw
W,H=288,123; out=sys.argv[1]; os.makedirs(out,exist_ok=True)
for f in glob.glob('raw/*.png'):
    im=Image.open(f); n=os.path.basename(f)[:-4]; a=im.getchannel('A')
    opaque=sum(a.resize((40,40)).getdata())/1600>245
    if opaque:
        p=[im.getpixel(q)[:3] for q in((1,1),(im.width-2,1),(1,im.height-2),(im.width-2,im.height-2))]
        same=all(max(abs(p[0][k]-q[k]) for k in range(3))<24 for q in p); bg=p[0]+(255,) if same else (29,22,16,0)
        if same:  # odseci praznu ivicu
            from PIL import ImageChops
            d=ImageChops.difference(im.convert('RGB'),Image.new('RGB',im.size,p[0])).convert('L').point(lambda v:255 if v>28 else 0); b=d.getbbox(); im=im.crop(b) if b else im
    else:
        im=im.crop(a.point(lambda v:255 if v>20 else 0).getbbox()); s=im.resize((60,60)); px=[p for p in s.getdata() if p[3]>120]
        lum=sorted(.3*r+.59*g+.11*b for r,g,b,_ in px); dark=sum(v<70 for v in lum)/max(1,len(lum)); bg=(240,236,230,255) if dark>.12 else (29,22,16,0)
    t=Image.new('RGBA',(W,H),bg); k=min((W-44)/im.width,(H-26)/im.height); im=im.resize((max(1,round(im.width*k)),max(1,round(im.height*k))),Image.LANCZOS)
    t.alpha_composite(im,((W-im.width)//2,(H-im.height)//2)); t.save(f'{out}/{n}.webp',quality=82,method=6)
fs=sorted(glob.glob(out+'/*.webp')); src=json.load(open('src.json'))
for s in range(0,len(fs),110):
    c=Image.new('RGB',(11*172,10*106),(29,22,16)); d=ImageDraw.Draw(c)
    for k,f in enumerate(fs[s:s+110]):
        im=Image.open(f).convert('RGBA').resize((164,70)); x,y=(k%11)*172+4,(k//11)*106+2; c.paste(im,(x,y),im); n=os.path.basename(f)[:-5]; d.text((x,y+84),f"{n[:18]} {(src[n] or '').split('.')[-1]}",fill=(255,255,255))
    c.save(f'sheet{s//110}.png')
print(len(fs),sum(os.path.getsize(f) for f in fs))
