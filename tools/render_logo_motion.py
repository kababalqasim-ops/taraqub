from pathlib import Path
import subprocess
from generate_logo_layers import ROOT, OUT, NAMES, split_logo
from PIL import Image

# Same five-piece arc and alternating brush directions as StudioDesign.kt.
PIECES = [(-.10,.17,-5),(.24,.11,7),(-.23,.05,-7),(.20,-.08,6),(.07,-.26,-12)]

def render(width,height,tile,word_y,name):
    args=['ffmpeg','-hide_banner','-loglevel','error','-y','-filter_complex_threads','2','-f','lavfi','-i',f'color=c=0x0D1A2B:s={width}x{height}:r=30:d=4']
    for piece in NAMES:
        args += ['-loop','1','-framerate','30','-i',str(OUT/(piece+'.png'))]
    filters=[]; previous='0:v'
    for i,(dx,dy,angle) in enumerate(PIECES):
        start=.04+i*.1872; duration=.6912
        progress=f'min(max((t-{start:.4f})/{duration:.4f},0),1)'
        remaining=f'pow(1-{progress},3)'
        arch=f'sin(PI*{progress})*(1-{progress})'
        # Only process the occupied bounding box, then restore the common transparent canvas.
        x,y,r,b=Image.open(OUT/(NAMES[i]+'.png')).getbbox()
        cw,ch=r-x,b-y
        p=f'min(max((T-{start:.4f})/{duration*.88:.4f},0),1)'
        direction='X' if i%2==0 else '(W-X)'
        mask=f'if(gte({p},1),1,clip(({p}*(W+H*0.15+6)-{direction}-Y*0.15)/3,0,1))'
        label=f'p{i}'
        filters.append(f"[{i+1}:v]format=rgba,crop={cw}:{ch}:{x}:{y},format=gbrap,geq=r='r(X,Y)':g='g(X,Y)':b='b(X,Y)':a='alpha(X,Y)*{mask}',format=rgba,pad=512:512:{x}:{y}:color=0x00000000,scale={tile}:{tile}:flags=lanczos,rotate=a='{angle}*PI/180*{remaining}':ow=iw:oh=ih:c=none[{label}]")
        output=f'v{i}'
        filters.append(f"[{previous}][{label}]overlay=x='(W-w)/2+{tile*dx:.2f}*{remaining}+{tile*angle/100:.2f}*{arch}':y='(H-h)/2-100+{tile*dy:.2f}*{remaining}-{tile*.13:.2f}*{arch}':eval=frame:shortest=1:format=auto[{output}]")
        previous=output
    font='app/src/main/res/font/year_of_camel_bold.otf'
    filters.append(f"[{previous}]drawtext=fontfile={font}:text='ترقّب':fontsize=104:fontcolor=0xFFF6E7:x=(w-tw)/2:y={word_y}:alpha='min(max((t-1.02)/0.48,0),1)',format=yuv420p[final]")
    target=ROOT/'branding'/name
    temporary=target.with_name(target.stem+'.new.mp4')
    args+=['-filter_complex',';'.join(filters),'-map','[final]','-t','4','-c:v','libx264','-threads','3','-preset','fast','-crf','18','-pix_fmt','yuv420p','-movflags','+faststart','-an',str(temporary)]
    subprocess.run(args,cwd=ROOT,check=True)
    if temporary.stat().st_size<1000: raise ValueError("Empty animation export")
    temporary.replace(target)
    print(target.name, target.stat().st_size, flush=True)

if __name__=='__main__':
    # Existing source-derived layers are reused, preserving published mark.
    if not all((OUT/(name+'.png')).exists() for name in NAMES): split_logo()
    render(1080,1920,830,1240,'taraqub-logo-motion-vertical.mp4')
    render(1920,1080,730,750,'taraqub-logo-motion-horizontal.mp4')
