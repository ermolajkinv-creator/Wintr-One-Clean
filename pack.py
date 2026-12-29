"""Add the original Talking Yulik bytecode and the uncompressed seekable photo pack."""
import hashlib, re, struct, shutil, sys, zipfile
from pathlib import Path
base, yulik, photos = map(Path, sys.argv[1:4])
with zipfile.ZipFile(base,'a') as z:
    dex_count=sum(bool(re.fullmatch(r'classes\d*\.dex',x)) for x in z.namelist())
    with zipfile.ZipFile(yulik) as y:
        assert y.namelist().count('classes.dex')==1
        data=y.read('classes.dex')
        assert b'Lcom/yulik/game/MainActivity;' in data
        z.writestr('classes%d.dex'%(dex_count+1),data,zipfile.ZIP_DEFLATED)
    if '--thin' not in sys.argv:
        info=zipfile.ZipInfo('assets/photos.pack')
        assert info.filename not in z.namelist()
        padding=(-(z.fp.tell()+30+len(info.filename)))%4
        if padding: info.extra=struct.pack('<HH',0xcafe,padding)+bytes(padding)
        info.compress_type=zipfile.ZIP_STORED
        info.file_size=photos.stat().st_size
        assert info.file_size==488335220
        with z.open(info,'w') as dst, photos.open('rb') as src:shutil.copyfileobj(src,dst,1024*1024)

