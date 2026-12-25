(function(root){'use strict';const C=root.CastleCfg;
const source=C.LEVELS.slice();
const modeWaves=source.map(l=>l.waves.map(w=>w.map(g=>({...g}))));
const extras=[
 ['迷雾边境',0,'mirrorX','迷雾遮蔽道路，留意入口与圣所的位置。'],
 ['流沙回廊',1,'mirrorX','穿越古老遗迹，布置交叉火力迎击突袭。'],
 ['凛冬之环',2,'mirrorY','冰封回廊中的长途防线，利用减速争取时间。'],
 ['灰烬深渊',3,'mirrorX','熔岩深处的敌人不断涌来，准备好范围攻击。'],
 ['星辉密林',0,'mirrorY','反向路线改变了射程覆盖，重新规划防线。'],
 ['失落神殿',1,'mirrorY','守住沙海尽头的遗迹，迎接密集的混合敌军。'],
 ['极光堡垒',2,'mirrorX','长线防守考验升级节奏与魔法支援。'],
 ['终焉之门',3,'mirrorY','最后的防线，战争领主将与精锐部队一同到来。']
];
function flip(points,which){return points.map(([x,y])=>which==='mirrorX'?[1-x,y]:[x,1-y])}
extras.forEach(([name,base,flipType,desc],i)=>{const b=source[base],n=i+4;let level={...b,id:'lv'+(n+1),name,desc,difficulty:Math.min(5,2+Math.floor(i/2)),difficultyText:i<2?'进阶':i<6?'精英':'史诗',gold:Math.round(b.gold*(1.12+i*.025)),hpMul:(b.hpMul||1)*(1.08+i*.035),path:flip(b.path,flipType),plots:flip(b.plots,flipType),waves:b.waves.map(w=>w.map(g=>({...g,n:Math.max(1,Math.round(g.n*(1.04+i*.025)))})))};C.LEVELS.push(level)});
// 用同一条细分曲线驱动行走和绘制，避免贴图与碰撞路径分离。
function naturalPath(path){
 const points=path.map(p=>({x:p[0]*960,y:p[1]*600})),out=[points[0]];
 function dist(a,b){return Math.hypot(a.x-b.x,a.y-b.y)}
 function along(a,b,d){let t=d/dist(a,b);return {x:a.x+(b.x-a.x)*t,y:a.y+(b.y-a.y)*t}}
 function segment(a,b,seed){let len=dist(a,b),count=Math.max(1,Math.ceil(len/14)),nx=-(b.y-a.y)/len,ny=(b.x-a.x)/len;for(let j=1;j<=count;j++){let t=j/count,wiggle=Math.sin(Math.PI*t)*Math.sin(t*Math.PI*2+seed*1.37)*Math.min(11,len*.045);out.push({x:a.x+(b.x-a.x)*t+nx*wiggle,y:a.y+(b.y-a.y)*t+ny*wiggle})}}
 let prev=points[0];for(let i=1;i<points.length-1;i++){let a=points[i-1],b=points[i],c=points[i+1],cut=Math.min(42,dist(a,b)*.24,dist(b,c)*.24),entry=along(b,a,cut),exit=along(b,c,cut);segment(prev,entry,i);for(let j=1;j<=10;j++){let t=j/10,u=1-t;out.push({x:u*u*entry.x+2*u*t*b.x+t*t*exit.x,y:u*u*entry.y+2*u*t*b.y+t*t*exit.y})}prev=exit}segment(prev,points[points.length-1],points.length);return out.map(p=>[p.x/960,p.y/600])
}
C.LEVELS.forEach(l=>{l.path=naturalPath(l.path);l.plots=separatePlots(l)});
// 将法阵放在建筑外形之外，同时尽量保留原本覆盖道路的位置。
function separatePlots(level){
 const scale=Math.sqrt(960*600/(375*600)), path=level.path.map(p=>({x:p[0]*960,y:p[1]*600})),first=path[0],last=path[path.length-1];
 function rect(x,y,w,h,base){return {l:x-w/2,r:x+w/2,t:y+base-h,b:y+base}}
 function overlaps(a,b){return a.l<b.r+5&&a.r>b.l-5&&a.t<b.b+5&&a.b>b.t-5}
 const structures=[rect(first.x,first.y,67*scale,76*scale,16*scale),rect(last.x,last.y,78*scale,80*scale,15*scale)];
 function roadDistance(x,y){let best=Infinity;for(let i=1;i<path.length;i++){let a=path[i-1],b=path[i],dx=b.x-a.x,dy=b.y-a.y,k=Math.max(0,Math.min(1,((x-a.x)*dx+(y-a.y)*dy)/(dx*dx+dy*dy||1)));best=Math.min(best,Math.hypot(x-a.x-k*dx,y-a.y-k*dy))}return best}
 let placed=[];return level.plots.map(p=>{let ox=p[0]*960,oy=p[1]*600,best=null;for(let dx=-160;dx<=160;dx+=10)for(let dy=-140;dy<=140;dy+=10){let x=ox+dx,y=oy+dy;if(x<50||x>910||y<95||y>565)continue;let r=rect(x,y,57*scale,67*scale,10*scale);if(structures.some(q=>overlaps(r,q))||placed.some(q=>overlaps(r,q.rect)))continue;let d=roadDistance(x,y);if(d<23*scale)continue;let score=dx*dx+dy*dy+Math.max(0,45-d)**2*3;if(!best||score<best.score)best={x,y,rect:r,score}}if(!best){best={x:ox,y:oy,rect:rect(ox,oy,57*scale,67*scale,10*scale)}}placed.push(best);return [best.x/960,best.y/600]});
} 
// 每十关一个章节：重复使用经过间距检查的地形，变换怪物组合与战场规则。
C.ENEMIES.slime={key:'slime',name:'翡翠史莱姆',hp:46,speed:48,armor:0,reward:7,leak:1,radius:10,color:'#55b971',dark:'#196b4b',eye:'#143426'};
C.ENEMIES.skeleton={key:'skeleton',name:'遗迹骷髅兵',hp:95,speed:65,armor:.18,reward:12,leak:1,radius:11,color:'#ddd7bb',dark:'#776d5b',eye:'#a2dcff'};
const unlocks=[['slime',1],['grunt',3],['runner',8],['skeleton',15],['orc',22],['bat',30],['brute',42],['boss',55]];
const rules=[
 {id:'standard',name:'标准守卫',desc:'常规防守，灵活布置防线。'},
 {id:'swift',name:'疾风来袭',desc:'敌人移动速度提高 20%。'},
 {id:'bounty',name:'赏金契约',desc:'击败敌人获得额外 30% 星币。'},
 {id:'tide',name:'魔力潮汐',desc:'两个魔法技能冷却缩短 30%。'},
 {id:'armor',name:'钢铁军团',desc:'敌人额外获得 15% 护甲，法术可以破甲。'},
 {id:'scarcity',name:'物资紧缺',desc:'初始星币减少 15%，波次奖励增加 30%。'},
 {id:'reinforced',name:'精英军团',desc:'巨怪和首领生命提高 35%。'},
 {id:'no_cannon',name:'精灵盟约',desc:'本关无法建造炮塔，但初始星币额外增加。'},
 {id:'fast_prep',name:'紧急备战',desc:'波次间准备时间缩短为 6 秒。'},
 {id:'blessed',name:'结界赐福',desc:'结界额外获得 5 点生命，守住防线。'}
];
const chapters=['翡翠边境','迷雾森林','流沙遗迹','远古神殿','极地冰原','霜寒要塞','灰烬火山','熔岩魔境','星界裂隙','终焉圣战'];
const suffix=['前哨','幽径','古道','岔路','哨站','秘境','回廊','险境','堡垒','守望之战'];
const firstTwelve=C.LEVELS.slice();
function storyWaves(stage){let count=7+Math.min(4,Math.floor((stage-1)/25)),pool=unlocks.filter(([key,n])=>n<=stage&&key!=='boss').map(([key])=>key),intro=unlocks.find(([key,n])=>n===stage),waves=[];for(let w=0;w<count;w++){let tier=Math.min(pool.length-1,Math.floor(w*pool.length/count)),primary=pool[(tier+stage+w)%Math.max(1,tier+1)];let group=[{t:primary,n:Math.min(17,5+Math.floor(w*.65)+Math.floor(stage/35)),gap:Math.max(.38,.82-w*.025)}];if(w>=2&&pool.length>1)group.push({t:pool[(stage+w*3)%pool.length],n:Math.min(11,2+Math.floor(w*.45)+Math.floor(stage/50)),gap:.75,at:3});if(w===1&&intro)group.push({t:intro[0],n:intro[0]==='boss'?1:2,gap:1.3,at:5});if(w===count-1&&stage>=55&&stage%5===0)group.push({t:'boss',n:1,gap:2,at:4});waves.push(group)}return waves}
for(let i=0;i<100;i++){let n=i+1,base=firstTwelve[i%firstTwelve.length],chapter=Math.floor(i/10),rule=rules[i<2?0:1+(i-2)%9],level=i<12?C.LEVELS[i]:{...base,id:'lv'+n,path:base.path.map(p=>p.slice()),plots:base.plots.map(p=>p.slice())};if(i>=12){level.name=chapters[chapter]+' · '+suffix[i%10];C.LEVELS.push(level)}level.chapter=chapter;level.rule=rule;level.waves=storyWaves(n);level.hpMul=.92+Math.min(1.0,(n-1)*.0105);level.hpGrowth=.07;level.costMul=1;level.gold=Math.round(230+Math.min(180,n*1.8)+(rule.id==='no_cannon'?50:0));level.lives=20+(rule.id==='blessed'?5:0);level.difficultyText=n<=10?'入门':n<=30?'进阶':n<=60?'精英':n<=90?'史诗':'传奇';let introduced=unlocks.find(([key,at])=>at===n);level.desc=rule.name+'：'+rule.desc+(introduced?' 新敌人：'+C.ENEMIES[introduced[0]].name+'。':'');}
function applyRules(game){let rule=game.level.rule;if(!rule)return;let id=rule.id;if(id==='scarcity'){game.gold=Math.round(game.gold*.85);let f=game.waveReward.bind(game);game.waveReward=i=>Math.round(f(i)*1.3)}if(id==='tide'){game.skills.meteor.cdMax*=.7;game.skills.freeze.cdMax*=.7}if(id==='fast_prep'){let f=game.onWaveCleared.bind(game);game.onWaveCleared=()=>{f();if(game.state==='playing')game.prepRemaining=6}}if(id==='bounty'){let f=game.onKill.bind(game);game.onKill=(enemy,tower)=>{f(enemy,tower);let extra=Math.round(enemy.cfg.reward*.3);game.gold+=extra;game.stats.goldEarned+=extra}}if(['swift','armor','reinforced'].includes(id)){let f=game.spawnEnemy.bind(game);game.spawnEnemy=(type,hp)=>{let before=game.enemies.length;f(type,hp);if(game.enemies.length===before)return;let e=game.enemies[game.enemies.length-1];if(id==='swift')e.speed*=1.2;if(id==='armor')e.cfg={...e.cfg,armor:Math.min(.8,(e.cfg.armor||0)+.15)};if(id==='reinforced'&&(type==='brute'||type==='boss')){e.hp=Math.round(e.hp*1.35);e.maxHp=e.hp}}}}
function generatedWave(n){let wave=[{t:n<5?'grunt':n%3===0?'orc':'runner',n:Math.min(32,6+Math.floor(n*.8)),gap:Math.max(.3,.72-n*.008)}];if(n>=3)wave.push({t:n%2?'bat':'grunt',n:Math.min(24,3+Math.floor(n*.5)),gap:.55,at:3});if(n>=6)wave.push({t:'orc',n:Math.min(20,2+Math.floor(n/3)),gap:.85,at:5});if(n>=10)wave.push({t:'brute',n:Math.min(8,1+Math.floor(n/10)),gap:2,at:7});if(n%5===0)wave.push({t:'boss',n:Math.min(4,1+Math.floor(n/25)),gap:7,at:10});return wave}
const modes=[{id:'endless',name:'无尽守望',tag:'生存模式',desc:'敌人会持续增强，每 5 波出现首领；挑战最高守住波次。',base:0,gold:260,lives:20},{id:'arcane',name:'秘法试炼',tag:'限定阵容',desc:'只能建造秘法塔与寒霜塔，技能冷却缩短；守住 10 波。',base:0,gold:320,lives:20},{id:'rush',name:'疾风突袭',tag:'速度挑战',desc:'敌人移动速度提高 35%，初始星币增加；守住 12 波。',base:1,gold:330,lives:20}];
function makeMode(id){let m=modes.find(x=>x.id===id),b=source[m.base],l={...b,rule:null,id:'mode-'+id,name:m.name,desc:m.desc,mode:id,gold:m.gold,lives:m.lives,path:b.path.map(p=>p.slice()),plots:b.plots.map(p=>p.slice()),waves:modeWaves[m.base].map(w=>w.map(g=>({...g})))};if(id==='endless'){l.waves=Array.from({length:12},(_,i)=>generatedWave(i+1));l.hpMul=1;l.hpGrowth=.11;l.costMul=1}if(id==='arcane'){l.hpMul=.92;l.costMul=1}if(id==='rush'){l.hpMul=1.05;l.costMul=1}return l}
function extendEndless(game){if(game.level.mode!=='endless'||game.waveIndex<game.totalWaves-3)return;let count=game.level.waves.length;for(let i=1;i<=10;i++)game.level.waves.push(generatedWave(count+i));game.totalWaves=game.level.waves.length}
root.CastleExpansion={modes,makeMode,extendEndless,generatedWave,applyRules,unlocks,rules,chapters};
})(window);
