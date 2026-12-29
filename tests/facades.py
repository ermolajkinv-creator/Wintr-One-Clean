"""Offline smoke test for the real WinterExplore assets. No provider keys."""
import mimetypes
import os
from pathlib import Path
import shutil

from playwright.sync_api import sync_playwright

root = Path(__file__).resolve().parents[1] / 'app/src/main/assets/explore'
origin = 'https://winter.explore.invalid/'
errors, requests = [], []


def offline(route):
    url = route.request.url
    requests.append(url)
    name = url.removeprefix(origin) or 'index.html'
    path = root / name
    if url.startswith(origin) and '..' not in name and path.is_file():
        route.fulfill(path=path, content_type=mimetypes.guess_type(name)[0] or 'application/octet-stream')
    else:
        route.abort()


with sync_playwright() as pw:
    browser = pw.chromium.launch(executable_path=shutil.which('chromium'), args=[
        '--no-sandbox', '--enable-unsafe-swiftshader', '--use-angle=swiftshader',
        '--disable-dev-shm-usage'])
    page = browser.new_page(viewport={'width': 418, 'height': 865}, has_touch=True, is_mobile=True)
    page.route('**/*', offline)
    page.on('pageerror', lambda e: errors.append(str(e)))
    page.add_init_script('window.messages=[];window.Winter={request:(type,body)=>messages.push({type,body})}')
    page.add_init_script('localStorage.setItem("we1.visited","true");localStorage.setItem("we1.walk16","true")')
    page.goto(origin)
    page.set_default_timeout(45000)
    run = page.evaluate

    def tap(action):
        page.locator('button[data-a="' + action + '"]:visible').first.tap()

    def wait_for(expression):
        for _ in range(160):
            if run(expression):
                return
            page.wait_for_timeout(250)
        raise AssertionError((expression, errors))

    def ready():
        wait_for('walking && street && street.ready() && !googleSession')

    def snap(name):
        if os.getenv('SNAPS'):
            page.wait_for_timeout(1200)
            run("$('toast').hidden=true")
            page.screenshot(path=str(Path(os.environ['SNAPS']) / ('vichuga-' + name + '.png')))

    for index in range(3):
        tap('places')
        tap('vichuga')
        tap('wallTrips')
        tap('facadeTrip:' + str(index))
        ready()
        wait_for('street.facadeCount()>0 && street.pickWall() && builtWalls[street.pickWall().key]?.site==='+str(index))
        print('PASS facade in view',run('pos.name'))
        snap('wall'+str(index))
    # When a second wall gets closer it must occlude the first, not copy its image.
    assert run("""() => {
        const far={a:[8,-10],b:[-8,-10],low:0,high:8,key:"far"};
        const near={...far,a:[5,-5],b:[-5,-5],key:"near"};
        const camera={f:{roll:0,pitch:0,heading:10},
            mesh:{position:{x:0,z:0,y:1.72},material:{map:null}}};
        const only=(walls,z)=>{
            const obj=projectedFronts(walls,camera);
            if(!obj) return false;
            const {position,uv}=obj.geometry.attributes;
            const valid=uv.count===position.count && position.count>0 &&
                uv.array.every(n=>n>=0 && n<=1) &&
                position.array.every((n,i)=>i%3!==2 || Math.abs(n-z)<.001);
            obj.geometry.dispose();
            obj.material.dispose();
            return valid;
        };
        return only([far],-9.91) && only([far,near],-4.91);
    }""")
    print('PASS panorama reprojection, UV bounds and occlusion')
    key=run('street.pickWall().key')
    tap('photos')
    tap('selectWall')
    tap('wallChoose')
    wait_for("messages.some(m=>m.type==='wallPhoto')")
    run('''() => {
        const c=document.createElement('canvas');
        c.width=640;c.height=340;
        fromAndroid('wallPhoto',{image:c.toDataURL('image/jpeg')})
    }''')
    wait_for("$('wallApply')?.onclick!=null")
    page.locator('#wallApply').click()
    wait_for('wallPhotos.size===1 && !panel')
    page.reload()
    wait_for('wallPhotos.size===1')
    assert run('Array.from(wallPhotos.keys())[0]')==key
    tap('places')
    tap('vichuga')
    tap('wallTrips')
    tap('facadeTrip:2')
    ready()
    wait_for('street.facadeCount()>0 && street.pickWall()')
    tap('photos')
    tap('selectWall')
    tap('wallForget')
    wait_for('wallPhotos.size===0 && !panel')
    print('PASS device wall photo, persistence across reload and removal')
    assert any(url.startswith(origin + 'terrain/') for url in requests)
    assert not any('tile.googleapis.com' in url for url in requests)
    assert not errors, errors
    print('PASS offline facades without Google tiles')
    browser.close()
