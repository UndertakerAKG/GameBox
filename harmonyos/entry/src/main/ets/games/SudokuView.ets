import { GameBoxStorage } from '../data/GameBoxStorage';
import { GameBoxAudio } from '../audio/GameBoxAudio';

const SUDOKU_SOLUTIONS: string[] = [
  '534678912672195348198342567859761423426853791713924856961537284287419635345286179',
  '483921657967345821251876493548132976729564138136798245372689514814253769695417382'
];
const SUDOKU_MASKS: string[] = [
  '110010000100111000011000010100010001100101001100010001010000110000111001000010011',
  '001010100100101001010000010100010001010101010100010001010000010100101001001010100'
];

@Component
export struct SudokuView {
  onBack: () => void = () => {};
  @State puzzleIdx: number = 0;
  @State cells: number[] = [];
  @State fixed: boolean[] = [];
  @State selected: number = -1;
  @State won: boolean = false;
  private solution: number[] = [];

  aboutToAppear(): void {
    this.loadPuzzle(0);
  }

  private loadPuzzle(idx: number): void {
    this.puzzleIdx = idx % SUDOKU_SOLUTIONS.length;
    const solStr = SUDOKU_SOLUTIONS[this.puzzleIdx];
    const maskStr = SUDOKU_MASKS[this.puzzleIdx];
    const sol: number[] = [];
    const c: number[] = [];
    const f: boolean[] = [];
    for (let i = 0; i < 81; i++) {
      const v = Number.parseInt(solStr[i], 10);
      sol.push(v);
      const isFixed = maskStr[i] === '1';
      f.push(isFixed);
      c.push(isFixed ? v : 0);
    }
    this.solution = sol;
    this.cells = c;
    this.fixed = f;
    this.selected = -1;
    this.won = false;
  }

  private putDigit(d: number): void {
    if (this.selected < 0 || this.fixed[this.selected] || this.won) return;
    const next = this.cells.slice();
    next[this.selected] = d;
    this.cells = next;
    GameBoxAudio.vibrate(12);
    let ok = true;
    for (let i = 0; i < 81; i++) if (next[i] !== this.solution[i]) { ok = false; break; }
    if (ok) {
      this.won = true;
      GameBoxStorage.putInt('wins_sudoku', GameBoxStorage.getInt('wins_sudoku', 0) + 1);
    }
  }

  build() {
    Column({ space: 8 }) {
      Row({ space: 8 }) {
        Button('←').width(36).height(34).fontSize(15).fontColor('#E0F2FE').backgroundColor('#0F2940').border({ width: 1, color: '#38BDF8' }).borderRadius(10).onClick(() => this.onBack())
        Column() {
          Text('🧩 数独谜阵').fontSize(15).fontWeight(FontWeight.Bold).fontColor('#E0F2FE')
          Text(this.won ? '🎉 九宫格全部破解！' : `第 ${this.puzzleIdx + 1} 题 · 点击空格填数`).fontSize(11).fontColor('#7DD3FC')
        }.layoutWeight(1).alignItems(HorizontalAlign.Center)
        Button('换题').height(34).fontSize(12).fontColor('#E0F2FE').backgroundColor('#0F2940').border({ width: 1, color: '#38BDF8' }).borderRadius(10).onClick(() => this.loadPuzzle(this.puzzleIdx + 1))
      }.width('100%').padding({ left: 10, right: 10, top: 8 })

      Grid() {
        ForEach(this.cells, (v: number, idx: number) => {
          GridItem() {
            Text(v > 0 ? `${v}` : '')
              .fontSize(17)
              .fontWeight(this.fixed[idx] ? FontWeight.Bold : FontWeight.Medium)
              .fontColor(this.fixed[idx] ? '#F8FAFC' : (v > 0 && v !== this.solution[idx]) ? '#F87171' : '#38BDF8')
              .width('100%').height('100%').textAlign(TextAlign.Center)
              .backgroundColor(idx === this.selected ? '#1D4ED8' : ((Math.floor(Math.floor(idx / 9) / 3) + Math.floor((idx % 9) / 3)) % 2 === 0 ? '#111C2D' : '#18263B'))
              .border({ width: 0.5, color: '#334155' })
              .onClick(() => { this.selected = idx; })
          }
        })
      }
      .columnsTemplate('1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr')
      .rowsTemplate('1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr')
      .width('95%').aspectRatio(1)
      .border({ width: 2, color: '#38BDF8' }).borderRadius(8)

      Row({ space: 4 }) {
        ForEach([1, 2, 3, 4, 5, 6, 7, 8, 9], (d: number) => {
          Button(`${d}`).layoutWeight(1).height(46).fontSize(17).fontWeight(FontWeight.Bold).backgroundColor('#0F2940').fontColor('#E0F2FE').borderRadius(10)
            .onClick(() => this.putDigit(d))
        })
      }.width('95%')

      Row({ space: 8 }) {
        Button('擦除').layoutWeight(1).height(42).fontSize(14).backgroundColor('#1E293B').fontColor('#E2E8F0').borderRadius(10).onClick(() => this.putDigit(0))
        Button('💡 提示一格').layoutWeight(1).height(42).fontSize(14).backgroundColor('#0284C7').fontColor('#FFFFFF').borderRadius(10).onClick(() => {
          if (this.selected >= 0 && !this.fixed[this.selected]) this.putDigit(this.solution[this.selected]);
        })
      }.width('95%').padding({ bottom: 10 })
    }.width('100%').height('100%').backgroundColor('#09131F').alignItems(HorizontalAlign.Center)
  }
}
