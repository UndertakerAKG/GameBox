package com.watersort.game.games.starwatch

import com.watersort.game.data.CollectionStorage
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

data class Vec2(val x: Float, val y: Float)

data class StarwatchTraitInfo(
    val id: String,
    val title: String,
    val desc: String,
    val tip: String
)

data class StarwatchEnemyDef(
    val key: String,
    val name: String,
    val hp: Float,
    val speed: Float,
    val armor: Float,
    val reward: Int,
    val leak: Int,
    val radius: Float,
    val colorArgb: Long,
    val trait: String? = null,
    val fly: Boolean = false,
    val boss: Boolean = false,
    val spriteAsset: String,
    val title: String,
    val bio: String,
    val counterTip: String
)

data class StarwatchTowerLevel(
    val cost: Int,
    val dmg: Float,
    val range: Float,
    val rate: Float,
    val hitsAir: Boolean,
    val splash: Float = 0f,
    val magic: Boolean = false,
    val multi: Int = 1,
    val chain: Int = 0,
    val slow: Float = 0f,
    val slowDur: Float = 0f
)

data class StarwatchTowerDef(
    val key: String,
    val name: String,
    val shortTag: String,
    val desc: String,
    val colorArgb: Long,
    val darkArgb: Long,
    val spriteAsset: String,
    val levels: List<StarwatchTowerLevel>
)

data class StarwatchSkillDef(
    val key: String,
    val name: String,
    val shortName: String,
    val cd: Float,
    val dmg: Float,
    val radius: Float,
    val dur: Float,
    val burnDps: Float,
    val colorArgb: Long,
    val desc: String
)

data class StarwatchRuleDef(
    val id: String,
    val name: String,
    val desc: String
)

data class StarwatchWaveGroup(
    val type: String,
    val count: Int,
    val gap: Float,
    val at: Float = 0f,
    val power: Float = 1f
)

data class StarwatchModeDef(
    val id: String,
    val name: String,
    val tag: String,
    val desc: String,
    val baseLevelIdx: Int,
    val gold: Int,
    val lives: Int
)

data class StarwatchSongDef(
    val key: String,
    val title: String,
    val assetPath: String
)

data class StarwatchLevelDef(
    val id: String,
    val number: Int,
    val chapter: Int,
    val name: String,
    val theme: String,
    val relic: Int,
    val rule: StarwatchRuleDef?,
    val mode: String = "",
    val training: Boolean = false,
    val desc: String,
    val difficultyText: String,
    val lives: Int,
    val gold: Int,
    val power: Float,
    val hpMul: Float,
    val hpGrowth: Float,
    val costMul: Float,
    val path: List<Vec2>,
    val plots: List<Vec2>,
    val landmarks: List<Vec2>,
    val waves: List<List<StarwatchWaveGroup>>
)

data class StarwatchProgress(
    val stars: Map<String, Int> = emptyMap(),
    val seenEnemies: Set<String> = emptySet(),
    val modeWins: Set<String> = emptySet(),
    val endlessBest: Int = 0,
    val tutorialComplete: Boolean = false
) {
    val totalStars: Int get() = stars.values.sum()
    val clearedLevels: Int get() = stars.values.count { it > 0 }
}

data class StarwatchMusicSettings(
    val enabled: Boolean = true,
    val volume: Float = 0.35f
)

object StarwatchCatalog {

    const val VIRTUAL_W = 960f
    const val VIRTUAL_H = 600f
    const val PREP_TIME = 12f
    const val EARLY_BONUS_PER_SEC = 3
    const val SELL_RATIO = 0.7f
    const val MAX_TOWER_LEVEL = 3

    const val PROGRESS_KEY = "astral_bastion_progress_v2"
    const val MUSIC_KEY = "astral_music_settings"

    val CHAPTERS = listOf(
        "翡翠森林", "日蚀沙海", "极光冰原", "赤焰火山", "幽魂墓园",
        "珊瑚浅海", "蒸汽工坊", "云上神殿", "红枫夜庭", "星河终境"
    )

    private val CHAPTER_THEMES = listOf(
        "grass", "desert", "snow", "lava", "grass",
        "desert", "lava", "snow", "grass", "lava"
    )

    private val RELIC_NAMES = listOf("古门", "花树", "方尖碑", "晶簇", "熔岩井", "浮空岛")

    private val LANDMARK_TABLE = listOf(
        intArrayOf(1, 0, 1, 3, 0, 1, 0, 5, 3, 1),
        intArrayOf(2, 0, 4, 2, 0, 3, 2, 4, 0, 5),
        intArrayOf(3, 0, 5, 3, 1, 3, 0, 2, 5, 3),
        intArrayOf(4, 2, 0, 4, 3, 4, 2, 0, 4, 5),
        intArrayOf(0, 1, 3, 0, 2, 1, 5, 3, 4, 0),
        intArrayOf(3, 5, 0, 2, 1, 3, 5, 0, 2, 5),
        intArrayOf(2, 4, 3, 0, 4, 2, 5, 3, 4, 2),
        intArrayOf(5, 0, 1, 2, 3, 5, 1, 0, 2, 5),
        intArrayOf(1, 0, 4, 1, 2, 0, 3, 1, 5, 0),
        intArrayOf(3, 2, 5, 0, 4, 3, 1, 2, 5, 5)
    )

    private val TIME_NAMES = listOf(
        "晨曦", "薄雾", "残月", "流光", "暮色",
        "幻影", "双星", "风暴", "破晓", "永恒"
    )

    val SONGS = listOf(
        StarwatchSongDef("grass", "翡翠晨光", "games/starwatch/assets/bgm-grass.mp3"),
        StarwatchSongDef("desert", "沙海旧梦", "games/starwatch/assets/bgm-desert.mp3"),
        StarwatchSongDef("snow", "霜原回响", "games/starwatch/assets/bgm-snow.mp3"),
        StarwatchSongDef("lava", "赤焰行军", "games/starwatch/assets/bgm-lava.mp3"),
        StarwatchSongDef("mist", "幽庭钟摆", "games/starwatch/assets/bgm-mist.mp3"),
        StarwatchSongDef("coral", "珊瑚轻舟", "games/starwatch/assets/bgm-coral.mp3"),
        StarwatchSongDef("gear", "发条巡夜", "games/starwatch/assets/bgm-gear.mp3"),
        StarwatchSongDef("sky", "云上圣堂", "games/starwatch/assets/bgm-sky.mp3"),
        StarwatchSongDef("maple", "枫下对决", "games/starwatch/assets/bgm-maple.mp3"),
        StarwatchSongDef("stars", "星河引力", "games/starwatch/assets/bgm-stars.mp3"),
        StarwatchSongDef("siege", "破城战鼓", "games/starwatch/assets/bgm-siege.mp3"),
        StarwatchSongDef("eclipse", "永夜龙吟", "games/starwatch/assets/bgm-eclipse.mp3")
    )

    val CHAPTER_PLAYLISTS = listOf(
        listOf(0, 5, 8, 7),
        listOf(1, 6, 8, 3),
        listOf(2, 7, 4, 9),
        listOf(3, 6, 1, 9),
        listOf(4, 8, 2, 6),
        listOf(5, 0, 7, 1),
        listOf(6, 1, 4, 3),
        listOf(7, 2, 9, 0),
        listOf(8, 4, 0, 1),
        listOf(9, 7, 3, 2)
    )

    val RULES = listOf(
        StarwatchRuleDef("standard", "标准守卫", "常规防守，灵活布置防线。"),
        StarwatchRuleDef("swift", "疾风来袭", "敌人移动速度提高 20%。"),
        StarwatchRuleDef("bounty", "赏金契约", "击败敌人获得额外 30% 星币。"),
        StarwatchRuleDef("tide", "魔力潮汐", "两个魔法技能冷却缩短 30%。"),
        StarwatchRuleDef("armor", "钢铁军团", "敌人额外获得 15% 护甲，法术可以破甲。"),
        StarwatchRuleDef("scarcity", "物资紧缺", "初始星币减少 15%，波次奖励增加 30%。"),
        StarwatchRuleDef("reinforced", "精英军团", "巨怪和首领生命提高 35%。"),
        StarwatchRuleDef("no_cannon", "精灵盟约", "本关无法建造炮塔，但初始星币额外增加。"),
        StarwatchRuleDef("fast_prep", "紧急备战", "波次间准备时间缩短为 6 秒。"),
        StarwatchRuleDef("blessed", "结界赐福", "结界额外获得 5 点生命，守住防线。")
    )

    val MODES = listOf(
        StarwatchModeDef("endless", "无尽守望", "生存模式", "敌人会持续增强，每 5 波出现首领；挑战最高守住波次。", 0, 260, 20),
        StarwatchModeDef("arcane", "秘法试炼", "限定阵容", "只能建造秘法塔与寒霜塔，技能冷却缩短；守住 10 波。", 0, 320, 20),
        StarwatchModeDef("rush", "疾风突袭", "速度挑战", "敌人移动速度提高 35%，初始星币增加；守住 12 波。", 1, 330, 20)
    )

    val TRAITS: Map<String, StarwatchTraitInfo> = listOf(
        StarwatchTraitInfo("heal", "愈合之歌", "每 4 秒为附近同伴恢复 8% 生命。", "用陨星一并击中治疗者和身边的同伴。"),
        StarwatchTraitInfo("bark", "硬化", "生命过半时，受到的物理伤害减半。", "让秘法之塔先削去一半生命，再交给箭塔。"),
        StarwatchTraitInfo("sprint", "疾冲", "每 4 秒向前冲刺 1 秒。", "用寒霜禁锢拦下冲刺，在出口补一座箭塔。"),
        StarwatchTraitInfo("shield", "晶盾", "出场时携带相当于 30% 生命的护盾。", "提前破盾，让后段的塔直接攻击本体。"),
        StarwatchTraitInfo("fury", "狂暴", "生命低于一半后移速提高 55%。", "把寒霜之塔放在中后段，拦截受伤的敌人。"),
        StarwatchTraitInfo("ward", "法术屏障", "受到的魔法伤害降低 45%。", "用翡翠箭塔集火，地面敌人还可用炮塔。"),
        StarwatchTraitInfo("revive", "不灭", "首次倒下时以 30% 生命复生一次。", "在路线后半段预留火力，收割复生者。"),
        StarwatchTraitInfo("haste", "风鼓", "每 4 秒让周围同伴加速 25%，持续 2 秒。", "等队伍聚拢后，用寒霜禁锢抵消加速。"),
        StarwatchTraitInfo("frost", "冰脉", "冻结和减速效果的持续时间缩短 70%。", "减少对控制的依赖，多升级输出塔。"),
        StarwatchTraitInfo("regen", "再生", "每秒恢复最大生命的 1.6%。", "让两座塔的射程重叠，集中爆发。"),
        StarwatchTraitInfo("phase", "虚化", "每 5 秒虚化 1 秒，所受伤害降低 70%。", "等虚化的光环消散，再投下陨星。"),
        StarwatchTraitInfo("blink", "折跃", "每 5 秒向前瞬移一小段路。", "将防线延伸到转弯之后，别让它跳过所有火力。"),
        StarwatchTraitInfo("split", "分裂", "死亡时分裂成两只小型分身，各有 20% 生命。", "保留范围技能，一次覆盖两只分身。"),
        StarwatchTraitInfo("siphon", "迟滞", "每 5 秒让最近的一座塔额外冷却 0.65 秒。", "用两座或更多塔交叉覆盖道路。"),
        StarwatchTraitInfo("vault", "贪财", "携带双倍赏金，越接近出口跑得越快。", "在前半段击杀，尽早把赏金投入升级。"),
        StarwatchTraitInfo("guard", "守护结界", "每 4 秒给附近同伴套上 12% 生命的薄盾。", "塔群集中破盾，避免让它反复施法。")
    ).associateBy { it.id }

    val TOWERS: Map<String, StarwatchTowerDef> = linkedMapOf(
        "arrow" to StarwatchTowerDef(
            key = "arrow",
            name = "翡翠箭塔",
            shortTag = "迅捷 · 对空",
            desc = "射速快，单体输出稳定，可以攻击飞行单位。升到三级可同时射出两支箭。",
            colorArgb = 0xFF9CCC65,
            darkArgb = 0xFF33691E,
            spriteAsset = "games/starwatch/assets/tower-arrow.png",
            levels = listOf(
                StarwatchTowerLevel(cost = 70, dmg = 15f, range = 118f, rate = 1.15f, hitsAir = true),
                StarwatchTowerLevel(cost = 75, dmg = 25f, range = 130f, rate = 1.30f, hitsAir = true),
                StarwatchTowerLevel(cost = 140, dmg = 40f, range = 144f, rate = 1.50f, hitsAir = true, multi = 2)
            )
        ),
        "cannon" to StarwatchTowerDef(
            key = "cannon",
            name = "烈焰炮塔",
            shortTag = "爆破 · 对地",
            desc = "炮弹落地爆炸，对一片区域造成物理伤害，但对飞行单位无效。",
            colorArgb = 0xFFFFB74D,
            darkArgb = 0xFF8F4A00,
            spriteAsset = "games/starwatch/assets/tower-cannon.png",
            levels = listOf(
                StarwatchTowerLevel(cost = 110, dmg = 36f, range = 112f, rate = 0.62f, hitsAir = false, splash = 52f),
                StarwatchTowerLevel(cost = 110, dmg = 60f, range = 120f, rate = 0.68f, hitsAir = false, splash = 60f),
                StarwatchTowerLevel(cost = 195, dmg = 96f, range = 132f, rate = 0.75f, hitsAir = false, splash = 70f)
            )
        ),
        "mage" to StarwatchTowerDef(
            key = "mage",
            name = "秘法之塔",
            shortTag = "魔法 · 破甲",
            desc = "魔法弹无视护甲，天克重甲单位；升到三级后释放连锁闪电。",
            colorArgb = 0xFFB39DDB,
            darkArgb = 0xFF4527A0,
            spriteAsset = "games/starwatch/assets/tower-mage.png",
            levels = listOf(
                StarwatchTowerLevel(cost = 130, dmg = 28f, range = 115f, rate = 0.82f, hitsAir = true, magic = true),
                StarwatchTowerLevel(cost = 125, dmg = 46f, range = 125f, rate = 0.92f, hitsAir = true, magic = true),
                StarwatchTowerLevel(cost = 205, dmg = 74f, range = 138f, rate = 1.02f, hitsAir = true, magic = true, chain = 2)
            )
        ),
        "frost" to StarwatchTowerDef(
            key = "frost",
            name = "寒霜之塔",
            shortTag = "冰霜 · 减速",
            desc = "释放冰霜脉冲，对范围内所有敌人造成伤害并减速。",
            colorArgb = 0xFF4FC3F7,
            darkArgb = 0xFF01579B,
            spriteAsset = "games/starwatch/assets/tower-frost.png",
            levels = listOf(
                StarwatchTowerLevel(cost = 90, dmg = 9f, range = 96f, rate = 0.90f, hitsAir = true, slow = 0.35f, slowDur = 1.3f),
                StarwatchTowerLevel(cost = 100, dmg = 14f, range = 104f, rate = 1.00f, hitsAir = true, slow = 0.45f, slowDur = 1.6f),
                StarwatchTowerLevel(cost = 160, dmg = 21f, range = 116f, rate = 1.10f, hitsAir = true, slow = 0.55f, slowDur = 2.0f)
            )
        )
    )

    val TOWER_ORDER = listOf("arrow", "cannon", "mage", "frost")

    val SKILLS: Map<String, StarwatchSkillDef> = linkedMapOf(
        "meteor" to StarwatchSkillDef(
            key = "meteor",
            name = "陨星坠落",
            shortName = "陨星",
            cd = 24f,
            dmg = 170f,
            radius = 74f,
            dur = 2.0f,
            burnDps = 12f,
            colorArgb = 0xFFFF8A3D,
            desc = "砸向指定区域，造成范围魔法伤害并点燃敌人"
        ),
        "freeze" to StarwatchSkillDef(
            key = "freeze",
            name = "寒霜禁锢",
            shortName = "寒霜",
            cd = 28f,
            dmg = 18f,
            radius = 96f,
            dur = 2.6f,
            burnDps = 0f,
            colorArgb = 0xFF5AD1FF,
            desc = "冻结范围内的敌人，使其暂时无法移动"
        )
    )

    private data class LegionSeed(
        val name: String,
        val hp: Float,
        val speed: Float,
        val armorPct: Int,
        val trait: String,
        val fly: Boolean = false,
        val boss: Boolean = false
    )

    private val LEGION_SEEDS = listOf(
        LegionSeed("赤伞巫师", 64f, 54f, 0, "heal"),
        LegionSeed("荆棘树卫", 136f, 40f, 12, "bark"),
        LegionSeed("金翅蜂后", 82f, 79f, 0, "sprint", fly = true),
        LegionSeed("晶背蜗牛", 142f, 36f, 20, "shield"),
        LegionSeed("烈尾沙蝎", 100f, 63f, 18, "fury"),
        LegionSeed("碧鳞王蛇", 88f, 81f, 5, "ward"),
        LegionSeed("沙墓法老", 126f, 45f, 18, "revive"),
        LegionSeed("黄金沙灵", 125f, 53f, 5, "haste", fly = true),
        LegionSeed("雪山巨猿", 185f, 43f, 15, "frost"),
        LegionSeed("紫晶冰蛾", 76f, 89f, 0, "phase", fly = true),
        LegionSeed("霜牙海象", 212f, 39f, 32, "shield"),
        LegionSeed("极光灵鹿", 106f, 71f, 4, "heal"),
        LegionSeed("熔火蜥蜴", 110f, 74f, 9, "regen"),
        LegionSeed("不死火凰", 92f, 76f, 0, "revive", fly = true),
        LegionSeed("黑曜岩魔", 230f, 36f, 42, "bark"),
        LegionSeed("狱焰魔颅", 91f, 78f, 8, "blink", fly = true),
        LegionSeed("幽冥新娘", 102f, 60f, 0, "phase", fly = true),
        LegionSeed("深渊魔眼", 124f, 53f, 5, "siphon", fly = true),
        LegionSeed("贪欲宝箱", 139f, 58f, 26, "vault"),
        LegionSeed("收魂使者", 172f, 54f, 18, "haste"),
        LegionSeed("红礁巨蟹", 170f, 47f, 40, "fury"),
        LegionSeed("雷光水母", 85f, 76f, 0, "split", fly = true),
        LegionSeed("怒潮鲨卫", 132f, 69f, 20, "sprint"),
        LegionSeed("碧海玄龟", 242f, 33f, 38, "guard"),
        LegionSeed("发条蜘蛛", 102f, 79f, 19, "split"),
        LegionSeed("巡空旋翼", 82f, 94f, 8, "sprint", fly = true),
        LegionSeed("蒸汽铁卫", 195f, 46f, 35, "siphon"),
        LegionSeed("黄铜狮王", 196f, 52f, 18, "ward"),
        LegionSeed("雷暴渡鸦", 89f, 87f, 0, "blink", fly = true),
        LegionSeed("云海白羊", 144f, 53f, 12, "shield"),
        LegionSeed("闪电精魂", 94f, 91f, 5, "haste"),
        LegionSeed("风羽猎手", 105f, 78f, 8, "ward", fly = true),
        LegionSeed("赤影刺客", 94f, 92f, 10, "blink"),
        LegionSeed("夜行幽豹", 107f, 85f, 6, "phase"),
        LegionSeed("鸦面医师", 141f, 50f, 10, "heal"),
        LegionSeed("暮夜魔君", 310f, 48f, 20, "revive", fly = true, boss = true),
        LegionSeed("裂星晶核", 158f, 61f, 18, "split", fly = true),
        LegionSeed("日耀祭司", 168f, 55f, 10, "guard"),
        LegionSeed("银月女巫", 126f, 70f, 8, "siphon"),
        LegionSeed("蚀界黑洞", 187f, 51f, 15, "phase", fly = true),
        LegionSeed("三首毒龙", 370f, 42f, 25, "regen", fly = false, boss = true),
        LegionSeed("永夜星龙", 860f, 39f, 22, "fury", fly = true, boss = true)
    )

    val ENEMIES: Map<String, StarwatchEnemyDef> by lazy {
        val map = linkedMapOf<String, StarwatchEnemyDef>()
        map["slime"] = StarwatchEnemyDef(
            key = "slime", name = "翡翠史莱姆", hp = 46f, speed = 48f, armor = 0f,
            reward = 7, leak = 1, radius = 10f, colorArgb = 0xFF55B971,
            spriteAsset = "games/starwatch/assets/enemy-slime.png",
            title = "草叶间的微光", bio = "移动缓慢，常常挤作一团。",
            counterTip = "在弯道内侧建翡翠箭塔，等它们聚在一起再施放陨星坠落。"
        )
        map["grunt"] = StarwatchEnemyDef(
            key = "grunt", name = "哥布林", hp = 54f, speed = 56f, armor = 0f,
            reward = 8, leak = 1, radius = 11f, colorArgb = 0xFF7CC45A,
            spriteAsset = "games/starwatch/assets/enemy-goblin.png",
            title = "林间掠夺者", bio = "没有护甲，擅长成群冲击防线。",
            counterTip = "用烈焰炮塔轰击密集的队伍，在后方留一座翡翠箭塔拦截漏网之敌。"
        )
        map["runner"] = StarwatchEnemyDef(
            key = "runner", name = "狼骑", hp = 42f, speed = 112f, armor = 0f,
            reward = 9, leak = 1, radius = 10f, colorArgb = 0xFFB3A18C,
            spriteAsset = "games/starwatch/assets/enemy-runner.png",
            title = "疾驰的猎手", bio = "狼骑冲刺极快，几息间就能穿过箭塔的射程。",
            counterTip = "把寒霜之塔和翡翠箭塔放在同一处弯道，让骑手在箭雨里多停几秒。"
        )
        map["skeleton"] = StarwatchEnemyDef(
            key = "skeleton", name = "遗迹骷髅兵", hp = 95f, speed = 65f, armor = 0.18f,
            reward = 12, leak = 1, radius = 11f, colorArgb = 0xFFDDD7BB,
            spriteAsset = "games/starwatch/assets/enemy-skeleton.png",
            title = "遗迹哨兵", bio = "残破的甲片还能挡下一部分物理伤害。",
            counterTip = "用秘法之塔穿透护甲。升至三级后，连锁闪电还能击中后排。"
        )
        map["orc"] = StarwatchEnemyDef(
            key = "orc", name = "重甲兽人", hp = 165f, speed = 45f, armor = 0.45f,
            reward = 17, leak = 2, radius = 14f, colorArgb = 0xFF5F9D6A,
            spriteAsset = "games/starwatch/assets/enemy-orc.png",
            title = "铁壁先锋", bio = "厚重的铠甲能抵消近半物理伤害。",
            counterTip = "优先升级秘法之塔，搭配寒霜之塔拖住兽人，让魔法弹多命中几次。"
        )
        map["bat"] = StarwatchEnemyDef(
            key = "bat", name = "石像鬼", hp = 62f, speed = 92f, armor = 0f,
            reward = 12, leak = 1, radius = 10f, colorArgb = 0xFF9B82D6, fly = true,
            spriteAsset = "games/starwatch/assets/enemy-gargoyle.png",
            title = "暗翼斥候", bio = "在空中快速飞行，烈焰炮塔无法命中。",
            counterTip = "在相邻弯道部署能对空的翡翠箭塔和秘法之塔，寒霜之塔也能减速它。"
        )
        map["brute"] = StarwatchEnemyDef(
            key = "brute", name = "巨怪", hp = 430f, speed = 37f, armor = 0.25f,
            reward = 40, leak = 3, radius = 18f, colorArgb = 0xFFCF8A52,
            spriteAsset = "games/starwatch/assets/enemy-brute.png",
            title = "山岭巨兽", bio = "脚步迟缓，生命值很高，一次突破就会重创结界。",
            counterTip = "在多座塔的射程交汇处施放寒霜禁锢，让秘法之塔持续输出。"
        )
        map["boss"] = StarwatchEnemyDef(
            key = "boss", name = "战争领主", hp = 1650f, speed = 30f, armor = 0.35f,
            reward = 160, leak = 8, radius = 24f, colorArgb = 0xFFD2504A, boss = true,
            spriteAsset = "games/starwatch/assets/enemy-demon.png",
            title = "军团首领", bio = "拥有极高的生命和厚实的护甲，突破时会撕裂结界。",
            counterTip = "先升级秘法之塔。用陨星清理随从，把领主冻在火力交汇处。"
        )
        val paletteCycle = longArrayOf(0xFFF8AD68, 0xFFB1EE86, 0xFF87CCFA, 0xFFE6B2FF)
        LEGION_SEEDS.forEachIndexed { i, seed ->
            val key = "m$i"
            val tr = TRAITS[seed.trait]!!
            val baseReward = if (seed.boss) 36 else (5f + seed.hp / 24f).roundToInt()
            val reward = baseReward * if (seed.trait == "vault") 2 else 1
            map[key] = StarwatchEnemyDef(
                key = key,
                name = seed.name,
                hp = seed.hp,
                speed = seed.speed,
                armor = seed.armorPct / 100f,
                reward = reward,
                leak = if (seed.boss) 8 else if (seed.hp >= 150f) 2 else 1,
                radius = if (seed.boss) 21f else 12f,
                colorArgb = paletteCycle[i % 4],
                trait = seed.trait,
                fly = seed.fly,
                boss = seed.boss,
                spriteAsset = "games/starwatch/assets/enemy-$key.webp",
                title = tr.title,
                bio = tr.desc,
                counterTip = tr.tip
            )
        }
        map
    }

    /** Exact 50-monster unlock & bestiary order (5 per chapter across 10 chapters). */
    val ROSTER_ORDER: List<String> by lazy {
        val list = MutableList(LEGION_SEEDS.size) { "m$it" }
        val inserts = listOf(
            0 to "slime", 1 to "grunt", 10 to "runner", 15 to "orc",
            20 to "skeleton", 25 to "brute", 30 to "bat", 35 to "boss"
        )
        for ((at, key) in inserts) {
            list.add(at, key)
        }
        list
    }

    private val CLASSIC_MODE_WAVES: List<List<List<StarwatchWaveGroup>>> = listOf(
        // Base 0 (10 waves for Arcane Trial)
        listOf(
            listOf(StarwatchWaveGroup("grunt", 6, 0.85f)),
            listOf(StarwatchWaveGroup("grunt", 8, 0.75f)),
            listOf(StarwatchWaveGroup("runner", 6, 0.50f), StarwatchWaveGroup("grunt", 6, 0.80f, 2f)),
            listOf(StarwatchWaveGroup("grunt", 8, 0.70f), StarwatchWaveGroup("runner", 8, 0.45f, 4f)),
            listOf(StarwatchWaveGroup("orc", 4, 1.20f), StarwatchWaveGroup("grunt", 8, 0.60f, 3f)),
            listOf(StarwatchWaveGroup("bat", 8, 0.70f), StarwatchWaveGroup("runner", 8, 0.45f, 2f)),
            listOf(StarwatchWaveGroup("orc", 6, 1.00f), StarwatchWaveGroup("bat", 8, 0.60f, 3f)),
            listOf(StarwatchWaveGroup("brute", 2, 2.40f), StarwatchWaveGroup("runner", 10, 0.45f, 1f)),
            listOf(StarwatchWaveGroup("orc", 8, 0.90f), StarwatchWaveGroup("bat", 8, 0.55f, 4f), StarwatchWaveGroup("brute", 2, 2.20f, 8f)),
            listOf(StarwatchWaveGroup("boss", 1, 1.00f), StarwatchWaveGroup("orc", 6, 1.00f, 3f), StarwatchWaveGroup("runner", 10, 0.45f, 7f))
        ),
        // Base 1 (12 waves for Swift Rush)
        listOf(
            listOf(StarwatchWaveGroup("grunt", 8, 0.75f)),
            listOf(StarwatchWaveGroup("runner", 8, 0.50f), StarwatchWaveGroup("grunt", 6, 0.70f, 2f)),
            listOf(StarwatchWaveGroup("orc", 5, 1.10f), StarwatchWaveGroup("grunt", 8, 0.60f, 2.5f)),
            listOf(StarwatchWaveGroup("bat", 10, 0.60f)),
            listOf(StarwatchWaveGroup("runner", 14, 0.40f), StarwatchWaveGroup("orc", 4, 1.20f, 3f)),
            listOf(StarwatchWaveGroup("orc", 8, 0.90f), StarwatchWaveGroup("bat", 8, 0.55f, 3.5f)),
            listOf(StarwatchWaveGroup("brute", 3, 2.20f), StarwatchWaveGroup("grunt", 10, 0.55f, 1.5f)),
            listOf(StarwatchWaveGroup("bat", 12, 0.50f), StarwatchWaveGroup("runner", 12, 0.40f, 2.5f)),
            listOf(StarwatchWaveGroup("orc", 10, 0.80f), StarwatchWaveGroup("brute", 3, 2.40f, 4f)),
            listOf(StarwatchWaveGroup("brute", 4, 2.00f), StarwatchWaveGroup("bat", 10, 0.50f, 2f)),
            listOf(StarwatchWaveGroup("orc", 12, 0.70f), StarwatchWaveGroup("runner", 16, 0.38f, 3f)),
            listOf(StarwatchWaveGroup("boss", 1, 1.00f), StarwatchWaveGroup("orc", 8, 0.90f, 4f), StarwatchWaveGroup("bat", 8, 0.50f, 8f))
        )
    )

    private val EXTRA_GOLD_LEVELS = mapOf(
        16 to 70, 57 to 160, 69 to 270, 71 to 80, 91 to 120, 93 to 180, 98 to 110
    )
    private val SOFTENED_LEVELS = setOf(57, 69, 71, 75, 79, 82, 91, 93, 98)

    val CAMPAIGN_LEVELS: List<StarwatchLevelDef> by lazy {
        StarwatchAtlas.maps.mapIndexed { i, layout ->
            val n = i + 1
            val chapter = i / 10
            val slot = i % 10
            val rule = RULES[if (i < 2) 0 else 1 + (i - 2) % 9]
            val power = 1f + 0.018f * i
            val relicIdx = LANDMARK_TABLE[chapter][slot]
            val name = "${CHAPTERS[chapter]} · ${TIME_NAMES[slot]}${RELIC_NAMES[relicIdx]}"
            val baseGold = (EXTRA_GOLD_LEVELS[n] ?: 0) +
                (if (n in SOFTENED_LEVELS) 355 else 285) +
                floor(i * 1.8).toInt() +
                (if (rule.id == "no_cannon") 50 else 0)
            val diffText = when {
                n <= 10 -> "入门"
                n <= 30 -> "进阶"
                n <= 60 -> "精英"
                n <= 90 -> "史诗"
                else -> "传奇"
            }
            StarwatchLevelDef(
                id = "lv$n",
                number = n,
                chapter = chapter,
                name = name,
                theme = CHAPTER_THEMES[chapter],
                relic = relicIdx,
                rule = rule,
                desc = "${rule.name} · ${rule.desc}",
                difficultyText = diffText,
                lives = 15 + if (rule.id == "blessed") 5 else 0,
                gold = baseGold,
                power = power,
                hpMul = power * (1.02f + 0.001f * i),
                hpGrowth = 0.1f + i * 0.0002f,
                costMul = 1f,
                path = naturalPath(pairsToNormalized(layout.nodes)),
                plots = pairsToNormalized(layout.plots),
                landmarks = pairsToPixelVecs(layout.land),
                waves = storyWaves(n)
            )
        }
    }

    fun makeModeLevel(modeId: String): StarwatchLevelDef {
        val m = MODES.find { it.id == modeId } ?: MODES[0]
        val base = CAMPAIGN_LEVELS[m.baseLevelIdx]
        val waves = if (modeId == "endless") {
            List(12) { generatedWave(it + 1) }
        } else {
            CLASSIC_MODE_WAVES[m.baseLevelIdx]
        }
        return base.copy(
            id = "mode-$modeId",
            number = 0,
            name = m.name,
            rule = null,
            mode = modeId,
            training = false,
            desc = m.desc,
            gold = m.gold,
            lives = m.lives,
            power = 1f,
            hpMul = when (modeId) {
                "arcane" -> 0.92f
                "rush" -> 1.05f
                else -> 1f
            },
            hpGrowth = if (modeId == "endless") 0.11f else base.hpGrowth,
            costMul = 1f,
            waves = waves
        )
    }

    fun makeTutorialLevel(): StarwatchLevelDef {
        val base = CAMPAIGN_LEVELS[0]
        return base.copy(
            id = "tutorial",
            number = 0,
            name = "守望者训练营",
            rule = null,
            mode = "",
            training = true,
            desc = "跟随指引，学习守护星界的基础操作。",
            gold = 500,
            lives = 100,
            waves = listOf(listOf(StarwatchWaveGroup("slime", 4, 0.67f)))
        )
    }

    fun generatedWave(n: Int): List<StarwatchWaveGroup> {
        val wave = mutableListOf(
            StarwatchWaveGroup(
                type = when {
                    n < 5 -> "grunt"
                    n % 3 == 0 -> "orc"
                    else -> "runner"
                },
                count = min(32, 6 + floor(n * 0.8).toInt()),
                gap = max(0.3f, 0.72f - n * 0.008f)
            )
        )
        if (n >= 3) {
            wave.add(
                StarwatchWaveGroup(
                    type = if (n % 2 == 1) "bat" else "grunt",
                    count = min(24, 3 + floor(n * 0.5).toInt()),
                    gap = 0.55f,
                    at = 3f
                )
            )
        }
        if (n >= 6) {
            wave.add(StarwatchWaveGroup("orc", min(20, 2 + n / 3), 0.85f, 5f))
        }
        if (n >= 10) {
            wave.add(StarwatchWaveGroup("brute", min(8, 1 + n / 10), 2.0f, 7f))
        }
        if (n % 5 == 0) {
            wave.add(StarwatchWaveGroup("boss", min(4, 1 + n / 25), 7.0f, 10f))
        }
        return wave
    }

    private fun storyWaves(n: Int): List<List<StarwatchWaveGroup>> {
        val latest = ((n - 1) / 2).coerceIn(0, ROSTER_ORDER.lastIndex)
        val newest = ROSTER_ORDER[latest]
        val count = 7 + (n - 1) / 25
        val pool = ROSTER_ORDER.subList(0, latest + 1).filter { k ->
            val def = ENEMIES[k]
            def != null && !def.boss && k != "brute"
        }
        val waves = mutableListOf<List<StarwatchWaveGroup>>()
        for (w in 0 until count) {
            val groups = mutableListOf<StarwatchWaveGroup>()
            val last = w == count - 1
            val key = if (w < 2 && n > 18) {
                listOf("slime", "grunt", "m0")[(w + n) % 3]
            } else {
                pool[(n * 3 + w * 7) % pool.size]
            }
            val alt = pool[max(0, pool.size - 1 - (n + w) % min(6, pool.size))]
            val amount = (if (n in 5..34) 8 else 6) + n / 40 + w
            val gap = 0.94f - min(0.32f, n * 0.0015f + w * 0.022f)

            if (w == 1 || last || w == 4) {
                val newestDef = ENEMIES[newest]!!
                val heavy = newestDef.boss || newest == "brute"
                val elite = last && n % 10 == 0
                if (!heavy || last || (w == 4 && newest != "boss")) {
                    groups.add(
                        StarwatchWaveGroup(
                            type = newest,
                            count = if (heavy || elite) 1 else 2 + w / 2,
                            gap = 1.2f,
                            at = 1.7f,
                            power = if (elite && !heavy) 4f else 1f
                        )
                    )
                }
            }
            groups.add(
                StarwatchWaveGroup(
                    type = key,
                    count = max(4, (amount * if (w % 3 == 2) 0.65f else 1f).roundToInt()),
                    gap = gap,
                    at = 0f
                )
            )
            if (w >= 2) {
                groups.add(
                    StarwatchWaveGroup(
                        type = alt,
                        count = 2 + floor(w * 0.4).toInt(),
                        gap = if (w % 3 == 2) 0.36f else 0.74f,
                        at = if (w % 3 == 1) 4f else 2f
                    )
                )
            }
            if (n >= 25 && w >= 6) {
                groups.add(StarwatchWaveGroup(pool[(w + n) % pool.size], 2 + n / 32, 0.56f, 6f))
            }
            if (n >= 51 && w == count - 2) {
                groups.add(StarwatchWaveGroup("brute", 1 + n / 80, 2f, 2f))
            }
            if (n >= 71 && n % 10 == 0 && n < 100 && last) {
                groups.add(StarwatchWaveGroup("boss", 1, 1f, 8f))
            }
            if (n in SOFTENED_LEVELS && w >= 2) {
                for (gi in groups.indices) {
                    val g = groups[gi]
                    groups[gi] = g.copy(gap = g.gap * 1.17f, count = if (g.count > 5) g.count - 2 else g.count)
                }
            }
            if (n == 69) {
                for (gi in groups.indices) {
                    val g = groups[gi]
                    groups[gi] = g.copy(
                        at = if (gi > 0) g.at + 4f else g.at,
                        gap = g.gap * 1.22f
                    )
                }
                if (w == 3 && groups.isNotEmpty()) {
                    groups[0] = groups[0].copy(type = "m24")
                }
                if (last) {
                    for (gi in groups.indices) {
                        groups[gi] = groups[gi].copy(at = groups[gi].at * 1.45f)
                    }
                }
            }
            if (n in 3..10 && last) {
                groups.add(StarwatchWaveGroup(newest, 1, 1f, 4f, 7f))
            }
            if (n >= 20 && w == 0 && n % 2 == 0) {
                groups.add(StarwatchWaveGroup(pool.last(), 1, 1f, 4.6f))
            }
            waves.add(groups)
        }
        return waves
    }

    private fun pairsToNormalized(flat: IntArray): List<Vec2> {
        val out = ArrayList<Vec2>(flat.size / 2)
        var i = 0
        while (i + 1 < flat.size) {
            out.add(Vec2(flat[i] / VIRTUAL_W, flat[i + 1] / VIRTUAL_H))
            i += 2
        }
        return out
    }

    private fun pairsToPixelVecs(flat: IntArray): List<Vec2> {
        val out = ArrayList<Vec2>(flat.size / 2)
        var i = 0
        while (i + 1 < flat.size) {
            out.add(Vec2(flat[i].toFloat(), flat[i + 1].toFloat()))
            i += 2
        }
        return out
    }

    private fun naturalPath(path: List<Vec2>): List<Vec2> {
        val pts = path.map { Vec2(it.x * VIRTUAL_W, it.y * VIRTUAL_H) }
        val out = mutableListOf(pts[0])

        fun dist(a: Vec2, b: Vec2) = hypot((a.x - b.x).toDouble(), (a.y - b.y).toDouble()).toFloat()
        fun along(a: Vec2, b: Vec2, d: Float): Vec2 {
            val len = max(0.001f, dist(a, b))
            val t = d / len
            return Vec2(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)
        }
        fun segment(a: Vec2, b: Vec2, seed: Int) {
            val len = dist(a, b)
            if (len < 0.001f) return
            val count = max(1, ceil(len / 14f).toInt())
            val nx = -(b.y - a.y) / len
            val ny = (b.x - a.x) / len
            for (j in 1..count) {
                val t = j.toFloat() / count
                val wiggle = (sin(PI * t) * sin(t * PI * 2.0 + seed * 1.37) * min(11f, len * 0.045f)).toFloat()
                out.add(Vec2(a.x + (b.x - a.x) * t + nx * wiggle, a.y + (b.y - a.y) * t + ny * wiggle))
            }
        }

        var prev = pts[0]
        for (i in 1 until pts.size - 1) {
            val a = pts[i - 1]
            val b = pts[i]
            val c = pts[i + 1]
            val cut = min(104f, min(dist(a, b) * 0.43f, dist(b, c) * 0.43f))
            val entry = along(b, a, cut)
            val exit = along(b, c, cut)
            segment(prev, entry, i)
            for (j in 1..10) {
                val t = j / 10f
                val u = 1f - t
                out.add(
                    Vec2(
                        u * u * entry.x + 2f * u * t * b.x + t * t * exit.x,
                        u * u * entry.y + 2f * u * t * b.y + t * t * exit.y
                    )
                )
            }
            prev = exit
        }
        segment(prev, pts.last(), pts.size)
        return out.map { Vec2(it.x / VIRTUAL_W, it.y / VIRTUAL_H) }
    }

    fun towerBuildCost(key: String, costMul: Float = 1f): Int {
        val def = TOWERS[key] ?: return 999
        return (def.levels[0].cost * costMul).roundToInt()
    }

    fun terrainAssetFor(level: StarwatchLevelDef): String = when {
        level.chapter >= 4 -> "games/starwatch/assets/land${level.chapter}.webp"
        level.theme == "grass" -> "games/starwatch/assets/enchanted-forest.jpg"
        else -> "games/starwatch/assets/${level.theme}.jpg"
    }

    fun relicAssetFor(relicIdx: Int): String = "games/starwatch/assets/relic$relicIdx.webp"

    fun mapThumbAssetFor(levelId: String): String = "games/starwatch/assets/maps/$levelId.webp"

    fun playlistFor(level: StarwatchLevelDef): List<Int> {
        val base = when (level.mode) {
            "arcane" -> listOf(7, 9, 4, 2)
            "rush" -> listOf(6, 8, 1, 3)
            "endless" -> listOf(9, 3, 6, 0, 2, 8, 5, 4, 7, 1)
            else -> CHAPTER_PLAYLISTS[level.chapter.coerceIn(0, 9)]
        }
        if (level.number > 0 && !level.training && base.size >= 2) {
            val slot = (level.number - 1) % 10
            val side = base.drop(1)
            val offset = (slot / 2) % side.size
            val queue = mutableListOf(base[0])
            queue.addAll(side.drop(offset))
            queue.addAll(side.take(offset))
            if (slot % 2 == 1) {
                val tmp = queue[0]
                queue[0] = queue[1]
                queue[1] = tmp
            }
            return queue
        }
        return base
    }
}

/**
 * Pure Kotlin JSON persistence adapter reading/writing the exact same keys as the original
 * GameBoxBridge (`sw_kv_astral_bastion_progress_v2` & `sw_kv_astral_music_settings`) so 100%
 * of player stars, cleared levels, monster bestiary discoveries, and endless records migrate
 * seamlessly with zero data loss!
 */
object StarwatchPersistence {

    private val KEY_INT_REGEX = Regex("\"([A-Za-z0-9_-]+)\"\\s*:\\s*(\\d+)")
    private val KEY_BOOL_REGEX = Regex("\"([A-Za-z0-9_-]+)\"\\s*:\\s*(true|false)")

    fun loadProgress(storage: CollectionStorage): StarwatchProgress {
        val raw = storage.getString("sw_kv_${StarwatchCatalog.PROGRESS_KEY}", "")
        if (raw.isBlank()) return StarwatchProgress()
        val stars = linkedMapOf<String, Int>()
        extractObjectBlock(raw, "stars")?.let { block ->
            KEY_INT_REGEX.findAll(block).forEach { m ->
                val v = m.groupValues[2].toIntOrNull() ?: 0
                if (v > 0) stars[m.groupValues[1]] = v.coerceIn(1, 3)
            }
        }
        val seen = linkedSetOf<String>()
        extractObjectBlock(raw, "seenEnemies")?.let { block ->
            KEY_BOOL_REGEX.findAll(block).forEach { m ->
                if (m.groupValues[2] == "true") seen.add(m.groupValues[1])
            }
        }
        val modeWins = linkedSetOf<String>()
        extractObjectBlock(raw, "modeWins")?.let { block ->
            KEY_BOOL_REGEX.findAll(block).forEach { m ->
                if (m.groupValues[2] == "true") modeWins.add(m.groupValues[1])
            }
        }
        val endlessBest = Regex("\"endlessBest\"\\s*:\\s*(\\d+)").find(raw)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val tutDone = Regex("\"tutorialComplete\"\\s*:\\s*(true|false)").find(raw)?.groupValues?.get(1) == "true"
        return StarwatchProgress(
            stars = stars,
            seenEnemies = seen,
            modeWins = modeWins,
            endlessBest = endlessBest,
            tutorialComplete = tutDone
        )
    }

    fun saveProgress(storage: CollectionStorage, gameId: String, progress: StarwatchProgress) {
        val starsJson = progress.stars.entries.joinToString(",") { "\"${it.key}\":${it.value}" }
        val seenJson = progress.seenEnemies.joinToString(",") { "\"$it\":true" }
        val winsJson = progress.modeWins.joinToString(",") { "\"$it\":true" }
        val json = "{\"stars\":{$starsJson},\"seenEnemies\":{$seenJson},\"modeWins\":{$winsJson},\"endlessBest\":${progress.endlessBest},\"tutorialComplete\":${progress.tutorialComplete}}"
        storage.putString("sw_kv_${StarwatchCatalog.PROGRESS_KEY}", json)
        storage.putInt("sw_total_stars", progress.totalStars)
        storage.putInt("sw_cleared_levels", progress.clearedLevels)
        if (progress.endlessBest > 0) {
            storage.saveBestScore(gameId, progress.endlessBest)
        }
        if (progress.tutorialComplete) {
            storage.markTutorialDone(gameId)
        }
    }

    fun loadMusicSettings(storage: CollectionStorage): StarwatchMusicSettings {
        val raw = storage.getString("sw_kv_${StarwatchCatalog.MUSIC_KEY}", "")
        if (raw.isBlank()) return StarwatchMusicSettings()
        val on = Regex("\"on\"\\s*:\\s*(true|false)").find(raw)?.groupValues?.get(1)?.let { it == "true" } ?: true
        val vol = Regex("\"volume\"\\s*:\\s*([0-9.]+)").find(raw)?.groupValues?.get(1)?.toFloatOrNull() ?: 0.35f
        return StarwatchMusicSettings(enabled = on, volume = vol.coerceIn(0f, 1f))
    }

    fun saveMusicSettings(storage: CollectionStorage, settings: StarwatchMusicSettings) {
        val v = ((settings.volume.coerceIn(0f, 1f) * 100f).roundToInt() / 100f)
        storage.putString("sw_kv_${StarwatchCatalog.MUSIC_KEY}", "{\"on\":${settings.enabled},\"volume\":$v}")
    }

    private fun extractObjectBlock(json: String, fieldName: String): String? {
        val idx = json.indexOf("\"$fieldName\"")
        if (idx < 0) return null
        val braceStart = json.indexOf('{', idx)
        if (braceStart < 0) return null
        var depth = 0
        for (i in braceStart until json.length) {
            when (json[i]) {
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) return json.substring(braceStart + 1, i)
                }
            }
        }
        return null
    }
}
