package at.asitplus.wallet.app.android

import android.nfc.cardemulation.HostApduService
import android.os.Bundle
import at.asitplus.catchingUnwrapped
import at.asitplus.wallet.app.common.presentation.NfcTransferState
import org.multipaz.mdoc.transport.NfcTransportMdoc
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.multipaz.nfc.CommandApdu

// Based on the identity-credential sample code
// https://github.com/openwallet-foundation-labs/identity-credential/tree/main/samples/testapp
class NfcDataRetrievalService: HostApduService() {
    private val responseScope = CoroutineScope(
        SupervisorJob() + Dispatchers.Default +
                CoroutineExceptionHandler { _, e -> Napier.e("NfcDataRetrievalService: Failed to process APDU", e) }
    )

    /** The command being processed, which deactivation cancels, as Multipaz's NfcApduService does. */
    @Volatile
    private var currentCommandJob: Job? = null

    override fun processCommandApdu(commandApdu: ByteArray, extras: Bundle?): ByteArray? {
        val command = catchingUnwrapped { CommandApdu.decode(commandApdu) }
            .onSuccess { command ->
                Napier.i(
                    "NfcDataRetrievalService: APDU cla=${command.cla}, ins=${command.ins}, " +
                            "p1=${command.p1}, p2=${command.p2}, payload=${command.payload.size}, le=${command.le}"
                )
            }
            .onFailure {
                Napier.w("NfcDataRetrievalService: Could not decode APDU of ${commandApdu.size} bytes", it)
            }
            .getOrNull() ?: return null
        currentCommandJob = responseScope.launch {
            val responseApdu = NfcTransportMdoc.processCommandApdu(command).encode()
            Napier.i("NfcDataRetrievalService: Sending response APDU bytes=${responseApdu.size}")
            sendResponseApdu(responseApdu)
        }
        return null
    }

    override fun onDeactivated(reason: Int) {
        Napier.i( "NfcDataRetrievalService: Deactivation event received because of $reason")
        currentCommandJob?.cancel()
        currentCommandJob = null
        // Starts right away and is not cancelled, as onDestroy may cancel the scope right after deactivation
        responseScope.launch(start = CoroutineStart.UNDISPATCHED) {
            withContext(NonCancellable + Dispatchers.Default) { NfcTransportMdoc.onDeactivated() }
        }
        NfcTransferState.holderNfcDataTransferActive.value = false
        NfcTransferState.nfcDataTransferActive.value = false
    }

    override fun onDestroy() {
        responseScope.cancel()
        super.onDestroy()
    }
}
