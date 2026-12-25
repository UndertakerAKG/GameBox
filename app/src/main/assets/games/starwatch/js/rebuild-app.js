(function(){'use strict';const C=window.CastleCfg,X=window.CastleExpansion,Game=window.CastleEngine.Game,$=id=>document.getElementById(id);const canvas=$('canvas'),renderer=new FantasyRenderer(canvas);const store='astral_bastion_progress_v2';let progress={stars:{}};try{progress=JSON.parse(localStorage.getItem(store))||progress}catch(e){}if(!progress.stars)progress.stars={};let game=null,levelIndex=0,currentMode='',selectedChapter=Math.min(9,Math.floor(Math.max(0,C.LEVELS.findIndex((l,i)=>!progress.stars[l.id]&&(i===0||progress.stars[C.LEVELS[i-1].id])))/10)),paused=false,build='',skill='',aim=null,last=0,ended=false,toastTimer=0,detailSignature='',uiTimer=0,tutorialActive=false,tutorialStep=0,pendingStart=null,tutorialFinishPending=false;const towerNames={arrow:'翡翠箭塔',cannon:'烈焰炮塔',mage:'秘法之塔',frost:'寒霜之塔'},towerTags={arrow:'迅捷 · 对空',cannon:'爆破 · 对地',mage:'魔法 · 破甲',frost:'冰霜 · 减速'};
const music=new Audio();music.loop=true;music.preload='none';let musicOn=true,musicVolume=.35;try{let settings=JSON.parse(localStorage.getItem('astral_music_settings')||'{}');if(typeof settings.on==='boolean')musicOn=settings.on;if(Number.isFinite(settings.volume))musicVolume=Math.min(1,Math.max(0,settings.volume))}catch(e){}const musicNames={grass:'翡翠森林',desert:'沙海遗迹',snow:'霜寒雪原',lava:'熔岩魔境'};let currentTrack='';function syncMusic(){music.volume=musicVolume;music.muted=!musicOn;$('musicVolume').value=Math.round(musicVolume*100);$('musicToggle').textContent=musicOn?'♫':'静';$('musicToggle').setAttribute('aria-label',musicOn?'关闭音乐':'开启音乐');try{localStorage.setItem('astral_music_settings',JSON.stringify({on:musicOn,volume:musicVolume}))}catch(e){}}function playMusic(theme){let track=musicNames[theme]?theme:'grass';$('musicLabel').textContent='♪ '+musicNames[track];if(currentTrack!==track){music.pause();music.src='assets/bgm-'+track+'.mp3';currentTrack=track}syncMusic();if(musicOn)music.play().catch(()=>{$('musicLabel').textContent='♪ 点击音符播放'})}function stopMusic(){music.pause();$('musicLabel').textContent='♪ 战场音乐'}$('musicToggle').onclick=()=>{musicOn=!musicOn;syncMusic();if(musicOn&&game)music.play().catch(()=>{})};$('musicVolume').oninput=e=>{musicVolume=Number(e.target.value)/100;syncMusic()};syncMusic();
function save(){try{localStorage.setItem(store,JSON.stringify(progress))}catch(e){}}
function menu(){stopMusic();game=null;paused=false;tutorialActive=false;pendingStart=null;tutorialFinishPending=false;$('tutorialBanner').classList.add('hidden');$('enemyIntro').classList.add('hidden');$('battle').classList.add('hidden');$('menu').classList.remove('hidden');$('modal').classList.add('hidden');renderLevels();renderModes()}
function renderLevels(){let total=0;C.LEVELS.forEach(l=>total+=progress.stars[l.id]||0);$('starSummary').textContent='✦ '+total+' / '+C.LEVELS.length*3+' 颗守护之星';let nav=$('chapters');nav.innerHTML='';X.chapters.forEach((name,i)=>{let tab=document.createElement('button');tab.className='chapter-tab'+(i===selectedChapter?' active':'');tab.textContent=(i+1)+' · '+name;tab.setAttribute('aria-pressed',String(i===selectedChapter));tab.onclick=()=>{selectedChapter=i;renderLevels()};nav.appendChild(tab)});$('levels').innerHTML='';C.LEVELS.forEach((l,i)=>{if(l.chapter!==selectedChapter)return;let unlocked=i===0||!!progress.stars[C.LEVELS[i-1].id],b=document.createElement('button');b.className='level';b.disabled=!unlocked;b.innerHTML='<small>第 '+String(i+1).padStart(2,'0')+' 关 · '+l.difficultyText+'</small><strong>'+l.name+'</strong><span>'+(unlocked?l.rule.name+' · '+l.waves.length+' 波':'通过上一战场后解锁')+'</span><span class="stars">'+('★'.repeat(progress.stars[l.id]||0)+'☆'.repeat(3-(progress.stars[l.id]||0)))+'</span>';b.onclick=()=>start(i);$('levels').appendChild(b)})}
function renderModes(){let box=$('modes');box.innerHTML='';X.modes.forEach(m=>{let b=document.createElement('button');b.className='mode-card';let score=m.id==='endless'?'最高守住 '+(progress.endlessBest||0)+' 波':((progress.modeWins||{})[m.id]?'已完成挑战':'尚未完成');b.innerHTML='<small>'+m.tag+'</small><strong>'+m.name+'</strong><p>'+m.desc+'</p><em>'+score+'　 →</em>';b.onclick=()=>start(0,m.id);box.appendChild(b)})}
function start(i,modeId='',training=false){if(!progress.tutorialComplete&&!training){pendingStart={i,modeId};return start(0,'',true)}tutorialActive=training;tutorialStep=0;tutorialFinishPending=false;levelIndex=i;currentMode=modeId;let l=modeId?X.makeMode(modeId):C.LEVELS[i];if(training)l={...C.LEVELS[0],id:'tutorial',name:'守望者训练营',desc:'跟随指引，学习守护星界的基础操作。',rule:null,gold:500,lives:100,waves:[[{t:'slime',n:50,gap:.6}]]};game=new Game(l);game.setField(960,600);X.applyRules(game);installEnemyIntroductions(game);if(modeId==='arcane'){game.skills.meteor.cdMax*=.65;game.skills.freeze.cdMax*=.65}if(modeId==='rush'){let spawn=game.spawnEnemy.bind(game);game.spawnEnemy=(type,hp)=>{spawn(type,hp);let enemy=game.enemies[game.enemies.length-1];if(enemy)enemy.speed*=1.35}}game.onEvent=(event)=>{if(event==='clear'&&game.level.mode==='endless'){progress.endlessBest=Math.max(progress.endlessBest||0,game.waveIndex+1);X.extendEndless(game);save()}};paused=false;build='';skill='';aim=null;last=0;ended=false;$('menu').classList.add('hidden');$('battle').classList.remove('hidden');$('modal').classList.add('hidden');playMusic(l.theme);$('battleName').textContent=l.name;$('battleDesc').textContent=l.desc;$('pauseBtn').textContent='暂停';$('speedBtn').textContent='1×';$('enemyIntro').classList.add('hidden');$('tutorialBanner').classList.toggle('hidden',!training);$('pauseBtn').disabled=training;$('speedBtn').disabled=training;renderTowers();if(training)showTutorialStep();sync();if(!training)showNotice('选择守护塔，点击空法阵建造');window.scrollTo(0,0)}
function renderTowers(){let box=$('towerList');box.innerHTML='';C.TOWER_ORDER.forEach(k=>{let b=document.createElement('button');b.className='tower-choice';b.dataset.key=k;b.disabled=(tutorialActive&&(tutorialStep!==0||k!=='arrow'))||(currentMode==='arcane'&&!['mage','frost'].includes(k))||(!currentMode&&game.level.rule&&game.level.rule.id==='no_cannon'&&k==='cannon');b.innerHTML='<b>'+towerNames[k]+'</b><small>'+towerTags[k]+'</small><em>✦ '+C.towerBuildCost(k,game.level.costMul)+'</em><img src="assets/tower-'+k+'.png" alt="">';b.onclick=()=>{build=build===k?'':k;skill='';game.selectedTowerId=0;if(tutorialActive&&tutorialStep===0)setTutorialStep(1);sync();if(build)showNotice('点击空法阵建造'+towerNames[k])};box.appendChild(b)})}
function sync(){if(!game)return;$('gold').textContent=game.gold;$('lives').textContent=game.lives;$('wave').textContent=Math.max(0,game.waveIndex+1)+' / '+(currentMode==='endless'?'∞':game.totalWaves);$('speedBtn').textContent=game.speed+'×';document.querySelectorAll('.tower-choice').forEach(b=>{b.disabled=(tutorialActive&&(tutorialStep!==0||b.dataset.key!=='arrow'))||(currentMode==='arcane'&&!['mage','frost'].includes(b.dataset.key))||(!currentMode&&game.level.rule&&game.level.rule.id==='no_cannon'&&b.dataset.key==='cannon');b.classList.toggle('active',build===b.dataset.key);b.classList.toggle('poor',game.gold<C.towerBuildCost(b.dataset.key,game.level.costMul))});for(let k of ['meteor','freeze']){let b=$(k),cd=game.skills[k].cd;b.classList.toggle('active',skill===k);b.querySelector('em').textContent=cd>0?Math.ceil(cd)+'s':'就绪'}let wb=$('waveBtn');wb.disabled=game.waveActive||game.state!=='playing'||(tutorialActive&&tutorialStep!==2);wb.querySelector('span').textContent=game.waveActive?'第 '+(game.waveIndex+1)+' 波进行中':'开始第 '+(game.waveIndex+2)+' 波';wb.querySelector('small').textContent=game.waveActive?'剩余敌人 '+(game.enemies.length+game.spawnQueue.length):(game.waveIndex<0?'布好防线再开战':'提前召唤可获得星币 · '+Math.ceil(game.prepRemaining)+'秒');$('battleTip').textContent=skill?'选择技能释放位置':build?'选择法阵建造'+towerNames[build]:'选择防御塔，在法阵上建造';let tower=game.getTower(game.selectedTowerId),detail=$('towerDetail');if(!tower){detail.classList.add('hidden');detailSignature=''}else{detail.classList.remove('hidden');let signature=tower.id+':'+tower.level+':'+game.gold;if(signature===detailSignature)return;detailSignature=signature;let next=tower.def.levels[tower.level+1],lv=tower.def.levels[tower.level];detail.innerHTML='<h4>'+towerNames[tower.key]+' · '+(tower.level+1)+'级</h4><p>伤害 '+lv.dmg+'　射程 '+lv.range+'<br>'+tower.def.tag+'</p><div class="detail-actions"><button id="upgrade" '+(!next||game.gold<next.cost?'disabled':'')+'>'+(next?'升级 ✦ '+next.cost:'已达最高级')+'</button><button id="sell" '+(tutorialActive?'disabled':'')+'>出售 ✦ '+Math.floor(tower.invested*C.SELL_RATIO)+'</button></div>';$('upgrade').onclick=()=>{let r=game.upgradeTower(tower.id);if(r.ok){showNotice('守护塔升级成功');if(tutorialActive&&tutorialStep===6)finishTutorial()}sync()};$('sell').onclick=()=>{game.sellTower(tower.id);showNotice('已出售守护塔');sync()}}}
const tutorialTexts=['选择「翡翠箭塔」，准备建造你的第一座守护塔。','点击战场上的空法阵，建造箭塔。','点击「开始第 1 波」，让训练敌人出发。','点击「寒霜禁锢」，准备施放魔法。','点击道路上的敌人附近，释放寒霜魔法。','点击刚才建造的箭塔，打开升级面板。','点击「升级」，提升守护塔的力量。'];
function showTutorialStep(){if(!tutorialActive)return;$('tutorialCount').textContent='守望者训练 · '+(tutorialStep+1)+' / '+tutorialTexts.length;$('tutorialText').textContent=tutorialTexts[tutorialStep]}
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
const guide=$('guide'), roster=X.unlocks.map(([type])=>type);
const portrait=type=>'assets/enemy-'+enemyInfo[type][0]+'.png';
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
  roster.forEach((type,i)=>{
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
  $('guideEmpty').hidden=!!known.length;
  $('guideEntry').hidden=!known.length;
  if(known.length)showEntry(known[known.length-1]);
  guide.showModal();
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
function point(e){let r=canvas.getBoundingClientRect();return{x:(e.clientX-r.left)*960/r.width,y:(e.clientY-r.top)*600/r.height}}
canvas.addEventListener('pointermove',e=>{aim=point(e)});canvas.addEventListener('pointerleave',()=>aim=null);canvas.addEventListener('pointerup',e=>{if(!game||paused||game.state!=='playing')return;if(tutorialActive&&![1,4,5].includes(tutorialStep)){showTutorialStep();return}let p=point(e);if(skill){let ok=skill==='meteor'?game.castMeteor(p.x,p.y):game.castFreeze(p.x,p.y);if(!ok)showNotice('魔法正在冷却');skill='';if(tutorialActive&&tutorialStep===4&&ok)setTutorialStep(5);sync();return}let plot=game.plots.reduce((best,x)=>{let d=Math.hypot(p.x-x.x,p.y-x.y);return d<35*game.scale&&(!best||d<best.d)?{p:x,d}:best},null);if(!plot){build='';game.selectedTowerId=0;sync();return}if(plot.p.tower){build='';game.selectedTowerId=plot.p.tower.id;if(tutorialActive&&tutorialStep===5)setTutorialStep(6);sync();return}if(tutorialActive&&tutorialStep===5){showTutorialStep();return}if(!build){showNotice('先选择一座守护塔');return}let result=game.buildTower(plot.p.id,build);if(!result.ok)showNotice(result.reason==='gold'?'星币不足':'无法在此建造');else{showNotice('守护塔已部署');if(tutorialActive&&tutorialStep===1)setTutorialStep(2)}sync()});
function arm(k){if(!game||paused)return;if(tutorialActive&&(tutorialStep!==3||k!=='freeze')){showTutorialStep();return}if(game.skills[k].cd>0){showNotice('魔法正在冷却');return}skill=skill===k?'':k;if(tutorialActive&&tutorialStep===3&&skill)setTutorialStep(4);build='';game.selectedTowerId=0;showNotice(skill?'选择技能释放的位置':'已取消施法');sync()}
$('meteor').onclick=()=>arm('meteor');$('freeze').onclick=()=>arm('freeze');$('waveBtn').onclick=()=>{if(game){if(tutorialActive&&tutorialStep!==2)return;let r=game.callNextWave();if(r.ok&&tutorialActive&&tutorialStep===2)setTutorialStep(3);if(r.ok&&r.bonus)showNotice('提前召唤奖励 ✦ '+r.bonus);sync()}};$('speedBtn').onclick=()=>{if(game){game.speed=game.speed===1?2:1;sync()}};$('pauseBtn').onclick=()=>{if(!game)return;paused=!paused;$('pauseBtn').textContent=paused?'继续':'暂停';showNotice(paused?'游戏已暂停':'继续守护')};$('startBtn').onclick=()=>{let n=C.LEVELS.findIndex((l,i)=>i===0&&!progress.stars[l.id]||i>0&&progress.stars[C.LEVELS[i-1].id]&&!progress.stars[l.id]);start(n<0?0:n)};$('backBtn').onclick=menu;$('homeBrand').onclick=e=>{e.preventDefault();menu()};$('helpBtn').onclick=()=>{$('help').classList.remove('hidden');if(game&&!paused){paused=true;$('pauseBtn').textContent='继续'}};$('closeHelp').onclick=$('helpOk').onclick=()=>$('help').classList.add('hidden');$('modalMenu').onclick=menu;$('modalMain').onclick=()=>{if(tutorialFinishPending){let next=pendingStart||{i:0,modeId:''};pendingStart=null;tutorialFinishPending=false;start(next.i,next.modeId);return}if(currentMode)start(0,currentMode);else if(game&&game.state==='victory'&&levelIndex<C.LEVELS.length-1)start(levelIndex+1);else start(levelIndex)};
window.addEventListener('keydown',e=>{if(!game||e.repeat)return;let k=e.key.toLowerCase();if(tutorialActive&&k==='escape')return;if(k==='escape'){build='';skill='';game.selectedTowerId=0;sync()}else if(k==='q')arm('meteor');else if(k==='w')arm('freeze');else if(k==='p')$('pauseBtn').click();else if(k==='f')$('speedBtn').click()});
function frame(ts){if(game){let dt=last?Math.min(.1,(ts-last)/1000):0;last=ts;if(!paused&&(!tutorialActive||([3,4].includes(tutorialStep)&&game.enemies.length<4)))game.update(dt);renderer.draw(game,{build,skill,aim});uiTimer+=dt;if(uiTimer>.1){sync();uiTimer=0}if(!tutorialActive&&!ended&&(game.state==='victory'||game.state==='defeat')){ended=true;let win=game.state==='victory';if(win){let stars=game.stars();if(currentMode){progress.modeWins=progress.modeWins||{};progress.modeWins[currentMode]=true}else progress.stars[game.level.id]=Math.max(progress.stars[game.level.id]||0,stars);save();$('modalIcon').textContent='★'.repeat(stars)}else $('modalIcon').textContent='✧';$('modalTitle').textContent=win?'守护成功':currentMode==='endless'?'守望结束':'结界破碎';$('modalText').textContent=currentMode==='endless'?'本次守住 '+game.waveIndex+' 波 · 历史最高 '+(progress.endlessBest||0)+' 波':win?'你成功守住了星界圣所。':'黑暗暂时占据了森林，调整阵容再试一次。';$('modalMain').textContent=win&&!currentMode&&levelIndex<C.LEVELS.length-1?'前往下一战场':'再次挑战';$('modal').classList.remove('hidden')}}else last=0;requestAnimationFrame(frame)}renderLevels();renderModes();requestAnimationFrame(frame);
})();

