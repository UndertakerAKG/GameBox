import { AbilityConstant, UIAbility, Want } from '@kit.AbilityKit';
import { window } from '@kit.ArkUI';
import { GameBoxStorage } from '../data/GameBoxStorage';

export default class EntryAbility extends UIAbility {
  onCreate(_want: Want, _launchParam: AbilityConstant.LaunchParam): void {
    GameBoxStorage.init(this.context);
  }

  onWindowStageCreate(windowStage: window.WindowStage): void {
    windowStage.loadContent('pages/Index', (err) => {
      if (err.code) {
        return;
      }
      try {
        const win = windowStage.getMainWindowSync();
        win.setWindowLayoutFullScreen(false);
      } catch (_e) {
      }
    });
  }
}
