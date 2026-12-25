package moe.fuck.hyperos.hyperos

import android.app.Activity
import android.view.View
import android.widget.FrameLayout
import java.lang.reflect.Modifier

internal object ThemeAdsHook {
    fun install(support: HookSupport) = with(support) {
        attempt("theme-ad-splash") {
            // 冷启动和回到前台都会在创建开屏遮罩前检查 canShowSplash，方法名已混淆。
            val manager = load("com.android.thememanager.ad.adopenscreen.SplashManager")
            val canShowSplash = uniqueMethod(manager.declaredMethods.toList()) {
                !Modifier.isStatic(it.modifiers) && !Modifier.isAbstract(it.modifiers) &&
                    it.parameterTypes.singleOrNull() == Activity::class.java &&
                    it.returnType == Boolean::class.javaPrimitiveType
            }
            hooks.intercept(canShowSplash) { chain -> if (active()) false else chain.proceed() }
        }
        booleanMethods("miui.drm.DrmManager", "isSupportAd", false)
        booleanMethods("miui.drm.DrmManager", "setSupportAd", false, allowVoid = true)
        booleanMethods("com.android.thememanager.basemodule.ad.model.AdInfoResponse", "isAdValid", false, paramCount = 1)
        listOf("SelfFontItemAdViewHolder", "SelfRingtoneItemAdViewHolder").forEach { name ->
            attempt("ad-card-$name") {
                val constructors = load("com.android.thememanager.recommend.view.listview.viewholder.$name")
                    .declaredConstructors.filter {
                        it.parameterCount == 2 && View::class.java.isAssignableFrom(it.parameterTypes[0])
                    }
                check(constructors.size == 1) { "Ad constructor matches=${constructors.size}" }
                hooks.intercept(constructors.single()) { chain ->
                    val result = chain.proceed()
                    if (active()) attempt("ad-card-hide-$name", reportSuccess = false) {
                        (chain.args[0] as? View)?.let { view ->
                            view.layoutParams = FrameLayout.LayoutParams(0, 0)
                            view.visibility = View.GONE
                        }
                    }
                    result
                }
            }
        }
    }
}
