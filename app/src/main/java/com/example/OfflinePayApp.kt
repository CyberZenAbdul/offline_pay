package com.example

import android.app.Application
import com.example.data.local.OfflinePayDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.local.TransactionRepository
import com.example.platform.CallGuideNotificationHelper

class OfflinePayApp : Application() {
    val database: OfflinePayDatabase by lazy { OfflinePayDatabase.getInstance(this) }
    val transactionRepository: TransactionRepository by lazy {
        TransactionRepository(database.transactionDao())
    }
    val preferencesRepository: PreferencesRepository by lazy { PreferencesRepository(this) }

    override fun onCreate() {
        super.onCreate()
        CallGuideNotificationHelper.ensureChannels(this)
    }
}
