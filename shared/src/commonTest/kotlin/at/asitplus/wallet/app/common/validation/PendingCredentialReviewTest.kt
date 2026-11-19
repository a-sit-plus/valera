package at.asitplus.wallet.app.common.validation

import at.asitplus.wallet.app.common.SigningUiCallbacks
import at.asitplus.wallet.app.common.keys.HolderKeyHandle
import at.asitplus.wallet.app.common.keys.HolderKeyManager
import at.asitplus.wallet.app.common.keys.InMemoryHolderKeyFactory
import at.asitplus.wallet.app.common.keys.PersistentHolderKeyRegistry
import at.asitplus.wallet.app.common.keys.holderKeyThumbprint
import at.asitplus.wallet.lib.agent.EphemeralKeyWithoutCert
import at.asitplus.wallet.lib.agent.HolderAgent
import at.asitplus.wallet.lib.data.ConstantIndex
import data.storage.DummyDataStoreService
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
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
        val stored = mutableListOf<PendingCredentialReview.Entry>()

        assertFailsWith<IllegalStateException> {
            review.keep {
                check(it != second) { "Storing failed" }
                stored.add(it)
            }
        }

        assertEquals(listOf(first), stored)
        assertEquals(listOf(second, third), review.entries.value)

        assertEquals(2, review.keep { stored.add(it) })

        assertEquals(listOf(first, second, third), stored)
        assertEquals(emptyList(), review.entries.value)
    }

    @Test
    fun expiresReviewAtTheHolderKeysCleanupBoundary() = runTest {
        val dataStore = DummyDataStoreService()
        val factory = InMemoryHolderKeyFactory()
        val registry = PersistentHolderKeyRegistry(dataStore)
        val manager = HolderKeyManager(registry, factory, SigningUiCallbacks(), dataStore)
        val now = Instant.fromEpochSeconds(10_000)
        var currentTime = now
        val clock = object : Clock {
            override fun now() = currentTime
        }
        val key = factory.create("holder-review").publicKey
        registry.put(HolderKeyHandle.Platform("holder-review", key.holderKeyThumbprint, now - 30.minutes))
        val review = PendingCredentialReview(manager, this, clock)
        val entry = entry("review").copy(holderKeyThumbprint = key.holderKeyThumbprint)

        review.replace(listOf(entry))
        assertEquals(now + 30.minutes, review.entries.value.single().expiresAt)

        currentTime = now + 31.minutes
        review.expire()
        assertEquals(emptyList(), review.entries.value)
        review.clear()
    }

}
