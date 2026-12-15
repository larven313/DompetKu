package com.sakulokal.app

import android.app.Application
import com.sakulokal.app.service.DailyAiSummaryWorker
import com.sakulokal.app.service.RecurringTransactionWorker
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class SakuLokalApp : Application() {
    override fun onCreate() {
        super.onCreate()
        RecurringTransactionWorker.schedule(this)
        DailyAiSummaryWorker.schedule(this)
        DailyAiSummaryWorker.enqueueCatchUpWhenOnline(this)
    }
}
