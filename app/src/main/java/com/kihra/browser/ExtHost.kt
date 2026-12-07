package com.kihra.browser

import android.util.Log
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Method
import java.lang.reflect.ParameterizedType
import java.lang.reflect.Proxy
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.WebExtensionController

/**
 * Extension install prompts. The user already confirms in Extensions.exe, so install prompts are approved
 * only while [allow] is true; updates and extra-permission requests are always refused.
 * Built through a proxy so it keeps working if GeckoView renames the prompt method.
 */
object ExtHost {
    @Volatile var allow = false

    fun attach(r: GeckoRuntime) {
        try {
            val iface = WebExtensionController.PromptDelegate::class.java
            val proxy = Proxy.newProxyInstance(iface.classLoader, arrayOf<Class<*>>(iface), InvocationHandler { _, m, _ -> answer(m) })
            r.webExtensionController.setPromptDelegate(proxy as WebExtensionController.PromptDelegate)
        } catch (e: Throwable) {
            Log.w("Kihra", "extension prompts unavailable", e)
        }
    }

    private fun answer(m: Method): Any? {
        if (m.declaringClass == Any::class.java) return when (m.name) { "hashCode" -> 1; "equals" -> false; else -> "ExtHost" }
        if (m.returnType != GeckoResult::class.java) return null
        val ok = m.name.startsWith("onInstallPrompt") && allow
        val arg = (m.genericReturnType as? ParameterizedType)?.actualTypeArguments?.firstOrNull() as? Class<*>
        val v: Any? = when {
            arg == null -> null
            arg == AllowOrDeny::class.java -> if (ok) AllowOrDeny.ALLOW else AllowOrDeny.DENY
            else -> try {
                val c = arg.constructors.maxByOrNull { it.parameterCount }
                if (c == null) null else c.newInstance(*Array<Any>(c.parameterCount) { i -> ok && i == 0 })
            } catch (e: Throwable) { null }
        }
        return GeckoResult.fromValue<Any?>(v)
    }
}
