package per.goweii.wanandroid.domain.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import per.goweii.wanandroid.core.config.InterceptHostCodec
import per.goweii.wanandroid.data.remote.dto.developer.AdvertDisplayMode
import per.goweii.wanandroid.data.remote.dto.developer.AdvertDto
import per.goweii.wanandroid.domain.model.common.DateRange
import per.goweii.wanandroid.domain.model.developer.AppAppearanceConfig
import per.goweii.wanandroid.feature.mine.model.InterceptHost

class LegacyModelsMigrationTest {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test
    fun `DateRange parses single, range, reversed, and invalid inputs`() {
        val range = DateRange.parse("202001010000-209912312359")
        assertNotNull(range)
        assertTrue(range!!.containsNow())

        val reversed = DateRange.parse("209912312359-202001010000")
        assertNotNull(reversed)
        assertTrue(reversed!!.containsNow())

        val past = DateRange.parse("201901010000-201912312359")
        assertNotNull(past)
        assertFalse(past!!.containsNow())

        assertNull(DateRange.parse(""))
        assertNull(DateRange.parse("not-a-date"))
        assertNull(DateRange.parse(null as List<String>?))
    }

    @Test
    fun `AppAppearanceConfig decodes legacy SP JSON fields`() {
        val legacyJson = """
            {
              "enableAtDate": ["202001010000-209912312359"],
              "grayFilter": true,
              "theme": "red",
              "homeTitle": "节日首页",
              "actionBarBgColor": "#FF0000",
              "secondFloorBgImageBlurPercent": 0.5
            }
        """.trimIndent()
        val config = json.decodeFromString<AppAppearanceConfig>(legacyJson)
        assertTrue(config.grayFilter)
        assertTrue(config.isEnableAtNow)
        assertEquals("red", config.theme)
        assertEquals("节日首页", config.homeTitle)
        assertEquals(0.5f, config.secondFloorBgImageBlurPercent, 0.001f)
    }

    @Test
    fun `InterceptHost compares by host and round-trips legacy SP JSON`() {
        val a = InterceptHost("example.com", custom = false, enable = true)
        val b = InterceptHost("example.com", custom = true, enable = false)
        assertEquals(a, b)
        assertEquals(a.hashCode(), b.hashCode())

        val raw = """[{"host":"a.com","custom":true,"enable":false},{"host":"b.com","custom":false,"enable":true}]"""
        val decoded = InterceptHostCodec.decode(raw)
        assertNotNull(decoded)
        assertEquals(2, decoded!!.size)
        assertEquals("a.com", decoded[0].host)
        assertTrue(decoded[0].custom)
        assertFalse(decoded[0].enable)

        val reEncoded = InterceptHostCodec.encode(decoded)
        val decodedAgain = InterceptHostCodec.decode(reEncoded)
        assertEquals(decoded, decodedAgain)
    }

    @Test
    fun `AdvertDto evaluates mode and active date range`() {
        assertEquals(AdvertDisplayMode.DO_NOT_SHOW, AdvertDto(displayMode = 0).mode)
        assertEquals(AdvertDisplayMode.ONCE_OF_DAY, AdvertDto(displayMode = 1).mode)
        assertEquals(AdvertDisplayMode.EVERY_TIME, AdvertDto(displayMode = 2).mode)
        assertEquals(AdvertDisplayMode.DO_NOT_SHOW, AdvertDto(displayMode = 99).mode)

        assertFalse(AdvertDto(displayMode = 2, imageUrl = "").shouldShowAtNow())
        assertTrue(AdvertDto(displayMode = 2, imageUrl = "https://example.com/ad.png", showDateRanges = null).shouldShowAtNow())
        assertTrue(
            AdvertDto(
                displayMode = 2,
                imageUrl = "https://example.com/ad.png",
                showDateRanges = listOf("202001010000-209912312359"),
            ).shouldShowAtNow(),
        )
        assertFalse(
            AdvertDto(
                displayMode = 2,
                imageUrl = "https://example.com/ad.png",
                showDateRanges = listOf("201801010000-201812312359"),
            ).shouldShowAtNow(),
        )
    }
}
