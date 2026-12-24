package per.goweii.wanandroid.domain.passcode

import org.junit.Assert.assertEquals
import org.junit.Test

class CopiedTextProcessorTest {
    private class RecordingCallback : CopiedTextProcessor.ProcessCallback {
        val events = mutableListOf<String>()

        override fun isLink(link: String) {
            events += "link:$link"
        }

        override fun isPasscode(passcode: Passcode) {
            events += "passcode:$passcode"
        }

        override fun ignored() {
            events += "ignored"
        }
    }

    @Test
    fun `empty clipboard is ignored without parsing`() {
        var parseCalls = 0
        val processor = CopiedTextProcessor({ "" }, { parseCalls++; null }, logIgnored = {})
        val callback = RecordingCallback()
        processor.setProcessCallback(callback)

        processor.process()
        processor.process()

        assertEquals(listOf("ignored", "ignored"), callback.events)
        assertEquals(0, parseCalls)
    }

    @Test
    fun `passcode feedback parses once per new clipboard text`() {
        var text = "口令文本"
        var parseCalls = 0
        val processor = CopiedTextProcessor(
            readClipboardText = { text },
            parsePasscode = { parseCalls++; Passcode.UserProfile(7) },
            logIgnored = {},
        )
        val callback = RecordingCallback()
        processor.setProcessCallback(callback)

        processor.process()
        assertEquals(1, parseCalls)
        assertEquals(listOf("passcode:${Passcode.UserProfile(7)}"), callback.events)

        processor.processed()
        processor.process()
        assertEquals(1, parseCalls)
        assertEquals(listOf("passcode:${Passcode.UserProfile(7)}", "ignored"), callback.events)

        text = "新的文本"
        processor.process()
        assertEquals(2, parseCalls)
        assertEquals("passcode:${Passcode.UserProfile(7)}", callback.events.last())
    }

    @Test
    fun `non link non passcode text is ignored after parsing`() {
        var parseCalls = 0
        val processor = CopiedTextProcessor({ "普通剪贴板文本" }, { parseCalls++; null }, logIgnored = {})
        val callback = RecordingCallback()
        processor.setProcessCallback(callback)

        processor.process()

        assertEquals(1, parseCalls)
        assertEquals(listOf("ignored"), callback.events)
    }
}
