/* 城堡守卫战 - 游戏数据配置（浏览器 / Node 通用） */
(function (root, factory) {
  if (typeof module === 'object' && module.exports) module.exports = factory();
  else root.CastleCfg = factory();
})(typeof self !== 'undefined' ? self : this, function () {
  'use strict';

  const ENEMIES = {
    grunt: {
      key: 'grunt', name: '哥布林', hp: 54, speed: 56, armor: 0,
      reward: 8, leak: 1, radius: 11, color: '#7cc45a', dark: '#35682a', eye: '#1c2b18',
    },
    runner: {
      key: 'runner', name: '狼骑', hp: 42, speed: 112, armor: 0,
      reward: 9, leak: 1, radius: 10, color: '#b3a18c', dark: '#5c4d3c', eye: '#2b2118',
    },
    orc: {
      key: 'orc', name: '重甲兽人', hp: 165, speed: 45, armor: 0.45,
      reward: 17, leak: 2, radius: 14, color: '#5f9d6a', dark: '#28492f', eye: '#131f15', shield: true,
    },
    bat: {
      key: 'bat', name: '石像鬼', hp: 62, speed: 92, armor: 0,
      reward: 12, leak: 1, radius: 10, color: '#9b82d6', dark: '#453374', eye: '#ffe082', fly: true,
    },
    brute: {
      key: 'brute', name: '巨怪', hp: 430, speed: 37, armor: 0.25,
      reward: 40, leak: 3, radius: 18, color: '#cf8a52', dark: '#6d3f1f', eye: '#2a1508', horns: true,
    },
    boss: {
      key: 'boss', name: '战争领主', hp: 1650, speed: 30, armor: 0.35,
      reward: 160, leak: 8, radius: 24, color: '#d2504a', dark: '#6d1f1c', eye: '#ffe082', boss: true,
    },
  };

  // levels[i].cost 为解锁到该等级所需金币（第 0 级即建造价）
  const TOWERS = {
    arrow: {
      key: 'arrow', name: '箭塔', glyph: '箭',
      color: '#9ccc65', dark: '#33691e', light: '#dcedc8',
      tag: '单体 · 可打空军',
      desc: '射速快，单体输出稳定，可以攻击飞行单位。升到三级可同时射出两支箭。',
      levels: [
        { cost: 70, dmg: 15, range: 118, rate: 1.15, hitsAir: true },
        { cost: 75, dmg: 25, range: 130, rate: 1.3, hitsAir: true },
        { cost: 140, dmg: 40, range: 144, rate: 1.5, hitsAir: true, multi: 2 },
      ],
    },
    cannon: {
      key: 'cannon', name: '炮塔', glyph: '炮',
      color: '#ffb74d', dark: '#8f4a00', light: '#ffe0b2',
      tag: '范围 · 不可打空军',
      desc: '炮弹落地爆炸，对一片区域造成物理伤害，但对飞行单位无效。',
      levels: [
        { cost: 110, dmg: 36, range: 112, rate: 0.62, splash: 52, hitsAir: false },
        { cost: 110, dmg: 60, range: 120, rate: 0.68, splash: 60, hitsAir: false },
        { cost: 195, dmg: 96, range: 132, rate: 0.75, splash: 70, hitsAir: false },
      ],
    },
    mage: {
      key: 'mage', name: '法师塔', glyph: '法',
      color: '#b39ddb', dark: '#4527a0', light: '#ede7f6',
      tag: '魔法 · 无视护甲',
      desc: '魔法弹无视护甲，天克重甲单位；升到三级后释放连锁闪电。',
      levels: [
        { cost: 130, dmg: 28, range: 115, rate: 0.82, magic: true, hitsAir: true },
        { cost: 125, dmg: 46, range: 125, rate: 0.92, magic: true, hitsAir: true },
        { cost: 205, dmg: 74, range: 138, rate: 1.02, magic: true, hitsAir: true, chain: 2 },
      ],
    },
    frost: {
      key: 'frost', name: '冰霜塔', glyph: '冰',
      color: '#4fc3f7', dark: '#01579b', light: '#e1f5fe',
      tag: '减速 · 范围',
      desc: '释放冰霜脉冲，对范围内所有敌人造成伤害并减速。',
      levels: [
        { cost: 90, dmg: 9, range: 96, rate: 0.9, slow: 0.35, slowDur: 1.3, hitsAir: true },
        { cost: 100, dmg: 14, range: 104, rate: 1.0, slow: 0.45, slowDur: 1.6, hitsAir: true },
        { cost: 160, dmg: 21, range: 116, rate: 1.1, slow: 0.55, slowDur: 2.0, hitsAir: true },
      ],
    },
  };

  const TOWER_ORDER = ['arrow', 'cannon', 'mage', 'frost'];

  const SKILLS = {
    meteor: {
      key: 'meteor', name: '陨石天降', short: '陨石', glyph: '陨', cd: 24,
      dmg: 170, radius: 74, burnDps: 12, burnDur: 2.0,
      color: '#ff8a3d', desc: '砸向指定区域，造成范围魔法伤害并点燃敌人',
    },
    freeze: {
      key: 'freeze', name: '寒冰冻结', short: '冰冻', glyph: '冻', cd: 28,
      dmg: 18, radius: 96, dur: 2.6,
      color: '#5ad1ff', desc: '冻结范围内的敌人，使其暂时无法移动',
    },
  };

  const SKILL_ORDER = ['meteor', 'freeze'];

  const PREP_TIME = 12;            // 波次间隔倒计时（秒）
  const EARLY_BONUS_PER_SEC = 3;   // 提前召唤，每秒倒计时奖励金币
  const SELL_RATIO = 0.7;          // 出售返还比例
  const MAX_LEVEL = 3;

  const THEMES = {
    grass: {
      name: '草原',
      cardGrad: 'linear-gradient(135deg, #2f7d4f 0%, #163f29 100%)',
      bgTop: '#2f7a4e', bgBot: '#1a452e',
      pathEdge: '#553a22', pathFill: '#b98c5b', pathLight: '#d6ad7c',
      pad: '#c9c2b4', padEdge: '#6b665c',
      accent: '#ffd166', decor: 'grass',
    },
    desert: {
      name: '沙漠',
      cardGrad: 'linear-gradient(135deg, #cf9a4f 0%, #7c5223 100%)',
      bgTop: '#dab46f', bgBot: '#b08344',
      pathEdge: '#7a5a35', pathFill: '#98713f', pathLight: '#b98e58',
      pad: '#e0d2b2', padEdge: '#7d6b4a',
      accent: '#ffe08a', decor: 'desert',
    },
    snow: {
      name: '雪原',
      cardGrad: 'linear-gradient(135deg, #5f9ec4 0%, #27506f 100%)',
      bgTop: '#bcdcee', bgBot: '#82aecb',
      pathEdge: '#4a6680', pathFill: '#8ea6bb', pathLight: '#c6d9e8',
      pad: '#e3edf4', padEdge: '#6f8aa0',
      accent: '#ffffff', decor: 'snow',
    },
    lava: {
      name: '熔岩',
      cardGrad: 'linear-gradient(135deg, #7f3030 0%, #331313 100%)',
      bgTop: '#402636', bgBot: '#20131f',
      pathEdge: '#150b10', pathFill: '#5e4a4a', pathLight: '#8f6d66',
      pad: '#77625f', padEdge: '#2a1c1c',
      accent: '#ff8a3d', decor: 'lava',
    },
  };

  const LEVELS = [
    {
      id: 'lv1',
      name: '翡翠平原',
      theme: 'grass',
      desc: '新兵试炼场，弯道多，适合熟悉防御塔的脾气。',
      difficulty: 1,
      difficultyText: '入门',
      lives: 20,
      gold: 230,
      hpMul: 1.0,
      path: [[0.075, 0.12], [0.72, 0.12], [0.72, 0.36], [0.25, 0.36], [0.25, 0.62], [0.75, 0.62], [0.75, 0.87], [0.44, 0.87]],
      plots: [[0.50, 0.24], [0.86, 0.24], [0.49, 0.49], [0.10, 0.49], [0.50, 0.745], [0.88, 0.745]],
      waves: [
        [{ t: 'grunt', n: 6, gap: 0.85 }],
        [{ t: 'grunt', n: 8, gap: 0.75 }],
        [{ t: 'runner', n: 6, gap: 0.5 }, { t: 'grunt', n: 6, gap: 0.8, at: 2 }],
        [{ t: 'grunt', n: 8, gap: 0.7 }, { t: 'runner', n: 8, gap: 0.45, at: 4 }],
        [{ t: 'orc', n: 4, gap: 1.2 }, { t: 'grunt', n: 8, gap: 0.6, at: 3 }],
        [{ t: 'bat', n: 8, gap: 0.7 }, { t: 'runner', n: 8, gap: 0.45, at: 2 }],
        [{ t: 'orc', n: 6, gap: 1.0 }, { t: 'bat', n: 8, gap: 0.6, at: 3 }],
        [{ t: 'brute', n: 2, gap: 2.4 }, { t: 'runner', n: 10, gap: 0.45, at: 1 }],
        [{ t: 'orc', n: 8, gap: 0.9 }, { t: 'bat', n: 8, gap: 0.55, at: 4 }, { t: 'brute', n: 2, gap: 2.2, at: 8 }],
        [{ t: 'boss', n: 1, gap: 1 }, { t: 'orc', n: 6, gap: 1.0, at: 3 }, { t: 'runner', n: 10, gap: 0.45, at: 7 }],
      ],
    },
    {
      id: 'lv2',
      name: '沙海古道',
      theme: 'desert',
      desc: '三折长廊，炮塔架在中间能一炮轰三段路。',
      difficulty: 2,
      difficultyText: '普通',
      lives: 20,
      gold: 250,
      hpMul: 1.28,
      costMul: 1.08,
      path: [[0.075, 0.86], [0.20, 0.86], [0.20, 0.15], [0.48, 0.15], [0.48, 0.85], [0.76, 0.85], [0.76, 0.18], [0.84, 0.18]],
      plots: [[0.34, 0.30], [0.34, 0.66], [0.62, 0.32], [0.62, 0.66], [0.09, 0.52], [0.90, 0.52], [0.90, 0.86]],
      waves: [
        [{ t: 'grunt', n: 8, gap: 0.75 }],
        [{ t: 'runner', n: 8, gap: 0.5 }, { t: 'grunt', n: 6, gap: 0.7, at: 2 }],
        [{ t: 'orc', n: 5, gap: 1.1 }, { t: 'grunt', n: 8, gap: 0.6, at: 2.5 }],
        [{ t: 'bat', n: 10, gap: 0.6 }],
        [{ t: 'runner', n: 14, gap: 0.4 }, { t: 'orc', n: 4, gap: 1.2, at: 3 }],
        [{ t: 'orc', n: 8, gap: 0.9 }, { t: 'bat', n: 8, gap: 0.55, at: 3.5 }],
        [{ t: 'brute', n: 3, gap: 2.2 }, { t: 'grunt', n: 10, gap: 0.55, at: 1.5 }],
        [{ t: 'bat', n: 12, gap: 0.5 }, { t: 'runner', n: 12, gap: 0.4, at: 2.5 }],
        [{ t: 'orc', n: 10, gap: 0.8 }, { t: 'brute', n: 3, gap: 2.4, at: 4 }],
        [{ t: 'brute', n: 4, gap: 2.0 }, { t: 'bat', n: 10, gap: 0.5, at: 2 }],
        [{ t: 'orc', n: 12, gap: 0.7 }, { t: 'runner', n: 16, gap: 0.38, at: 3 }],
        [{ t: 'boss', n: 1, gap: 1 }, { t: 'orc', n: 8, gap: 0.9, at: 4 }, { t: 'bat', n: 8, gap: 0.5, at: 8 }],
      ],
    },
    {
      id: 'lv3',
      name: '霜寒要塞',
      theme: 'snow',
      desc: '环形回廊加内圈螺旋，道路又长又绕，适合冰火两重天。',
      difficulty: 3,
      difficultyText: '困难',
      lives: 18,
      gold: 280,
      hpMul: 1.15,
      hpGrowth: 0.128,
      costMul: 1.18,
      path: [[0.07, 0.09], [0.93, 0.09], [0.93, 0.90], [0.07, 0.90], [0.07, 0.30], [0.76, 0.30], [0.76, 0.70], [0.28, 0.70], [0.28, 0.52], [0.56, 0.52]],
      plots: [[0.22, 0.20], [0.52, 0.20], [0.80, 0.20], [0.86, 0.50], [0.52, 0.61], [0.14, 0.60], [0.42, 0.80], [0.86, 0.80]],
      waves: [
        [{ t: 'grunt', n: 8, gap: 0.75 }],
        [{ t: 'runner', n: 8, gap: 0.45 }, { t: 'bat', n: 4, gap: 0.65, at: 1.5 }],
        [{ t: 'grunt', n: 6, gap: 0.6 }, { t: 'orc', n: 3, gap: 1.1, at: 2 }],
        [{ t: 'bat', n: 10, gap: 0.5 }, { t: 'runner', n: 8, gap: 0.42, at: 2 }],
        [{ t: 'brute', n: 2, gap: 2.4 }, { t: 'orc', n: 5, gap: 1.0, at: 2 }],
        [{ t: 'orc', n: 8, gap: 0.8 }, { t: 'bat', n: 8, gap: 0.5, at: 3 }],
        [{ t: 'runner', n: 16, gap: 0.35 }, { t: 'brute', n: 3, gap: 2.0, at: 3 }],
        [{ t: 'orc', n: 10, gap: 0.75 }, { t: 'bat', n: 10, gap: 0.45, at: 3 }],
        [{ t: 'brute', n: 4, gap: 1.9 }, { t: 'runner', n: 14, gap: 0.38, at: 2 }],
        [{ t: 'orc', n: 14, gap: 0.68 }, { t: 'bat', n: 12, gap: 0.45, at: 2.5 }, { t: 'brute', n: 4, gap: 2.0, at: 6 }],
        [{ t: 'runner', n: 20, gap: 0.32 }, { t: 'brute', n: 5, gap: 1.8, at: 3 }],
        [{ t: 'boss', n: 1, gap: 1 }, { t: 'orc', n: 10, gap: 0.8, at: 3.5 }, { t: 'bat', n: 10, gap: 0.45, at: 7 }, { t: 'brute', n: 3, gap: 2.0, at: 10 }],
      ],
    },
    {
      id: 'lv4',
      name: '熔岩魔堡',
      theme: 'lava',
      desc: '盘根错节的熔岩要道，敌人皮糙肉厚，没有退路可言。',
      difficulty: 4,
      difficultyText: '噩梦',
      lives: 16,
      gold: 380,
      hpMul: 1.15,
      hpGrowth: 0.15,
      costMul: 1.42,
      path: [[0.07, 0.16], [0.40, 0.16], [0.40, 0.45], [0.10, 0.45], [0.10, 0.74], [0.62, 0.74], [0.62, 0.28], [0.90, 0.28], [0.90, 0.87], [0.30, 0.87]],
      plots: [[0.22, 0.30], [0.51, 0.37], [0.78, 0.16], [0.25, 0.60], [0.49, 0.60], [0.78, 0.60], [0.48, 0.81], [0.78, 0.82]],
      waves: [
        [{ t: 'grunt', n: 8, gap: 0.7 }],
        [{ t: 'runner', n: 10, gap: 0.42 }, { t: 'orc', n: 2, gap: 1.0, at: 2 }],
        [{ t: 'bat', n: 8, gap: 0.5 }, { t: 'grunt', n: 8, gap: 0.55, at: 2 }],
        [{ t: 'orc', n: 5, gap: 0.85 }, { t: 'runner', n: 10, gap: 0.4, at: 2.5 }],
        [{ t: 'brute', n: 2, gap: 2.2 }, { t: 'bat', n: 6, gap: 0.5, at: 1.5 }],
        [{ t: 'orc', n: 8, gap: 0.75 }, { t: 'bat', n: 8, gap: 0.45, at: 3 }],
        [{ t: 'brute', n: 3, gap: 1.9 }, { t: 'runner', n: 14, gap: 0.35, at: 1.5 }],
        [{ t: 'orc', n: 10, gap: 0.7 }, { t: 'bat', n: 10, gap: 0.45, at: 3 }, { t: 'brute', n: 2, gap: 2.0, at: 6 }],
        [{ t: 'boss', n: 1, gap: 1 }, { t: 'grunt', n: 12, gap: 0.5, at: 3 }, { t: 'orc', n: 4, gap: 1.0, at: 5 }],
        [{ t: 'brute', n: 5, gap: 1.8 }, { t: 'runner', n: 18, gap: 0.32, at: 2 }],
        [{ t: 'orc', n: 14, gap: 0.65 }, { t: 'bat', n: 12, gap: 0.4, at: 2.5 }],
        [{ t: 'brute', n: 5, gap: 1.7 }, { t: 'boss', n: 1, gap: 1, at: 4 }],
        [{ t: 'orc', n: 14, gap: 0.6 }, { t: 'runner', n: 20, gap: 0.3, at: 2 }, { t: 'bat', n: 12, gap: 0.4, at: 5 }],
        [{ t: 'brute', n: 7, gap: 1.5 }, { t: 'orc', n: 12, gap: 0.65, at: 3 }],
        [{ t: 'boss', n: 2, gap: 8 }, { t: 'orc', n: 12, gap: 0.7, at: 2 }, { t: 'bat', n: 12, gap: 0.45, at: 6 }, { t: 'brute', n: 3, gap: 2.0, at: 10 }],
      ],
    },
  ];

  function levelById(id) {
    for (let i = 0; i < LEVELS.length; i++) {
      if (LEVELS[i].id === id) return LEVELS[i];
    }
    return LEVELS[0];
  }

  function levelIndex(id) {
    for (let i = 0; i < LEVELS.length; i++) {
      if (LEVELS[i].id === id) return i;
    }
    return 0;
  }

  function towerBuildCost(key, costMul) {
    const mul = costMul || 1;
    return Math.round(TOWERS[key].levels[0].cost * mul);
  }

  function towerInvested(key, level) {
    const levels = TOWERS[key].levels;
    let sum = 0;
    for (let i = 0; i <= level && i < levels.length; i++) sum += levels[i].cost;
    return sum;
  }

  function towerSellValue(key, level) {
    return Math.floor(towerInvested(key, level) * SELL_RATIO);
  }

  function towerUpgradeCost(key, level, costMul) {
    const levels = TOWERS[key].levels;
    const mul = costMul || 1;
    if (level + 1 >= levels.length) return 0;
    return Math.round(levels[level + 1].cost * mul);
  }

  function towerStatsText(key, level) {
    const lv = TOWERS[key].levels[level];
    if (!lv) return '';
    if (key === 'arrow') return '伤害 ' + lv.dmg + ' · 射程 ' + lv.range + ' · 攻速 ' + lv.rate.toFixed(2) + '/秒';
    if (key === 'cannon') return '伤害 ' + lv.dmg + ' · 爆炸 ' + lv.splash + ' · 射程 ' + lv.range;
    if (key === 'mage') return '伤害 ' + lv.dmg + ' · 射程 ' + lv.range + ' · 攻速 ' + lv.rate.toFixed(2) + '/秒';
    if (key === 'frost') return '伤害 ' + lv.dmg + ' · 减速 ' + Math.round(lv.slow * 100) + '% · 射程 ' + lv.range;
    return '';
  }

  return {
    ENEMIES,
    TOWERS,
    TOWER_ORDER,
    SKILLS,
    SKILL_ORDER,
    PREP_TIME,
    EARLY_BONUS_PER_SEC,
    SELL_RATIO,
    MAX_LEVEL,
    THEMES,
    LEVELS,
    levelById,
    levelIndex,
    towerBuildCost,
    towerInvested,
    towerSellValue,
    towerUpgradeCost,
    towerStatsText,
  };
});
