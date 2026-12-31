from pathlib import Path
from hashlib import sha256,sha512
import csv,subprocess,zipfile,tempfile,re
if not __debug__: raise SystemExit('Python assertions required')
def table(path):
 with open(path,encoding='utf-8-sig') as f:return list(csv.reader(f,delimiter=';'))[1:]
def check(path,size,h):
 v=Path(path).read_bytes()
 if len(v)!=int(size) or sha256(v).hexdigest()!=h:raise ValueError(str(path))
 return v
inputs=Path('build-inputs');deps=inputs/'deps';assets={}
for r in table('04_INSUMOS_FIXADOS.csv'):
 n=r[1];font=n.endswith('.ttf')
 data=check((inputs/'resources/fonts' if font else deps)/n,r[3],r[4])
 if font:assets['fonts/'+n]=data
 if n=='ecj.jar':assert sha512(data).hexdigest()==r[13]
 print(n,sha256(data).hexdigest(),flush=True)
for n,s,h,p,target,_ in table('05_AVISOS.csv'):
 data=check(p,s,h)
 if target.startswith('META-INF/'):assets[target]=data
manifest_lines=Path('MANIFEST.MF').read_bytes().splitlines()
versions=[line.split(b':',1)[1].strip().decode('ascii') for line in manifest_lines
          if line.startswith(b'Implementation-Version:')]
if len(versions)!=1 or not re.fullmatch(r'[0-9]+\.[0-9]+\.[0-9]+(?:-[0-9A-Za-z.-]+)?',versions[0]):
 raise ValueError('MANIFEST.MF: expected one product version')
out=Path('build');out.mkdir(exist_ok=False)
# ImageJ discovers plugin archives whose filenames contain an underscore.
jar=out/('SpermTraceJ_'+versions[0]+'.jar')
def call(*args):
 print(*args[:10],flush=True);subprocess.run(args,check=True)
call('java','-version');call('javac','-version')
files=sorted(str(f) for f in Path('src').glob('*/*/*.java'))
assert len(files)==61
with tempfile.TemporaryDirectory() as tmp:
 classes=Path(tmp)/'classes'
 common=['-encoding','UTF-8','-proc:none','-cp',str(deps/'ij.jar')]
 call('javac','--release','8','-Xlint:-options',*common,'-d',tmp+'/api8',*files)
 call('java','-jar',str(deps/'ecj.jar'),'-nowarn','-source','1.8','-target','1.8',*common,'-d',str(classes),*files)
 for root in (classes,Path('resources')):
  for p in sorted(root.rglob('*')):
   if not p.is_file():continue
   n=p.relative_to(root).as_posix();assert n not in assets
   data=p.read_bytes()
   if root==classes:assert n.endswith('.class') and data[6:8]==bytes([0,52])
   assets[n]=data
 manifest=b'\r\n'.join(manifest_lines)+b'\r\n\r\n'
 with zipfile.ZipFile(jar,'x') as z:
  for n,v in [('META-INF/MANIFEST.MF',manifest)]+sorted(assets.items()):
   i=zipfile.ZipInfo(n,(2026,12,14,0,0,0));i.create_system=3;i.external_attr=0o100644<<16
   z.writestr(i,v,compress_type=zipfile.ZIP_DEFLATED,compresslevel=9)
 print(sha256(jar.read_bytes()).hexdigest(),jar)
