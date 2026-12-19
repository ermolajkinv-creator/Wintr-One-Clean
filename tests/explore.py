"""Exercise the actual bundled web screens. All map data is offline here."""
from playwright.sync_api import sync_playwright
from pathlib import Path
import tempfile,mimetypes,shutil
root=Path(__file__).resolve().parents[1]/'app/src/main/assets/explore'
with sync_playwright() as pw:
 b=pw.chromium.launch(executable_path=shutil.which("chromium"),args=['--no-sandbox','--enable-unsafe-swiftshader','--disable-dev-shm-usage','--use-angle=swiftshader'])
 for old in [False,True]:
  page=b.new_page(viewport={'width':418,'height':865},has_touch=True,is_mobile=True)
  def respond(r):
   name=r.request.url.replace('https://winter.explore.invalid/','')
   f=root/(name or 'index.html')
   if not name.startswith('https') and '..' not in name and f.is_file():r.fulfill(path=f,content_type=mimetypes.guess_type(str(f))[0] or 'application/octet-stream')
   else:r.abort()
  page.route('**/*',respond)
  errors=[]
  page.on('pageerror',lambda e: errors.append(str(e)))
  if old: page.add_init_script('window.structuredClone=undefined')
  page.add_init_script("window.messages=[];window.Winter={request:(type,body)=>messages.push({type,body:JSON.parse(body)})}")
  page.goto('https://winter.explore.invalid/')
  def wait_for(expression):
   for _ in range(120):
    if page.evaluate(expression):return
    page.wait_for_timeout(250)
   raise AssertionError((expression,errors))
  page.set_default_timeout(35000)
  wait_for('document.querySelector("#flat img")?.naturalWidth>0' if old else 'atlas&&atlas.loaded()&&atlas.queryRenderedFeatures().length>40')
  def tap(a):page.locator('button[data-a="'+a+'"]:visible').first.click()
  def run(js):return page.evaluate(js)
  import os
  def snap(k):
   if os.getenv("SNAPS"):
    page.screenshot(path=str(Path(os.environ["SNAPS"])/(k+("-old" if old else "")+".png")))
  def push(dx,dy,hold=250):
   box=page.locator('#stick').bounding_box()
   x,y=box['x']+box['width']/2,box['y']+box['height']/2
   page.mouse.move(x,y);page.mouse.down();page.mouse.move(x+dx,y+dy,steps=4)
   page.wait_for_timeout(hold);page.mouse.up()
  wait_for('walking && street && street.capture()?.rank===2191')
  assert run("pos.name==='Париж'")
  assert not page.locator('[data-a=newer],[data-a=older]').count()
  print('PASS 3D startup with geographic projection','legacy' if old else 'modern')
  tap('walk');tap('walk')
  wait_for("walking&&!!street")
  tap('walk');tap('places');tap('go:0')
  page.wait_for_timeout(600);snap('map160')
  page.mouse.click(180,420)
  wait_for("panel==='point'")
  selected=run('coords(target)');tap('land')
  wait_for("walking&&street&&street.ready()")
  assert run('coords(pos)')==selected
  tap('walk');tap('places');tap('go:0')
  if old:run('pos.bearing=29')
  tap('maps');tap('free')
  wait_for("street&&street.ready()");page.wait_for_timeout(900)
  run("$('toast').hidden=true");snap('street160')
  assert run("!$('mini').hidden")
  first=run("pos.lat");push(0,-37,850)
  assert run("pos.lat")>first and run("!motion&&!goal")
  page.mouse.click(209,482)
  wait_for("!!goal")
  first=run("pos.lat")
  page.mouse.move(210,315);page.mouse.down();page.mouse.move(312,335,steps=4);page.mouse.up()
  assert run('pos.bearing>35&&!!goal')
  page.wait_for_timeout(250)
  assert run('pos.lat')>first
  push(20,0)
  assert run('!goal&&!motion')
  print("PASS tap point, continuous thumb movement, walk to ground, look, interrupt")
  tap('walk');tap('places');tap('go:0')
  if not old:
   wait_for("pos.name==='Нью-Йорк' && atlas.loaded()")
   assert run("atlas.queryRenderedFeatures({layers:['towers']}).length>2")
   points=run('nearby({...pos})')
   assert len(points)>3 and points[0]['d']<600
   print("PASS nearby places",points[0]['name'])
  tap('photos');tap('paris')
  wait_for('walking && street && street.capture()?.rank===2191')
  assert run("pos.name==='Париж'")
  if old:wait_for('document.querySelector("#street img")?.naturalWidth>0')
  page.wait_for_timeout(1000)
  run("$('toast').hidden=true");snap('photo160')
  run("pos.bearing=0;move()")
  before=run("({...pos})")
  push(38,0,650)
  # Lateral motion keeps the same projection, never snaps onto a camera coordinate.
  assert run("pos.lon")>before['lon'] and abs(run("pos.lat")-before['lat'])<.0000005
  assert run("street.capture()?.rank===2191 && dist(pos,street.capture())>0")
  page.mouse.move(211,342);page.mouse.down();page.mouse.move(295,357,steps=6);page.mouse.up()
  assert abs(run('pos.bearing'))>5
  run("pos.bearing=40;move()");push(0,-34,330)
  assert run("pos.lat")>before['lat']
  tap('music')
  assert run("document.querySelector('.heading button').getBoundingClientRect().right <= innerWidth-48")
  tap('close')
  tap('chat');page.fill('#prompt','Где мы?');page.locator('#prompt').press('Enter')
  wait_for("messages.at(-1).type==='ask'")
  assert run("messages.at(-1).body.turns[0].includes(coords(pos))")
  run("fromAndroid('response',{id:serial,text:'Привет!',done:true})")
  tap('clear');tap('close')
  # Traverse the limit of photo coverage while the map and motion remain active.
  run("advance(32,0);move()")
  wait_for("!street.capture()")
  lon=run("pos.lon")
  run("pos.bearing=90;move()")
  push(0,-36,550)
  assert run("pos.lon")>lon and run('walking && street.ready()')
  tap('maps');tap('texture')
  assert run("!photoEnabled && walking")
  tap('maps');tap('texture')
  assert run("photoEnabled && walking")
  tap('walk');assert run("!walking&&pos.name==='Париж'")
  tap('undo');assert run("pos.name==='Нью-Йорк'")
  print('PASS sidestep, continued walk outside photography, chat, undo')
  assert not errors,errors[:5]
  if old:
   page.close()
   continue
  tap('places');tap('go:1');assert run("pos.name")== "Москва"
  tap('save');page.locator('#pinname').fill('Избранное');page.locator('#pinform button').click()
  assert run('favs.length')==1
  tap('undo');assert run("pos.name")=="Нью-Йорк"
  tap('places');page.locator('#query').fill('-33.85, 151.24');page.locator('#query').press('Enter')
  assert abs(run('pos.lat')+33.85)<0.001
  tap('undo');tap('maps');tap('theme:1');tap('view');assert run('styleID===1&&view==="2D"')
  tap('maps');tap('site:pano');assert run('external==="pano"&&messages.some(x=>x.type==="site")')
  run("fromAndroid('mapCenter',{lat:55.751,lon:37.62})")
  assert run('pos.lat===55.751')
  tap('leave')
  tap('places');tap('go:0')
  print("PASS street, movement, teleport, back, favourites, theme and panorama request")
  tap('music');tap('play');assert run("messages.some(x=>x.type==='play')")
  tap('close');tap('chat')
  run("fromAndroid('mind',{mode:'file',native:true,model:'Тест'})")
  page.fill('#prompt','вопрос');page.locator('#prompt').press('Enter')
  wait_for("messages.at(-1).type==='ask'")
  assert run("messages.at(-1).body.turns[0].includes('Нью-Йорк')")
  run("fromAndroid('response',{id:serial,text:'Привет!',done:true})")
  tap('context');page.fill('#prompt','новый вопрос');page.locator('#prompt').press('Enter')
  assert run("messages.at(-1).body.turns.length===3 && !messages.at(-1).body.turns.at(-1).includes('Нью-Йорк')")
  tap('close');run("fromAndroid('response',{id:serial,text:'Готово',done:true})")
  tap('chat');assert 'Готово' in page.inner_text('#history')
  tap('close');page.reload();wait_for('window.fromAndroid!==undefined')
  assert run("favs[0].name==='Избранное' && !contextOn")
  print("PASS music control, chat request, context opt-out, return and persistence")
  assert not errors,errors[:5]
  page.close()
 b.close()
