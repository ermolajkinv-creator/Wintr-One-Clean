'use strict';
const $=id=>document.getElementById(id);
const esc=s=>String(s).replace(/[&<>"']/g,x=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[x]));
function icon(k){
 const paths={
 book:'M12 6Q7 3 2 5V20Q7 18 12 21Q17 18 22 20V5Q17 3 12 6V21',
 restart:'M4 10A8.5 8.5 0 1 1 5 17 M4 4v6h6',
 shield:'M12 2L21 6V11Q21 17 12 22Q3 17 3 11V6Z M8 12l3 3 5-6',
 dice:'M5 3h14q2 0 2 2v14q0 2-2 2H5q-2 0-2-2V5q0-2 2-2M7.5 7.5h.3M16.5 16.5h.3M12 12h.3M7.5 16.5h.3M16.5 7.5h.3',
 target:'M21 12a9 9 0 1 1-9-9m4 9a4 4 0 1 1-4-4m0 4 6-6m0 0V3l3-2v3l-3 2 3 .3 2-3',
 list:'M8 5h13M8 12h13M8 19h13M3 5h.2M3 12h.2M3 19h.2',
 chat:'M9 19l-5 3v-6a9 9 0 1 1 5 3ZM8 10.5h.2m3.8 0h.2m3.8 0h.2',
 send:'M4 20L20 12 4 4 7 12zM7 12h13',
 stop:'M6 6h12v12H6z',
 back:'M19 12H4m7-7-7 7 7 7',x:'M5 5l14 14m0-14L5 19',plus:'M4 12h16M12 4v16',
 left:'M15 5l-7 7 7 7',right:'M9 5l7 7-7 7',undo:'M9 4l-6 6 6 6M4 10h10q7 0 7 9',
 bulb:'M9 17c0-3-4-4-4-9a7 7 0 0 1 14 0c0 5-4 6-4 9zM10 21h4',
 flip:'M3 9a9 9 0 0 1 16-3l1 2m0-5v5h-5M21 15A9 9 0 0 1 5 18l-1-2m0 5v-5h5',
 bot:'M5 7h14q2 0 2 2v9q0 2-2 2H5q-2 0-2-2V9q0-2 2-2M12 7V3m-1 0h2M8 12v2m8-2v2m-6 3h4',
 settings:'M3 6h9m5 0h4M3 12h3m5 0h10M3 18h10m5 0h3M17 6a2.5 2.5 0 1 1-5 0 2.5 2.5 0 1 1 5 0M11 12a2.5 2.5 0 1 1-5 0 2.5 2.5 0 1 1 5 0M18 18a2.5 2.5 0 1 1-5 0 2.5 2.5 0 1 1 5 0',
 more:'M4 12h.2m7.7 0h.2m7.7 0h.2',stats:'M4 20V10m6 10V4m6 16v-7m5 7V8',star:'M12 2q2 9 10 10-8 1-10 10Q11 14 2 12q9-2 10-10Z',
 sound:'M3 9h4l5-5v16l-5-5H3zM16 8q4 4 0 8m3-11q6 7 0 14',
 mute:'M3 9h4l5-5v16l-5-5H3zM16 9l6 6m0-6-6 6',
 human:'M17 8A5 5 0 1 1 7 8a5 5 0 0 1 10 0M3 21a9 7 0 0 1 18 0',
 save:'M5 3h14v18l-7-5-7 5z',gear:'M4 4h16v16H4zM8 8l4 4-4 4m5 0h4',
 check:'M4 12l5 5L20 6',pencil:'M4 16L17 3l4 4L8 20l-5 1zM14 6l4 4',
 photo:'M3 5h18v14H3zM3 17l6-6 4 4 3-3 5 5M16 8h.1'
 };
 return '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="'+(k==='more'?4:1.9)+'" stroke-linecap="round" stroke-linejoin="round"><path d="'+paths[k]+'"/></svg>'
}
document.querySelectorAll('[data-i]').forEach(n=>n.innerHTML=icon(n.dataset.i));
const roster=[
 ['Плюш','Медвежонок, учится ходить','#b5ddad','#b67748'],
 ['Тиша','Кот, играет с риском','#ffd29d','#e47544'],
 ['Сова','Замечает размены','#c6bcfa','#736296'],
 ['Буран','Белый медведь','#9ccfee','#fbf7f1'],
 ['Лис','Любит комбинации','#ffd2a9','#e86936'],
 ['Граф','Кот, клубный игрок','#a3dabf','#494955'],
 ['Филин','Высматривает ошибки','#f4bd99','#895136'],
 ['Полюс','Сильнейший Rustfish','#a7b6ff','#242b40']
].map(([name,note,bg,fur],i)=>({id:'r'+i,name,note,bg,fur,level:i+1}))
function portrait(bot){
 if(bot&&bot===Sudo.girl)return '<span class="face '+bot.id+'" aria-hidden="true"></span>';
 if(Number.isInteger(bot.cat))return '<span class="face catFace"><img src="cats/'+bot.cat+'" alt=""></span>';
 if(bot.lines)return clubPortrait(bot.id);
 if(bot.photo&&/^data:image\/jpeg;base64,[A-Za-z0-9+/=]+$/.test(bot.photo))return '<span class="face"><img src="'+bot.photo+'" alt=""></span>';
 const base=roster[bot.level-1]||roster[0],{bg,fur}=base;
 const bear=[1,4].includes(base.level),owl=[3,7].includes(base.level);
 let ears=bear?'<circle cx="15" cy="21" r="10"/><circle cx="49" cy="21" r="10"/>':'<path d="M8 31L6 7L27 19H37L58 7L56 31Z"/>';
 if(base.level===5)ears='<path d="M12 32L4 2L27 17H37L60 2L52 32Z"/><path fill="#582c20" d="M4 2L16 10L8 16ZM60 2L48 10L56 16Z"/>';
 const face=owl?'<g fill="#fbe8bf"><circle cx="21" cy="32" r="12"/><circle cx="43" cy="32" r="12"/></g><path fill="#f69747" d="M26 40h12l-6 9z"/>':
 '<path d="M8 32q14-7 24 11 10-18 24-11Q49 59 32 59T8 32" fill="#ffefdb"/><path d="M26 40q6-3 12 0l-6 6Z" fill="#292638"/><path stroke="#292638" stroke-width="2" fill="none" d="M27 48q4 2 5-3 2 5 6 3"/>';
 return '<span class="face"><svg viewBox="0 0 64 64"><path fill="'+bg+'" d="M0 0h64v64H0z"/><path d="M6 67Q32 17 58 67" fill="#273447"/><g fill="'+fur+'">'+ears+'<ellipse cx="32" cy="35" rx="25" ry="23"/></g>'+face+
 [21,43].map(x=>'<circle cx="'+x+'" cy="32" r="'+(owl?7:4)+'" fill="#1d1928"/><circle cx="'+(x+1)+'" cy="30" r="1.5" fill="#fff"/>').join('')+'</svg></span>'
}
let audio;
function unlock(){
 try{if(!audio)audio=new (window.AudioContext||window.webkitAudioContext)();if(audio.state==='suspended')audio.resume()}catch(e){}
}
document.addEventListener('pointerdown',unlock,{passive:true});
function fx(kind){
 if(!audio||!sound)return;
 function note(freq,delay,duration,gain,type){
  const at=audio.currentTime+delay,osc=audio.createOscillator(),amp=audio.createGain();
  osc.type=type||'sine';osc.frequency.setValueAtTime(freq,at);osc.frequency.exponentialRampToValueAtTime(freq*(duration<.12?.45:.997),at+duration);
  amp.gain.setValueAtTime(.0001,at);amp.gain.exponentialRampToValueAtTime(gain,at+.004);amp.gain.exponentialRampToValueAtTime(.0001,at+duration);
  osc.connect(amp);amp.connect(audio.destination);osc.start(at);osc.stop(at+duration+.01)
 }
 if(kind==='end'||kind==='new'){(kind==='end'?[392,494,587,784]:[440,659]).forEach((f,i)=>note(f,i*.087,.32,.115));return}
 note(kind==='capture'?250:410,0,.088,.27,'triangle');note(1080,.003,.038,.084);
 if(kind==='capture'||kind==='castle')note(320,.067,.095,.23,'triangle');
 if(kind==='check')note(784,.09,.26,.12)
}

// Original portraits for the travelling club. Each silhouette is drawn at 80×80.
function clubPortrait(id){
 const p=(fill,d)=>'<path fill="'+fill+'" d="'+d+'"/>';
 const oval=(fill,x,y,rx,ry=rx)=>'<ellipse fill="'+fill+'" cx="'+x+'" cy="'+y+'" rx="'+rx+'" ry="'+ry+'"/>';
 const pair=(x,y,r,c,h=r)=>oval(c,x,y,r,h)+oval(c,80-x,y,r,h);
 const dark='#172037',white='#fffae8',gold='#ffb239',rose='#ff977d';
 const eyes=(x,y,size=4)=>pair(x,y,size,dark,size+1)+pair(x+1,y-2,1.45,'white');
 const blush=pair(21,51,5,rose,2.4);
 const smile=p(dark,'M34 54Q40 59 46 54Q40 64 34 54');
 const nose=oval(dark,40,50,5,3.8);
 let bg,art;
 switch(id){
 case 'ice':
  bg='#93daed';art=oval('#203754',40,53,30,40)+p(white,'M13 57Q14 20 40 34Q66 20 67 57L60 79H20Z')+
   eyes(28,43)+blush+p(gold,'M32 50Q40 43 48 50L40 56Z')+p('#ea5950','M11 61Q40 70 69 61L72 72H10ZM48 70L56 80H68L60 68Z')+
   p('#528cf3','M13 29Q15 6 36 10Q57 5 66 23Z')+p('#3c69d6','M10 26L66 20L69 28L10 34Z')+oval(white,31,9,7);break;
 case 'frog':
  bg='#fee28e';art=oval('#62ae61',40,80,27,24)+pair(24,30,17,'#79bf61')+oval('#88d465',40,47,34,22)+oval('#e2f6aa',40,60,24,10)+
   pair(24,31,12,white)+eyes(24,32,6)+pair(36,45,1.4,'#489755')+blush+p('#274333','M19 48Q40 59 61 48Q40 69 19 48')+oval('#ff928b',41,56,9,2);break;
 case 'bandit':
  bg='#a2d0b1';art=p('#35435b','M9 34L7 9L29 21H51L73 9L71 34Z')+oval('#708297',40,47,33,30)+
   p(white,'M5 34Q40 54 75 34L69 60Q40 88 11 60Z')+p('#33435b','M4 47L20 31L40 40L60 31L76 47L64 57L40 48L16 57Z')+
   pair(24,42,6.6,white)+eyes(24,42)+nose+smile+p('#d9774c','M21 25Q40 1 61 25L40 28Z');break;
 case 'bee':
  bg='#dbc5fa';art=pair(15,57,15,'#fcf3ff',20)+oval(dark,40,60,22,25)+oval(gold,40,73,21,5)+
   p(dark,'M34 23L24 6L23 10L30 26M46 23L56 6L57 10L50 26')+pair(24,9,4,dark)+oval(dark,40,41,29,26)+
   oval('#ffcc4b',40,43,26,22)+p(dark,'M25 22H54L40 35Z')+eyes(29,43)+blush+smile;break;
 case 'panda':
  bg='#fad2b7';art=pair(18,23,14,white)+pair(18,23,10,'#7c3c39')+oval('#993c2e',40,78,25,17)+oval('#d95e32',40,44,32,28)+
   p(white,'M10 34Q21 20 34 31L19 37L10 55ZM70 34Q59 20 46 31L61 37L70 55Z')+
   pair(25,44,9,'#803635',10)+eyes(26,42)+oval(white,40,55,14,12)+nose+smile;break;
 case 'hare':
  bg='#92caee';art=pair(26,22,10,white,21)+pair(26,22,5,'#ffb3af',16)+oval(white,40,51,28,25)+
   p('#ed544e','M14 30L67 26L68 35L12 39ZM64 31L78 25L75 43Z')+eyes(28,47)+pair(22,56,5,rose,3)+oval('#ac6764',40,52,4,3)+smile;break;
 case 'shark':
  bg='#a4e3df';art=p('#3465ac','M36 22Q43 8 61 5L57 28Q79 43 68 64L80 78L54 74H18L3 78L11 61Q2 36 36 22')+
   p('#508acf','M9 43Q29 8 64 34L72 50L41 58Z')+p(white,'M10 47Q35 59 71 47Q67 90 18 73Z')+eyes(23,39)+
   p(dark,'M20 53Q40 59 60 53L54 63L49 57L45 65L40 58L35 65L30 57L26 63Z');break;
 case 'ink':
  bg='#83d0e7';art=pair(15,62,11,'#bd5794')+pair(30,68,11,'#ef83af')+oval('#ee83b2',40,38,28,29)+
   oval('#ffb6cf',27,22,8,4)+pair(26,40,9,white)+eyes(26,40,5)+oval('#b4467b',40,53,8,7)+oval('#572756',40,54,4);break;
 case 'lynx':
  bg='#acca9e';art=p('#473043','M8 3L30 25H50L72 3L67 39H13Z')+
   p('#da9048','M11 13L28 23Q40 18 52 23L69 13V34L77 50L67 49L72 60L40 75L8 60L13 49L3 50L11 34Z')+
   p('#78402e','M32 21L40 34L48 21ZM12 35L32 39L31 35L13 29ZM68 35L48 39L49 35L67 29Z')+pair(31,56,13,white,11)+eyes(25,43)+nose+smile;break;
 case 'chip':
  bg='#98aaf4';art=p('#34406b','M38 9H42V28H38Z')+oval(gold,40,10,6)+pair(12,45,9,'#536597',12)+
   '<rect x="11" y="20" width="58" height="49" rx="14" fill="#e2effd"/><rect x="16" y="28" width="48" height="30" rx="10" fill="#1c2b54"/>'+
   pair(29,41,3.5,'#85fbee',7)+p('#85fbee','M35 48H45L42 52H38Z')+pair(26,63,2,'#869cc7');break;
 case 'ember':
  bg='#ffd391';art=p('#a33c46','M14 40L2 15L24 25H56L78 15L66 40L79 55L52 64H26L1 55Z')+
   p(white,'M16 8L34 27L18 37ZM64 8L46 27L62 37Z')+oval('#ec6552',40,44,27,26)+
   p('#ffc751','M33 18L40 5L47 18L40 31Z')+eyes(26,41,5)+oval('#ffb778',40,59,20,13)+pair(33,55,2,'#a34338')+p(white,'M28 66L34 67L30 73ZM52 66L46 67L50 73Z');break;
 case 'raven':
  bg='#bbadf4';art=oval('#302a4a',40,77,32,17)+oval('#302a4a',40,43,29,29)+p('#453c69','M24 24L27 5L43 17L55 7L53 24L40 44Z')+
   p(white,'M15 31L34 39Q19 54 15 31M65 31L46 39Q61 54 65 31')+pair(25,39,4,dark)+p('#eab04d','M29 49L40 39L51 49L40 65Z')+p('#ffdb8d','M29 49L40 39V54Z');break;
 default:return '';
 }
 return '<span class="face"><svg viewBox="0 0 80 80" aria-hidden="true"><rect width="80" height="80" fill="'+bg+'"/>'+oval('#ffffff2c',5,0,45)+art+'</svg></span>'
}
