(function(root){
'use strict';
const C=root.CastleCfg;
const traits={
  heal:['愈合之歌','每 4 秒为附近同伴恢复 8% 生命。','用陨星一并击中治疗者和身边的同伴。'],
  bark:['硬化','生命过半时，受到的物理伤害减半。','让秘法之塔先削去一半生命，再交给箭塔。'],
  sprint:['疾冲','每 4 秒向前冲刺 1 秒。','用寒霜禁锢拦下冲刺，在出口补一座箭塔。'],
  shield:['晶盾','出场时携带相当于 30% 生命的护盾。','提前破盾，让后段的塔直接攻击本体。'],
  fury:['狂暴','生命低于一半后移速提高 55%。','把寒霜之塔放在中后段，拦截受伤的敌人。'],
  ward:['法术屏障','受到的魔法伤害降低 45%。','用翡翠箭塔集火，地面敌人还可用炮塔。'],
  revive:['不灭','首次倒下时以 30% 生命复生一次。','在路线后半段预留火力，收割复生者。'],
  haste:['风鼓','每 4 秒让周围同伴加速 25%，持续 2 秒。','等队伍聚拢后，用寒霜禁锢抵消加速。'],
  frost:['冰脉','冻结和减速效果的持续时间缩短 70%。','减少对控制的依赖，多升级输出塔。'],
  regen:['再生','每秒恢复最大生命的 1.6%。','让两座塔的射程重叠，集中爆发。'],
  phase:['虚化','每 5 秒虚化 1 秒，所受伤害降低 70%。','等虚化的光环消散，再投下陨星。'],
  blink:['折跃','每 5 秒向前瞬移一小段路。','将防线延伸到转弯之后，别让它跳过所有火力。'],
  split:['分裂','死亡时分裂成两只小型分身，各有 20% 生命。','保留范围技能，一次覆盖两只分身。'],
  siphon:['迟滞','每 5 秒让最近的一座塔额外冷却 0.65 秒。','用两座或更多塔交叉覆盖道路。'],
  vault:['贪财','携带双倍赏金，越接近出口跑得越快。','在前半段击杀，尽早把赏金投入升级。'],
  guard:['守护结界','每 4 秒给附近同伴套上 12% 生命的薄盾。','塔群集中破盾，避免让它反复施法。']
};
// 名称、生命、移速、护甲、特性、飞行、精英
const rows=[
 ['赤伞巫师',64,54,0,'heal'],['荆棘树卫',136,40,12,'bark'],['金翅蜂后',82,79,0,'sprint',1],
 ['晶背蜗牛',142,36,20,'shield'],['烈尾沙蝎',100,63,18,'fury'],['碧鳞王蛇',88,81,5,'ward'],['沙墓法老',126,45,18,'revive'],['黄金沙灵',125,53,5,'haste',1],
 ['雪山巨猿',185,43,15,'frost'],['紫晶冰蛾',76,89,0,'phase',1],['霜牙海象',212,39,32,'shield'],['极光灵鹿',106,71,4,'heal'],
 ['熔火蜥蜴',110,74,9,'regen'],['不死火凰',92,76,0,'revive',1],['黑曜岩魔',230,36,42,'bark'],['狱焰魔颅',91,78,8,'blink',1],
 ['幽冥新娘',102,60,0,'phase',1],['深渊魔眼',124,53,5,'siphon',1],['贪欲宝箱',139,58,26,'vault'],['收魂使者',172,54,18,'haste'],
 ['红礁巨蟹',170,47,40,'fury'],['雷光水母',85,76,0,'split',1],['怒潮鲨卫',132,69,20,'sprint'],['碧海玄龟',242,33,38,'guard'],
 ['发条蜘蛛',102,79,19,'split'],['巡空旋翼',82,94,8,'sprint',1],['蒸汽铁卫',195,46,35,'siphon'],['黄铜狮王',196,52,18,'ward'],
 ['雷暴渡鸦',89,87,0,'blink',1],['云海白羊',144,53,12,'shield'],['闪电精魂',94,91,5,'haste'],['风羽猎手',105,78,8,'ward',1],
 ['赤影刺客',94,92,10,'blink'],['夜行幽豹',107,85,6,'phase'],['鸦面医师',141,50,10,'heal'],['暮夜魔君',310,48,20,'revive',1,1],
 ['裂星晶核',158,61,18,'split',1],['日耀祭司',168,55,10,'guard'],['银月女巫',126,70,8,'siphon'],['蚀界黑洞',187,51,15,'phase',1],['三首毒龙',370,42,25,'regen',0,1],['永夜星龙',860,39,22,'fury',1,1]
];
const info={};
rows.forEach(([name,hp,speed,armor,trait,fly,boss],i)=>{
 const key='m'+i;
 C.ENEMIES[key]={key,name,hp,speed,armor:armor/100,trait,fly:!!fly,boss:!!boss,
 reward:(boss?36:Math.round(5+hp/24))*(trait==='vault'?2:1),leak:boss?8:hp>=150?2:1,radius:boss?21:12,color:['#f8ad68','#b1ee86','#87ccfa','#e6b2ff'][i%4]};
 info[key]=[key,...traits[trait]];
});
const order=rows.map((_,i)=>'m'+i);
for(const [at,key] of [[0,'slime'],[1,'grunt'],[10,'runner'],[15,'orc'],[20,'skeleton'],[25,'brute'],[30,'bat'],[35,'boss']])order.splice(at,0,key);
function pulse(g,e,color,r=45){
 g.effects.push({kind:'pulse',x:e.x,y:e.y,r:r*g.scale,t:0,dur:.5,color});
}
function update(g,e,dt){
 const a=e.cfg.trait;
 e.speed=e.baseSpeed*(e.boost>g.time?1.25:1);
 if(!a||e.freezeUntil>g.time)return;
 e.age+=dt;
 e.phase=a==='phase'&&e.age%5>4;
 if(a==='regen')e.hp=Math.min(e.maxHp,e.hp+e.maxHp*.016*dt);
 if(a==='fury'&&e.hp<e.maxHp/2)e.speed*=1.55;
 if(a==='vault')e.speed*=1+g.progressOf(e)*.9;
 if(a==='sprint'&&e.age%4>3)e.speed*=1.85;
 if(e.age<e.nextCast)return;
 e.nextCast+=['blink','siphon'].includes(a)?5:4;
 if(a==='blink'){pulse(g,e,'188,138,255');e.d+=58*g.scale}
 if(a==='siphon'){
  let t=g.towers.filter(t=>Math.hypot(t.x-e.x,t.y-e.y)<150*g.scale).sort((u,v)=>Math.hypot(e.x-u.x,e.y-u.y)-Math.hypot(e.x-v.x,e.y-v.y))[0];
  if(t){t.cd+=.65;pulse(g,t,'246,107,186')}
 }
 if(['heal','haste','guard'].includes(a)){
  pulse(g,e,a==='heal'?'111,255,122':a==='haste'?'255,191,77':'100,200,255',92);
  for(const f of g.enemies){
   if(f===e||f.dead||Math.hypot(f.x-e.x,f.y-e.y)>92*g.scale)continue;
   if(a==='heal')f.hp=Math.min(f.maxHp,f.hp+.08*f.maxHp);
   if(a==='haste')f.boost=g.time+2;
   if(a==='guard')f.barrier=Math.max(f.barrier,.12*f.maxHp);
  }
 }
}
function hit(g,e,dmg,kind){
 const a=e.cfg.trait;
 if(a==='bark'&&kind==='physical'&&e.hp>e.maxHp/2)dmg*=.5;
 if(a==='ward'&&kind==='magic')dmg*=.55;
 if(e.phase)dmg*=.3;
 const spent=Math.min(e.barrier,dmg);e.barrier-=spent;dmg-=spent;
 if(dmg>=e.hp&&a==='revive'&&!e.revived){
  e.revived=true;e.hp=e.maxHp*.3;pulse(g,e,'255,211,82');return 0;
 }
 return dmg;
}
function split(g,e){
 if(e.cfg.trait!=='split'||e.mini)return;
 for(const offset of [-26,0]){
  const child={...e,id:g.nextId++,hp:e.maxHp*.2,maxHp:e.maxHp*.2,dead:false,mini:true,barrier:0,
   d:Math.max(0,e.d+offset),cfg:{...e.cfg,reward:0,leak:1}};
  Object.assign(child,g.getEnemyPos(child));g.enemies.push(child);
 }
}
root.Legion={info,order,update,hit,split};
})(window);
