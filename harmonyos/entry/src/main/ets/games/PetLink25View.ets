import { GameBoxStorage } from '../data/GameBoxStorage';
import { GameBoxAudio } from '../audio/GameBoxAudio';

interface PetStageInfo {
  level: number;
  distinctPets: number;
  shiftMode: string;
  shiftLabel: string;
  badge: string;
  timeLimitTenths: number;
}

interface BfsNode {
  r: number;
  c: number;
  dir: number;
  turns: number;
}

const TOTAL_LEVELS = 50;
const ROWS = 10;
const COLS = 14;
const EXTENDED_MODES: Array<[string, string, string]> = [
  ['GATHER_VERTICAL', '上下聚中', '上下聚'],
  ['GATHER_HORIZONTAL', '左右聚中', '左右聚'],
  ['SPLIT_OUTWARD', '四角扩散', '四角散'],
  ['ALTERNATE_ROWS', '交错横移', '交错横'],
  ['ALTERNATE_COLS', '交错纵移', '交错纵'],
  ['CORNER_TOP_LEFT', '左上收拢', '左上收'],
  ['CORNER_BOTTOM_RIGHT', '右下收拢', '右下收'],
  ['SPLIT_VERTICAL', '上下分离', '上下分'],
  ['SPLIT_HORIZONTAL', '左右分离', '左右分'],
  ['GATHER_CENTER', '向心聚拢', '聚中心'],
  ['SHIFT_DOWN', '整体下落', '下落'],
  ['SHIFT_LEFT', '整体左移', '左移'],
  ['SHIFT_UP', '整体上升', '上升'],
  ['SHIFT_RIGHT', '整体右移', '右移']
];

function getStageInfo(lvl: number): PetStageInfo {
  const s = Math.max(1, Math.min(TOTAL_LEVELS, lvl));
  if (s === 1) return { level: 1, distinctPets: 30, shiftMode: 'NONE', shiftLabel: '静止不动', badge: '30宠', timeLimitTenths: 2000 };
  if (s === 2) return { level: 2, distinctPets: 35, shiftMode: 'NONE', shiftLabel: '静止不动', badge: '35宠', timeLimitTenths: 2000 };
  if (s === 3) return { level: 3, distinctPets: 40, shiftMode: 'SPLIT_VERTICAL', shiftLabel: '上下分离', badge: '上下分', timeLimitTenths: 2000 };
  if (s === 4) return { level: 4, distinctPets: 40, shiftMode: 'SPLIT_HORIZONTAL', shiftLabel: '左右分离', badge: '左右分', timeLimitTenths: 2000 };
  if (s === 5) return { level: 5, distinctPets: 40, shiftMode: 'SHIFT_LEFT', shiftLabel: '整体左移', badge: '左移', timeLimitTenths: 2000 };
  if (s === 6) return { level: 6, distinctPets: 40, shiftMode: 'SHIFT_DOWN', shiftLabel: '整体下落', badge: '下落', timeLimitTenths: 2000 };
  if (s === 7) return { level: 7, distinctPets: 40, shiftMode: 'SHIFT_UP', shiftLabel: '整体上升', badge: '上升', timeLimitTenths: 2000 };
  if (s === 8) return { level: 8, distinctPets: 40, shiftMode: 'SHIFT_RIGHT', shiftLabel: '整体右移', badge: '右移', timeLimitTenths: 2000 };
  if (s === 9) return { level: 9, distinctPets: 40, shiftMode: 'GATHER_CENTER', shiftLabel: '向心聚拢', badge: '聚中心', timeLimitTenths: 2000 };
  if (s === TOTAL_LEVELS) return { level: TOTAL_LEVELS, distinctPets: 45, shiftMode: 'GATHER_CENTER', shiftLabel: '向心聚拢', badge: '终极👑', timeLimitTenths: 1100 };
  const pets = s <= 19 ? 42 : 45;
  const entry = EXTENDED_MODES[(s - 10) % EXTENDED_MODES.length];
  const sec = Math.max(115, Math.min(190, 190 - Math.floor(((s - 10) * 75) / 39)));
  return {
    level: s,
    distinctPets: pets,
    shiftMode: entry[0],
    shiftLabel: entry[1],
    badge: s >= 35 ? `${entry[2]}⚡` : entry[2],
    timeLimitTenths: sec * 10
  };
}

function petAssetPath(petId: number): string {
  const num = petId + 1;
  const padded = num < 10 ? `0${num}` : `${num}`;
  return `games/petlink/pets/pet_${padded}.png`;
}

function canConnect(cells: number[], idxA: number, idxB: number): boolean {
  if (idxA === idxB || idxA < 0 || idxB < 0 || idxA >= cells.length || idxB >= cells.length) {
    return false;
  }
  if (cells[idxA] < 0 || cells[idxA] !== cells[idxB]) {
    return false;
  }
  const pRows = ROWS + 2;
  const pCols = COLS + 2;
  const sr = Math.floor(idxA / COLS) + 1;
  const sc = (idxA % COLS) + 1;
  const tr = Math.floor(idxB / COLS) + 1;
  const tc = (idxB % COLS) + 1;

  const isPassable = (r: number, c: number): boolean => {
    if (r === tr && c === tc) return true;
    if (r === 0 || r === pRows - 1 || c === 0 || c === pCols - 1) return true;
    return cells[(r - 1) * COLS + (c - 1)] < 0;
  };

  const dirs: number[][] = [[-1, 0], [1, 0], [0, -1], [0, 1]];
  const best: number[] = new Array<number>(pRows * pCols * 4).fill(99);
  const queue: BfsNode[] = [];

  for (let d = 0; d < 4; d++) {
    const nr = sr + dirs[d][0];
    const nc = sc + dirs[d][1];
    if (nr >= 0 && nr < pRows && nc >= 0 && nc < pCols && isPassable(nr, nc)) {
      best[(nr * pCols + nc) * 4 + d] = 0;
      queue.push({ r: nr, c: nc, dir: d, turns: 0 });
    }
  }

  while (queue.length > 0) {
    const cur = queue.shift() as BfsNode;
    if (cur.r === tr && cur.c === tc) {
      return true;
    }
    for (let d = 0; d < 4; d++) {
      const nt = cur.turns + (d === cur.dir ? 0 : 1);
      if (nt > 2) continue;
      const nr = cur.r + dirs[d][0];
      const nc = cur.c + dirs[d][1];
      if (nr >= 0 && nr < pRows && nc >= 0 && nc < pCols && isPassable(nr, nc)) {
        const key = (nr * pCols + nc) * 4 + d;
        if (nt < best[key]) {
          best[key] = nt;
          if (d === cur.dir) {
            queue.unshift({ r: nr, c: nc, dir: d, turns: nt });
          } else {
            queue.push({ r: nr, c: nc, dir: d, turns: nt });
          }
        }
      }
    }
  }
  return false;
}

function findHintPair(cells: number[]): number[] | null {
  const active: number[] = [];
  for (let i = 0; i < cells.length; i++) {
    if (cells[i] >= 0) active.push(i);
  }
  for (let i = 0; i < active.length; i++) {
    for (let j = i + 1; j < active.length; j++) {
      const a = active[i];
      const b = active[j];
      if (cells[a] === cells[b] && canConnect(cells, a, b)) {
        return [a, b];
      }
    }
  }
  return null;
}

function shuffleBoard(cells: number[]): number[] {
  const active: number[] = [];
  const pets: number[] = [];
  for (let i = 0; i < cells.length; i++) {
    if (cells[i] >= 0) {
      active.push(i);
      pets.push(cells[i]);
    }
  }
  for (let attempt = 0; attempt < 14; attempt++) {
    for (let i = pets.length - 1; i > 0; i--) {
      const j = Math.floor(Math.random() * (i + 1));
      const tmp = pets[i];
      pets[i] = pets[j];
      pets[j] = tmp;
    }
    const next = cells.slice();
    for (let i = 0; i < active.length; i++) {
      next[active[i]] = pets[i];
    }
    if (findHintPair(next) !== null) {
      return next;
    }
  }
  const next = cells.slice();
  for (let i = 0; i < active.length; i++) {
    next[active[i]] = pets[i];
  }
  return next;
}

function createBoardForLevel(level: number): number[] {
  const info = getStageInfo(level);
  const pairs = (ROWS * COLS) / 2;
  const half: number[] = [];
  for (let i = 0; i < Math.min(info.distinctPets, pairs); i++) {
    half.push(i);
  }
  while (half.length < pairs) {
    half.push(Math.floor(Math.random() * info.distinctPets));
  }
  const cells: number[] = half.concat(half);
  return shuffleBoard(cells);
}

function applyShift(cells: number[], mode: string): number[] {
  if (mode === 'NONE') return cells;
  const g: number[][] = [];
  for (let r = 0; r < ROWS; r++) {
    const row: number[] = [];
    for (let c = 0; c < COLS; c++) {
      row.push(cells[r * COLS + c]);
    }
    g.push(row);
  }

  const rowL = (r: number, lo: number, hi: number): void => {
    let w = lo;
    for (let c = lo; c < hi; c++) {
      const v = g[r][c];
      if (v >= 0) { g[r][c] = -1; g[r][w++] = v; }
    }
  };
  const rowR = (r: number, lo: number, hi: number): void => {
    let w = hi - 1;
    for (let c = hi - 1; c >= lo; c--) {
      const v = g[r][c];
      if (v >= 0) { g[r][c] = -1; g[r][w--] = v; }
    }
  };
  const colU = (c: number, lo: number, hi: number): void => {
    let w = lo;
    for (let r = lo; r < hi; r++) {
      const v = g[r][c];
      if (v >= 0) { g[r][c] = -1; g[w++][c] = v; }
    }
  };
  const colD = (c: number, lo: number, hi: number): void => {
    let w = hi - 1;
    for (let r = hi - 1; r >= lo; r--) {
      const v = g[r][c];
      if (v >= 0) { g[r][c] = -1; g[w--][c] = v; }
    }
  };

  const midR = ROWS / 2;
  const midC = COLS / 2;

  if (mode === 'SHIFT_LEFT') { for (let r = 0; r < ROWS; r++) rowL(r, 0, COLS); }
  else if (mode === 'SHIFT_RIGHT') { for (let r = 0; r < ROWS; r++) rowR(r, 0, COLS); }
  else if (mode === 'SHIFT_DOWN') { for (let c = 0; c < COLS; c++) colD(c, 0, ROWS); }
  else if (mode === 'SHIFT_UP') { for (let c = 0; c < COLS; c++) colU(c, 0, ROWS); }
  else if (mode === 'SPLIT_VERTICAL') { for (let c = 0; c < COLS; c++) { colU(c, 0, midR); colD(c, midR, ROWS); } }
  else if (mode === 'SPLIT_HORIZONTAL') { for (let r = 0; r < ROWS; r++) { rowL(r, 0, midC); rowR(r, midC, COLS); } }
  else if (mode === 'GATHER_VERTICAL') { for (let c = 0; c < COLS; c++) { colD(c, 0, midR); colU(c, midR, ROWS); } }
  else if (mode === 'GATHER_HORIZONTAL') { for (let r = 0; r < ROWS; r++) { rowR(r, 0, midC); rowL(r, midC, COLS); } }
  else if (mode === 'SPLIT_OUTWARD') {
    for (let c = 0; c < COLS; c++) { colU(c, 0, midR); colD(c, midR, ROWS); }
    for (let r = 0; r < ROWS; r++) { rowL(r, 0, midC); rowR(r, midC, COLS); }
  } else if (mode === 'ALTERNATE_ROWS') {
    for (let r = 0; r < ROWS; r++) { if (r % 2 === 0) rowL(r, 0, COLS); else rowR(r, 0, COLS); }
  } else if (mode === 'ALTERNATE_COLS') {
    for (let c = 0; c < COLS; c++) { if (c % 2 === 0) colD(c, 0, ROWS); else colU(c, 0, ROWS); }
  } else if (mode === 'CORNER_TOP_LEFT') {
    for (let r = 0; r < ROWS; r++) rowL(r, 0, COLS);
    for (let c = 0; c < COLS; c++) colU(c, 0, ROWS);
  } else if (mode === 'CORNER_BOTTOM_RIGHT') {
    for (let r = 0; r < ROWS; r++) rowR(r, 0, COLS);
    for (let c = 0; c < COLS; c++) colD(c, 0, ROWS);
  } else if (mode === 'GATHER_CENTER') {
    let changed = true;
    let guard = 0;
    while (changed && guard < 32) {
      changed = false;
      guard++;
      for (let r = 0; r < ROWS; r++) {
        for (let c = 0; c < COLS; c++) {
          if (g[r][c] < 0) {
            if (r >= 1 && r <= midR - 1 && g[r - 1][c] >= 0) { g[r][c] = g[r - 1][c]; g[r - 1][c] = -1; changed = true; }
            else if (r >= midR && r < ROWS - 1 && g[r + 1][c] >= 0) { g[r][c] = g[r + 1][c]; g[r + 1][c] = -1; changed = true; }
          }
          if (g[r][c] < 0) {
            if (c >= 1 && c <= midC - 1 && g[r][c - 1] >= 0) { g[r][c] = g[r][c - 1]; g[r][c - 1] = -1; changed = true; }
            else if (c >= midC && c < COLS - 1 && g[r][c + 1] >= 0) { g[r][c] = g[r][c + 1]; g[r][c + 1] = -1; changed = true; }
          }
        }
      }
    }
  }

  const out: number[] = [];
  for (let r = 0; r < ROWS; r++) {
    for (let c = 0; c < COLS; c++) out.push(g[r][c]);
  }
  return out;
}

@Component
export struct PetLink25View {
  onBack: () => void = () => {};
  @State stage: number = GameBoxStorage.getLatestStage('pet_link', 1);
  @State latestStage: number = GameBoxStorage.getLatestStage('pet_link', 1);
  @State clearedLevels: number[] = GameBoxStorage.getClearedStages('pet_link');
  @State score: number = 0;
  @State bestScore: number = GameBoxStorage.getBestScore('pet_link');
  @State lives: number = 6;
  @State timeLeftTenths: number = 2000;
  @State cells: number[] = [];
  @State selectedIdx: number = -1;
  @State hintA: number = -1;
  @State hintB: number = -1;
  @State isPaused: boolean = false;
  @State showWin: boolean = false;
  @State showOver: boolean = false;
  @State showPicker: boolean = false;
  @State showResumeAsk: boolean = false;
  @State resumeSummary: string = '';
  @State toastText: string = '';
  @State portraitTransposed: boolean = true;
  private timerId: number = -1;
  private savedPayload: string = '';

  aboutToAppear(): void {
    GameBoxAudio.initPetSounds();
    const snap = GameBoxStorage.loadSnapshot('pet_link');
    if (snap !== null) {
      this.resumeSummary = snap.summary;
      this.savedPayload = snap.payload;
      this.showResumeAsk = true;
      this.cells = createBoardForLevel(this.stage);
    } else {
      this.startStage(this.stage, false, false);
    }
    this.timerId = setInterval(() => {
      if (!this.isPaused && !this.showWin && !this.showOver && !this.showPicker && !this.showResumeAsk) {
        if (this.timeLeftTenths > 0) {
          this.timeLeftTenths -= 1;
        } else {
          GameBoxStorage.clearSnapshot('pet_link');
          this.showOver = true;
        }
      }
    }, 100);
  }

  aboutToDisappear(): void {
    if (this.timerId >= 0) {
      clearInterval(this.timerId);
    }
    this.persistSnapshot();
  }

  private remainingPairs(): number {
    let cnt = 0;
    for (let i = 0; i < this.cells.length; i++) {
      if (this.cells[i] >= 0) cnt++;
    }
    return Math.floor(cnt / 2);
  }

  private persistSnapshot(): void {
    if (this.showWin || this.showOver || this.remainingPairs() === 0) return;
    const info = getStageInfo(this.stage);
    const sec = Math.ceil(this.timeLeftTenths / 10);
    const sum = `第 ${this.stage}/50 关(${info.badge}) · 剩 ${this.remainingPairs()} 对 · ${sec}s · ${this.score}分`;
    const pay = `v1|${this.stage}|${this.score}|${this.timeLeftTenths}|${this.lives}|${this.cells.join(',')}`;
    GameBoxStorage.saveSnapshot('pet_link', sum, pay);
  }

  private restoreFromPayload(payload: string): void {
    const parts = payload.split('|');
    if (parts.length >= 6 && parts[0] === 'v1') {
      this.stage = Math.max(1, Math.min(TOTAL_LEVELS, Number.parseInt(parts[1], 10)));
      this.score = Math.max(0, Number.parseInt(parts[2], 10));
      this.timeLeftTenths = Math.max(10, Number.parseInt(parts[3], 10));
      this.lives = Math.max(0, Number.parseInt(parts[4], 10));
      const arr = parts[5].split(',').map((s: string) => Number.parseInt(s, 10));
      if (arr.length === ROWS * COLS) {
        this.cells = arr;
      }
    }
  }

  private startStage(lvl: number, keepScore: boolean, keepLives: boolean): void {
    const safe = Math.max(1, Math.min(TOTAL_LEVELS, lvl));
    const info = getStageInfo(safe);
    this.stage = safe;
    if (!keepScore) this.score = 0;
    if (!keepLives) this.lives = 6;
    this.timeLeftTenths = info.timeLimitTenths;
    this.cells = createBoardForLevel(safe);
    this.selectedIdx = -1;
    this.hintA = -1;
    this.hintB = -1;
    this.isPaused = false;
    this.showWin = false;
    this.showOver = false;
    this.persistSnapshot();
  }

  private flashToast(msg: string): void {
    this.toastText = msg;
    setTimeout(() => {
      if (this.toastText === msg) this.toastText = '';
    }, 1200);
  }

  private onTileTap(idx: number): void {
    if (this.isPaused || this.showWin || this.showOver || this.cells[idx] < 0) return;
    if (this.selectedIdx < 0) {
      this.selectedIdx = idx;
      GameBoxAudio.playPetSound('click');
      return;
    }
    if (this.selectedIdx === idx) {
      this.selectedIdx = -1;
      GameBoxAudio.playPetSound('click');
      return;
    }
    if (!canConnect(this.cells, this.selectedIdx, idx)) {
      this.selectedIdx = idx;
      GameBoxAudio.playPetSound('click');
      return;
    }
    const info = getStageInfo(this.stage);
    const next = this.cells.slice();
    next[this.selectedIdx] = -1;
    next[idx] = -1;
    let shifted = applyShift(next, info.shiftMode);
    this.selectedIdx = -1;
    this.hintA = -1;
    this.hintB = -1;
    this.score += 10;
    this.timeLeftTenths = Math.min(info.timeLimitTenths, this.timeLeftTenths + 30);
    if (GameBoxStorage.saveBestScore('pet_link', this.score)) {
      this.bestScore = this.score;
    }
    this.flashToast('+10 · +3s');

    let left = 0;
    for (let i = 0; i < shifted.length; i++) {
      if (shifted[i] >= 0) left++;
    }
    if (left === 0) {
      this.cells = shifted;
      GameBoxAudio.playPetSound('clear');
      GameBoxStorage.clearSnapshot('pet_link');
      this.clearedLevels = GameBoxStorage.markStageCleared('pet_link', this.stage);
      this.latestStage = GameBoxStorage.advanceLatestStage('pet_link', Math.min(TOTAL_LEVELS, this.stage + 1));
      this.showWin = true;
      return;
    }
    GameBoxAudio.playPetSound('match');
    if (findHintPair(shifted) === null) {
      if (this.lives > 0) {
        this.lives--;
        shifted = shuffleBoard(shifted);
        this.flashToast('🔀 无路可走·自动重排 (-1)');
      } else {
        this.cells = shifted;
        GameBoxStorage.clearSnapshot('pet_link');
        this.showOver = true;
        return;
      }
    }
    this.cells = shifted;
    this.persistSnapshot();
  }

  private logicalIdx(dr: number, dc: number): number {
    if (this.portraitTransposed) {
      return (ROWS - 1 - dc) * COLS + dr;
    }
    return dr * COLS + dc;
  }

  build() {
    Stack() {
      Column({ space: 6 }) {
        // Slim Header Bar
        Row({ space: 6 }) {
          Button('←')
            .width(36).height(34).fontSize(15).fontColor('#F0FDF4')
            .backgroundColor('#14532D').border({ width: 1, color: '#4ADE80' }).borderRadius(10)
            .onClick(() => { this.persistSnapshot(); this.onBack(); })
          Column() {
            Text(`🐾 宠物连连看 2.5 · 第${this.stage}/50关`)
              .fontSize(14).fontWeight(FontWeight.Bold).fontColor('#F0FDF4')
            Text(`${getStageInfo(this.stage).shiftLabel} · 剩${this.remainingPairs()}对 · ❤️${this.lives} · ${this.score}分`)
              .fontSize(10.5).fontColor('#86EFAC')
          }.layoutWeight(1).alignItems(HorizontalAlign.Center)
          Button('↻')
            .width(36).height(34).fontSize(15).fontColor('#F0FDF4')
            .backgroundColor('#14532D').border({ width: 1, color: '#4ADE80' }).borderRadius(10)
            .onClick(() => { GameBoxStorage.clearSnapshot('pet_link'); this.startStage(this.stage, false, false); })
        }
        .width('100%').padding({ left: 8, right: 8, top: 6 })

        // Classic 4399 Countdown Bar
        Column({ space: 2 }) {
          Row() {
            Text(`⏱ ${Math.ceil(this.timeLeftTenths / 10)}s`)
              .fontSize(11).fontWeight(FontWeight.Bold)
              .fontColor(this.timeLeftTenths > 500 ? '#4ADE80' : '#FACC15')
            Blank()
            Text(this.toastText.length > 0 ? this.toastText : `最高 ${this.bestScore} 分`)
              .fontSize(11).fontColor('#BEF264').fontWeight(FontWeight.Bold)
          }.width('100%')
          Progress({ value: this.timeLeftTenths, total: getStageInfo(this.stage).timeLimitTenths, type: ProgressType.Linear })
            .color(this.timeLeftTenths > 500 ? '#4ADE80' : '#EF4444')
            .backgroundColor('#1E293B')
            .height(6)
            .width('100%')
        }
        .width('100%').padding({ left: 8, right: 8 })

        // Board Grid (10x14 Portrait Transposed or 14x10 Classic)
        Column({ space: 2 }) {
          if (this.isPaused) {
            Column({ space: 8 }) {
              Text('⏸').fontSize(44)
              Text('游戏已暂停（进度已自动存档）').fontSize(15).fontColor('#FDE047').fontWeight(FontWeight.Bold)
              Text('点击继续倒计时').fontSize(12).fontColor('#94A3B8')
            }
            .width('100%').height('100%').justifyContent(FlexAlign.Center)
            .onClick(() => { this.isPaused = false; })
          } else {
            ForEach(Array.from({ length: this.portraitTransposed ? COLS : ROWS }, (_v: Object, r: number) => r), (dr: number) => {
              Row({ space: 2 }) {
                ForEach(Array.from({ length: this.portraitTransposed ? ROWS : COLS }, (_v2: Object, c: number) => c), (dc: number) => {
                  if (this.cells.length === ROWS * COLS && this.cells[this.logicalIdx(dr, dc)] >= 0) {
                    Stack() {
                      Image($rawfile(petAssetPath(this.cells[this.logicalIdx(dr, dc)])))
                        .width('100%').height('100%').objectFit(ImageFit.Contain)
                    }
                    .layoutWeight(1)
                    .height('100%')
                    .backgroundColor('#F8FAFC')
                    .borderRadius(4)
                    .border({
                      width: (this.selectedIdx === this.logicalIdx(dr, dc) || this.hintA === this.logicalIdx(dr, dc) || this.hintB === this.logicalIdx(dr, dc)) ? 2 : 1,
                      color: this.selectedIdx === this.logicalIdx(dr, dc) ? '#FF2E63'
                        : (this.hintA === this.logicalIdx(dr, dc) || this.hintB === this.logicalIdx(dr, dc)) ? '#FDE047' : '#94A3B8'
                    })
                    .onClick(() => this.onTileTap(this.logicalIdx(dr, dc)))
                  } else {
                    Blank().layoutWeight(1).height('100%')
                  }
                })
              }
              .width('100%')
              .layoutWeight(1)
            })
          }
        }
        .width('100%')
        .layoutWeight(1)
        .padding(6)
        .backgroundColor('#0A0D14')
        .borderRadius(12)
        .border({ width: 1.5, color: '#334155' })
        .margin({ left: 6, right: 6 })

        // Bottom Controls
        Row({ space: 6 }) {
          Button(`💡 提示(${this.lives})`)
            .layoutWeight(1).height(44).fontSize(13).fontColor('#F0FDF4').backgroundColor('#14532D').borderRadius(10)
            .onClick(() => {
              if (this.lives > 0 && !this.isPaused) {
                const pair = findHintPair(this.cells);
                if (pair) {
                  this.lives--;
                  this.hintA = pair[0];
                  this.hintB = pair[1];
                  GameBoxAudio.playPetSound('click');
                  this.persistSnapshot();
                }
              }
            })
          Button('🔀 重排')
            .layoutWeight(1).height(44).fontSize(13).fontColor('#F0FDF4').backgroundColor('#14532D').borderRadius(10)
            .onClick(() => {
              if (this.lives > 0 && !this.isPaused) {
                this.lives--;
                this.cells = shuffleBoard(this.cells);
                this.selectedIdx = -1;
                this.hintA = -1;
                this.hintB = -1;
                GameBoxAudio.playPetSound('click');
                this.persistSnapshot();
              }
            })
          Button(this.isPaused ? '▶ 继续' : '⏸ 暂停')
            .layoutWeight(1).height(44).fontSize(13).fontColor('#F0FDF4').backgroundColor('#14532D').borderRadius(10)
            .onClick(() => { this.isPaused = !this.isPaused; this.persistSnapshot(); })
        }.width('100%').padding({ left: 6, right: 6 })

        Row({ space: 6 }) {
          Button(`☰ 自由选关（最新第${this.latestStage}/50关）`)
            .layoutWeight(1).height(42).fontSize(13).fontColor('#F0FDF4').backgroundColor('#166534').borderRadius(10)
            .onClick(() => { this.showPicker = true; })
          Button(this.portraitTransposed ? '原版14×10' : '竖排大格')
            .height(42).fontSize(12).fontColor('#F0FDF4').backgroundColor('#1E293B').borderRadius(10)
            .onClick(() => { this.portraitTransposed = !this.portraitTransposed; })
        }.width('100%').padding({ left: 6, right: 6, bottom: 8 })
      }
      .width('100%').height('100%').backgroundColor('#060B12')

      // Resume Unfinished Game Overlay
      if (this.showResumeAsk) {
        Column({ space: 10 }) {
          Text('🐾 继续上一局？').fontSize(18).fontWeight(FontWeight.Bold).fontColor('#BEF264')
          Text(this.resumeSummary).fontSize(13).fontColor('#E2E8F0')
          Button('继续残局').width('100%').height(44).backgroundColor('#22C55E').fontColor('#052E16').borderRadius(10)
            .onClick(() => { this.restoreFromPayload(this.savedPayload); this.showResumeAsk = false; })
          Button('新开本关').width('100%').height(42).backgroundColor('#334155').fontColor('#F8FAFC').borderRadius(10)
            .onClick(() => { GameBoxStorage.clearSnapshot('pet_link'); this.showResumeAsk = false; this.startStage(this.latestStage, false, false); })
        }
        .width('86%').padding(18).backgroundColor('#0F172A').borderRadius(16).border({ width: 1.5, color: '#4ADE80' })
      }

      // 50-Level Picker Overlay
      if (this.showPicker) {
        Column({ space: 8 }) {
          Text('🐾 宠物连连看 2.5 · 精选 50 关').fontSize(17).fontWeight(FontWeight.Bold).fontColor('#BEF264')
          Text(`最新进度：第 ${this.latestStage}/50 关 · 已通关 ${this.clearedLevels.length}/50`).fontSize(11).fontColor('#94A3B8')
          Grid() {
            ForEach(Array.from({ length: TOTAL_LEVELS }, (_v: Object, i: number) => i + 1), (lvl: number) => {
              GridItem() {
                Column() {
                  Text(this.clearedLevels.indexOf(lvl) >= 0 ? `${lvl}✓` : `${lvl}`)
                    .fontSize(13).fontWeight(FontWeight.Bold).fontColor('#FFFFFF')
                  Text(getStageInfo(lvl).badge).fontSize(9).fontColor('#86EFAC')
                }
                .width('100%').padding({ top: 6, bottom: 6 }).borderRadius(8)
                .backgroundColor(lvl === this.stage ? '#166534' : '#1E293B')
                .border({ width: lvl === this.stage ? 2 : 1, color: lvl === this.stage ? '#4ADE80' : '#334155' })
                .onClick(() => { this.showPicker = false; this.startStage(lvl, false, false); })
              }
            })
          }
          .columnsTemplate('1fr 1fr 1fr 1fr 1fr')
          .columnsGap(5).rowsGap(5)
          .height(320).width('100%')
          Button('关闭').width('100%').height(40).backgroundColor('#334155').fontColor('#FFFFFF').borderRadius(10)
            .onClick(() => { this.showPicker = false; })
        }
        .width('92%').padding(16).backgroundColor('#0F172A').borderRadius(16).border({ width: 1.5, color: '#4ADE80' })
      }

      // Victory Overlay
      if (this.showWin) {
        Column({ space: 10 }) {
          Text(this.stage >= TOTAL_LEVELS ? '🏆 全部 50 关大满贯通关！' : `🎉 第 ${this.stage} 关过关！`)
            .fontSize(18).fontWeight(FontWeight.Bold).fontColor('#BEF264')
          Text(`当前累计总分：${this.score} 分（最高：${this.bestScore} 分）`).fontSize(13).fontColor('#E2E8F0')
          Button(this.stage >= TOTAL_LEVELS ? '再战第 1 关' : `进入第 ${this.stage + 1} 关 →`)
            .width('100%').height(44).backgroundColor('#22C55E').fontColor('#052E16').borderRadius(10)
            .onClick(() => {
              if (this.stage >= TOTAL_LEVELS) {
                this.startStage(1, false, false);
              } else {
                const next = this.stage + 1;
                this.lives += next > 4 ? 2 : 1;
                this.startStage(next, true, true);
              }
            })
        }
        .width('86%').padding(18).backgroundColor('#0F172A').borderRadius(16).border({ width: 1.5, color: '#4ADE80' })
      }

      // Game Over Overlay
      if (this.showOver) {
        Column({ space: 10 }) {
          Text('⏱️ 挑战失败').fontSize(18).fontWeight(FontWeight.Bold).fontColor('#F87171')
          Text(`第 ${this.stage} 关未能在时限内消除完毕，本次得分：${this.score}`).fontSize(13).fontColor('#E2E8F0')
          Button(`重新挑战第 ${this.stage} 关`).width('100%').height(44).backgroundColor('#22C55E').fontColor('#052E16').borderRadius(10)
            .onClick(() => this.startStage(this.stage, false, false))
        }
        .width('86%').padding(18).backgroundColor('#0F172A').borderRadius(16).border({ width: 1.5, color: '#F87171' })
      }
    }
    .width('100%').height('100%')
  }
}
