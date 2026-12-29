"""Offline smoke test for the real WinterExplore assets. No provider keys."""
import math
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
    page.add_init_script('window.Winter={request:()=>{}}')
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

    tap('places')
    tap('vichuga')
    tap('vfind')
    assert run('cityStreets.length===379 && cityStreets.filter(o=>o.local).length===363')
    assert run('cityStreets.filter(o=>o.code&&o.local).length===355')
    assert run('new Set(cityStreets.filter(o=>o.code).map(o=>o.code)).size===365')
    assert run('cityStreets.every(o=>cityMatches(o.name,cityStreets).includes(o))')
    assert page.locator('.streetRow').count()==379
    for lat, lon in run('cityStreets.filter(o=>o.local).map(o=>[o.lat,o.lon])'):
        x=int((lon+180)/360*16384)
        y=int((1-math.asinh(math.tan(math.radians(lat)))/math.pi)*8192)
        assert (root/'tiles'/f'14_{x}_{y}.pbf').is_file(), (lat,lon)
    snap('streets')
    tap('streetsTab:2')
    assert page.locator('.streetRow').count()==365
    page.locator('#streetInput').fill('ул. Березовая')
    assert page.locator('.streetRow').count()==1
    assert 'Google Maps' in page.inner_text('.streetRow')
    page.locator('#streetInput').fill('')
    tap('streetsTab:1')
    assert page.locator('.streetRow').count()==363
    tap('streetLetter:4')
    assert run("$('content').scrollTop > 100")
    page.locator('#streetInput').fill('Вичуга ул. Бакунина 1-я')
    assert page.locator('.streetRow').count()==1
    page.locator('#streetInput').fill('пер. Бонячкинский')
    assert page.locator('.streetRow').count()==1
    page.locator('#streetInput').fill('переулок Ломоносова')
    tap('streetGo:0')
    ready()
    assert run("pos.name==='переулок Ломоносова' && Math.abs(pos.lat-57.216539)<.00001")
    print("PASS directory, aliases, offline points, alphabet, no fallback to town centre")
    tap('places')
    tap('vichuga')
    tap('vwalk:0')
    ready()
    assert run('dist(pos,vichugaStart)<1')
    assert run('vichugaIndex.filter(a=>!a[3]).length') == 358
    assert run('vichugaIndex.filter(a=>a[3]).length') == 81
    snap('church')
    page.keyboard.down('w')
    wait_for('dist(pos,vichugaStart)>.15')
    page.keyboard.up('w')
    assert run('dist(pos,vichugaStart)<12')
    for height in (8, 35, 110, 270, 1.72):
        tap('altitude')
        assert run('street.altitude()') == height
        if height == 110:
            snap('above')
    delta = run('''() => {
        const before=street.ground();
        advance(90,60);move();
        return street.ground()-before;
    }''')
    assert abs(delta) > .01, delta
    print('PASS walking, altitude cycle, elevation delta (m)', round(delta, 3))
    for index in (1, 2, 3):
        tap('places')
        tap('vichuga')
        tap('vwalk:' + str(index))
        ready()
        assert run(f'dist(pos,vstarts[{index}])<1')
        print('PASS', run('pos.name'))
    tap('places')
    page.locator('#query').fill('Вичуга ул.')
    wait_for('results.length>320')
    page.locator('#query').fill('Вичуга Центральная')
    wait_for("results[0]?.name==='Центральная улица'")
    tap('go:0')
    ready()
    assert run("pos.name==='Центральная улица'")
    assert any(url.startswith(origin + 'terrain/') for url in requests)
    assert not any('tile.googleapis.com' in url for url in requests)
    assert not errors, errors
    print('PASS offline street search and no Google tiles')
    browser.close()
