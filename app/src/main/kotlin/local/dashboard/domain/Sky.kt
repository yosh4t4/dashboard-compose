package local.dashboard.domain

enum class SkyIcon { SUN, PARTLY, CLOUD, RAIN, SNOW, BOLT, FOG }

data class Sky(val text: String, val icon: SkyIcon)

/** WMO weather code, as Open-Meteo reports it. */
fun sky(code: Int): Sky = when (code) {
    0 -> Sky("快晴", SkyIcon.SUN)
    1 -> Sky("晴れ", SkyIcon.SUN)
    2 -> Sky("晴れ時々くもり", SkyIcon.PARTLY)
    3 -> Sky("くもり", SkyIcon.CLOUD)
    45, 48 -> Sky("霧", SkyIcon.FOG)
    in 4..57 -> Sky("霧雨", SkyIcon.RAIN)
    65, 82 -> Sky("強い雨", SkyIcon.RAIN)
    80, 81 -> Sky("にわか雨", SkyIcon.RAIN)
    in 58..67 -> Sky("雨", SkyIcon.RAIN)
    in 68..77, 85, 86 -> Sky("雪", SkyIcon.SNOW)
    in 95..99 -> Sky("雷雨", SkyIcon.BOLT)
    else -> Sky("—", SkyIcon.CLOUD)
}
