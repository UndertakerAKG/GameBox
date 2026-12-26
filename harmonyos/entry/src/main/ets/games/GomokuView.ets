import { GameBoxStorage } from '../data/GameBoxStorage';
import { GameBoxAudio } from '../audio/GameBoxAudio';

@Component
export struct GomokuView {
  onBack: () => void = () => {};
  private readonly boardSize: number = 15;
  @State board: number[] = new Array<number>(225).fill(0); // 0=empty, 1=black, 2=white
  @State turn: number = 1;
  @State winner: number = 0;
  @State vsAi: boolean = true;
  private moves: number[] = [];

  private restart(): void {
    this.board = new Array<number>(225).fill(0);
    this.turn = 1;
    this.winner = 0;
    this.moves = [];
  }

  private checkWin(cells: number[], idx: number, player: number): boolean {
    const r0 = Math.floor(idx / 15);
    const c0 = idx % 15;
    const dirs: number[][] = [[1, 0], [0, 1], [1, 1], [1, -1]];
    for (let d = 0; d < 4; d++) {
      let cnt = 1;
      for (let s = 1; s < 5; s++) {
        const r = r0 + dirs[d][0] * s;
        const c = c0 + dirs[d][1] * s;
        if (r >= 0 && r < 15 && c >= 0 && c < 15 && cells[r * 15 + c] === player) cnt++; else break;
      }
      for (let s = 1; s < 5; s++) {
        const r = r0 - dirs[d][0] * s;
        const c = c0 - dirs[d][1] * s;
        if (r >= 0 && r < 15 && c >= 0 && c < 15 && cells[r * 15 + c] === player) cnt++; else break;
      }
      if (cnt >= 5) return true;
    }
    return false;
  }

  private evalCell(cells: number[], idx: number, player: number): number {
    const r0 = Math.floor(idx / 15);
    const c0 = idx % 15;
    const dirs: number[][] = [[1, 0], [0, 1], [1, 1], [1, -1]];
    let score = 0;
    for (let d = 0; d < 4; d++) {
      let cnt = 1;
      let open = 0;
      for (let s = 1; s < 5; s++) {
        const r = r0 + dirs[d][0] * s;
        const c = c0 + dirs[d][1] * s;
        if (r < 0 || r >= 15 || c < 0 || c >= 15) break;
        if (cells[r * 15 + c] === player) cnt++;
        else { if (cells[r * 15 + c] === 0) open++; break; }
      }
      for (let s = 1; s < 5; s++) {
        const r = r0 - dirs[d][0] * s;
        const c = c0 - dirs[d][1] * s;
        if (r < 0 || r >= 15 || c < 0 || c >= 15) break;
        if (cells[r * 15 + c] === player) cnt++;
        else { if (cells[r * 15 + c] === 0) open++; break; }
      }
      if (cnt >= 5) score += 100000;
      else if (cnt === 4 && open === 2) score += 12000;
      else if (cnt === 4 && open === 1) score += 2500;
      else if (cnt === 3 && open === 2) score += 1600;
      else if (cnt === 2 && open === 2) score += 160;
    }
    return score;
  }

  private pickAiMove(cells: number[]): number {
    let bestIdx = 112;
    let bestScore = -1;
    for (let i = 0; i < 225; i++) {
      if (cells[i] !== 0) continue;
      const sc = this.evalCell(cells, i, 2) * 1.15 + this.evalCell(cells, i, 1) + (7 - Math.abs(Math.floor(i / 15) - 7)) * 2 + (7 - Math.abs((i % 15) - 7)) * 2;
      if (sc > bestScore) {
        bestScore = sc;
        bestIdx = i;
      }
    }
    return bestIdx;
  }

  private place(idx: number): void {
    if (this.winner !== 0 || this.board[idx] !== 0) return;
    const next = this.board.slice();
    next[idx] = this.turn;
    this.moves.push(idx);
    GameBoxAudio.vibrate(14);
    if (this.checkWin(next, idx, this.turn)) {
      this.board = next;
      this.winner = this.turn;
      if (this.turn === 1) GameBoxStorage.putInt('wins_gomoku', GameBoxStorage.getInt('wins_gomoku', 0) + 1);
      return;
    }
    if (this.vsAi && this.turn === 1) {
      const aiIdx = this.pickAiMove(next);
      next[aiIdx] = 2;
      this.moves.push(aiIdx);
      this.board = next;
      if (this.checkWin(next, aiIdx, 2)) this.winner = 2;
      this.turn = 1;
    } else {
      this.board = next;
      this.turn = this.turn === 1 ? 2 : 1;
    }
  }

  build() {
    Column({ space: 8 }) {
      Row({ space: 8 }) {
        Button('←')
          .width(36).height(34).fontSize(15).fontColor('#FEF3C7')
          .backgroundColor('#332519').border({ width: 1, color: '#D97706' }).borderRadius(10)
          .onClick(() => this.onBack())
        Column() {
          Text('⚫ 五子棋大师').fontSize(15).fontWeight(FontWeight.Bold).fontColor('#FEF3C7')
          Text(this.winner === 1 ? '🏆 黑棋获胜！' : this.winner === 2 ? '⚪ 白棋获胜！' : (this.turn === 1 ? '轮到黑棋落子' : '轮到白棋落子'))
            .fontSize(11).fontColor('#FDE68A')
        }.layoutWeight(1).alignItems(HorizontalAlign.Center)
        Button('↻')
          .width(36).height(34).fontSize(15).fontColor('#FEF3C7')
          .backgroundColor('#332519').border({ width: 1, color: '#D97706' }).borderRadius(10)
          .onClick(() => this.restart())
      }.width('100%').padding({ left: 10, right: 10, top: 8 })

      Grid() {
        ForEach(this.board, (cell: number, idx: number) => {
          GridItem() {
            Stack() {
              if (cell === 1) {
                Row().width('84%').height('84%').borderRadius(99).backgroundColor('#111827').border({ width: 1, color: '#475569' })
              } else if (cell === 2) {
                Row().width('84%').height('84%').borderRadius(99).backgroundColor('#F8FAFC').border({ width: 1, color: '#94A3B8' })
              }
            }
            .width('100%').height('100%')
            .border({ width: 0.5, color: '#78350F' })
            .onClick(() => this.place(idx))
          }
        })
      }
      .columnsTemplate('1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr')
      .rowsTemplate('1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr')
      .width('95%').aspectRatio(1)
      .backgroundColor('#D9A05B').borderRadius(10).border({ width: 2, color: '#78350F' }).padding(4)

      Row({ space: 8 }) {
        Button(this.vsAi ? '🤖 人机对战' : '👥 双人同屏')
          .layoutWeight(1).height(44).fontSize(14).backgroundColor('#332519').fontColor('#FEF3C7').borderRadius(12)
          .onClick(() => { this.vsAi = !this.vsAi; this.restart(); })
        Button('↩ 悔棋')
          .layoutWeight(1).height(44).fontSize(14).backgroundColor('#332519').fontColor('#FEF3C7').borderRadius(12)
          .onClick(() => {
            const steps = this.vsAi ? 2 : 1;
            const next = this.board.slice();
            for (let k = 0; k < steps && this.moves.length > 0; k++) {
              const last = this.moves.pop() as number;
              next[last] = 0;
            }
            this.board = next;
            this.winner = 0;
            this.turn = 1;
          })
      }.width('95%').padding({ bottom: 10 })
    }
    .width('100%').height('100%').backgroundColor('#1E1610').alignItems(HorizontalAlign.Center)
  }
}
