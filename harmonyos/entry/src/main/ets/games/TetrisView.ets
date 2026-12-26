import { GameBoxStorage } from '../data/GameBoxStorage';
import { GameBoxAudio } from '../audio/GameBoxAudio';

const TET_SHAPES: number[][][] = [
  [[0, 0], [1, 0], [2, 0], [3, 0]], // I
  [[0, 0], [1, 0], [0, 1], [1, 1]], // O
  [[1, 0], [0, 1], [1, 1], [2, 1]], // T
  [[1, 0], [2, 0], [0, 1], [1, 1]], // S
  [[0, 0], [1, 0], [1, 1], [2, 1]], // Z
  [[0, 0], [0, 1], [1, 1], [2, 1]], // J
  [[2, 0], [0, 1], [1, 1], [2, 1]]  // L
];
const TET_COLORS: string[] = ['#06B6D4', '#FACC15', '#A855F7', '#22C55E', '#EF4444', '#3B82F6', '#F97316'];

@Component
export struct TetrisView {
  onBack: () => void = () => {};
  private readonly cols: number = 10;
  private readonly rows: number = 18;
  @State board: number[] = new Array<number>(180).fill(-1);
  @State curCells: number[][] = [];
  @State curColor: number = 0;
  @State curX: number = 3;
  @State curY: number = 0;
  @State score: number = 0;
  @State bestScore: number = GameBoxStorage.getBestScore('tetris');
  @State over: boolean = false;
  private timerId: number = -1;

  aboutToAppear(): void {
    this.restart();
    this.timerId = setInterval(() => this.stepDown(), 480);
  }

  aboutToDisappear(): void {
    if (this.timerId >= 0) clearInterval(this.timerId);
  }

  private restart(): void {
    this.board = new Array<number>(this.rows * this.cols).fill(-1);
    this.score = 0;
    this.over = false;
    this.spawn();
  }

  private spawn(): void {
    const k = Math.floor(Math.random() * TET_SHAPES.length);
    this.curColor = k;
    this.curCells = TET_SHAPES[k].map((pt: number[]) => [pt[0], pt[1]]);
    this.curX = 3;
    this.curY = 0;
    if (!this.fits(this.curCells, this.curX, this.curY)) {
      this.over = true;
    }
  }

  private fits(cells: number[][], ox: number, oy: number): boolean {
    for (let i = 0; i < cells.length; i++) {
      const x = ox + cells[i][0];
      const y = oy + cells[i][1];
      if (x < 0 || x >= this.cols || y >= this.rows) return false;
      if (y >= 0 && this.board[y * this.cols + x] >= 0) return false;
    }
    return true;
  }

  private moveX(dx: number): void {
    if (!this.over && this.fits(this.curCells, this.curX + dx, this.curY)) {
      this.curX += dx;
      GameBoxAudio.vibrate(10);
    }
  }

  private rotatePiece(): void {
    if (this.over) return;
    const rot = this.curCells.map((pt: number[]) => [2 - pt[1], pt[0]]);
    if (this.fits(rot, this.curX, this.curY)) {
      this.curCells = rot;
      GameBoxAudio.vibrate(12);
    }
  }

  private hardDrop(): void {
    if (this.over) return;
    while (this.fits(this.curCells, this.curX, this.curY + 1)) this.curY++;
    this.lockAndClear();
  }

  private stepDown(): void {
    if (this.over) return;
    if (this.fits(this.curCells, this.curX, this.curY + 1)) {
      this.curY++;
    } else {
      this.lockAndClear();
    }
  }

  private lockAndClear(): void {
    const next = this.board.slice();
    for (let i = 0; i < this.curCells.length; i++) {
      const x = this.curX + this.curCells[i][0];
      const y = this.curY + this.curCells[i][1];
      if (y >= 0 && y < this.rows && x >= 0 && x < this.cols) {
        next[y * this.cols + x] = this.curColor;
      }
    }
    let cleared = 0;
    const keptRows: number[][] = [];
    for (let r = 0; r < this.rows; r++) {
      const row = next.slice(r * this.cols, (r + 1) * this.cols);
      if (row.every((v: number) => v >= 0)) {
        cleared++;
      } else {
        keptRows.push(row);
      }
    }
    while (keptRows.length < this.rows) keptRows.unshift(new Array<number>(this.cols).fill(-1));
    const flat: number[] = [];
    for (let r = 0; r < this.rows; r++) for (let c = 0; c < this.cols; c++) flat.push(keptRows[r][c]);
    this.board = flat;
    if (cleared > 0) {
      this.score += cleared * cleared * 100;
      if (GameBoxStorage.saveBestScore('tetris', this.score)) this.bestScore = this.score;
      GameBoxAudio.vibrate(30);
    }
    this.spawn();
  }

  private cellColorAt(idx: number): string {
    const r = Math.floor(idx / this.cols);
    const c = idx % this.cols;
    for (let i = 0; i < this.curCells.length; i++) {
      if (this.curX + this.curCells[i][0] === c && this.curY + this.curCells[i][1] === r) {
        return TET_COLORS[this.curColor];
      }
    }
    const v = this.board[idx];
    return v >= 0 ? TET_COLORS[v % TET_COLORS.length] : '#0F172A';
  }

  build() {
    Column({ space: 6 }) {
      Row({ space: 8 }) {
        Button('←').width(36).height(34).fontSize(15).fontColor('#E0E7FF').backgroundColor('#1E1B4B').border({ width: 1, color: '#6366F1' }).borderRadius(10).onClick(() => this.onBack())
        Column() {
          Text('🧱 俄罗斯方块').fontSize(15).fontWeight(FontWeight.Bold).fontColor('#E0E7FF')
          Text(this.over ? `游戏结束 · 得分 ${this.score}` : `得分 ${this.score} · 最高 ${this.bestScore}`).fontSize(11).fontColor('#A5B4FC')
        }.layoutWeight(1).alignItems(HorizontalAlign.Center)
        Button('↻').width(36).height(34).fontSize(15).fontColor('#E0E7FF').backgroundColor('#1E1B4B').border({ width: 1, color: '#6366F1' }).borderRadius(10).onClick(() => this.restart())
      }.width('100%').padding({ left: 10, right: 10, top: 6 })

      Grid() {
        ForEach(Array.from({ length: 180 }, (_v: Object, i: number) => i), (idx: number) => {
          GridItem() {
            Row().width('100%').height('100%').borderRadius(3).backgroundColor(this.cellColorAt(idx))
          }
        })
      }
      .columnsTemplate('1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr')
      .rowsTemplate('1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr')
      .columnsGap(1.5).rowsGap(1.5)
      .layoutWeight(1).aspectRatio(10 / 18)
      .padding(6).backgroundColor('#050816').borderRadius(12).border({ width: 1.5, color: '#6366F1' })

      Row({ space: 8 }) {
        Button('◀').layoutWeight(1).height(48).fontSize(20).backgroundColor('#312E81').fontColor('#E0E7FF').borderRadius(12).onClick(() => this.moveX(-1))
        Button('🔄 旋转').layoutWeight(1.2).height(48).fontSize(15).backgroundColor('#4F46E5').fontColor('#FFFFFF').borderRadius(12).onClick(() => this.rotatePiece())
        Button('⚡ 瞬落').layoutWeight(1.2).height(48).fontSize(15).backgroundColor('#7C3AED').fontColor('#FFFFFF').borderRadius(12).onClick(() => this.hardDrop())
        Button('▶').layoutWeight(1).height(48).fontSize(20).backgroundColor('#312E81').fontColor('#E0E7FF').borderRadius(12).onClick(() => this.moveX(1))
      }.width('94%').padding({ bottom: 10 })
    }.width('100%').height('100%').backgroundColor('#070A19').alignItems(HorizontalAlign.Center)
  }
}
