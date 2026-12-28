// В каждой сцене есть имя, текст и пары [кнопка, следующая сцена].
// Попробуй добавить свою кнопку в сцену "tape".
const scenes = {
  start: {
    title: 'Входящий от Аки',
    text: 'Радиорубку закрыли в июне. Сегодня из неё звонят.\n\n— Помнишь, ты просил сказать, что я тебя люблю? Я нашла ту запись. Хочешь услышать, что там было после щелчка?',
    choices: [['Дослушать запись', 'tape'], ['Сразу перейти к «люблю»', 'loop']]
  },
  tape: {
    title: 'За щелчком',
    text: '— Я люблю…\nЩёлкает кнопка. Шуршит бумага.\n— …наши прогулки до станции. Просто гулять. Даже если я больше ничего не скажу, ты придёшь завтра?\n\nНа пульте мигает «Сократить паузу».',
    choices: [['Сказать «Приду» и выключить запись', 'walk'], ['Убрать всё после слова «люблю»', 'loop']]
  },
  loop: {
    title: 'Идеальный дубль',
    text: '— Я люблю тебя.\n— Я люблю тебя.\n— Я люблю тебя.\n\nВ третий раз ты слышишь, как скрипнул твой стул. Ты сидишь на нём сейчас. Аки на том конце просит вернуть ей конец фразы.',
    choices: [['Вернуть вырезанные слова', 'tape'], ['Попросить её повторить ещё раз', 'voice'], ['Посмотреть, кто слушает', 'audience']]
  },
  voice: {
    title: 'Чужой голос',
    text: 'Ты пытаешься сказать «Хватит». Вместо этого из твоего рта звучит «Я люблю тебя».\n\nАки снимает наушники. На пульте ты теперь подписан как «Образец голоса 02».'
  },
  walk: {
    title: 'До станции',
    text: 'Наутро Аки ждёт у перехода. Всю дорогу вы спорите о том, сколько вагонов у первой электрички.\n\nТелефон молчит. Впервые за лето тебе не хочется проверить, идёт ли запись.'
  },
  audience: {
    title: 'Слушателей — один',
    text: 'В списке только твоё имя. На обратной стороне пульта аккуратная надпись рукой Аки.\n\n«Если он опять вырежет мой ответ, оставьте его на линии с самим собой».'
  }
};

const node = id => document.getElementById(id);
const endings = new Set();
let step = 0;

// Рисуем сигнал заново при каждом выборе. Микрофон не нужен.
function wave(level) {
  let d = 'M0 82';
  for (let x = 1; x <= 640; x++) {
    const env = Math.sin(x / 28) ** 2 * Math.sin(x / 204);
    const amp = 49 * env * Math.sin(x * 1.77) + 10 * Math.cos(x * 1.51);
    const y = 82 + amp * level;
    d += ' L' + x + ' ' + y.toFixed(1);
  }
  node('echo').setAttribute('d', node('signal').getAttribute('d') || '');
  node('signal').setAttribute('d', d);
}

function show(id) {
  const scene = scenes[id];
  const end = !scene.choices;
  if (end) endings.add(id);
  if (id === 'start') step = 0;
  node('count').textContent = 'ФИНАЛЫ  ' + endings.size + ' / 3';
  node('state').textContent = end ? '○ ОТБОЙ' : '● В ЭФИРЕ';
  node('clock').textContent = '00:0' + step++ % 10;
  document.documentElement.style.setProperty('--glow',
    ['loop', 'voice', 'audience'].includes(id) ? '#ff8b79' : '#95ffc8');
  wave(end ? 0 : id === 'loop' ? 1.24 : id === 'tape' ? 0.6 : 1);
  node('title').textContent = scene.title;
  node('story').textContent = scene.text;
  const actions = node('actions');
  actions.textContent = '';
  for (const [label, next] of scene.choices || [['Ещё один звонок', 'start']]) {
    const button = document.createElement('button');
    button.textContent = label;
    button.onclick = () => show(next);
    actions.appendChild(button);
  }
  console.log('Сцена', id, 'Финалы', endings.size);
  window.scrollTo(0, 0);
}
show('start');
