package com.jarvis.assistant.notifications

import android.app.Notification
import android.content.pm.PackageManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/** Listens to notifications so JARVIS can read them when the user asks. */
class JarvisNotificationService : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notification = sbn?.notification ?: return
        if (notification.flags and Notification.FLAG_ONGOING_EVENT != 0) return

        val app = runCatching {
            val info = packageManager.getApplicationInfo(sbn.packageName, PackageManager.GET_META_DATA)
            packageManager.getApplicationLabel(info).toString()
        }.getOrDefault(sbn.packageName)

        val extras = notification.extras
        val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        NotificationStore.add(app, title, text)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {}
}

/** Keeps the last notifications in memory. */
object NotificationStore {
    private const val LIMIT = 25
    private val items = mutableListOf<String>()

    @Synchronized
    fun add(app: String, title: String, text: String) {
        val line = buildString {
            append(app)
            if (title.isNotBlank()) append(": ").append(title)
            if (text.isNotBlank()) append(" - ").append(text)
        }.trim()
        if (line.isBlank()) return
        if (items.firstOrNull() == line) return
        items.add(0, line)
        while (items.size > LIMIT) items.removeAt(items.size - 1)
    }

    @Synchronized
    fun recent(limit: Int = 12): List<String> = items.take(limit)

    @Synchronized
    fun clear() {
        items.clear()
    }
}
