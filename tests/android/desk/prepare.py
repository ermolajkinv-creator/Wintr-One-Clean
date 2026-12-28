"""Prepare the small SUDO-only Android UI test target, excluding the offline photo pack and native engines."""
from pathlib import Path
import shutil
import xml.etree.ElementTree as ET

here = Path(__file__).resolve().parent
src = here.parents[2] / 'app/src/main'
dst = here / 'build/input'
if dst.exists():
    shutil.rmtree(dst)
for branch in ('sudo', 'before', 'afterstory', 'wait', 'cross'):
    shutil.copytree(src / 'assets' / branch, dst / 'assets' / branch)
(dst / 'res/values').mkdir(parents=True)
shutil.copy(src / 'res/values/sudo.xml', dst / 'res/values')

android = 'http://schemas.android.com/apk/res/android'
ET.register_namespace('android', android)
attr = '{' + android + '}'
name = attr + 'name'
root = ET.Element('manifest')
test = ET.SubElement(root, 'application', {
    attr + 'theme': '@style/SudoTheme',
    attr + 'allowBackup': 'false',
    attr + 'hardwareAccelerated': 'true',
    attr + 'enableOnBackInvokedCallback': 'false',
})
manifest = ET.parse(src / 'AndroidManifest.xml')
ET.SubElement(root, 'uses-permission', {name: 'android.permission.POST_NOTIFICATIONS'})
test.append(next(r for r in manifest.findall('application/receiver') if r.get(name,'').endswith('.LetterReceiver')))
entries = manifest.findall('application/activity')
for activity in entries:
    if activity.get(name, '').startswith('games.afterbell.'):
        test.append(activity)

# Validate the actual internal targets, then stop tests at the outgoing Activity boundary.
for target in ('dev.rustfish.chess.MainActivity', 'dev.sever.polarnight.Game',
               'com.nachofarm.game.FarmActivity', 'com.yulik.game.MainActivity',
               'games.signal.collection.MainActivity', 'com.phonesimulator.game.MainActivity'):
    entry = next(el for el in entries if el.get(name) == target)
    assert entry.get(attr + 'exported') == 'false', target
    ET.SubElement(test, 'activity', {name: target, attr + 'exported': 'false'})
    pkg, cls = target.rsplit('.', 1)
    stub = dst / 'targets' / (target.replace('.', '/') + '.kt')
    stub.parent.mkdir(exist_ok=True, parents=True)
    stub.write_text(f'package {pkg}\nclass {cls} : android.app.Activity()\n')
ET.ElementTree(root).write(dst / 'AndroidManifest.xml', encoding='utf-8')
