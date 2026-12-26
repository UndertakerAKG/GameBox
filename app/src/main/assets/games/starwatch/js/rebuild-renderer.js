(function(root){'use strict';
class Renderer{
 constructor(canvas){this.canvas=canvas;this.c=canvas.getContext('2d');this.images={};['enchanted-forest','desert','snow','lava'].forEach(n=>{let im=new Image();im.src='assets/'+n+'.jpg';this.images[n]=im;});['tower-arrow','tower-cannon','tower-mage','tower-frost','enemy-goblin','enemy-orc','enemy-gargoyle','enemy-demon','enemy-runner','enemy-brute','enemy-skeleton','enemy-slime','portal','castle'].forEach(n=>{let im=new Image();im.src='assets/'+n+'.png';this.images[n]=im;});
  for(const n of [...Object.keys(root.Legion.info).map(k=>'enemy-'+k),...Array.from({length:6},(_,i)=>['land'+(i+4),'relic'+i]).flat()]){
   const im=this.images[n]=new Image();im.src='assets/'+n+'.webp';
  }
 }
 terrain(g){
  const l=g.level, bg=this.images[l.chapter>=4?'land'+l.chapter:l.theme==='grass'?'enchanted-forest':l.theme], relic=this.images['relic'+l.relic];
  if(this.backgroundGame!==g&&bg.naturalWidth&&relic.naturalWidth){
   const layer=this.surface=document.createElement('canvas');layer.width=g.w;layer.height=g.h;
   const c=layer.getContext('2d'),slot=(l.n||1)-1;
   c.save();
   if(slot%2){c.translate(g.w,0);c.scale(-1,1)}
   c.filter=['brightness(1.1)','saturate(.62) brightness(1.14)','hue-rotate(24deg) brightness(.75)','saturate(1.3)','sepia(.25) brightness(.82)','hue-rotate(-25deg)','brightness(.95)','saturate(.72) brightness(.75)','brightness(1.14)','saturate(1.34)'][slot%10];
   c.drawImage(bg,0,0,g.w,g.h);c.restore();
   const light=c.createLinearGradient(0,0,g.w,430);
   light.addColorStop(0,['#ffcb663e','#c5fff55e','#5046cc54','#4dffff30','#ed694044','#ca63cd33','#7087ff26','#1a3e6088','#ffce9038','#e9af412b'][slot%10]);light.addColorStop(1,'#02182627');c.fillStyle=light;c.fillRect(0,0,g.w,g.h);
   l.land.forEach(([x,y],i)=>{
    const near=[g.castlePt,g.spawnPt,...g.plots].some(p=>Math.abs(p.x-x)<114&&p.y-y>0&&p.y-y<164);
    const d=near?52:i===0?115:i===1?77:48;
    c.save();c.shadowColor='#09162097';c.shadowBlur=9;c.shadowOffsetY=8;
    c.drawImage(relic,x-d/2,y-d/2,d,d);c.restore();
   });
   // 每一章的时段在地表留下不同的光影。
   c.save();
   const mode=slot%10;
   if(mode===1||mode===7){
    for(let j=0;j<14;j++){
     const x=(j*377+slot*59)%1060-50,y=(j*143+slot*16)%640;
     c.save();c.translate(x,y);c.rotate(-.32);c.scale(4,1);
     const mist=c.createRadialGradient(0,0,0,0,0,52);
     mist.addColorStop(0,mode===1?'#d3f7ff38':'#10113855');mist.addColorStop(1,'#a9c0c900');
     c.fillStyle=mist;c.fillRect(-52,-52,104,104);c.restore();
    }
   }
   if([0,3,4,8].includes(mode)){
    const x0=mode===4?780:70;
    c.globalCompositeOperation='screen';
    for(let j=0;j<9;j++){
     let x=x0+(j*123%339)-150;
     c.fillStyle=mode===4?'#fd93540d':'#ffe8b512';
     c.beginPath();c.moveTo(x,0);c.lineTo(x+25+j,0);c.lineTo(x+480,600);c.lineTo(x+350,600);c.fill();
    }
   }
   for(let i=0;i<90;i++){
    const x=(i*733+slot*77)%960,y=(i*i*17+slot*31)%600;
    c.fillStyle=mode===7?'#cef3ff88':mode===4?'#ffc291af':'#ffedb48f';
    c.beginPath();c.ellipse(x,y,1+i%3*.4,mode===7?13:1,0.6,0,2*Math.PI);c.fill();
   }
   if(mode===2||mode===6){
    c.shadowColor='#ffe992';c.shadowBlur=18;c.fillStyle='#ffedaa';
    c.font='bold 40px Georgia';c.fillText(mode===2?'☾':'✦ ✧',420,50);
   }
   c.restore();
   this.backgroundGame=g;
  }
  if(this.backgroundGame===g)this.c.drawImage(this.surface,0,0);
  else {this.c.fillStyle='#183737';this.c.fillRect(0,0,g.w,g.h)}
 }
 image(name,x,y,w,h){let i=this.images[name];if(i&&i.complete&&i.naturalWidth){let k=Math.min(w/i.naturalWidth,h/i.naturalHeight),dw=i.naturalWidth*k,dh=i.naturalHeight*k;this.c.drawImage(i,x-dw/2,y-dh,dw,dh);}}
 circle(x,y,r,fill,stroke,lw=1){let c=this.c;c.beginPath();c.arc(x,y,r,0,Math.PI*2);if(fill){c.fillStyle=fill;c.fill();}if(stroke){c.strokeStyle=stroke;c.lineWidth=lw;c.stroke();}}
 path(points,width,color){let c=this.c;c.beginPath();points.forEach((p,i)=>i?c.lineTo(p.x,p.y):c.moveTo(p.x,p.y));c.lineCap='round';c.lineJoin='round';c.lineWidth=width;c.strokeStyle=color;c.stroke();}
 draw(g,ui){let c=this.c,w=g.w,h=g.h,s=g.scale,t=g.time;c.clearRect(0,0,w,h);this.terrain(g);
 if(this.roadGame!==g)this.makeRoad(g);c.drawImage(this.roadLayer,0,0);
 for(const p of g.plots){if(p.tower)continue;let active=!!ui.build;let pulse=1+Math.sin(t*3)*.04;this.circle(p.x,p.y,24*s,'#102c29d9','#7b927c',2);this.circle(p.x,p.y,18*s*pulse,'#214c40c9',active?'#f7df9d':'#80bfb0',2);this.circle(p.x,p.y,13*s,null,active?'#f0d58a88':'#9dd8c155',1);c.save();c.translate(p.x,p.y);c.rotate(Math.PI/4);c.strokeStyle=active?'#fff0be':'#b4e0d1';c.lineWidth=2;c.strokeRect(-4,-4,8,8);c.restore();}
 if(g.selectedTowerId&&!ui.skill){let tower=g.getTower(g.selectedTowerId);if(tower)this.circle(tower.x,tower.y,tower.def.levels[tower.level].range*s,'#8cdbbd18','#b9edc77f',2)}
 const a=g.spawnPt,b=g.castlePt;c.save();c.shadowColor='#b46aff';c.shadowBlur=24;this.circle(a.x,a.y,16*s,'#7d46b58c');c.restore();this.image('portal',a.x,a.y+16*s,67*s,76*s);this.image('castle',b.x,b.y+15*s,78*s,80*s);
 let things=[...g.towers.map(v=>({y:v.y,kind:'tower',v})),...g.enemies.map(v=>({y:v.y,kind:'enemy',v}))].sort((a,b)=>a.y-b.y);for(let thing of things){if(thing.kind==='tower')this.tower(thing.v,g);else this.enemy(thing.v,g)}
 for(let p of g.projectiles){let color=p.kind==='magic'?'#d6a5ff':p.kind==='cannon'?'#ffc082':'#faebae';c.save();c.shadowColor=color;c.shadowBlur=15;this.circle(p.x,p.y,3.5*s,color);c.restore()}
 for(let e of g.effects){let alpha=Math.max(0,1-e.t/e.dur);if(e.kind==='lightning'){this.path([{x:e.x1,y:e.y1},{x:e.x2,y:e.y2}],3,'#dcc7ff');continue}let hot=e.kind==='boom'||e.kind==='meteor';let col=e.color||(hot?'255,169,91':'146,222,255');c.save();c.shadowColor=hot?'#ff9138':'#89eaff';c.shadowBlur=18;this.circle(e.x,e.y,Math.max(1,e.r*(.35+.65*(1-alpha))),`rgba(${col},${alpha*.13})`,`rgba(${col},${alpha*.9})`,3);c.restore();}
 for(let p of g.particles){c.globalAlpha=Math.max(0,1-p.t/p.dur);this.circle(p.x,p.y,Math.max(1,p.size),p.color)}c.globalAlpha=1;
 for(let f of g.floaters){c.globalAlpha=Math.max(0,1-f.t/f.dur);c.fillStyle=f.color||'#ffe8ac';c.font='bold 17px Microsoft YaHei';c.textAlign='center';c.fillText(f.text,f.x,f.y-f.t*24)}c.globalAlpha=1;
 if([1,4,5].includes(ui.practice)){
  const target=ui.practice===1?g.plots[0]:ui.practice===4?(g.enemies[0]||g.spawnPt):g.towers[0];
  if(target){
    const y=target.y-(ui.practice===5?33:ui.practice===4?12:0);
    const r=(ui.practice===5?54:ui.practice===4?38:45)+4*Math.sin(t*5);
    c.save();c.shadowColor='#ffcd52';c.shadowBlur=9;
    this.circle(target.x,y,r,null,'#ffdf7f',4);
    c.fillStyle='#ffe99d';c.beginPath();
    c.moveTo(target.x,y-r-4);c.lineTo(target.x-12,y-r-20);c.lineTo(target.x+12,y-r-20);c.fill();c.restore();
  }
 }
 if(ui.skill&&ui.aim){let sk=root.CastleCfg.SKILLS[ui.skill];this.circle(ui.aim.x,ui.aim.y,sk.radius*s,'#c6f5fa25',sk.color,2)} }
 makeRoad(g){
  this.roadGame=g;let layer=document.createElement('canvas');layer.width=g.w;layer.height=g.h;this.roadLayer=layer;let c=layer.getContext('2d'),s=g.scale, samples=[];
  for(let d=0;d<=g.pathLen;d+=5){let p=g.posAt(d),a=g.posAt(Math.max(0,d-3)),b=g.posAt(Math.min(g.pathLen,d+3)),len=Math.hypot(b.x-a.x,b.y-a.y)||1;samples.push({x:p.x,y:p.y,nx:-(b.y-a.y)/len,ny:(b.x-a.x)/len,d})}let end=g.posAt(g.pathLen);samples.push({...samples[samples.length-1],x:end.x,y:end.y,d:g.pathLen});
  let colors=[
 null,null,null,null,
 ['#30233c','#624d67','#8f7a89'],['#73583b','#b4894e','#deb678'],
 ['#251f22','#735338','#ac7951'],['#59617c','#af9362','#dbcbac'],
 ['#3c2228','#7e433d','#b87755'],['#292754','#554887','#8071bb']
 ][g.level.chapter]||{grass:['#39412c','#715a40','#957858'],desert:['#62452d','#98704a','#b78c60'],snow:['#536b75','#82929b','#a8b4b8'],lava:['#3c302c','#69504a','#886a5d']}[g.level.theme];
  function boundary(mult){c.beginPath();for(let side of [1,-1]){let arr=side===1?samples:[...samples].reverse();arr.forEach((p,i)=>{let n=(Math.sin(p.d*.025)*2.4+Math.sin(p.d*.081+side)*1.2+Math.cos(p.d*.16)*.8)*s;let width=(18.5*s+n)*mult;let x=p.x+p.nx*width*side,y=p.y+p.ny*width*side;if(side===1&&i===0)c.moveTo(x,y);else c.lineTo(x,y)})}c.closePath()}
  c.save();c.shadowColor='#091c14aa';c.shadowBlur=10*s;boundary(1.22);c.fillStyle=colors[0];c.fill();c.restore();boundary(1.06);c.fillStyle=colors[1];c.fill();boundary(.90);c.fillStyle=colors[2];c.fill();
  c.save();boundary(.93);c.clip();let seed=82631+(g.level.n||0)*101;function random(){seed=(seed*1664525+1013904223)>>>0;return seed/4294967296}for(let i=0;i<Math.floor(g.pathLen*1.2);i++){let p=samples[Math.floor(random()*samples.length)],offset=(random()-.5)*31*s,r=(.35+random()*2.1)*s;c.globalAlpha=.035+random()*.12;c.fillStyle=random()>.48?'#30251a':'#f9ddb0';c.beginPath();c.ellipse(p.x+p.nx*offset,p.y+p.ny*offset,r*(1+random()),r*.55,random()*6.28,0,Math.PI*2);c.fill()}c.globalAlpha=1;c.restore();
 }
 tower(t,g){let c=this.c,s=g.scale;c.save();c.fillStyle='#061a19aa';c.beginPath();c.ellipse(t.x,t.y+9*s,26*s,11*s,0,0,Math.PI*2);c.fill();let n='tower-'+t.key;this.image(n,t.x,t.y+10*s,57*s,67*s);if(t.flash>0){c.shadowColor='#fff1ab';c.shadowBlur=25;this.circle(t.x,t.y,25*s,null,'#fff1ab',2)}c.fillStyle='#ffdb81';c.font='bold '+Math.round(9*s)+'px sans-serif';c.textAlign='center';c.shadowColor='#10221d';c.shadowBlur=4;c.fillText('★'.repeat(t.level+1),t.x,t.y+22*s);if(t.tune)this.circle(t.x+21*s,t.y,8*s,'#127470','#73f6ee',2);if(t.tune){c.fillStyle='#fff';c.fillText(t.tune,t.x+21*s,t.y+3*s)}c.restore()}
 enemy(e,g){let c=this.c,s=g.scale;let type=({bat:'gargoyle',boss:'demon',grunt:'goblin',orc:'orc',runner:'runner',brute:'brute',skeleton:'skeleton',slime:'slime'})[e.type]||e.type;let size=(e.mini?23:e.cfg.boss?55:e.type==='brute'?44:35)*s;let bob=Math.sin(g.time*9+e.id)*2;c.save();c.fillStyle='#07171a99';c.beginPath();c.ellipse(e.x,e.y+7*s,size*.32,size*.12,0,0,Math.PI*2);c.fill();if(e.freezeUntil>g.time){c.shadowColor='#6fe8ff';c.shadowBlur=18}if(e.barrier>0||e.phase||e.boost>g.time)this.circle(e.x,e.y-size*.25,size*.56,'#8acbff26',e.phase?'#e988fd':e.barrier?'#5fe2ff':'#ffc264',2.5);if(e.phase)c.globalAlpha=.55;this.image('enemy-'+type,e.x,e.y+10*s+bob,size,size);c.globalAlpha=1;if(e.hp<e.maxHp||e.cfg.boss){let w=30*s;c.fillStyle='#0c171b';c.fillRect(e.x-w/2,e.y-size*.75,w,4*s);c.fillStyle=e.hp/e.maxHp>.4?'#8ae1a1':'#ec7c6e';c.fillRect(e.x-w/2,e.y-size*.75,w*Math.max(0,e.hp/e.maxHp),4*s)}c.restore()}
}
root.FantasyRenderer=Renderer})(window);
