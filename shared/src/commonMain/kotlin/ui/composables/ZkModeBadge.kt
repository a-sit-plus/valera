package ui.composables

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import at.asitplus.valera.resources.Res
import at.asitplus.valera.resources.zk_mode_badge_plain
import at.asitplus.valera.resources.zk_mode_badge_zk_required
import at.asitplus.valera.resources.zk_mode_badge_zk_with_plain_fallback
import at.asitplus.valera.resources.zk_mode_banner_zk_required
import at.asitplus.valera.resources.zk_mode_banner_zk_with_plain_fallback
import at.asitplus.wallet.app.common.ZkMode
import org.jetbrains.compose.resources.stringResource
import ui.theme.LocalExtendedColors

/** Tells the user whether the verifier asks for a plain mdoc or a zero-knowledge proof. */
@Composable
internal fun ZkModeBadge(zkMode: ZkMode, modifier: Modifier = Modifier) {
    if (zkMode == ZkMode.UNKNOWN) return
    val text = stringResource(
        when (zkMode) {
            ZkMode.UNKNOWN, ZkMode.PLAIN -> Res.string.zk_mode_badge_plain
            ZkMode.ZK_WITH_PLAIN_FALLBACK -> Res.string.zk_mode_badge_zk_with_plain_fallback
            ZkMode.ZK_REQUIRED -> Res.string.zk_mode_badge_zk_required
        }
    )
    Surface(
        shape = MaterialTheme.shapes.small,
        color = when (zkMode) {
            ZkMode.PLAIN -> MaterialTheme.colorScheme.tertiaryContainer
            ZkMode.ZK_REQUIRED -> LocalExtendedColors.current.successContainer
            else -> MaterialTheme.colorScheme.surfaceVariant
        },
        contentColor = when (zkMode) {
            ZkMode.PLAIN -> MaterialTheme.colorScheme.onTertiaryContainer
            ZkMode.ZK_REQUIRED -> LocalExtendedColors.current.onSuccessContainer
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        modifier = modifier,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

/**
 * Highlights, inside the card of a credential the user is about to send, that the verifier receives a zero-knowledge
 * proof about it; a plain mdoc, the usual case, is not marked.
 */
@Composable
internal fun ZkModeBanner(zkMode: ZkMode, modifier: Modifier = Modifier) {
    val text = when (zkMode) {
        ZkMode.UNKNOWN, ZkMode.PLAIN -> return
        ZkMode.ZK_WITH_PLAIN_FALLBACK -> Res.string.zk_mode_banner_zk_with_plain_fallback
        ZkMode.ZK_REQUIRED -> Res.string.zk_mode_banner_zk_required
    }
    val contentColor = LocalExtendedColors.current.onSuccessContainer
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(LocalExtendedColors.current.successContainer)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Filled.Lock,
            contentDescription = null,
            tint = contentColor,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = stringResource(text),
            color = contentColor,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
