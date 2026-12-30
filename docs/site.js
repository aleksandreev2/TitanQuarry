const $ = id => document.getElementById(id)
// Enable each page once moderators approve it and the signed-out link works.
// https://modrinth.com/mod/titanquarry
const platformUrls = {
  Modrinth: '',
  CurseForge: 'https://www.curseforge.com/minecraft/mc-mods/titanquarry'
}
const languages = {
  en: {
    pending:'under review', language:'Language',
    trailer:'Trailer', playTrailer:'Play trailer',
    recording:'Open video (MP4)', backup:'Backup on GitHub',
    banner:'The mechanic raises a mug beside a working quarry',
    recipes:'Recipes', guide:'Field guide', download:'Download mod', how:'How to install',
    lead:'Place one core and watch a quarry unfold. Add a Side Drill to carve a tunnel while the main drill digs down.',
    deploy:'Deployment', side:'Side Drill', industry:'Machinery', tunnel:'Tunnel', drill:'Drill', mechanic:'Mechanic',
    workshop:'Crafting workshop', all:'All 18 recipes', machines:'Quarries', gear:'Equipment', upgrades:'Upgrades', storage:'Storage',
    hint:'Choose an ingredient to highlight its slots.', slots:'storage slots',
    setup:'Back up your world before testing this beta. Install Forge for Minecraft Java 1.20.1, close the game and put the JAR in the mods folder. Remove any older build. Use the same version on the server and all clients.',
    first:'Press L for the field guide. Try the Mini Titan on open ground away from buildings. The frame clears terrain as it unfolds, before you start the drill. Two pieces of coal cover the first 5 × 5 layer.',
    license:'Non-commercial license', disclaimer:'Unofficial Minecraft mod. Neither approved by nor affiliated with Mojang or Microsoft.', issues:'Report an issue'
  },
  ru: {
    pending:'на проверке', language:'Язык',
    trailer:'Трейлер', playTrailer:'Смотреть трейлер',
    recording:'Открыть видео (MP4)', backup:'Копия на GitHub',
    banner:'Механик поднимает кружку рядом с работающим карьером',
    recipes:'Рецепты', guide:'Справочник', download:'Скачать мод', how:'Как установить',
    lead:'Поставь ядро и смотри, как разворачивается карьер. Установи боковой бур, чтобы он прокладывал тоннель, пока основной углубляет шахту.',
    deploy:'Развёртывание', side:'Боковой бур', industry:'Механизмы', tunnel:'Тоннель', drill:'Бур', mechanic:'Механик',
    workshop:'Мастерская', all:'Все 18 рецептов', machines:'Карьеры', gear:'Снаряжение', upgrades:'Улучшения', storage:'Хранилище',
    hint:'Выбери ингредиент, чтобы подсветить его ячейки.', slots:'ячеек добычи',
    setup:'Перед проверкой этой предварительной версии сохрани копию мира. Установи Forge для Minecraft Java 1.20.1, закрой игру и положи JAR в папку mods. Удали старую версию мода. На сервере и всех клиентах нужна одна версия.',
    first:'Нажми L для доступа к справочнику. Поставь Мини-Титан подальше от построек. Рама расчищает путь во время раскрытия, ещё до запуска бура. Двух кусков угля хватит на первый слой 5 × 5.',
    license:'Некоммерческая лицензия', disclaimer:'Неофициальный мод для Minecraft. Проект не связан с Mojang или Microsoft и не одобрен ими.', issues:'Сообщить об ошибке'
  },
  es: {
    pending:'en revisión', language:'Idioma',
    trailer:'Tráiler', playTrailer:'Ver tráiler',
    recording:'Ver el vídeo (MP4)', backup:'Copia en GitHub',
    banner:'El mecánico levanta una jarra junto a una cantera en funcionamiento',
    recipes:'Recetas', guide:'Manual', download:'Descargar el mod', how:'Instalación',
    lead:'Coloca un núcleo y observa cómo se despliega la cantera. Añade un taladro lateral para abrir un túnel mientras el principal excava el pozo.',
    deploy:'Despliegue', side:'Taladro lateral', industry:'Maquinaria', tunnel:'Túnel', drill:'Taladro', mechanic:'Mecánico',
    workshop:'Taller de fabricación', all:'Las 18 recetas', machines:'Canteras', gear:'Equipo', upgrades:'Mejoras', storage:'Almacén',
    hint:'Elige un ingrediente para resaltar sus casillas.', slots:'casillas de almacén',
    setup:'Guarda una copia de tu mundo antes de probar esta versión preliminar. Instala Forge para Minecraft Java 1.20.1, cierra el juego y coloca el JAR en la carpeta mods. Retira la versión anterior. Usa la misma versión en el servidor y en todos los clientes.',
    first:'Pulsa L para abrir el manual. Coloca el Minititán lejos de edificios. El armazón despeja el terreno al desplegarse, antes de arrancar el taladro. Dos unidades de carbón bastan para la primera capa de 5 × 5.',
    license:'Licencia de uso no comercial', disclaimer:'Mod no oficial de Minecraft, sin afiliación ni aprobación de Mojang o Microsoft.', issues:'Informar de un error'
  },
  hy: {
    pending:'ստուգման փուլում', language:'Լեզու',
    trailer:'Թրեյլեր', playTrailer:'Դիտել թրեյլերը',
    recording:'Դիտել տեսանյութը (MP4)', backup:'Պատճենը GitHub-ում',
    banner:'Մեխանիկը բարձրացնում է գավաթը աշխատող քարհանքի կողքին',
    recipes:'Բաղադրատոմսեր', guide:'Ուղեցույց', download:'Ներբեռնել մոդը', how:'Ինչպես տեղադրել',
    lead:'Տեղադրիր միջուկը և տես, թե ինչպես է բացվում քարհանքը։ Տեղադրիր կողային հորատիչը, որ այն թունել փորի, մինչ հիմնական հորատիչը խորացնում է հորանը։',
    deploy:'Բացում', side:'Կողային հորատիչ', industry:'Մեխանիզմներ', tunnel:'Թունել', drill:'Հորատիչ', mechanic:'Մեխանիկ',
    workshop:'Արհեստանոց', all:'Բոլոր 18 բաղադրատոմսերը', machines:'Քարհանքեր', gear:'Սարքավորումներ', upgrades:'Բարելավումներ', storage:'Պահեստ',
    hint:'Ընտրիր բաղադրիչը՝ դրա վանդակները տեսնելու համար։', slots:'պահեստի վանդակ',
    setup:'Այս նախնական տարբերակը փորձելուց առաջ պահուստավորիր աշխարհդ։ Տեղադրիր Forge-ը Minecraft Java 1.20.1-ի համար, փակիր խաղը և JAR ֆայլը դիր mods պանակում։ Հեռացրու հին տարբերակը։ Սերվերում և բոլոր խաղացողների մոտ տարբերակը պետք է նույնը լինի։',
    first:'Սեղմիր L՝ ուղեցույցը բացելու համար։ Մինի Տիտանը տեղադրիր շենքերից հեռու։ Բացվելիս շրջանակը մաքրում է տարածքը դեռ նախքան հորատիչի գործարկումը։ Երկու կտոր ածուխը բավական է առաջին 5 × 5 շերտի համար։',
    license:'Ոչ առևտրային լիցենզիա', disclaimer:'Minecraft-ի ոչ պաշտոնական մոդ է։ Կապ չունի Mojang-ի կամ Microsoft-ի հետ և չի հաստատվել նրանց կողմից։', issues:'Հաղորդել սխալի մասին'
  }
}
const groups = {
  machines:['mini_quarry','quarry','super_quarry','colossus'],
  gear:['tablet','hammer','beer'],
  upgrades:['side_drill','pump','turbine','economizer','armor','separator','fortune','silk'],
  storage:['chest_2','chest_3','chest_5']
}
const tiers = {mini_quarry:[5,9],quarry:[15,27],super_quarry:[21,54],colossus:[33,108]}
const route = new URL(location.href)
let lang = route.searchParams.get('lang')
if (!Object.hasOwn(languages,lang)) lang = 'en'
let id = route.searchParams.get('item')
if (!Object.hasOwn(grids,id)) id = 'mini_quarry'
let group = Object.keys(groups).find(key => groups[key].includes(id))
const video = $('video'), still = $('still')
const trailer = $('shots').querySelector('[data-label="trailer"]')
const startTrailer = $('play-trailer')
const poster = video.getAttribute('poster')
const reduced = matchMedia('(prefers-reduced-motion: reduce)')
const play = () => video.play().catch(() => { video.controls = true })
startTrailer.hidden = false
startTrailer.onclick = play
video.addEventListener('play', () => { startTrailer.hidden = true })
reduced.addEventListener('change',e => { if (e.matches) video.pause() })
function describeMedia(){
  const active = $('shots').querySelector('[aria-pressed="true"]')
  const links = document.querySelector('.recording')
  links.hidden = video.hidden
  if (!video.hidden) {
    const [watch, backup] = links.querySelectorAll('a')
    watch.href = 'media/'+active.dataset.media
    backup.href = 'https://raw.githubusercontent.com/aleksandreev2/TitanQuarry/main/docs/media/'+active.dataset.media
  }
  video.setAttribute('aria-label',active.textContent)
  still.alt = active.textContent
  if(!still.hidden){
    const file = active.dataset.label==='mechanic' && lang!=='en'
      ? 'mechanic-'+lang+'.png' : active.dataset.media
    still.src = 'media/'+file
  }
}
function selectMedia(b, autoplay){
  for(const node of $('shots').children) node.setAttribute('aria-pressed',node===b)
  const file = b.dataset.media
  video.pause()
  startTrailer.hidden = b !== trailer
  video.hidden = !file.endsWith('.mp4')
  still.hidden = !video.hidden
  if(!video.hidden){
    video.loop = b !== trailer
    video.muted = b !== trailer
    if(b === trailer) video.setAttribute('poster', poster)
    else video.removeAttribute('poster')
    video.src = 'media/'+file
    if(autoplay) play()
  }
  describeMedia()
}
for(const b of $('shots').children) b.onclick = () => selectMedia(b, true)
window.addEventListener('hashchange', () => {
  if(location.hash === '#trailer') selectMedia(trailer, false)
})
function updateRoute(){
  const url = new URL(location.href)
  url.searchParams.set('lang',lang)
  url.searchParams.set('item',id)
  history.replaceState(null,'',url)
}
function mark(material){
  $('grid').querySelectorAll('span').forEach(el => el.remove())
  for(const b of $('materials').children) b.setAttribute('aria-pressed',b.dataset.item===material)
  // Native Workshop grid in GUI units, identical at every pixel scale.
  grids[id].forEach((ingredient,i)=>{
    if(ingredient!==material) return
    const el=document.createElement('span')
    el.style.left=100*(6+30*(i%3))/163+'%'
    el.style.top=100*(6+30*Math.floor(i/3))/101+'%'
    el.style.width=100*30/163+'%'
    el.style.height=100*30/101+'%'
    $('grid').append(el)
  })
}
function recipe(){
  const {names,info}=catalog[lang]
  for(const b of $('items').children) b.setAttribute('aria-pressed',b.dataset.item===id)
  $('item').textContent=names[id]
  $('recipe').src='recipes/'+id+'.png'
  $('recipe').alt=names[id]+'. '+grids[id].map(k=>names[k]||'—').join(', ')
  const tier=tiers[id]
  $('stats').textContent=tier ? tier[0]+' × '+tier[0]+' · '+tier[1]+' '+languages[lang].slots : info[id]
  const materials=grids[id].filter(k=>k!=='_')
  $('materials').replaceChildren()
  for(const k of new Set(materials)){
    const b=document.createElement('button')
    b.dataset.item=k
    const n=document.createElement('b')
    n.textContent=materials.filter(v=>v===k).length+'×'
    b.append(n,names[k])
    b.onclick=()=>mark(b.getAttribute('aria-pressed')==='true' ? null : k)
    $('materials').append(b)
  }
  mark(null)
}
function groupItems(){
  for(const b of document.querySelectorAll('[data-group]')) b.setAttribute('aria-pressed',group===b.dataset.group)
  $('items').replaceChildren()
  for(const k of groups[group]){
    const b=document.createElement('button')
    b.textContent=catalog[lang].names[k]
    b.dataset.item=k
    b.onclick=()=>{id=k;recipe();updateRoute()}
    $('items').append(b)
  }
  recipe()
}
for(const b of document.querySelectorAll('[data-group]')) b.onclick=()=>{
  group=b.dataset.group
  id=groups[group][0]
  groupItems()
  updateRoute()
}
function showPlatforms(){
  const platforms = $('platforms'), pending = []
  platforms.replaceChildren()
  for(const [name,url] of Object.entries(platformUrls)){
    const domain = name==='Modrinth' ? 'modrinth.com' : 'curseforge.com'
    const target = document.createElement('a')
    target.href = url
    if(!url || target.protocol!=='https:' || ![domain,'www.'+domain].includes(target.hostname) || target.pathname==='/'){
      pending.push(name)
      continue
    }
    target.textContent = name
    platforms.append(target)
  }
  if(pending.length){
    const note = document.createElement('span')
    note.textContent = pending.join(' · ')+' — '+languages[lang].pending
    platforms.append(note)
  }
}
function translate(){
  document.documentElement.lang=lang
  $('lang').value=lang
  $('lang').setAttribute('aria-label',languages[lang].language)
  const nativeNames = {en:'English',ru:'Русский',es:'Español',hy:'Հայերեն'}
  for(const option of $('lang').options) option.label = lang==='en' ? option.textContent : nativeNames[option.value]
  $('banner').alt=languages[lang].banner
  showPlatforms()
  for(const node of document.querySelectorAll('[data-label]')) node.textContent=languages[lang][node.dataset.label]
  $('guide').href='https://github.com/aleksandreev2/TitanQuarry/blob/main/docs/'+(lang==='en'?'GUIDE':lang)+'.md'
  describeMedia()
  groupItems()
}
$('lang').onchange=e=>{lang=e.target.value;translate();updateRoute()}
translate()
