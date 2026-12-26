/* 城堡守卫战 - 对局引擎（纯 JS，不依赖 DOM，可在浏览器或 Node 中运行） */
(function (root, factory) {
  if (typeof module === 'object' && module.exports) module.exports = factory(require('./config.js'));
  else root.CastleEngine = factory(root.CastleCfg);
})(typeof self !== 'undefined' ? self : this, function (cfg) {
  'use strict';

  function d2(ax, ay, bx, by) {
    const dx = ax - bx;
    const dy = ay - by;
    return dx * dx + dy * dy;
  }

  function clamp(v, a, b) {
    return v < a ? a : (v > b ? b : v);
  }

  function rand(a, b) {
    return a + Math.random() * (b - a);
  }

  class Game {
    constructor(level) {
      this.level = level;
      this.w = 375;
      this.h = 600;
      this.scale = 1;
      this.path = [];
      this.pathLen = 0;
      this.segLen = [];
      this.segCum = [0];
      this.spawnPt = { x: 0, y: 0 };
      this.castlePt = { x: 0, y: 0 };
      this.flyLen = 1;
      this.plots = [];

      this.gold = level.gold;
      this.maxLives = level.lives;
      this.lives = level.lives;
      this.state = 'playing'; // playing | clearing | victory | defeat
      this.speed = 1;
      this.time = 0;
      this.nextId = 1;

      this.waveIndex = -1;
      this.totalWaves = level.waves.length;
      this.waveActive = false;
      this.waveElapsed = 0;
      this.prepRemaining = 0;
      this.spawnQueue = [];

      this.enemies = [];
      this.towers = [];
      this.projectiles = [];
      this.particles = [];
      this.floaters = [];
      this.effects = [];

      this.skills = {
        meteor: { cd: 0, cdMax: cfg.SKILLS.meteor.cd },
        freeze: { cd: 0, cdMax: cfg.SKILLS.freeze.cd },
      };

      this.stats = { kills: 0, goldEarned: 0, leaked: 0, towersBuilt: 0 };
      this.shake = 0;
      this.banner = null;
      this.endTimer = 0;
      this.selectedTowerId = 0;
      this.onEvent = null;

      this.setField(375, 600);
    }

    emit(name, data) {
      if (typeof this.onEvent === 'function') {
        try { this.onEvent(name, data || {}); } catch (e) { /* 音效等回调失败不影响对局 */ }
      }
    }

    setField(w, h) {
      const prevPathLen = this.pathLen || 0;
      const prevFlyLen = this.flyLen || 1;
      this.w = w;
      this.h = h;
      this.scale = Math.sqrt((w * h) / (375 * 600));

      const pts = this.level.path.map((p) => ({ x: p[0] * w, y: p[1] * h }));
      this.path = pts;
      this.segLen = [];
      this.segCum = [0];
      let acc = 0;
      for (let i = 1; i < pts.length; i++) {
        const len = Math.hypot(pts[i].x - pts[i - 1].x, pts[i].y - pts[i - 1].y);
        this.segLen.push(len);
        acc += len;
        this.segCum.push(acc);
      }
      this.pathLen = acc;
      this.spawnPt = { x: pts[0].x, y: pts[0].y };
      const last = pts[pts.length - 1];
      this.castlePt = { x: last.x, y: last.y };
      this.flyLen = Math.hypot(last.x - pts[0].x, last.y - pts[0].y) || 1;

      this.plots = this.level.plots.map((p, i) => ({ id: i, x: p[0] * w, y: p[1] * h, tower: null }));
      for (let i = 0; i < this.towers.length; i++) {
        const t = this.towers[i];
        const pl = this.plots[t.plot];
        if (pl) {
          pl.tower = t;
          t.x = pl.x;
          t.y = pl.y;
        }
      }
      if (prevPathLen > 0) {
        for (let i = 0; i < this.enemies.length; i++) {
          const e = this.enemies[i];
          e.d = (e.d / prevPathLen) * this.pathLen;
          const p = this.getEnemyPos(e);
          e.x = p.x;
          e.y = p.y;
        }
      }
    }

    // ---------- 路径 ----------

    posAt(d) {
      const pts = this.path;
      if (d <= 0) return { x: pts[0].x, y: pts[0].y };
      if (d >= this.pathLen) {
        const last = pts[pts.length - 1];
        return { x: last.x, y: last.y };
      }
      let lo = 0;
      let hi = this.segLen.length - 1;
      while (lo < hi) {
        const mid = (lo + hi) >> 1;
        if (this.segCum[mid + 1] < d) lo = mid + 1;
        else hi = mid;
      }
      const a = pts[lo];
      const b = pts[lo + 1];
      const t = (d - this.segCum[lo]) / this.segLen[lo];
      return { x: a.x + (b.x - a.x) * t, y: a.y + (b.y - a.y) * t };
    }

    progressPos(e, d) {
      return this.posAt(d);
    }

    getEnemyPos(e) {
      return this.progressPos(e, e.d);
    }

    progressOf(e) {
      return e.d / this.pathLen;
    }

    predictEnemyPos(e, dt) {
      let sp = e.speed;
      if (e.freezeUntil > this.time) sp = 0;
      else if (e.slowUntil > this.time) sp *= 1 - e.slowFactor;
      return this.progressPos(e, Math.min(e.d + sp * this.scale * dt, this.pathLen));
    }

    // ---------- 波次 ----------

    waveReward(i) {
      return Math.round((24 + i * 5) * (0.85 + this.level.hpMul * 0.15));
    }

    startWave() {
      this.waveIndex += 1;
      const wave = this.level.waves[this.waveIndex];
      if (!wave) return;
      const hpScale = this.level.hpMul * (1 + this.waveIndex * (this.level.hpGrowth || 0.1));
      const queue = [];
      let hasBoss = false;
      for (let g = 0; g < wave.length; g++) {
        const grp = wave[g];
        if (cfg.ENEMIES[grp.t].boss) hasBoss = true;
        for (let k = 0; k < grp.n; k++) {
          queue.push({ t: (grp.at || 0) + k * grp.gap, type: grp.t, hpScale:hpScale*(grp.power||1) });
        }
      }
      queue.sort((a, b) => a.t - b.t);
      this.spawnQueue = queue;
      this.waveElapsed = -0.5;
      this.waveActive = true;
      this.prepRemaining = 0;
      this.banner = {
        text: '第 ' + (this.waveIndex + 1) + ' 波',
        sub: hasBoss ? '首领来袭！' : '',
        t: 0,
      };
      if (hasBoss) this.emit('boss');
      this.emit('wave');
    }

    callNextWave() {
      if (this.state !== 'playing' || this.waveActive) return { ok: false, bonus: 0 };
      if (this.waveIndex + 1 >= this.totalWaves) return { ok: false, bonus: 0 };
      let bonus = 0;
      if (this.waveIndex >= 0 && this.prepRemaining > 0) {
        bonus = Math.floor(this.prepRemaining * cfg.EARLY_BONUS_PER_SEC);
        if (bonus > 0) {
          this.gold += bonus;
          this.stats.goldEarned += bonus;
          this.floaters.push({
            text: '提前召唤 +' + bonus,
            x: this.castlePt.x,
            y: this.castlePt.y - 44 * this.scale,
            t: 0, dur: 1.3, color: '#ffd54f', size: 15,
          });
        }
      }
      this.startWave();
      return { ok: true, bonus };
    }

    spawnEnemy(type, hpScale) {
      const c = cfg.ENEMIES[type];
      if (!c) return;
      const hp = Math.round(c.hp * hpScale);
      const e = {
        id: this.nextId++,
        type,
        cfg: c,
        hp,
        maxHp: hp,
        d: 0,
        x: this.spawnPt.x,
        y: this.spawnPt.y,
        fly: !!c.fly,
        speed: c.speed,
        slowUntil: 0,
        slowFactor: 0,
        freezeUntil: 0,
        burnUntil: 0,
        burnDps: 0,
        burnTick: 0.2,
        dead: false,
        leaked: false,
        hitFlash: 0,
      };
      e.age=0;
      e.nextCast=['blink','siphon'].includes(c.trait)?5:4;
      e.barrier=c.trait==='shield'?hp*.30:0;
      e.speed*=1+(this.level.n||0)*.0016;
      this.enemies.push(e);
    }

    // ---------- 经济 / 建造 ----------

    getTower(id) {
      for (let i = 0; i < this.towers.length; i++) {
        if (this.towers[i].id === id) return this.towers[i];
      }
      return null;
    }

    buildTower(plotIndex, key) {
      if (this.state !== 'playing') return { ok: false, reason: 'state' };
      const base=cfg.TOWERS[key];
      const def=base&&{...base,levels:base.levels.map(l=>({...l,rate:l.rate*(1+.045*(this.level.chapter||0)),dmg:+(l.dmg*(this.level.power||1)).toFixed(2)}))};
      const plot = this.plots[plotIndex];
      if (!def || !plot) return { ok: false, reason: 'invalid' };
      if (plot.tower) return { ok: false, reason: 'occupied' };
      const cost = cfg.towerBuildCost(key, this.level.costMul);
      if (this.gold < cost) return { ok: false, reason: 'gold' };
      this.gold -= cost;
      const tower = {
        id: this.nextId++,
        key,
        def,
        level: 0,
        plot: plotIndex,
        x: plot.x,
        y: plot.y,
        cd: 0,
        angle: -Math.PI / 2,
        recoil: 0,
        flash: 0,
        kills: 0,
        tune: 0, invested: cost,
      };
      this.towers.push(tower);
      plot.tower = tower;
      this.stats.towersBuilt += 1;
      this.spawnBurst(plot.x, plot.y, '#fff3c4', 10, 30, 110, 0.4, 3);
      this.effects.push({ kind: 'build', x: plot.x, y: plot.y, r: 22 * this.scale, t: 0, dur: 0.35 });
      this.emit('build');
      return { ok: true, tower };
    }

    upgradeTower(id) {
      if (this.state !== 'playing') return { ok: false, reason: 'state' };
      const t = this.getTower(id);
      if (!t) return { ok: false, reason: 'missing' };
      if (t.level >= cfg.MAX_LEVEL - 1) return { ok: false, reason: 'max' };
      const cost = t.def.levels[t.level + 1].cost;
      if (this.gold < cost) return { ok: false, reason: 'gold' };
      this.gold -= cost;
      t.level += 1;
      t.invested += cost;
      t.flash = 0.5;
      this.effects.push({ kind: 'upgrade', x: t.x, y: t.y, r: 34 * this.scale, t: 0, dur: 0.55 });
      this.spawnBurst(t.x, t.y, '#ffe082', 12, 40, 130, 0.5, 3);
      this.emit('upgrade');
      return { ok: true, tower: t };
    }

    tuneTower(id) {
      const t=this.getTower(id);
      if(!t||t.tune>=3||this.state!=='playing')return false;
      const cost=30+t.tune*15;
      if(this.gold<cost)return false;
      this.gold-=cost;t.invested+=cost;t.tune++;t.flash=.45;
      t.def.levels.forEach((lv,i)=>lv.dmg=+(cfg.TOWERS[t.key].levels[i].dmg*(this.level.power||1)*(1+t.tune*.08)).toFixed(2));
      return true;
    }

    sellTower(id) {
      if (this.state !== 'playing') return { ok: false, reason: 'state' };
      const t = this.getTower(id);
      if (!t) return { ok: false, reason: 'missing' };
      const value = Math.floor(t.invested * cfg.SELL_RATIO);
      this.gold += value;
      this.towers = this.towers.filter((x) => x.id !== id);
      if (this.plots[t.plot]) this.plots[t.plot].tower = null;
      if (this.selectedTowerId === id) this.selectedTowerId = 0;
      this.floaters.push({ text: '+' + value, x: t.x, y: t.y - 20 * this.scale, t: 0, dur: 0.9, color: '#ffe082', size: 14 });
      this.spawnBurst(t.x, t.y, '#ffe082', 8, 30, 100, 0.4, 3);
      this.emit('sell');
      return { ok: true, value };
    }

    // ---------- 技能 ----------

    castMeteor(x, y) {
      if (this.state !== 'playing') return false;
      const sk = this.skills.meteor;
      if (sk.cd > 0) return false;
      sk.cd = sk.cdMax;
      const R = cfg.SKILLS.meteor.radius * this.scale;
      const tx = clamp(x, 14, this.w - 14);
      const ty = clamp(y, 14, this.h - 14);
      this.effects.push({ kind: 'meteor', x: tx, y: ty, r: R, t: 0, dur: 0.48, done: false });
      this.emit('meteor');
      return true;
    }

    impactMeteor(eff) {
      const sk = cfg.SKILLS.meteor;
      const R = eff.r;
      for (let i = 0; i < this.enemies.length; i++) {
        const e = this.enemies[i];
        if (e.dead) continue;
        if (d2(e.x, e.y, eff.x, eff.y) <= R * R) {
          this.damage(e, sk.dmg, 'magic', null);
          if (!e.dead) {
            e.burnUntil = this.time + sk.burnDur;
            e.burnDps = sk.burnDps;
            e.burnTick = 0.2;
          }
        }
      }
      this.effects.push({ kind: 'boom', x: eff.x, y: eff.y, r: R, t: 0, dur: 0.55, big: true });
      this.spawnBurst(eff.x, eff.y, '#ff8a3d', 20, 60, 230, 0.55, 4.5);
      this.spawnBurst(eff.x, eff.y, '#ffe082', 12, 40, 160, 0.5, 3);
      this.shake = Math.max(this.shake, 0.42);
      this.emit('boom');
    }

    castFreeze(x, y) {
      if (this.state !== 'playing') return false;
      const sk = this.skills.freeze;
      if (sk.cd > 0) return false;
      sk.cd = sk.cdMax;
      const conf = cfg.SKILLS.freeze;
      const R = conf.radius * this.scale;
      for (let i = 0; i < this.enemies.length; i++) {
        const e = this.enemies[i];
        if (e.dead) continue;
        if (d2(e.x, e.y, x, y) <= R * R) {
          e.freezeUntil = Math.max(e.freezeUntil, this.time + conf.dur*(e.cfg.trait==="frost"?.3:1));
          this.damage(e, conf.dmg, 'magic', null);
        }
      }
      this.effects.push({ kind: 'freeze-ring', x, y, r: R, t: 0, dur: 0.6 });
      this.spawnBurst(x, y, '#b3e5fc', 16, 40, 160, 0.7, 3);
      this.floaters.push({ text: '冰封', x, y: y - 24 * this.scale, t: 0, dur: 0.9, color: '#b3e5fc', size: 15 });
      this.emit('freeze');
      return true;
    }

    // ---------- 伤害 ----------

    damage(e, amount, kind, tower) {
      if (!e || e.dead) return;
      let dmg = amount*(tower?1:(this.level.power||1));
      if (kind === 'physical') dmg *= 1 - (e.cfg.armor || 0);
      dmg=window.Legion.hit(this,e,dmg,kind);
      e.hp -= dmg;
      e.hitFlash = 0.12;
      if (e.hp <= 0) {
        e.hp = 0;
        e.dead = true;
        this.onKill(e, tower);
        window.Legion.split(this,e);
      }
    }

    onKill(e, tower) {
      if (this.level.training) {
        this.spawnBurst(e.x,e.y,e.cfg.color,6,20,70,.32,2);
        return;
      }
      const r = e.cfg.reward;
      this.gold += r;
      this.stats.goldEarned += r;
      this.stats.kills += 1;
      if (tower) tower.kills = (tower.kills || 0) + 1;
      this.floaters.push({
        text: '+' + r,
        x: e.x + rand(-6, 6),
        y: e.y - e.cfg.radius * this.scale - 6,
        t: 0, dur: 0.8, color: '#ffe082', size: e.cfg.boss ? 18 : 13,
      });
      const col = e.cfg.color;
      const n = e.cfg.boss ? 26 : (e.cfg.key === 'brute' ? 14 : 8);
      this.spawnBurst(e.x, e.y, col, n, 40, e.cfg.boss ? 240 : 150, 0.5, e.cfg.boss ? 4.5 : 3);
      if (e.cfg.boss) this.shake = Math.max(this.shake, 0.45);
    }

    leak(e) {
      e.dead = true;
      e.leaked = true;
      this.lives = Math.max(0, this.lives - e.cfg.leak);
      this.stats.leaked += 1;
      this.floaters.push({
        text: '-' + e.cfg.leak,
        x: this.castlePt.x + rand(-12, 12) * this.scale,
        y: this.castlePt.y - 42 * this.scale,
        t: 0, dur: 0.95, color: '#ff5252', size: 17,
      });
      this.shake = Math.max(this.shake, e.cfg.boss ? 0.6 : 0.2);
      this.spawnBurst(this.castlePt.x, this.castlePt.y, '#ff5252', 8, 40, 140, 0.4, 3);
      this.emit('leak');
      if (this.lives <= 0) {
        this.state = 'defeat';
        this.emit('defeat');
      }
    }

    // ---------- 帧更新 ----------

    update(dtRaw) {
      const dt = Math.min(Math.max(dtRaw, 0), 0.1);
      if (!(dt > 0)) return;
      let remaining = dt * this.speed;
      let guard = 0;
      while (remaining > 0.0001 && guard < 40) {
        const stepLen = Math.min(remaining, 0.04);
        this.step(stepLen);
        remaining -= stepLen;
        guard += 1;
        if (this.state === 'victory' || this.state === 'defeat') {
          if (remaining > 0.0001) this.updateFx(remaining);
          break;
        }
      }
    }

    step(dt) {
      this.time += dt;
      this.updateFx(dt);

      if (this.state === 'clearing') {
        this.endTimer -= dt;
        if (this.endTimer <= 0) {
          this.state = 'victory';
          this.emit('victory');
        }
        return;
      }
      if (this.state !== 'playing') return;

      this.skills.meteor.cd = Math.max(0, this.skills.meteor.cd - dt);
      this.skills.freeze.cd = Math.max(0, this.skills.freeze.cd - dt);

      if (!this.waveActive && this.waveIndex >= 0 && this.prepRemaining > 0) {
        this.prepRemaining -= dt;
        if (this.prepRemaining <= 0) {
          this.prepRemaining = 0;
          this.startWave();
        }
      }

      if (this.waveActive) {
        this.waveElapsed += dt;
        // 训练营只补充少量练习目标，不会因等待玩家操作而结算。
        if (this.level.training && !this.spawnQueue.length && this.enemies.length < 6) {
          this.spawnQueue.push({ t: this.waveElapsed + 1.1, type:'slime', hpScale:1 });
        }
        while (this.spawnQueue.length && this.spawnQueue[0].t <= this.waveElapsed) {
          const item = this.spawnQueue.shift();
          this.spawnEnemy(item.type, item.hpScale);
        }
      }

      this.updateEnemies(dt);
      if (this.state !== 'playing') return;
      this.updateTowers(dt);
      this.updateProjectiles(dt);
      if (this.state !== 'playing') return;

      if (!this.level.training && this.waveActive && this.spawnQueue.length === 0 && this.enemies.length === 0) {
        this.onWaveCleared();
      }
    }

    updateEnemies(dt) {
      const s = this.scale;
      for (let i = 0; i < this.enemies.length; i++) {
        const e = this.enemies[i];
        if (e.dead) continue;
        if(!e.baseSpeed)e.baseSpeed=e.speed;
        window.Legion.update(this,e,dt);
        if (e.hitFlash > 0) e.hitFlash = Math.max(0, e.hitFlash - dt);
        if (e.slowUntil <= this.time) e.slowFactor = 0;

        if (e.burnUntil > this.time) {
          e.burnTick -= dt;
          if (e.burnTick <= 0) {
            e.burnTick += 0.4;
            this.damage(e, e.burnDps * 0.4, 'magic', null);
            if (e.dead) continue;
          }
        }

        let sp = e.speed;
        if (e.freezeUntil > this.time) sp = 0;
        else if (e.slowUntil > this.time) sp *= 1 - e.slowFactor;
        e.d += sp * s * dt;

        if (e.d >= this.pathLen) {
          if (this.level.training) e.dead = true;
          else this.leak(e);
          if (this.state !== 'playing') break;
          continue;
        }
        const p = this.getEnemyPos(e);
        e.x = p.x;
        e.y = p.y;
      }
      this.enemies = this.enemies.filter((e) => !e.dead);
    }

    findTargets(t, lv, count) {
      const r = lv.range * this.scale;
      const r2 = r * r;
      const cands = [];
      for (let i = 0; i < this.enemies.length; i++) {
        const e = this.enemies[i];
        if (e.dead) continue;
        if (e.fly && !lv.hitsAir) continue;
        if (d2(e.x, e.y, t.x, t.y) <= r2) cands.push(e);
      }
      if (!cands.length) return [];
      cands.sort((a, b) => this.progressOf(b) - this.progressOf(a));
      if (count <= 1) return [cands[0]];
      return cands.slice(0, count);
    }

    updateTowers(dt) {
      const s = this.scale;
      for (let i = 0; i < this.towers.length; i++) {
        const t = this.towers[i];
        const lv = t.def.levels[t.level];
        if (t.recoil > 0) t.recoil = Math.max(0, t.recoil - dt);
        if (t.flash > 0) t.flash = Math.max(0, t.flash - dt);
        if (t.cd > 0) {
          t.cd -= dt;
          if (t.cd < 0) t.cd = 0;
        }
        if (t.cd > 0) continue;

        if (t.key === 'frost') {
          const r = lv.range * s;
          const r2 = r * r;
          let any = false;
          for (let j = 0; j < this.enemies.length; j++) {
            const e = this.enemies[j];
            if (!e.dead && d2(e.x, e.y, t.x, t.y) <= r2) {
              any = true;
              break;
            }
          }
          if (any) {
            this.frostPulse(t, lv);
            t.cd = 1 / lv.rate;
            t.recoil = 0.25;
          }
        } else {
          const targets = this.findTargets(t, lv, lv.multi || 1);
          if (targets.length) {
            t.angle = Math.atan2(targets[0].y - (t.y - 8 * s), targets[0].x - t.x);
            for (let j = 0; j < targets.length; j++) this.fire(t, lv, targets[j]);
            t.cd = 1 / lv.rate;
            t.recoil = 0.2;
          }
        }
      }
    }

    fire(t, lv, target) {
      const s = this.scale;
      const ang = Math.atan2(target.y - t.y, target.x - t.x);
      const bx = t.x + Math.cos(ang) * 16 * s;
      const by = t.y - 8 * s + Math.sin(ang) * 16 * s;

      if (t.key === 'arrow') {
        this.projectiles.push({
          kind: 'arrow', x: bx, y: by, tx: target.x, ty: target.y,
          target, speed: 620 * s, dmg: lv.dmg, tower: t, angle: ang, life: 1.6,
        });
        this.spawnBurst(bx, by, '#fff8e1', 2, 20, 50, 0.15, 2);
      } else if (t.key === 'cannon') {
        const projSpeed = 300 * s;
        const dist = Math.hypot(target.x - bx, target.y - by);
        const dur = Math.max(0.16, dist / projSpeed);
        const ahead = this.predictEnemyPos(target, dur);
        this.projectiles.push({
          kind: 'cannon', x0: bx, y0: by, x1: ahead.x, y1: ahead.y, x: bx, y: by,
          t: 0, dur, arc: Math.min(70, 34 + dist * 0.12) * s, dmg: lv.dmg,
          splash: lv.splash * s, tower: t, target, h: 0,
        });
        this.spawnBurst(bx, by, '#ffcc80', 4, 30, 80, 0.25, 2.5);
        this.shake = Math.max(this.shake, 0.05);
        this.emit('cannon');
      } else if (t.key === 'mage') {
        this.projectiles.push({
          kind: 'magic', x: bx, y: by, tx: target.x, ty: target.y,
          target, speed: 440 * s, dmg: lv.dmg, tower: t, chain: lv.chain || 0, life: 1.8,
        });
        this.spawnBurst(bx, by, '#c39bff', 4, 20, 60, 0.25, 2.5);
      }
    }

    frostPulse(t, lv) {
      const s = this.scale;
      const r = lv.range * s;
      const r2 = r * r;
      for (let i = 0; i < this.enemies.length; i++) {
        const e = this.enemies[i];
        if (e.dead) continue;
        if (d2(e.x, e.y, t.x, t.y) <= r2) {
          e.slowFactor = Math.max(e.slowFactor, lv.slow);
          e.slowUntil = Math.max(e.slowUntil, this.time + lv.slowDur*(e.cfg.trait==="frost"?.3:1));
          this.damage(e, lv.dmg, 'magic', t);
          if (!e.dead) this.spawnBurst(e.x, e.y, '#b3e5fc', 2, 10, 40, 0.3, 2);
        }
      }
      this.effects.push({ kind: 'frost', x: t.x, y: t.y, r, t: 0, dur: 0.45 });
    }

    updateProjectiles(dt) {
      const s = this.scale;
      for (let i = 0; i < this.projectiles.length; i++) {
        const p = this.projectiles[i];
        if (p.dead) continue;
        if (p.kind === 'arrow' || p.kind === 'magic') {
          const tg = p.target && !p.target.dead ? p.target : null;
          if (tg) {
            p.tx = tg.x;
            p.ty = tg.y;
          }
          const dx = p.tx - p.x;
          const dy = p.ty - p.y;
          const dist = Math.hypot(dx, dy) || 1;
          const stepLen = p.speed * dt;
          p.angle = Math.atan2(dy, dx);
          if (dist <= stepLen + 3 * s) {
            p.x = p.tx;
            p.y = p.ty;
            p.dead = true;
            if (p.kind === 'arrow') {
              if (tg) {
                this.damage(tg, p.dmg, 'physical', p.tower);
                this.spawnBurst(p.x, p.y, '#ffe082', 3, 20, 70, 0.25, 2);
              }
            } else if (tg) {
              this.damage(tg, p.dmg, 'magic', p.tower);
              this.spawnBurst(p.x, p.y, '#c39bff', 6, 30, 110, 0.35, 3);
              if (p.chain > 0) this.chainLightning(tg, p.chain, p.dmg * 0.5, p.tower);
            }
          } else {
            p.x += (dx / dist) * stepLen;
            p.y += (dy / dist) * stepLen;
            p.life -= dt;
            if (p.life <= 0) p.dead = true;
          }
        } else if (p.kind === 'cannon') {
          p.t += dt;
          const k = Math.min(1, p.t / p.dur);
          p.x = p.x0 + (p.x1 - p.x0) * k;
          p.y = p.y0 + (p.y1 - p.y0) * k;
          p.h = Math.sin(k * Math.PI) * p.arc;
          if (k >= 1) {
            p.dead = true;
            this.explode(p);
          }
        }
      }
      this.projectiles = this.projectiles.filter((p) => !p.dead);
      this.enemies = this.enemies.filter((e) => !e.dead);
    }

    chainLightning(from, count, dmg, tower) {
      const R = 85 * this.scale;
      const R2 = R * R;
      const hit = [from];
      let cur = from;
      let remain = count;
      while (remain > 0) {
        let best = null;
        let bd = Infinity;
        for (let i = 0; i < this.enemies.length; i++) {
          const e = this.enemies[i];
          if (e.dead || hit.indexOf(e) >= 0) continue;
          const dd = d2(e.x, e.y, cur.x, cur.y);
          if (dd < bd && dd <= R2) {
            bd = dd;
            best = e;
          }
        }
        if (!best) break;
        hit.push(best);
        this.effects.push({ kind: 'lightning', x1: cur.x, y1: cur.y, x2: best.x, y2: best.y, t: 0, dur: 0.22 });
        this.damage(best, dmg, 'magic', tower);
        cur = best;
        remain -= 1;
      }
    }

    explode(p) {
      const R = p.splash;
      const R2 = R * R;
      for (let i = 0; i < this.enemies.length; i++) {
        const e = this.enemies[i];
        if (e.dead || e.fly) continue;
        if (d2(e.x, e.y, p.x, p.y) <= R2) this.damage(e, p.dmg, 'physical', p.tower);
      }
      this.effects.push({ kind: 'boom', x: p.x, y: p.y, r: R, t: 0, dur: 0.42 });
      this.spawnBurst(p.x, p.y, '#ffb74d', 10, 50, 170, 0.4, 3.5);
      this.spawnBurst(p.x, p.y, '#6d4c41', 5, 30, 90, 0.5, 2.5);
      this.shake = Math.max(this.shake, 0.1);
    }

    onWaveCleared() {
      const reward = this.waveReward(this.waveIndex);
      this.gold += reward;
      this.stats.goldEarned += reward;
      this.waveActive = false;
      this.floaters.push({
        text: '波次奖励 +' + reward,
        x: this.castlePt.x,
        y: this.castlePt.y - 52 * this.scale,
        t: 0, dur: 1.6, color: '#ffe082', size: 15,
      });
      if (this.waveIndex >= this.totalWaves - 1) {
        this.state = 'clearing';
        this.endTimer = 0.9;
      } else {
        this.prepRemaining = cfg.PREP_TIME;
      }
      this.emit('clear');
    }

    // ---------- 特效 ----------

    spawnBurst(x, y, color, count, sMin, sMax, life, size) {
      const s = this.scale;
      for (let i = 0; i < count; i++) {
        const a = Math.random() * Math.PI * 2;
        const sp = rand(sMin, sMax) * s;
        this.particles.push({
          x, y,
          vx: Math.cos(a) * sp,
          vy: Math.sin(a) * sp - 20 * s,
          t: 0,
          dur: rand(life * 0.55, life),
          size: rand(size * 0.5, size) * s,
          color,
        });
      }
      if (this.particles.length > 380) this.particles.splice(0, this.particles.length - 380);
    }

    updateFx(dt) {
      if (this.banner) {
        this.banner.t += dt;
        if (this.banner.t >= 1.6) this.banner = null;
      }
      if (this.shake > 0) this.shake = Math.max(0, this.shake - dt * 1.6);

      for (let i = 0; i < this.particles.length; i++) {
        const p = this.particles[i];
        p.t += dt;
        p.x += p.vx * dt;
        p.y += p.vy * dt;
        p.vx *= 1 - 2.2 * dt;
        p.vy *= 1 - 2.2 * dt;
      }
      if (this.particles.length) this.particles = this.particles.filter((p) => p.t < p.dur);

      for (let i = 0; i < this.floaters.length; i++) {
        const f = this.floaters[i];
        f.t += dt;
        f.y -= 26 * dt * this.scale;
      }
      if (this.floaters.length) this.floaters = this.floaters.filter((f) => f.t < f.dur);

      const list = this.effects;
      for (let i = 0; i < list.length; i++) {
        const eff = list[i];
        eff.t += dt;
        if (eff.kind === 'meteor' && !eff.done && eff.t >= eff.dur) {
          this.impactMeteor(eff);
        }
      }
      if (list.length) this.effects = list.filter((e) => e.t < e.dur);
    }

    stars() {
      if (this.lives >= this.maxLives) return 3;
      if (this.lives >= Math.ceil(this.maxLives * 0.6)) return 2;
      return 1;
    }
  }

  return { Game };
});

