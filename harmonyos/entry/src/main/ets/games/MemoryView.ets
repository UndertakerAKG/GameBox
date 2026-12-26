import { GameBoxStorage } from '../data/GameBoxStorage';
import { GameBoxAudio } from '../audio/GameBoxAudio';

const CARD_ICONS: string[] = ['🦊', '🐼', '🦁', '🐸', '🐙', '🦄', '🐳', '🦋', '🍓', '🍉', '🌟', '💎'];

@Component
export struct MemoryView {
  onBack: () => void = () => {};
  @State cards: number[] = [];
  @State matched: boolean[] = [];
  @State firstIdx: number = -1;
  @State secondIdx: number = -1;
  @State moves: number = 0;
  @State score: number = 0;
  @State bestScore: number = GameBoxStorage.getBestScore('memory');
  @State won: boolean = false;
  private locking: boolean = false;

  aboutToAppear(): void {
    this.restart();
  }

  private restart(): void {
    const arr: number[] = [];
    for (let i = 0; i < 8; i++) { arr.push(i); arr.push(i); }
    for (let i = arr.length - 1; i > 0; i--) {
      const j = Math.floor(Math.random() * (i + 1));
      const tmp = arr[i]; arr[i] = arr[j]; arr[j] = tmp;
    }
    this.cards = arr;
    this.matched = new Array<boolean>(16).fill(false);
    this.firstIdx = -1; this.secondIdx = -1;
    this.moves = 0; this.score = 0; this.won = false; this.locking = false;
  }

  private tapCard(idx: number): void {
    if (this.locking || this.matched[idx] || idx === this.firstIdx) return;
    GameBoxAudio.vibrate(12);
    if (this.firstIdx < 0) {
      this.firstIdx = idx;
      return;
    }
    this.secondIdx = idx;
    this.moves++;
    if (this.cards[this.firstIdx] === this.cards[idx]) {
      const nm = this.matched.slice();
      nm[this.firstIdx] = true;
      nm[idx] = true;
      this.matched = nm;
      this.firstIdx = -1; this.secondIdx = -1;
      this.score += 30;
      if (GameBoxStorage.saveBestScore('memory', this.score)) this.bestScore = this.score;
      if (nm.every((v: boolean) => v)) {
        this.won = true;
        GameBoxAudio.vibrate(45);
      }
    } else {
      this.locking = true;
      setTimeout(() => {
        this.firstIdx = -1; this.secondIdx = -1; this.locking = false;
      }, 600);
    }
  }

  build() {
    Column({ space: 10 }) {
      Row({ space: 8 }) {
        Button('←').width(36).height(34).fontSize(15).fontColor('#F3E8FF').backgroundColor('#3B0764').border({ width: 1, color: '#A855F7' }).borderRadius(10).onClick(() => this.onBack())
        Column() {
          Text('🃏 记忆翻牌').fontSize(15).fontWeight(FontWeight.Bold).fontColor('#F3E8FF')
          Text(this.won ? `🎉 通关！共用 ${this.moves} 步` : `步数 ${this.moves} · 得分 ${this.score} · 最高 ${this.bestScore}`).fontSize(11).fontColor('#D8B4FE')
        }.layoutWeight(1).alignItems(HorizontalAlign.Center)
        Button('↻').width(36).height(34).fontSize(15).fontColor('#F3E8FF').backgroundColor('#3B0764').border({ width: 1, color: '#A855F7' }).borderRadius(10).onClick(() => this.restart())
      }.width('100%').padding({ left: 10, right: 10, top: 8 })

      Grid() {
        ForEach(this.cards, (iconId: number, idx: number) => {
          GridItem() {
            Text((this.matched[idx] || idx === this.firstIdx || idx === this.secondIdx) ? CARD_ICONS[iconId % CARD_ICONS.length] : '✦')
              .fontSize((this.matched[idx] || idx === this.firstIdx || idx === this.secondIdx) ? 32 : 24)
              .fontColor('#E9D5FF')
              .width('100%').height('100%').textAlign(TextAlign.Center)
              .backgroundColor(this.matched[idx] ? '#1E1B4B' : (idx === this.firstIdx || idx === this.secondIdx) ? '#581C87' : '#2E1065')
              .borderRadius(14)
              .border({ width: 1.5, color: this.matched[idx] ? '#4ADE80' : '#A855F7' })
              .onClick(() => this.tapCard(idx))
          }
        })
      }
      .columnsTemplate('1fr 1fr 1fr 1fr')
      .rowsTemplate('1fr 1fr 1fr 1fr')
      .columnsGap(8).rowsGap(8)
      .width('92%').aspectRatio(1).padding(8)
    }.width('100%').height('100%').backgroundColor('#140724').alignItems(HorizontalAlign.Center)
  }
}
