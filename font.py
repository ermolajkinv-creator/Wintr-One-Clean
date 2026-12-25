"""Bake the OFL TerraFont glyphs used by recovery, with one shared alpha atlas."""
import io,sys,zlib
from PIL import ImageFont
from pathlib import Path
src=Path(sys.argv[1])
glyphs=[]
data=bytearray()
codes=[*range(32,127),*range(1040,1104),1025,1105,177,183,8230,8212,8211,8594,8592,215,8470,171,187,8722,8593,8595,8226,10003]
for weight in (515,675):
    font=ImageFont.truetype(src,72)
    font.set_variation_by_axes([weight])
    for code in codes:
        c=chr(code)
        mask,offset=font.getmask2(c,mode="L",anchor="ls")
        glyphs.append((len(data),*mask.size,*offset,round(font.getlength(c)*8)))
        data.extend(bytes(mask))
blob=zlib.compress(data,9)
with open("gen/atlas.h","w") as f:
    print("static unsigned char atlas[%d];"%len(data),file=f)
    print("static const int codes[]={"+",".join(map(str,codes))+"};",file=f)
    print("static const struct Glyph glyphs[]={",file=f)
    for g in glyphs:print("{"+",".join(map(str,g))+"},",file=f)
    print("};\nstatic const unsigned char zipped[]={",file=f)
    for k in range(0,len(blob),48):print(",".join(map(str,blob[k:k+48]))+",",file=f)
    print("};",file=f)
print(len(data),len(blob))
