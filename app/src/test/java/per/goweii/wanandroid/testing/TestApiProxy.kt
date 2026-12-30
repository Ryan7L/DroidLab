package per.goweii.wanandroid.testing

import java.lang.reflect.Proxy
import per.goweii.wanandroid.data.remote.api.WanApi

/**
 * 创建默认抛 [UnsupportedOperationException] 的接口动态代理（保留 `equals`/`hashCode`/`toString` 语义），
 * 供测试通过 Kotlin `by unstubbedApi()` 按需覆写少量方法，避免手写反射分发与不安全强转。
 */
inline fun <reified T : Any> unstubbedApi(): T = unstubbedApi(T::class.java)

fun <T : Any> unstubbedApi(iface: Class<T>): T {
    @Suppress("UNCHECKED_CAST")
    return Proxy.newProxyInstance(
        iface.classLoader,
        arrayOf(iface),
    ) { proxy, method, args ->
        when (method.name) {
            "toString" -> "UnstubbedApi(${iface.simpleName})"
            "hashCode" -> System.identityHashCode(proxy)
            "equals" -> proxy === args?.firstOrNull()
            else -> throw UnsupportedOperationException("Unexpected ${iface.simpleName} call: ${method.name}")
        }
    } as T
}

/**
 * 共享 [WanApi] 测试基类：未覆写的方法被调用时直接抛异常，测试子类只需覆写关注接口即可。
 */
open class StubWanApi : WanApi by unstubbedApi()
