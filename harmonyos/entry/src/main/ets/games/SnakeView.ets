import { GameBoxStorage } from '../data/GameBoxStorage';
import { GameBoxAudio } from '../audio/GameBoxAudio';

@Component
export struct SnakeView {
  onBack: () => void = () => {};
  private readonly gridSize: number = 15;
  @State snake: number[] = [112, 111, 110];
  @State food: number = 67;
  @State score: number = 0;
  @State bestScore: number = GameBoxStorage.getBestScore('snake');
  @State wrapWalls: boolean = false;
  @State over: boolean = false;
  private dir: string = 'R';
  private nextDir: string = 'R';
  private timerId: number = -1;

  aboutToAppear(): void {
    this.restart();
    this.timerId = setInterval(() => this.tick(), 170);
  }

  aboutToDisappear(): void {
    if (this.timerId >= 0) clearInterval(this.timerId);
  }

  private restart(): void {
    this.snake = [112, 111, 110];
    this.dir = 'R';
    this.nextDir = 'R';
    this.score = 0;
    this.over = false;
    this.spawnFood();
  }

  private spawnFood(): void {
    for (let k = 0; k < 200; k++) {
      const f = Math.floor(Math.random() * 225);
      if (this.snake.indexOf(f) < 0) { this.food = f; return; }
    }
  }

  private setDirection(d: string): void {
    if ((this.dir === 'U' && d === 'D') || (this.dir === 'D' && d === 'U') || (this.dir === 'L' && d === 'R') || (this.dir === 'R' && d === 'L')) return;
    this.nextDir = d;
  }

  private tick(): void {
    if (this.over) return;
    this.dir = this.nextDir;
    const head = this.snake[0];
    let r = Math.floor(head / this.gridSize);
    let c = head % this.gridSize;
    if (this.dir === 'U') r--; else if (this.dir === 'D') r++; else if (this.dir === 'L') c--; else c++;
    if (this.wrapWalls) {
      r = (r + this.gridSize) % this.gridSize;
      c = (c + this.gridSize) % this.gridSize;
    } else if (r < 0 || r >= this.gridSize || c < 0 || c >= this.gridSize) {
      this.over = true;
      GameBoxAudio.vibrate(50);
      return;
    }
    const nh = r * this.gridSize + c;
    if (this.snake.indexOf(nh) >= 0) {
      this.over = true;
      GameBoxAudio.vibrate(50);
      return;
    }
    const next = [nh].concat(this.snake);
    if (nh === this.food) {
      this.score += 10;
      if (GameBoxStorage.saveBestScore('snake', this.score)) this.bestScore = this.score;
      GameBoxAudio.vibrate(18);
      this.snake = next;
      this.spawnFood();
    } else {
      next.pop();
      this.snake = next;
    }
  }

  build() {
    Column({ space: 8 }) {
      Row({ space: 8 }) {
        Button('←').width(36).height(34).fontSize(15).fontColor('#ECFCCB').backgroundColor('#1A2E05').border({ width: 1, color: '#84CC16' }).borderRadius(10).onClick(() => this.onBack())
        Column() {
          Text('🐍 贪吃蛇大作战').fontSize(15).fontWeight(FontWeight.Bold).fontColor('#ECFCCB')
          Text(this.over ? `撞到啦！本局 ${this.score} 分` : `得分 ${this.score} · 最高 ${this.bestScore}`).fontSize(11).fontColor('#BEF264')
        }.layoutWeight(1).alignItems(HorizontalAlign.Center)
        Button('↻').width(36).height(34).fontSize(15).fontColor('#ECFCCB').backgroundColor('#1A2E05').border({ width: 1, color: '#84CC16' }).borderRadius(10).onClick(() => this.restart())
      }.width('100%').padding({ left: 10, right: 10, top: 8 })

      Grid() {
        ForEach(Array.from({ length: 225 }, (_v: Object, i: number) => i), (idx: number) => {
          GridItem() {
            Row()
              .width('100%').height('100%').borderRadius(3)
              .backgroundColor(
                idx === this.snake[0] ? '#BEF264'
                  : this.snake.indexOf(idx) >= 0 ? '#4D7C0F'
                  : idx === this.food ? '#EF4444' : '#0F1A07'
              )
          }
        })
      }
      .columnsTemplate('1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr')
      .rowsTemplate('1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr 1fr')
      .columnsGap(1).rowsGap(1)
      .width('92%').aspectRatio(1)
      .padding(6).backgroundColor('#050A02').borderRadius(12).border({ width: 1.5, color: '#84CC16' })
      .gesture(
        PanGesture({ distance: 20 }).onActionEnd((ev: GestureEvent) => {
          if (Math.abs(ev.offsetX) > Math.abs(ev.offsetY)) this.setDirection(ev.offsetX > 0 ? 'R' : 'L');
          else this.setDirection(ev.offsetY > 0 ? 'D' : 'U');
        })
      )

      Column({ space: 6 }) {
        Button('▲').width(84).height(46).fontSize(20).backgroundColor('#365314').fontColor('#ECFCCB').borderRadius(12).onClick(() => this.setDirection('U'))
        Row({ space: 8 }) {
          Button('◀').width(84).height(46).fontSize(20).backgroundColor('#365314').fontColor('#ECFCCB').borderRadius(12).onClick(() => this.setDirection('L'))
          Button('▼').width(84).height(46).fontSize(20).backgroundColor('#365314').fontColor('#ECFCCB').borderRadius(12).onClick(() => this.setDirection('D'))
          Button('▶').width(84).height(46).fontSize(20).backgroundColor('#365314').fontColor('#ECFCCB').borderRadius(12).onClick(() => this.setDirection('R'))
        }
        Button(this.wrapWalls ? '🌀 穿墙模式' : '🧱 经典撞墙').width('55%').height(38).fontSize(13).backgroundColor('#1A2E05').fontColor('#BEF264').borderRadius(10)
          .onClick(() => { this.wrapWalls = !this.wrapWalls; })
      }.width('100%').alignItems(HorizontalAlign.Center)
    }.width('100%').height('100%').backgroundColor('#091204').alignItems(HorizontalAlign.Center)
  }
}
