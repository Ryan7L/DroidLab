package per.goweii.wanandroid.core.web.reader.discussion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WanDiscussionAnchorStoreTest {

    private class MemoryStorage : WanDiscussionAnchorStore.Storage {
        var value: String? = null
        override fun readRaw(): String? = value
        override fun writeRaw(raw: String) { value = raw }
    }

    @Test
    fun savesLoadsAndUpdatesAnchorByQuestionId() {
        val store = WanDiscussionAnchorStore(MemoryStorage())
        assertNull(store.load(14500))

        store.save(14500, DiscussionAnchor(answerId = 88, offsetPx = 120))
        assertEquals(DiscussionAnchor(answerId = 88, offsetPx = 120), store.load(14500))

        store.save(14500, DiscussionAnchor(answerId = 99, offsetPx = 0))
        assertEquals(DiscussionAnchor(answerId = 99, offsetPx = 0), store.load(14500))
    }

    @Test
    fun evictsOldestQuestionsBeyondLruLimit() {
        val store = WanDiscussionAnchorStore(MemoryStorage())
        val total = WanDiscussionAnchorStore.MAX_ENTRIES + 15
        for (q in 1..total) {
            store.save(q, DiscussionAnchor(answerId = q * 10, offsetPx = q))
        }
        assertNull(store.load(1))
        assertEquals(DiscussionAnchor(answerId = total * 10, offsetPx = total), store.load(total))
    }
}
