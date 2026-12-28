"""Extract the phone command activity, manifest entries and resources for Android tests."""
from pathlib import Path
import shutil
import xml.etree.ElementTree as ET

here = Path(__file__).resolve().parent
src = here.parents[2] / 'app/src/main'
dst = here / 'build/input'
if dst.exists():
    shutil.rmtree(dst)
(dst / 'sources').mkdir(parents=True)
for component in ('PhoneActivity', 'PhoneRunner', 'PhonePlan'):
    shutil.copy(src / f'java/com/localmind/chat/{component}.kt', dst / 'sources')
(dst / 'res/values').mkdir(parents=True)
shutil.copy(src / 'res/values/lm_styles.xml', dst / 'res/values')
shutil.copytree(src / 'res/font', dst / 'res/font')

android = 'http://schemas.android.com/apk/res/android'
ET.register_namespace('android', android)
attr = '{' + android + '}'
root = ET.Element('manifest')
manifest = ET.parse(src / 'AndroidManifest.xml')
for permission in ('android.permission.MODIFY_AUDIO_SETTINGS', 'com.android.alarm.permission.SET_ALARM'):
    assert any(node.get(attr + 'name') == permission for node in manifest.findall('uses-permission'))
    ET.SubElement(root, 'uses-permission', {attr + 'name': permission})
application = ET.SubElement(root, 'application', {
    attr + 'theme': '@style/AppTheme',
    attr + 'allowBackup': 'false',
    attr + 'hardwareAccelerated': 'true',
    attr + 'enableOnBackInvokedCallback': 'false',
})
entries = manifest.findall('application/activity')
for activity in ('PhoneActivity',):
    name = 'com.localmind.chat.' + activity
    entry = next(el for el in entries if el.get(attr + 'name') == name)
    assert entry.get(attr + 'exported') == 'false', name
    application.append(entry)
ET.ElementTree(root).write(dst / 'AndroidManifest.xml', encoding='utf-8')
