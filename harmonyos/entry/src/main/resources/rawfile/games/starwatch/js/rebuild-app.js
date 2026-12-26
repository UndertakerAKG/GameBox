(function(){'use strict';const C=window.CastleCfg,X=window.CastleExpansion,Game=window.CastleEngine.Game,$=id=>document.getElementById(id);const canvas=$('canvas'),renderer=new FantasyRenderer(canvas);const store='astral_bastion_progress_v2';let progress={stars:{}};try{progress=JSON.parse(localStorage.getItem(store))||progress}catch(e){}if(!progress.stars)progress.stars={};let game=null,levelIndex=0,currentMode='',selectedChapter=Math.min(9,Math.floor(Math.max(0,C.LEVELS.findIndex((l,i)=>!progress.stars[l.id]&&(i===0||progress.stars[C.LEVELS[i-1].id])))/10)),paused=false,build='',skill='',aim=null,last=0,ended=false,toastTimer=0,detailSignature='',uiTimer=0,tutorialActive=false,tutorialStep=0,pendingStart=null,tutorialFinishPending=false;const towerNames={arrow:'翡翠箭塔',cannon:'烈焰炮塔',mage:'秘法之塔',frost:'寒霜之塔'},towerTags={arrow:'迅捷 · 对空',cannon:'爆破 · 对地',mage:'魔法 · 破甲',frost:'冰霜 · 减速'};
// 使用同一个播放器，保留手机浏览器在玩家点击开局时授予的播放权限。
const songs=[
 ['grass','翡翠晨光'],['desert','沙海旧梦'],['snow','霜原回响'],['lava','赤焰行军'],
 ['mist','幽庭钟摆'],['coral','珊瑚轻舟'],['gear','发条巡夜'],['sky','云上圣堂'],
 ['maple','枫下对决'],['stars','星河引力'],['siege','破城战鼓'],['eclipse','永夜龙吟']
];
const playlists=[
 [0,5,8,7],[1,6,8,3],[2,7,4,9],[3,6,1,9],[4,8,2,6],
 [5,0,7,1],[6,1,4,3],[7,2,9,0],[8,4,0,1],[9,7,3,2]
];
const music=new Audio();
music.preload='none';
let musicOn=true,musicVolume=.35,playingIndex=-1,requested=-1,locked=false,bossTrack=-1,queue=[],cursor=0;
let fade=1,animation=0,playToken=0,blocked=false,returnPaused=false;
try{
 const settings=JSON.parse(localStorage.getItem('astral_music_settings')||sessionStorage.getItem('astral_music_settings')||'{}');
 if(typeof settings.on==='boolean')musicOn=settings.on;
 if(Number.isFinite(settings.volume))musicVolume=Math.min(1,Math.max(0,settings.volume));
}catch{}
function applyVolume(){
 music.volume=musicVolume*fade;
 music.muted=!musicOn||musicVolume===0;
}
function drawMusic(){
 const title=requested<0?'战场音乐':songs[requested][1];
 $('musicLabel').textContent='♪ '+title;
 $('musicTitle').textContent=title;
 $('playMode').textContent=blocked?'点选曲目继续播放':locked?'单曲循环':bossTrack>=0?'首领战':'章节轮播';
 $('follow').setAttribute('aria-pressed',String(!locked));
 $('musicToggle').textContent=$('sound').textContent=musicOn?'♫':'静';
 $('musicToggle').setAttribute('aria-label',musicOn?'关闭音乐':'开启音乐');
 $('sound').setAttribute('aria-label','战场音乐 · '+title);
 $('muteSong').textContent=musicOn?'静音':'开启';
 $('musicVolume').value=$('battleVolume').value=Math.round(musicVolume*100);
 $('volumeText').textContent=Math.round(musicVolume*100)+'%';
 [...$('songList').children].forEach((b,i)=>b.setAttribute('aria-pressed',String(i===requested)));
}
function saveMusic(){
 applyVolume();drawMusic();
 const value=JSON.stringify({on:musicOn,volume:musicVolume});
 try{localStorage.setItem('astral_music_settings',value)}catch{}
 try{sessionStorage.setItem('astral_music_settings',value)}catch{}
}
function ramp(target,ms,done){
 cancelAnimationFrame(animation);
 const start=performance.now(),from=fade;
 function step(now){
   const pct=Math.max(0,Math.min(1,(now-start)/ms));
   fade=from+(target-from)*pct;applyVolume();
   if(pct<1)animation=requestAnimationFrame(step);
   else if(done)done();
 }
 animation=requestAnimationFrame(step);
}
function switchTo(index,restart=false){
 requested=index;blocked=false;drawMusic();
 const token=++playToken;
 cancelAnimationFrame(animation);
 if(!musicOn){music.pause();return}
 if(!restart&&playingIndex===index&&!music.paused&&!music.ended){ramp(1,200);return}
 function begin(){
   if(token!==playToken||requested<0)return;
   const track=songs[index][0];
   if(playingIndex!==index||music.error){music.src='assets/bgm-'+track+'.mp3';playingIndex=index}
   else if(restart||music.ended)music.currentTime=0;
   fade=0;applyVolume();
   music.play().then(()=>{if(token===playToken)ramp(1,430)}).catch(()=>{
    if(token===playToken){blocked=true;drawMusic();showNotice('点击音乐按钮，选择曲目继续播放')}
   });
 }
 if(!music.paused&&!music.ended&&fade>0)ramp(0,280,begin);else begin();
}
function autoTrack(){return bossTrack>=0?bossTrack:queue[cursor]}
music.onended=()=>{
 if(!game||!musicOn||requested<0||playingIndex!==requested)return;
 if(!locked&&bossTrack<0)cursor=(cursor+1)%queue.length;
 switchTo(locked?requested:autoTrack(),true);
};
function playMusic(level){
 locked=false;bossTrack=-1;cursor=0;
 const special={arcane:[7,9,4,2],rush:[6,8,1,3],endless:[9,3,6,0,2,8,5,4,7,1]};
 const pool=special[level.mode]||playlists[level.chapter];
 queue=pool.slice();
 if(level.n>0&&level.id!=='tutorial'){
  const slot=(level.n-1)%10;
  const side=pool.slice(1),offset=Math.floor(slot/2)%side.length;
  queue=[pool[0],...side.slice(offset),...side.slice(0,offset)];
  if(slot%2)[queue[0],queue[1]]=[queue[1],queue[0]];
 }
 switchTo(autoTrack(),true);
}
function soundtrackWave(g){
 const wave=g.level.waves[g.waveIndex]||[];
 const danger=wave.some(group=>C.ENEMIES[group.t].boss||group.power>=4);
 const next=danger?(g.level.n>=81||(g.level.mode==='endless'&&(g.waveIndex+1)%10===0)?11:10):-1;
 if(bossTrack===next)return;
 bossTrack=next;
 if(!locked)switchTo(autoTrack());
}
function stopMusic(){
 ++playToken;cancelAnimationFrame(animation);music.pause();
 playingIndex=requested=bossTrack=-1;locked=false;blocked=false;fade=1;
 $('musicPanel').classList.add('hidden');drawMusic();
}
function toggleMusic(){
 musicOn=!musicOn;
 if(musicOn&&musicVolume===0)musicVolume=.35;
 saveMusic();
 if(requested>=0)switchTo(requested);
}
$('musicToggle').onclick=$('muteSong').onclick=toggleMusic;
$('musicVolume').oninput=$('battleVolume').oninput=e=>{
 musicVolume=Number(e.target.value)/100;
 const resume=musicVolume>0&&!musicOn;
 if(resume)musicOn=true;
 saveMusic();if(resume&&requested>=0)switchTo(requested);
};
function pick(index){
 locked=true;musicOn=true;if(!musicVolume)musicVolume=.35;
 saveMusic();switchTo(index,true);
}
songs.forEach(([key,title],i)=>{
 const button=document.createElement('button');
 button.innerHTML='<small>'+String(i+1).padStart(2,'0')+'</small>'+title;
 button.onclick=()=>pick(i);$('songList').appendChild(button);
});
$('nextSong').onclick=()=>pick((requested+1)%songs.length);
$('prevSong').onclick=()=>pick((requested+songs.length-1)%songs.length);
$('follow').onclick=()=>{locked=false;switchTo(autoTrack())};
$('sound').onclick=$('musicLabel').onclick=()=>{
 if(!game)return;
 returnPaused=paused;paused=true;drawMusic();$('musicPanel').classList.remove('hidden');
};
$('closeMusic').onclick=()=>{
 $('musicPanel').classList.add('hidden');paused=returnPaused;sync();
};
drawMusic();applyVolume();

function save(){try{localStorage.setItem(store,JSON.stringify(progress))}catch(e){}}
function menu(){clearTimeout(toastTimer);$('notice').classList.add('hidden'); $('infoPanel').classList.add('hidden');document.body.classList.remove('playing');stopMusic();game=null;paused=false;tutorialActive=false;pendingStart=null;tutorialFinishPending=false;$('tutorialBanner').classList.add('hidden');$('enemyIntro').classList.add('hidden');$('battle').classList.add('hidden');$('menu').classList.remove('hidden');$('modal').classList.add('hidden');renderLevels();renderModes()}
let special=false;
$('prevPage').onclick=()=>{selectedChapter=(selectedChapter+9)%10;special=false;renderLevels()};
$('nextPage').onclick=()=>{selectedChapter=(selectedChapter+1)%10;special=false;renderLevels()};
$('special').onclick=()=>{special=!special;renderLevels()};
function renderLevels(){
 $('menu').classList.toggle('extras',special);
 $('special').textContent=special?'返回战役':'特别玩法';
 $('pageName').textContent=special?'特别玩法':(selectedChapter+1)+' · '+X.chapters[selectedChapter];
let total=0;C.LEVELS.forEach(l=>total+=progress.stars[l.id]||0);$('starSummary').textContent='✦ '+total+' / '+C.LEVELS.length*3+' 颗守护之星';let nav=$('chapters');nav.innerHTML='';X.chapters.forEach((name,i)=>{let tab=document.createElement('button');tab.className='chapter-tab'+(i===selectedChapter?' active':'');tab.textContent=(i+1)+' · '+name;tab.setAttribute('aria-pressed',String(i===selectedChapter));tab.onclick=()=>{selectedChapter=i;renderLevels()};nav.appendChild(tab)});$('levels').innerHTML='';C.LEVELS.forEach((l,i)=>{if(l.chapter!==selectedChapter)return;let unlocked=i===0||!!progress.stars[C.LEVELS[i-1].id],b=document.createElement('button');b.className='level';
 b.style.backgroundImage='linear-gradient(90deg,rgba(3,14,21,.87),rgba(5,14,23,.23)),url("assets/maps/'+l.id+'.webp")';
 b.disabled=!unlocked;b.innerHTML='<small>第 '+String(i+1).padStart(2,'0')+' 关 · '+l.difficultyText+'</small><strong>'+l.name+'</strong><span>'+(unlocked?l.rule.name+' · '+l.waves.length+' 波':'通过上一战场后解锁')+'</span><span class="stars">'+('★'.repeat(progress.stars[l.id]||0)+'☆'.repeat(3-(progress.stars[l.id]||0)))+'</span>';b.onclick=()=>start(i);$('levels').appendChild(b)})}
function renderModes(){let box=$('modes');box.innerHTML='';X.modes.forEach(m=>{let b=document.createElement('button');b.className='mode-card';let score=m.id==='endless'?'最高守住 '+(progress.endlessBest||0)+' 波':((progress.modeWins||{})[m.id]?'已完成挑战':'尚未完成');b.innerHTML='<small>'+m.tag+'</small><strong>'+m.name+'</strong><p>'+m.desc+'</p><em>'+score+'　 →</em>';b.onclick=()=>start(0,m.id);box.appendChild(b)})}
function start(i,modeId='',training=false){if(!modeId&&!training)selectedChapter=Math.floor(i/10);if(!progress.tutorialComplete&&!training){pendingStart={i,modeId};return start(0,'',true)}tutorialActive=training;tutorialStep=0;tutorialFinishPending=false;levelIndex=i;currentMode=modeId;let l=modeId?X.makeMode(modeId):C.LEVELS[i];if(training)l={...C.LEVELS[0],training:true,id:'tutorial',name:'守望者训练营',desc:'跟随指引，学习守护星界的基础操作。',rule:null,gold:500,lives:100,waves:[[{t:'slime',n:4,gap:.67}]]};document.body.classList.add('playing');
 game=new Game(l);detailSignature='';
 $('stageInfo').textContent=(training||modeId?'':l.n+' · ')+l.name;
 $('power').textContent='攻击 +'+Math.round((l.power-1)*1000)/10+'% · 攻速 +'+(l.chapter*4.5)+'%';
 $('stageName').textContent=l.name;
 $('stageRule').textContent=l.desc;
 $('stagePower').textContent=$('power').textContent+'。星币强化每次增加 8% 攻击，最多三次。';game.setField(960,600);X.applyRules(game);installEnemyIntroductions(game);if(modeId==='arcane'){game.skills.meteor.cdMax*=.65;game.skills.freeze.cdMax*=.65}if(modeId==='rush'){let spawn=game.spawnEnemy.bind(game);game.spawnEnemy=(type,hp)=>{spawn(type,hp);let enemy=game.enemies[game.enemies.length-1];if(enemy)enemy.speed*=1.35}}game.onEvent=(event)=>{if(event==='wave')soundtrackWave(game);if(event==='clear'&&game.level.mode==='endless'){progress.endlessBest=Math.max(progress.endlessBest||0,game.waveIndex+1);X.extendEndless(game);save()}};paused=false;build='';skill='';aim=null;last=0;ended=false;$('menu').classList.add('hidden');$('battle').classList.remove('hidden');$('modal').classList.add('hidden');playMusic(l);clearTimeout(toastTimer);$('notice').classList.add('hidden');$('battleName').textContent=l.name;$('battleDesc').textContent=l.desc;$('pauseBtn').textContent='暂停';$('speedBtn').textContent='1×';$('enemyIntro').classList.add('hidden');$('tutorialBanner').classList.toggle('hidden',!training);$('pauseBtn').disabled=training;$('speedBtn').disabled=training;renderTowers();if(training)showTutorialStep();sync();if(!training&&(modeId||i!==0))showNotice(l.rule?l.rule.name+' · '+l.rule.desc:'选择守护塔，点击空法阵建造');window.scrollTo(0,0)}
function renderTowers(){let box=$('towerList');box.innerHTML='';C.TOWER_ORDER.forEach(k=>{let b=document.createElement('button');b.className='tower-choice';b.dataset.key=k;b.disabled=(tutorialActive&&(tutorialStep!==0||k!=='arrow'))||(currentMode==='arcane'&&!['mage','frost'].includes(k))||(!currentMode&&game.level.rule&&game.level.rule.id==='no_cannon'&&k==='cannon');b.innerHTML='<b>'+towerNames[k]+'</b><small>'+towerTags[k]+'</small><em>✦ '+C.towerBuildCost(k,game.level.costMul)+'</em><img src="assets/tower-'+k+'.png" alt="">';b.onclick=()=>{build=build===k?'':k;skill='';game.selectedTowerId=0;if(tutorialActive&&tutorialStep===0)setTutorialStep(1);sync();if(build)showNotice('点击空法阵建造'+towerNames[k])};box.appendChild(b)})}
function sync(){if(!game)return;
 $('fast').textContent=game.speed+'×';$('hold').textContent=paused?'继续':'暂停';
 $('fast').disabled=$('hold').disabled=tutorialActive;
 $('sound').textContent=musicOn?'♫':'静';$('gold').textContent=game.gold;$('lives').textContent=game.lives;$('wave').textContent=Math.max(0,game.waveIndex+1)+' / '+(currentMode==='endless'?'∞':game.totalWaves);$('speedBtn').textContent=game.speed+'×';document.querySelectorAll('.tower-choice').forEach(b=>{b.disabled=(tutorialActive&&(tutorialStep!==0||b.dataset.key!=='arrow'))||(currentMode==='arcane'&&!['mage','frost'].includes(b.dataset.key))||(!currentMode&&game.level.rule&&game.level.rule.id==='no_cannon'&&b.dataset.key==='cannon');b.classList.toggle('active',build===b.dataset.key);b.classList.toggle('poor',game.gold<C.towerBuildCost(b.dataset.key,game.level.costMul))});for(let k of ['meteor','freeze']){let b=$(k),cd=game.skills[k].cd;b.classList.toggle('active',skill===k);b.querySelector('em').textContent=cd>0?Math.ceil(cd)+'s':'就绪'}let wb=$('waveBtn');wb.disabled=game.waveActive||game.state!=='playing'||(tutorialActive&&tutorialStep!==2);wb.querySelector('span').textContent=game.waveActive?'第 '+(game.waveIndex+1)+' 波进行中':'开始第 '+(game.waveIndex+2)+' 波';wb.querySelector('small').textContent=game.waveActive?'剩余敌人 '+(game.enemies.length+game.spawnQueue.length):(game.waveIndex<0?'布好防线再开战':'提前召唤可获得星币 · '+Math.ceil(game.prepRemaining)+'秒');if(tutorialActive&&game.waveActive){
 wb.querySelector('span').textContent='训练进行中';
 wb.querySelector('small').textContent='完成引导即可进入战场';
 }
 updateGuidance();
 $('battleTip').textContent=skill?'选择技能释放位置':build?'选择法阵建造'+towerNames[build]:'选择防御塔，在法阵上建造';let tower=game.getTower(game.selectedTowerId),detail=$('towerDetail');if(!tower){detail.classList.add('hidden');detailSignature=''}else{detail.classList.remove('hidden');let signature=tower.id+':'+tower.level+':'+tower.tune+':'+game.gold;if(signature===detailSignature)return;detailSignature=signature;let next=tower.def.levels[tower.level+1],lv=tower.def.levels[tower.level];const cost=30+tower.tune*15;
 detail.innerHTML='<h4>'+towerNames[tower.key]+' · '+(tower.level+1)+'级 <button id="deselect" aria-label="关闭塔面板" '+(tutorialActive?'disabled':'')+'>×</button></h4><p>伤害 '+lv.dmg+'　射程 '+lv.range+'　强化 +'+(tower.tune*8)+'%</p><div class="detail-actions"><button id="upgrade" '+(!next||game.gold<next.cost?'disabled':'')+'>'+(next?'升级 ✦ '+next.cost:'已满级')+'</button><button id="tune" '+(tutorialActive||tower.tune>=3||game.gold<cost?'disabled':'')+'>'+(tower.tune===3?'强化已满':'强化 +8% ✦ '+cost)+'</button><button id="sell" '+(tutorialActive?'disabled':'')+'>出售 ✦ '+Math.floor(tower.invested*C.SELL_RATIO)+'</button></div>';
 $('upgrade').classList.toggle('next-action',tutorialActive&&tutorialStep===6);
 $('deselect').onclick=()=>{game.selectedTowerId=0;sync()};
 $('tune').onclick=()=>{if(game.tuneTower(tower.id))showNotice('本塔攻击 +'+tower.tune*8+'%');sync()};
 $('upgrade').onclick=()=>{let r=game.upgradeTower(tower.id);if(r.ok){showNotice('守护塔升级成功');if(tutorialActive&&tutorialStep===6)finishTutorial()}sync()};$('sell').onclick=()=>{game.sellTower(tower.id);showNotice('已出售守护塔');sync()}}}
const tutorialTexts=[
 '点击「翡翠箭塔」',
 '点任意空法阵建塔',
 '点「开始第 1 波」',
 '点「寒霜禁锢」选择魔法',
 '点怪物附近施放寒霜',
 '点地图上刚建好的箭塔',
 '点「升级」完成训练'
];
function showTutorialStep(){
 if(!tutorialActive)return;
 $('tutorialCount').textContent='训练 '+(tutorialStep+1)+' / '+tutorialTexts.length;
 $('tutorialText').textContent=tutorialTexts[tutorialStep];
}
function updateGuidance(){
 const first=!tutorialActive&&!tutorialFinishPending&&!currentMode&&levelIndex===0&&game.waveIndex<0;
 const ready=first&&game.towers.length>0;
 const banner=$('tutorialBanner');
 banner.classList.toggle('hidden',!tutorialActive&&!first);
 if(first){
  $('tutorialCount').textContent='第 1 关';
  $('tutorialText').textContent=skill?'点击战场施法':build?'点空法阵建塔':ready?'布阵后点「开始第 1 波」':'先选一座塔，再点空法阵';
 }
 const step=tutorialActive?tutorialStep:-1;
 const mark=(el,on)=>el?.classList.toggle('next-action',on);
 mark(document.querySelector('[data-key="arrow"]'),step===0||(first&&!ready&&!build&&!skill));
 mark($('waveBtn'),step===2||(ready&&!build&&!skill));
 mark($('freeze'),step===3);
 $('freeze').disabled=tutorialActive&&step!==3;
 $('meteor').disabled=tutorialActive;
}
function setTutorialStep(step){tutorialStep=step;showTutorialStep();sync()}
function finishTutorial(){tutorialActive=false;tutorialFinishPending=true;progress.tutorialComplete=true;save();paused=true;$('tutorialBanner').classList.add('hidden');$('modalIcon').textContent='✦';$('modalTitle').textContent='训练完成';$('modalText').textContent='你已经学会建塔、召唤敌袭、施法与升级。现在，真正的守护开始了。';$('modalMain').textContent='开始冒险';$('modal').classList.remove('hidden')}
// 战前介绍和图鉴共用画像与战术。属性由战斗配置提供。
const enemyInfo={
  slime:['slime','草叶间的微光','移动缓慢，常常挤作一团。','在弯道内侧建翡翠箭塔，等它们聚在一起再施放陨星坠落。'],
  grunt:['goblin','林间掠夺者','没有护甲，擅长成群冲击防线。','用烈焰炮塔轰击密集的队伍，在后方留一座翡翠箭塔拦截漏网之敌。'],
  runner:['runner','疾驰的猎手','狼骑冲刺极快，几息间就能穿过箭塔的射程。','把寒霜之塔和翡翠箭塔放在同一处弯道，让骑手在箭雨里多停几秒。'],
  skeleton:['skeleton','遗迹哨兵','残破的甲片还能挡下一部分物理伤害。','用秘法之塔穿透护甲。升至三级后，连锁闪电还能击中后排。'],
  orc:['orc','铁壁先锋','厚重的铠甲能抵消近半物理伤害。','优先升级秘法之塔，搭配寒霜之塔拖住兽人，让魔法弹多命中几次。'],
  bat:['gargoyle','暗翼斥候','在空中快速飞行，烈焰炮塔无法命中。','在相邻弯道部署能对空的翡翠箭塔和秘法之塔，寒霜之塔也能减速它。'],
  brute:['brute','山岭巨兽','脚步迟缓，生命值很高，一次突破就会重创结界。','在多座塔的射程交汇处施放寒霜禁锢，让秘法之塔持续输出。'],
  boss:['demon','军团首领','拥有极高的生命和厚实的护甲，突破时会撕裂结界。','先升级秘法之塔。用陨星清理随从，把领主冻在火力交汇处。']
};
Object.assign(enemyInfo,window.Legion.info);
const guide=$('guide'), roster=X.unlocks.map(([type])=>type);
const portrait=type=>'assets/enemy-'+enemyInfo[type][0]+(window.Legion.info[type]?'.webp':'.png');
function discovered(){
  return Object.keys(progress.seenEnemies||{}).filter(type=>roster.includes(type)&&progress.seenEnemies[type]);
}
function updateGuideCount(){
  const count=discovered().length;
  $('guideCount').textContent=count+'/'+roster.length;
  $('guideProgress').textContent=(count===roster.length?'全部收录':'已收录')+'  '+count+' / '+roster.length;
}
function showEntry(type){
  const cfg=C.ENEMIES[type], [,title,trait,tip]=enemyInfo[type];
  for(const button of $('guideGrid').querySelectorAll('button')){
    button.setAttribute('aria-pressed',String(button.dataset.type===type));
  }
  $('guideEntry').innerHTML= `
    <div class="guide-portrait"><img src="${portrait(type)}" alt=""></div>
    <div class="guide-notes">
      <span class="guide-type">${cfg.fly?'飞行':'地面'} · ${title}</span>
      <h3>${cfg.name}</h3><p>${trait}</p>
      <dl>
        <div><dt>基础生命</dt><dd>${cfg.hp}</dd></div>
        <div><dt>基础移速</dt><dd>${cfg.speed}</dd></div>
        <div><dt>基础护甲</dt><dd>${Math.round(cfg.armor*100)}%</dd></div>
        <div><dt>突破扣血</dt><dd>${cfg.leak}</dd></div>
      </dl>
      <h4>✦ 应对策略</h4><p>${tip}</p>
    </div>`;
}
$('guideBtn').onclick=()=>{
  const known=discovered();
  const grid=$('guideGrid');
  grid.replaceChildren();
  const initial=Math.max(0,Math.floor(roster.indexOf(known.at(-1))/5));
  const nav=$('guideNav');nav.replaceChildren();
  function page(ch){
   grid.replaceChildren();
   [...nav.children].forEach((b,i)=>b.setAttribute('aria-pressed',String(i===ch)));
   const slice=roster.slice(ch*5,ch*5+5);
   slice.forEach((type,i)=>{
    const unlocked=known.includes(type);
    const slot=document.createElement(unlocked?'button':'div');
    slot.className='guide-slot';
    if(unlocked){
      slot.dataset.type=type;
      slot.innerHTML='<img src="'+portrait(type)+'" alt=""><span>'+C.ENEMIES[type].name+'</span>';
      slot.onclick=()=>showEntry(type);
    }else{
      slot.setAttribute('role','img');
      slot.setAttribute('aria-label','第 '+(i+1)+' 格，尚未遭遇');
      slot.innerHTML='<b aria-hidden="true">?</b>';
    }
    grid.appendChild(slot);
  });
  const recent=known.filter(t=>slice.includes(t)).at(-1);
  $('guideEmpty').hidden=!!recent;
  $('guideEntry').hidden=!recent;
  if(recent)showEntry(recent);
  else{
   $('guideEmpty').querySelector('h3').textContent=known.length?'本卷尚未收录怪物':'等待第一次相遇';
   $('guideEmpty').querySelector('p').textContent=known.length||ch?'第 '+(ch*10+1)+' 至 '+(ch*10+10)+' 关 · 确认首次遭遇后点亮画像。':'进入训练营，确认首次遭遇后点亮第一张画像。';
  }
  }
  X.chapters.forEach((name,i)=>{
    const b=document.createElement('button');b.textContent=(i+1)+' · '+name;
    b.onclick=()=>page(i);nav.append(b);
  });
  page(initial);

  guide.showModal();nav.children[initial].scrollIntoView({block:'nearest',inline:'center'});
  guide.scrollTop=0;
};
$('guideClose').onclick=()=>guide.close();
guide.onclick=e=>{
  if(e.target!==guide)return;
  const box=guide.getBoundingClientRect();
  if(e.clientX<box.left||e.clientX>box.right||e.clientY<box.top||e.clientY>box.bottom)guide.close();
};
updateGuideCount();
function installEnemyIntroductions(g){let original=g.startWave.bind(g),waiting=false;g.startWave=()=>{if(waiting)return;let wave=g.level.waves[g.waveIndex+1]||[],seen=progress.seenEnemies||(progress.seenEnemies={}),types=[...new Set(wave.map(x=>x.t))].filter(t=>enemyInfo[t]&&!seen[t]);if(!types.length){original();return}waiting=true;paused=true;let pos=0;function display(){let type=types[pos],info=enemyInfo[type];$('enemyPortrait').src=portrait(type);$('enemyPortrait').alt=C.ENEMIES[type].name;$('enemyName').textContent=C.ENEMIES[type].name;$('enemyDescription').textContent=info[2]+info[3];$('enemyNext').textContent=pos<types.length-1?'下一个敌人':'明白，准备迎战';$('enemyIntro').classList.remove('hidden');$('enemyNext').onclick=()=>{seen[type]=true;save();updateGuideCount();pos++;if(pos<types.length){display();return}$('enemyIntro').classList.add('hidden');waiting=false;if(game===g){paused=false;original();sync()}}}display()}}
function showNotice(text){$('notice').textContent=text;$('notice').classList.remove('hidden');clearTimeout(toastTimer);toastTimer=setTimeout(()=>$('notice').classList.add('hidden'),2200)}
function point(e){let r=canvas.getBoundingClientRect();
 if(getComputedStyle($('battle')).transform!=='none')return {x:(e.clientY-r.top)*960/r.height,y:(r.right-e.clientX)*600/r.width};
 return{x:(e.clientX-r.left)*960/r.width,y:(e.clientY-r.top)*600/r.height}}
canvas.addEventListener('pointermove',e=>{aim=point(e)});canvas.addEventListener('pointerleave',()=>aim=null);canvas.addEventListener('pointerup',e=>{if(!game||paused||game.state!=='playing')return;if(tutorialActive&&![1,4,5].includes(tutorialStep)){showTutorialStep();return}let p=point(e);if(skill){
 if(tutorialActive&&tutorialStep===4){
   // 训练时给偏离道路的触点辅助瞄准，避免技能空放。
   const candidates=game.enemies.filter(e=>!e.dead);
   const nearest=candidates.sort((a,b)=>Math.hypot(p.x-a.x,p.y-a.y)-Math.hypot(p.x-b.x,p.y-b.y))[0];
   p=nearest||game.spawnPt;
 }
 let ok=skill==='meteor'?game.castMeteor(p.x,p.y):game.castFreeze(p.x,p.y);if(!ok)showNotice('魔法正在冷却');skill='';if(tutorialActive&&tutorialStep===4&&ok)setTutorialStep(5);sync();return}let plot=game.plots.reduce((best,x)=>{let d=Math.hypot(p.x-x.x,p.y-x.y+(x.tower?Math.min(56,Math.max(0,x.y-p.y)):0));return d<39*game.scale&&(!best||d<best.d)?{p:x,d}:best},null);if(!plot){if(tutorialActive)return;build='';game.selectedTowerId=0;sync();return}if(plot.p.tower){build='';game.selectedTowerId=plot.p.tower.id;if(tutorialActive&&tutorialStep===5)setTutorialStep(6);sync();return}if(tutorialActive&&tutorialStep===5){showTutorialStep();return}if(!build){showNotice('先选择一座守护塔');return}let result=game.buildTower(plot.p.id,build);if(!result.ok)showNotice(result.reason==='gold'?'星币不足':'无法在此建造');else{if(tutorialActive||(!currentMode&&levelIndex===0&&game.waveIndex<0))build='';
 showNotice('守护塔已部署');if(tutorialActive&&tutorialStep===1)setTutorialStep(2)}sync()});
function arm(k){if(!game||paused)return;if(tutorialActive&&(tutorialStep!==3||k!=='freeze')){showTutorialStep();return}if(game.skills[k].cd>0){showNotice('魔法正在冷却');return}skill=skill===k?'':k;if(tutorialActive&&tutorialStep===3&&skill)setTutorialStep(4);build='';game.selectedTowerId=0;showNotice(skill?'选择技能释放的位置':'已取消施法');sync()}
$('meteor').onclick=()=>arm('meteor');$('freeze').onclick=()=>arm('freeze');$('waveBtn').onclick=()=>{if(game){if(tutorialActive&&tutorialStep!==2)return;let r=game.callNextWave();if(r.ok&&tutorialActive&&tutorialStep===2)setTutorialStep(3);if(r.ok&&r.bonus)showNotice('提前召唤奖励 ✦ '+r.bonus);sync()}};$('speedBtn').onclick=()=>{if(game){game.speed=game.speed===1?2:1;sync()}};$('pauseBtn').onclick=()=>{if(!game)return;paused=!paused;$('pauseBtn').textContent=paused?'继续':'暂停';showNotice(paused?'游戏已暂停':'继续守护')};$('startBtn').onclick=()=>{let n=C.LEVELS.findIndex((l,i)=>i===0&&!progress.stars[l.id]||i>0&&progress.stars[C.LEVELS[i-1].id]&&!progress.stars[l.id]);start(n<0?0:n)};$('backBtn').onclick=menu;$('homeBrand').onclick=e=>{e.preventDefault();menu()};$('helpBtn').onclick=()=>{$('help').classList.remove('hidden');if(game&&!paused){paused=true;$('pauseBtn').textContent='继续';$('help').dataset.auto='yes'}};$('closeHelp').onclick=$('helpOk').onclick=()=>{$('help').classList.add('hidden');if(game&&$('help').dataset.auto){paused=false;$('pauseBtn').textContent='暂停';delete $('help').dataset.auto}};$('modalMenu').onclick=menu;$('modalMain').onclick=()=>{if(tutorialFinishPending){let next=pendingStart||{i:0,modeId:''};pendingStart=null;tutorialFinishPending=false;start(next.i,next.modeId);return}if(currentMode)start(0,currentMode);else if(game&&game.state==='victory'&&levelIndex<C.LEVELS.length-1)start(levelIndex+1);else start(levelIndex)};
window.addEventListener('keydown',e=>{if(!$('musicPanel').classList.contains('hidden')){if(e.key==='Escape')$('closeMusic').click();return}if(!game||tutorialFinishPending||e.repeat||!$('help').classList.contains('hidden')||!$('infoPanel').classList.contains('hidden')||!$('enemyIntro').classList.contains('hidden'))return;let k=e.key.toLowerCase();if(tutorialActive&&k==='escape')return;if(k==='escape'){build='';skill='';game.selectedTowerId=0;sync()}else if(k==='q')arm('meteor');else if(k==='w')arm('freeze');else if(k==='p')$('pauseBtn').click();else if(k==='f')$('speedBtn').click()});
$('leave').onclick=menu;
$('fast').onclick=()=>$('speedBtn').click();
$('hold').onclick=()=>$('pauseBtn').click();

$('wide').onclick=async()=>{
 try{
  if(document.fullscreenElement){await document.exitFullscreen();return}
  if(!document.documentElement.requestFullscreen){showNotice('当前浏览器不支持全屏，可直接横握手机');return}
  await document.documentElement.requestFullscreen();
  try{await screen.orientation.lock('landscape')}catch{}
 }catch{showNotice('请横握手机游玩')}
};
let wasPaused=false;
$('stageInfo').onclick=()=>{wasPaused=paused;paused=true;
 const next=game.level.waves[game.waveIndex+1], counts={};
 for(const group of next||[]){const key=progress.seenEnemies?.[group.t]?C.ENEMIES[group.t].name:'未知怪物';counts[key]=(counts[key]||0)+group.n}
 $('forecast').textContent=next?'下一波 · '+Object.entries(counts).map(([name,n])=>name+' × '+n).join('　'):'最后一波';
 $('infoPanel').classList.remove('hidden')};
$('infoClose').onclick=()=>{$('infoPanel').classList.add('hidden');paused=wasPaused;sync()};
function frame(ts){if(game){let dt=last?Math.min(.1,(ts-last)/1000):0;last=ts;if(!paused)game.update(dt);
 const practice=tutorialActive?tutorialStep:-1;
 renderer.draw(game,{build,skill,aim,practice});
 uiTimer+=dt;if(uiTimer>.1){sync();uiTimer=0}if(!tutorialActive&&!ended&&(game.state==='victory'||game.state==='defeat')){ended=true;let win=game.state==='victory';if(win){let stars=game.stars();if(currentMode){progress.modeWins=progress.modeWins||{};progress.modeWins[currentMode]=true}else progress.stars[game.level.id]=Math.max(progress.stars[game.level.id]||0,stars);save();$('modalIcon').textContent='★'.repeat(stars)}else $('modalIcon').textContent='✧';$('modalTitle').textContent=win?'守护成功':currentMode==='endless'?'守望结束':'结界破碎';$('modalText').textContent=currentMode==='endless'?'本次守住 '+game.waveIndex+' 波 · 历史最高 '+(progress.endlessBest||0)+' 波':win?'你成功守住了星界圣所。':'黑暗暂时占据了森林，调整阵容再试一次。';$('modalMain').textContent=win&&!currentMode&&levelIndex<C.LEVELS.length-1?'前往下一战场':'再次挑战';$('modal').classList.remove('hidden')}}else last=0;requestAnimationFrame(frame)}renderLevels();renderModes();requestAnimationFrame(frame);
})();


