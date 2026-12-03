package com.sc.player.ui

import android.view.Window
import android.view.WindowManager

/** عدّاد: الشاشة تفضل منوّرة طول ما فيه أي مشغّل شغّال (معاينة أو ملء الشاشة)، ومفيش شاشة تقفلها وهي لسه محتاجاها. */
object ScreenOn {
    private var n = 0
    fun acquire(w: Window?) {
        n++
        w?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
    fun release(w: Window?) {
        n = (n - 1).coerceAtLeast(0)
        if (n == 0) w?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}
