import { GameBoxStorage } from '../data/GameBoxStorage';
import { WaterSortView } from '../games/WaterSortView';
import { PetLink25View } from '../games/PetLink25View';
import { Game2048View } from '../games/Game2048View';
import { GomokuView } from '../games/GomokuView';
import { StarwatchView } from '../games/StarwatchView';
import { MinesweeperView } from '../games/MinesweeperView';
import { SnakeView } from '../games/SnakeView';
import { MemoryView } from '../games/MemoryView';
import { SudokuView } from '../games/SudokuView';
import { KlotskiView } from '../games/KlotskiView';
import { TetrisView } from '../games/TetrisView';
import { Match3View } from '../games/Match3View';
import { LinkLinkView } from '../games/LinkLinkView';
import { WatermelonView } from '../games/WatermelonView';

interface HarmonyGameCard {
  id: string;
  title: string;
  subtitle: string;
  emoji: string;
  category: string;
  accent: string;
}

const HARMONY_GAMES: HarmonyGameCard[] = [
  { id: 'pet_link', title: '宠物连连看 2.5', subtitle: '4399全原版素材 · 50关可存档', emoji: '🐾', category: '益智', accent: '#4ADE80' },
  { id: 'water_sort', title: '彩虹倒水瓶', subtitle: '同色分类 · 无限关卡', emoji: '🧪', category: '益智', accent: '#38BDF8' },
  { id: 'starwatch', title: '星界守望', subtitle: '100关魔法塔防 · 怪物图鉴', emoji: '🏰', category: '策略', accent: '#EFCE83' },
  { id: 'watermelon', title: '合成大西瓜', subtitle: '物理重力 · 摇晃重排', emoji: '🍉', category: '街机', accent: '#22C55E' },
  { id: 'game_2048', title: '经典 2048', subtitle: '滑动合成 · 适老化大按键', emoji: '🔢', category: '益智', accent: '#F59E0B' },
  { id: 'sudoku', title: '数独谜阵', subtitle: '九宫格逻辑推理', emoji: '🧩', category: '益智', accent: '#10B981' },
  { id: 'minesweeper', title: '经典扫雷', subtitle: '安全开局 · 插旗排雷', emoji: '💣', category: '益智', accent: '#EF4444' },
  { id: 'klotski', title: '三国华容道', subtitle: '横刀立马 · 曹操脱险', emoji: '🏯', category: '益智', accent: '#D97706' },
  { id: 'tetris', title: '俄罗斯方块', subtitle: '旋转消行 · 怀旧经典', emoji: '🧱', category: '街机', accent: '#6366F1' },
  { id: 'linklink', title: '水果连连看', subtitle: '两折连线 · 眼疾手快', emoji: '🍓', category: '益智', accent: '#EC4899' },
  { id: 'gomoku', title: '五子棋大师', subtitle: '智能 AI / 双人对弈', emoji: '⚫', category: '策略', accent: '#94A3B8' },
  { id: 'snake', title: '贪吃蛇大作战', subtitle: '穿墙/撞墙 · 适老化大键', emoji: '🐍', category: '街机', accent: '#84CC16' },
  { id: 'memory', title: '记忆翻牌', subtitle: '翻牌配对 · 锻炼脑力', emoji: '🃏', category: '益智', accent: '#A855F7' },
  { id: 'match3', title: '宝石消消乐', subtitle: '三消连锁 · 爽快解压', emoji: '💎', category: '街机', accent: '#06B6D4' }
];

@Entry
@Component
struct Index {
  @State activeGameId: string = '';
  @State selectedCategory: string = '全部';
  @State refreshTick: number = 0;

  private statusFor(id: string): string {
    if (id === 'pet_link') {
      const c = GameBoxStorage.getClearedStages('pet_link').length;
      const b = GameBoxStorage.getBestScore('pet_link');
      return c > 0 ? `已通 ${c}/50 关 · 最高 ${b}` : '50关原版素材 · 随时存档';
    }
    if (id === 'water_sort') return `最新第 ${GameBoxStorage.getLatestStage('water_sort', 1)} 关`;
    if (id === 'starwatch') {
      const c = GameBoxStorage.getInt('sw_cleared_levels', 0);
      const s = GameBoxStorage.getInt('sw_total_stars', 0);
      return c > 0 ? `已通 ${c}/100 关 · ★${s}` : '100关战役 · 4首原声';
    }
    const b = GameBoxStorage.getBestScore(id);
    if (b > 0) return `最高 ${b} 分`;
    const w = GameBoxStorage.getInt(`wins_${id}`, 0);
    return w > 0 ? `已胜 ${w} 局` : '离线原生畅玩';
  }

  private filteredGames(): HarmonyGameCard[] {
    if (this.selectedCategory === '全部') return HARMONY_GAMES;
    return HARMONY_GAMES.filter((g: HarmonyGameCard) => g.category === this.selectedCategory);
  }

  build() {
    Column() {
      if (this.activeGameId === 'pet_link') PetLink25View({ onBack: () => { this.activeGameId = ''; this.refreshTick++; } })
      else if (this.activeGameId === 'water_sort') WaterSortView({ onBack: () => { this.activeGameId = ''; this.refreshTick++; } })
      else if (this.activeGameId === 'starwatch') StarwatchView({ onBack: () => { this.activeGameId = ''; this.refreshTick++; } })
      else if (this.activeGameId === 'watermelon') WatermelonView({ onBack: () => { this.activeGameId = ''; this.refreshTick++; } })
      else if (this.activeGameId === 'game_2048') Game2048View({ onBack: () => { this.activeGameId = ''; this.refreshTick++; } })
      else if (this.activeGameId === 'sudoku') SudokuView({ onBack: () => { this.activeGameId = ''; this.refreshTick++; } })
      else if (this.activeGameId === 'minesweeper') MinesweeperView({ onBack: () => { this.activeGameId = ''; this.refreshTick++; } })
      else if (this.activeGameId === 'klotski') KlotskiView({ onBack: () => { this.activeGameId = ''; this.refreshTick++; } })
      else if (this.activeGameId === 'tetris') TetrisView({ onBack: () => { this.activeGameId = ''; this.refreshTick++; } })
      else if (this.activeGameId === 'linklink') LinkLinkView({ onBack: () => { this.activeGameId = ''; this.refreshTick++; } })
      else if (this.activeGameId === 'gomoku') GomokuView({ onBack: () => { this.activeGameId = ''; this.refreshTick++; } })
      else if (this.activeGameId === 'snake') SnakeView({ onBack: () => { this.activeGameId = ''; this.refreshTick++; } })
      else if (this.activeGameId === 'memory') MemoryView({ onBack: () => { this.activeGameId = ''; this.refreshTick++; } })
      else if (this.activeGameId === 'match3') Match3View({ onBack: () => { this.activeGameId = ''; this.refreshTick++; } })
      else {
        Column({ space: 10 }) {
          Row() {
            Column({ space: 2 }) {
              Text('🎮 游戏盒子 · 鸿蒙版').fontSize(22).fontWeight(FontWeight.Bold).fontColor('#F8FAFC')
              Text('HarmonyOS NEXT 纯血原生 ArkTS · 14 款全离线畅玩').fontSize(11.5).fontColor('#94A3B8')
            }.alignItems(HorizontalAlign.Start)
            Blank()
            Text('v3.2.0').fontSize(12).fontColor('#38BDF8').fontWeight(FontWeight.Bold)
          }.width('100%')

          Row({ space: 8 }) {
            ForEach(['全部', '益智', '街机', '策略'], (cat: string) => {
              Text(cat === '全部' ? `全部 (${HARMONY_GAMES.length})` : cat)
                .fontSize(12.5).fontWeight(FontWeight.Bold)
                .fontColor(this.selectedCategory === cat ? '#0B1120' : '#E2E8F0')
                .backgroundColor(this.selectedCategory === cat ? '#38BDF8' : '#1E293B')
                .padding({ left: 13, right: 13, top: 6, bottom: 6 })
                .borderRadius(99)
                .onClick(() => { this.selectedCategory = cat; })
            })
          }.width('100%')

          Grid() {
            ForEach(this.filteredGames(), (g: HarmonyGameCard) => {
              GridItem() {
                Column({ space: 5 }) {
                  Row() {
                    Text(g.emoji)
                      .fontSize(26).width(46).height(46).textAlign(TextAlign.Center)
                      .backgroundColor(g.accent).borderRadius(12)
                    Blank()
                    if (GameBoxStorage.loadSnapshot(g.id) !== null) {
                      Text('有残局')
                        .fontSize(9.5).fontColor('#FDE047').fontWeight(FontWeight.Bold)
                        .backgroundColor('#33FACC15').padding({ left: 7, right: 7, top: 2, bottom: 2 }).borderRadius(99)
                    }
                  }.width('100%')
                  Text(g.title).fontSize(15).fontWeight(FontWeight.Bold).fontColor('#F8FAFC').maxLines(1)
                  Text(g.subtitle).fontSize(11).fontColor('#94A3B8').maxLines(1)
                  Text(this.statusFor(g.id)).fontSize(10.5).fontColor(g.accent).fontWeight(FontWeight.Medium)
                }
                .width('100%').padding(12).alignItems(HorizontalAlign.Start)
                .backgroundColor('#131C31').borderRadius(16).border({ width: 1.2, color: '#273654' })
                .onClick(() => { this.activeGameId = g.id; })
              }
            })
          }
          .columnsTemplate('1fr 1fr')
          .columnsGap(10).rowsGap(10)
          .layoutWeight(1).width('100%')
        }
        .width('100%').height('100%').padding(12).backgroundColor('#0B1120')
      }
    }.width('100%').height('100%')
  }
}
