import { GameBoxStorage } from '../data/GameBoxStorage';
import { GameBoxAudio } from '../audio/GameBoxAudio';

@Component
export struct MinesweeperView {
  onBack: () => void = () => {};
  @State rows: number = 9;
  @State cols: number = 9;
  @State mineCount: number = 10;
  @State mines: boolean[] = [];
  @State revealed: boolean[] = [];
  @State flagged: boolean[] = [];
  @State adj: number[] = [];
  @State flagMode: boolean = false;
  @State started: boolean = false;
  @State over: boolean = false;
  @State won: boolean = false;

  aboutToAppear(): void {
    this.reset(9, 9, 10);
  }

  private reset(r: number, c: number, m: number): void {
    this.rows = r; this.cols = c; this.mineCount = m;
    const n = r * c;
    this.mines = new Array<boolean>(n).fill(false);
    this.revealed = new Array<boolean>(n).fill(false);
    this.flagged = new Array<boolean>(n).fill(false);
    this.adj = new Array<number>(n).fill(0);
    this.started = false; this.over = false; this.won = false;
  }

  private placeMines(safeIdx: number): void {
    const n = this.rows * this.cols;
    const m = new Array<boolean>(n).fill(false);
    let placed = 0;
    while (placed < this.mineCount) {
      const idx = Math.floor(Math.random() * n);
      if (idx === safeIdx || m[idx]) continue;
      m[idx] = true;
      placed++;
    }
    const a = new Array<number>(n).fill(0);
    for (let r = 0; r < this.rows; r++) {
      for (let c = 0; c < this.cols; c++) {
        if (m[r * this.cols + c]) continue;
        let cnt = 0;
        for (let dr = -1; dr <= 1; dr++) {
          for (let dc = -1; dc <= 1; dc++) {
            const nr = r + dr; const nc = c + dc;
            if (nr >= 0 && nr < this.rows && nc >= 0 && nc < this.cols && m[nr * this.cols + nc]) cnt++;
          }
        }
        a[r * this.cols + c] = cnt;
      }
    }
    this.mines = m;
    this.adj = a;
    this.started = true;
  }

  private tapCell(idx: number): void {
    if (this.over || this.won) return;
    if (this.flagMode) {
      if (this.revealed[idx]) return;
      const nf = this.flagged.slice();
      nf[idx] = !nf[idx];
      this.flagged = nf;
      GameBoxAudio.vibrate(12);
      return;
    }
    if (this.flagged[idx] || this.revealed[idx]) return;
    if (!this.started) this.placeMines(idx);
    const nr = this.revealed.slice();
    if (this.mines[idx]) {
      for (let i = 0; i < this.mines.length; i++) if (this.mines[i]) nr[i] = true;
      this.revealed = nr;
      this.over = true;
      GameBoxAudio.vibrate(55);
      return;
    }
    const q: number[] = [idx];
    nr[idx] = true;
    while (q.length > 0) {
      const cur = q.shift() as number;
      if (this.adj[cur] === 0) {
        const r = Math.floor(cur / this.cols);
        const c = cur % this.cols;
        for (let dr = -1; dr <= 1; dr++) {
          for (let dc = -1; dc <= 1; dc++) {
            const rr = r + dr; const cc = c + dc;
            if (rr >= 0 && rr < this.rows && cc >= 0 && cc < this.cols) {
              const ni = rr * this.cols + cc;
              if (!nr[ni] && !this.mines[ni] && !this.flagged[ni]) {
                nr[ni] = true;
                q.push(ni);
              }
            }
          }
        }
      }
    }
    this.revealed = nr;
    GameBoxAudio.vibrate(14);
    let safeLeft = 0;
    for (let i = 0; i < nr.length; i++) if (!this.mines[i] && !nr[i]) safeLeft++;
    if (safeLeft === 0) {
      this.won = true;
      GameBoxStorage.putInt('wins_minesweeper', GameBoxStorage.getInt('wins_minesweeper', 0) + 1);
      GameBoxAudio.vibrate(45);
    }
  }

  private numColor(n: number): string {
    const colors: string[] = ['#94A3B8', '#38BDF8', '#4ADE80', '#F87171', '#A78BFA', '#F59E0B', '#2DD4BF', '#E2E8F0', '#F472B6'];
    return colors[n] ?? '#FFFFFF';
  }

  build() {
    Column({ space: 8 }) {
      Row({ space: 8 }) {
        Button('←').width(36).height(34).fontSize(15).fontColor('#ECFDF5').backgroundColor('#143326').border({ width: 1, color: '#22C55E' }).borderRadius(10).onClick(() => this.onBack())
        Column() {
          Text('💣 经典扫雷').fontSize(15).fontWeight(FontWeight.Bold).fontColor('#ECFDF5')
          Text(this.won ? '🏆 全部排雷成功！' : this.over ? '💥 踩到地雷啦！' : `${this.rows}×${this.cols} · ${this.mineCount}颗雷`)
            .fontSize(11).fontColor('#86EFAC')
        }.layoutWeight(1).alignItems(HorizontalAlign.Center)
        Button('↻').width(36).height(34).fontSize(15).fontColor('#ECFDF5').backgroundColor('#143326').border({ width: 1, color: '#22C55E' }).borderRadius(10).onClick(() => this.reset(this.rows, this.cols, this.mineCount))
      }.width('100%').padding({ left: 10, right: 10, top: 8 })

      Row({ space: 6 }) {
        Button('初级 9×9').layoutWeight(1).height(36).fontSize(12).backgroundColor(this.rows === 9 ? '#16A34A' : '#1E293B').fontColor('#FFFFFF').borderRadius(10).onClick(() => this.reset(9, 9, 10))
        Button('中级 11×11').layoutWeight(1).height(36).fontSize(12).backgroundColor(this.rows === 11 ? '#16A34A' : '#1E293B').fontColor('#FFFFFF').borderRadius(10).onClick(() => this.reset(11, 11, 20))
      }.width('94%')

      Grid() {
        ForEach(this.revealed, (isRev: boolean, idx: number) => {
          GridItem() {
            Text(isRev ? (this.mines[idx] ? '💣' : (this.adj[idx] > 0 ? `${this.adj[idx]}` : '')) : (this.flagged[idx] ? '🚩' : ''))
              .fontSize(this.cols > 9 ? 13 : 16)
              .fontWeight(FontWeight.Bold)
              .fontColor(this.numColor(this.adj[idx]))
              .width('100%').height('100%').textAlign(TextAlign.Center)
              .backgroundColor(isRev ? (this.mines[idx] ? '#7F1D1D' : '#0F172A') : '#1E3A2F')
              .borderRadius(6)
              .border({ width: 1, color: isRev ? '#334155' : '#4ADE80' })
              .onClick(() => this.tapCell(idx))
          }
        })
      }
      .columnsTemplate(this.cols === 9 ? '1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr' : '1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr')
      .rowsTemplate(this.rows === 9 ? '1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr' : '1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr')
      .columnsGap(3).rowsGap(3)
      .width('94%').aspectRatio(1)
      .padding(6).backgroundColor('#091510').borderRadius(12)

      Row({ space: 8 }) {
        Button(this.flagMode ? '🚩 当前：插旗模式' : '⛏️ 当前：翻开模式')
          .layoutWeight(1).height(46).fontSize(14).fontWeight(FontWeight.Bold)
          .backgroundColor(this.flagMode ? '#B45309' : '#16A34A').fontColor('#FFFFFF').borderRadius(12)
          .onClick(() => { this.flagMode = !this.flagMode; })
      }.width('94%').padding({ bottom: 10 })
    }.width('100%').height('100%').backgroundColor('#08130E').alignItems(HorizontalAlign.Center)
  }
}
