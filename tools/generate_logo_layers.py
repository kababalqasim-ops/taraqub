from pathlib import Path
from collections import deque
from PIL import Image, ImageFilter

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / 'app/src/main/res/drawable/taraqqub_icon_fg.png'
OUT = ROOT / 'app/src/main/res/drawable-nodpi'
NAMES = ['brand_part_base', 'brand_part_ribbon', 'brand_part_slender', 'brand_part_upper', 'brand_part_cap']

def split_logo():
    original = Image.open(SOURCE).convert('RGB')
    w,h = original.size
    if (w,h) != (512,512): raise ValueError('Expected the original 512×512 logo')
    pixels = list(original.getdata())
    candidates = bytearray(1 if r >= 70 else 0 for r,g,b in pixels)
    components = []
    for i in range(w*h):
        if not candidates[i]: continue
        candidates[i] = 0
        queue = deque([i]); cells = []
        while queue:
            v = queue.popleft(); cells.append(v); x,y = v%w,v//w
            for nx,ny in ((x-1,y),(x+1,y),(x,y-1),(x,y+1)):
                if not (0<=nx<w and 0<=ny<h): continue
                k = ny*w+nx
                if candidates[k]: candidates[k]=0; queue.append(k)
        if len(cells)>500: components.append(cells)
    if len(components)!=5: raise ValueError(f'Expected five independent shapes, found {len(components)}')
    components.sort(key=lambda c: sum(i//w for i in c)/len(c), reverse=True)
    OUT.mkdir(parents=True, exist_ok=True)
    for name,cells in zip(NAMES,components):
        mask = Image.new('L',(w,h))
        mp = mask.load()
        for i in cells: mp[i%w,i//w]=255
        expanded=mask.filter(ImageFilter.MaxFilter(5)); box=expanded.getbbox()
        solid=sorted(pixels[i][0] for i in cells)[int(len(cells)*.8)]
        layer=Image.new('RGBA',(w,h)); lp=layer.load(); ep=expanded.load()
        for y in range(box[1],box[3]):
            bg=pixels[y*w+12]
            for x in range(box[0],box[2]):
                if not ep[x,y]: continue
                source=pixels[y*w+x]
                # Recover the antialias matte rather than leaving a navy fringe.
                a=max(0.0,min(1.0,(source[0]-bg[0])/max(1,solid-bg[0]-8)))
                if a<.025: continue
                rgb=tuple(max(0,min(255,round((source[j]-(1-a)*bg[j])/a))) for j in range(3))
                lp[x,y]=(*rgb,round(a*255))
        target=OUT/(name+'.png'); layer.save(target,optimize=True)
        print(name, layer.getbbox(), 'pixels', len(cells))

if __name__=='__main__': split_logo()
