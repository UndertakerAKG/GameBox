import { STARWATCH_ATLAS, StarwatchMapLayout } from './StarwatchAtlas';

export interface SwVec2 {
  x: number;
  y: number;
}

export interface SwEnemyDef {
  key: string;
  name: string;
  hp: number;
  speed: number;
  armor: number;
  reward: number;
  leak: number;
  radius: number;
  color: string;
  trait: string;
  fly: boolean;
  boss: boolean;
  title: string;
  bio: string;
  tip: string;
}

export interface SwTowerLevel {
  cost: number;
  dmg: number;
  range: number;
  rate: number;
  hitsAir: boolean;
  splash: number;
  magic: boolean;
  multi: number;
  chain: number;
  slow: number;
  slowDur: number;
}

export interface SwTowerDef {
  key: string;
  name: string;
  shortName: string;
  tag: string;
  color: string;
  levels: SwTowerLevel[];
}

export interface SwWaveGroup {
  type: string;
  count: number;
  gap: number;
  at: number;
  power: number;
}

export interface SwRuleDef {
  id: string;
  name: string;
  desc: string;
}

export interface SwLevelDef {
  id: string;
  num: number;
  chapter: number;
  name: string;
  theme: string;
  rule: SwRuleDef | null;
  mode: string;
  desc: string;
  difficultyText: string;
  lives: number;
  gold: number;
  power: number;
  hpMul: number;
  hpGrowth: number;
  path: SwVec2[];
  plots: SwVec2[];
  waves: SwWaveGroup[][];
}

export interface SwPlot {
  id: number;
  x: number;
  y: number;
  tower: SwTower | null;
}

export interface SwTower {
  id: number;
  key: string;
  levels: SwTowerLevel[];
  level: number;
  plotIndex: number;
  x: number;
  y: number;
  invested: number;
  cd: number;
  flash: number;
  tune: number;
}

export interface SwEnemy {
  id: number;
  type: string;
  def: SwEnemyDef;
  armor: number;
  hp: number;
  maxHp: number;
  x: number;
  y: number;
  baseSpeed: number;
  speed: number;
  d: number;
  barrier: number;
  mini: boolean;
  slowUntil: number;
  slowFactor: number;
  freezeUntil: number;
  burnUntil: number;
  burnDps: number;
  burnTick: number;
  age: number;
  nextCast: number;
  boostUntil: number;
  phase: boolean;
  revived: boolean;
  dead: boolean;
}

export interface SwProjectile {
  kind: string;
  x: number;
  y: number;
  dmg: number;
  tower: SwTower | null;
  target: SwEnemy | null;
  tx: number;
  ty: number;
  speed: number;
  life: number;
  chain: number;
  x0: number;
  y0: number;
  x1: number;
  y1: number;
  t: number;
  dur: number;
  arc: number;
  splash: number;
  h: number;
  dead: boolean;
}

export interface SwEffect {
  kind: string;
  x: number;
  y: number;
  r: number;
  t: number;
  dur: number;
  x2: number;
  y2: number;
  color: string;
  done: boolean;
}

export interface SwFloater {
  text: string;
  x: number;
  y: number;
  t: number;
  dur: number;
  color: string;
}

export interface SwSpawnItem {
  atTime: number;
  type: string;
  hpScale: number;
}

export interface SwProgress {
  stars: Record<string, number>;
  seenEnemies: string[];
  modeWins: string[];
  endlessBest: number;
}

export const SW_CHAPTERS: string[] = [
  '翡翠森林', '日蚀沙海', '极光冰原', '赤焰火山', '幽魂墓园',
  '珊瑚浅海', '蒸汽工坊', '云上神殿', '红枫夜庭', '星河终境'
];

export const SW_SONGS: string[][] = [
  ['grass', '翡翠晨光'], ['desert', '沙海旧梦'], ['snow', '霜原回响'], ['lava', '赤焰行军'],
  ['mist', '幽庭钟摆'], ['coral', '珊瑚轻舟'], ['gear', '发条巡夜'], ['sky', '云上圣堂'],
  ['maple', '枫下对决'], ['stars', '星河引力'], ['siege', '破城战鼓'], ['eclipse', '永夜龙吟']
];

const CHAPTER_THEMES: string[] = [
  'grass', 'desert', 'snow', 'lava', 'grass',
  'desert', 'lava', 'snow', 'grass', 'lava'
];

const TIME_NAMES: string[] = ['晨曦', '薄雾', '残月', '流光', '暮色', '幻影', '双星', '风暴', '破晓', '永恒'];
const RELIC_NAMES: string[] = ['古门', '花树', '方尖碑', '晶簇', '熔岩井', '浮空岛'];

const RULES: SwRuleDef[] = [
  { id: 'standard', name: '标准守卫', desc: '常规防守，灵活布置防线。' },
  { id: 'swift', name: '疾风来袭', desc: '敌人移动速度提高 20%。' },
  { id: 'bounty', name: '赏金契约', desc: '击败敌人获得额外 30% 星币。' },
  { id: 'tide', name: '魔力潮汐', desc: '两个魔法技能冷却缩短 30%。' },
  { id: 'armor', name: '钢铁军团', desc: '敌人额外获得 15% 护甲，法术可以破甲。' },
  { id: 'scarcity', name: '物资紧缺', desc: '初始星币减少 15%，波次奖励增加 30%。' },
  { id: 'reinforced', name: '精英军团', desc: '巨怪和首领生命提高 35%。' },
  { id: 'no_cannon', name: '精灵盟约', desc: '本关无法建造炮塔，但初始星币额外增加。' },
  { id: 'fast_prep', name: '紧急备战', desc: '波次间准备时间缩短为 6 秒。' },
  { id: 'blessed', name: '结界赐福', desc: '结界额外获得 5 点生命，守住防线。' }
];

export const SW_TOWERS: Record<string, SwTowerDef> = {
  'arrow': {
    key: 'arrow', name: '翡翠箭塔', shortName: '箭塔', tag: '迅捷·对空', color: '#9CCC65',
    levels: [
      { cost: 70, dmg: 15, range: 118, rate: 1.15, hitsAir: true, splash: 0, magic: false, multi: 1, chain: 0, slow: 0, slowDur: 0 },
      { cost: 75, dmg: 25, range: 130, rate: 1.30, hitsAir: true, splash: 0, magic: false, multi: 1, chain: 0, slow: 0, slowDur: 0 },
      { cost: 140, dmg: 40, range: 144, rate: 1.50, hitsAir: true, splash: 0, magic: false, multi: 2, chain: 0, slow: 0, slowDur: 0 }
    ]
  },
  'cannon': {
    key: 'cannon', name: '烈焰炮塔', shortName: '炮塔', tag: '爆破·对地', color: '#FFB74D',
    levels: [
      { cost: 110, dmg: 36, range: 112, rate: 0.62, hitsAir: false, splash: 52, magic: false, multi: 1, chain: 0, slow: 0, slowDur: 0 },
      { cost: 110, dmg: 60, range: 120, rate: 0.68, hitsAir: false, splash: 60, magic: false, multi: 1, chain: 0, slow: 0, slowDur: 0 },
      { cost: 195, dmg: 96, range: 132, rate: 0.75, hitsAir: false, splash: 70, magic: false, multi: 1, chain: 0, slow: 0, slowDur: 0 }
    ]
  },
  'mage': {
    key: 'mage', name: '秘法之塔', shortName: '法塔', tag: '魔法·破甲', color: '#B39DDB',
    levels: [
      { cost: 130, dmg: 28, range: 115, rate: 0.82, hitsAir: true, splash: 0, magic: true, multi: 1, chain: 0, slow: 0, slowDur: 0 },
      { cost: 125, dmg: 46, range: 125, rate: 0.92, hitsAir: true, splash: 0, magic: true, multi: 1, chain: 0, slow: 0, slowDur: 0 },
      { cost: 205, dmg: 74, range: 138, rate: 1.02, hitsAir: true, splash: 0, magic: true, multi: 1, chain: 2, slow: 0, slowDur: 0 }
    ]
  },
  'frost': {
    key: 'frost', name: '寒霜之塔', shortName: '冰塔', tag: '冰霜·减速', color: '#4FC3F7',
    levels: [
      { cost: 90, dmg: 9, range: 96, rate: 0.90, hitsAir: true, splash: 0, magic: true, multi: 1, chain: 0, slow: 0.35, slowDur: 1.3 },
      { cost: 100, dmg: 14, range: 104, rate: 1.00, hitsAir: true, splash: 0, magic: true, multi: 1, chain: 0, slow: 0.45, slowDur: 1.6 },
      { cost: 160, dmg: 21, range: 116, rate: 1.10, hitsAir: true, splash: 0, magic: true, multi: 1, chain: 0, slow: 0.55, slowDur: 2.0 }
    ]
  }
};

export const SW_TOWER_ORDER: string[] = ['arrow', 'cannon', 'mage', 'frost'];

const TRAIT_INFO: Record<string, string[]> = {
  'heal': ['愈合之歌', '每 4 秒为附近同伴恢复 8% 生命。', '用陨星一并击中治疗者和身边的同伴。'],
  'bark': ['硬化', '生命过半时，受到的物理伤害减半。', '让秘法之塔先削去一半生命，再交给箭塔。'],
  'sprint': ['疾冲', '每 4 秒向前冲刺 1 秒。', '用寒霜禁锢拦下冲刺，在出口补一座箭塔。'],
  'shield': ['晶盾', '出场时携带相当于 30% 生命的护盾。', '提前破盾，让后段的塔直接攻击本体。'],
  'fury': ['狂暴', '生命低于一半后移速提高 55%。', '把寒霜之塔放在中后段，拦截受伤的敌人。'],
  'ward': ['法术屏障', '受到的魔法伤害降低 45%。', '用翡翠箭塔集火，地面敌人还可用炮塔。'],
  'revive': ['不灭', '首次倒下时以 30% 生命复生一次。', '在路线后半段预留火力，收割复生者。'],
  'haste': ['风鼓', '每 4 秒让周围同伴加速 25%，持续 2 秒。', '等队伍聚拢后，用寒霜禁锢抵消加速。'],
  'frost': ['冰脉', '冻结和减速效果的持续时间缩短 70%。', '减少对控制的依赖，多升级输出塔。'],
  'regen': ['再生', '每秒恢复最大生命的 1.6%。', '让两座塔的射程重叠，集中爆发。'],
  'phase': ['虚化', '每 5 秒虚化 1 秒，所受伤害降低 70%。', '等虚化的光环消散，再投下陨星。'],
  'blink': ['折跃', '每 5 秒向前瞬移一小段路。', '将防线延伸到转弯之后，别让它跳过火力。'],
  'split': ['分裂', '死亡时分裂成两只小型分身，各有 20% 生命。', '保留范围技能，一次覆盖两只分身。'],
  'siphon': ['迟滞', '每 5 秒让最近的一座塔额外冷却 0.65 秒。', '用两座或更多塔交叉覆盖道路。'],
  'vault': ['贪财', '携带双倍赏金，越接近出口跑得越快。', '在前半段击杀，尽早把赏金投入升级。'],
  'guard': ['守护结界', '每 4 秒给附近同伴套上 12% 生命的薄盾。', '塔群集中破盾，避免让它反复施法。']
};

interface LegionRow {
  name: string;
  hp: number;
  spd: number;
  arm: number;
  tr: string;
  fly: boolean;
  boss: boolean;
}

const LEGION_ROWS: LegionRow[] = [
  { name: '赤伞巫师', hp: 64, spd: 54, arm: 0, tr: 'heal', fly: false, boss: false },
  { name: '荆棘树卫', hp: 136, spd: 40, arm: 12, tr: 'bark', fly: false, boss: false },
  { name: '金翅蜂后', hp: 82, spd: 79, arm: 0, tr: 'sprint', fly: true, boss: false },
  { name: '晶背蜗牛', hp: 142, spd: 36, arm: 20, tr: 'shield', fly: false, boss: false },
  { name: '烈尾沙蝎', hp: 100, spd: 63, arm: 18, tr: 'fury', fly: false, boss: false },
  { name: '碧鳞王蛇', hp: 88, spd: 81, arm: 5, tr: 'ward', fly: false, boss: false },
  { name: '沙墓法老', hp: 126, spd: 45, arm: 18, tr: 'revive', fly: false, boss: false },
  { name: '黄金沙灵', hp: 125, spd: 53, arm: 5, tr: 'haste', fly: true, boss: false },
  { name: '雪山巨猿', hp: 185, spd: 43, arm: 15, tr: 'frost', fly: false, boss: false },
  { name: '紫晶冰蛾', hp: 76, spd: 89, arm: 0, tr: 'phase', fly: true, boss: false },
  { name: '霜牙海象', hp: 212, spd: 39, arm: 32, tr: 'shield', fly: false, boss: false },
  { name: '极光灵鹿', hp: 106, spd: 71, arm: 4, tr: 'heal', fly: false, boss: false },
  { name: '熔火蜥蜴', hp: 110, spd: 74, arm: 9, tr: 'regen', fly: false, boss: false },
  { name: '不死火凰', hp: 92, spd: 76, arm: 0, tr: 'revive', fly: true, boss: false },
  { name: '黑曜岩魔', hp: 230, spd: 36, arm: 42, tr: 'bark', fly: false, boss: false },
  { name: '狱焰魔颅', hp: 91, spd: 78, arm: 8, tr: 'blink', fly: true, boss: false },
  { name: '幽冥新娘', hp: 102, spd: 60, arm: 0, tr: 'phase', fly: true, boss: false },
  { name: '深渊魔眼', hp: 124, spd: 53, arm: 5, tr: 'siphon', fly: true, boss: false },
  { name: '贪欲宝箱', hp: 139, spd: 58, arm: 26, tr: 'vault', fly: false, boss: false },
  { name: '收魂使者', hp: 172, spd: 54, arm: 18, tr: 'haste', fly: false, boss: false },
  { name: '红礁巨蟹', hp: 170, spd: 47, arm: 40, tr: 'fury', fly: false, boss: false },
  { name: '雷光水母', hp: 85, spd: 76, arm: 0, tr: 'split', fly: true, boss: false },
  { name: '怒潮鲨卫', hp: 132, spd: 69, arm: 20, tr: 'sprint', fly: false, boss: false },
  { name: '碧海玄龟', hp: 242, spd: 33, arm: 38, tr: 'guard', fly: false, boss: false },
  { name: '发条蜘蛛', hp: 102, spd: 79, arm: 19, tr: 'split', fly: false, boss: false },
  { name: '巡空旋翼', hp: 82, spd: 94, arm: 8, tr: 'sprint', fly: true, boss: false },
  { name: '蒸汽铁卫', hp: 195, spd: 46, arm: 35, tr: 'siphon', fly: false, boss: false },
  { name: '黄铜狮王', hp: 196, spd: 52, arm: 18, tr: 'ward', fly: false, boss: false },
  { name: '雷暴渡鸦', hp: 89, spd: 87, arm: 0, tr: 'blink', fly: true, boss: false },
  { name: '云海白羊', hp: 144, spd: 53, arm: 12, tr: 'shield', fly: false, boss: false },
  { name: '闪电精魂', hp: 94, spd: 91, arm: 5, tr: 'haste', fly: false, boss: false },
  { name: '风羽猎手', hp: 105, spd: 78, arm: 8, tr: 'ward', fly: true, boss: false },
  { name: '赤影刺客', hp: 94, spd: 92, arm: 10, tr: 'blink', fly: false, boss: false },
  { name: '夜行幽豹', hp: 107, spd: 85, arm: 6, tr: 'phase', fly: false, boss: false },
  { name: '鸦面医师', hp: 141, spd: 50, arm: 10, tr: 'heal', fly: false, boss: false },
  { name: '暮夜魔君', hp: 310, spd: 48, arm: 20, tr: 'revive', fly: true, boss: true },
  { name: '裂星晶核', hp: 158, spd: 61, arm: 18, tr: 'split', fly: true, boss: false },
  { name: '日耀祭司', hp: 168, spd: 55, arm: 10, tr: 'guard', fly: false, boss: false },
  { name: '银月女巫', hp: 126, spd: 70, arm: 8, tr: 'siphon', fly: false, boss: false },
  { name: '蚀界黑洞', hp: 187, spd: 51, arm: 15, tr: 'phase', fly: true, boss: false },
  { name: '三首毒龙', hp: 370, spd: 42, arm: 25, tr: 'regen', fly: false, boss: true },
  { name: '永夜星龙', hp: 860, spd: 39, arm: 22, tr: 'fury', fly: true, boss: true }
];

function buildEnemies(): Record<string, SwEnemyDef> {
  const m: Record<string, SwEnemyDef> = {
    'slime': { key: 'slime', name: '翡翠史莱姆', hp: 46, speed: 48, armor: 0, reward: 7, leak: 1, radius: 10, color: '#55B971', trait: '', fly: false, boss: false, title: '草叶间的微光', bio: '移动缓慢，常常挤作一团。', tip: '在弯道内侧建翡翠箭塔，等聚拢再放陨星。' },
    'grunt': { key: 'grunt', name: '哥布林', hp: 54, speed: 56, armor: 0, reward: 8, leak: 1, radius: 11, color: '#7CC45A', trait: '', fly: false, boss: false, title: '林间掠夺者', bio: '没有护甲，擅长成群冲击防线。', tip: '用烈焰炮塔轰击密集队伍。' },
    'runner': { key: 'runner', name: '狼骑', hp: 42, speed: 112, armor: 0, reward: 9, leak: 1, radius: 10, color: '#B3A18C', trait: '', fly: false, boss: false, title: '疾驰的猎手', bio: '狼骑冲刺极快，几息间穿过射程。', tip: '寒霜之塔配翡翠箭塔放在弯道。' },
    'skeleton': { key: 'skeleton', name: '遗迹骷髅兵', hp: 95, speed: 65, armor: 0.18, reward: 12, leak: 1, radius: 11, color: '#DDD7BB', trait: '', fly: false, boss: false, title: '遗迹哨兵', bio: '残破甲片可挡部分物理伤害。', tip: '用秘法之塔穿透护甲。' },
    'orc': { key: 'orc', name: '重甲兽人', hp: 165, speed: 45, armor: 0.45, reward: 17, leak: 2, radius: 14, color: '#5F9D6A', trait: '', fly: false, boss: false, title: '铁壁先锋', bio: '厚重铠甲抵消近半物理伤害。', tip: '优先升级秘法之塔搭配寒霜塔。' },
    'bat': { key: 'bat', name: '石像鬼', hp: 62, speed: 92, armor: 0, reward: 12, leak: 1, radius: 10, color: '#9B82D6', trait: '', fly: true, boss: false, title: '暗翼斥候', bio: '空中快速飞行，炮塔无法命中。', tip: '部署翡翠箭塔和秘法之塔对空。' },
    'brute': { key: 'brute', name: '巨怪', hp: 430, speed: 37, armor: 0.25, reward: 40, leak: 3, radius: 18, color: '#CF8A52', trait: '', fly: false, boss: false, title: '山岭巨兽', bio: '生命值极高，突破重创结界。', tip: '在火力交汇处用寒霜禁锢配合秘法塔。' },
    'boss': { key: 'boss', name: '战争领主', hp: 1650, speed: 30, armor: 0.35, reward: 160, leak: 8, radius: 24, color: '#D2504A', trait: '', fly: false, boss: true, title: '军团首领', bio: '超高生命与厚实护甲。', tip: '先升级秘法塔并用陨星清理随从。' }
  };
  const colors: string[] = ['#F8AD68', '#B1EE86', '#87CCFA', '#E6B2FF'];
  for (let i = 0; i < LEGION_ROWS.length; i++) {
    const r = LEGION_ROWS[i];
    const key = `m${i}`;
    const ti = TRAIT_INFO[r.tr];
    const rew = (r.boss ? 36 : Math.round(5 + r.hp / 24)) * (r.tr === 'vault' ? 2 : 1);
    m[key] = {
      key, name: r.name, hp: r.hp, speed: r.spd, armor: r.arm / 100,
      reward: rew, leak: r.boss ? 8 : (r.hp >= 150 ? 2 : 1), radius: r.boss ? 21 : 12,
      color: colors[i % 4], trait: r.tr, fly: r.fly, boss: r.boss,
      title: ti[0], bio: ti[1], tip: ti[2]
    };
  }
  return m;
}

export const SW_ENEMIES: Record<string, SwEnemyDef> = buildEnemies();

function buildRoster(): string[] {
  const arr: string[] = [];
  for (let i = 0; i < LEGION_ROWS.length; i++) arr.push(`m${i}`);
  const inserts: [number, string][] = [
    [0, 'slime'], [1, 'grunt'], [10, 'runner'], [15, 'orc'],
    [20, 'skeleton'], [25, 'brute'], [30, 'bat'], [35, 'boss']
  ];
  for (let i = 0; i < inserts.length; i++) {
    arr.splice(inserts[i][0], 0, inserts[i][1]);
  }
  return arr;
}

export const SW_ROSTER: string[] = buildRoster();

function pairsToNorm(flat: number[]): SwVec2[] {
  const out: SwVec2[] = [];
  for (let i = 0; i + 1 < flat.length; i += 2) {
    out.push({ x: flat[i] / 960, y: flat[i + 1] / 600 });
  }
  return out;
}

function storyWaves(n: number): SwWaveGroup[][] {
  const latest = Math.min(SW_ROSTER.length - 1, Math.floor((n - 1) / 2));
  const newest = SW_ROSTER[latest];
  const count = 7 + Math.floor((n - 1) / 25);
  const pool: string[] = [];
  for (let i = 0; i <= latest; i++) {
    const k = SW_ROSTER[i];
    if (!SW_ENEMIES[k].boss && k !== 'brute') pool.push(k);
  }
  const waves: SwWaveGroup[][] = [];
  for (let w = 0; w < count; w++) {
    const groups: SwWaveGroup[] = [];
    const last = w === count - 1;
    const key = w < 2 && n > 18 ? ['slime', 'grunt', 'm0'][(w + n) % 3] : pool[(n * 3 + w * 7) % pool.length];
    const alt = pool[Math.max(0, pool.length - 1 - (n + w) % Math.min(6, pool.length))];
    const amount = (n > 4 && n < 35 ? 8 : 6) + Math.floor(n / 40) + w;
    const gap = 0.94 - Math.min(0.32, n * 0.0015 + w * 0.022);
    if (w === 1 || last || w === 4) {
      const heavy = SW_ENEMIES[newest].boss || newest === 'brute';
      const elite = last && n % 10 === 0;
      if (!heavy || last || (w === 4 && newest !== 'boss')) {
        groups.push({ type: newest, count: heavy || elite ? 1 : 2 + Math.floor(w / 2), gap: 1.2, at: 1.7, power: elite && !heavy ? 4 : 1 });
      }
    }
    groups.push({ type: key, count: Math.max(4, Math.round(amount * (w % 3 === 2 ? 0.65 : 1))), gap, at: 0, power: 1 });
    if (w >= 2) {
      groups.push({ type: alt, count: 2 + Math.floor(w * 0.4), gap: w % 3 === 2 ? 0.36 : 0.74, at: w % 3 === 1 ? 4 : 2, power: 1 });
    }
    if (n >= 25 && w >= 6) {
      groups.push({ type: pool[(w + n) % pool.length], count: 2 + Math.floor(n / 32), gap: 0.56, at: 6, power: 1 });
    }
    if (n >= 51 && w === count - 2) {
      groups.push({ type: 'brute', count: 1 + Math.floor(n / 80), gap: 2, at: 2, power: 1 });
    }
    if (n >= 71 && n % 10 === 0 && n < 100 && last) {
      groups.push({ type: 'boss', count: 1, gap: 1, at: 8, power: 1 });
    }
    waves.push(groups);
  }
  return waves;
}

export function generatedEndlessWave(n: number): SwWaveGroup[] {
  const wave: SwWaveGroup[] = [
    { type: n < 5 ? 'grunt' : (n % 3 === 0 ? 'orc' : 'runner'), count: Math.min(32, 6 + Math.floor(n * 0.8)), gap: Math.max(0.3, 0.72 - n * 0.008), at: 0, power: 1 }
  ];
  if (n >= 3) wave.push({ type: n % 2 === 1 ? 'bat' : 'grunt', count: Math.min(24, 3 + Math.floor(n * 0.5)), gap: 0.55, at: 3, power: 1 });
  if (n >= 6) wave.push({ type: 'orc', count: Math.min(20, 2 + Math.floor(n / 3)), gap: 0.85, at: 5, power: 1 });
  if (n >= 10) wave.push({ type: 'brute', count: Math.min(8, 1 + Math.floor(n / 10)), gap: 2, at: 7, power: 1 });
  if (n % 5 === 0) wave.push({ type: 'boss', count: Math.min(4, 1 + Math.floor(n / 25)), gap: 7, at: 10, power: 1 });
  return wave;
}

export function buildCampaignLevel(idx: number): SwLevelDef {
  const i = Math.max(0, Math.min(STARWATCH_ATLAS.length - 1, idx));
  const layout: StarwatchMapLayout = STARWATCH_ATLAS[i];
  const n = i + 1;
  const chapter = Math.floor(i / 10);
  const slot = i % 10;
  const rule = RULES[i < 2 ? 0 : 1 + (i - 2) % 9];
  const power = 1 + 0.018 * i;
  const name = `${SW_CHAPTERS[chapter]} · ${TIME_NAMES[slot]}${RELIC_NAMES[(chapter + slot) % 6]}`;
  const gold = 285 + Math.floor(i * 1.8) + (rule.id === 'no_cannon' ? 50 : 0);
  const diffText = n <= 10 ? '入门' : n <= 30 ? '进阶' : n <= 60 ? '精英' : n <= 90 ? '史诗' : '传奇';
  return {
    id: `lv${n}`,
    num: n,
    chapter,
    name,
    theme: CHAPTER_THEMES[chapter],
    rule,
    mode: '',
    desc: `${rule.name} · ${rule.desc}`,
    difficultyText: diffText,
    lives: 15 + (rule.id === 'blessed' ? 5 : 0),
    gold,
    power,
    hpMul: power * (1.02 + 0.001 * i),
    hpGrowth: 0.1 + i * 0.0002,
    path: pairsToNorm(layout.nodes),
    plots: pairsToNorm(layout.plots),
    waves: storyWaves(n)
  };
}

export function buildModeLevel(modeId: string): SwLevelDef {
  const base = buildCampaignLevel(modeId === 'rush' ? 1 : 0);
  const waves: SwWaveGroup[][] = [];
  const count = modeId === 'endless' ? 12 : (modeId === 'rush' ? 12 : 10);
  for (let i = 1; i <= count; i++) waves.push(generatedEndlessWave(i));
  return {
    id: `mode-${modeId}`,
    num: 0,
    chapter: base.chapter,
    name: modeId === 'endless' ? '无尽守望' : (modeId === 'arcane' ? '秘法试炼' : '疾风突袭'),
    theme: base.theme,
    rule: null,
    mode: modeId,
    desc: modeId === 'endless' ? '无限增强波次，每 5 波首领来袭' : (modeId === 'arcane' ? '仅秘法塔与寒霜塔，技能冷却缩短' : '敌速 +35%，守住 12 波'),
    difficultyText: '挑战',
    lives: 20,
    gold: modeId === 'endless' ? 260 : 320,
    power: 1,
    hpMul: modeId === 'arcane' ? 0.92 : 1.0,
    hpGrowth: 0.11,
    path: base.path,
    plots: base.plots,
    waves
  };
}

export class StarwatchEngine {
  level: SwLevelDef;
  w: number = 960;
  h: number = 600;
  scale: number = 1.6;
  path: SwVec2[] = [];
  segLen: number[] = [];
  segCum: number[] = [0];
  pathLen: number = 1;
  spawnPt: SwVec2 = { x: 0, y: 0 };
  castlePt: SwVec2 = { x: 0, y: 0 };
  plots: SwPlot[] = [];
  waves: SwWaveGroup[][] = [];

  gold: number = 285;
  maxLives: number = 15;
  lives: number = 15;
  state: string = 'playing'; // playing | clearing | victory | defeat
  speed: number = 1;
  time: number = 0;
  nextId: number = 1;

  waveIndex: number = -1;
  waveActive: boolean = false;
  waveElapsed: number = 0;
  prepRemaining: number = 0;
  spawnQueue: SwSpawnItem[] = [];

  enemies: SwEnemy[] = [];
  towers: SwTower[] = [];
  projectiles: SwProjectile[] = [];
  effects: SwEffect[] = [];
  floaters: SwFloater[] = [];

  meteorCd: number = 0;
  meteorCdMax: number = 24;
  freezeCd: number = 0;
  freezeCdMax: number = 28;
  endTimer: number = 0;
  selectedTowerId: number = 0;
  onWaveClearedCb: ((waveNum: number) => void) | null = null;
  onEncounterCb: ((typeKey: string) => void) | null = null;

  constructor(level: SwLevelDef) {
    this.level = level;
    this.waves = level.waves.slice();
    this.gold = level.gold;
    this.maxLives = level.lives;
    this.lives = level.lives;

    for (let i = 0; i < level.path.length; i++) {
      this.path.push({ x: level.path[i].x * this.w, y: level.path[i].y * this.h });
    }
    let acc = 0;
    for (let i = 1; i < this.path.length; i++) {
      const len = Math.hypot(this.path[i].x - this.path[i - 1].x, this.path[i].y - this.path[i - 1].y);
      this.segLen.push(len);
      acc += len;
      this.segCum.push(acc);
    }
    this.pathLen = Math.max(1, acc);
    this.spawnPt = this.path[0];
    this.castlePt = this.path[this.path.length - 1];
    for (let i = 0; i < level.plots.length; i++) {
      this.plots.push({ id: i, x: level.plots[i].x * this.w, y: level.plots[i].y * this.h, tower: null });
    }

    const rid = level.rule ? level.rule.id : '';
    if (rid === 'scarcity') this.gold = Math.round(this.gold * 0.85);
    if (rid === 'tide') { this.meteorCdMax *= 0.7; this.freezeCdMax *= 0.7; }
    if (level.mode === 'arcane') { this.meteorCdMax *= 0.65; this.freezeCdMax *= 0.65; }
  }

  posAt(d: number): SwVec2 {
    if (d <= 0) return this.path[0];
    if (d >= this.pathLen) return this.path[this.path.length - 1];
    let lo = 0;
    let hi = this.segLen.length - 1;
    while (lo < hi) {
      const mid = (lo + hi) >> 1;
      if (this.segCum[mid + 1] < d) lo = mid + 1; else hi = mid;
    }
    const a = this.path[lo];
    const b = this.path[lo + 1];
    const t = (d - this.segCum[lo]) / Math.max(0.001, this.segLen[lo]);
    return { x: a.x + (b.x - a.x) * t, y: a.y + (b.y - a.y) * t };
  }

  canBuildType(key: string): boolean {
    if (this.level.mode === 'arcane' && key !== 'mage' && key !== 'frost') return false;
    if (this.level.rule && this.level.rule.id === 'no_cannon' && key === 'cannon') return false;
    return true;
  }

  getTower(id: number): SwTower | null {
    for (let i = 0; i < this.towers.length; i++) {
      if (this.towers[i].id === id) return this.towers[i];
    }
    return null;
  }

  buildTower(plotIndex: number, key: string): boolean {
    if (this.state !== 'playing' || !this.canBuildType(key)) return false;
    const def = SW_TOWERS[key];
    const plot = this.plots[plotIndex];
    if (!def || !plot || plot.tower !== null) return false;
    const cost = def.levels[0].cost;
    if (this.gold < cost) return false;
    this.gold -= cost;
    const scaled: SwTowerLevel[] = def.levels.map((lv: SwTowerLevel): SwTowerLevel => ({
      cost: lv.cost,
      dmg: Math.round(lv.dmg * this.level.power * 100) / 100,
      range: lv.range,
      rate: lv.rate * (1 + 0.045 * this.level.chapter),
      hitsAir: lv.hitsAir,
      splash: lv.splash,
      magic: lv.magic,
      multi: lv.multi,
      chain: lv.chain,
      slow: lv.slow,
      slowDur: lv.slowDur
    }));
    const tw: SwTower = {
      id: this.nextId++, key, levels: scaled, level: 0, plotIndex,
      x: plot.x, y: plot.y, invested: cost, cd: 0, flash: 0.35, tune: 0
    };
    this.towers.push(tw);
    plot.tower = tw;
    return true;
  }

  upgradeTower(id: number): boolean {
    const t = this.getTower(id);
    if (!t || t.level >= 2 || this.state !== 'playing') return false;
    const cost = t.levels[t.level + 1].cost;
    if (this.gold < cost) return false;
    this.gold -= cost;
    t.level += 1;
    t.invested += cost;
    t.flash = 0.5;
    return true;
  }

  tuneTower(id: number): boolean {
    const t = this.getTower(id);
    if (!t || t.tune >= 3 || this.state !== 'playing') return false;
    const cost = 30 + t.tune * 15;
    if (this.gold < cost) return false;
    this.gold -= cost;
    t.invested += cost;
    t.tune += 1;
    t.flash = 0.45;
    const base = SW_TOWERS[t.key].levels;
    for (let i = 0; i < t.levels.length; i++) {
      t.levels[i].dmg = Math.round(base[i].dmg * this.level.power * (1 + t.tune * 0.08) * 100) / 100;
    }
    return true;
  }

  sellTower(id: number): number {
    const t = this.getTower(id);
    if (!t || this.state !== 'playing') return 0;
    const val = Math.floor(t.invested * 0.7);
    this.gold += val;
    this.towers = this.towers.filter((x: SwTower) => x.id !== id);
    this.plots[t.plotIndex].tower = null;
    if (this.selectedTowerId === id) this.selectedTowerId = 0;
    this.floaters.push({ text: `+${val}`, x: t.x, y: t.y - 20, t: 0, dur: 0.9, color: '#FFE082' });
    return val;
  }

  callNextWave(): number {
    if (this.state !== 'playing' || this.waveActive || this.waveIndex + 1 >= this.waves.length) return -1;
    let bonus = 0;
    if (this.waveIndex >= 0 && this.prepRemaining > 0) {
      bonus = Math.floor(this.prepRemaining * 3);
      if (bonus > 0) {
        this.gold += bonus;
        this.floaters.push({ text: `+${bonus}`, x: this.castlePt.x, y: this.castlePt.y - 45, t: 0, dur: 1.2, color: '#FFD54F' });
      }
    }
    this.startWave();
    return bonus;
  }

  startWave(): void {
    this.waveIndex += 1;
    const wave = this.waves[this.waveIndex];
    if (!wave) return;
    const hpScale = this.level.hpMul * (1 + this.waveIndex * this.level.hpGrowth);
    const q: SwSpawnItem[] = [];
    for (let g = 0; g < wave.length; g++) {
      const grp = wave[g];
      if (this.onEncounterCb) this.onEncounterCb(grp.type);
      for (let k = 0; k < grp.count; k++) {
        q.push({ atTime: grp.at + k * grp.gap, type: grp.type, hpScale: hpScale * grp.power });
      }
    }
    q.sort((a: SwSpawnItem, b: SwSpawnItem) => a.atTime - b.atTime);
    this.spawnQueue = q;
    this.waveElapsed = -0.4;
    this.waveActive = true;
    this.prepRemaining = 0;
  }

  castMeteor(x: number, y: number): boolean {
    if (this.state !== 'playing' || this.meteorCd > 0) return false;
    this.meteorCd = this.meteorCdMax;
    this.effects.push({ kind: 'meteor', x, y, r: 74 * this.scale, t: 0, dur: 0.45, x2: 0, y2: 0, color: '#FF8A3D', done: false });
    return true;
  }

  castFreeze(x: number, y: number): boolean {
    if (this.state !== 'playing' || this.freezeCd > 0) return false;
    this.freezeCd = this.freezeCdMax;
    const r = 96 * this.scale;
    const r2 = r * r;
    for (let i = 0; i < this.enemies.length; i++) {
      const e = this.enemies[i];
      if (e.dead) continue;
      const dx = e.x - x;
      const dy = e.y - y;
      if (dx * dx + dy * dy <= r2) {
        e.freezeUntil = Math.max(e.freezeUntil, this.time + 2.6 * (e.def.trait === 'frost' ? 0.3 : 1));
        this.damage(e, 18, 'magic');
      }
    }
    this.effects.push({ kind: 'freeze', x, y, r, t: 0, dur: 0.6, x2: 0, y2: 0, color: '#5AD1FF', done: true });
    return true;
  }

  private spawnEnemy(type: string, hpScale: number): void {
    const def = SW_ENEMIES[type];
    if (!def) return;
    const rid = this.level.rule ? this.level.rule.id : '';
    let hp = Math.max(1, Math.round(def.hp * hpScale));
    if (rid === 'reinforced' && (type === 'brute' || def.boss)) hp = Math.round(hp * 1.35);
    let spd = def.speed * (1 + this.level.num * 0.0016);
    if (rid === 'swift') spd *= 1.2;
    if (this.level.mode === 'rush') spd *= 1.35;
    let armor = def.armor;
    if (rid === 'armor') armor = Math.min(0.8, armor + 0.15);
    this.enemies.push({
      id: this.nextId++, type, def, armor, hp, maxHp: hp,
      x: this.spawnPt.x, y: this.spawnPt.y, baseSpeed: spd, speed: spd, d: 0,
      barrier: def.trait === 'shield' ? hp * 0.3 : 0, mini: false,
      slowUntil: 0, slowFactor: 0, freezeUntil: 0, burnUntil: 0, burnDps: 0, burnTick: 0.2,
      age: 0, nextCast: (def.trait === 'blink' || def.trait === 'siphon') ? 5 : 4,
      boostUntil: 0, phase: false, revived: false, dead: false
    });
  }

  private damage(e: SwEnemy, amount: number, kind: string): void {
    if (e.dead) return;
    let dmg = amount * (kind === 'magic' ? 1 : (1 - e.armor));
    const tr = e.def.trait;
    if (tr === 'bark' && kind === 'physical' && e.hp > e.maxHp * 0.5) dmg *= 0.5;
    if (tr === 'ward' && kind === 'magic') dmg *= 0.55;
    if (e.phase) dmg *= 0.3;
    const spent = Math.min(e.barrier, dmg);
    e.barrier -= spent;
    dmg -= spent;
    if (dmg >= e.hp && tr === 'revive' && !e.revived) {
      e.revived = true;
      e.hp = e.maxHp * 0.3;
      return;
    }
    e.hp -= dmg;
    if (e.hp <= 0) {
      e.hp = 0;
      e.dead = true;
      const rid = this.level.rule ? this.level.rule.id : '';
      const rew = (e.mini ? 0 : e.def.reward) + (rid === 'bounty' && !e.mini ? Math.round(e.def.reward * 0.3) : 0);
      if (rew > 0) {
        this.gold += rew;
        this.floaters.push({ text: `+${rew}`, x: e.x, y: e.y - 16, t: 0, dur: 0.75, color: '#FFE082' });
      }
      if (tr === 'split' && !e.mini) {
        const offs = [-26, 0];
        for (let k = 0; k < offs.length; k++) {
          const nd = Math.max(0, e.d + offs[k]);
          const pos = this.posAt(nd);
          this.enemies.push({
            id: this.nextId++, type: e.type, def: e.def, armor: e.armor,
            hp: e.maxHp * 0.2, maxHp: e.maxHp * 0.2, x: pos.x, y: pos.y,
            baseSpeed: e.baseSpeed, speed: e.baseSpeed, d: nd, barrier: 0, mini: true,
            slowUntil: 0, slowFactor: 0, freezeUntil: 0, burnUntil: 0, burnDps: 0, burnTick: 0.2,
            age: 0, nextCast: 99, boostUntil: 0, phase: false, revived: true, dead: false
          });
        }
      }
    }
  }

  update(dtRaw: number): void {
    const dt = Math.min(0.08, Math.max(0, dtRaw)) * this.speed;
    if (dt <= 0) return;
    this.time += dt;
    this.updateFx(dt);
    if (this.state === 'clearing') {
      this.endTimer -= dt;
      if (this.endTimer <= 0) this.state = 'victory';
      return;
    }
    if (this.state !== 'playing') return;

    this.meteorCd = Math.max(0, this.meteorCd - dt);
    this.freezeCd = Math.max(0, this.freezeCd - dt);

    if (!this.waveActive && this.waveIndex >= 0 && this.prepRemaining > 0) {
      this.prepRemaining -= dt;
      if (this.prepRemaining <= 0) {
        this.prepRemaining = 0;
        this.startWave();
      }
    }
    if (this.waveActive) {
      this.waveElapsed += dt;
      while (this.spawnQueue.length > 0 && this.spawnQueue[0].atTime <= this.waveElapsed) {
        const item = this.spawnQueue.shift()!;
        this.spawnEnemy(item.type, item.hpScale);
      }
    }

    // Update enemies
    for (let i = 0; i < this.enemies.length; i++) {
      const e = this.enemies[i];
      if (e.dead) continue;
      e.speed = e.baseSpeed * (e.boostUntil > this.time ? 1.25 : 1);
      const tr = e.def.trait;
      if (tr !== '' && e.freezeUntil <= this.time) {
        e.age += dt;
        e.phase = tr === 'phase' && (e.age % 5) > 4;
        if (tr === 'regen') e.hp = Math.min(e.maxHp, e.hp + e.maxHp * 0.016 * dt);
        if (tr === 'fury' && e.hp < e.maxHp * 0.5) e.speed *= 1.55;
        if (tr === 'vault') e.speed *= (1 + (e.d / this.pathLen) * 0.9);
        if (tr === 'sprint' && (e.age % 4) > 3) e.speed *= 1.85;
        if (e.age >= e.nextCast) {
          e.nextCast += (tr === 'blink' || tr === 'siphon') ? 5 : 4;
          if (tr === 'blink') e.d += 58 * this.scale;
          if (tr === 'heal' || tr === 'haste' || tr === 'guard') {
            const r2 = (92 * this.scale) * (92 * this.scale);
            for (let j = 0; j < this.enemies.length; j++) {
              const f = this.enemies[j];
              if (f === e || f.dead) continue;
              const dx = f.x - e.x; const dy = f.y - e.y;
              if (dx * dx + dy * dy > r2) continue;
              if (tr === 'heal') f.hp = Math.min(f.maxHp, f.hp + 0.08 * f.maxHp);
              if (tr === 'haste') f.boostUntil = this.time + 2;
              if (tr === 'guard') f.barrier = Math.max(f.barrier, 0.12 * f.maxHp);
            }
          }
        }
      }
      if (e.burnUntil > this.time) {
        e.burnTick -= dt;
        if (e.burnTick <= 0) {
          e.burnTick += 0.4;
          this.damage(e, e.burnDps * 0.4, 'magic');
          if (e.dead) continue;
        }
      }
      let sp = e.speed;
      if (e.freezeUntil > this.time) sp = 0;
      else if (e.slowUntil > this.time) sp *= (1 - e.slowFactor);
      e.d += sp * this.scale * dt;
      if (e.d >= this.pathLen) {
        e.dead = true;
        this.lives = Math.max(0, this.lives - (e.mini ? 1 : e.def.leak));
        this.floaters.push({ text: `-${e.mini ? 1 : e.def.leak}`, x: this.castlePt.x, y: this.castlePt.y - 36, t: 0, dur: 0.9, color: '#FF5252' });
        if (this.lives <= 0) { this.state = 'defeat'; return; }
        continue;
      }
      const pos = this.posAt(e.d);
      e.x = pos.x;
      e.y = pos.y;
    }
    this.enemies = this.enemies.filter((e: SwEnemy) => !e.dead);

    // Update towers
    for (let i = 0; i < this.towers.length; i++) {
      const t = this.towers[i];
      const lv = t.levels[t.level];
      if (t.flash > 0) t.flash = Math.max(0, t.flash - dt);
      if (t.cd > 0) t.cd = Math.max(0, t.cd - dt);
      if (t.cd > 0) continue;
      const r = lv.range * this.scale;
      const r2 = r * r;
      if (t.key === 'frost') {
        let hitAny = false;
        for (let j = 0; j < this.enemies.length; j++) {
          const e = this.enemies[j];
          if (e.dead) continue;
          const dx = e.x - t.x; const dy = e.y - t.y;
          if (dx * dx + dy * dy <= r2) {
            hitAny = true;
            e.slowFactor = Math.max(e.slowFactor, lv.slow);
            e.slowUntil = Math.max(e.slowUntil, this.time + lv.slowDur * (e.def.trait === 'frost' ? 0.3 : 1));
            this.damage(e, lv.dmg, 'magic');
          }
        }
        if (hitAny) {
          this.effects.push({ kind: 'frost', x: t.x, y: t.y, r, t: 0, dur: 0.45, x2: 0, y2: 0, color: '#5AD1FF', done: true });
          t.cd = 1 / lv.rate;
        }
      } else {
        const cands = this.enemies.filter((e: SwEnemy) => !e.dead && (!e.def.fly || lv.hitsAir) && ((e.x - t.x) * (e.x - t.x) + (e.y - t.y) * (e.y - t.y) <= r2));
        if (cands.length > 0) {
          cands.sort((a: SwEnemy, b: SwEnemy) => b.d - a.d);
          const count = Math.min(lv.multi, cands.length);
          for (let c = 0; c < count; c++) {
            const tg = cands[c];
            if (t.key === 'cannon') {
              const dist = Math.hypot(tg.x - t.x, tg.y - t.y);
              const dur = Math.max(0.16, dist / (300 * this.scale));
              this.projectiles.push({
                kind: 'cannon', x: t.x, y: t.y, dmg: lv.dmg, tower: t, target: tg, tx: tg.x, ty: tg.y,
                speed: 300 * this.scale, life: 1.8, chain: 0, x0: t.x, y0: t.y, x1: tg.x, y1: tg.y,
                t: 0, dur, arc: 48 * this.scale, splash: lv.splash * this.scale, h: 0, dead: false
              });
            } else {
              this.projectiles.push({
                kind: t.key === 'mage' ? 'magic' : 'arrow', x: t.x, y: t.y - 10, dmg: lv.dmg, tower: t,
                target: tg, tx: tg.x, ty: tg.y, speed: (t.key === 'mage' ? 440 : 620) * this.scale,
                life: 1.8, chain: lv.chain, x0: t.x, y0: t.y, x1: tg.x, y1: tg.y,
                t: 0, dur: 0.2, arc: 0, splash: 0, h: 0, dead: false
              });
            }
          }
          t.cd = 1 / lv.rate;
        }
      }
    }

    // Update projectiles
    for (let i = 0; i < this.projectiles.length; i++) {
      const p = this.projectiles[i];
      if (p.dead) continue;
      if (p.kind === 'cannon') {
        p.t += dt;
        const k = Math.min(1, p.t / p.dur);
        p.x = p.x0 + (p.x1 - p.x0) * k;
        p.y = p.y0 + (p.y1 - p.y0) * k;
        p.h = Math.sin(k * Math.PI) * p.arc;
        if (k >= 1) {
          p.dead = true;
          const r2 = p.splash * p.splash;
          for (let j = 0; j < this.enemies.length; j++) {
            const e = this.enemies[j];
            if (!e.dead && !e.def.fly && (e.x - p.x) * (e.x - p.x) + (e.y - p.y) * (e.y - p.y) <= r2) {
              this.damage(e, p.dmg, 'physical');
            }
          }
          this.effects.push({ kind: 'boom', x: p.x, y: p.y, r: p.splash, t: 0, dur: 0.42, x2: 0, y2: 0, color: '#FFB74D', done: true });
        }
      } else {
        const tg = p.target && !p.target.dead ? p.target : null;
        if (tg) { p.tx = tg.x; p.ty = tg.y; }
        const dx = p.tx - p.x; const dy = p.ty - p.y;
        const dist = Math.max(1, Math.hypot(dx, dy));
        const stepLen = p.speed * dt;
        if (dist <= stepLen + 5) {
          p.dead = true;
          if (tg) this.damage(tg, p.dmg, p.kind === 'magic' ? 'magic' : 'physical');
        } else {
          p.x += (dx / dist) * stepLen;
          p.y += (dy / dist) * stepLen;
          p.life -= dt;
          if (p.life <= 0) p.dead = true;
        }
      }
    }
    this.projectiles = this.projectiles.filter((p: SwProjectile) => !p.dead);
    this.enemies = this.enemies.filter((e: SwEnemy) => !e.dead);

    if (this.waveActive && this.spawnQueue.length === 0 && this.enemies.length === 0) {
      const rid = this.level.rule ? this.level.rule.id : '';
      const rew = Math.round((24 + this.waveIndex * 5) * (0.85 + this.level.hpMul * 0.15) * (rid === 'scarcity' ? 1.3 : 1));
      this.gold += rew;
      this.waveActive = false;
      if (this.level.mode === 'endless' && this.waveIndex >= this.waves.length - 3) {
        const cur = this.waves.length;
        for (let k = 1; k <= 10; k++) this.waves.push(generatedEndlessWave(cur + k));
      }
      if (this.onWaveClearedCb) this.onWaveClearedCb(this.waveIndex + 1);
      if (this.waveIndex >= this.waves.length - 1) {
        this.state = 'clearing';
        this.endTimer = 0.8;
      } else {
        this.prepRemaining = rid === 'fast_prep' ? 6 : 12;
      }
    }
  }

  private updateFx(dt: number): void {
    for (let i = 0; i < this.floaters.length; i++) {
      this.floaters[i].t += dt;
      this.floaters[i].y -= 28 * dt;
    }
    this.floaters = this.floaters.filter((f: SwFloater) => f.t < f.dur);

    for (let i = 0; i < this.effects.length; i++) {
      const eff = this.effects[i];
      eff.t += dt;
      if (eff.kind === 'meteor' && !eff.done && eff.t >= eff.dur) {
        eff.done = true;
        const r2 = eff.r * eff.r;
        for (let j = 0; j < this.enemies.length; j++) {
          const e = this.enemies[j];
          if (!e.dead && (e.x - eff.x) * (e.x - eff.x) + (e.y - eff.y) * (e.y - eff.y) <= r2) {
            this.damage(e, 170 * this.level.power, 'magic');
            if (!e.dead) { e.burnUntil = this.time + 2; e.burnDps = 12; }
          }
        }
        this.effects.push({ kind: 'boom', x: eff.x, y: eff.y, r: eff.r, t: 0, dur: 0.55, x2: 0, y2: 0, color: '#FF8A3D', done: true });
      }
    }
    this.effects = this.effects.filter((e: SwEffect) => e.t < e.dur);
  }

  stars(): number {
    if (this.lives >= this.maxLives) return 3;
    if (this.lives >= Math.ceil(this.maxLives * 0.6)) return 2;
    return 1;
  }
}
