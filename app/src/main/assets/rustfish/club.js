'use strict';
// Exact opening lines, in UCI notation. A line ends as soon as the opponent deviates.
// All other decisions and all hints are made by the selected chess engine.
const Club=(()=>{
 const rivals=[
  ['ice','Пломбир',1,'На проходе','Я шагну на два поля. Сумеешь меня поймать?','Белыми сыграй e4 и e5, затем возьми на d6. Чёрными сыграй d5 и d4, затем возьми на e3.','Пингвин, тренирует взятие на проходе. Объясняй как приятелю.',
   'a2a3 d7d5 a3a4 d5d4 e2e4','e2e4 a7a6 e4e5 d7d5','d2d4 d7d5','Вот это скольжение!','Только плавники мелькнули!'],
  ['frog','Квак',1,'Прыжки коней','Мои кони выросли на болоте. Прыгают с детства!','Любит выводить обоих коней в самом начале.','Весёлый лягушонок. Подсказывай, какие поля держат кони.',
   'b1c3 e7e5 g1f3 b8c6 d2d4','e2e4 b8c6 g1f3 g8f6','d2d4 g8f6 c2c4 b8c6','Прыг! И клетка свободна.','Ква! Вот это поворот.'],
  ['bandit','Шустрик',2,'Охота за пешкой','Я не ворую пешки. Я их коллекционирую.','Вызывает на размен в центре. Попробуй напасть на его ферзя.','Озорной енот-коллекционер. Замечай, когда ради пешки потерян темп.',
   'e2e4 e7e5 g1f3 b8c6 f1c4','e2e4 d7d5 e4d5 d8d5 b1c3 d5a5','d2d4 d7d5 c2c4 d5c4','Плюс к коллекции!','Так, где моя фигура?'],
  ['bee','Искра',3,'Королевский гамбит','Пешку в обмен на атаку. По рукам?','Белыми предлагает королевский гамбит. Чёрными сразу бьёт по центру.','Пчела с азартом играет гамбиты. Рассказывай о цене инициативы.',
   'e2e4 e7e5 f2f4 e5f4 g1f3','e2e4 e7e5 g1f3 d7d5','d2d4 f7f5 c2c4 g8f6','Ужалила!','Ой, ты тоже кусаешься.'],
  ['panda','Корица',3,'Лондонская система','Сначала ставлю домик. Потом выглядываю из него слоном.','Строит крепкий пешечный центр и бережёт короля.','Красная панда, спокойный наставник. Объясняй смысл пешечной цепи.',
   'd2d4 d7d5 c1f4 g8f6 e2e3 e7e6 g1f3','e2e4 e7e6 d2d4 d7d5','d2d4 d7d5 c2c4 e7e6','Заберу и укреплюсь.','Пора перестроить домик.'],
  ['hare','Спринт',4,'Быстрое развитие','Сколько фигур ты успеешь вывести до моей рокировки?','В итальянской партии стремится быстро спрятать короля.','Заяц-спринтер. Считай темпы и отмечай развитие лёгких фигур.',
   'e2e4 e7e5 g1f3 b8c6 f1c4 f8c5 e1g1','e2e4 e7e5 g1f3 b8c6 f1c4 g8f6','d2d4 g8f6 c2c4 e7e6','Успел на финише!','Ты меня опередил.'],
  ['shark','Риф',5,'Сицилианская защита','Заходи в центр. Я подплыву сбоку.','Против e4 отвечает c5, затем борется за полуоткрытую линию.','Акула-контратакующий. Объясняй, что даёт вскрытие линий.',
   'c2c4 e7e5 b1c3 g8f6 g2g3','e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6','d2d4 g8f6 c2c4 c7c5','Попался на крючок!','Зуб за зуб.'],
  ['ink','Инки',5,'Длинная диагональ','У меня восемь щупалец. А диагоналей всё равно мало.','Выводит слона на большую диагональ с фланга.','Осьминог-стратег. Обсуждай диагонали и радиус действия слонов.',
   'g1f3 d7d5 g2g3 g8f6 f1g2','e2e4 g7g6 d2d4 f8g7','d2d4 g7g6 c2c4 f8g7','Дотянулся!','Одно щупальце занято пересчётом.'],
  ['lynx','Тайга',6,'Каро-Канн','Люблю тишину. Особенно перед контрударом.','Против e4 готовит d5 с помощью пешки c6.','Рысь. Говори спокойно о слабых полях и защите пешек.',
   'd2d4 g8f6 c2c4 e7e6 b1c3','e2e4 c7c6 d2d4 d7d5 e4e5 c8f5','d2d4 d7d5 c2c4 c7c6','Я ждала этого момента.','Хорошая охота.'],
  ['chip','Байт',7,'Каталонское начало','Считаю варианты. Печенье тоже считаю.','Давит на центр пешкой c4 и слоном с g2.','Добродушный робот. Сравнивай планы кратко и без выдуманных чисел.',
   'd2d4 g8f6 c2c4 e7e6 g2g3 d7d5 f1g2','e2e4 e7e5 g1f3 g8f6','d2d4 g8f6 c2c4 e7e6 b1c3 f8b4','Обновляю баланс.','Записал в журнал ошибок.'],
  ['ember','Уголёк',7,'Дракон','Мой слон на g7 дышит огнём через всю доску.','Играет вариант дракона против открытой сицилианки.','Маленький дракон, любит острые атаки и рокировки в разные стороны.',
   'e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4','e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3 g7g6 c1e3 f8g7','d2d4 g8f6 c2c4 g7g6 b1c3 f8g7','Одна искра — и готово.','Кажется, обжёгся.'],
  ['raven','Нокс',8,'Испанская партия','Ты видишь моего слона. А что он защищает?','Давит на коня c6. Чёрными выбирает берлинскую защиту.','Ворон, мастер позиционной игры. Объясняй скрытые угрозы и планы в эндшпиле.',
   'e2e4 e7e5 g1f3 b8c6 f1b5 a7a6 b5a4 g8f6 e1g1','e2e4 e7e5 g1f3 b8c6 f1b5 g8f6','d2d4 g8f6 c2c4 e7e6 g1f3 d7d5','Линия открылась.','Красиво. Пересчитаем.']
 ].map(([id,name,level,note,hello,guide,persona,white,king,queen,took,lost])=>
  ({id,name,level,note,hello,guide,persona,lines:[white,king,queen].map(s=>s.split(' ')),took,lost}));
 const theme=b=>Number.isInteger(b.cat)?b:rivals.find(o=>o.id===b.id||o.id===b.opening);
 const stats=get('clubScores',{});
 const score=b=>stats[b.id]||{w:0,d:0,l:0,best:0};
 let game=null;
 function start(eligible){
  game=side===2||!eligible?null:{id:player.id,side,line:'',stars:3};
  save();
  const b=theme(player);
  if(eligible&&side!==2&&b&&frequency!=='quiet')addLine('bot',b.hello,'Приветствие')
 }
 function save(){
  if(game)game.line=moves.join(' ');
  store('clubGame',game)
 }
 function restore(){
  const v=get('clubGame',null);
  game=v&&v.id===player.id&&v.side===side&&v.line===moves.join(' ')?v:null
 }
 function assist(limit){
  if(limit===2&&game?.over){game=null;save();return}
  if(game&&!game.over&&game.stars>limit){game.stars=limit;save()}
 }
 function complete(){
  if(!game||game.over||game.id!==player.id||side===2)return;
  const s={...score(player)},key=status!=='mate'?'d':humanTurn()?'l':'w';
  s[key]++;
  if(key==='w')s.best=Math.max(s.best,game.stars);
  game.over=true;game.earned=key==='w'?game.stars:0;
  stats[player.id]=s;store('clubScores',stats);save()
 }
 function opening(bot,line,allowed){
  const rival=theme(bot);
  if(!rival)return '';
  for(const book of rival.lines){
   if(line.length<book.length&&line.every((m,i)=>m===book[i])&&allowed.includes(book[line.length]))
    return book[line.length]
  }
  return ''
 }
 function reply(){
  const b=theme(player);
  if(!b)return '';
  if(finished())return status!=='mate'?'Поровну. Ещё партию?':humanTurn()?'На этот раз мат. Сыграем ещё?':'Твой мат! Беру на заметку.';
  if(status==='check')return 'Шах! Чем прикроешь короля?';
  if(notation.at(-1)?.includes('x'))return b.took;
  if(notation.at(-2)?.includes('x'))return b.lost;
  if(notation.at(-1)?.startsWith('O-O'))return 'Король в укрытии. Ладья в игре!';
  if((b.id==='ice'||b.opening==='ice')&&moves.length<=2){
   if(side===1&&moves[0]==='a2a3')return 'Сыграй d5. Если я двину пешку на a4, продолжай d4.';
   if(side===0&&moves.join(' ')==='e2e4 a7a6')return 'Сыграй e5 и следи за моей пешкой на d7.';
  }
  return moves.length<=2&&b.id!=='ice'?b.guide:'Твой ход. Что изменилось на доске?'
 }
 function stars(n){
  return '<span class="crowns" aria-label="Звёзд за победу: '+n+' из 3">'+[1,2,3].map(i=>'<svg class="'+(n>=i?'won':'')+'" viewBox="0 0 24 24"><path d="M12 2l3 6.3 7 1-5 5 1.2 7-6.2-3.4-6.2 3.4 1.2-7-5-5 7-1z"/></svg>').join('')+'</span>'
 }
 function tile(b){
  const s=score(b);
  return '<button data-do="pick:'+b.id+'" class="rival'+(side!==2&&b.id===player.id?' current':'')+'">'+
   portrait(b)+'<b>'+esc(b.name)+'</b><small>Ур. '+b.level+'</small>'+stars(s.best)+'</button>'
 }
 const groups=['Первые партии','Любители','Клубные игроки','Мастера'];
 function lobby(){
  const remaining=rivals.filter(b=>!score(b).w);
  const completed=rivals.length-remaining.length;
  const own=b=>row('pick:'+b.id,b.name,'Ур. '+b.level+' · '+b.note,portrait(b),player.id===b.id&&side!==2);
  sheet('Выбери соперника','<div class="clubActions">'+action('create','Создать бота','plus')+action('pick:duo','Вдвоём','human','secondary')+'</div>'+
   action('three','Шахматы 3.0 · 10×8','star','secondary wideThree')+
   Kotiki.banner()+
   (custom.length?'<h3>Мои боты</h3><div class="list">'+custom.map(own).join('')+'</div>':'')+
   '<div class="clubIntro"><div class="grow"><b>Клуб Rustfish</b><small>Побеждено '+completed+' из '+rivals.length+'</small></div>'+
   action('surprise','Случайный','dice','secondary')+'</div>'+
   '<div class="track"><div style="width:'+100*completed/rivals.length+'%"></div></div>'+
   groups.map((g,i)=>'<h3>'+g+'</h3><div class="rivalGrid">'+rivals.slice(i*3,i*3+3).map(tile).join('')+'</div>').join('')+
   '<h3>Команда Rustfish</h3><div class="rivalGrid">'+roster.map(tile).join('')+'</div>')
 }
 function surprise(){
  const pool=rivals.filter(b=>!score(b).w),set=pool.length?pool:rivals;
  selectBot(set[Math.floor(Math.random()*set.length)].id)
 }
 function profile(b){
  const rival=theme(b),s=score(b);
  return '<div class="clubProfile">'+portrait(b)+'<div class="grow"><strong>Уровень '+b.level+' из 8</strong><small>'+esc(b.note)+'</small>'+stars(s.best)+'</div></div>'+
   (rival?'<p class="hello">'+esc(rival.hello)+'</p><p>'+esc(rival.guide)+'</p>':'')+
   '<div class="clubRecord">'+[[s.w,'Победы'],[s.d,'Ничьи'],[s.l,'Поражения']].map(([n,k])=>'<span><b>'+n+'</b>'+k+'</span>').join('')+'</div>'+
   '<details class="rules"><summary>Как получить три звезды?</summary><p>Победа без помощи — 3. С отменой хода — 2. С советом движка или разбором по ходу игры — 1. В зачёт идут новые партии с одним соперником. Хранится лучший результат.</p></details>'
 }
 function summary(){
  if(side===2)return '';
  return (game?.earned?'<div class="award">'+stars(game.earned)+'<b>Победа над соперником · '+esc(player.name)+'</b></div>':'')+action('rematch','Реванш','undo')
 }
 function options(bot){
  return '<label for="opening">Любимый дебют</label><select id="opening"><option value="">Выбирает движок</option>'+
   rivals.map(b=>'<option value="'+b.id+'" '+(b.id===bot.opening?'selected':'')+'>'+b.note+' · '+b.name+'</option>').join('')+'</select>'
 }
 return {rivals,theme,start,save,restore,assist,complete,opening,reply,tile,lobby,surprise,profile,summary,options};
})();
