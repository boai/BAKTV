package com.boai.baktv

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.boai.baktv.ui.navigation.AppNav
import com.boai.baktv.ui.navigation.Screen
import com.boai.baktv.ui.phone.PhoneRemoteApp
import com.boai.baktv.ui.theme.BaktvTheme
import kotlinx.coroutines.launch

/**
 * 单 Activity 入口。debug 变体支持通过 `--es catalog_url <url>` 指向本地目录镜像，
 * 便于验证自动更新/离线降级；release 忽略。
 */
class MainActivity : ComponentActivity() {

    private val container by lazy { (application as BaktvApp).container }

    private val isPhone: Boolean by lazy {
        val pm = packageManager
        val tv = pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK) ||
            pm.hasSystemFeature(PackageManager.FEATURE_TELEVISION)
        !tv && resources.configuration.smallestScreenWidthDp < 600
    }

    override fun onStop() {
        super.onStop()
        // 电视离开前台时停止播放，避免后台隐形出声；手机只是点歌遥控，不占用播放器。
        if (!isPhone) container.player.stop()
    }

    override fun onDestroy() {
        if (!isPhone) container.remote.detachFromActivity()
        super.onDestroy()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if ((applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            intent.getStringExtra("catalog_url")?.let { url ->
                container.scope.launch {
                    container.settings.setCatalogUrlOverride(url)
                }
            }
        }

        val startScreen = when (intent.getStringExtra("start_screen")) {
            "search" -> Screen.Search
            "online" -> Screen.Online
            "queue" -> Screen.Queue
            "settings" -> Screen.Settings
            "sing" -> Screen.Sing
            else -> Screen.Home
        }

        setContent {
            BaktvTheme {
                if (isPhone) {
                    PhoneRemoteApp(container)
                } else {
                    AppNav(container, initialScreen = startScreen)
                }
            }
        }

        if (!isPhone) {
            container.remote.attachToActivity()
        }
    }
}
