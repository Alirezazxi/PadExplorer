package com.padexplorer.app

import android.app.Application
import com.padexplorer.app.core.analyzer.AnalysisCache
import com.padexplorer.app.core.analyzer.RecursiveStorageAnalyzer
import com.padexplorer.app.core.archive.ZipArchiveManager
import com.padexplorer.app.core.storage.SafStorageBackend
import com.padexplorer.app.core.storage.ShizukuStorageBackend
import com.padexplorer.app.core.storage.StandardStorageBackend
import com.padexplorer.app.core.storage.StorageRouter
import com.padexplorer.app.shizuku.ShizukuManager

class PadExplorerApp : Application() {

    lateinit var shizukuManager: ShizukuManager
        private set

    lateinit var standardBackend: StandardStorageBackend
        private set

    lateinit var safBackend: SafStorageBackend
        private set

    lateinit var shizukuBackend: ShizukuStorageBackend
        private set

    lateinit var storageRouter: StorageRouter
        private set

    lateinit var analysisCache: AnalysisCache
        private set

    lateinit var storageAnalyzer: RecursiveStorageAnalyzer
        private set

    lateinit var zipArchiveManager: ZipArchiveManager
        private set

    override fun onCreate() {
        super.onCreate()
        shizukuManager = ShizukuManager(this)
        standardBackend = StandardStorageBackend(this)
        safBackend = SafStorageBackend(this)
        shizukuBackend = ShizukuStorageBackend(shizukuManager)
        storageRouter = StorageRouter(
            context = this,
            standardBackend = standardBackend,
            safBackend = safBackend,
            shizukuBackend = shizukuBackend,
            shizukuManager = shizukuManager
        )
        analysisCache = AnalysisCache()
        storageAnalyzer = RecursiveStorageAnalyzer(
            storageRouter = storageRouter,
            cache = analysisCache
        )
        zipArchiveManager = ZipArchiveManager()
    }

    override fun onTerminate() {
        shizukuManager.release()
        super.onTerminate()
    }
}
