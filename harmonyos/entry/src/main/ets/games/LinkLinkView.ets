import { GameBoxStorage } from '../data/GameBoxStorage';
import { GameBoxAudio } from '../audio/GameBoxAudio';

const FRUITS: string[] = ['🍓', '🍋', '🍇', '🍉', '🍑', '🍒', '🥝', '🍍', '🥑', '🍊', '🥥', '🍏'];

interface FNode { r: number; c: number; dir: number; turns: number; }

@Component
export struct LinkLinkView {
  onBack: () => void = () => {};
  private readonly rows: number = 8;
  private readonly cols: number = 6;
  @State cells: number[] = [];
  @State selected: number = -1;
  @State score: number = 0;
  @State stage: number = GameBoxStorage.getLatestStage('linklink', 1);

  aboutToAppear(): void {
    this.startStage(this.stage);
  }

  private startStage(lvl: number): void {
    this.stage = lvl;
    const arr: number[] = [];
    const pairs = (this.rows * this.cols) / 2;
    const types = Math.min(FRUITS.length, 6 + Math.floor(lvl / 2));
    for (let i = 0; i < pairs; i++) {
      const f = i % types; arr.push(f); arr.push(f);
    }
    for (let i = arr.length - 1; i > 0; i--) {
      const j = Math.floor(Math.random() * (i + 1));
      const t = arr[i]; arr[i] = arr[j]; arr[j] = t;
    }
    this.cells = arr;
    this.selected = -1;
  }

  private canLink(a: number, b: number): boolean {
    if (a === b || this.cells[a] < 0 || this.cells[a] !== this.cells[b]) return false;
    const pR = this.rows + 2; const pC = this.cols + 2;
    const sr = Math.floor(a / this.cols) + 1; const sc = (a % this.cols) + 1;
    const tr = Math.floor(b / this.cols) + 1; const tc = (b % this.cols) + 1;
    const ok = (r: number, c: number): boolean => (r === tr && c === tc) || r === 0 || r === pR - 1 || c === 0 || c === pC - 1 || this.cells[(r - 1) * this.cols + (c - 1)] < 0;
    const dirs: number[][] = [[-1, 0], [1, 0], [0, -1], [0, 1]];
    const best = new Array<number>(pR * pC * 4).fill(99);
    const q: FNode[] = [];
    for (let d = 0; d < 4; d++) {
      const nr = sr + dirs[d][0]; const nc = sc + dirs[d][1];
      if (nr >= 0 && nr < pR && nc >= 0 && nc < pC && ok(nr, nc)) { best[(nr * pC + nc) * 4 + d] = 0; q.push({ r: nr, c: nc, dir: d, turns: 0 }); }
    }
    while (q.length > 0) {
      const cur = q.shift() as FNode;
      if (cur.r === tr && cur.c === tc) return true;
      for (let d = 0; d < 4; d++) {
        const nt = cur.turns + (d === cur.dir ? 0 : 1);
        if (nt > 2) continue;
        const nr = cur.r + dirs[d][0]; const nc = cur.c + dirs[d][1];
        if (nr >= 0 && nr < pR && nc >= 0 && nc < pC && ok(nr, nc)) {
          const k = (nr * pC + nc) * 4 + d;
          if (nt < best[k]) { best[k] = nt; q.push({ r: nr, c: nc, dir: d, turns: nt }); }
        }
      }
    }
    return false;
  }

  private tap(idx: number): void {
    if (this.cells[idx] < 0) return;
    if (this.selected < 0) { this.selected = idx; GameBoxAudio.vibrate(10); return; }
    if (this.selected === idx) { this.selected = -1; return; }
    if (this.canLink(this.selected, idx)) {
      const next = this.cells.slice();
      next[this.selected] = -1; next[idx] = -1;
      this.cells = next;
      this.selected = -1;
      this.score += 20;
      GameBoxStorage.saveBestScore('linklink', this.score);
      GameBoxAudio.vibrate(20);
      if (next.every((v: number) => v < 0)) {
        const nl = GameBoxStorage.advanceLatestStage('linklink', this.stage + 1);
        this.startStage(nl);
      }
    } else {
      this.selected = idx;
    }
  }

  build() {
    Column({ space: 8 }) {
      Row({ space: 8 }) {
        Button('←').width(36).height(34).fontSize(15).fontColor('#FCE7F3').backgroundColor('#500724').border({ width: 1, color: '#EC4899' }).borderRadius(10).onClick(() => this.onBack())
        Column() {
          Text(`🍓 水果连连看 · 第 ${this.stage} 关`).fontSize(15).fontWeight(FontWeight.Bold).fontColor('#FCE7F3')
          Text(`得分 ${this.score}`).fontSize(11).fontColor('#F9A8D4')
        }.layoutWeight(1).alignItems(HorizontalAlign.Center)
        Button('↻').width(36).height(34).fontSize(15).fontColor('#FCE7F3').backgroundColor('#500724').border({ width: 1, color: '#EC4899' }).borderRadius(10).onClick(() => this.startStage(this.stage))
      }.width('100%').padding({ left: 10, right: 10, top: 8 })

      Grid() {
        ForEach(this.cells, (f: number, idx: number) => {
          GridItem() {
            Text(f >= 0 ? FRUITS[f % FRUITS.length] : '')
              .fontSize(24).width('100%').height('100%').textAlign(TextAlign.Center)
              .backgroundColor(f < 0 ? Color.Transparent : (idx === this.selected ? '#9D174D' : '#2A1026'))
              .borderRadius(10)
              .border({ width: f < 0 ? 0 : (idx === this.selected ? 2 : 1), color: idx === this.selected ? '#FDE047' : '#831843' })
              .onClick(() => this.tap(idx))
          }
        })
      }
      .columnsTemplate('1fr 1fr 1fr 1fr 1fr 1fr')
      .rowsTemplate('1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr')
      .columnsGap(5).rowsGap(5)
      .width('94%').layoutWeight(1).padding(8)
    }.width('100%').height('100%').backgroundColor('#1A0614').alignItems(HorizontalAlign.Center)
  }
}
