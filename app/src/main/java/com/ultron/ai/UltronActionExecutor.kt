package com.ultron.ai

import android.content.Context
import android.content.Intent
import kotlinx.coroutines.delay

object UltronActionExecutor {

    suspend fun runActions(context: Context, actions: List<UltronAction>) {
        val service = UltronAccessibilityService.instance
        for (action in actions) {
            when (action.type) {
                "open_app" -> {
                    val launch = context.packageManager.getLaunchIntentForPackage(action.target)
                    if (launch != null) {
                        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(launch)
                    }
                    delay(1500)
                }
                "click" -> {
                    service?.clickByText(action.target)
                    delay(800)
                }
                "type" -> {
                    service?.typeText(action.target)
                    delay(800)
                }
                "tap_xy" -> {
                    service?.tapAt(action.x, action.y)
                    delay(800)
                }
                "long_press_xy" -> {
                    service?.longPressAt(action.x, action.y)
                    delay(900)
                }
                "scroll_down" -> {
                    service?.swipeUp()
                    delay(800)
                }
                "scroll_up" -> {
                    service?.swipeDown()
                    delay(800)
                }
                "back" -> {
                    service?.pressBack()
                    delay(700)
                }
                "home" -> {
                    service?.pressHome()
                    delay(800)
                }
                "recents" -> {
                    service?.pressRecents()
                    delay(800)
                }
                "notifications" -> {
                    service?.openNotifications()
                    delay(900)
                }
                "quick_settings" -> {
                    service?.openQuickSettings()
                    delay(900)
                }
            }
        }
    }
}
