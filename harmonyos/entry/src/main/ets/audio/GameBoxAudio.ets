import { media } from '@kit.MediaKit';
import { audio } from '@kit.AudioKit';
import { vibrator } from '@kit.SensorServiceKit';
import { GameBoxStorage } from '../data/GameBoxStorage';

export class GameBoxAudio {
  private static soundPool: media.SoundPool | null = null;
  private static loadedIds: Map<string, number> = new Map();
  private static initialized: boolean = false;
  static soundEnabled: boolean = true;
  static hapticsEnabled: boolean = true;

  static async initPetSounds(): Promise<void> {
    if (GameBoxAudio.initialized) {
      return;
    }
    GameBoxAudio.initialized = true;
    const ctx = GameBoxStorage.getContext();
    if (!ctx) {
      return;
    }
    try {
      const audioRendererInfo: audio.AudioRendererInfo = {
        usage: audio.StreamUsage.STREAM_USAGE_GAME,
        rendererFlags: 0
      };
      const pool = await media.createSoundPool(6, audioRendererInfo);
      GameBoxAudio.soundPool = pool;
      const files: Array<[string, string]> = [
        ['click', 'games/petlink/sounds/click.wav'],
        ['match', 'games/petlink/sounds/match.mp3'],
        ['clear', 'games/petlink/sounds/clear.mp3']
      ];
      for (let i = 0; i < files.length; i++) {
        const key = files[i][0];
        const path = files[i][1];
        try {
          const fd = await ctx.resourceManager.getRawFd(path);
          const sid = await pool.load(fd.fd, fd.offset, fd.length);
          GameBoxAudio.loadedIds.set(key, sid);
        } catch (_e) {
        }
      }
    } catch (_e) {
    }
  }

  static playPetSound(key: string): void {
    GameBoxAudio.vibrate(key === 'clear' ? 45 : key === 'match' ? 22 : 12);
    if (!GameBoxAudio.soundEnabled || !GameBoxAudio.soundPool) {
      return;
    }
    const sid = GameBoxAudio.loadedIds.get(key);
    if (sid !== undefined && sid > 0) {
      try {
        GameBoxAudio.soundPool.play(sid);
      } catch (_e) {
      }
    }
  }

  static vibrate(durationMs: number): void {
    if (!GameBoxAudio.hapticsEnabled) {
      return;
    }
    try {
      vibrator.startVibration(
        { type: 'time', duration: durationMs },
        { id: 0, usage: 'touch' }
      );
    } catch (_e) {
    }
  }
}
