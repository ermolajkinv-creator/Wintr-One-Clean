#!/usr/bin/python3 -I
"""Native Linux controls for the Wintr One Android collection."""
from pathlib import Path
import argparse
import math
import sys
import threading
HERE=Path(__file__).resolve().parent
sys.path.insert(0,str(HERE))
import runtime as rt

def cli():
    p=argparse.ArgumentParser(description='Wintr One для Linux')
    p.add_argument('module',nargs='?',choices=list(rt.MODULES)+['stop','status'])
    p.add_argument('--apk',type=Path,help='Подписанный APK 1.13.0')
    args=p.parse_args()
    if args.module=='stop':rt.stop()
    elif args.module=='status':
        if not rt.is_running():print('Wintr One · Android остановлен')
        else:
            print('Android',rt.adb('shell','getprop','ro.build.version.release'),
                  rt.adb('shell','getprop','ro.product.cpu.abilist'))
            for package in (rt.FULL,rt.DESK):print(package,'установлен' if rt.installed(package) else 'не установлен')
    elif args.module or args.apk:rt.launch(args.module or 'catalog',apk=args.apk)
    else:return False
    return True

if __name__=='__main__':
    try:
        if cli():sys.exit(0)
    except (OSError,rt.Problem) as e:sys.exit(str(e))

import gi
gi.require_version('Gtk','3.0')
gi.require_version('Gdk','3.0')
from gi.repository import Gtk,Gdk,GLib,GdkPixbuf

STYLE="""
#one, #one viewport {background:#101117;color:#f4f3fc;}
#one label {color:#f4f3fc;}
#one .name {font-size:21px;font-weight:700;letter-spacing:-.6px;}
#one .small {font-size:13px;color:#adaec2;}
#one .status {font-size:12px;color:#cdffa0;background:#222b23;border-radius:20px;padding:7px 12px;}
#one .hero {padding:23px;border-radius:23px;background-image:linear-gradient(112deg,#e1daff,#b9aafa 70%,#a294ff);}
#one .hero label {color:#201e35;}
#one .title {font-size:30px;font-weight:800;letter-spacing:-.9px;}
#one .heading {font-weight:600;font-size:16px;}
#one .body {font-size:14px;}
#one button {color:#f3f2ff;background:#262635;border:none;box-shadow:none;text-shadow:none;border-radius:14px;padding:11px 14px;}
#one button:hover {background:#333449;}
#one button:disabled {opacity:.55;}
#one button:focus {outline:1px solid #bdacff;outline-offset:2px;}
#one button.open {background:#1c1b31;border-radius:20px;padding:10px 20px;}
#one button.open:hover {background:#343150;}
#one button.open label {color:#f8f6ff;font-weight:600;}
#one .tile {padding:15px 14px;background:#1e1f2b;border:1px solid #282936;border-radius:17px;}
#one .tile:hover {background:#2b2c3b;}
#one .tile label {font-size:14px;font-weight:600;}
#one .tile .small {font-size:12px;font-weight:400;}
#one .symbol {border-radius:12px;padding:10px;}
#one .purple {background:#c9bfff;color:#2d2551;}
#one .lime {background:#ccffa5;color:#233421;}
#one .aqua {background:#95ecd9;color:#163737;}
#one .peach {background:#ffbf9e;color:#46251e;}
#one .blue {background:#9cd8ff;color:#203354;}
#one .rose {background:#ffafce;color:#472034;}
#one separator {background:#2b2c3a;min-height:1px;}
#one .help {color:#c6bbff;background:transparent;padding:5px 8px;}
#one .help label {color:#c9bcff;font-weight:600;}
#one .help:hover {background:#252437;}
"""
def style(w,*names):
    for n in names:w.get_style_context().add_class(n)
    return w

def label(text,*classes):
    return style(Gtk.Label(label=text,xalign=0),*classes)

def box(h=False,gap=10):
    return Gtk.Box(orientation=Gtk.Orientation.HORIZONTAL if h else Gtk.Orientation.VERTICAL,spacing=gap)

def expand(parent,child):parent.pack_start(child,True,True,0)

def art(widget,c):
    a=widget.get_allocation()
    c.translate(a.width-144,a.height*.50);c.scale(.79,.79)
    for i in range(34):
        c.save()
        c.rotate(i*.113)
        c.translate(24,0)
        c.scale(1,.50)
        c.arc(0,0,85,0,math.tau)
        c.set_source_rgba(.31,.225,.84,.072)
        c.fill_preserve()
        c.set_line_width(1.6)
        c.set_source_rgba(1,1,1,.27)
        c.stroke(); c.restore()
    for x,y,r in ((-84,-46,15),(68,53,10),(84,-62,6)):
        c.save();c.translate(x,y)
        c.move_to(0,-r)
        for _ in range(4):
            c.curve_to(r*.14,-r*.25,r*.25,-r*.14,r,0);c.rotate(math.pi/2)
        c.set_source_rgb(.81,1,.62);c.fill();c.restore()
    return False

class Window(Gtk.ApplicationWindow):
    def __init__(self,app):
        super().__init__(application=app,title='Wintr One')
        self.set_name('one');self.set_icon_name('org.wintr.One')
        self.set_position(Gtk.WindowPosition.CENTER)
        self.set_default_size(684,-1)
        self.busy=False
        self.alive=True
        self.actions=[]
        scroll=Gtk.ScrolledWindow()
        scroll.set_policy(Gtk.PolicyType.NEVER,Gtk.PolicyType.AUTOMATIC)
        scroll.set_propagate_natural_height(True);scroll.set_max_content_height(708)
        self.add(scroll)
        body=box(gap=16);body.set_border_width(23);scroll.add(body)
        header=box(True,12)
        logo=GdkPixbuf.Pixbuf.new_from_file_at_scale(str(HERE/'org.wintr.One.svg'),44,44,True)
        header.add(Gtk.Image.new_from_pixbuf(logo))
        brand=box(gap=1);brand.add(label('Wintr One','name'));brand.add(label('Linux  /  Android 14','small'))
        expand(header,brand)
        self.state=label('Проверяю…','status');self.state.set_valign(Gtk.Align.CENTER);header.add(self.state)
        body.add(header)
        hero=Gtk.Overlay()
        panel=style(box(gap=7),'hero')
        panel.add(label('Вся коллекция','title'))
        panel.add(label('Приложения и игры Wintr One','body'))
        line=box(True);line.set_margin_top(10)
        line.add(self.button('Открыть каталог   ↗',lambda:self.go('catalog'),'open'))
        panel.add(line);hero.add(panel)
        artboard=Gtk.DrawingArea();artboard.connect('draw',art)
        hero.add_overlay(artboard);hero.set_overlay_pass_through(artboard,True)
        body.add(hero)
        line=box(True);expand(line,label('Быстрый запуск','heading'))
        line.add(self.button('Открыть Desk  ↗',lambda:self.go('desk'),'help'));body.add(line)
        cards=Gtk.Grid(column_homogeneous=True,row_homogeneous=True,column_spacing=10,row_spacing=10)
        for i,(target,title,desc,symbol,color) in enumerate((
              ('mind','LocalMind','Чат с ИИ','system-users','purple'),
              ('wave','Wintr Wave','Музыка','audio-x-generic','aqua'),
              ('notes','Блокнот','Заметки','document-edit','lime'),
              ('chess','Rustfish','Шахматы','applications-games','peach'),
              ('explore','WinterExplore','Прогулки в 3D','web-browser','blue'),
              ('cats','Котики','Ферма','face-smile','rose'))):
            tile=box(True,11)
            image=Gtk.Image.new_from_icon_name(symbol+'-symbolic',Gtk.IconSize.LARGE_TOOLBAR)
            image.set_pixel_size(21);tile.add(style(image,'symbol',color))
            words=box(gap=3);words.add(label(title));words.add(label(desc,'small'));expand(tile,words)
            b=self.button(None,lambda t=target:self.go(t),'tile');b.add(tile)
            b.get_accessible().set_name(title)
            cards.attach(b,i%3,i//3,1,1)
        body.add(cards)
        row=box(True);row.set_homogeneous(True)
        for title,handler in [('В Android  ↑',self.send),('На компьютер  ↓',self.fetch),('Выбрать APK',self.install)]:
            row.add(self.button(title,handler))
        body.add(row);body.add(Gtk.Separator())
        foot=box(True)
        self.hint=label('Первый запуск может занять пару минут','small')
        self.hint.set_line_wrap(True);self.hint.set_max_width_chars(49)
        expand(foot,self.hint)
        self.power=self.button('Завершить Android',self.stop)
        foot.add(self.power);body.add(foot)
        self.timer=GLib.timeout_add_seconds(8,self.poll)
        self.connect('destroy',self.close_window)
        self.connect('delete-event',self.before_close)
        self.poll()
    def before_close(self,*_):
        if self.busy:self.hint.set_text('Дождись завершения текущей операции.')
        return self.busy
    def close_window(self,*_):
        self.alive=False;GLib.source_remove(self.timer)
    def button(self,text,fn,cls=None):
        b=Gtk.Button(label=text) if text else Gtk.Button()
        if cls:style(b,cls)
        b.connect('clicked',lambda *_:fn());self.actions.append(b)
        return b
    def poll(self):
        if self.alive and not self.busy:
            def check():
                try:running=rt.is_running()
                except Exception:running=False
                def render():
                    if self.alive and not self.busy:
                        self.state.set_text('●   Запущен' if running else '○   В ожидании')
                        self.power.set_sensitive(running)
                    return False
                GLib.idle_add(render)
            threading.Thread(target=check,daemon=True).start()
        return self.alive
    def report(self,text):
        GLib.idle_add(self.hint.set_text,text)
    def work(self,fn,done=None):
        if self.busy:return
        self.busy=True
        for b in self.actions:b.set_sensitive(False)
        self.state.set_text('Выполняю…')
        def run():
            try:result,error=fn(),None
            except Exception as e:result,error=None,str(e)
            GLib.idle_add(finish,result,error)
        def finish(result,error):
            if not self.alive:return False
            self.busy=False
            for b in self.actions:b.set_sensitive(True)
            self.poll()
            if error:self.hint.set_text(error[:230])
            elif done:done(result)
            return False
        threading.Thread(target=run,daemon=True).start()
    def go(self,target):
        self.work(lambda:rt.launch(target,self.report))
    def choose(self,title,folder=False):
        action=Gtk.FileChooserAction.SELECT_FOLDER if folder else Gtk.FileChooserAction.OPEN
        dlg=Gtk.FileChooserNative.new(title,self,action,'Выбрать','Отмена')
        path=dlg.get_filename() if dlg.run()==Gtk.ResponseType.ACCEPT else None
        dlg.destroy()
        return path
    def install(self):
        name=self.choose('Выбери '+rt.RELEASE)
        if name:
            def task():
                self.report('Проверяю файл…');rt.verified(Path(name))
                return rt.launch('catalog',self.report,apk=name)
            self.work(task)
    def send(self):
        name=self.choose('Скопировать файл в загрузки Android')
        if name:self.work(lambda:rt.exchange(name,self.report))
    def fetch(self):
        def choose(files):
            if not files:self.hint.set_text('Папка загрузок Android пуста.');return
            dlg=Gtk.Dialog(title='Из загрузок Android',transient_for=self,modal=True)
            dlg.add_buttons('Отмена',Gtk.ResponseType.CANCEL,'Выбрать папку…',Gtk.ResponseType.ACCEPT)
            combo=Gtk.ComboBoxText()
            for f in files:combo.append_text(f)
            combo.set_active(0);combo.set_margin_start(18);combo.set_margin_end(18)
            combo.set_margin_top(20);combo.set_margin_bottom(20)
            dlg.get_content_area().add(combo);dlg.show_all()
            name=combo.get_active_text() if dlg.run()==Gtk.ResponseType.ACCEPT else None
            dlg.destroy()
            if name:
                folder=self.choose('В какую папку скопировать файл?',True)
                if folder:self.work(lambda:rt.receive(name,folder),lambda f:self.hint.set_text('Сохранено · '+f.name))
        self.work(rt.download_list,choose)
    def stop(self):
        dlg=Gtk.MessageDialog(transient_for=self,modal=True,message_type=Gtk.MessageType.QUESTION,
                              buttons=Gtk.ButtonsType.OK_CANCEL,text='Завершить сеанс Android?')
        dlg.format_secondary_text('Сохрани открытые документы. Установленные приложения и их данные останутся в профиле.')
        answer=dlg.run();dlg.destroy()
        if answer==Gtk.ResponseType.OK:self.work(rt.stop,lambda _:self.hint.set_text('Завершаю Android…'))

def activate(app):
    active=app.get_active_window()
    if active:active.present();return
    css=Gtk.CssProvider();css.load_from_data(STYLE.encode())
    Gtk.StyleContext.add_provider_for_screen(Gdk.Screen.get_default(),css,Gtk.STYLE_PROVIDER_PRIORITY_APPLICATION)
    win=Window(app);win.show_all();win.present()

if __name__=='__main__':
    app=Gtk.Application(application_id='org.wintr.One')
    app.connect('activate',activate)
    raise SystemExit(app.run())
