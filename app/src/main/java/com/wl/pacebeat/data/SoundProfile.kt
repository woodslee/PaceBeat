package com.wl.pacebeat.data

enum class Timbre {
    ELECTRONIC,
    SINE,
    WOOD
}

enum class SoundCategory(val label: String) {
    AUDITION("新音色试听"),
    CLEAN("纯净 Click"),
    PERCUSSION("打击乐组合")
}

/**
 * Three clean Click profiles come from CC0 Freesound one-shots. The eleven
 * percussion pairs come from the user-provided 1/2-time, 8-second MP3 loops:
 * beat 1 is used as accent and beat 2 as the normal click. Six audition profiles
 * are original synthetic one-shots; regenerate with scripts/generate_audition_sounds.py.
 */
enum class SoundProfile(
    val id: String,
    val title: String,
    val detail: String,
    val timbre: Timbre,
    val accentHz: Double,
    val normalHz: Double,
    val category: SoundCategory
) {
    AUDITION_SOFT_BEEP(
        id = "audition_soft_beep",
        title = "柔和电子哔声",
        detail = "圆润短音 · 柔和起落",
        timbre = Timbre.SINE,
        accentHz = 660.0,
        normalHz = 550.0,
        category = SoundCategory.AUDITION
    ),
    AUDITION_MECHANICAL_TICK(
        id = "audition_mechanical_tick",
        title = "机械滴答",
        detail = "干燥滴答 · 经典节拍",
        timbre = Timbre.WOOD,
        accentHz = 980.0,
        normalHz = 803.6,
        category = SoundCategory.AUDITION
    ),
    AUDITION_FINGER_SNAP(
        id = "audition_finger_snap",
        title = "指响",
        detail = "清脆短音 · 轻巧弹性",
        timbre = Timbre.WOOD,
        accentHz = 1180.0,
        normalHz = 1109.2,
        category = SoundCategory.AUDITION
    ),
    AUDITION_CLOSED_HAT(
        id = "audition_closed_hat",
        title = "闭镲",
        detail = "明亮颗粒 · 短促收尾",
        timbre = Timbre.ELECTRONIC,
        accentHz = 4210.0,
        normalHz = 4210.0,
        category = SoundCategory.AUDITION
    ),
    AUDITION_SHAKER(
        id = "audition_shaker",
        title = "沙锤",
        detail = "细沙颗粒 · 轻柔伴拍",
        timbre = Timbre.ELECTRONIC,
        accentHz = 2400.0,
        normalHz = 2400.0,
        category = SoundCategory.AUDITION
    ),
    AUDITION_CAJON(
        id = "audition_cajon",
        title = "卡洪鼓",
        detail = "木箱共鸣 · 低拍与边拍",
        timbre = Timbre.SINE,
        accentHz = 125.0,
        normalHz = 165.0,
        category = SoundCategory.AUDITION
    ),
    CC0_MPC(
        id = "cc0_mpc",
        title = "纯净 Click · MPC",
        detail = "CC0 · trader_one",
        timbre = Timbre.SINE,
        accentHz = 1000.00,
        normalHz = 820.00,
        category = SoundCategory.CLEAN
    ),
    CC0_ATONAL(
        id = "cc0_atonal",
        title = "纯净 Click · 高频",
        detail = "CC0 · lennartgreen",
        timbre = Timbre.SINE,
        accentHz = 1600.00,
        normalHz = 1300.00,
        category = SoundCategory.CLEAN
    ),
    CC0_STUDIO(
        id = "cc0_studio",
        title = "纯净 Click · Studio",
        detail = "CC0 · edgyboi1",
        timbre = Timbre.SINE,
        accentHz = 1000.00,
        normalHz = 820.00,
        category = SoundCategory.CLEAN
    ),
    PERC_WOODBLOCK(
        id = "perc_woodblock",
        title = "木鱼",
        detail = "高 / 低木鱼 · 1/2 拍",
        timbre = Timbre.WOOD,
        accentHz = 1200.00,
        normalHz = 900.00,
        category = SoundCategory.PERCUSSION
    ),
    PERC_CLAVES_WOOD(
        id = "perc_claves_wood",
        title = "古巴响棒 & 木鱼",
        detail = "Claves / Wood Block · 1/2 拍",
        timbre = Timbre.WOOD,
        accentHz = 2000.00,
        normalHz = 900.00,
        category = SoundCategory.PERCUSSION
    ),
    PERC_BONGO(
        id = "perc_bongo",
        title = "邦戈鼓",
        detail = "高 / 低邦戈 · 1/2 拍",
        timbre = Timbre.SINE,
        accentHz = 420.00,
        normalHz = 320.00,
        category = SoundCategory.PERCUSSION
    ),
    PERC_AGOGO(
        id = "perc_agogo",
        title = "双音钟",
        detail = "高 / 低音钟 · 1/2 拍",
        timbre = Timbre.SINE,
        accentHz = 1200.00,
        normalHz = 950.00,
        category = SoundCategory.PERCUSSION
    ),
    PERC_KICK_SNARE(
        id = "perc_kick_snare",
        title = "底鼓 & 军鼓",
        detail = "Kick / Snare · 1/2 拍",
        timbre = Timbre.SINE,
        accentHz = 80.00,
        normalHz = 200.00,
        category = SoundCategory.PERCUSSION
    ),
    PERC_KICK_WOOD(
        id = "perc_kick_wood",
        title = "底鼓 & 木鱼",
        detail = "Kick / Wood Block · 1/2 拍",
        timbre = Timbre.SINE,
        accentHz = 80.00,
        normalHz = 900.00,
        category = SoundCategory.PERCUSSION
    ),
    PERC_COWBELL_RIM(
        id = "perc_cowbell_rim",
        title = "牛铃 & 鼓边敲击",
        detail = "Cowbell / Rim · 1/2 拍",
        timbre = Timbre.SINE,
        accentHz = 800.00,
        normalHz = 1500.00,
        category = SoundCategory.PERCUSSION
    ),
    PERC_KICK_RIM(
        id = "perc_kick_rim",
        title = "底鼓 & 鼓边敲击",
        detail = "Kick / Rim · 1/2 拍",
        timbre = Timbre.SINE,
        accentHz = 80.00,
        normalHz = 1500.00,
        category = SoundCategory.PERCUSSION
    ),
    PERC_COWBELL_WOOD(
        id = "perc_cowbell_wood",
        title = "牛铃 & 木鱼",
        detail = "Cowbell / Wood Block · 1/2 拍",
        timbre = Timbre.SINE,
        accentHz = 800.00,
        normalHz = 900.00,
        category = SoundCategory.PERCUSSION
    ),
    PERC_AGOGO_WOOD(
        id = "perc_agogo_wood",
        title = "双音钟 & 木鱼",
        detail = "Agogo / Wood Block · 1/2 拍",
        timbre = Timbre.SINE,
        accentHz = 1200.00,
        normalHz = 900.00,
        category = SoundCategory.PERCUSSION
    ),
    PERC_KICK_CLAP(
        id = "perc_kick_clap",
        title = "底鼓 & 击掌",
        detail = "Kick / Clap · 1/2 拍",
        timbre = Timbre.SINE,
        accentHz = 80.00,
        normalHz = 1000.00,
        category = SoundCategory.PERCUSSION
    );

    companion object {
        fun fromId(id: String?): SoundProfile = entries.firstOrNull { it.id == id } ?: CC0_MPC
    }
}
