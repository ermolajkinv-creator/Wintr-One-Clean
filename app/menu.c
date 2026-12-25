#ifndef _GNU_SOURCE
#define _GNU_SOURCE
#endif
#include <errno.h>
#include <fcntl.h>
#include <math.h>
#include <limits.h>
#include <stdarg.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>
#include <sys/stat.h>
#include <sys/statvfs.h>
#include <time.h>
#include "ui.h"
#include "device.h"
#include "storage.h"
#include "ota.h"
#include <strings.h>

#include "owner.h"
#define TERRA_VERSION "1.2 dev"

enum Page { WELCOME,HOME,DRIVES,CONNECT,FILES,DETAIL,BACKUP,DIAG,LOG,STYLES,REVIEW,RESULT,VIEW_TEXT,FLASH,APPROVE,FINAL,OWNER,EXIT_MENU };
enum Command {
    NONE,ENTER,PREV,STOCK,TO_HOME,TO_DRIVES,TO_FILES,TO_BACKUP,TO_DIAG,TO_LOG,TO_STYLES,
    RESCAN,READ_ONLY,READ_WRITE,EJECT,LOCAL,EXTERNAL,UPDIR,BACK_PAGE,NEXT_PAGE,
    HASH,VERIFY,COPY,VERIFY_SET,MAKE_SET,EXPORT,OKAY,REFRESH,TO_EXIT,PREVIEW,TO_FLASH,PICK_PACKAGE,INSTALL,RESTORE,CONTINUE_WRITE,DO_WRITE,BOOT_OS,OPEN_OWNER,AUTH_OWNER,
    THEME_0=100,MEDIA_0=200,FILE_0=300
};
typedef struct {int x,y,w,h,cmd;} Touch;
typedef struct {const char *name;Color accent,second,bg,card,sub;} Style;
static const Style styles[]={
  {"Магма",0xffab7b,0xff784d,0x0e0e12,0x1d1c22,0xc0babe},
  {"Лагуна",0x85eacf,0x08b8c5,0x091212,0x192625,0xb6ccc9},
  {"Ирис",0xc4b3ff,0x8669ef,0x0e0c18,0x211e31,0xc3bed4},
  {"AMOLED",0xe7edf6,0x909fb5,0x000000,0x141418,0xb8bec9}
};
static int style,internal;
#define A styles[style].accent
#define B styles[style].second
#define BG styles[style].bg
#define CARD styles[style].card
#define SUB styles[style].sub
#define INK 0xf9f8fa
static enum Page page,after,return_page;
static int focus,nkeys,timeout,exit_requested,battery,writable,external,selected,devices,offset,diroff;
static Touch keys[30];
static DeviceMedia media[DEVICE_MAX_MEDIA],current;
static const char *slot;
static char dir[2048],path[2400],info[512],caption[128],last[9][128],clipboard[256],session[96];
static int nlog,todo,ok,write_attempted,offer_reboot;
static TerraOTA package;
static TsRestorePlan restore;
static int64_t armed;
static const char *suffix(void){
    return !strcmp(slot,"a")?"_a":!strcmp(slot,"b")?"_b":NULL;
}
static TsEntry *items;
static size_t count;
static uint64_t size,budget=32u*1024u*1024u;
static int64_t last_progress;
#ifdef UI_FIXTURE
static char scratch[]="./screenshots/test-XXXXXX";
#else
static char scratch[]="/tmp/terra-XXXXXX";
#endif

static void report(const char *s){
    if(nlog==9){memmove(last,last+1,8*sizeof last[0]);nlog--;}
    snprintf(last[nlog++],sizeof last[0],"%s",s);
}
static const char *root(void){if(internal)return owner_media();return external?device_root():(session[0]?session:NULL);}
static const char *drive(void){return current.usb?"USB OTG":"microSD";}
static const char *human(uint64_t bytes,char *s,size_t len){
    const char* const names[]={"Б","КиБ","МиБ","ГиБ","ТиБ"};
    double x=(double)bytes;
    int i=0;
    while(x>=1024&&i<4){i++;x/=1024;}
    snprintf(s,len,x>=10||i==0?"%.0f %s":"%.1f %s",x,names[i]);
    return s;
}
static uint64_t space_at(const char* rootpath){
    struct statvfs v;
    return rootpath && statvfs(rootpath,&v)==0?(uint64_t)v.f_frsize*v.f_bavail:0;
}
static int button(int x,int y,int w,int h,int cmd,Color c,int r){
    int i=nkeys++;
    keys[i]=(Touch){x,y,w,h,cmd};
    if(focus==i){rect(x-4,y-4,w+8,h+8,r+4,A);rect(x-2,y-2,w+4,h+4,r+2,BG);}
    rect(x,y,w,h,r,c);
    return i;
}
static void row(int y,int glyph,const char *label,const char *hint,int cmd){
    button(18,y,324,65,cmd,CARD,18);
    rect(30,y+14,37,37,13,mix(CARD,A,29));
    icon(glyph,37,y+21,23,A);
    text(79,y+(hint?27:38),15,1,INK,221,label);
    if(hint)text(79,y+46,11.8f,0,SUB,226,hint);
    icon(G_CHEVRON,310,y+24,17,SUB);
}
static void primary(int y,const char *label,int cmd){
    button(18,y,324,54,cmd,A,27);
    centered(180,y+32,15.5f,1,0x161419,291,label);
}
static void action2(int y,const char *l,int cmd,const char *r,int cmd2){
    button(18,y,158,50,cmd,CARD,21);button(184,y,158,50,cmd2,CARD,21);
    centered(97,y+30,13.2,1,A,149,l);
    centered(263,y+30,13.2,1,A,149,r);
}
static void para(int y,const char *value){
    text(21,y,13.1f,0,SUB,320,value);
}
static void label(int y,const char *s){
    text(22,y,11.4f,1,A,316,s);
}
static void top(void){
    char s[120];
    icon(G_TERRA,20,22,22,A);
    text(49,39,14.4,1,INK,148,"Terra Recovery");
    snprintf(s,sizeof s,"Слот %s",!strcmp(slot,"a")?"A":!strcmp(slot,"b")?"B":"?");
    rect(194,20,71,26,13,mix(BG,A,35));
    centered(229,37,12,1,A,66,s);
    if(battery>=0)snprintf(s,sizeof s,"%d%%",battery);else strcpy(s,"—");
    text(307-measure(s,12,1),37,12,1,INK,39,s);
    rect(313,26,24,13,4,SUB);rect(315,28,20,9,2,BG);
    if(battery>0)rect(316,29,18*battery/100.f,7,1,battery<16?0xff8a78:INK);
    rect(338,30,1.7,5,1,SUB);
}
static void header(const char *title){
    button(18,68,41,41,PREV,CARD,20);
    icon(G_BACK,27,77,23,INK);text(72,97,23,1,INK,270,title);
}
static void tile(int x,int y,int g,const char *title,const char *subtitle,int cmd){
    button(x,y,157,117,cmd,CARD,23);
    rect(x+14,y+13,37,37,14,mix(CARD,A,30));
    icon(g,x+21,y+20,23,A);icon(G_CHEVRON,x+124,y+22,16,SUB);
    text(x+15,y+77,16.3,1,INK,134,title);
    text(x+15,y+97,11.5,0,SUB,136,subtitle);
}
static void hero(void){
    rect(18,68,324,141,25,0x16161e);
    planet(68,A,B);
    text(34,98,11,1,A,240,"TERRAOS    /    1.5");
    text(33,130,24.5,1,INK,303,"Redmi Note 10S");
    text(34,152,12,0,INK,291,"maltose    ·    Virtual A/B");
}
static void home(void){
    hero();
    tile(18,226,G_FOLDER,"Файлы","Обзор и SHA-256",TO_FILES);
    tile(185,226,G_SHIELD,"Бэкап","Разделы загрузки",TO_BACKUP);
    tile(18,354,G_DRIVE,"Носители",device_root()?drive():"microSD и USB",TO_DRIVES);
    tile(185,354,G_LOG,"Журнал","События сессии",TO_LOG);
    tile(18,482,G_INFO,"Устройство","Слот и память",TO_DIAG);
    tile(185,482,G_THEMES,"Оформление",styles[style].name,TO_STYLES);
    button(18,617,202,73,TO_FLASH,A,22);
    text(35,648,17,1,0x181415,176,"Установить ZIP");
    text(35,668,12.5,0,0x35292b,170,"TerraOS  ·  A/B");
    button(229,617,113,73,TO_EXIT,CARD,22);
    centered(285,648,15,1,INK,108,"OrangeFox");
    centered(285,667,11,0,SUB,108,"Ещё функции");
    int unlocked=owner_media()!=NULL;
    row(703,unlocked?G_FOLDER:G_LOCK,"Память телефона",unlocked?"Файлы владельца  ·  Только чтение":"Разблокировать /data по PIN",OPEN_OWNER);
    centered(180,789,11,0,SUB,332,"Terra Recovery   /   " TERRA_VERSION);
}
static void welcome(void){
    char s[80];
    hero();
    text(23,281,29,1,INK,316,"Инструменты");
    text(23,317,29,1,INK,316,"восстановления");
    para(365,"Установка ZIP, бэкап и восстановление");
    para(386,"с карты памяти или USB OTG.");
    primary(450,"Открыть Terra",ENTER);
    row(520,G_RIGHT,"OrangeFox","Продолжить в штатном меню",STOCK);
    snprintf(s,sizeof s,"Переход в OrangeFox через %d с",timeout);
    centered(180,665,14,1,SUB,326,s);
    rect(40,686,280,4,2,CARD);
    rect(40,686,280*timeout/8.f,4,2,A);
    centered(180,751,12,0,SUB,334,"Для Terra нажми громкость вверх");
}
static void to(enum Page p){
    page=p;focus=-1;battery=device_battery();
}
static void result(const char *title,const char *desc,int good,enum Page back){
    snprintf(caption,sizeof caption,"%s",title);
    snprintf(info,sizeof info,"%s",desc);
    offer_reboot=0;ok=good;after=back;report(title);to(RESULT);
}
static void failure(const char *msg,enum Page back){
    result("Не получилось",msg,0,back);
}
static void scan(void){
    devices=device_scan(media,DEVICE_MAX_MEDIA);offset=0;
    to(DRIVES);
}
static void browse(void){
    char e[TS_ERR]={0};free(items);items=NULL;count=0;
    const char *base=root();
    if(!base||ts_list(base,dir,&items,&count,e)){
        failure(*e?e:(internal?"Доступ к памяти потерян":"Носитель отключён"),HOME);return;
    }
    if(diroff>=(int)count)diroff=0;
    to(FILES);
}
static void go_up(void){
    char *cut=strrchr(dir,'/');
    if(cut)*cut=0;else dir[0]=0;
    diroff=0;browse();
}
static void show_drives(void){
    char desc[120],s[30];
    header("Носители");
    if(device_root()){
        label(155,"ПОДКЛЮЧЕНО");
        snprintf(desc,sizeof desc,"%s  ·  %s  ·  %s",drive(),current.name,current.fs);
        text(21,190,17,1,INK,318,desc);
        snprintf(desc,sizeof desc,"Свободно %s",human(space_at(device_root()),s,sizeof s));
        para(219,desc);para(244,writable?"Чтение и запись":"Только чтение");
        row(285,G_FOLDER,"Открыть файлы",drive(),EXTERNAL);
        row(362,G_SAVE,"Резервная копия","Загрузочные разделы",TO_BACKUP);
        row(439,G_UP,"Отключить","Завершить работу с носителем",EJECT);
        para(554,"Для смены режима отключи носитель");
        para(575,"в этом меню и подключи его заново.");
    } else {
        label(149,"ВНЕШНИЕ ДИСКИ");
        if(devices<=0){
            icon(G_USB,144,234,72,A);
            centered(180,355,18,1,INK,320,devices<0?"Ошибка поиска":"Носителей нет");
            centered(180,387,13,0,SUB,316,"Вставь карту или подключи USB OTG.");
            centered(180,410,13,0,SUB,316,"Поддерживаются FAT32 и exFAT.");
        }
        for(int i=offset;i<devices&&i<offset+5;i++){
            snprintf(desc,sizeof desc,"%s  ·  %s",media[i].name,media[i].fs);
            row(172+(i-offset)*74,media[i].usb?G_USB:G_DRIVE,media[i].usb?"USB OTG":"microSD",desc,MEDIA_0+i);
        }
        if(devices>5)action2(548,"Назад",BACK_PAGE,"Далее",NEXT_PAGE);
        primary(653,"Обновить список",RESCAN);
    }
}
static void show_files(void){
    char s[128],sz[46];
    header("Файлы");
    if(device_root())action2(128,"Временные",LOCAL,drive(),EXTERNAL);
    else row(121,G_DRIVE,"Подключить носитель","microSD или USB OTG",TO_DRIVES);
    snprintf(s,sizeof s,"%s/%.*s",internal?"Телефон":external?drive():"Временные",86,dir);
    text(20,210,13,1,A,320,s);
    if(*dir)row(224,G_UP,"На уровень выше",NULL,UPDIR);
    int base=*dir?299:224;
    if(!count)para(base+52,"Папка пуста");
    for(int i=0;i<5&&i+diroff<(int)count;i++){
        TsEntry *v=&items[i+diroff];
        row(base+i*71,v->dir?G_FOLDER:G_FILE,v->name,v->dir?"Папка":human(v->size,sz,sizeof sz),FILE_0+i);
    }
    if(count>5)action2(664,"Предыдущие",BACK_PAGE,"Дальше",NEXT_PAGE);
    snprintf(s,sizeof s,"%d — %d   /   %zu",count?diroff+1:0,(int)count>diroff+5?diroff+5:(int)count,count);
    centered(180,744,12,0,SUB,320,s);
}
static void detail(void){
    char s[60];
    header("Сведения");
    label(159,internal?"ПАМЯТЬ ВЛАДЕЛЬЦА":external?"ВНЕШНИЙ НОСИТЕЛЬ":"ВРЕМЕННАЯ ПАМЯТЬ");
    text(21,194,16,1,INK,319,clipboard);
    para(222,human(size,s,sizeof s));
    row(258,G_SHIELD,"Вычислить SHA-256","Показать контрольную сумму",HASH);
    row(333,G_TICK,"Проверить файл","Сравнить с соседним .sha256",VERIFY);
    row(408,G_COPY,"Копировать",external?"В /tmp, до 32 МиБ за сеанс":"В корень внешнего носителя",COPY);
    const char *ext=strrchr(clipboard,'.');
    int backup=!strcmp(clipboard,"Manifest.txt") && *dir && external;
    if(backup){
        row(483,G_SHIELD,"Проверить бэкап","Все пять образов по манифесту",VERIFY_SET);
        row(559,G_SAVE,"Восстановить","Только в запасной слот",RESTORE);
        row(635,G_LOG,"Просмотр текста","Содержимое манифеста",PREVIEW);
    }else{
        if(ext && !strcasecmp(ext,".zip") && external)
            row(483,G_SAVE,"Установить ZIP","Проверить подпись и совместимость",INSTALL);
        row(559,G_LOG,"Просмотр текста","Первые 4 КиБ без редактирования",PREVIEW);
        para(673,internal?"На накопителе копия будет без шифрования.":"Существующие файлы останутся на месте.");
        para(696,"Сверяй суммы с доверенным источником.");
    }
}

static char excerpt[4097],lines[384][152];
static int nlines,firstline;
static void wrap_excerpt(void){
    firstline=nlines=0;
    const unsigned char *p=(unsigned char *)excerpt;
    do{
        char *line=lines[nlines++];
        unsigned n=0;
        while(*p && *p!='\n' && n<144){
            unsigned k=1;
            while(k<4&&(p[k]&192)==128)k++;
            memcpy(line+n,p,k);
            line[n+k]=0;
            if(n && measure(line,12,0)>293)break;
            n+=k;p+=k;
        }
        line[n]=0;
        if(*p=='\n')p++;
    }while(*p && nlines<384);
}
static void preview_text(void){
    header("Просмотр");
    text(21,149,14,1,A,316,clipboard);
    rect(18,172,324,432,17,CARD);
    for(int i=0;i<19&&firstline+i<nlines;i++)
        text(31,200+21.5*i,12,0,INK,297,lines[firstline+i]);
    char s[120];
    snprintf(s,sizeof s,"%d / %d    ·    первые 4 КиБ",1+firstline/19,(nlines+18)/19);
    centered(180,638,12,0,SUB,314,s);
    if(nlines>19)action2(671,"Назад",BACK_PAGE,"Далее",NEXT_PAGE);
}
static void show_backup(void){
    char target[120],s[36];
    header("Резервная копия");
    label(155,"ЗАГРУЗОЧНЫЕ РАЗДЕЛЫ");
    const char *parts[]={"boot","dtbo","vbmeta","vbmeta_system","vbmeta_vendor"};
    for(int i=0;i<5;i++){
        int y=176+46*i;rect(18,y,324,42,12,CARD);icon(G_FILE,31,y+12,18,A);
        text(63,y+26,15,1,INK,222,parts[i]);
        snprintf(s,sizeof s,"%s",!strcmp(slot,"a")?"_a":!strcmp(slot,"b")?"_b":"?");
        text(300,y+26,14,1,A,38,s);
    }
    para(449,"После записи образы сверяются по SHA-256.");
    para(472,"Фото, приложения и данные сюда не входят.");
    row(489,G_SHIELD,"Восстановить","Открыть Manifest.txt на карте",PICK_PACKAGE);

    if(device_root()){
        snprintf(target,sizeof target,"%s   ·   свободно %s",drive(),human(space_at(device_root()),s,sizeof s));
        para(578,target);
    }else para(578,"Подключи карту памяти или USB OTG.");
    if(!device_root()||!writable){
        if(device_root())para(608,"Переподключи носитель с правом записи.");
        primary(647,"Выбрать носитель",TO_DRIVES);
    }else if(!strcmp(slot,"?"))para(655,"Текущий слот неизвестен.");
    else primary(647,"Подготовить копию",MAKE_SET);
}
static void show_log(void){
    header("Журнал");
    label(147,"ПОСЛЕДНИЕ СОБЫТИЯ");
    for(int i=0;i<nlog;i++){
        int y=176+i*42;
        circle(28,y-4,3,A);
        text(45,y,13.4,0,INK,289,last[i]);
    }
    para(571,"События этой сессии хранятся в памяти.");
    para(594,"В отчёте нет содержимого файлов.");
    if(writable&&device_root())primary(650,"Сохранить отчёт",EXPORT);
    else row(650,G_USB,"Выбрать носитель","Для экспорта нужна запись",TO_DRIVES);
}
static void diagnostic(void){
    char s[120],amount[44];
    header("Устройство");
    label(147,"СИСТЕМА");
    row(170,G_INFO,"Redmi Note 10S","maltose  /  rosemary",REFRESH);
    snprintf(s,sizeof s,"Активный слот   %s",!strcmp(slot,"b")?"B":!strcmp(slot,"a")?"A":"?");
    row(244,G_SHIELD,s,"Virtual A/B  ·  просмотр",REFRESH);
    snprintf(s,sizeof s,"Временная память   %s",human(space_at("/tmp"),amount,sizeof amount));
    row(318,G_FOLDER,s,"Свободно в /tmp",LOCAL);
    row(392,G_DRIVE,device_root()?drive():"Внешняя память",
        device_root()?(writable?"Чтение и запись":"Только чтение"):"Носитель не подключён",TO_DRIVES);
    label(522,"TERRA RECOVERY   /   " TERRA_VERSION);
    para(551,"Сборка для TerraOS 1.5 на Android 17.");
    row(568,G_LOCK,"Память телефона","Состояние /data и файлы",OPEN_OWNER);
    primary(652,"Обновить",REFRESH);
}
static void show_theme(void){
    header("Оформление");
    label(150,"ЦВЕТ ИНТЕРФЕЙСА");
    for(int i=0;i<4;i++){
        int y=177+84*i;
        button(18,y,324,74,THEME_0+i,CARD,21);
        circle(53,y+37,19,styles[i].accent);
        circle(62,y+44,10,styles[i].second);
        text(91,y+43,17,1,INK,180,styles[i].name);
        if(i==style)icon(G_TICK,299,y+26,22,A);
    }
    para(562,"Тема действует до выхода из Terra.");
    para(585,"Настройки Android не меняются.");
    primary(656,"К инструментам",TO_HOME);
}
static void prompt(int command,enum Page back){
    todo=command;return_page=back;to(REVIEW);
}
static void show_review(void){
    header("Подтверждение");
    icon(G_SAVE,154,168,52,A);
    const char *what,*where;
    if(todo==MAKE_SET){
        what="Создать бэкап?";where="Пять разделов текущего слота";
    }else if(todo==EXPORT){
        what="Сохранить отчёт?";where="Журнал последних событий";
    }else{what="Скопировать файл?";where=clipboard;}
    centered(180,276,22,1,INK,319,what);
    centered(180,315,14,0,SUB,314,where);
    label(391,"КУДА");
    para(421,(todo==COPY&&external)?scratch:drive());
    para(457,internal?"На накопителе копия будет без шифрования.":"Существующие файлы останутся на месте.");
    para(479,"Не извлекай накопитель во время работы.");
    primary(570,"Подтвердить",OKAY);
    row(638,G_BACK,"Отмена",NULL,PREV);
}
static void show_result(void){
    header("Результат");
    circle(180,193,43,mix(CARD,A,30));
    icon(ok?G_TICK:G_CLOSE,160,173,40,ok?A:0xff9a86);
    centered(180,282,19,1,INK,322,caption);
    char line[270];
    int rownum=0;
    for(const char *p=info;*p&&rownum<11;){
        size_t len=0;
        while(p[len]&&p[len]!='\n'&&len+5<sizeof line){
            size_t end=len+1;
            while((p[end]&192)==128&&end+1<sizeof line)end++;
            if(end>=sizeof line)break;
            memcpy(line,p,end);line[end]=0;
            if(measure(line,14,0)>304)break;
            len=end;
        }
        if(!len&&*p!='\n')break;
        line[len]=0;
        centered(180,332+rownum++*25,14,0,SUB,313,line);
        p+=len;
        if(*p=='\n')p++;
    }
    if(offer_reboot)primary(580,"Перезагрузить в Android",BOOT_OS);
    primary(656,"Готово",PREV);
}
static void show_flash(void){
    header("Установить ZIP");
    rect(18,145,324,144,24,CARD);
    icon(G_SHIELD,34,168,34,A);
    text(35,239,20,1,INK,290,"TerraOS 1.5");
    text(35,264,13,0,SUB,282,"maltose    /    Android 17    /    A/B");
    label(348,"ПЕРЕД УСТАНОВКОЙ");
    para(382,"Помести полный подписанный ZIP");
    para(405,"на карту microSD или USB OTG.");
    para(441,"Подключи носитель только для чтения.");
    para(464,"Выбери файл и проверь подпись.");
    para(501,"Заряд от 40%. Сделай копию данных.");
    para(524,"ZIP со скриптами не поддерживаются.");
    primary(596,device_root()&&!writable?"Выбрать ZIP":"Выбрать носитель",PICK_PACKAGE);
    row(667,G_BACK,"Назад",NULL,PREV);
}
static void show_approval(void){
    int ota=todo==INSTALL;
    char line[90],amount[44];
    char target=ota?package.target:restore.target[1];
    header(page==FINAL?"Последний шаг":"Проверка пройдена");
    rect(18,145,324,147,22,CARD);
    icon(page==FINAL?G_SAVE:G_TICK,35,162,28,A);
    text(35,224,18,1,INK,290,ota?"Обновление TerraOS":"Загрузочные разделы");
    snprintf(line,sizeof line,"%s    /    %s",drive(),human(ota?package.bytes:restore.bytes,amount,sizeof amount));
    text(35,254,13,0,SUB,285,line);
    label(340,ota?"ПОДПИСАННЫЙ ZIP":"ПРОВЕРЕНО 5 ОБРАЗОВ");
    text(21,370,15,1,INK,315,ota?clipboard:restore.recovery==2?"Подписанный boot Terra":restore.recovery?"Terra Recovery 1.0":"TerraOS 1.5");
    snprintf(line,sizeof line,"Активный слот %c    /    Запись в %c",slot[0]-32,target-32);
    text(21,417,15,1,A,317,line);
    para(467,ota?"Могут измениться системные разделы.":"Содержимое запасного слота изменится.");
    para(489,ota?"Возврат к прошлой версии не гарантирован.":"Активный слот останется прежним.");
    para(530,ota?"Не отключай питание и накопитель.":"Нужна та же сборка системы в обоих слотах.");
    para(552,ota?"Не прерывай обновление.":"Восстановление не затрагивает /data.");
    if(page==FINAL){
        row(589,G_BACK,"Отмена",NULL,PREV);
        primary(680,ota?"Установить обновление":"Записать пять разделов",DO_WRITE);
    }else{
        primary(589,"Продолжить",CONTINUE_WRITE);
        row(662,G_BACK,"Отмена",NULL,PREV);
    }
}
void draw(void){
    nkeys=0;
    rect(0,0,360,800,0,BG);top();
    switch(page){
    case WELCOME:welcome();break;
    case HOME:home();break;
    case DRIVES:show_drives();break;
    case FILES:show_files();break;
    case DETAIL:detail();break;
    case VIEW_TEXT:preview_text();break;
    case BACKUP:show_backup();break;
    case LOG:show_log();break;
    case DIAG:diagnostic();break;
    case STYLES:show_theme();break;
    case REVIEW:show_review();break;
    case FLASH:show_flash();break;
    case APPROVE:case FINAL:show_approval();break;
    case RESULT:show_result();break;
    case OWNER:{
        int available=owner_media()!=NULL;
        header("Память телефона");
        rect(18,141,324,168,24,CARD);
        rect(36,161,49,49,16,mix(CARD,A,35));
        icon(available?G_FOLDER:G_LOCK,47,172,26,A);
        text(36,248,20,1,INK,281,available?"Доступ открыт":"Файлы защищены");
        text(36,279,13,0,SUB,283,available?"/data/media/0    ·    Только чтение":"Android FBE    ·    Владелец");
        label(359,available?"ФАЙЛЫ ВЛАДЕЛЬЦА":"ПРОВЕРКА PIN");
        if(available){
            para(393,"Можно открыть свои папки и перенести");
            para(416,"файлы на карту или USB OTG.");
            para(457,"Для копирования подключи накопитель");
            para(480,"в режиме «Разрешить запись».");
        }else{
            para(393,"Введи PIN экрана блокировки телефона");
            para(416,"в окне OrangeFox внутри recovery.");
            para(457,"Если проверка недоступна, не стирай");
            para(480,"данные и не форматируй /data.");
        }
        para(525,"Доступ сохраняется до перезагрузки.");
        para(548,"Не оставляй устройство без присмотра.");
        primary(604,available?"Открыть файлы":"Перейти к вводу PIN",AUTH_OWNER);
        row(675,G_BACK,"Назад",NULL,PREV);
        break;
    }
    case EXIT_MENU:
        header("OrangeFox");
        label(182,"ШТАТНОЕ МЕНЮ");
        para(223,"Здесь можно установить обновление,");
        para(246,"запустить ADB Sideload или fastbootd,");
        para(269,"перезагрузить устройство и сделать сброс.");
        para(327,"Перед переходом Terra отключит носитель.");
        para(350,"Для возврата перезапусти recovery.");
        primary(537,"Перейти в OrangeFox",STOCK);
        row(609,G_BACK,"Остаться в Terra",NULL,PREV);
        break;
    case CONNECT:{
        char s[100];header(media[selected].usb?"USB OTG":"microSD");
        label(160,"КАК ПОДКЛЮЧИТЬ");
        snprintf(s,sizeof s,"%s   /   %s",media[selected].name,media[selected].fs);para(194,s);
        row(247,G_LOCK,"Только чтение","Обзор и проверка файлов",READ_ONLY);
        row(326,G_SAVE,"Разрешить запись","Бэкап и сохранение отчёта",READ_WRITE);
        para(457,"Подключай только свои накопители.");
        para(480,"Для установки ZIP выбери только чтение.");
        break;
    }
    }
    if(page!=HOME&&page!=WELCOME){
        rect(119,776,122,4,2,mix(BG,SUB,130));
    }
    display();
}
static void progress(const char *name,uint64_t done,uint64_t total){
    int64_t now=millis();
    if(last_progress&&now-last_progress<175)return;
    last_progress=now;
    rect(0,0,360,800,0,BG);top();
    char s[18];double ratio=total?fmin(1.0,done/(double)total):0;
    snprintf(s,sizeof s,"%d%%",(int)(ratio*100));
    centered(180,304,32,1,A,311,s);
    centered(180,357,16,1,INK,311,name);
    rect(28,388,304,6,3,CARD);rect(28,388,304*ratio,6,3,A);
    centered(180,450,13,0,SUB,311,"Не отключай накопитель");
    display();
}
static int export_log(char e[TS_ERR]){
    char file[100],dest[230];
    snprintf(file,sizeof file,"TerraReport-%lld.txt",(long long)time(NULL));
    snprintf(dest,sizeof dest,"%s/%s",scratch,file);
    FILE *f=fopen(dest,"wx");
    if(!f){snprintf(e,TS_ERR,"%s",strerror(errno));return -1;}
    fprintf(f,"Terra Recovery " TERRA_VERSION " / maltose / %s / %d%%\n",slot,battery);
    fprintf(f,"Media: %s (%s) / %s\n",drive(),current.fs,writable?"rw":"ro");
    fprintf(f,"Recovery FBE provider: OrangeFox native. Update engine: signed TerraOS 1.5 A/B only.\n");
    for(int i=0;i<nlog;i++)fprintf(f,"%s\n",last[i]);
    int bad=ferror(f);
    if(fclose(f)||bad){strcpy(e,"Ошибка сохранения");return -1;}
    return ts_copy(scratch,file,device_root(),e);
}
static void perform(int command,enum Page back){
    char e[TS_ERR]={0},msg[410],name[256],hash[65];
    last_progress=0;
    if(command==HASH){
        if(ts_sha256(root(),path,hash,e))failure(e,back);
        else{
            snprintf(msg,sizeof msg,"%.16s\n%.16s\n%.16s\n%.16s",hash,hash+16,hash+32,hash+48);
            result("SHA-256",msg,1,back);
        }
    }else if(command==VERIFY){
        if(ts_verify(root(),path,e))failure(e,back);
        else result("Суммы совпали","Файл соответствует соседнему .sha256.\nЭто не проверка подписи.",1,back);
    }else if(command==VERIFY_SET){
        if(ts_check_backup(root(),dir,e))failure(e,back);
        else result("Бэкап проверен","Все пять образов совпали с манифестом.",1,back);
    }else if(command==COPY&&external){
        if(!session[0]||size>budget)failure("Нет места в /tmp или исчерпан лимит.",back);
        else if(ts_copy_limited(root(),path,scratch,&budget,e))failure(e,back);
        else result("В /tmp до перезагрузки",scratch,1,back);
    }else if(!device_root()||!writable){
        failure("Нужен подключённый носитель с правом записи.",back);
    }else if(command==MAKE_SET){
        const char *suffix=!strcmp(slot,"a")?"_a":!strcmp(slot,"b")?"_b":NULL;
        if(!suffix)failure("Слот неизвестен",back);
        else if(ts_backup(device_root(),suffix,name,e))failure(e,back);
        else {
            snprintf(msg,sizeof msg,"%s\nОткрой Manifest.txt для повторной проверки.",name);
            result("Создана копия",msg,1,back);
        }
    }else if(command==EXPORT){
        if(!session[0])failure("Временная папка недоступна.",back);
        else if(export_log(e))failure(e,back);
        else result("Журнал сохранён","Отчёт и .sha256 в корне носителя.",1,back);
    }else if(command==COPY){
        if(ts_copy(root(),path,device_root(),e))failure(e,back);
        else result("Файл скопирован","Копия и контрольная сумма проверены.",1,back);
    }
}
static void back(void){
    switch(page){
    case WELCOME:exit_requested=1;break;
    case RESULT:to(after);break;
    case REVIEW:to(return_page);break;
    case APPROVE:case FINAL:todo=NONE;to(DETAIL);break;
    case CONNECT:to(DRIVES);break;
    case FILES:if(*dir)go_up();else {internal=0;to(HOME);}break;
    case DETAIL:browse();break;
    case VIEW_TEXT:to(DETAIL);break;
    case HOME:to(EXIT_MENU);break;
    default:to(HOME);break;
    }
}
static void choose(int cmd){
    if(internal && !owner_media()){
        free(items);items=NULL;count=0;
        internal=0;
        *dir=*path=*clipboard=*excerpt=0;
        memset(lines,0,sizeof lines);
        failure("Доступ к памяти потерян.",HOME);draw();return;
    }
    switch(cmd){
    case TO_HOME:case ENTER:to(HOME);break;
    case OPEN_OWNER:to(OWNER);break;
    case AUTH_OWNER:{
        if(page!=OWNER)break;
        int result=owner_unlock();
        if(result==OWNER_OK && owner_media()){
            internal=1;external=0;*dir=0;diroff=0;browse();
        }else if(result==OWNER_DENIED){
            failure("Память заблокирована. Соблюдай время ожидания Android.",OWNER);
        }else if(result==OWNER_MEDIA_ERROR){
            failure("Не удалось подтвердить доступ к файлам владельца. Не форматируй /data.",OWNER);
        }else if(result==OWNER_UNSUPPORTED){
            failure("Проверка PIN недоступна. Нужен один профиль с PIN и совместимые службы шифрования.",OWNER);
        }else failure("Нет связи с модулем разблокировки.",OWNER);
        break;
    }
    case PREV:back();break;
    case STOCK:
        if(device_unmount())failure("Не удалось отключить носитель.",HOME);
        else exit_requested=1;
        break;
    case TO_EXIT:to(EXIT_MENU);break;
    case TO_FLASH:to(FLASH);break;
    case PICK_PACKAGE:
        if(!device_root()||writable)scan();
        else {internal=0;external=1;*dir=0;diroff=0;browse();}
        break;
    case RESTORE:case INSTALL:{
        if(page!=DETAIL)break;
        char e[TS_ERR]={0};
        todo=NONE;
        if(write_attempted){failure("Перезапусти recovery и проверь слоты.",HOME);break;}
        if(!external||!device_root()||writable){
            failure("Отключи носитель в меню и подключи снова в режиме «Только чтение».",DRIVES);break;
        }
        if(!suffix()||device_battery()<40){failure("Нужен заряд от 40% и известный активный слот.",DETAIL);break;}
        last_progress=0;progress("Проверка слотов",0,1);
        int rc=cmd==RESTORE?ts_restore_preview(root(),dir,suffix(),&restore,e):ota_preview(root(),path,&package,progress,e);
        if(rc)failure(e,DETAIL);
        else{todo=cmd;to(APPROVE);}
        break;
    }
    case CONTINUE_WRITE:
        if(page==APPROVE && (todo==RESTORE||todo==INSTALL)){armed=millis();to(FINAL);}
        break;
    case BOOT_OS:
        if(page==RESULT && offer_reboot && ok && write_attempted){
            if(device_unmount() || device_start_android())failure("Перезагрузка недоступна. Выбери Reboot system now в OrangeFox.",HOME);
            else result("Перезагрузка","Ожидание запуска Android.",1,HOME);
        }
        break;
    case DO_WRITE:{
        if(page!=FINAL || (todo!=INSTALL&&todo!=RESTORE) || write_attempted || millis()-armed<600)break;
        if(!device_root()||!external||writable||device_battery()<40||!suffix()){
            failure("Проверь заряд, слот и режим носителя.",HOME);break;
        }
        char e[TS_ERR]={0};
        last_progress=0;progress("Повторная проверка",0,1);
        write_attempted=1;
        int ota=todo==INSTALL;
        todo=NONE;
        int rc=ota?ota_install(root(),path,&package,progress,e):ts_restore(root(),dir,suffix(),&restore,e);
        if(rc)failure(e,HOME);
        else if(ota){result("Обновление готово","Установщик завершил запись.\nПерезагрузи телефон в систему.",1,HOME);offer_reboot=1;}
        else result("Копия восстановлена","Пять разделов записаны и проверены.\nАктивный слот не изменён.",1,HOME);
        break;
    }
    case TO_DIAG:case REFRESH:to(DIAG);break;
    case TO_LOG:to(LOG);break;
    case TO_STYLES:to(STYLES);break;
    case TO_BACKUP:to(BACKUP);break;
    case TO_DRIVES:case RESCAN:scan();break;
    case TO_FILES:case LOCAL:case EXTERNAL:
        internal=0;external=cmd==EXTERNAL||(cmd==TO_FILES&&device_root());
        *dir=0;diroff=0;browse();break;
    case UPDIR:go_up();break;
    case PREVIEW:{
        char e[TS_ERR]={0};
        if(ts_preview(root(),path,excerpt,e))failure(e,DETAIL);
        else {wrap_excerpt();to(VIEW_TEXT);}
        break;
    }
    case BACK_PAGE:case NEXT_PAGE:{
        if(page==VIEW_TEXT){
            if(cmd==NEXT_PAGE&&firstline+19<nlines)firstline+=19;
            if(cmd==BACK_PAGE&&firstline>=19)firstline-=19;
            break;
        }
        int *off=page==DRIVES?&offset:&diroff;
        int n=page==DRIVES?devices:(int)count;
        if(cmd==NEXT_PAGE&&*off+5<n)*off+=5;
        if(cmd==BACK_PAGE&&*off>=5)*off-=5;
        focus=-1;
        break;
    }
    case EJECT:
        if(device_unmount())failure("Носитель занят или отключён.",DRIVES);
        else {writable=0;report("Носитель отключён");scan();}
        break;
    case READ_ONLY:case READ_WRITE:
        if(device_mount(&media[selected],cmd==READ_WRITE))failure(strerror(errno),DRIVES);
        else {
            writable=cmd==READ_WRITE;current=media[selected];
            report(writable?"Носитель доступен для записи":"Носитель подключён для чтения");
            to(DRIVES);
        }
        break;
    case MAKE_SET:case COPY:case EXPORT:
        if(cmd==COPY&&external&&(!session[0]||size>budget))
            failure("Недостаточно места в памяти. Лимит 32 МиБ за сеанс.",DETAIL);
        else if(!(cmd==COPY&&external)&&(!device_root()||!writable))
            failure("В меню носителей разреши запись на карту или USB OTG.",page);
        else prompt(cmd,page);
        break;
    case HASH:case VERIFY:case VERIFY_SET:perform(cmd,page);break;
    case OKAY:perform(todo,return_page);break;
    default:
        if(cmd>=THEME_0&&cmd<THEME_0+4)style=cmd-THEME_0;
        else if(cmd>=MEDIA_0&&cmd<MEDIA_0+devices){selected=cmd-MEDIA_0;to(CONNECT);}
        else if(cmd>=FILE_0&&cmd<FILE_0+5&&(size_t)(diroff+cmd-FILE_0)<count){
            TsEntry *v=&items[diroff+cmd-FILE_0];
            snprintf(path,sizeof path,"%s%s%s",dir,*dir?"/":"",v->name);
            if(v->dir){
                if(strlen(path)>=sizeof dir)failure("Слишком длинный путь.",FILES);
                else {memcpy(dir,path,strlen(path)+1);diroff=0;browse();}
            }else {size=v->size;strcpy(clipboard,v->name);to(DETAIL);}
        }
    }
    if(internal && page!=FILES && page!=DETAIL && page!=VIEW_TEXT && page!=RESULT && page!=REVIEW)
        internal=0;
    if(!exit_requested)draw();
}
void tap(int x,int y){
    focus=-1;
    for(int i=0;i<nkeys;i++){
        Touch k=keys[i];
        if(x>=k.x&&x<k.x+k.w&&y>=k.y&&y<k.y+k.h){choose(k.cmd);return;}
    }
}
void press(int key){
    if(key==2){back();if(!exit_requested)draw();return;}
    if(page==WELCOME){choose(key==-1?ENTER:STOCK);return;}
    if(!nkeys)return;
    if(key==0&&focus>=0&&focus<nkeys){choose(keys[focus].cmd);return;}
    if(focus<0)focus=key<0?nkeys-1:0;
    else focus=(focus+(key<0?-1:1)+nkeys)%nkeys;
    draw();
}
void startup(void){
    slot=device_slot();to(WELCOME);
    if(mkdtemp(scratch))strcpy(session,scratch);
    report("Запуск Terra Recovery");
    ts_progress(progress);
}
void boot_menu(int seconds){timeout=seconds;draw();}
int active(void){return page!=WELCOME;}
int go_stock(void){return exit_requested;}
void cleanup(void){
    free(items);items=NULL;count=0;
    ts_progress(NULL);device_unmount();
    if(session[0])rmdir(scratch);
}

