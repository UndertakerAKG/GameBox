package com.watersort.game.hub

import androidx.compose.ui.graphics.Color

enum class GameCategory(val label: String) {
    ALL("全部"),
    PUZZLE("益智解谜"),
    ARCADE("经典街机"),
    BOARD("棋牌策略"),
    IMPORTED("已导入")
}

data class GameRuleStep(
    val icon: String,
    val title: String,
    val description: String
)

data class MiniGameDescriptor(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: GameCategory,
    val iconEmoji: String,
    val accentStart: Color,
    val accentEnd: Color,
    val available: Boolean = true,
    val hasInteractiveTutorial: Boolean = true,
    val isImported: Boolean = false,
    val isNativePlugin: Boolean = false,
    val version: String? = null,
    val rules: List<GameRuleStep>,
    val tips: List<String> = emptyList()
)

object MiniGameCatalog {
    const val ID_WATER_SORT = "water_sort"
    const val ID_2048 = "game_2048"
    const val ID_SUDOKU = "sudoku"
    const val ID_MINESWEEPER = "minesweeper"
    const val ID_KLOTSKI = "klotski"
    const val ID_WATERMELON = "watermelon"
    const val ID_TETRIS = "tetris"
    const val ID_LINKLINK = "linklink"
    const val ID_GOMOKU = "gomoku"
    const val ID_SNAKE = "snake"
    const val ID_MEMORY = "memory"
    const val ID_MATCH3 = "match3"
    const val ID_STARWATCH = "starwatch"
    const val ID_PET_LINK = "pet_link"

    val waterSortGame = MiniGameDescriptor(
        id = ID_WATER_SORT,
        title = "彩虹倒水瓶",
        subtitle = "同色分类 · 无限关卡",
        category = GameCategory.PUZZLE,
        iconEmoji = "🧪",
        accentStart = Color(0xFF38BDF8),
        accentEnd = Color(0xFF818CF8),
        rules = listOf(
            GameRuleStep("👆", "点选倾倒", "先点源瓶再点目标瓶，将顶层连续同色液体倒入目标瓶。"),
            GameRuleStep("🎨", "倒水条件", "目标瓶有空位，且为空瓶或顶层颜色相同才能倒入。"),
            GameRuleStep("🍾", "封口通关", "单瓶装满 4 层同色液体自动封口，所有颜色归类即通关！"),
            GameRuleStep("❓", "盲盒挑战", "每逢第 5、10、15… 关进入盲盒模式，倒掉上层才能揭晓 ? 颜色。")
        ),
        tips = listOf("善用空瓶中转，优先暴露瓶底颜色。", "卡关可随时使用撤销、AI 提示或 +空瓶。")
    )

    val game2048 = MiniGameDescriptor(
        id = ID_2048,
        title = "经典 2048",
        subtitle = "滑动合成 · 冲击高分",
        category = GameCategory.PUZZLE,
        iconEmoji = "🔢",
        accentStart = Color(0xFFF59E0B),
        accentEnd = Color(0xFFEA580C),
        rules = listOf(
            GameRuleStep("👆", "四向滑动", "在棋盘上向上、下、左、右滑动，所有方块会向同方向滑到底。"),
            GameRuleStep("✨", "同数合并", "两个相同数字撞在一起就会合成为它们的 2 倍（如 2+2=4，1024+1024=2048）。"),
            GameRuleStep("🏆", "胜利与无尽", "合成出 2048 即获胜，还可继续冲击 4096 刷新最高分！")
        ),
        tips = listOf("把最大数字稳稳固定在某一个角落，顺着边缘递减排列最容易通关！", "走错一步可点「撤销」挽回。")
    )

    val sudokuGame = MiniGameDescriptor(
        id = ID_SUDOKU,
        title = "数独谜阵",
        subtitle = "九宫格逻辑推理",
        category = GameCategory.PUZZLE,
        iconEmoji = "🧩",
        accentStart = Color(0xFF10B981),
        accentEnd = Color(0xFF0D9488),
        rules = listOf(
            GameRuleStep("1️⃣", "每行 1~9 不重复", "9×9 棋盘中，每一横行必须填入数字 1 到 9 且不能重复。"),
            GameRuleStep("2️⃣", "每列 1~9 不重复", "每一竖列同样必须包含 1 到 9，冲突会自动标红提醒。"),
            GameRuleStep("3️⃣", "每宫 1~9 不重复", "9 个 3×3 粗线小九宫格内也各自包含 1 到 9。")
        ),
        tips = listOf("开启「笔记」模式可以在格子里标记候选数字。", "不确定时可点击「提示」直接填入正确数字。")
    )

    val minesweeperGame = MiniGameDescriptor(
        id = ID_MINESWEEPER,
        title = "经典扫雷",
        subtitle = "推理排雷 · 步步惊心",
        category = GameCategory.PUZZLE,
        iconEmoji = "💣",
        accentStart = Color(0xFFEF4444),
        accentEnd = Color(0xFFB91C1C),
        rules = listOf(
            GameRuleStep("⛏️", "安全开局", "点击格子翻开方块，第一步永远不会踩雷！"),
            GameRuleStep("🔢", "数字含义", "格子上的数字表示它周围 8 个相邻格子里一共藏着几颗地雷。"),
            GameRuleStep("🚩", "插旗排雷", "切换到「插旗」模式（或长按格子）标记地雷；翻开所有非雷格即胜利！")
        ),
        tips = listOf("点击已翻开的数字，若周围旗子数刚好等于该数字，会自动一键翻开其余安全格！")
    )

    val klotskiGame = MiniGameDescriptor(
        id = ID_KLOTSKI,
        title = "三国华容道",
        subtitle = "经典名局 · 曹操脱险",
        category = GameCategory.PUZZLE,
        iconEmoji = "🏯",
        accentStart = Color(0xFFD97706),
        accentEnd = Color(0xFF92400E),
        rules = listOf(
            GameRuleStep("👆", "拖动滑块", "手指按住任意武将方块上下左右滑动（或点击空位移动），不能跨越其他棋子。"),
            GameRuleStep("🚪", "护送曹操", "将 2×2 的红色大块「曹操」一路移动到底部正中的「出口」即通关！"),
            GameRuleStep("📜", "多关名局", "内置「新手初试」「横刀立马」「指挥若定」「兵分三路」「层层设防」等经典名局。")
        ),
        tips = listOf("两个小兵灵活腾挪创造 2 格空位，是移动横将「关羽」和「曹操」的关键！")
    )

    val watermelonGame = MiniGameDescriptor(
        id = ID_WATERMELON,
        title = "合成大西瓜",
        subtitle = "物理重力 · 摇晃重排 · 魔性解压",
        category = GameCategory.ARCADE,
        iconEmoji = "🍉",
        accentStart = Color(0xFF22C55E),
        accentEnd = Color(0xFF15803D),
        rules = listOf(
            GameRuleStep("🎯", "瞄准落果", "左右拖动调整落点，松手让水果在真实重力下自由掉落与滚动。"),
            GameRuleStep("🍇", "同果升级", "两个相同水果相撞会立刻合体升级：葡萄→樱桃→橘子→柠檬→猕猴桃→番茄→水蜜桃→菠萝→椰子→半瓜→大西瓜！"),
            GameRuleStep("📳", "重力感应 & 摇晃重排", "倾斜手机/平板可实时改变重力方向让水果滚动；用力摇晃手机（或点「摇一摇重排」）可瞬间打散重排水果解救卡局！"),
            GameRuleStep("⚠️", "谨防溢出", "注意顶部虚线警戒线，水果堆叠超过警戒线停留过久游戏就会结束。")
        ),
        tips = listOf("小水果夹在大水果中间挡路时，轻轻倾斜或摇晃手机就能把它们重新理顺！", "平板放桌面上时也可以直接点击「摇一摇重排」按钮。")
    )

    val tetrisGame = MiniGameDescriptor(
        id = ID_TETRIS,
        title = "俄罗斯方块",
        subtitle = "旋转消行 · 怀旧经典",
        category = GameCategory.ARCADE,
        iconEmoji = "🧱",
        accentStart = Color(0xFF6366F1),
        accentEnd = Color(0xFF4338CA),
        rules = listOf(
            GameRuleStep("🔄", "移动与旋转", "使用下方按键或屏幕滑动控制方块左右移动、旋转与加速下落。"),
            GameRuleStep("💥", "满行消除", "任意横行被方块填满后会立刻消除得分，一次消除 4 行可触发超高分 Tetris！"),
            GameRuleStep("👻", "落点投影", "底部半透明虚影实时显示当前方块的精确落点，点击「瞬落」可秒速到位。")
        ),
        tips = listOf("留出一列竖槽专门等待长条 I 方块，一次连消 4 行最爽！")
    )

    val linkLinkGame = MiniGameDescriptor(
        id = ID_LINKLINK,
        title = "水果连连看",
        subtitle = "两折连线 · 眼疾手快",
        category = GameCategory.PUZZLE,
        iconEmoji = "🍓",
        accentStart = Color(0xFFEC4899),
        accentEnd = Color(0xFFDB2777),
        rules = listOf(
            GameRuleStep("👆", "点击配对", "依次点击两个图案完全相同的水果图标即可尝试消除。"),
            GameRuleStep("⚡", "最多两折", "连接两个图案的折线不能穿过其他方块，且拐弯次数不超过 2 次（最多 3 条线段）。"),
            GameRuleStep("🔀", "重排与提示", "找不到时可使用「提示」高亮可消对，或点「重排」刷新格局！")
        ),
        tips = listOf("优先消除边缘和紧挨在一起的成对图案，快速打通外围通道！")
    )

    val gomokuGame = MiniGameDescriptor(
        id = ID_GOMOKU,
        title = "五子棋大师",
        subtitle = "智能 AI / 双人对弈",
        category = GameCategory.BOARD,
        iconEmoji = "⚫",
        accentStart = Color(0xFF64748B),
        accentEnd = Color(0xFF334155),
        rules = listOf(
            GameRuleStep("⚫", "黑白交替", "15×15 标准木纹棋盘，黑子先行，黑白双方轮流在交叉点落子。"),
            GameRuleStep("🏆", "五子连珠", "率先在横、竖、左斜或右斜任一方向连成 5 颗同色棋子者获胜！"),
            GameRuleStep("🤖", "AI 与双人", "支持「人机对战（标准/高手 AI）」与「双人同屏对战」，支持随时悔棋。")
        ),
        tips = listOf("制造「活三」（两端都没被堵住的三连）和「双三」是必胜杀招！")
    )

    val snakeGame = MiniGameDescriptor(
        id = ID_SNAKE,
        title = "贪吃蛇大作战",
        subtitle = "吃果成长 · 极速反应",
        category = GameCategory.ARCADE,
        iconEmoji = "🐍",
        accentStart = Color(0xFF84CC16),
        accentEnd = Color(0xFF4D7C0F),
        rules = listOf(
            GameRuleStep("🕹️", "控制方向", "滑动屏幕或点击方向键控制小蛇转向，不能直接 180° 掉头。"),
            GameRuleStep("🍎", "吃果变长", "吃到红苹果 +10 分，吃到限时金苹果 +30 分，蛇身变长速度加快！"),
            GameRuleStep("🚧", "模式切换", "支持「经典撞墙」和「穿墙循环」两种模式，小心别咬到自己尾巴！")
        ),
        tips = listOf("蛇身较长时沿着地图边缘走「回」字形路线最安全。")
    )

    val memoryGame = MiniGameDescriptor(
        id = ID_MEMORY,
        title = "记忆翻牌",
        subtitle = "翻牌配对 · 锻炼脑力",
        category = GameCategory.PUZZLE,
        iconEmoji = "🃏",
        accentStart = Color(0xFFA855F7),
        accentEnd = Color(0xFF7E22CE),
        rules = listOf(
            GameRuleStep("🃏", "翻开两张", "每次点击翻开两张背面朝上的卡牌，记住它们的图案和位置。"),
            GameRuleStep("✨", "相同消除", "若两张图案相同则配对成功保持翻开，连续配对还能触发连击加分！"),
            GameRuleStep("⏱️", "挑战极速", "提供 4×3（入门）、4×4（经典）、6×4（高手）三种规格，用最少步数翻完即胜！")
        ),
        tips = listOf("从角落向中间逐行记忆，遇到见过的图案第一时间回去配对。")
    )

    val match3Game = MiniGameDescriptor(
        id = ID_MATCH3,
        title = "宝石消消乐",
        subtitle = "三消连击 · 爽快解压",
        category = GameCategory.ARCADE,
        iconEmoji = "💎",
        accentStart = Color(0xFF06B6D4),
        accentEnd = Color(0xFF0284C7),
        rules = listOf(
            GameRuleStep("👆", "交换相邻宝石", "点击或滑动交换相邻两颗宝石，使横排或竖排出现 3 颗及以上相同宝石。"),
            GameRuleStep("🔥", "连锁消除", "消除后上方宝石自动下落补位，触发连锁反应得分翻倍！"),
            GameRuleStep("🎯", "限步达标", "在限定步数内达到关卡目标分数即可晋级下一关，4 连/5 连得分更高！")
        ),
        tips = listOf("优先在棋盘底部制造消除，容易引发多次自动连锁消！")
    )

    val starwatchGame = MiniGameDescriptor(
        id = ID_STARWATCH,
        title = "星界守望",
        subtitle = "纯原生百关塔防 · 50种怪物 · 12首原声",
        category = GameCategory.BOARD,
        iconEmoji = "🏰",
        accentStart = Color(0xFF6366F1),
        accentEnd = Color(0xFFD97706),
        hasInteractiveTutorial = true,
        rules = listOf(
            GameRuleStep("⚡", "100% 纯原生引擎 · 告别 HTML5", "全原生 Canvas 60/120fps 渲染 + 原生音频播放，零 WebView 开销，完美适配手机横竖屏与平板大屏！"),
            GameRuleStep("🗺️", "100 关独立地图与 12 首原声", "10 大章节 100 关每关拥有独立路线与地标；内置 12 首章节主题曲与首领战曲，支持战场点唱机自由切歌与单曲循环！"),
            GameRuleStep("📖", "50 种怪物图鉴与 16 种军团特性", "收录 50 种怪物（护盾、治疗、分裂、闪现、复生、虚化等），首次遭遇弹出战术提示并点亮分卷图鉴！"),
            GameRuleStep("⚔️", "战役成长与局内防御塔强化", "每过一关攻击 +1.8%，每跨一章攻速 +4.5%；局内每座塔可额外强化 3 次（+8%/次），轻松应对高难首领与无尽模式！")
        ),
        tips = listOf(
            "点击顶部「情报」可暂停查看关卡规则与下一波怪物组成。",
            "点击「♪」打开战场点唱机，可自由选曲或跟随战场自动切换首领战曲；原有进度存档 100% 自动继承！"
        )
    )

    val petLink25Game = MiniGameDescriptor(
        id = ID_PET_LINK,
        title = "宠物连连看 2.5",
        subtitle = "经典4399原生移植 · 50关原版素材",
        category = GameCategory.PUZZLE,
        iconEmoji = "🐾",
        accentStart = Color(0xFF4ADE80),
        accentEnd = Color(0xFF16A34A),
        rules = listOf(
            GameRuleStep("🐾", "100% 原版宠物与音效", "完整移植 4399 经典宠物连连看 2.5 全部 45 种原版卡通宠物图块与原声点击、消除、通关音效！"),
            GameRuleStep("⚡", "10×14 棋盘两折连消", "每局 140 只宠物（70 对），选中两只相同宠物且连线拐弯不超过 2 次即可消除，+10 分并恢复 +3 秒时间！"),
            GameRuleStep("🧭", "50 关超丰富移位规则", "第 1~9 关 100% 还原原版经典移位；第 10~50 关解锁全 45 种原版宠物 + 上下/左右聚中、四角扩散、交错横/纵移、左上/右下收拢与极速挑战！"),
            GameRuleStep("💾", "随时暂停与自动存档", "每步自动保存残局进度（关卡、剩余宠物、时间、生命与得分），支持自由选关与随时续玩。")
        ),
        tips = listOf(
            "初始 6 次生命/重排机会，过第 2~4 关 +1 次，过第 5~9 关 +2 次；提示和死局重排都会消耗 1 次生命。",
            "手机竖屏会自动优化为 10×14 大格布局方便单手点按，也可一键切换回原版 14×10 比例！"
        )
    )

    val allGames: List<MiniGameDescriptor> = listOf(
        waterSortGame,
        petLink25Game,
        game2048,
        sudokuGame,
        minesweeperGame,
        klotskiGame,
        watermelonGame,
        tetrisGame,
        linkLinkGame,
        gomokuGame,
        snakeGame,
        memoryGame,
        match3Game,
        starwatchGame
    )

    fun byId(id: String): MiniGameDescriptor? = allGames.find { it.id == id }
}
