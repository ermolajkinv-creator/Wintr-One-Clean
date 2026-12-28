'use strict';
// A visit plays on the normal board. Only the cast and dialogue are story-specific.
// As in the club, every book move is checked against the engine's legal moves.
const Sudo=(()=>{
 const cast=[
  {
   id:'mio',name:'Мио',level:1,note:'Французская защита',
   hello:'Я подвинула тебе стул. Зонт можешь не раскрывать.',
   guide:'Люблю ставить пешки цепочкой. Как книги на полке.',
   persona:'Ты Мио из школьной библиотеки. Говори негромко. Подмечай мелочи, поддразнивай давнего друга за нераскрытый зонт.',
   lines:['e2e4 e7e6 d2d4 d7d5 e4e5 c7c5','d2d4 d7d5 c2c4 e7e6','d2d4 d7d5 c1f4 g8f6 e2e3'],
   took:'Эту я положу рядом с закладкой.',lost:'Раз, два… Ой. Теперь на одну меньше.',
   check:'Шах. Пересчитай свободные поля, я подожду.',
   thoughts:['Твой ход я оставлю на полях. Запишешь сам?', 'Карандаш у тебя под локтем.', 'Как тут тихо. Слышно, как дождь кончился.'],
   win:'Мат. Я обведу твой последний ход карандашом.',loss:'Мат. Хочешь, покажу, где я сама чуть не ошиблась?',draw:'Ничья. Оставлю закладку на этой странице.'
  },
  {
   id:'aki',name:'Аки',level:3,note:'Скандинавская защита',
   hello:'Тук-тук, тууук! Пятничный эфир. Ты меня слышишь?',
   guide:'Люблю размен в центре. Слышишь, как стучит ферзь?',
   persona:'Ты Аки, ведущая школьного радио. С азартом комментируй партию с давним другом. Ваш стук — два коротких и один длинный.',
   lines:['e2e4 d7d5 e4d5 d8d5 b1c3 d5a5','d2d4 f7f5 c2c4 g8f6','e2e4 e7e5 f2f4 e5f4 g1f3'],
   took:'Щёлк! Микрофон аж зашкалило.',lost:'Эй! Вот это точно пойдёт в запись.',
   check:'Шах! Сначала найди, кто бьёт короля.',
   thoughts:['Алло, ты там? Ладно. Думай, я за чаем!', 'Замер весь зал… То есть я и сахарница.', 'Тише, я хочу услышать твой ход.'],
   win:'Мат! Весь эфир тебе. Скажи хоть «привет».',loss:'Ма-ат! Ой, прости. Микрофон забыла выключить.',draw:'Ничья! На бис? Только дай чай допить.'
  },
  {
   id:'rin',name:'Рин',level:5,note:'Длинная диагональ',
   hello:'Подержи камеру за ремешок. Я расставлю фигуры.',
   guide:'Люблю смотреть на доску из угла. Оттуда видно всю диагональ.',
   persona:'Ты Рин, школьный фотограф. Тихо укажи давнему другу на одну маленькую деталь позиции. Спроси, прежде чем фотографировать.',
   lines:['e2e4 g7g6 d2d4 f8g7 b1c3 d7d6','d2d4 g8f6 c2c4 g7g6 b1c3 f8g7','g1f3 d7d5 g2g3 g8f6 f1g2'],
   took:'Вот. Стало видно клетку под фигурой.',lost:'Пустое место тоже попало в кадр.',
   check:'Шах. Видишь, куда теперь падает тень?',
   thoughts:['Видишь царапину на краю? Она и на старом фото есть.', 'Свет переместился на твою половину.', 'На твоей ладони отпечаталась клетка. Смотри.'],
   win:'Мат. Можно сфотографировать тебя с доской?',loss:'Мат. Давай теперь вместе в кадр? Я поставлю таймер.',draw:'Поровну. А на снимке мы оба улыбаемся.'
  },
  {
   id:'yuna',name:'Юна',level:4,note:'Сицилианская защита',
   hello:'Закрою шторы? А то на белых полях совсем не видно белых пешек.',
   guide:'Пока ты занимаешь центр, я подбираюсь к нему сбоку.',
   persona:'Ты Юна, киномеханик вашей старой школы. Играй с давним другом у окна, шути про свет проектора и про титры. У тебя брошь в виде ласточки.',
   lines:['e2e4 c7c5 d2d4 c5d4 g1f3 b8c6','d2d4 g8f6 c2c4 e7e6 b1c3 f8b4','c2c4 e7e5 b1c3 g8f6'],
   took:'Эту посажу в первый ряд.',lost:'Дубль два? Шучу, ход твой по праву.',
   check:'Шах. Посмотри, кто вышел в луч проектора.',
   thoughts:['Тише. В соседнем классе тоже играют. Слышишь часы?', 'Моя ласточка бликует на доске. Сейчас прикрою.', 'Хочешь, потом покажу нашу партию на всю стену?'],
   win:'Мат. Первый раз вижу, чтобы в конце зал встал. Ладно, зал — это я.',loss:'Мат. Давай отмотаем пару ходов? Там у тебя был шанс.',draw:'Ничья. Побудешь со мной, пока идут титры?'
  }
 ];
 for(const girl of cast)girl.lines=girl.lines.map(line=>line.split(' '));
 let active=false,girl=null;
 const memory=new Map();
 function enter(key){
  girl=cast.find(b=>b.id===key)||null;
  active=!!girl||key==='bots';
  if(!active)return false;
  document.body.classList.add('sudoBoard');
  const backButton=document.querySelector('header [data-do="back"]');
  backButton.dataset.do='sudoExit';
  backButton.setAttribute('aria-label','Вернуться в SUDO');
  backButton.append('SUDO');
  if(girl){
   document.body.classList.add('sudoMatch');
   const button=document.querySelector('.tools [data-do="bots"]');
   button.innerHTML=icon('human')+girl.name;
   $('start').innerHTML=icon('plus')+'Новая партия';
  }
  activeEngine='rustfish';
  draft=girl||roster[0];seat=0;
  newGame();
  if(!girl)bots();
  return true
 }
 function result(){
  return status!=='mate'?'draw':humanTurn()?'loss':'win'
 }
 function comment(){
  if(!girl)return;
  const last=notation.at(-1),round=Math.floor(moves.length/2);
  let text='';
  if(finished())text=girl[result()];
  else if(frequency==='quiet')return;
  else if(status==='check')text=girl.check;
  else if(last?.includes('x'))text=girl.took;
  else if(notation.at(-2)?.includes('x'))text=girl.lost;
  else if(round<=1)text=girl.guide;
  else if(round%4===0||frequency==='all')text=girl.thoughts[Math.floor(round/(frequency==='all'?1:4)-1)%girl.thoughts.length];
  if(!text||text===lastAnswer())return;
  talkError='';
  addLine('bot',text,'SUDO');
  if(voiceOn)send('speak',{text});
  showTalk()
 }
 function summary(){
  return (girl?'<p class="hello">'+esc(girl.name+' · '+girl[result()])+'</p>':'')+
   action('sudoExit','Вернуться в SUDO','back')+action('review','Разобрать партию','stats','secondary')
 }
 return {get active(){return active},get girl(){return girl},memory,enter,comment,result,summary}
})();
