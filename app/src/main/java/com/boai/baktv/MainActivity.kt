package com.boai.baktv

import android.content.pm.ApplicationInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.boai.baktv.ui.navigation.AppNav
import com.boai.baktv.ui.navigation.Screen
import com.boai.baktv.ui.theme.BaktvTheme
import kotlinx.coroutines.launch

/**
 * 单 Activity 入口。debug 变体支持通过 `--es catalog_url <url>` 指向本地目录镜像，
 * 便于验证自动更新/离线降级；release 忽略。
 */
class MainActivity : ComponentActivity() {

    override fun onStop() {
        super.onStop()
        // 离开应用（Home 键/切到其他应用）时停止播放，避免后台隐形出声。
        (application as BaktvApp).container.player.stop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as BaktvApp).container

        if ((applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            intent.getStringExtra("catalog_url")?.let { url ->
                container.scope.launch {
                    container.settings.setCatalogUrlOverride(url)
                }
            }
        }

        val startScreen = when (intent.getStringExtra("start_screen")) {
            "search" -> Screen.Search
            "queue" -> Screen.Queue
            "settings" -> Screen.Settings
            "sing" -> Screen.Sing
            else -> Screen.Home
        }

        setContent {
            BaktvTheme {
                AppNav(container, initialScreen = startScreen)
            }
        }
    }
}
