package d7man.ristogreen.digital.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.google.android.gms.ads.identifier.AdvertisingIdClient
import com.google.firebase.messaging.FirebaseMessaging
import d7man.ristogreen.digital.data.ZorbixNetworkMonitor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlin.coroutines.resume

class ZorbixIntegrationRepository(
    private val context: Context,
    private val prefs: SharedPreferences,
    private val networkMonitor: ZorbixNetworkMonitor,
) {
    val connectionState: Flow<Boolean> = networkMonitor.connectionState
    fun getStoredUrl(): String? = prefs.getString(KEY_URL, null)
    fun storeValue(value: String) { prefs.edit().putString(KEY_URL, value).apply() }
    fun getLocaleAndTimeZone(): Pair<String, String> =
        Locale.getDefault().toLanguageTag() to TimeZone.getDefault().id

    suspend fun getDeviceId(): String = withContext(Dispatchers.IO) {
        prefs.getString(KEY_DEVICE_ID, null)?.let { return@withContext it }
        val id = try {
            val info = AdvertisingIdClient.getAdvertisingIdInfo(context)
            if (!info.isLimitAdTrackingEnabled && info.id != null) info.id!! else UUID.randomUUID().toString()
        } catch (e: Exception) { UUID.randomUUID().toString() }
        prefs.edit().putString(KEY_DEVICE_ID, id).apply()
        id
    }

    // Retry until a token arrives within the window — on a FRESH install FCM is still registering and the
    // first call can complete empty; a single shot would send an empty fcm_token and lose it permanently.
    // Breaks immediately when a token is already cached (no added delay in the normal case).
    suspend fun getFcmToken(): String = withTimeoutOrNull(10_000L) {
        var token = ""
        while (token.isEmpty()) {
            token = suspendCancellableCoroutine { cont ->
                FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
                    cont.resume(if (task.isSuccessful) task.result ?: "" else "")
                }
            }
            if (token.isNotEmpty()) break
            delay(400)
        }
        token
    } ?: ""

    companion object {
        private const val KEY_URL = "integration_url"
        private const val KEY_DEVICE_ID = "integration_device_id"
    }
}
