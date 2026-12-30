package per.goweii.wanandroid.ui.adapter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import per.goweii.wanandroid.domain.model.wan.ArticleModel

class ArticleCollectPayloadHelperTest {

    @Test
    fun `diffPendingPositions returns all positions for added, changed, and cleared IDs`() {
        val payload = Any()
        val helper = ArticleCollectPayloadHelper(payload)
        val items = listOf(
            ArticleModel(id = 10, isTop = true),
            ArticleModel(id = 20),
            ArticleModel(id = 10, isTop = false),
        )

        // Add pending for id=10 -> matches both top (index 0) and regular (index 2)
        assertEquals(listOf(0, 2), helper.diffPendingPositions(items, mapOf(10 to true)))
        assertEquals(true, helper.pendingTarget(10))

        // Same pending map -> no-op
        assertEquals(emptyList<Int>(), helper.diffPendingPositions(items, mapOf(10 to true)))

        // Clear 10 and add 20 -> indices 0, 1, 2 all changed
        assertEquals(listOf(0, 1, 2), helper.diffPendingPositions(items, mapOf(20 to false)))
        assertNull(helper.pendingTarget(10))
        assertEquals(false, helper.pendingTarget(20))

        // positionsOf finds duplicate IDs for rollback restore
        assertEquals(listOf(0, 2), helper.positionsOf(items, 10))
        assertEquals(emptyList<Int>(), helper.positionsOf(items, 999))
    }

    @Test
    fun `collectChangePayload and isCollectPayloadOnly match only pure collect toggles`() {
        val payload = Any()
        val helper = ArticleCollectPayloadHelper(payload)
        val base = ArticleModel(id = 1, title = "A", isCollect = false)
        val collectedOnly = base.copy(isCollect = true)
        val titleChangedToo = base.copy(isCollect = true, title = "B")

        assertSame(payload, ArticleCollectPayloadHelper.collectChangePayload(base, collectedOnly, payload))
        assertNull(ArticleCollectPayloadHelper.collectChangePayload(base, base, payload))
        assertNull(ArticleCollectPayloadHelper.collectChangePayload(base, titleChangedToo, payload))

        assertTrue(helper.isCollectPayloadOnly(listOf(payload)))
        assertTrue(helper.isCollectPayloadOnly(listOf(payload, payload)))
        assertFalse(helper.isCollectPayloadOnly(emptyList()))
        assertFalse(helper.isCollectPayloadOnly(listOf(payload, "other")))
    }
}
