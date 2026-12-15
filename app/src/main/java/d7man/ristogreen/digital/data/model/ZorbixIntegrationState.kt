package d7man.ristogreen.digital.data.model

sealed class ZorbixIntegrationState {
    data class Present(val url: String) : ZorbixIntegrationState()
    data object NoValue : ZorbixIntegrationState()
    data object Denied : ZorbixIntegrationState()

    // Shown exactly once when the backend rejects (page title becomes REJECT_TITLE): the reject page
    // stays visible with a close ✕; "denied" is persisted immediately so the NEXT launch goes straight
    // to native. Never restored from storage.
    data object RejectOnce : ZorbixIntegrationState()

    companion object {
        const val DENIED_VALUE = "denied"
        fun fromStored(value: String?): ZorbixIntegrationState = when {
            value == null -> NoValue
            value == DENIED_VALUE -> Denied
            else -> Present(value)
        }
    }
}
