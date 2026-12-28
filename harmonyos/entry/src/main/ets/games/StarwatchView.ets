import { media } from '@kit.MediaKit';
import { common } from '@kit.AbilityKit';
import { GameBoxStorage } from '../data/GameBoxStorage';
import {
  StarwatchEngine,
  SwLevelDef,
  SwTower,
  SwEnemy,
  SW_CHAPTERS,
  SW_ENEMIES,
  SW_ROSTER,
  SW_SONGS,
  SW_TOWERS,
  SW_TOWER_ORDER,
  buildCampaignLevel,
  buildModeLevel
} from './StarwatchEngine';

@Component
export struct StarwatchView {
  onBack: () => void = () => {};
  @State inBattle: boolean = false;
  @State selectedChapter: number = 0;
  @State showSpecial: boolean = false;
  @State showBestiary: boolean = false;
  @State bestiaryVol: number = 0;
  @State clearedLevels: number = GameBoxStorage.getInt('sw_cleared_levels', 0);
  @State totalStars: number = GameBoxStorage.getInt('sw_total_stars', 0);
  @State starsMap: Record<string, number> = {};
  @State seenEnemies: string[] = [];
  @State endlessBest: number = 0;

  @State battleTitle: string = '';
  @State gold: number = 285;
  @State lives: number = 15;
  @State waveText: string = '0/7';
  @State speed: number = 1;
  @State paused: boolean = false;
  @State armedBuild: string = '';
  @State armedSkill: string = '';
  @State meteorCd: number = 0;
  @State freezeCd: number = 0;
  @State waveActive: boolean = false;
  @State waveBtnText: string = '开始第 1 波';
  @State selectedTowerInfo: string = '';
  @State selectedTowerId: number = 0;
  @State resultState: string = ''; // '' | 'victory' | 'defeat'
  @State resultStars: number = 0;
  @State musicOn: boolean = true;

  private engine: StarwatchEngine | null = null;
  private levelIdx: number = 0;
  private modeId: string = '';
  private timerId: number = -1;
  private canvasSettings: RenderingContextSettings = new RenderingContextSettings(true);
  private ctx: CanvasRenderingContext2D = new CanvasRenderingContext2D(this.canvasSettings);
  private canvasW: number = 360;
  private canvasH: number = 225;
  private avPlayer: media.AVPlayer | null = null;

  aboutToAppear(): void {
    this.loadProgress();
  }

  aboutToDisappear(): void {
    this.stopLoop();
    this.stopBgm();
  }

  private loadProgress(): void {
    const raw = GameBoxStorage.getString('sw_kv_astral_bastion_progress_v2', '');
    if (raw.length > 0) {
      try {
        const parsed = JSON.parse(raw) as Record<string, Object>;
        if (parsed['stars']) {
          this.starsMap = parsed['stars'] as Record<string, number>;
        }
        if (parsed['seenEnemies']) {
          const se = parsed['seenEnemies'] as Record<string, boolean>;
          this.seenEnemies = Object.keys(se).filter((k: string) => se[k]);
        }
        if (typeof parsed['endlessBest'] === 'number') {
          this.endlessBest = parsed['endlessBest'] as number;
        }
      } catch (_e) {
      }
    }
    this.recalcSummary();
  }

  private recalcSummary(): void {
    let ts = 0;
    let cl = 0;
    const keys = Object.keys(this.starsMap);
    for (let i = 0; i < keys.length; i++) {
      const st = this.starsMap[keys[i]] || 0;
      if (st > 0) {
        ts += st;
        cl++;
      }
    }
    this.totalStars = ts;
    this.clearedLevels = cl;
  }

  private saveProgress(): void {
    this.recalcSummary();
    const seenObj: Record<string, boolean> = {};
    for (let i = 0; i < this.seenEnemies.length; i++) {
      seenObj[this.seenEnemies[i]] = true;
    }
    const payload: Record<string, Object> = {
      'stars': this.starsMap,
      'seenEnemies': seenObj,
      'endlessBest': this.endlessBest,
      'tutorialComplete': true
    };
    GameBoxStorage.putString('sw_kv_astral_bastion_progress_v2', JSON.stringify(payload));
    GameBoxStorage.putInt('sw_total_stars', this.totalStars);
    GameBoxStorage.putInt('sw_cleared_levels', this.clearedLevels);
    if (this.endlessBest > 0) {
      GameBoxStorage.saveBestScore('starwatch', this.endlessBest);
    }
  }

  private async playBgm(trackKey: string): Promise<void> {
    this.stopBgm();
    if (!this.musicOn) return;
    try {
      const hostCtx = getContext(this) as common.UIAbilityContext;
      const fd = await hostCtx.resourceManager.getRawFd(`games/starwatch/assets/bgm-${trackKey}.mp3`);
      const player = await media.createAVPlayer();
      this.avPlayer = player;
      player.on('stateChange', (state: string) => {
        if (state === 'initialized') {
          player.prepare();
        } else if (state === 'prepared') {
          player.loop = true;
          player.setVolume(0.35);
          player.play();
        }
      });
      player.fdSrc = fd;
    } catch (_e) {
    }
  }

  private stopBgm(): void {
    if (this.avPlayer) {
      try {
        this.avPlayer.stop();
        this.avPlayer.release();
      } catch (_e) {
      }
      this.avPlayer = null;
    }
  }

  private startLevel(idx: number, mode: string): void {
    this.levelIdx = idx;
    this.modeId = mode;
    const lv: SwLevelDef = mode.length > 0 ? buildModeLevel(mode) : buildCampaignLevel(idx);
    const eng = new StarwatchEngine(lv);
    eng.onEncounterCb = (typeKey: string) => {
      if (this.seenEnemies.indexOf(typeKey) < 0) {
        this.seenEnemies = [...this.seenEnemies, typeKey];
        this.saveProgress();
      }
    };
    eng.onWaveClearedCb = (waveNum: number) => {
      if (mode === 'endless' && waveNum > this.endlessBest) {
        this.endlessBest = waveNum;
        this.saveProgress();
      }
    };
    this.engine = eng;
    this.battleTitle = lv.num > 0 ? `第${lv.num}关 · ${lv.name}` : lv.name;
    this.paused = false;
    this.armedBuild = '';
    this.armedSkill = '';
    this.selectedTowerId = 0;
    this.selectedTowerInfo = '';
    this.resultState = '';
    this.inBattle = true;
    this.syncHud();
    const songKey = SW_SONGS[lv.chapter % SW_SONGS.length][0];
    this.playBgm(songKey);
    this.startLoop();
  }

  private exitBattle(): void {
    this.stopLoop();
    this.stopBgm();
    this.engine = null;
    this.inBattle = false;
  }

  private startLoop(): void {
    this.stopLoop();
    this.timerId = setInterval(() => {
      const eng = this.engine;
      if (!eng) return;
      if (!this.paused && this.resultState.length === 0) {
        eng.update(0.033);
        if (eng.state === 'victory' || eng.state === 'defeat') {
          this.resultState = eng.state;
          if (eng.state === 'victory') {
            this.resultStars = eng.stars();
            if (this.modeId.length === 0) {
              const prev = this.starsMap[eng.level.id] || 0;
              if (this.resultStars > prev) {
                this.starsMap[eng.level.id] = this.resultStars;
                this.saveProgress();
              }
            }
          }
        }
      }
      this.syncHud();
      this.drawFrame();
    }, 33);
  }

  private stopLoop(): void {
    if (this.timerId !== -1) {
      clearInterval(this.timerId);
      this.timerId = -1;
    }
  }

  private syncHud(): void {
    const eng = this.engine;
    if (!eng) return;
    this.gold = eng.gold;
    this.lives = eng.lives;
    this.speed = eng.speed;
    this.waveActive = eng.waveActive;
    this.meteorCd = Math.ceil(eng.meteorCd);
    this.freezeCd = Math.ceil(eng.freezeCd);
    this.waveText = `${Math.max(0, eng.waveIndex + 1)}/${this.modeId === 'endless' ? '∞' : eng.waves.length}`;
    this.waveBtnText = eng.waveActive
      ? `战斗中 (${eng.enemies.length + eng.spawnQueue.length})`
      : `开始第 ${eng.waveIndex + 2} 波`;
    const sel = eng.getTower(eng.selectedTowerId);
    this.selectedTowerId = sel ? sel.id : 0;
    this.selectedTowerInfo = sel
      ? `${SW_TOWERS[sel.key].name} Lv.${sel.level + 1} · 攻${Math.round(sel.levels[sel.level].dmg)} · 强化+${sel.tune * 8}%`
      : '';
  }

  private handleCanvasTap(px: number, py: number): void {
    const eng = this.engine;
    if (!eng || this.paused || eng.state !== 'playing') return;
    const fit = Math.min(this.canvasW / 960, this.canvasH / 600);
    const ox = (this.canvasW - 960 * fit) * 0.5;
    const oy = (this.canvasH - 600 * fit) * 0.5;
    const vx = (px - ox) / fit;
    const vy = (py - oy) / fit;
    if (vx < 0 || vx > 960 || vy < 0 || vy > 600) return;

    if (this.armedSkill.length > 0) {
      if (this.armedSkill === 'meteor') eng.castMeteor(vx, vy);
      else eng.castFreeze(vx, vy);
      this.armedSkill = '';
      this.syncHud();
      return;
    }

    let bestPlot = -1;
    let bestDist = 48 * eng.scale;
    for (let i = 0; i < eng.plots.length; i++) {
      const p = eng.plots[i];
      const d = Math.hypot(vx - p.x, vy - p.y);
      if (d < bestDist) {
        bestDist = d;
        bestPlot = i;
      }
    }
    if (bestPlot < 0) {
      this.armedBuild = '';
      eng.selectedTowerId = 0;
      this.syncHud();
      return;
    }
    const plot = eng.plots[bestPlot];
    if (plot.tower) {
      this.armedBuild = '';
      eng.selectedTowerId = plot.tower.id;
      this.syncHud();
      return;
    }
    if (this.armedBuild.length > 0) {
      eng.buildTower(bestPlot, this.armedBuild);
      this.syncHud();
    }
  }

  private drawFrame(): void {
    const eng = this.engine;
    if (!eng) return;
    const c = this.ctx;
    const cw = this.canvasW;
    const ch = this.canvasH;
    c.clearRect(0, 0, cw, ch);
    c.fillStyle = '#07171E';
    c.fillRect(0, 0, cw, ch);

    const fit = Math.min(cw / 960, ch / 600);
    const ox = (cw - 960 * fit) * 0.5;
    const oy = (ch - 600 * fit) * 0.5;
    c.save();
    c.translate(ox, oy);
    c.scale(fit, fit);

    // Chapter terrain tint
    const bgPalette: Record<string, string> = {
      'grass': '#1D4B34', 'desert': '#7C582B', 'snow': '#4D7693', 'lava': '#3B222D'
    };
    c.fillStyle = bgPalette[eng.level.theme] || '#1D4B34';
    c.fillRect(0, 0, 960, 600);

    // Road outer + inner
    if (eng.path.length > 1) {
      c.lineCap = 'round';
      c.lineJoin = 'round';
      c.beginPath();
      c.moveTo(eng.path[0].x, eng.path[0].y);
      for (let i = 1; i < eng.path.length; i++) c.lineTo(eng.path[i].x, eng.path[i].y);
      c.lineWidth = 44;
      c.strokeStyle = '#382B20';
      c.stroke();
      c.lineWidth = 34;
      c.strokeStyle = '#9E7B56';
      c.stroke();
    }

    // Plots
    for (let i = 0; i < eng.plots.length; i++) {
      const p = eng.plots[i];
      if (p.tower) continue;
      c.beginPath();
      c.arc(p.x, p.y, 26, 0, Math.PI * 2);
      c.fillStyle = '#12332F';
      c.fill();
      c.lineWidth = 2.5;
      c.strokeStyle = this.armedBuild.length > 0 ? '#FFE99D' : '#7BC4B2';
      c.stroke();
    }

    // Selected tower range
    const selTw = eng.getTower(eng.selectedTowerId);
    if (selTw) {
      c.beginPath();
      c.arc(selTw.x, selTw.y, selTw.levels[selTw.level].range * eng.scale, 0, Math.PI * 2);
      c.fillStyle = 'rgba(140, 219, 189, 0.14)';
      c.fill();
      c.lineWidth = 2;
      c.strokeStyle = 'rgba(185, 237, 199, 0.65)';
      c.stroke();
    }

    // Spawn Portal & Sanctuary Castle
    c.beginPath();
    c.arc(eng.spawnPt.x, eng.spawnPt.y, 26, 0, Math.PI * 2);
    c.fillStyle = '#7D46B5';
    c.fill();
    c.beginPath();
    c.arc(eng.castlePt.x, eng.castlePt.y, 30, 0, Math.PI * 2);
    c.fillStyle = '#E6B84C';
    c.fill();

    // Towers
    for (let i = 0; i < eng.towers.length; i++) {
      const tw: SwTower = eng.towers[i];
      const def = SW_TOWERS[tw.key];
      c.beginPath();
      c.arc(tw.x, tw.y, 24, 0, Math.PI * 2);
      c.fillStyle = def.color;
      c.fill();
      c.lineWidth = 3;
      c.strokeStyle = tw.flash > 0 ? '#FFF1AB' : '#10252A';
      c.stroke();
      c.fillStyle = '#0C1C22';
      c.font = 'bold 18px sans-serif';
      c.textAlign = 'center';
      c.fillText(def.shortName.substring(0, 1), tw.x, tw.y + 6);
      c.fillStyle = '#FFE28A';
      c.font = 'bold 14px sans-serif';
      c.fillText('★'.repeat(tw.level + 1), tw.x, tw.y + 38);
    }

    // Enemies
    for (let i = 0; i < eng.enemies.length; i++) {
      const e: SwEnemy = eng.enemies[i];
      const r = e.mini ? 10 : (e.def.boss ? 26 : 15);
      c.beginPath();
      c.arc(e.x, e.y, r, 0, Math.PI * 2);
      c.fillStyle = e.def.color;
      c.fill();
      c.lineWidth = 2.5;
      c.strokeStyle = e.freezeUntil > eng.time ? '#6FE8FF' : (e.barrier > 0 ? '#5FE2FF' : '#0B181C');
      c.stroke();
      // HP bar
      const bw = r * 2.2;
      c.fillStyle = '#0B171B';
      c.fillRect(e.x - bw * 0.5, e.y - r - 10, bw, 5);
      c.fillStyle = e.hp / e.maxHp > 0.4 ? '#8AE1A1' : '#EC7C6E';
      c.fillRect(e.x - bw * 0.5, e.y - r - 10, bw * Math.max(0, e.hp / e.maxHp), 5);
    }

    // Projectiles
    for (let i = 0; i < eng.projectiles.length; i++) {
      const p = eng.projectiles[i];
      c.beginPath();
      c.arc(p.x, p.y - p.h, p.kind === 'cannon' ? 7 : 5, 0, Math.PI * 2);
      c.fillStyle = p.kind === 'magic' ? '#D6A5FF' : (p.kind === 'cannon' ? '#FFC082' : '#FAEBAE');
      c.fill();
    }

    // Effects
    for (let i = 0; i < eng.effects.length; i++) {
      const eff = eng.effects[i];
      const alpha = Math.max(0, 1 - eff.t / Math.max(0.01, eff.dur));
      c.beginPath();
      c.arc(eff.x, eff.y, eff.r * (0.4 + 0.6 * (1 - alpha)), 0, Math.PI * 2);
      c.lineWidth = 3;
      c.strokeStyle = eff.color;
      c.stroke();
    }

    // Floaters
    c.font = 'bold 18px sans-serif';
    c.textAlign = 'center';
    for (let i = 0; i < eng.floaters.length; i++) {
      const fl = eng.floaters[i];
      c.fillStyle = fl.color;
      c.fillText(fl.text, fl.x, fl.y);
    }

    c.restore();
  }

  build() {
    Column() {
      // Header bar
      Row() {
        Button(this.inBattle ? '← 地图' : '← 返回')
          .height(34)
          .fontSize(12.5)
          .fontColor('#F3E3B7')
          .backgroundColor('#133238')
          .border({ width: 1, color: '#EFCE83' })
          .borderRadius(10)
          .onClick(() => {
            if (this.inBattle) this.exitBattle();
            else this.onBack();
          })

        Column() {
          Text(this.inBattle ? this.battleTitle : '🏰 星界守望 · 纯原生百关塔防')
            .fontSize(13.5)
            .fontWeight(FontWeight.Bold)
            .fontColor('#F3E3B7')
            .maxLines(1)
          Text(this.inBattle
            ? `✦ ${this.gold}  ❤ ${this.lives}  波 ${this.waveText}`
            : `已通 ${this.clearedLevels}/100 关 · ★${this.totalStars}/300 · 图鉴 ${this.seenEnemies.length}/50`)
            .fontSize(10.5)
            .fontColor('#9EB5AE')
        }
        .layoutWeight(1)
        .alignItems(HorizontalAlign.Center)

        Button(this.musicOn ? '♫' : '静')
          .width(36)
          .height(34)
          .fontSize(14)
          .fontColor('#EFCE83')
          .backgroundColor('#133238')
          .border({ width: 1, color: '#EFCE83' })
          .borderRadius(10)
          .onClick(() => {
            this.musicOn = !this.musicOn;
            if (!this.musicOn) this.stopBgm();
            else if (this.engine) this.playBgm(SW_SONGS[this.engine.level.chapter % SW_SONGS.length][0]);
          })
      }
      .width('100%')
      .padding({ left: 8, right: 8, top: 6, bottom: 6 })
      .backgroundColor('#07171E')

      if (!this.inBattle) {
        // Campaign Menu / Bestiary
        Column({ space: 8 }) {
          Row({ space: 8 }) {
            Button(this.showBestiary ? '返回关卡' : `📖 图鉴 (${this.seenEnemies.length}/50)`)
              .layoutWeight(1).height(36).fontSize(12).fontColor('#EFCE83').backgroundColor('#133238').borderRadius(10)
              .onClick(() => { this.showBestiary = !this.showBestiary; })
            Button(this.showSpecial ? '🗺 百关战役' : '⚡ 特别玩法')
              .layoutWeight(1).height(36).fontSize(12).fontColor('#5AD1FF').backgroundColor('#133238').borderRadius(10)
              .onClick(() => { this.showBestiary = false; this.showSpecial = !this.showSpecial; })
          }.width('100%')

          if (this.showBestiary) {
            Scroll() {
              Row({ space: 6 }) {
                ForEach(SW_CHAPTERS, (ch: string, idx: number) => {
                  Button(`${idx + 1}·${ch}`)
                    .height(32).fontSize(11)
                    .fontColor(this.bestiaryVol === idx ? '#FFE9A6' : '#9FB8B5')
                    .backgroundColor(this.bestiaryVol === idx ? '#285249' : '#0D252E')
                    .borderRadius(8)
                    .onClick(() => { this.bestiaryVol = idx; })
                })
              }
            }.scrollable(ScrollDirection.Horizontal).width('100%')

            Scroll() {
              Column({ space: 8 }) {
                ForEach(SW_ROSTER.slice(this.bestiaryVol * 5, this.bestiaryVol * 5 + 5), (key: string) => {
                  Column({ space: 4 }) {
                    Text(this.seenEnemies.indexOf(key) >= 0 ? `${SW_ENEMIES[key].name} · ${SW_ENEMIES[key].title}` : '???（尚未遭遇）')
                      .fontSize(14).fontWeight(FontWeight.Bold).fontColor('#FFE9A6')
                    if (this.seenEnemies.indexOf(key) >= 0) {
                      Text(`${SW_ENEMIES[key].bio}  应对：${SW_ENEMIES[key].tip}`)
                        .fontSize(11.5).fontColor('#DCE7E4')
                      Text(`生命 ${SW_ENEMIES[key].hp} · 移速 ${SW_ENEMIES[key].speed} · 护甲 ${Math.round(SW_ENEMIES[key].armor * 100)}% · 扣血 ${SW_ENEMIES[key].leak}`)
                        .fontSize(11).fontColor('#9FB8B5')
                    }
                  }
                  .width('100%').padding(10).backgroundColor('#0D252E').borderRadius(12).alignItems(HorizontalAlign.Start)
                })
              }
            }.layoutWeight(1).width('100%')
          } else if (this.showSpecial) {
            Column({ space: 10 }) {
              Button(`♾ 无尽守望（最高 ${this.endlessBest} 波）`)
                .width('100%').height(54).fontSize(15).fontColor('#FFE9A6').backgroundColor('#133238').borderRadius(14)
                .onClick(() => this.startLevel(0, 'endless'))
              Button('🔮 秘法试炼（限法塔与冰塔 · 10波）')
                .width('100%').height(54).fontSize(15).fontColor('#B39DDB').backgroundColor('#133238').borderRadius(14)
                .onClick(() => this.startLevel(0, 'arcane'))
              Button('⚡ 疾风突袭（敌速+35% · 12波）')
                .width('100%').height(54).fontSize(15).fontColor('#5AD1FF').backgroundColor('#133238').borderRadius(14)
                .onClick(() => this.startLevel(1, 'rush'))
            }.layoutWeight(1).width('100%')
          } else {
            Scroll() {
              Row({ space: 6 }) {
                ForEach(SW_CHAPTERS, (ch: string, idx: number) => {
                  Button(`${idx + 1}·${ch}`)
                    .height(34).fontSize(11.5)
                    .fontColor(this.selectedChapter === idx ? '#FFE9A6' : '#9FB8B5')
                    .backgroundColor(this.selectedChapter === idx ? '#285249' : '#0D252E')
                    .borderRadius(10)
                    .onClick(() => { this.selectedChapter = idx; })
                })
              }
            }.scrollable(ScrollDirection.Horizontal).width('100%')

            Scroll() {
              Column({ space: 8 }) {
                ForEach([0, 1, 2, 3, 4, 5, 6, 7, 8, 9], (slot: number) => {
                  Button(`第 ${this.selectedChapter * 10 + slot + 1} 关 · ${SW_CHAPTERS[this.selectedChapter]}  ${'★'.repeat(this.starsMap[`lv${this.selectedChapter * 10 + slot + 1}`] || 0)}`)
                    .width('100%').height(48).fontSize(13.5)
                    .fontColor('#F3ECE0')
                    .backgroundColor((this.starsMap[`lv${this.selectedChapter * 10 + slot + 1}`] || 0) > 0 ? '#1A4A3E' : '#0D252E')
                    .border({ width: 1, color: '#2A5560' })
                    .borderRadius(12)
                    .onClick(() => this.startLevel(this.selectedChapter * 10 + slot, ''))
                })
              }
            }.layoutWeight(1).width('100%')
          }
        }
        .layoutWeight(1)
        .width('100%')
        .padding(10)
        .backgroundColor('#07171E')
      } else {
        // Native Battle Screen
        Column() {
          Stack({ alignContent: Alignment.Bottom }) {
            Canvas(this.ctx)
              .width('100%')
              .height('100%')
              .onAreaChange((_oldVal: Area, newVal: Area) => {
                this.canvasW = Number(newVal.width) || 360;
                this.canvasH = Number(newVal.height) || 225;
                this.drawFrame();
              })
              .onTouch((ev: TouchEvent) => {
                if (ev.type === TouchType.Up && ev.touches.length > 0) {
                  this.handleCanvasTap(ev.touches[0].x, ev.touches[0].y);
                }
              })

            if (this.selectedTowerId > 0 && this.engine) {
              Row({ space: 6 }) {
                Text(this.selectedTowerInfo).fontSize(11).fontColor('#FFE9A6').layoutWeight(1)
                Button('升级')
                  .height(30).fontSize(11).backgroundColor('#288B65').fontColor('#FFFFFF').borderRadius(8)
                  .onClick(() => { this.engine?.upgradeTower(this.selectedTowerId); this.syncHud(); })
                Button('强化+8%')
                  .height(30).fontSize(11).backgroundColor('#1A6D78').fontColor('#FFFFFF').borderRadius(8)
                  .onClick(() => { this.engine?.tuneTower(this.selectedTowerId); this.syncHud(); })
                Button('出售')
                  .height(30).fontSize(11).backgroundColor('#7C2D2D').fontColor('#FFFFFF').borderRadius(8)
                  .onClick(() => { this.engine?.sellTower(this.selectedTowerId); this.syncHud(); })
              }
              .width('96%').padding(8).margin({ bottom: 6 }).backgroundColor('#E60C242D').borderRadius(10)
            }

            if (this.resultState.length > 0) {
              Column({ space: 10 }) {
                Text(this.resultState === 'victory' ? `守护成功 ${'★'.repeat(this.resultStars)}` : '结界破碎')
                  .fontSize(20).fontWeight(FontWeight.Bold).fontColor('#FFE9A6')
                Row({ space: 10 }) {
                  Button('返回地图').height(38).backgroundColor('#143540').fontColor('#FFFFFF').borderRadius(10)
                    .onClick(() => this.exitBattle())
                  Button(this.resultState === 'victory' && this.modeId.length === 0 && this.levelIdx < 99 ? '下一关' : '再战')
                    .height(38).backgroundColor('#288B65').fontColor('#FFFFFF').borderRadius(10)
                    .onClick(() => {
                      if (this.resultState === 'victory' && this.modeId.length === 0 && this.levelIdx < 99) {
                        this.startLevel(this.levelIdx + 1, '');
                      } else {
                        this.startLevel(this.levelIdx, this.modeId);
                      }
                    })
                }
              }
              .padding(18).margin({ bottom: 40 }).backgroundColor('#EE0C242D').border({ width: 1.5, color: '#EFCE83' }).borderRadius(16)
            }
          }
          .layoutWeight(1)
          .width('100%')

          // Bottom tactical controls
          Column({ space: 6 }) {
            Row({ space: 5 }) {
              ForEach(SW_TOWER_ORDER, (k: string) => {
                Button(`${SW_TOWERS[k].shortName} ✦${SW_TOWERS[k].levels[0].cost}`)
                  .layoutWeight(1).height(42).fontSize(11.5)
                  .fontColor('#FFFFFF')
                  .backgroundColor(this.armedBuild === k ? '#288B65' : '#143540')
                  .border({ width: this.armedBuild === k ? 1.5 : 1, color: this.armedBuild === k ? '#FFE9A6' : '#285560' })
                  .borderRadius(10)
                  .onClick(() => {
                    this.armedBuild = this.armedBuild === k ? '' : k;
                    this.armedSkill = '';
                  })
              })
            }.width('100%')

            Row({ space: 5 }) {
              Button(this.meteorCd > 0 ? `☄ ${this.meteorCd}s` : '☄ 陨星')
                .layoutWeight(0.85).height(40).fontSize(11.5).fontColor('#FFFFFF')
                .backgroundColor(this.armedSkill === 'meteor' ? '#8B3E1D' : '#143540').borderRadius(10)
                .onClick(() => { this.armedSkill = this.armedSkill === 'meteor' ? '' : 'meteor'; this.armedBuild = ''; })
              Button(this.freezeCd > 0 ? `❄ ${this.freezeCd}s` : '❄ 寒霜')
                .layoutWeight(0.85).height(40).fontSize(11.5).fontColor('#FFFFFF')
                .backgroundColor(this.armedSkill === 'freeze' ? '#144B63' : '#143540').borderRadius(10)
                .onClick(() => { this.armedSkill = this.armedSkill === 'freeze' ? '' : 'freeze'; this.armedBuild = ''; })
              Button(this.waveBtnText)
                .layoutWeight(1.3).height(40).fontSize(11.5).fontColor('#FFFFFF')
                .backgroundColor(this.waveActive ? '#15323B' : '#288B65').borderRadius(10)
                .onClick(() => { this.engine?.callNextWave(); this.syncHud(); })
              Button(`${this.speed}×`)
                .width(42).height(40).fontSize(11.5).fontColor('#FFE9A6').backgroundColor('#143540').borderRadius(10)
                .onClick(() => {
                  if (this.engine) {
                    this.engine.speed = this.engine.speed === 1 ? 2 : 1;
                    this.syncHud();
                  }
                })
              Button(this.paused ? '▶' : '⏸')
                .width(42).height(40).fontSize(12).fontColor('#FFFFFF').backgroundColor('#143540').borderRadius(10)
                .onClick(() => { this.paused = !this.paused; })
            }.width('100%')
          }
          .width('100%')
          .padding(8)
          .backgroundColor('#0D252E')
        }
        .layoutWeight(1)
        .width('100%')
      }
    }
    .width('100%')
    .height('100%')
    .backgroundColor('#07171E')
  }
}
