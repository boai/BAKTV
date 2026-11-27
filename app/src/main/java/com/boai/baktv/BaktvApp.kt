package com.boai.baktv

import android.app.Application
import com.boai.baktv.di.AppContainer
import com.boai.baktv.work.CatalogUpdateWorker

/**
 * 应用入口：创建全局容器并注册每日曲库更新任务。
 */
class BaktvApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        CatalogUpdateWorker.enqueue(this)
    }
}
