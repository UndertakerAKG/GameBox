import { GameBoxStorage } from '../data/GameBoxStorage';
import { GameBoxAudio } from '../audio/GameBoxAudio';

const BOTTLE_COLORS: string[] = [
  '#EF4444', '#3B82F6', '#22C55E', '#F59E0B',
  '#A855F7', '#06B6D4', '#EC4899', '#84CC16',
  '#F97316', '#6366F1'
];

function generateWaterSortLevel(level: number): number[][] {
  const numColors = Math.min(10, Math.max(3, 3 + Math.floor((level - 1) / 3)));
  const pool: number[] = [];
  for (let c = 0; c < numColors; c++) {
    for (let k = 0; k < 4; k++) pool.push(c);
  }
  // Deterministic seeded shuffle per level so each level is reproducible
  let seed = level * 2654435761;
  const nextRand = (): number => {
    seed = (seed * 1664525 + 1013904223) >>> 0;
    return seed / 4294967296;
  };
  for (let i = pool.length - 1; i > 0; i--) {
    const j = Math.floor(nextRand() * (i + 1));
    const tmp = pool[i]; pool[i] = pool[j]; pool[j] = tmp;
  }
  const bottles: number[][] = [];
  for (let b = 0; b < numColors; b++) {
    bottles.push(pool.slice(b * 4, b * 4 + 4));
  }
  bottles.push([]);
  bottles.push([]);
  return bottles;
}

function isBottleComplete(b: number[]): boolean {
  return b.length === 4 && b[0] === b[1] && b[1] === b[2] && b[2] === b[3];
}

function isWaterSortSolved(bottles: number[][]): boolean {
  for (let i = 0; i < bottles.length; i++) {
    if (bottles[i].length > 0 && !isBottleComplete(bottles[i])) return false;
  }
  return true;
}

@Component
export struct WaterSortView {
  onBack: () => void = () => {};
  @State level: number = GameBoxStorage.getLatestStage('water_sort', 1);
  @State latestLevel: number = GameBoxStorage.getLatestStage('water_sort', 1);
  @State bottles: number[][] = [];
  @State selectedIdx: number = -1;
  @State moves: number = 0;
  @State showWin: boolean = false;
  @State extraAdded: number = 0;
  private history: string[] = [];

  aboutToAppear(): void {
    this.loadLevel(this.level);
  }

  private cloneBottles(src: number[][]): number[][] {
    const out: number[][] = [];
    for (let i = 0; i < src.length; i++) out.push(src[i].slice());
    return out;
  }

  private loadLevel(lvl: number): void {
    this.level = Math.max(1, lvl);
    this.bottles = generateWaterSortLevel(this.level);
    this.selectedIdx = -1;
    this.moves = 0;
    this.extraAdded = 0;
    this.history = [];
    this.showWin = false;
  }

  private onBottleTap(idx: number): void {
    if (this.showWin) return;
    if (this.selectedIdx < 0) {
      if (this.bottles[idx].length > 0 && !isBottleComplete(this.bottles[idx])) {
        this.selectedIdx = idx;
        GameBoxAudio.vibrate(12);
      }
      return;
    }
    if (this.selectedIdx === idx) {
      this.selectedIdx = -1;
      return;
    }
    const src = this.bottles[this.selectedIdx];
    const dst = this.bottles[idx];
    if (src.length === 0 || dst.length >= 4) {
      this.selectedIdx = -1;
      return;
    }
    const topColor = src[src.length - 1];
    if (dst.length > 0 && dst[dst.length - 1] !== topColor) {
      this.selectedIdx = idx;
      GameBoxAudio.vibrate(25);
      return;
    }
    this.history.push(JSON.stringify(this.bottles));
    const next = this.cloneBottles(this.bottles);
    while (next[this.selectedIdx].length > 0 &&
      next[this.selectedIdx][next[this.selectedIdx].length - 1] === topColor &&
      next[idx].length < 4) {
      const c = next[this.selectedIdx].pop() as number;
      next[idx].push(c);
    }
    this.bottles = next;
    this.selectedIdx = -1;
    this.moves++;
    GameBoxAudio.vibrate(18);
    if (isWaterSortSolved(next)) {
      this.latestLevel = GameBoxStorage.advanceLatestStage('water_sort', this.level + 1);
      GameBoxStorage.markStageCleared('water_sort', this.level);
      GameBoxAudio.vibrate(50);
      this.showWin = true;
    }
  }

  build() {
    Stack() {
      Column({ space: 8 }) {
        Row({ space: 8 }) {
          Button('←')
            .width(36).height(34).fontSize(15).fontColor('#F0F9FF')
            .backgroundColor('#0C2B4B').border({ width: 1, color: '#38BDF8' }).borderRadius(10)
            .onClick(() => this.onBack())
          Column() {
            Text(`🧪 彩虹倒水瓶 · 第 ${this.level} 关`)
              .fontSize(15).fontWeight(FontWeight.Bold).fontColor('#F0F9FF')
            Text(`步数 ${this.moves} · 最高第 ${this.latestLevel} 关`)
              .fontSize(11).fontColor('#93C5FD')
          }.layoutWeight(1).alignItems(HorizontalAlign.Center)
          Button('↻')
            .width(36).height(34).fontSize(15).fontColor('#F0F9FF')
            .backgroundColor('#0C2B4B').border({ width: 1, color: '#38BDF8' }).borderRadius(10)
            .onClick(() => this.loadLevel(this.level))
        }.width('100%').padding({ left: 10, right: 10, top: 8 })

        // Bottle Grid
        Flex({ wrap: FlexWrap.Wrap, justifyContent: FlexAlign.Center, alignContent: FlexAlign.Center }) {
          ForEach(this.bottles, (b: number[], idx: number) => {
            Column({ space: 2 }) {
              Text(isBottleComplete(b) ? '🍾' : (this.selectedIdx === idx ? '⬇' : ' '))
                .fontSize(14)
              Column() {
                Blank().layoutWeight(Math.max(0, 4 - b.length))
                ForEach(b.slice().reverse(), (colorId: number) => {
                  Row()
                    .width('100%')
                    .layoutWeight(1)
                    .backgroundColor(BOTTLE_COLORS[colorId % BOTTLE_COLORS.length])
                    .border({ width: { top: 1 }, color: '#33FFFFFF' })
                })
              }
              .width(50)
              .height(142)
              .padding(3)
              .clip(true)
              .borderRadius({ topLeft: 8, topRight: 8, bottomLeft: 24, bottomRight: 24 })
              .backgroundColor('#1E293B')
              .border({
                width: this.selectedIdx === idx ? 3 : 1.5,
                color: this.selectedIdx === idx ? '#FDE047' : '#7DD3FC'
              })
              .translate({ y: this.selectedIdx === idx ? -12 : 0 })
            }
            .margin(8)
            .onClick(() => this.onBottleTap(idx))
          })
        }
        .width('100%').layoutWeight(1).padding(8)

        Row({ space: 8 }) {
          Button('↩ 撤销')
            .layoutWeight(1).height(46).fontSize(14).fontColor('#F0F9FF').backgroundColor('#0C2B4B').borderRadius(12)
            .onClick(() => {
              if (this.history.length > 0) {
                const prev = this.history.pop() as string;
                this.bottles = JSON.parse(prev) as number[][];
                this.selectedIdx = -1;
              }
            })
          Button('+ 空瓶')
            .layoutWeight(1).height(46).fontSize(14).fontColor('#F0F9FF').backgroundColor('#0C2B4B').borderRadius(12)
            .onClick(() => {
              if (this.extraAdded < 2) {
                const next = this.cloneBottles(this.bottles);
                next.push([]);
                this.bottles = next;
                this.extraAdded++;
              }
            })
          Button('下一关 →')
            .layoutWeight(1).height(46).fontSize(14).fontColor('#082F49').backgroundColor('#38BDF8').borderRadius(12)
            .onClick(() => this.loadLevel(this.level + 1))
        }.width('100%').padding({ left: 10, right: 10, bottom: 12 })
      }.width('100%').height('100%').backgroundColor('#071B30')

      if (this.showWin) {
        Column({ space: 10 }) {
          Text('🎉 完美通关！').fontSize(20).fontWeight(FontWeight.Bold).fontColor('#38BDF8')
          Text(`第 ${this.level} 关共用 ${this.moves} 步完成！`).fontSize(14).fontColor('#E2E8F0')
          Button(`挑战第 ${this.level + 1} 关 →`)
            .width('100%').height(44).backgroundColor('#38BDF8').fontColor('#082F49').borderRadius(12)
            .onClick(() => this.loadLevel(this.level + 1))
        }
        .width('82%').padding(20).backgroundColor('#0F172A').borderRadius(18).border({ width: 1.5, color: '#38BDF8' })
      }
    }.width('100%').height('100%')
  }
}
