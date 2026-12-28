'use strict'
// Only the Android host opens a guest expedition. A regular game has no quest.
window.severJourney=(()=>{
 const host=window.North
 const mode=host&&host.sudoMode&&host.sudoMode()
 if(!['visit','empty','echo'].includes(mode))return null

 const story={
  visit:{
   arrival:'Северный двор. Мой стул доехал раньше меня.',
   title:'Записка из 3-Б',
   text:'«До конечной едет семёрка». У Аки семёрка с перекладиной. Мио исправила «до конечной» на «куда захочешь». Рин приклеила к листку запасной пластырь для колёсика.',
   action:'Дописать «Догоняйте!»',
   end:'Прячу листок под стекло расписания. Теперь у семёрки две конечные. Морской вокзал и кабинет 3-Б.'
  },
  empty:{
   arrival:'На остановке три пустых места. И мой стул.',
   title:'Можно уходить',
   text:'На обороте расписания три галочки. Под ними моим почерком выведено «Длинной дорогой?» В стекле остановки я один. Синий карандаш ещё тёплый.',
   action:'Написать «А то!»',
   end:'Последняя буква съехала на варежку. Двери автобуса закрылись. Я пошёл пешком. На этот раз на снегу остались следы.'
  },
  echo:{
   arrival:'Из поезда я видел эту остановку. На стекле — мой след.',
   title:'0001  /  Ожидание',
   text:'«Ты меня подождёшь?» Под листком торчит шнурок. Нагибаюсь. Опять мой. В стекле мальчишка на корточках старательно повторяет за мной каждый узел.',
   action:'Завязать второй шнурок',
   end:'Считаю до трёх и встаю. В стекле я встаю вместе с собой. На снегу одна пара отпечатков. На обоих кедах крепкие банты.'
  }
 }[mode]

 let chair,letter,found=false
 function makeChair(){
  const root=new T.Group()
  const cube=new T.BoxGeometry(1,1,1)
  const paint=color=>new T.MeshBasicMaterial({color})
  const red=paint(0xce3b34),edge=paint(0x801f25),steel=paint(0x344353),paper=paint(0xffedc9),blue=paint(0x257edd)
  function box(parent,material,x,y,z,w,h,d){
   const part=new T.Mesh(cube,material)
   part.position.set(x,y,z);part.scale.set(w,h,d)
   parent.add(part)
   return part
  }
  for(const x of [-.21,.21]){
   for(const z of [-.21,.21]){
    box(root,steel,x,.288,z,.04,.45,.04)
    const wheel=box(root,steel,x,.05,z,.056,.1,.097)
    if(x>0&&z>0){
     wheel.rotation.y=-.61
     box(root,paper,x,.122,z,.058,.044,.058)
    }
   }
   box(root,steel,x,.74,-.21,.04,.48,.04)
  }
  box(root,edge,0,.50,0,.55,.09,.55)
  box(root,red,0,.537,0,.55,.047,.55)
  box(root,red,0,.931,-.21,.56,.29,.066)
  railLabel(root,'3-Б  /  16:10',0,.932,-.173,0,.51)
  letter=new T.Group()
  root.add(letter)
  box(letter,paper,0,.565,0,.306,.009,.221).rotation.y=.15
  box(letter,blue,0,.58,.04,.231,.019,.019).rotation.y=-.42
  return root
 }
 function arrive(){
  const stop=busStops[0]
  chair={x:stop.x-.92,z:stop.z-3.18,name:'3-Б'}
  const prop=makeChair()
  prop.position.set(chair.x,roadY(chair.x,chair.z),chair.z)
  prop.rotation.y=PI-.25
  scene.add(prop)

  inFlat=inBed=false
  Object.assign(player,{x:stop.x+.15,z:stop.z-7.35,yaw:PI-.25,pitch:-.22})
  walkingFloor=roadY(player.x,player.z)
  Object.assign(lightClock,{hour:16+10/60,mode:-1,minutes:48})
  setSky();updateSkyPanel()
  document.body.classList.add('sudoJourney')
  $('gotoLink').hidden=$('gotoMusic').hidden=$('restart').hidden=true
  $('leaveJourney').hidden=$('leavePause').hidden=false
  for(const button of document.querySelectorAll('.sudoExit'))button.onclick=()=>host.returnToSudo()
  $('noteTitle').textContent=story.title
  $('noteBody').textContent=story.text
  $('answerNote').textContent=story.action
  $('answerNote').onclick=()=>{
   if(found){setPause(false);return}
   found=true
   letter.visible=false
   host.foundInSudo()
   $('noteTime').textContent='16:11'
   $('noteTitle').textContent='Северный двор'
   $('noteBody').textContent=story.end
   $('answerNote').textContent='Остаться в Севере'
  }
  toast(story.arrival,5)
 }
 function nearby(){
  return !found&&chair&&!ride&&!waiting&&!driving&&!passenger&&!activeHouse&&reach(chair)<18?chair:null
 }
 function canRead(){return !!nearby()&&reach(chair)<2}
 return {arrive,nearby,canRead}
})()
