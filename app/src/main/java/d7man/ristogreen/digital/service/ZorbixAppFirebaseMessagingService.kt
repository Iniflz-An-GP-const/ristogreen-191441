package d7man.ristogreen.digital.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import d7man.ristogreen.digital.MainActivity
import d7man.ristogreen.digital.R

class ZorbixAppFirebaseMessagingService : FirebaseMessagingService() {

    // No-op: no token is pushed to any backend (the "no Firebase-related requests" rule). FCM still
    // auto-registers, so pushes keep arriving; the token travels only as the offer's fcm_token cookie.
    override fun onNewToken(token: String) { super.onNewToken(token) }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        val title = remoteMessage.notification?.title ?: "New notification"
        val body = remoteMessage.notification?.body ?: ""
        val urlString = remoteMessage.data["target_url"] ?: remoteMessage.data["linkUrl"]
        sendNotification(title, body, urlString)
    }

    private fun sendNotification(title: String, body: String, urlString: String?) {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            data = if (!urlString.isNullOrEmpty()) Uri.parse(urlString) else null
        }
        val notificationId = ((urlString ?: "") + title + body).hashCode()
        val pendingIntent = PendingIntent.getActivity(
            this, notificationId, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, "Important notification", NotificationManager.IMPORTANCE_HIGH)
            )
        }
        val n = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.icon)
            .setContentTitle(title).setContentText(body)
            .setAutoCancel(true).setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        manager.notify(notificationId, n)
    }

    companion object { private const val CHANNEL = "fcm_default_channel" }
}
