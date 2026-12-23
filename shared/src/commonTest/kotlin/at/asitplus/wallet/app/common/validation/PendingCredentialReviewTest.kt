package at.asitplus.wallet.app.common.validation

import at.asitplus.wallet.app.common.SigningUiCallbacks
import at.asitplus.wallet.app.common.keys.HolderKeyCleanup
import at.asitplus.wallet.app.common.keys.HolderKeyManager
import at.asitplus.wallet.app.common.keys.InMemoryHolderKeyFactory
import at.asitplus.wallet.app.common.keys.PersistentHolderKeyRegistry
import at.asitplus.wallet.lib.agent.EphemeralKeyWithoutCert
import at.asitplus.wallet.lib.agent.HolderAgent
import at.asitplus.wallet.lib.data.ConstantIndex
import data.storage.DummyDataStoreService
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class PendingCredentialReviewTest {
    private val holder = HolderAgent(EphemeralKeyWithoutCert())

    private fun entry(name: String): PendingCredentialReview.Entry {
        val prepared = holder.rejectUndecodable(IllegalArgumentException(name), ValidationPolicies.issuance)
        return PendingCredentialReview.Entry(
            prepared = prepared,
            scheme = ConstantIndex.AtomicAttribute2023,
            outcome = prepared.validation.report.toUi(),
        )
    }

    @Test
    fun keepingAgainAfterAFailureStoresOnlyTheEntriesNotStoredYet() = runTest {
        val dataStore = DummyDataStoreService()
        val manager = HolderKeyManager(
            PersistentHolderKeyRegistry(dataStore),
            InMemoryHolderKeyFactory(),
            SigningUiCallbacks(),
            dataStore,
        )
        val review = PendingCredentialReview(manager, this)
        val (first, second, third) = listOf(entry("first"), entry("second"), entry("third"))
        review.replace(listOf(first, second, third))
        // `replace` copies each entry with its expiry, so the entries under review are not equal to the ones created
        // here; they are told apart by their prepared credential
        val stored = mutableListOf<PendingCredentialReview.Entry>()

        assertFailsWith<IllegalStateException> {
            review.keep {
                check(it.prepared !== second.prepared) { "Storing failed" }
                stored.add(it)
            }
        }

        assertEquals(listOf(first.prepared), stored.map { it.prepared })
        assertEquals(listOf(second.prepared, third.prepared), review.entries.value.map { it.prepared })

        assertEquals(2, review.keep { stored.add(it) })

        assertEquals(listOf(first.prepared, second.prepared, third.prepared), stored.map { it.prepared })
        assertEquals(emptyList(), review.entries.value)
    }

    @Test
    fun expiresUnboundReviewAfterTheCleanupGracePeriod() = runTest {
        val dataStore = DummyDataStoreService()
        val manager = HolderKeyManager(
            PersistentHolderKeyRegistry(dataStore),
            InMemoryHolderKeyFactory(),
            SigningUiCallbacks(),
            dataStore,
        )
        val now = Instant.fromEpochSeconds(10_000)
        var currentTime = now
        val clock = object : Clock {
            override fun now() = currentTime
        }
        val review = PendingCredentialReview(manager, this, clock)
        val entry = entry("review")

        review.replace(listOf(entry))
        assertEquals(now + HolderKeyCleanup.DEFAULT_GRACE_PERIOD, review.entries.value.single().expiresAt)

        currentTime = now + HolderKeyCleanup.DEFAULT_GRACE_PERIOD + 1.seconds
        review.expire()
        assertEquals(emptyList(), review.entries.value)
        review.clear()
    }

}
