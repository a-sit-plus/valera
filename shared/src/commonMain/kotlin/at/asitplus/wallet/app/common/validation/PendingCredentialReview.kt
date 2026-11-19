package at.asitplus.wallet.app.common.validation

import at.asitplus.wallet.app.common.keys.HolderKeyCleanup
import at.asitplus.wallet.app.common.keys.HolderKeyManager
import at.asitplus.wallet.app.common.keys.holderKeyThumbprint
import at.asitplus.wallet.lib.agent.PreparedCredentialStorage
import at.asitplus.wallet.lib.agent.SubjectCredentialStore
import at.asitplus.wallet.lib.data.CredentialScheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Issued credentials that have been rejected under [ValidationPolicies.issuance] for reasons the user may tolerate,
 * e.g. an untrusted issuer or claims the issuer left out, which are kept in memory, never persisted, until the user
 * decides to store or discard them. Session-scoped, so that they do not outlive the session they have been issued in.
 * Each entry expires when its holder key's one-hour cleanup grace period ends.
 */
class PendingCredentialReview(
    private val holderKeyManager: HolderKeyManager,
    private val sessionScope: CoroutineScope,
    private val clock: Clock = Clock.System,
    private val gracePeriod: kotlin.time.Duration = HolderKeyCleanup.DEFAULT_GRACE_PERIOD,
) {
    /**
     * A [prepared] credential with its validation and renewal info, to store it after the user's consent, the [scheme]
     * the wallet requested it as, and the [outcome] of its validation to show.
     */
    data class Entry(
        val prepared: PreparedCredentialStorage,
        val scheme: CredentialScheme,
        val outcome: ValidationOutcomeUi,
        /** End of the holder key's cleanup grace period; set when this entry is added to the review. */
        val expiresAt: Instant? = null,
    ) {
        /** Thumbprint of the key bound to [prepared], or `null` when the credential has no readable holder key. */
        val holderKeyThumbprint: String?
            get() = SubjectCredentialStore.StoreEntry.fromPreparedCredential(prepared).getOrNull()
                ?.holderKey()?.holderKeyThumbprint
    }

    private val _entries = MutableStateFlow<List<Entry>>(emptyList())
    val entries: StateFlow<List<Entry>> = _entries.asStateFlow()
    private var expiryJob: Job? = null

    /** Replaces every entry with [entries], setting expiry from each holder key's creation time. */
    suspend fun replace(entries: List<Entry>) {
        val now = clock.now()
        val scheduled = entries.map { entry ->
            val keyCreatedAt = entry.holderKeyThumbprint?.let { holderKeyManager.createdAt(it) }
            entry.copy(expiresAt = when {
                entry.holderKeyThumbprint == null -> now + gracePeriod
                keyCreatedAt == null -> now
                else -> keyCreatedAt + gracePeriod
            })
        }.filter { it.expiresAt!! > now }
        _entries.value = scheduled
        scheduleExpiry()
    }

    /** Stores each unexpired entry with [store], then removes it. If [store] fails, it stays under review. */
    suspend fun keep(store: suspend (Entry) -> Unit): Int {
        expire()
        val entries = _entries.value
        var stored = 0
        entries.forEach { entry ->
            expire()
            if (entry !in _entries.value) return@forEach
            store(entry)
            _entries.update { current -> current - entry }
            stored++
            scheduleExpiry()
        }
        return stored
    }

    /** Discards all unexpired entries. */
    suspend fun discard() {
        expire()
        _entries.value = emptyList()
        scheduleExpiry()
    }

    /** Removes entries whose key's cleanup grace period has ended. */
    suspend fun expire() {
        val now = clock.now()
        _entries.update { current -> current.filter { it.expiresAt?.let { expiry -> expiry > now } == true } }
        scheduleExpiry()
    }

    /** Drops all entries when the session closes. */
    fun clear() {
        expiryJob?.cancel()
        expiryJob = null
        _entries.value = emptyList()
    }

    private fun scheduleExpiry() {
        expiryJob?.cancel()
        val nextExpiry = _entries.value.mapNotNull { it.expiresAt }.minOrNull() ?: return
        expiryJob = sessionScope.launch {
            val remaining = (nextExpiry - clock.now()).inWholeMilliseconds.coerceAtLeast(0)
            delay(remaining)
            expire()
        }
    }
}
