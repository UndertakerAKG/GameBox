(function(root){'use strict';const C=root.CastleCfg;
const source=C.LEVELS.slice();
const modeWaves=source.map(l=>l.waves.map(w=>w.map(g=>({...g}))));
function naturalPath(path){
 const points=path.map(p=>({x:p[0]*960,y:p[1]*600})),out=[points[0]];
 function dist(a,b){return Math.hypot(a.x-b.x,a.y-b.y)}
 function along(a,b,d){let t=d/dist(a,b);return {x:a.x+(b.x-a.x)*t,y:a.y+(b.y-a.y)*t}}
 function segment(a,b,seed){let len=dist(a,b),count=Math.max(1,Math.ceil(len/14)),nx=-(b.y-a.y)/len,ny=(b.x-a.x)/len;for(let j=1;j<=count;j++){let t=j/count,wiggle=Math.sin(Math.PI*t)*Math.sin(t*Math.PI*2+seed*1.37)*Math.min(11,len*.045);out.push({x:a.x+(b.x-a.x)*t+nx*wiggle,y:a.y+(b.y-a.y)*t+ny*wiggle})}}
 let prev=points[0];for(let i=1;i<points.length-1;i++){let a=points[i-1],b=points[i],c=points[i+1],cut=Math.min(104,dist(a,b)*.43,dist(b,c)*.43),entry=along(b,a,cut),exit=along(b,c,cut);segment(prev,entry,i);for(let j=1;j<=10;j++){let t=j/10,u=1-t;out.push({x:u*u*entry.x+2*u*t*b.x+t*t*exit.x,y:u*u*entry.y+2*u*t*b.y+t*t*exit.y})}prev=exit}segment(prev,points[points.length-1],points.length);return out.map(p=>[p.x/960,p.y/600])
}
C.ENEMIES.slime={key:'slime',name:'翡翠史莱姆',hp:46,speed:48,armor:0,reward:7,leak:1,radius:10,color:'#55b971',dark:'#196b4b',eye:'#143426'};
C.ENEMIES.skeleton={key:'skeleton',name:'遗迹骷髅兵',hp:95,speed:65,armor:.18,reward:12,leak:1,radius:11,color:'#ddd7bb',dark:'#776d5b',eye:'#a2dcff'};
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
const chapters=['翡翠森林','日蚀沙海','极光冰原','赤焰火山','幽魂墓园','珊瑚浅海','蒸汽工坊','云上神殿','红枫夜庭','星河终境'];
const tracks=['grass','desert','snow','lava','grass','desert','lava','snow','grass','lava'];
const relics=['古门','花树','方尖碑','晶簇','熔岩井','浮空岛'];
const landmarks=[[1,0,1,3,0,1,0,5,3,1],[2,0,4,2,0,3,2,4,0,5],[3,0,5,3,1,3,0,2,5,3],[4,2,0,4,3,4,2,0,4,5],[0,1,3,0,2,1,5,3,4,0],[3,5,0,2,1,3,5,0,2,5],[2,4,3,0,4,2,5,3,4,2],[5,0,1,2,3,5,1,0,2,5],[1,0,4,1,2,0,3,1,5,0],[3,2,5,0,4,3,1,2,5,5]];
const times=['晨曦','薄雾','残月','流光','暮色','幻影','双星','风暴','破晓','永恒'];
const order=root.Legion.order;
const unlocks=order.map((key,i)=>[key,i*2+1]);
function storyWaves(n){
 const latest=Math.floor((n-1)/2), newest=order[latest], count=7+Math.floor((n-1)/25);
 const pool=order.slice(0,latest+1).filter(k=>!C.ENEMIES[k].boss&&k!=='brute');
 const waves=[];
 for(let w=0;w<count;w++){
  const groups=[],last=w===count-1;
  const add=(key,num,gap,at,power=1)=>groups.push({t:key,n:num,gap,at,power});
  const key=w<2&&n>18?['slime','grunt','m0'][(w+n)%3]:pool[(n*3+w*7)%pool.length], alt=pool[Math.max(0,pool.length-1-(n+w)%Math.min(6,pool.length))];
  const amount=(n>4&&n<35?8:6)+Math.floor(n/40)+w;
  const gap=.94-Math.min(.32,n*.0015+w*.022);
  // 新成员先登场，再让护卫加入，整章最后一波有强化首领。
  if(w===1||last||w===4){
    const heavy=C.ENEMIES[newest].boss||newest==='brute';
    const elite=last&&n%10===0;
    if(!heavy||last||w===4&&newest!=='boss')add(newest,heavy||elite?1:2+Math.floor(w/2),1.2,1.7,elite&&!heavy?4:1);
  }
  add(key,Math.max(4,Math.round(amount*(w%3===2?.65:1))),gap,0);
  if(w>=2)add(alt,2+Math.floor(w*.4),w%3===2?.36:.74,w%3===1?4:2);
  if(n>=25&&w>=6)add(pool[(w+n)%pool.length],2+Math.floor(n/32),.56,6);
  if(n>=51&&w===count-2)add('brute',1+Math.floor(n/80),2,2);
  if(n>=71&&n%10===0&&n<100&&last)add('boss',1,1,8);
  if([57,69,71,75,79,82,91,93,98].includes(n)&&w>=2)for(const g of groups){g.gap*=1.17;if(g.n>5)g.n-=2}
  if(n===69)groups.forEach((g,j)=>{if(j)g.at+=4;g.gap*=1.22});
  if(n===69&&w===3)groups[0].t='m24';
  if(n===69&&last)groups.forEach(g=>g.at*=1.45);
  if(n>2&&n<=10&&last)add(newest,1,1,4,7);
  if(n>=20&&w===0&&n%2===0)add(pool.at(-1),1,1,4.6);
  waves.push(groups);
 }
 return waves;
}
function norm([x,y]){return [x/960,y/600]}
C.LEVELS.length=0;
root.CampaignAtlas.forEach((layout,i)=>{
 const n=i+1,chapter=Math.floor(i/10),slot=i%10,rule=rules[i<2?0:1+(i-2)%9];
 const power=1+.018*i, name=chapters[chapter]+' · '+times[slot]+relics[landmarks[chapter][slot]];
 const level={id:'lv'+n,n,chapter,name,rule,theme:tracks[chapter],land:layout.land,relic:landmarks[chapter][slot],
  path:naturalPath(layout.nodes.map(norm)),plots:layout.plots.map(norm),waves:storyWaves(n),
  power,hpMul:power*(1.02+.001*i),hpGrowth:.1+i*.0002,costMul:1,
  gold:({16:70,57:160,69:270,71:80,91:120,93:180,98:110}[n]||0)+([57,69,71,75,79,82,91,93,98].includes(n)?355:285)+Math.floor(i*1.8)+(rule.id==='no_cannon'?50:0),lives:15+(rule.id==='blessed'?5:0),
  difficultyText:n<=10?'入门':n<=30?'进阶':n<=60?'精英':n<=90?'史诗':'传奇',
  desc:rule.name+' · '+rule.desc};
 C.LEVELS.push(level);
});

function applyRules(game){let rule=game.level.rule;if(!rule)return;let id=rule.id;if(id==='scarcity'){game.gold=Math.round(game.gold*.85);let f=game.waveReward.bind(game);game.waveReward=i=>Math.round(f(i)*1.3)}if(id==='tide'){game.skills.meteor.cdMax*=.7;game.skills.freeze.cdMax*=.7}if(id==='fast_prep'){let f=game.onWaveCleared.bind(game);game.onWaveCleared=()=>{f();if(game.state==='playing')game.prepRemaining=6}}if(id==='bounty'){let f=game.onKill.bind(game);game.onKill=(enemy,tower)=>{f(enemy,tower);let extra=Math.round(enemy.cfg.reward*.3);game.gold+=extra;game.stats.goldEarned+=extra}}if(['swift','armor','reinforced'].includes(id)){let f=game.spawnEnemy.bind(game);game.spawnEnemy=(type,hp)=>{let before=game.enemies.length;f(type,hp);if(game.enemies.length===before)return;let e=game.enemies[game.enemies.length-1];if(id==='swift')e.speed*=1.2;if(id==='armor')e.cfg={...e.cfg,armor:Math.min(.8,(e.cfg.armor||0)+.15)};if(id==='reinforced'&&(type==='brute'||e.cfg.boss)){e.hp=Math.round(e.hp*1.35);e.maxHp=e.hp}}}}
function generatedWave(n){let wave=[{t:n<5?'grunt':n%3===0?'orc':'runner',n:Math.min(32,6+Math.floor(n*.8)),gap:Math.max(.3,.72-n*.008)}];if(n>=3)wave.push({t:n%2?'bat':'grunt',n:Math.min(24,3+Math.floor(n*.5)),gap:.55,at:3});if(n>=6)wave.push({t:'orc',n:Math.min(20,2+Math.floor(n/3)),gap:.85,at:5});if(n>=10)wave.push({t:'brute',n:Math.min(8,1+Math.floor(n/10)),gap:2,at:7});if(n%5===0)wave.push({t:'boss',n:Math.min(4,1+Math.floor(n/25)),gap:7,at:10});return wave}
const modes=[{id:'endless',name:'无尽守望',tag:'生存模式',desc:'敌人会持续增强，每 5 波出现首领；挑战最高守住波次。',base:0,gold:260,lives:20},{id:'arcane',name:'秘法试炼',tag:'限定阵容',desc:'只能建造秘法塔与寒霜塔，技能冷却缩短；守住 10 波。',base:0,gold:320,lives:20},{id:'rush',name:'疾风突袭',tag:'速度挑战',desc:'敌人移动速度提高 35%，初始星币增加；守住 12 波。',base:1,gold:330,lives:20}];
function makeMode(id){let m=modes.find(x=>x.id===id),b=C.LEVELS[m.base],l={...b,rule:null,n:0,power:1,id:'mode-'+id,name:m.name,desc:m.desc,mode:id,gold:m.gold,lives:m.lives,path:b.path.map(p=>p.slice()),plots:b.plots.map(p=>p.slice()),waves:modeWaves[m.base].map(w=>w.map(g=>({...g})))};if(id==='endless'){l.waves=Array.from({length:12},(_,i)=>generatedWave(i+1));l.hpMul=1;l.hpGrowth=.11;l.costMul=1}if(id==='arcane'){l.hpMul=.92;l.costMul=1}if(id==='rush'){l.hpMul=1.05;l.costMul=1}return l}
function extendEndless(game){if(game.level.mode!=='endless'||game.waveIndex<game.totalWaves-3)return;let count=game.level.waves.length;for(let i=1;i<=10;i++)game.level.waves.push(generatedWave(count+i));game.totalWaves=game.level.waves.length}
root.CastleExpansion={modes,makeMode,extendEndless,generatedWave,applyRules,unlocks,rules,chapters};
})(window);







