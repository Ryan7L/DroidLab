package per.goweii.wanandroid.core.ai

import java.net.URLClassLoader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class AiProviderInitTest {

    @Test
    fun `accessing DeepSeek before AiProvider providers does not put null in providers`() {
        val codeLocation = requireNotNull(AiProvider::class.java.protectionDomain?.codeSource?.location)
        val childFirstLoader = object : URLClassLoader(arrayOf(codeLocation), AiProvider::class.java.classLoader) {
            override fun loadClass(name: String, resolve: Boolean): Class<*> {
                if (name.startsWith("per.goweii.wanandroid.core.ai.")) {
                    val loaded = findLoadedClass(name) ?: findClass(name)
                    if (resolve) resolveClass(loaded)
                    return loaded
                }
                return super.loadClass(name, resolve)
            }
        }
        childFirstLoader.use { loader ->
            val deepSeekClass = loader.loadClass("per.goweii.wanandroid.core.ai.DeepSeek")
            val deepSeekInstance = deepSeekClass.getField("INSTANCE").get(null)
            val id = deepSeekClass.getMethod("getId").invoke(deepSeekInstance)
            assertEquals("deepseek", id)

            val aiProviderClass = loader.loadClass("per.goweii.wanandroid.core.ai.AiProvider")
            val providers = aiProviderClass.getMethod("getProviders").invoke(null) as List<*>
            assertEquals(2, providers.size)
            providers.forEach { assertNotNull("Provider list must not contain null", it) }

            val found = aiProviderClass.getMethod("findProvider", String::class.java).invoke(null, "deepseek")
            assertNotNull(found)
        }
    }
}
