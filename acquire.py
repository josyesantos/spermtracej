import csv,glob,subprocess as sp,datetime,hashlib,zipfile,pathlib
from fontTools.ttLib import TTFont
if not __debug__:raise SystemExit('Assertions required')
def fetch(url,n):
 if pathlib.Path(n).exists():raise FileExistsError(n)
 print(datetime.datetime.now(datetime.timezone.utc),url,n)
 sp.run(['curl','-q','-sS','--max-time','75','--proto','=https','-D','headers','-o',n,'-w','HTTP=%{http_code} bytes=%{size_download} redirects=%{num_redirects} url=%{url_effective}\\n',url],check=True)
 h=open('headers').read().splitlines()
 print(*[l for l in h if l.lower().startswith(('http/','content-type:','content-length:','last-modified:','date:'))],sep='\n')
 v=pathlib.Path(n).read_bytes(); print(len(v),hashlib.sha256(v).hexdigest())
 assert [l.split()[1] for l in h if l.startswith('HTTP/')][-1]=='200'
 return v
for r in reversed(list(csv.reader(open(glob.glob("04_INSUMOS_FIXADOS.csv")[0]),delimiter=";"))[1:]):
 i,n,ver,size,sha=r[:5];url=r[11];file=r[10]
 if 'BARLOW' in i:url=url.replace('github.com','raw.githubusercontent.com').replace('/blob/','/')
 v=fetch(url,file)
 assert len(v)==int(size) and hashlib.sha256(v).hexdigest()==sha
 if n=='ij.jar':assert b'1.54q' in zipfile.ZipFile(n).read('ij/ImageJ.class')
 elif n=='ecj.jar':
  assert ver in zipfile.ZipFile(file).read('META-INF/MANIFEST.MF').decode()
  print(hashlib.sha512(v).hexdigest());assert hashlib.sha512(v).hexdigest()==r[13]
  assert fetch(r[6].split()[-1],n)==v
 else:
  version=TTFont(file)['name'].getDebugName(5);print(version);assert ver in version
 print('PASS',n,ver)
