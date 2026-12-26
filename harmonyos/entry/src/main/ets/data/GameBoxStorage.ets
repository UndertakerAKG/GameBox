import { preferences } from '@kit.ArkData';
import { common } from '@kit.AbilityKit';

export interface SavedSnapshot {
  summary: string;
  payload: string;
}

export class GameBoxStorage {
  private static pref: preferences.Preferences | null = null;
  private static appContext: common.Context | null = null;

  static init(context: common.Context): void {
    GameBoxStorage.appContext = context;
    try {
      GameBoxStorage.pref = preferences.getPreferencesSync(context, { name: 'gamebox_harmony_prefs' });
    } catch (_e) {
      GameBoxStorage.pref = null;
    }
  }

  static getContext(): common.Context | null {
    return GameBoxStorage.appContext;
  }

  static getInt(key: string, defVal: number = 0): number {
    if (!GameBoxStorage.pref) {
      return defVal;
    }
    try {
      const v = GameBoxStorage.pref.getSync(key, defVal);
      return typeof v === 'number' ? v : defVal;
    } catch (_e) {
      return defVal;
    }
  }

  static putInt(key: string, val: number): void {
    if (!GameBoxStorage.pref) {
      return;
    }
    try {
      GameBoxStorage.pref.putSync(key, val);
      GameBoxStorage.pref.flush();
    } catch (_e) {
    }
  }

  static getBool(key: string, defVal: boolean = false): boolean {
    if (!GameBoxStorage.pref) {
      return defVal;
    }
    try {
      const v = GameBoxStorage.pref.getSync(key, defVal);
      return typeof v === 'boolean' ? v : defVal;
    } catch (_e) {
      return defVal;
    }
  }

  static putBool(key: string, val: boolean): void {
    if (!GameBoxStorage.pref) {
      return;
    }
    try {
      GameBoxStorage.pref.putSync(key, val);
      GameBoxStorage.pref.flush();
    } catch (_e) {
    }
  }

  static getString(key: string, defVal: string = ''): string {
    if (!GameBoxStorage.pref) {
      return defVal;
    }
    try {
      const v = GameBoxStorage.pref.getSync(key, defVal);
      return typeof v === 'string' ? v : defVal;
    } catch (_e) {
      return defVal;
    }
  }

  static putString(key: string, val: string): void {
    if (!GameBoxStorage.pref) {
      return;
    }
    try {
      GameBoxStorage.pref.putSync(key, val);
      GameBoxStorage.pref.flush();
    } catch (_e) {
    }
  }

  static remove(key: string): void {
    if (!GameBoxStorage.pref) {
      return;
    }
    try {
      GameBoxStorage.pref.deleteSync(key);
      GameBoxStorage.pref.flush();
    } catch (_e) {
    }
  }

  static getBestScore(gameId: string): number {
    return GameBoxStorage.getInt(`best_${gameId}`, 0);
  }

  static saveBestScore(gameId: string, score: number): boolean {
    const prev = GameBoxStorage.getBestScore(gameId);
    if (score > prev) {
      GameBoxStorage.putInt(`best_${gameId}`, score);
      return true;
    }
    return false;
  }

  static getLatestStage(gameId: string, defVal: number = 1): number {
    return Math.max(defVal, GameBoxStorage.getInt(`stage_${gameId}`, defVal));
  }

  static advanceLatestStage(gameId: string, nextStage: number): number {
    const updated = Math.max(GameBoxStorage.getLatestStage(gameId, 1), nextStage);
    GameBoxStorage.putInt(`stage_${gameId}`, updated);
    return updated;
  }

  static getClearedStages(gameId: string): number[] {
    const raw = GameBoxStorage.getString(`cleared_${gameId}`, '');
    if (raw.length === 0) {
      return [];
    }
    const result: number[] = [];
    const parts = raw.split(',');
    for (let i = 0; i < parts.length; i++) {
      const n = Number.parseInt(parts[i], 10);
      if (!Number.isNaN(n)) {
        result.push(n);
      }
    }
    return result;
  }

  static markStageCleared(gameId: string, stage: number): number[] {
    const cur = GameBoxStorage.getClearedStages(gameId);
    if (cur.indexOf(stage) < 0) {
      cur.push(stage);
      cur.sort((a: number, b: number) => a - b);
      GameBoxStorage.putString(`cleared_${gameId}`, cur.join(','));
    }
    return cur;
  }

  static saveSnapshot(gameId: string, summary: string, payload: string): void {
    GameBoxStorage.putString(`snap_sum_${gameId}`, summary);
    GameBoxStorage.putString(`snap_pay_${gameId}`, payload);
  }

  static loadSnapshot(gameId: string): SavedSnapshot | null {
    const payload = GameBoxStorage.getString(`snap_pay_${gameId}`, '');
    if (payload.length === 0) {
      return null;
    }
    const summary = GameBoxStorage.getString(`snap_sum_${gameId}`, '上次未完成的对局');
    return { summary: summary, payload: payload };
  }

  static clearSnapshot(gameId: string): void {
    GameBoxStorage.remove(`snap_sum_${gameId}`);
    GameBoxStorage.remove(`snap_pay_${gameId}`);
  }
}
