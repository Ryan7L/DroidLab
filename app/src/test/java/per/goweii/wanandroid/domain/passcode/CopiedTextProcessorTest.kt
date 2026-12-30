package per.goweii.wanandroid.domain.passcode

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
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
    fun `same passcode is not shown again across app restarts when store persists hash`() {
        val sharedStore = InMemoryProcessedClipboardStore()
        var clipboardText = "【玩口令】测试口令"
        var parseCalls = 0

        val firstLaunchProcessor = CopiedTextProcessor(
            readClipboardText = { clipboardText },
            parsePasscode = { parseCalls++; Passcode.UserProfile(42) },
            processedStore = sharedStore,
            logIgnored = {},
        )
        val firstCallback = RecordingCallback()
        firstLaunchProcessor.setProcessCallback(firstCallback)

        firstLaunchProcessor.process()
        firstLaunchProcessor.processed()

        val storedHash = sharedStore.readLastProcessedHash()
        assertNotNull(storedHash)
        assertNotEquals(clipboardText, storedHash)
        assertEquals(listOf("passcode:${Passcode.UserProfile(42)}"), firstCallback.events)

        // 模拟应用冷启动后新建 CopiedTextProcessor 实例，剪贴板内容未变
        val relaunchProcessor = CopiedTextProcessor(
            readClipboardText = { clipboardText },
            parsePasscode = { parseCalls++; Passcode.UserProfile(42) },
            processedStore = sharedStore,
            logIgnored = {},
        )
        val relaunchCallback = RecordingCallback()
        relaunchProcessor.setProcessCallback(relaunchCallback)

        relaunchProcessor.process()
        assertEquals(1, parseCalls)
        assertEquals(listOf("ignored"), relaunchCallback.events)

        // 复制新口令后恢复正常识别
        clipboardText = "【玩口令】新的口令"
        relaunchProcessor.process()
        assertEquals(2, parseCalls)
        assertEquals(listOf("ignored", "passcode:${Passcode.UserProfile(42)}"), relaunchCallback.events)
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
