from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch
import runtime as rt

class ControllerTest(unittest.TestCase):
    def setUp(self):
        self.home=Path(self.enterContext(tempfile.TemporaryDirectory()))
        self.enterContext(patch.object(rt,'ROOT',self.home))
        self.enterContext(patch.object(rt,'AVD',self.home/'android/avd'))

    def test_guest_path(self):
        self.assertTrue(rt.allowed('/sdcard/Download/WintrOne/Заметки 1.json'))
        for p in ['/sdcard/Downloads/f','/sdcard/Download/../f','/sdcard/Download//bad',
                  '/sdcard/Download/.','/sdcard/Download/\nx','/data/local/private']:
            self.assertFalse(rt.allowed(p))

    def test_integrity(self):
        p=self.home/'new.apk'
        p.write_bytes(b'wrong')
        with self.assertRaises(rt.Problem):rt.verified(p)
        with patch.object(rt,'APK_BYTES',5), self.assertRaises(rt.Problem):rt.verified(p)
        with patch.object(rt,'APK_BYTES',5),patch.object(rt,'SHA',rt.digest(p)):
            self.assertEqual(rt.verified(p),p)

    def test_other_device(self):
        with patch.object(rt,'run',return_value='AnotherPhone\nOK') as cmd:
            with self.assertRaises(rt.Problem):rt.stop()
            self.assertEqual(cmd.call_count,1)
            self.assertEqual(cmd.call_args.args,('-s',rt.SERIAL,'emu','avd','name'))

    def test_unknown_module_no_adb(self):
        with patch.object(rt,'run') as cmd:
            with self.assertRaises(rt.Problem):rt.launch('not_a_module')
            cmd.assert_not_called()

    def test_locked(self):
        with rt.locked():
            with self.assertRaises(rt.Problem):
                with rt.locked():self.fail()

    def test_keep_existing_android(self):
        with patch.object(rt,'identity',return_value=True),patch.object(rt,'DESK_FILE',self.home/'absent'), \
             patch.object(rt,'installed',return_value=True),patch.object(rt,'adb') as cmd:
            self.assertTrue(rt.provision(print))
            cmd.assert_not_called()

    def test_no_overwrite(self):
        p=self.home/'sample'
        p.write_text('safe')
        def pull(*args,**kw):Path(args[-1]).write_text('other')
        with patch.object(rt,'download_list',return_value=['sample']),patch.object(rt,'adb',side_effect=pull):
            with self.assertRaises(rt.Problem):rt.receive('sample',self.home)
        self.assertEqual(p.read_text(),'safe')

    def test_only_approved_intents(self):
        with patch.object(rt,'start'),patch.object(rt,'provision',return_value=True), \
             patch.object(rt,'identity',return_value=True),patch.object(rt,'installed',return_value=True), \
             patch.object(rt,'adb',return_value='Status: ok') as adb:
            self.assertEqual(rt.launch('notes',lambda _:None),rt.FULL)
            self.assertIn('dev.wintr.suite.Notebook',adb.call_args.args)
            self.assertIn(rt.FULL+'/dev.wintr.suite.Home',adb.call_args.args)
            self.assertEqual(rt.launch('desk',lambda _:None),rt.DESK)
            self.assertIn(rt.DESK+'/dev.wintr.suite.Home',adb.call_args.args)

if __name__=='__main__':unittest.main()
