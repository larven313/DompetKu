package com.sakulokal.app.service

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import dagger.hilt.android.AndroidEntryPoint

/**
 * Layanan pendengar notifikasi 100% on-device.
 * Pada Tahap 1 kerangka layanan siap terpasang; mesin parser regex dan pencocokan top-up
 * akan diaktifkan penuh pada Tahap 2 langsung di atas database Room/SQLCipher.
 */
@AndroidEntryPoint
class FinanceNotificationListenerService : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        // Tahap 2: evaluasi allowlist paket & parser aturan regex secara atomik di coroutine I/O.
        if (sbn == null) return
    }
}
