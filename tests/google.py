"""Local integration test. Serve the real APK scripts, synthetic 3D Tiles and no network."""
from playwright.sync_api import sync_playwright
from pathlib import Path
import json,base64,mimetypes,shutil,struct,os
root=Path(__file__).resolve().parents[1]/'app/src/main/assets/explore'
origin='https://winter.explore.invalid/'
tiles='https://tile.googleapis.com/v1/3dtiles/'
# A synthetic square at 120 m above the ellipsoid, lat=0 lon=0.
earth=6378137+120
tree=dict(asset={'version':'1.1'},geometricError=1000,root=dict(
 boundingVolume={'sphere':[earth,0,0,3000]},refine='REPLACE',geometricError=0,
 transform=[1,0,0,0,0,1,0,0,0,0,1,0,0,0,0,1],content={'uri':'ground.glb?session=abc'}))
# Encoded locally with draco3d 1.5.7 from the four corners (earth, ±2000, ±2000).
raw=base64.b64decode("RFJBQ08CAgEBAAAABAIAAgAAAR//AREB/wAAAQAJAwAAACKmwkoAAPrEAAD6RCKmwkoAAPpEAAD6xCKmwkoAAPpEAAD6RCKmwkoAAPrEAAD6xA==")
ext='KHR_draco_mesh_compression'
doc={"extensionsUsed":[ext],"extensionsRequired":[ext],'asset':{'version':'2.0','copyright':'Wintr test surface'},'scene':0,'scenes':[{'nodes':[0]}],
 'nodes':[{'mesh':0}],'meshes':[{'primitives':[{'attributes':{'POSITION':0},'material':0,'indices':1,'extensions':{ext:{'bufferView':0,'attributes':{'POSITION':0}}}}]}],
 'materials':[{'doubleSided':True,'pbrMetallicRoughness':{'baseColorFactor':[.25,.87,.55,1],'metallicFactor':0}}],
 'accessors':[{'componentType':5126,'count':4,'type':'VEC3','min':[earth,-2000,-2000],'max':[earth,2000,2000]},{'componentType':5123,'count':6,'type':'SCALAR'}],
 'buffers':[{'byteLength':len(raw)}],'bufferViews':[{'buffer':0,'byteLength':len(raw)}]}
raw+=b'\0'*(-len(raw)%4)
js=json.dumps(doc).encode()
js+=b' '*(-len(js)%4)
glb=struct.pack('<4sIII4s',b'glTF',2,28+len(js)+len(raw),len(js),b'JSON')+js+struct.pack('<I4s',len(raw),b'BIN\0')+raw
with sync_playwright() as pw:
 b=pw.chromium.launch(executable_path=shutil.which("chromium"),args=['--no-sandbox','--enable-unsafe-swiftshader','--disable-dev-shm-usage','--use-angle=swiftshader'])
 page=b.new_page(viewport={'width':418,'height':865},has_touch=True,is_mobile=True)
 requests=[];errors=[]
 def respond(r):
  url=r.request.url
  if url.startswith(tiles):
   requests.append(url)
   headers={'access-control-allow-origin':'*'}
   if 'wrong' in url:r.fulfill(status=403,headers=headers)
   elif 'root.json' in url:r.fulfill(json=tree,headers=headers)
   else:r.fulfill(body=glb,content_type='model/gltf-binary',headers=headers)
   return
  name=url[len(origin):].split('?')[0];f=root/(name or 'index.html')
  if url.startswith(origin) and '..' not in name and f.is_file():r.fulfill(path=f,content_type=mimetypes.guess_type(str(f))[0] or 'application/octet-stream')
  else:r.abort()
 page.route('**/*',respond)
 page.on('pageerror',lambda e: errors.append(str(e)))
 page.on('console',lambda msg:print(msg.text[:240]) if msg.type=='error' and 'Failed to load' not in msg.text else None)
 page.add_init_script("""window.messages=[];window.Winter={request:(type,body)=>messages.push({type,body:JSON.parse(body)})};
 localStorage.setItem("we1.visited","true");localStorage.setItem("we1.walk16","true")""")
 page.goto(origin)
 run=page.evaluate
 page.set_default_timeout(12000)
 def tap(a):page.locator('button[data-a="'+a+'"]:visible').first.click()
 def wait(expr):
  for _ in range(90):
   if run(expr):return
   page.wait_for_timeout(250)
  raise AssertionError((expr,errors,run("[panel,$('toast').textContent,$('content').innerText.slice(0,200)]"),requests[:4]))
 def snap(k):
  if os.getenv('SNAPS'):page.screenshot(path=os.path.join(os.environ['SNAPS'],'g170'+k+'.png'))
 tap('googleHub');snap('menu');tap('findHome')
 page.locator('#query').fill('Ленина 10')
 tap('googleSearch')
 assert run("messages.some(m=>m.type==='site'&&m.body.type==='search'&&m.body.query==='Ленина 10')")
 run("fromAndroid('point',{lat:0,lon:0,name:'Из внешней карты'})")
 assert run("pos.name==='Ленина 10'&&panel==='google'")
 tap('close')
 tap('googleHub');tap('saveHome');tap('googleHub');tap('mapsPano')
 assert run("messages.some(m=>m.type==='mapsApp'&&m.body.type==='pano'&&m.body.lat===0)")
 def connect(key):
  tap('googleHub');tap('photoreal');page.locator('#tileKey').fill(key)
  snap('form');page.locator('#geoForm .connect').click()
 assert requests==[]
 connect('wrong'*6)
 wait("panel==='geoProblem'")
 assert len(requests)==1,requests
 tap('close')
 key='local_test_only_no_key_provided'
 connect(key)
 wait("!!googleSession && $('toast').textContent.startsWith('Веди джойстик')")
 snap('scene')
 assert key not in run('JSON.stringify(localStorage)+JSON.stringify(messages)')
 assert any('ground.glb' in u and 'session=abc' in u and key in u for u in requests)
 assert 'Wintr test surface' in run("$('geoCredits').innerText")
 print('PASS Google search, Street View, consent, error recovery, 3D scene, credits')
 page.keyboard.down('w');page.wait_for_timeout(950);page.keyboard.up('w')
 assert 0<run('pos.lat')<.0002
 tap('altitude');assert run("$('altitude').textContent")== '6 м'
 tap('googleHub');tap('myPlace');assert run('pos.lat')==0
 assert sum('root.json' in u for u in requests)==2
 tap('walk');assert run("!walking&&!googleSession&&$('geoScene').hidden&&!$('credits').hidden")
 assert not errors,errors
 print('PASS walking, elevation, teleport, session reuse and cleanup')
 b.close()
