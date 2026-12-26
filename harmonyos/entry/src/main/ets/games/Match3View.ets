import { GameBoxStorage } from '../data/GameBoxStorage';
import { GameBoxAudio } from '../audio/GameBoxAudio';

const GEM_ICONS: string[] = ['💎', '🔴', '🟡', '🟢', '🟣', '🔶'];

@Component
export struct Match3View {
  onBack: () => void = () => {};
  private readonly sizeN: number = 8;
  @State cells: number[] = [];
  @State selected: number = -1;
  @State score: number = 0;
  @State bestScore: number = GameBoxStorage.getBestScore('match3');

  aboutToAppear(): void {
    this.restart();
  }

  private restart(): void {
    const arr: number[] = [];
    for (let i = 0; i < 64; i++) arr.push(Math.floor(Math.random() * 6));
    this.cells = this.resolveMatches(arr, false);
    this.score = 0;
    this.selected = -1;
  }

  private findMatched(arr: number[]): boolean[] {
    const mark = new Array<boolean>(64).fill(false);
    for (let r = 0; r < 8; r++) {
      for (let c = 0; c < 6; c++) {
        const v = arr[r * 8 + c];
        if (v >= 0 && v === arr[r * 8 + c + 1] && v === arr[r * 8 + c + 2]) {
          mark[r * 8 + c] = true; mark[r * 8 + c + 1] = true; mark[r * 8 + c + 2] = true;
        }
      }
    }
    for (let c = 0; c < 8; c++) {
      for (let r = 0; r < 6; r++) {
        const v = arr[r * 8 + c];
        if (v >= 0 && v === arr[(r + 1) * 8 + c] && v === arr[(r + 2) * 8 + c]) {
          mark[r * 8 + c] = true; mark[(r + 1) * 8 + c] = true; mark[(r + 2) * 8 + c] = true;
        }
      }
    }
    return mark;
  }

  private resolveMatches(src: number[], award: boolean): number[] {
    let cur = src.slice();
    for (let loop = 0; loop < 12; loop++) {
      const m = this.findMatched(cur);
      let cnt = 0;
      for (let i = 0; i < 64; i++) if (m[i]) { cur[i] = -1; cnt++; }
      if (cnt === 0) break;
      if (award) {
        this.score += cnt * 15;
        if (GameBoxStorage.saveBestScore('match3', this.score)) this.bestScore = this.score;
      }
      for (let c = 0; c < 8; c++) {
        let w = 7;
        for (let r = 7; r >= 0; r--) {
          if (cur[r * 8 + c] >= 0) {
            const v = cur[r * 8 + c]; cur[r * 8 + c] = -1; cur[w * 8 + c] = v; w--;
          }
        }
        while (w >= 0) { cur[w * 8 + c] = Math.floor(Math.random() * 6); w--; }
      }
    }
    return cur;
  }

  private tapCell(idx: number): void {
    if (this.selected < 0) {
      this.selected = idx;
      GameBoxAudio.vibrate(10);
      return;
    }
    if (this.selected === idx) { this.selected = -1; return; }
    const r1 = Math.floor(this.selected / 8); const c1 = this.selected % 8;
    const r2 = Math.floor(idx / 8); const c2 = idx % 8;
    if (Math.abs(r1 - r2) + Math.abs(c1 - c2) !== 1) {
      this.selected = idx;
      return;
    }
    const cand = this.cells.slice();
    const tmp = cand[this.selected]; cand[this.selected] = cand[idx]; cand[idx] = tmp;
    const matched = this.findMatched(cand);
    if (matched.some((v: boolean) => v)) {
      this.cells = this.resolveMatches(cand, true);
      GameBoxAudio.vibrate(24);
    } else {
      GameBoxAudio.vibrate(30);
    }
    this.selected = -1;
  }

  build() {
    Column({ space: 10 }) {
      Row({ space: 8 }) {
        Button('←').width(36).height(34).fontSize(15).fontColor('#CFFAFE').backgroundColor('#083344').border({ width: 1, color: '#06B6D4' }).borderRadius(10).onClick(() => this.onBack())
        Column() {
          Text('💎 宝石消消乐').fontSize(15).fontWeight(FontWeight.Bold).fontColor('#CFFAFE')
          Text(`得分 ${this.score} · 最高 ${this.bestScore}`).fontSize(11).fontColor('#67E8F9')
        }.layoutWeight(1).alignItems(HorizontalAlign.Center)
        Button('↻').width(36).height(34).fontSize(15).fontColor('#CFFAFE').backgroundColor('#083344').border({ width: 1, color: '#06B6D4' }).borderRadius(10).onClick(() => this.restart())
      }.width('100%').padding({ left: 10, right: 10, top: 8 })

      Grid() {
        ForEach(this.cells, (g: number, idx: number) => {
          GridItem() {
            Text(GEM_ICONS[g % GEM_ICONS.length])
              .fontSize(22).width('100%').height('100%').textAlign(TextAlign.Center)
              .backgroundColor(idx === this.selected ? '#155E75' : '#0E2433')
              .borderRadius(8)
              .border({ width: idx === this.selected ? 2 : 1, color: idx === this.selected ? '#FDE047' : '#1E3A5F' })
              .onClick(() => this.tapCell(idx))
          }
        })
      }
      .columnsTemplate('1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr')
      .rowsTemplate('1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr')
      .columnsGap(4).rowsGap(4)
      .width('94%').aspectRatio(1).padding(6).backgroundColor('#061522').borderRadius(14)
    }.width('100%').height('100%').backgroundColor('#05121D').alignItems(HorizontalAlign.Center)
  }
}
