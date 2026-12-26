import { GameBoxStorage } from '../data/GameBoxStorage';
import { GameBoxAudio } from '../audio/GameBoxAudio';

function tileBg(v: number): string {
  const map: Record<number, string> = {
    0: '#1E293B', 2: '#FEF3C7', 4: '#FDE68A', 8: '#FDBA74',
    16: '#FB923C', 32: '#F97316', 64: '#EA580C', 128: '#FACC15',
    256: '#EAB308', 512: '#CA8A04', 1024: '#10B981', 2048: '#6366F1'
  };
  return map[v] ?? '#EC4899';
}

function tileFg(v: number): string {
  return v <= 4 ? '#1E293B' : '#FFFFFF';
}

@Component
export struct Game2048View {
  onBack: () => void = () => {};
  @State grid: number[] = new Array<number>(16).fill(0);
  @State score: number = 0;
  @State bestScore: number = GameBoxStorage.getBestScore('game_2048');
  @State gameOver: boolean = false;
  private prevGrid: number[] = [];
  private prevScore: number = 0;

  aboutToAppear(): void {
    const snap = GameBoxStorage.loadSnapshot('game_2048');
    if (snap) {
      const parts = snap.payload.split('|');
      if (parts.length >= 2) {
        const sc = Number.parseInt(parts[0], 10);
        const cells = parts[1].split(',').map((s: string) => Number.parseInt(s, 10));
        if (cells.length === 16) {
          this.score = sc;
          this.grid = cells;
          return;
        }
      }
    }
    this.restart();
  }

  private spawn(cells: number[]): number[] {
    const empty: number[] = [];
    for (let i = 0; i < 16; i++) if (cells[i] === 0) empty.push(i);
    if (empty.length === 0) return cells;
    const pick = empty[Math.floor(Math.random() * empty.length)];
    const next = cells.slice();
    next[pick] = Math.random() < 0.9 ? 2 : 4;
    return next;
  }

  private restart(): void {
    let g = new Array<number>(16).fill(0);
    g = this.spawn(this.spawn(g));
    this.grid = g;
    this.score = 0;
    this.gameOver = false;
    this.prevGrid = [];
    GameBoxStorage.clearSnapshot('game_2048');
  }

  private slideLine(line: number[]): [number[], number] {
    const nonZero = line.filter((x: number) => x > 0);
    const merged: number[] = [];
    let pts = 0;
    let i = 0;
    while (i < nonZero.length) {
      if (i + 1 < nonZero.length && nonZero[i] === nonZero[i + 1]) {
        const v = nonZero[i] * 2;
        merged.push(v);
        pts += v;
        i += 2;
      } else {
        merged.push(nonZero[i]);
        i += 1;
      }
    }
    while (merged.length < 4) merged.push(0);
    return [merged, pts];
  }

  private move(dir: string): void {
    if (this.gameOver) return;
    const next = this.grid.slice();
    let gained = 0;
    for (let i = 0; i < 4; i++) {
      const line: number[] = [];
      for (let j = 0; j < 4; j++) {
        const idx = dir === 'L' ? i * 4 + j : dir === 'R' ? i * 4 + (3 - j) : dir === 'U' ? j * 4 + i : (3 - j) * 4 + i;
        line.push(this.grid[idx]);
      }
      const res = this.slideLine(line);
      gained += res[1];
      for (let j = 0; j < 4; j++) {
        const idx = dir === 'L' ? i * 4 + j : dir === 'R' ? i * 4 + (3 - j) : dir === 'U' ? j * 4 + i : (3 - j) * 4 + i;
        next[idx] = res[0][j];
      }
    }
    let changed = false;
    for (let k = 0; k < 16; k++) if (next[k] !== this.grid[k]) changed = true;
    if (!changed) return;
    this.prevGrid = this.grid.slice();
    this.prevScore = this.score;
    this.grid = this.spawn(next);
    this.score += gained;
    if (GameBoxStorage.saveBestScore('game_2048', this.score)) {
      this.bestScore = this.score;
    }
    GameBoxAudio.vibrate(gained > 0 ? 20 : 10);
    GameBoxStorage.saveSnapshot('game_2048', `当前 ${this.score} 分`, `${this.score}|${this.grid.join(',')}`);
    this.checkOver();
  }

  private checkOver(): void {
    for (let i = 0; i < 16; i++) if (this.grid[i] === 0) return;
    for (let r = 0; r < 4; r++) {
      for (let c = 0; c < 4; c++) {
        const v = this.grid[r * 4 + c];
        if (c < 3 && this.grid[r * 4 + c + 1] === v) return;
        if (r < 3 && this.grid[(r + 1) * 4 + c] === v) return;
      }
    }
    this.gameOver = true;
    GameBoxStorage.clearSnapshot('game_2048');
  }

  build() {
    Column({ space: 10 }) {
      Row({ space: 8 }) {
        Button('←')
          .width(36).height(34).fontSize(15).fontColor('#FEF3C7')
          .backgroundColor('#2E2018').border({ width: 1, color: '#F59E0B' }).borderRadius(10)
          .onClick(() => this.onBack())
        Column() {
          Text('🔢 经典 2048').fontSize(15).fontWeight(FontWeight.Bold).fontColor('#FEF3C7')
          Text(`当前 ${this.score} 分 · 最高 ${this.bestScore} 分`).fontSize(11).fontColor('#FCD34D')
        }.layoutWeight(1).alignItems(HorizontalAlign.Center)
        Button('↻')
          .width(36).height(34).fontSize(15).fontColor('#FEF3C7')
          .backgroundColor('#2E2018').border({ width: 1, color: '#F59E0B' }).borderRadius(10)
          .onClick(() => this.restart())
      }.width('100%').padding({ left: 10, right: 10, top: 8 })

      Grid() {
        ForEach(this.grid, (v: number) => {
          GridItem() {
            Text(v > 0 ? `${v}` : '')
              .fontSize(v >= 1024 ? 22 : v >= 128 ? 26 : 30)
              .fontWeight(FontWeight.Bold)
              .fontColor(tileFg(v))
              .width('100%').height('100%').textAlign(TextAlign.Center)
              .backgroundColor(tileBg(v))
              .borderRadius(12)
          }
        })
      }
      .columnsTemplate('1fr 1fr 1fr 1fr')
      .rowsTemplate('1fr 1fr 1fr 1fr')
      .columnsGap(8).rowsGap(8)
      .width('92%').aspectRatio(1)
      .padding(10).backgroundColor('#0F172A').borderRadius(16)
      .gesture(
        PanGesture({ distance: 24 }).onActionEnd((ev: GestureEvent) => {
          if (Math.abs(ev.offsetX) > Math.abs(ev.offsetY)) {
            this.move(ev.offsetX > 0 ? 'R' : 'L');
          } else {
            this.move(ev.offsetY > 0 ? 'D' : 'U');
          }
        })
      )

      // Elder-friendly D-pad
      Column({ space: 6 }) {
        Button('▲').width(84).height(48).fontSize(20).backgroundColor('#92400E').fontColor('#FEF3C7').borderRadius(12).onClick(() => this.move('U'))
        Row({ space: 8 }) {
          Button('◀').width(84).height(48).fontSize(20).backgroundColor('#92400E').fontColor('#FEF3C7').borderRadius(12).onClick(() => this.move('L'))
          Button('▼').width(84).height(48).fontSize(20).backgroundColor('#92400E').fontColor('#FEF3C7').borderRadius(12).onClick(() => this.move('D'))
          Button('▶').width(84).height(48).fontSize(20).backgroundColor('#92400E').fontColor('#FEF3C7').borderRadius(12).onClick(() => this.move('R'))
        }
        Button('↩ 撤销一步').width('60%').height(42).fontSize(14).backgroundColor('#2E2018').fontColor('#FCD34D').borderRadius(12)
          .onClick(() => {
            if (this.prevGrid.length === 16) {
              this.grid = this.prevGrid.slice();
              this.score = this.prevScore;
              this.prevGrid = [];
            }
          })
      }
      .width('100%').alignItems(HorizontalAlign.Center)
    }
    .width('100%').height('100%').backgroundColor('#1A120E')
  }
}
