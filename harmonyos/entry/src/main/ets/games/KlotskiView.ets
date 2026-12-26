import { GameBoxStorage } from '../data/GameBoxStorage';
import { GameBoxAudio } from '../audio/GameBoxAudio';

interface KlotskiPiece {
  id: number;
  name: string;
  x: number;
  y: number;
  w: number;
  h: number;
  color: string;
}

function makeClassicHengDao(): KlotskiPiece[] {
  return [
    { id: 0, name: '曹操', x: 1, y: 0, w: 2, h: 2, color: '#DC2626' },
    { id: 1, name: '张飞', x: 0, y: 0, w: 1, h: 2, color: '#2563EB' },
    { id: 2, name: '赵云', x: 3, y: 0, w: 1, h: 2, color: '#0284C7' },
    { id: 3, name: '马超', x: 0, y: 2, w: 1, h: 2, color: '#7C3AED' },
    { id: 4, name: '黄忠', x: 3, y: 2, w: 1, h: 2, color: '#059669' },
    { id: 5, name: '关羽', x: 1, y: 2, w: 2, h: 1, color: '#D97706' },
    { id: 6, name: '兵', x: 1, y: 3, w: 1, h: 1, color: '#475569' },
    { id: 7, name: '兵', x: 2, y: 3, w: 1, h: 1, color: '#475569' },
    { id: 8, name: '兵', x: 0, y: 4, w: 1, h: 1, color: '#475569' },
    { id: 9, name: '兵', x: 3, y: 4, w: 1, h: 1, color: '#475569' }
  ];
}

@Component
export struct KlotskiView {
  onBack: () => void = () => {};
  @State pieces: KlotskiPiece[] = makeClassicHengDao();
  @State selectedId: number = 0;
  @State moves: number = 0;
  @State won: boolean = false;

  private canMove(p: KlotskiPiece, dx: number, dy: number): boolean {
    const nx = p.x + dx; const ny = p.y + dy;
    if (nx < 0 || ny < 0 || nx + p.w > 4 || ny + p.h > 5) return false;
    for (let i = 0; i < this.pieces.length; i++) {
      const o = this.pieces[i];
      if (o.id === p.id) continue;
      const overlapX = nx < o.x + o.w && nx + p.w > o.x;
      const overlapY = ny < o.y + o.h && ny + p.h > o.y;
      if (overlapX && overlapY) return false;
    }
    return true;
  }

  private trySlide(dx: number, dy: number): void {
    if (this.won) return;
    const next: KlotskiPiece[] = [];
    let moved = false;
    for (let i = 0; i < this.pieces.length; i++) {
      const p = this.pieces[i];
      if (p.id === this.selectedId && this.canMove(p, dx, dy)) {
        next.push({ id: p.id, name: p.name, x: p.x + dx, y: p.y + dy, w: p.w, h: p.h, color: p.color });
        moved = true;
      } else {
        next.push(p);
      }
    }
    if (!moved) return;
    this.pieces = next;
    this.moves++;
    GameBoxAudio.vibrate(14);
    if (next[0].x === 1 && next[0].y === 3) {
      this.won = true;
      GameBoxStorage.putInt('wins_klotski', GameBoxStorage.getInt('wins_klotski', 0) + 1);
    }
  }

  build() {
    Column({ space: 10 }) {
      Row({ space: 8 }) {
        Button('←').width(36).height(34).fontSize(15).fontColor('#FEF3C7').backgroundColor('#451A03').border({ width: 1, color: '#F59E0B' }).borderRadius(10).onClick(() => this.onBack())
        Column() {
          Text('🏯 三国华容道 · 横刀立马').fontSize(15).fontWeight(FontWeight.Bold).fontColor('#FEF3C7')
          Text(this.won ? `🎉 曹操脱险！共用 ${this.moves} 步` : `步数 ${this.moves} · 护送曹操至底部出口`).fontSize(11).fontColor('#FCD34D')
        }.layoutWeight(1).alignItems(HorizontalAlign.Center)
        Button('↻').width(36).height(34).fontSize(15).fontColor('#FEF3C7').backgroundColor('#451A03').border({ width: 1, color: '#F59E0B' }).borderRadius(10)
          .onClick(() => { this.pieces = makeClassicHengDao(); this.moves = 0; this.won = false; })
      }.width('100%').padding({ left: 10, right: 10, top: 8 })

      Stack({ alignContent: Alignment.TopStart }) {
        ForEach(this.pieces, (p: KlotskiPiece) => {
          Row() {
            Text(p.name).fontSize(p.id === 0 ? 22 : 16).fontWeight(FontWeight.Bold).fontColor('#FFFFFF').width('100%').textAlign(TextAlign.Center)
          }
          .width(`${p.w * 25}%`).height(`${p.h * 20}%`)
          .position({ x: `${p.x * 25}%`, y: `${p.y * 20}%` })
          .padding(3)
          .backgroundColor(p.color)
          .borderRadius(10)
          .border({ width: this.selectedId === p.id ? 3 : 1, color: this.selectedId === p.id ? '#FDE047' : '#33FFFFFF' })
          .onClick(() => { this.selectedId = p.id; })
          .gesture(
            PanGesture({ distance: 18 }).onActionEnd((ev: GestureEvent) => {
              this.selectedId = p.id;
              if (Math.abs(ev.offsetX) > Math.abs(ev.offsetY)) this.trySlide(ev.offsetX > 0 ? 1 : -1, 0);
              else this.trySlide(0, ev.offsetY > 0 ? 1 : -1);
            })
          )
        })
      }
      .width('84%').aspectRatio(0.8)
      .backgroundColor('#1C100B').borderRadius(14).border({ width: 2, color: '#B45309' }).padding(6)

      Text('⬇ 华容道出口 ⬇').fontSize(12).fontColor('#F59E0B').fontWeight(FontWeight.Bold)

      Row({ space: 8 }) {
        Button('◀').layoutWeight(1).height(46).fontSize(18).backgroundColor('#451A03').fontColor('#FEF3C7').borderRadius(10).onClick(() => this.trySlide(-1, 0))
        Button('▲').layoutWeight(1).height(46).fontSize(18).backgroundColor('#451A03').fontColor('#FEF3C7').borderRadius(10).onClick(() => this.trySlide(0, -1))
        Button('▼').layoutWeight(1).height(46).fontSize(18).backgroundColor('#451A03').fontColor('#FEF3C7').borderRadius(10).onClick(() => this.trySlide(0, 1))
        Button('▶').layoutWeight(1).height(46).fontSize(18).backgroundColor('#451A03').fontColor('#FEF3C7').borderRadius(10).onClick(() => this.trySlide(1, 0))
      }.width('88%').padding({ bottom: 10 })
    }.width('100%').height('100%').backgroundColor('#140A07').alignItems(HorizontalAlign.Center)
  }
}
