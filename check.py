from pathlib import Path
import sys, zipfile, re, hashlib, subprocess, json
apk = Path(sys.argv[1])
with zipfile.ZipFile(apk) as z:
    names = z.namelist()
    assert len(set(names)) == len(names)
    assert 'assets/kuzya.html' not in names and not any('clicker' in s.lower() for s in names)
    assert 'assets/photos.pack' in names and z.getinfo('assets/photos.pack').compress_type == 0
    assert z.getinfo('assets/photos.pack').file_size==488335220
    for name in ['Sever.html','Wintru.html','Android-Modules-Catalog.html','index.html','photos.idx','wintr.studio-6.3.0.geode','Wintr-Minimal-16.gmd']:
        assert z.getinfo('assets/'+name).file_size>0
    for lib in ['rustfish','frost','localmind_gguf','ikernel','gpuhost','xul']:
        assert z.getinfo('lib/arm64-v8a/lib'+lib+'.so').file_size>0
    # AAPT2 can shorten the packaged filenames.
    packed = {hashlib.sha256(z.read(n)).digest() for n in names if n.startswith('res/') and n.endswith('.ogg')}
    for name in ['polar','rain','station']:
        sound = (Path(__file__).parent/'app/src/main/res/raw'/('wave_'+name+'.ogg')).read_bytes()
        assert sound.startswith(b'OggS') and hashlib.sha256(sound).digest() in packed
    for game in ["Sever.html","index.html"]:
        assert z.read("assets/"+game)==(Path(__file__).parent/"app/src/main/assets"/game).read_bytes()
    route = json.loads(z.read('assets/explore/paris/route.json'))
    assert len(route)==10
    for frame in route:
        assert frame['license']=='CC-BY-SA-4.0'
        assert z.read("assets/explore/"+frame["src"]).startswith(b'\xff\xd8')
    src = Path(__file__).parent / 'app/src/main'
    assert z.getinfo('assets/sever/media.js').file_size > 9000000
    for song in ('wardance', 'terranova'):
        assert b'ftyp' in z.read(f'assets/sever/{song}.m4a')[:16]
    for folder in ('explore', 'rustfish', 'sever', 'sudo', 'afterstory', 'before', 'wait', 'cross'):
        for f in (src / 'assets' / folder).rglob('*'):
            if f.is_file():
                assert z.read(f.relative_to(src).as_posix()) == f.read_bytes(), f
    for abi in ('arm64-v8a', 'x86'):
        lib = abi+'/librustfish.so'
        assert z.read('lib/'+lib) == (src/'jniLibs'/lib).read_bytes(), lib
    engines = {
        'stockfish':'ffd8fc2004d3d19f9fdab95d84c92709aea92e8d3af405eda0b281b23cf1daf8',
        'plentychess':'19ccfa96dcba3d4a5d06a63381a70f807800c9a6a70c877311c37badb298d3d0',
        'reckless':None, 'berserk':None, 'obsidian':None, 'viridithas':None, 'cinder':None,
        'koivisto':None, 'ethereal':None, 'weiss':None, 'smallbrain':None,
        'lc0':'bb5d18f268ea7c3af5fc9e22d7731ff27e71a6b720231727fc901187a47061e1',
    }
    for engine, digest in engines.items():
        lib = 'arm64-v8a/lib'+engine+'.so'
        binary = z.read('lib/'+lib)
        assert binary.startswith(b'\x7fELF') and int.from_bytes(binary[18:20],'little') == 183
        minimum = {
            'berserk':20_000_000, 'obsidian':20_000_000, 'lc0':20_000_000,
            'koivisto':12_000_000, 'ethereal':500_000, 'weiss':500_000, 'smallbrain':7_000_000,
        }.get(engine, 50_000_000)
        assert len(binary)>minimum, lib
        assert digest is None or hashlib.sha256(binary).hexdigest()==digest
        original = src/'jniLibs'/lib
        if original.exists():
            assert binary == original.read_bytes(), lib
    dex_files = [s for s in names if re.fullmatch(r'classes\d*\.dex',s)]
    assert len(set(hashlib.sha256(z.read(f)).digest() for f in dex_files))==len(dex_files)
    classes = b''.join(z.read(s) for s in names if re.fullmatch(r'classes\d*\.dex',s))
    for cls in ("TerraAssistant","TerraProjects","IdeActivity","TerraPreview","PhoneActivity","WritingStudioKt","WritingToolsKt","WritingActions","StudyCard","GalleryBatchKt"):
        assert ("Lcom/localmind/chat/" + cls + ";").encode() in classes, cls
    assert b'Ldev/rustfish/chess/CoachModes;' in classes
    assert b'Ldev/rustfish/chess/BotVoice;' in classes and b'voiceError' in classes
    assert z.read('assets/localmind/gallery-termux.sh') == (src/'assets/localmind/gallery-termux.sh').read_bytes()
    assert b'src="club.js"' in z.read('assets/rustfish/index.html')
    assert b'clubScores' in z.read('assets/rustfish/club.js')
    assert b'src="kotiki.js"' in z.read('assets/rustfish/index.html')
    assert b'catTrainer' in z.read('assets/rustfish/kotiki.js')
    assert b'com.localmind.chat.gpu.models' in classes
    assert b'Lcom/nachofarm/farm/CatArt;' in classes and b'/cats/' in classes
    assert b'src="talk.js"' in z.read('assets/rustfish/index.html')
    assert b'src="practice.js"' in z.read('assets/rustfish/index.html')
    entry = z.read('assets/rustfish/index.html')
    for asset in ('school.css', 'positions.js', 'lessons.js', 'endgame.js', 'school.js'):
        assert asset.encode() in entry and z.getinfo('assets/rustfish/' + asset).file_size > 0
    assert entry.index(b'school.js') < entry.index(b'report.js')  # init runs in report.js
    assert b'lessonsV1' in z.read('assets/rustfish/practice.js')
    chat = z.read('assets/rustfish/talk.js')
    assert b"send('ask'" in chat and b"send('speak'" in chat and b'en passant' in chat
    assert b'coachModes' in classes and b'prompt_templates' in classes
    # Each engine must be discoverable via the Android bridge and the picker.
    picker = z.read('assets/rustfish/play.js')
    for engine in engines:
        assert engine.encode() + b'\0' in classes, engine
        assert (engine+':[').encode() in picker, engine
    assert b'kuzzyaclicker' not in classes.lower() and b'kuzyaclicker' not in classes.lower()
    for art in ('window', 'windows', 'girls', 'rin', 'yuna'):
        assert z.read(f'assets/sudo/art/{art}.png').startswith(b'\x89PNG')
    for name in ('mio', 'aki', 'rin', 'yuna'):
        assert z.read('assets/afterstory/' + name + '.txt').decode().strip()
    for name in names:
        if name.startswith('assets/sudo/') and name.endswith(('.mp3','.wav')):
            assert z.getinfo(name).compress_type == zipfile.ZIP_STORED, name
    assert z.getinfo('assets/sudo/art/call.mp3').file_size > 0
    assert not any(n.lower().endswith('.apk') and 'sudo' in n.lower() for n in names)
    assert z.read('assets/wait/story.txt').decode().strip()
    for c in ['games.afterbell.afterstory.StoryModels','games.afterbell.afterstory.EveningPlay','games.afterbell.afterstory.WindowTalk','games.afterbell.afterstory.WindowDialogue','games.afterbell.cross.DeskActivity','games.afterbell.wait.WaitActivity','games.afterbell.before.BeforeActivity','games.afterbell.sudo.GameActivity','games.afterbell.afterstory.AfterStoryActivity','games.afterbell.afterstory.WindowActivity','com.localmind.chat.TerraCodeGpu','dev.rustfish.chess.Classic','dev.wintr.suite.PickedPhoto','dev.wintr.explore.Explore','dev.wintr.explore.Mind','dev.wintr.suite.ExploreAudio','com.localmind.chat.BrowserChatService','dev.wintr.suite.Home','com.nachofarm.farm.FarmScene','com.nachofarm.farm.FarmDisplay','dev.wintr.suite.CatMelody','dev.wintr.suite.Wave','dev.wintr.suite.WaveService','dev.wintr.suite.Notebook','dev.wintr.suite.WintrDock','dev.wintr.suite.WintrDock$Handle','dev.wintr.suite.SteamDesk','dev.wintr.suite.Frost','dev.wintr.suite.Document','dev.wintr.suite.WinterTools','com.localmind.chat.MainActivity','dev.iwinter.panel.MainActivity','dev.iamwinter.MainActivity','gmd.wintersnow.installer.LibraryActivity','com.example.liquidlauncher.MainActivity','com.windowslauncher.home.MainActivity','gmd.wintersnow.launcher.HomeActivity','gmd.wintersnow.browser.BrowserActivity','gmd.wintersnow.tube.TubeActivity','gmd.wintersnow.island.SettingsActivity','dev.rustfish.chess.MainActivity','dev.sever.polarnight.Game','com.nachofarm.game.FarmActivity','com.yulik.game.MainActivity','games.signal.collection.MainActivity','com.phonesimulator.game.MainActivity']:
        assert ('L'+c.replace('.','/')+';').encode() in classes, c
    assert z.testzip() is None
print('OK,',len(names),'entries')
with open(apk,'rb') as f: print(hashlib.file_digest(f,'sha256').hexdigest(),apk.name)

