"""Apply the source changes to a new clone only. Does not download or install any APK."""
import hashlib, json, shutil, subprocess, sys, zipfile
from pathlib import Path
src = Path(__file__).resolve().parent
info = json.loads((src/'release.json').read_text('utf-8'))
def check(ok, error):
    if not ok:
        raise SystemExit(error)
def git(folder, *args):
    return subprocess.check_output(['git','-c','core.longpaths=true',*args],cwd=folder).decode().strip()
def sha(b):
    return hashlib.sha256(b).hexdigest()
if len(sys.argv)!=3:
    raise SystemExit('python prepare.py path/to/fresh-clone path/to/forkgram.apk')
dest = Path(sys.argv[1]).resolve()
apk = Path(sys.argv[2]).resolve()
media = dest/'TMessagesProj_Modules/media'
check(sha(apk.read_bytes())==info['fork_apk_sha256'], 'Unexpected Forkgram APK. See release.json.')
for folder, revision in [(dest,info['commit']), (media,info['media']), (dest/'TMessagesProj_Modules/jlatexmath','7f5bf74af829081093b01155dbdd85acd2ee7c90')]:
    check(git(folder,'rev-parse','HEAD')==revision, 'Wrong revision: '+str(folder))
    check(not git(folder,'status','--porcelain'), 'Not a clean checkout: '+str(folder))
check(not (dest/'local.properties').exists(), 'Use a fresh checkout, not a local project.')
todo = []
for name in (src/'new-files.txt').read_text('utf-8').splitlines():
    p = Path(name)
    check(not p.is_absolute() and '..' not in p.parts, 'Invalid path')
    todo.append((p,(src/'android'/p).read_bytes()))
for f in (src/'android/rust-core').iterdir():
    todo.append((Path('rust-core')/f.name,f.read_bytes()))
with zipfile.ZipFile(apk) as z:
    for name,digest in info['jni'].items():
        if name.endswith('/libccore.so'):
            continue
        data = z.read(name)
        check(sha(data)==digest,'Library mismatch: '+name)
        todo.append((Path('TMessagesProj/src/main/jniLibs')/name[4:],data))
for rel,_ in todo:
    check(not (dest/rel).exists(),'File already exists: '+str(rel))
for verify in [True,False]:
    for key,repo in [('forkgram',dest),('gradle',dest),('media',media)]:
        flags = ['--check'] if verify else []
        if key=='gradle':
            flags.append('--unidiff-zero')
        git(repo,'apply','--whitespace=nowarn',*flags,str(src/'patches'/(key+'.patch')))
for rel,data in todo:
    f=dest/rel
    f.parent.mkdir(parents=True,exist_ok=True)
    f.write_bytes(data)
for p in (src/'android').rglob('*'):
    if p.is_file():
        f=dest/p.relative_to(src/'android')
        check(f.read_bytes().replace(b'\r\n',b'\n')==p.read_bytes().replace(b'\r\n',b'\n'),'Mismatch: '+str(f))
print('Android sources ready. Configure local.properties and build Rust next.')
