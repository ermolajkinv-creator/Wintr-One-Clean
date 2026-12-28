// node tests/sever_visit.cjs — exercise the WebView/Android handoff without a GPU.
const assert = require('node:assert/strict')
const fs = require('node:fs')
const path = require('node:path')
const vm = require('node:vm')
const assets = path.join(__dirname, '../app/src/main/assets')
const html = fs.readFileSync(path.join(assets, 'Sever.html'), 'utf8')
const visit = fs.readFileSync(path.join(assets, 'sever/visit.js'), 'utf8')
const options = html.slice(html.indexOf('function saveOption('),html.indexOf('function readPlaces('))
class Entity {
  constructor() {
    this.position = this.scale = {set() {}}
    this.rotation = {}
  }
  add() {}
}
for (const mode of [null, '', 'unexpected', 'empty', 'echo', 'visit']) {
  const events = []
  const fields = {}
  const player = {}
  const context = {
    T: {Group:Entity, BoxGeometry:Entity, MeshBasicMaterial:Entity, Mesh:Entity},
    scene:new Entity(),PI:Math.PI, player,lightClock:{},inBed:true,inFlat:true,walkingFloor:7,
    activeHouse:null,waiting:null,passenger:null,driving:false,ride:null,
    reach:c=>Math.hypot(player.x-c.x,player.z-c.z),
    $:id=>fields[id]||(fields[id]={}),
    document:{body:{classList:{add(){}}},querySelectorAll:()=>[fields.leaveJourney]},
    busStops:[{x:354.67,z:-280}],roadY:()=>0,railLabel(){},setSky(){},updateSkyPanel(){},toast(){},
    setPause:paused=>events.push(paused),
    localStorage:{setItem:key=>events.push(key)},
    North:mode===null?undefined:{
      sudoMode:()=>mode,foundInSudo:()=>events.push('found'),returnToSudo:()=>events.push('return')
    }
  }
  context.window=context
  vm.runInNewContext(visit+'\n'+options+'\nsaveOption("write")',context)
  const journey=context.severJourney
  if(!['visit','empty','echo'].includes(mode)) {
    assert.equal(journey,null)
    assert.deepEqual(events,['write'])
    continue
  }
  journey.arrive()
  assert.equal(journey.canRead(),false)
  assert.equal(fields.gotoLink.hidden,true)
  const chair=journey.nearby()
  Object.assign(player,{x:chair.x+1,z:chair.z})
  assert.equal(journey.canRead(),true)
  context.ride={}
  assert.equal(journey.canRead(),false)
  context.ride=null
  assert.deepEqual(events,[])
  assert.equal(fields.noteTitle.textContent,{visit:'Записка из 3-Б',empty:'Можно уходить',echo:'0001  /  Ожидание'}[mode])
  fields.answerNote.onclick()
  assert.equal(journey.nearby(),null)
  fields.answerNote.onclick()
  fields.leaveJourney.onclick()
  assert.deepEqual(events,['found',false,'return'])
}
console.log('PASS Sever ordinary, guest arrival, action, result and storage isolation')
