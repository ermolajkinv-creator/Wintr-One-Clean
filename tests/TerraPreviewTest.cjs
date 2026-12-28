const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const { chromium } = require("playwright");

// Pass the directory written by TerraCodeTest.kt. Render the exact bundled HTML.
async function test() {
  const browser = await chromium.launch({ executablePath: process.env.CHROMIUM || undefined });
  try {
    const page = await browser.newPage({ viewport: { width: 360, height: 580 } });
    const logs = [];
    const outgoing = [];
    page.on("console", message => logs.push(message.text()));
    await page.route(/^https?:/, route => {
      outgoing.push(route.request().url());
      return route.abort();
    });
    const load = name => page.setContent(fs.readFileSync(path.join(process.argv[2], name + ".html"), "utf8"));
    const color = () => page.locator("body").evaluate(el => getComputedStyle(el).backgroundColor);
    await load("starter");
    assert.equal(await color(), "rgb(16, 41, 39)");
    await page.getByRole("button").click({ timeout: 5000 });
    assert.equal(await color(), "rgb(85, 57, 117)");
    assert(logs.includes("Страница готова"));
    await load("js");
    assert(logs.includes("hello from JS"));
    await load("no-network");
    assert(logs.includes("blocked"));
    assert.deepEqual(outgoing, []);
    console.log("PASS linked JS and CSS, interaction, console, standalone JS and offline policy");
  } finally {
    await browser.close();
  }
}
test().catch(error => { console.error(error); process.exitCode = 1; });
