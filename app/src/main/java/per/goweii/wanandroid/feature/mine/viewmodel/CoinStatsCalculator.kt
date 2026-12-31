package per.goweii.wanandroid.feature.mine.viewmodel

import per.goweii.wanandroid.domain.model.wan.CoinRecordModel
import per.goweii.wanandroid.domain.model.wan.UserCoinModel
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/** 等级进度与积分统计快照。 */
data class CoinHeroStats(
    val level: Int,
    val nextLevel: Int,
    val coinCount: Int,
    val nextLevelThreshold: Int,
    val remainingToNext: Int,
    /** 当前等级内的进度百分比（0..100）。 */
    val progressPercent: Int,
    /** 今日通过积分明细累加获得的积分数。 */
    val todayEarned: Int,
    /** 从积分明细推算的连续签到天数（日历连续天数）。 */
    val streakDays: Int,
)

/**
 * 纯函数积分统计计算器：基于玩安卓每 100 分升 1 级规则与积分明细时间戳，
 * 计算等级进度、今日获得积分与连续签到天数。
 */
object CoinStatsCalculator {
    
    private const val COINS_PER_LEVEL = 100
    private const val MILLIS_PER_DAY = 86_400_000L
    
    fun calculate(
        coinInfo: UserCoinModel,
        records: List<CoinRecordModel>,
        todayDateYmd: String = currentLocalDateYmd(),
    ): CoinHeroStats {
        val coin = coinInfo.coinCount.coerceAtLeast(0)
        val level = coinInfo.level.takeIf { it > 0 } ?: (coin / COINS_PER_LEVEL + 1)
        val levelStart = ((level - 1) * COINS_PER_LEVEL).coerceAtLeast(0)
        val nextThreshold = level * COINS_PER_LEVEL
        val remaining = (nextThreshold - coin).coerceAtLeast(0)
        val progress = if (coin >= nextThreshold) {
            100
        } else {
            (((coin - levelStart).coerceAtLeast(0) * 100) / COINS_PER_LEVEL).coerceIn(0, 100)
        }
        
        val todayEarned = computeTodayEarned(records, todayDateYmd)
        val streakDays = computeStreakDays(records, todayDateYmd)
        
        return CoinHeroStats(
            level = level,
            nextLevel = level + 1,
            coinCount = coin,
            nextLevelThreshold = nextThreshold,
            remainingToNext = remaining,
            progressPercent = progress,
            todayEarned = todayEarned,
            streakDays = streakDays,
        )
    }
    
    /** 累加积分明细中日期匹配 [todayDateYmd]（`yyyy-MM-dd`）的获得积分。 */
    fun computeTodayEarned(records: List<CoinRecordModel>, todayDateYmd: String): Int {
        if (todayDateYmd.length < 10) return 0
        return records.asSequence()
            .filter { extractYmd(it.time) == todayDateYmd }
            .sumOf { it.coinCount }
            .coerceAtLeast(0)
    }
    
    /**
     * 统计连续签到天数：
     * - 优先筛出签到类记录（标题或描述含「签到」）；若无则退化为全部记录日期；
     * - 以今日为起点向前逐日连续计数；若今日尚未签到但昨日已签，则从昨日起算，保证当天未签到前连续天数不提前清零。
     */
    fun computeStreakDays(records: List<CoinRecordModel>, todayDateYmd: String): Int {
        val todayEpoch = parseEpochDay(todayDateYmd) ?: return 0
        val signInRecords = records.filter { isSignInRecord(it) }
        val source = if (signInRecords.isNotEmpty()) signInRecords else records
        val days = source.mapNotNull { extractYmd(it.time)?.let(::parseEpochDay) }.toHashSet()
        if (days.isEmpty()) return 0
        
        var cursor = when {
            todayEpoch in days -> todayEpoch
            (todayEpoch - 1L) in days -> todayEpoch - 1L
            else -> return 0
        }
        var streak = 0
        while (cursor in days) {
            streak++
            cursor--
        }
        return streak
    }
    
    fun formatNumber(value: Int): String =
        NumberFormat.getIntegerInstance(Locale.US).format(value)
    
    fun currentLocalDateYmd(): String {
        val cal = Calendar.getInstance()
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
        )
    }
    
    private fun isSignInRecord(record: CoinRecordModel): Boolean =
        record.title.contains("签到") || record.desc.contains("签到")
    
    private fun extractYmd(rawTime: String): String? {
        val trimmed = rawTime.trim()
        if (trimmed.length < 10) return null
        val ymd = trimmed.substring(0, 10)
        return ymd.takeIf { it[4] == '-' && it[7] == '-' }
    }
    
    private fun parseEpochDay(ymd: String): Long? {
        if (ymd.length != 10 || ymd[4] != '-' || ymd[7] != '-') return null
        val year = ymd.substring(0, 4).toIntOrNull() ?: return null
        val month = ymd.substring(5, 7).toIntOrNull() ?: return null
        val day = ymd.substring(8, 10).toIntOrNull() ?: return null
        if (month !in 1..12 || day !in 1..31) return null
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, month - 1, day, 0, 0, 0)
        }
        return Math.floorDiv(cal.timeInMillis, MILLIS_PER_DAY)
    }
}
