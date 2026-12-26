import { sensor } from '@kit.SensorServiceKit';
import { GameBoxStorage } from '../data/GameBoxStorage';
import { GameBoxAudio } from '../audio/GameBoxAudio';

interface FruitBall {
  tier: number;
  x: number;
  y: number;
  vx: number;
  vy: number;
}

const WM_EMOJIS: string[] = ['🍇', '🍒', '🍊', '🍋', '🥝', '🍅', '🍑', '🍍', '🥥', '🍈', '🍉'];
const WM_RADII: number[] = [0.055, 0.068, 0.082, 0.096, 0.112, 0.128, 0.145, 0.165, 0.185, 0.21, 0.24];
const WM_COLORS: string[] = ['#7E22CE', '#DC2626', '#F97316', '#EAB308', '#65A30D', '#EF4444', '#FB7185', '#F59E0B', '#92400E', '#16A34A', '#15803D'];

@Component
export struct WatermelonView {
  onBack: () => void = () => {};
  private settings: RenderingContextSettings = new RenderingContextSettings(true);
  private ctx: CanvasRenderingContext2D = new CanvasRenderingContext2D(this.settings);
  @State score: number = 0;
  @State bestScore: number = GameBoxStorage.getBestScore('watermelon');
  @State curTier: number = 0;
  @State aimX: number = 0.5;
  @State gravityOn: boolean = true;
  @State toast: string = '';
  private balls: FruitBall[] = [];
  private gx: number = 0;
  private gy: number = 1.0;
  private timerId: number = -1;
  private lastShakeMs: number = 0;

  aboutToAppear(): void {
    this.startSensor();
    this.timerId = setInterval(() => this.stepPhysics(), 24);
  }

  aboutToDisappear(): void {
    if (this.timerId >= 0) clearInterval(this.timerId);
    try { sensor.off(sensor.SensorId.ACCELEROMETER); } catch (_e) {}
  }

  private startSensor(): void {
    try {
      sensor.on(sensor.SensorId.ACCELEROMETER, (data: sensor.AccelerometerResponse) => {
        if (!this.gravityOn) { this.gx = 0; this.gy = 1.0; return; }
        this.gx = Math.max(-0.85, Math.min(0.85, -data.x / 8.5));
        this.gy = Math.max(0.45, Math.min(1.15, data.y / 9.8));
        const mag = Math.sqrt(data.x * data.x + data.y * data.y + data.z * data.z) / 9.81;
        const now = Date.now();
        if (mag > 2.2 && now - this.lastShakeMs > 1500) {
          this.lastShakeMs = now;
          this.shakeRearrange();
        }
      }, { interval: 40000000 });
    } catch (_e) {
    }
  }

  private shakeRearrange(): void {
    for (let i = 0; i < this.balls.length; i++) {
      this.balls[i].vx += (Math.random() - 0.5) * 0.055;
      this.balls[i].vy -= 0.025 + Math.random() * 0.02;
    }
    GameBoxAudio.vibrate(40);
    this.toast = '📳 摇晃重排成功！';
    setTimeout(() => { this.toast = ''; }, 1200);
  }

  private dropFruit(): void {
    const r = WM_RADII[this.curTier];
    const x = Math.max(r, Math.min(1 - r, this.aimX));
    this.balls.push({ tier: this.curTier, x: x, y: 0.14, vx: 0, vy: 0.004 });
    this.curTier = Math.floor(Math.random() * 5);
    GameBoxAudio.vibrate(12);
  }

  private stepPhysics(): void {
    const gScale = 0.0018;
    for (let i = 0; i < this.balls.length; i++) {
      const b = this.balls[i];
      b.vx += this.gx * gScale;
      b.vy += this.gy * gScale;
      b.vx *= 0.985; b.vy *= 0.992;
      b.x += b.vx; b.y += b.vy;
      const r = WM_RADII[b.tier];
      if (b.x < r) { b.x = r; b.vx = Math.abs(b.vx) * 0.35; }
      if (b.x > 1 - r) { b.x = 1 - r; b.vx = -Math.abs(b.vx) * 0.35; }
      if (b.y > 1 - r) { b.y = 1 - r; b.vy = -Math.abs(b.vy) * 0.25; }
    }
    // Collisions & merges
    for (let i = 0; i < this.balls.length; i++) {
      for (let j = i + 1; j < this.balls.length; j++) {
        const a = this.balls[i]; const b = this.balls[j];
        const dx = b.x - a.x; const dy = b.y - a.y;
        const dist = Math.sqrt(dx * dx + dy * dy);
        const minD = WM_RADII[a.tier] + WM_RADII[b.tier];
        if (dist < minD && dist > 0.0001) {
          if (a.tier === b.tier && a.tier < WM_EMOJIS.length - 1) {
            const nt = a.tier + 1;
            const nx = (a.x + b.x) / 2; const ny = (a.y + b.y) / 2;
            this.balls.splice(j, 1);
            this.balls[i] = { tier: nt, x: nx, y: ny, vx: 0, vy: -0.008 };
            this.score += (nt + 1) * 10;
            if (GameBoxStorage.saveBestScore('watermelon', this.score)) this.bestScore = this.score;
            GameBoxAudio.vibrate(22);
            break;
          } else {
            const overlap = (minD - dist) * 0.5;
            const ux = dx / dist; const uy = dy / dist;
            a.x -= ux * overlap; a.y -= uy * overlap;
            b.x += ux * overlap; b.y += uy * overlap;
          }
        }
      }
    }
    this.drawCanvas();
  }

  private drawCanvas(): void {
    const w = this.ctx.width;
    const h = this.ctx.height;
    if (w <= 0 || h <= 0) return;
    this.ctx.clearRect(0, 0, w, h);
    this.ctx.fillStyle = '#18120B';
    this.ctx.fillRect(0, 0, w, h);
    // Danger line
    this.ctx.strokeStyle = '#66EF4444';
    this.ctx.lineWidth = 2;
    this.ctx.beginPath();
    this.ctx.moveTo(0, h * 0.18);
    this.ctx.lineTo(w, h * 0.18);
    this.ctx.stroke();

    // Preview fruit
    const pr = WM_RADII[this.curTier] * w;
    const px = Math.max(pr, Math.min(w - pr, this.aimX * w));
    this.drawBall(px, h * 0.09, pr, this.curTier);

    for (let i = 0; i < this.balls.length; i++) {
      const b = this.balls[i];
      this.drawBall(b.x * w, b.y * h, WM_RADII[b.tier] * w, b.tier);
    }
  }

  private drawBall(cx: number, cy: number, r: number, tier: number): void {
    this.ctx.fillStyle = WM_COLORS[tier];
    this.ctx.beginPath();
    this.ctx.arc(cx, cy, r, 0, Math.PI * 2);
    this.ctx.fill();
    this.ctx.font = `${Math.max(12, Math.floor(r * 1.1))}px sans-serif`;
    this.ctx.textAlign = 'center';
    this.ctx.textBaseline = 'middle';
    this.ctx.fillText(WM_EMOJIS[tier], cx, cy);
  }

  build() {
    Column({ space: 8 }) {
      Row({ space: 8 }) {
        Button('←').width(36).height(34).fontSize(15).fontColor('#DCFCE7').backgroundColor('#14532D').border({ width: 1, color: '#22C55E' }).borderRadius(10).onClick(() => this.onBack())
        Column() {
          Text('🍉 合成大西瓜 · 重力感应').fontSize(15).fontWeight(FontWeight.Bold).fontColor('#DCFCE7')
          Text(this.toast.length > 0 ? this.toast : `得分 ${this.score} · 最高 ${this.bestScore}`).fontSize(11).fontColor('#86EFAC')
        }.layoutWeight(1).alignItems(HorizontalAlign.Center)
        Button('↻').width(36).height(34).fontSize(15).fontColor('#DCFCE7').backgroundColor('#14532D').border({ width: 1, color: '#22C55E' }).borderRadius(10)
          .onClick(() => { this.balls = []; this.score = 0; })
      }.width('100%').padding({ left: 10, right: 10, top: 8 })

      Canvas(this.ctx)
        .width('92%').layoutWeight(1)
        .borderRadius(14).border({ width: 2, color: '#22C55E' })
        .onTouch((ev: TouchEvent) => {
          if (ev.touches.length > 0) {
            const tx = ev.touches[0].x;
            const w = this.ctx.width > 0 ? this.ctx.width : 320;
            this.aimX = Math.max(0.08, Math.min(0.92, tx / w));
            if (ev.type === TouchType.Up) this.dropFruit();
          }
        })

      Row({ space: 8 }) {
        Button(this.gravityOn ? '📐 重力感应：开' : '📐 重力感应：关')
          .layoutWeight(1).height(44).fontSize(13).backgroundColor('#14532D').fontColor('#DCFCE7').borderRadius(12)
          .onClick(() => { this.gravityOn = !this.gravityOn; })
        Button('📳 摇一摇重排')
          .layoutWeight(1).height(44).fontSize(13).backgroundColor('#16A34A').fontColor('#FFFFFF').borderRadius(12)
          .onClick(() => this.shakeRearrange())
      }.width('92%').padding({ bottom: 10 })
    }.width('100%').height('100%').backgroundColor('#0D1910').alignItems(HorizontalAlign.Center)
  }
}
