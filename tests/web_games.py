"""Headless tests for the two local WebView games. Requires playwright and Chromium."""
from pathlib import Path
import shutil
import re
from playwright.sync_api import sync_playwright
assets = Path(__file__).resolve().parents[1]/"app/src/main/assets"
with sync_playwright() as pw:
    browser = pw.chromium.launch(executable_path=shutil.which("chromium"), args=["--no-sandbox","--disable-dev-shm-usage"])
    page = browser.new_page(viewport={"width":390,"height":820})
    page.set_default_timeout(12000)
    errors=[]
    page.on("pageerror", lambda e:errors.append(str(e)))
    signal=(assets/"index.html").read_text()
    # Expose the card opener in the test document only.
    signal=signal.replace("  mainWrapper();","  mainWrapper();window.cardTest=showPhone;")
    page.route("https://signal.invalid/",lambda r:r.fulfill(content_type="text/html; charset=utf-8",body=signal))
    page.route("https://signal.invalid/art/**",lambda r:r.fulfill(content_type="image/webp",body=b""))
    page.goto("https://signal.invalid/")
    page.evaluate("cardTest(1)")
    page.get_by_text("Добавить к сравнению",exact=True).click()
    page.reload()
    page.evaluate("cardTest(2)")
    assert page.get_by_text("Сравнение моделей",exact=True).is_visible()
    assert page.locator("#overlay .modalbody img").count()==2
    page.get_by_text("Сбросить сравнение",exact=True).click()
    assert not page.locator("#overlay .modalbody img").count()
    print("PASS Signal comparison, persistence, reset",flush=True)
    sever=(assets/"Sever.html").read_text()
    for part in re.findall("<script>(.*?)</script>",sever,re.S):
        page.evaluate("s=>{new Function(s)}",part)
    # Isolate map UI from the WebGL renderer and its infinite animation loop.
    page.evaluate("""() => {
        document.body.innerHTML='<button id="savePlace"></button><button id="myPlaces"></button><button id="otherCars"></button><button id="waterPins"></button><div id="quickPins" hidden></div>';
    }""")
    code=sever[sever.index("const favKey="):sever.index("function stationPin(")]
    page.evaluate("""() => {const $=s=>document.getElementById(s);
        const waterStart=8,hydroPins=[],reach=a=>a.k, distanceText=String,placePin=k=>({k,name:"Город "+k});
        let picked=placePin(3);
        function selectMap(a){picked=a}
    """+code+"""
        togglePlace();if(!readPlaces().has(3))throw Error("save");
        quickPins("myPlaces");if($("quickPins").children.length!==1)throw Error("list");
        togglePlace();if(readPlaces().size || $("quickPins").children.length)throw Error("remove");
        picked={k:-1};togglePlace();if(readPlaces().size)throw Error("peer saved as landmark");
    }""")
    print("PASS Sever scripts and favourite places",flush=True)
    assert not errors,errors[:3]
    browser.close()
