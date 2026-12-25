#!/usr/bin/env python3
"""Stage a new recovery source overlay. Does not flash, sign, run a HAL, or ask for a PIN."""
import argparse, gzip, hashlib, json, os, shutil, struct, subprocess, sys, tempfile, zipfile
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]
sys.path[:0]=[str(ROOT),str(ROOT/'pack')]
from audit_ota import Img,off,pb,one
import pack
REC=Path('bootable/recovery')
DEVICE=Path('device/xiaomi/rosemary')
REV='39d5a53cea572de18dbbfe0de0e19081287e4d20'
PINS={
    'twrp.cpp':'eed7e7d112c4cc99cb71200acedd3e61ecda117f66d5e96b53bee4d3f8472e4c',
    'data.cpp':'abc9b8fc584d16bd6f61ab8ab064fa2e5e770579cd93f4f5fd8e48b1db86f21a',
    'orangefox.mk':'a141a0db2796df7db933c13fe04034576de3bbb1c3a16ed37d1778057d699240',
    'Android.mk':'af7aca8bab6fd384df2612e4156c73ef7a74f4cbfd3608aa4ed82432d621c44e'}
MAKE_SHA='d44eb9dd6a5960dafe19be7772fc3ed849f448ade31ccfb0725b694bb0ae2c8e'
OTA={
    'f44557b51dd6fcd7b35ed0a2214b3eaf7d5ceb6a67c6137a2ed294c64441e994':
    '3e4cb3a2fd2d34653a2239e30bb13994367584a4436571f953ba0fe9a7a0ff45',
    '076aa004714e3adfbce6c2f51f70f7c9e1c5a2c0a4b286eee8ba6d48a88d8bb3':
    '46636b57a9f8b91344237d68661ded52fd03f11c7d265429c940cb708c0a9aef'}
def check(cond,msg):
    if not cond: raise ValueError(msg)
def digest(p):
    with p.open('rb') as f:return hashlib.file_digest(f,'sha256').hexdigest()
def saved(p,b,mode=0o644):
    p.parent.mkdir(exist_ok=True,parents=True)
    with p.open('xb') as f:f.write(b)
    p.chmod(mode)
def source(tree):
    files={}
    for name,pin in PINS.items():
        p=tree/REC/name
        check(p.is_file() and p.resolve()==p and digest(p)==pin,'Expected unmodified OrangeFox @ '+REV+' '+name)
        files[name]=p.read_text()
    m=tree/'build/make/core/Makefile'
    check(m.is_file() and digest(m)==MAKE_SHA,'OrangeFox build/make mismatch')
    return files
def edit(s,a,b):
    check(s.count(a)==1,'source anchor missing/ambiguous: '+a[:32])
    return s.replace(a,b)
def patch(tree,out):
    files=source(tree)
    entry=files['twrp.cpp']
    entry=edit(entry,'static void process_recovery_mode(','''#include "terra/host.h"
#include "terra/terra_fox.h"
extern "C" {
#include "terra/device.h"
}
static bool terra_manual_boot = false;

static void process_recovery_mode(''')
    entry=edit(entry,'\tstartupArgs startup;\n\tstartup.parse(&argc, &argv);','''    // Take the decision BEFORE argument parsing and BCB clearing.
    terra_manual_boot = argc == 1 && device_manual(argc) == 1;
    startupArgs startup;
    startup.parse(&argc, &argv);''')
    entry=edit(entry,'\tDecrypt_Page(skip_decryption, datamedia);','''    // Native fstab, services, graphic stack and SQLite setup precede this hook.
    // On failure or automation, preserve the normal OrangeFox path.
    if (!terra_manual_boot || skip_decryption || crash_counter != 0 ||
        !terra_fox_session_allowed() || !terra_fox_session()) {
        Decrypt_Page(skip_decryption, datamedia);
    }''')
    data=edit(files['data.cpp'],'int DataManager::FindPasswordBackup(void) {',
              '#include "terra/terra_fox.h"\nint DataManager::FindPasswordBackup(void) {')
    data=edit(data,'\t\tLOGINFO("PassBak: Found backup\\n");\n  }',
              '\t\tLOGINFO("PassBak: Found backup\\n");\n  }\n  terra_fox_persist_checked(bPassEnabled == "0");')
    mk=edit(files['Android.mk'],'    twrp.cpp \\','    twrp.cpp \\\n    terra/host.cpp terra/terra_fox.cpp terra/device.c \\')
    mk=edit(mk,'include $(LOCAL_PATH)/orangefox.mk','''include $(LOCAL_PATH)/orangefox.mk
ifeq ($(TARGET_DEVICE),rosemary)
    LOCAL_C_INCLUDES += $(LOCAL_PATH) $(LOCAL_PATH)/terra
    ifneq ($(TW_INCLUDE_CRYPTO):$(OF_ADVANCED_SECURITY):$(TW_EXCLUDE_MTP),true:1:true)
        $(error Terra Recovery requires FBE and advanced security, with MTP excluded)
    endif
    ifneq ($(strip $(OF_SKIP_FBE_DECRYPTION_SDKVERSION)),)
        $(error Existing SDK-specific crypto restriction conflicts with this source profile)
    endif
else
    $(error This dedicated OrangeFox checkout is only for rosemary)
endif''')
    for f,s in (('Android.mk',mk),('data.cpp',data),('twrp.cpp',entry)):
        saved(out/REC/f,s.encode(),(tree/REC/f).stat().st_mode&0o777)
    for name in ['fox/host.cpp','fox/host.h','fox/terra_fox.cpp','fox/terra_fox.h',
                 'app/fox_protocol.h','app/device.c','app/device.h']:
        saved(out/REC/'terra'/Path(name).name,(ROOT/name).read_bytes())
def boot(ota):
    with ota.open('rb') as f,zipfile.ZipFile(f) as z:
        f.seek(0);sig=hashlib.file_digest(f,'sha256').hexdigest()
        check(sig in OTA,'Unknown OTA')
        f.seek(off(f,z.getinfo('payload.bin')))
        magic,version,n,s=struct.unpack('>4sQQI',f.read(24))
        check(magic==b'CrAU' and version==2 and n<64000000,'Incorrect OTA')
        mf=pb(f.read(n))
        blk,=(p for p in map(pb,mf[13]) if one(p,1)==b'boot')
        part=Img(f,f.tell()+s,blk)
        check(part.blocks==16384,'Wrong boot size')
        b=b''.join(part.read(i,1<<23) for i in range(0,1<<26,1<<23))
        Img.operation.cache_clear()
        check(pack.sha(b)==OTA[sig],'boot mismatch')
        _,kernel,ram,dtb=pack.sections(b[:int.from_bytes(b[-52:-44],'big')])
        files=pack.archive(gzip.decompress(ram))
        return kernel,dtb,files
def prepare_device(ota,d,frontend):
    kernel,dtb,r=boot(ota)
    for f in (ROOT/'port/rosemary').glob('*.mk'):saved(d/f.name,f.read_bytes())
    saved(d/'inputs/kernel',kernel)
    saved(d/'inputs/dtb/board.dtb',dtb)
    saved(d/'inputs/.gitignore',b'*\n')
    root=d/'recovery/root'
    # Never use the stock recovery executable, firmware keys or raw encrypted
    # partitions as a substitute for an OrangeFox build.
    fstab=r['system/etc/recovery.fstab'].data
    check(pack.sha(fstab)=='37d7392dfad833e88fe4293844e2ae5182b53bea6927cbaa81ba3e1f18a0073f','Wrong fstab')
    text=edit(fstab.decode(),'/mnt/vendor/persist ','/persist ')
    # No automatic formatting of userdata or metadata on unlock errors.
    lines=[]
    for line in text.splitlines():
        p=line.split()
        if len(p)>=5 and p[1] in ('/data','/metadata','/persist'):
            p[4]=','.join(x for x in p[4].split(',') if x!='formattable')
            line=' '.join(p)
        lines.append(line)
    saved(d/'inputs/recovery.fstab',('\n'.join(lines)+'\n').encode())
    # OrangeFox uses /persist, whereas the TEE vendor VFS refers to
    # /mnt/vendor/persist. Only alias it. Never fabricate an RPMB directory.
    # A separate root-only directory is needed for transient SD / OTG mounts.
    init=b'''import /init.recovery.terra_mtk.rc
on init
    mkdir /mnt/staging 0700 root root
    mkdir /mnt/vendor 0755 root root
    symlink /persist /mnt/vendor/persist

'''
    saved(root/'init.recovery.mt6785.rc',init+r['init.recovery.mt6785.rc'].data)
    saved(root/'init.recovery.mt6785.sh',r['init.recovery.mt6785.sh'].data,0o755)
    saved(root/'system/bin/terra-rescue',frontend.read_bytes(),0o755)
    saved(d/'recovery/.gitignore',b'*\n')
    subprocess.run([sys.executable,'-B',str(ROOT/'mtk/prepare.py'),'--ota',str(ota),
                    '--output',str(d/'mtk-local')],check=True)
    subprocess.run([sys.executable,'-B',str(ROOT/'mtk/verify.py'),str(d/'mtk-local')],check=True)
def stage(tree,ota,out,frontend):
    check(__debug__ and frontend.is_file() and not frontend.is_symlink(),'need frontend')
    check(digest(frontend)==(ROOT/'port/frontend.sha256').read_text().split()[0],'Use the verified ARM64 frontend')
    check(out.parent.resolve()==out.parent and not os.path.lexists(out),'output must be a new local directory')
    with tempfile.TemporaryDirectory(dir=out.parent) as tmp:
        overlay=Path(tmp)/'overlay'
        patch(tree,overlay)
        prepare_device(ota,overlay/DEVICE,frontend)
        manifest={str(f.relative_to(overlay)):digest(f) for f in sorted(overlay.rglob('*')) if f.is_file()}
        saved(overlay/'terra-sources.json',json.dumps(manifest,indent=2).encode(),0o600)
        overlay.rename(out)
    print('Staged',len(manifest),'local files. No device written. Requires a complete OrangeFox platform build.')
if __name__=='__main__':
    a=argparse.ArgumentParser()
    for arg in ['tree','ota','out']:a.add_argument('--'+arg,type=Path,required=True)
    a.add_argument('--frontend',type=Path,default=ROOT/'bin/terra-rescue')
    args=a.parse_args()
    stage(args.tree.resolve(),args.ota.resolve(),args.out.absolute(),args.frontend.absolute())
