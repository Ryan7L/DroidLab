package per.goweii.wanandroid.feature.mine.viewmodel

import org.junit.Assert.assertEquals
import org.junit.Test
import per.goweii.wanandroid.domain.model.wan.CoinRecordModel
import per.goweii.wanandroid.domain.model.wan.UserCoinModel

class CoinStatsCalculatorTest {

    private fun record(id: Int, coin: Int, time: String, title: String = "签到积分10+$id") =
        CoinRecordModel(id = id, coinCount = coin, title = title, time = time, desc = "")

    @Test
    fun `calculate computes level progress, today earned, and consecutive streak`() {
        val info = UserCoinModel(userId = 1, username = "Ryan", coinCount = 2064, rank = "1620", level = 21)
        val records = listOf(
            record(1, 35, "2026-12-28 14:26:49"),
            record(2, 10, "2026-12-28 09:00:00", title = "分享文章"),
            record(3, 34, "2026-12-27 18:50:20"),
            record(4, 33, "2026-12-26 11:54:04"),
            record(5, 32, "2026-12-24 08:10:00"),
        )

        val stats = CoinStatsCalculator.calculate(info, records, todayDateYmd = "2026-12-28")

        assertEquals(21, stats.level)
        assertEquals(22, stats.nextLevel)
        assertEquals(2100, stats.nextLevelThreshold)
        assertEquals(36, stats.remainingToNext)
        assertEquals(64, stats.progressPercent)
        assertEquals(45, stats.todayEarned)
        assertEquals(3, stats.streakDays)
    }

    @Test
    fun `streak starts from yesterday if user has not signed in today yet`() {
        val records = listOf(
            record(1, 20, "2026-12-27 10:00:00"),
            record(2, 19, "2026-12-26 10:00:00"),
        )

        assertEquals(0, CoinStatsCalculator.computeTodayEarned(records, "2026-12-28"))
        assertEquals(2, CoinStatsCalculator.computeStreakDays(records, "2026-12-28"))
    }

    @Test
    fun `streak is zero when gap is at least two days`() {
        val records = listOf(
            record(1, 20, "2026-12-25 10:00:00"),
            record(2, 19, "2026-12-24 10:00:00"),
        )

        assertEquals(0, CoinStatsCalculator.computeStreakDays(records, "2026-12-28"))
    }

    @Test
    fun `formatNumber adds thousands separator`() {
        assertEquals("2,480", CoinStatsCalculator.formatNumber(2480))
        assertEquals("211,615", CoinStatsCalculator.formatNumber(211615))
    }
}
