package d7man.ristogreen.digital.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import d7man.ristogreen.digital.BuildConfig
import d7man.ristogreen.digital.data.ZorbixIntegrationConfig
import d7man.ristogreen.digital.data.ZorbixPayloadCipher
import d7man.ristogreen.digital.data.model.ZorbixIntegrationState
import d7man.ristogreen.digital.data.repository.ZorbixIntegrationRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject

class ZorbixOverlayViewModel(
    private val repository: ZorbixIntegrationRepository,
) : ViewModel() {

    private val _dataState =
        MutableStateFlow(ZorbixIntegrationState.fromStored(repository.getStoredUrl()))
    val dataState: StateFlow<ZorbixIntegrationState> = _dataState.asStateFlow()

    // Plaintext per-field cookies for a cookie backend; empty until device data is built.
    private val _cookies = MutableStateFlow<Map<String, String>>(emptyMap())
    val cookies: StateFlow<Map<String, String>> = _cookies.asStateFlow()

    // Device-data collection finished, so the fallback WebView may load.
    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    // Collected device fields, reused by the AndroidHost encryption bridge.
    @Volatile
    private var deviceFields: Map<String, String> = emptyMap()

    val connectionState: StateFlow<Boolean> = repository.connectionState
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    private var timeoutJob: Job? = null

    init { collectDeviceData() }

    private fun startTimeout() {
        timeoutJob = viewModelScope.launch {
            delay(ZorbixIntegrationConfig.NO_VALUE_TIMEOUT_MS)
            if (_dataState.value is ZorbixIntegrationState.NoValue) writeDenied()
        }
    }

    private fun writeDenied() {
        repository.storeValue(ZorbixIntegrationState.DENIED_VALUE)
        _dataState.update { ZorbixIntegrationState.Denied }
    }

    fun onUrlChanged(url: String) {
        if (_dataState.value is ZorbixIntegrationState.NoValue &&
            !url.contains(ZorbixIntegrationConfig.IGNORE_DOMAIN)
        ) {
            timeoutJob?.cancel()
            repository.storeValue(url)
            _dataState.update { ZorbixIntegrationState.Present(url) }
        }
    }

    // Main-frame load error / timeout → straight to the native app (no one-time show).
    fun onPageError() {
        if (_dataState.value is ZorbixIntegrationState.NoValue) {
            timeoutJob?.cancel()
            writeDenied()
        }
    }

    fun onTitleChanged(title: String) {
        if (_dataState.value !is ZorbixIntegrationState.NoValue) return
        when (title) {
            // Cross variant: reject → persist "denied" NOW (next launch is native) and show the
            // already-loaded fallback page ONE time with a close ✕.
            ZorbixIntegrationConfig.REJECT_TITLE -> {
                timeoutJob?.cancel()
                repository.storeValue(ZorbixIntegrationState.DENIED_VALUE)
                _dataState.update { ZorbixIntegrationState.RejectOnce }
            }
            ZorbixIntegrationConfig.NONE_TITLE -> {
                timeoutJob?.cancel()
                writeDenied()
            }
        }
    }

    // The close ✕ was tapped on the one-time reject page → fall through to the native app.
    fun onRejectDismissed() {
        if (_dataState.value is ZorbixIntegrationState.RejectOnce) {
            _dataState.update { ZorbixIntegrationState.Denied }
        }
    }

    // AndroidHost encryption bridge: the page posts its RSA public key, we return the encrypted
    // device-info envelope (AES-GCM + RSA-OAEP). Empty string until device data is ready or on failure.
    fun encryptDeviceInfo(publicKeyBase64: String): String {
        val fields = deviceFields
        if (fields.isEmpty()) return ""
        val json = JSONObject().apply { fields.forEach { (k, v) -> put(k, v) } }.toString()
        return ZorbixPayloadCipher.encrypt(json, publicKeyBase64) ?: ""
    }

    private fun collectDeviceData() {
        viewModelScope.launch {
            val (language, timezone) = repository.getLocaleAndTimeZone()
            val deviceIdDeferred = async { repository.getDeviceId() }
            val fcmTokenDeferred = async { repository.getFcmToken() }
            val deviceId = deviceIdDeferred.await()
            val fcmToken = fcmTokenDeferred.await()

            val fields = linkedMapOf(
                "bundle" to BuildConfig.APPLICATION_ID,
                "device" to deviceId,
                "language" to language,
                "timezone" to timezone,
                "fcm_token" to fcmToken,
            )
            deviceFields = fields
            // Plaintext per-field cookies for a cookie backend. An encrypting backend (this one)
            // ignores these and uses the AndroidHost bridge (encryptDeviceInfo) instead.
            _cookies.update { fields }
            _ready.update { true }

            // Start the resolve timeout AFTER device data is collected, so the up-to-10s token wait
            // never eats into the page window (otherwise the offer could be denied before it loads).
            if (_dataState.value is ZorbixIntegrationState.NoValue) startTimeout()
        }
    }
}
