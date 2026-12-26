import { webview } from '@kit.ArkWeb';
import { GameBoxStorage } from '../data/GameBoxStorage';

class StarwatchJsBridge {
  onProgress: (stars: number, cleared: number) => void;

  constructor(onProgress: (stars: number, cleared: number) => void) {
    this.onProgress = onProgress;
  }

  loadNativeJson(key: string): string {
    return GameBoxStorage.getString(`sw_kv_${key}`, '');
  }

  saveNativeJson(key: string, json: string): void {
    if (json.length <= 256 * 1024) {
      GameBoxStorage.putString(`sw_kv_${key}`, json);
    }
  }

  syncHubProgress(totalStars: number, clearedLevels: number, endlessBest: number, tutorialDone: boolean): void {
    GameBoxStorage.putInt('sw_total_stars', totalStars);
    GameBoxStorage.putInt('sw_cleared_levels', clearedLevels);
    if (endlessBest > 0) {
      GameBoxStorage.saveBestScore('starwatch', endlessBest);
    }
    if (tutorialDone) {
      GameBoxStorage.putBool('tut_starwatch', true);
    }
    this.onProgress(totalStars, clearedLevels);
  }

  getControlSize(): string {
    return GameBoxStorage.getString('control_size', 'large');
  }
}

@Component
export struct StarwatchView {
  onBack: () => void = () => {};
  private controller: webview.WebviewController = new webview.WebviewController();
  @State clearedLevels: number = GameBoxStorage.getInt('sw_cleared_levels', 0);
  @State totalStars: number = GameBoxStorage.getInt('sw_total_stars', 0);
  private bridge: StarwatchJsBridge = new StarwatchJsBridge((stars: number, cleared: number) => {
    this.totalStars = stars;
    this.clearedLevels = cleared;
  });

  build() {
    Column() {
      Row() {
        Button('← 返回')
          .height(34)
          .fontSize(13)
          .fontColor('#F3E3B7')
          .backgroundColor('#133238')
          .border({ width: 1, color: '#EFCE83' })
          .borderRadius(10)
          .onClick(() => this.onBack())

        Column() {
          Text('🏰 星界守望 · 100关魔法塔防')
            .fontSize(14)
            .fontWeight(FontWeight.Bold)
            .fontColor('#F3E3B7')
          Text(this.clearedLevels > 0 ? `已通 ${this.clearedLevels}/100 关 · ★${this.totalStars}` : '怪物图鉴 · 4首原声 · 离线畅玩')
            .fontSize(10.5)
            .fontColor('#9EB5AE')
        }
        .layoutWeight(1)
        .alignItems(HorizontalAlign.Center)

        Button('↻')
          .width(36)
          .height(34)
          .fontSize(15)
          .fontColor('#F3E3B7')
          .backgroundColor('#133238')
          .border({ width: 1, color: '#EFCE83' })
          .borderRadius(10)
          .onClick(() => {
            try {
              this.controller.runJavaScript('if (typeof window.onGameBoxRestart === "function") { window.onGameBoxRestart(); }');
            } catch (_e) {
            }
          })
      }
      .width('100%')
      .padding({ left: 8, right: 8, top: 6, bottom: 6 })
      .backgroundColor('#07171E')

      Web({ src: $rawfile('games/starwatch/index.html'), controller: this.controller })
        .javaScriptAccess(true)
        .domStorageAccess(true)
        .fileAccess(true)
        .mediaPlayGestureAccess(false)
        .javaScriptProxy({
          object: this.bridge,
          name: 'GameBoxBridge',
          methodList: ['loadNativeJson', 'saveNativeJson', 'syncHubProgress', 'getControlSize'],
          controller: this.controller
        })
        .backgroundColor('#07171E')
        .layoutWeight(1)
        .width('100%')
    }
    .width('100%')
    .height('100%')
    .backgroundColor('#07171E')
  }
}
