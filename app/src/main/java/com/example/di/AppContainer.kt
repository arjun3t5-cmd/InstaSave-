package com.example.di

import android.content.Context
import com.example.data.download.ReelDownloadEngine
import com.example.data.local.AppDatabase
import com.example.data.local.UserPreferencesRepository
import com.example.data.network.ReelExtractor
import com.example.data.repository.ReelDownloadRepository
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val database: AppDatabase = AppDatabase.getInstance(appContext)

    val preferencesRepository: UserPreferencesRepository = UserPreferencesRepository(appContext)

    val reelExtractor: ReelExtractor = ReelExtractor(okHttpClient)

    private val downloadEngine: ReelDownloadEngine = ReelDownloadEngine(appContext, okHttpClient)

    val downloadRepository: ReelDownloadRepository = ReelDownloadRepository(
        dao = database.reelDownloadDao(),
        engine = downloadEngine
    )
}
