'use strict';
// Stable indices in CatCatalog.CATS. Both farm copies use the same portrait.
const Kotiki=(()=>{
 const cats=[
  ['МяоХруст',2,'bandit','Размены','Хрум! Сколько пешек можно съесть безнаказанно?','Перед взятием посчитай, кто может взять в ответ.'],
  ['Юлик',3,'ice','Взятие на проходе','Мяу! Рвану на два поля. Успеешь взять на проходе?','После двойного хода пешки проверь взятие на проходе. На него есть один ход.'],
  ['Сима',3,'panda','Пешечные цепи','Строю крепость для дневного сна. Найдёшь вход?','Найди основание пешечной цепи. Какая фигура его защищает?'],
  ['Волейбольный Котик',4,'hare','Темп','Подача! Кто первым выведет обеих лошадок?','Посчитай, сколько фигур ещё ждут своего первого хода.'],
  ['Мей Мей (барс)',7,'shark','Контратака','Я притаюсь на краю доски. Центр пока твой.','Перед контрударом проверь самую сильную угрозу соперника.'],
  ['Мей Мей',5,'ink','Фианкетто','Из угла видно всю доску. Особенно слону!','Проследи путь слона до первой преграды. Что за ней?'],
  ['Маленький котик',1,'frog','Ходы коня','У меня короткие лапки, зато конь далеко прыгает!','Попробуй назвать все поля, на которые прыгает один из коней.'],
  ['Виталик',6,'lynx','Защита центра','Давай выясним, чья пешка дольше простоит в центре.','Сравни число атак и защит на центральных полях.'],
  ['Котость',4,'bee','Инициатива','Люблю жертвовать пешки. Особенно чужие.','Проверь, можно ли выиграть время нападением на фигуру.'],
  ['Ашерсть',5,'panda','Профилактика','Усы чуют опасность за два хода. Проверим?','Спроси себя, что сыграл бы соперник, будь сейчас его ход.'],
  ['Ачерон',8,'ember','Атака на короля','У короля девять жизней? Сейчас узнаем.','Какие поля остались у короля для отступления?'],
  ['Комару',2,'frog','Вилки','Одной лапой за две фигуры. Вот бы так с рыбками!','Ищи поле, с которого конь нападёт на две цели.'],
  ['Согги',1,'panda','Безопасность короля','Я промок. Пойду прятаться под рокировку.','Посмотри, что мешает короткой рокировке с каждой стороны.'],
  ['Чипи',3,'hare','Развитие','Чипи-чипи! Выведу слона и коня в одном ритме.','Попробуй улучшить фигуру, которая пока стоит дома.'],
  ['Дуся',4,'lynx','Защита фигур','Сначала пересчитаю всех своих пешек. И твоих тоже.','Найди незащищённую фигуру. Можно ли на неё напасть?'],
  ['Кокос',5,'ink','Диагонали','Скорлупа крепкая. Попробуй расколоть её слоном.','Если пешка сдвинется, какую диагональ она откроет?'],
  ['Кузя',6,'bandit','Погоня за ферзём','Буду гоняться за ферзём, как за лазером.','Можно ли вывести фигуру с нападением на ферзя?'],
  ['Ириска',3,'bee','Гамбиты','Пешка в подарок! Только внимательно посмотри на доску.','Что получит соперник за отданную пешку?'],
  ['Графит',8,'raven','План партии','Намечу план карандашом. А ты попробуй его стереть.','Найди свою самую пассивную фигуру и наметь ей маршрут.'],
  ['Снежка',2,'ice','Пешечные ходы','Пешка оставит след на снегу. Лови её на проходе!','Проверь пешки по соседству перед ходом на два поля.'],
  ['Латте',5,'chip','Позиционное давление','Сыграем медленно. Пусть соперник сам откроет центр.','Какая пешка мешает твоим фигурам работать вместе?'],
  ['Пятнышко',4,'frog','Опорные поля','Каждому пятнышку своё поле. Коню тоже!','Где коня не сможет прогнать вражеская пешка?'],
  ['Черника',7,'raven','Связки','Люблю запутывать фигуры, как нитки в клубке.','Проверь, что стоит за фигурой на линии атаки.'],
  ['Васаби',7,'ember','Острые варианты','Сыграем поострее? Лапы уже горят!','Сначала проверь шахи и взятия обеих сторон.'],
  ['Плюша',1,'hare','Первые ходы','Устраивайся поудобнее. Можно думать сколько хочешь.','Проверь, будет ли фигура защищена на новом поле.']
 ].map(([name,level,opening,note,hello,tip],cat)=>{
  const book=Club.rivals.find(b=>b.id===opening);
  return {id:'cat'+cat,cat,name,level,opening,note,hello,tip,lines:book.lines,
   guide:opening==='ice'?book.guide:tip,
   persona:'Ты '+name+' из Kotiki. Твоя тема — '+note.toLowerCase()+'. Сохраняй манеру приветствия «'+hello+'».',
   took:'Мур! А какой у тебя ответ?',lost:'Упс, лапа дрогнула. '+tip}
 });
 let selected=cats.find(c=>c.id===get('catTrainer',''));
 const trainer=()=>selected;
 function banner(){
  return '<button class="catLink" data-do="cats"><span class="catStack">'+[0,2,1].map(i=>portrait(cats[i])).join('')+
   '</span><span class="grow"><b>Котики · '+cats.length+'</b><small>Соперники и тренеры</small></span>'+icon('right')+'</button>'
 }
 function browser(training){
  if(training&&running)return notice('Дождись конца разбора или останови его');
  sheet(training?'Выбери тренера':'Команда Kotiki',
   '<div class="pair seg">'+action('cats','Соперники','bot',training?'':'active')+action('catCoaches','Тренеры','star',training?'active':'')+'</div>'+
   (training?'<div class="list catReset">'+row('train:none','Обычный тренер','Без персонажа',icon('star'),!selected)+'</div>':'')+
   '<input type="search" id="catSearch" placeholder="Имя или тема" aria-label="Найти котика" autocomplete="off">'+
   '<div class="rivalGrid catGrid" id="catGrid"></div><p id="noCat" hidden>Никого не нашли. Попробуй другое имя.</p>'+
   action(training?'coach':'bots',training?'К тренеру':'Ко всем ботам','back','secondary'));
  const search=$('catSearch');
  function filter(){
   const match=search.value.toLowerCase().trim();
   const visible=cats.filter(c=>(c.name+' '+c.note+' '+c.tip+' '+c.hello).toLowerCase().includes(match));
   $('noCat').hidden=visible.length>0;
   $('catGrid').innerHTML=visible.map(c=>training?
    '<button data-do="train:'+c.id+'" class="rival'+(selected===c?' current':'')+'" aria-pressed="'+(selected===c)+'">'+
     portrait(c)+'<b>'+esc(c.name)+'</b><small>'+esc(c.note)+'</small>'+(selected===c?icon('check'):'')+'</button>':
    Club.tile(c)).join('')
  }
  search.oninput=filter;filter()
 }
 function choose(id){
  if(running)return notice('Дождись конца разбора или останови его');
  const next=cats.find(c=>c.id===id);
  if(!next&&id!=='none')return;
  if(next!==selected){
   if(!store('catTrainer',id))return;
   resetCoach();selected=next;draw()
  }
  coach()
 }
 function choice(){
  return '<div class="list trainerChoice">'+row('catCoaches',selected?'Тренер · '+selected.name:'Выбрать котика-тренера',
   selected?selected.note+' · сменить':'Подсказки и разбор с Kotiki',selected?portrait(selected):portrait(cats[0]))+'</div>'
 }
 function prompt(){
  return selected?'Ты '+selected.name+' из Kotiki, шахматный тренер. Твоя тема — '+selected.note.toLowerCase()+
   '. Если уместно, задай вопрос по теме. Пример совета: «'+selected.tip+'»\n':''
 }
 function showHint(){
  const target=$('catHint');
  target.hidden=!selected||!hint||focus>=0||rivalHint;
  if(!target.hidden)target.innerHTML=portrait(selected)+'<span><b>'+esc(selected.name)+' · Совет</b><br>'+esc(hintFacts(hint).replace(/^./,s=>s.toUpperCase()))+'</span>'
 }
 function review(r,diff){
  if(!selected)return '';
  const prev=r.n===1?startFen:report[r.n-2].fen;
  const taken=describe(moves[r.n-1],prev).ep;
  const text=taken?'Взятие на проходе! Ещё ход, и шанс бы исчез.':
   r.san.endsWith('#')?'Мат! Посмотри, как перекрыты поля отхода.':
   r.grade==='forced'?'Это единственный ход. Найди, почему остальные невозможны.':
   (diff?'Сравни '+r.san+' и '+r.bestSan+'. ':'Ход совпал с выбором движка. ')+selected.tip;
  return '<div class="catReview">'+portrait(selected)+'<span><b>'+esc(selected.name)+'</b> '+esc(text)+'</span></div>'
 }
 return {cats,banner,browser,trainer,choose,choice,prompt,showHint,review}
})();
