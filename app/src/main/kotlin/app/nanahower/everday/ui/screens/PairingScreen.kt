package app.nanahower.everday.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.nanahower.everday.ui.PairingUiState

@Composable
fun PairingScreen(
    state: PairingUiState,
    onBack: () -> Unit,
    onScan: () -> Unit,
    onPickFromGallery: () -> Unit,
    onExportIdentity: () -> Unit,
    onImportIdentity: () -> Unit,
    onUnpair: () -> Unit,
) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onBack) { Text("返回") }
                Text(text = "配对", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.size(48.dp))
            }

            Spacer(Modifier.height(16.dp))
            Text(
                text = "让对方扫描这个二维码",
                style = MaterialTheme.typography.bodyLarge,
            )

            Spacer(Modifier.height(12.dp))
            val qr = state.qr
            if (qr == null) {
                Box(
                    modifier = Modifier
                        .size(220.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                )
            } else {
                Image(
                    bitmap = qr,
                    contentDescription = "我的配对码",
                    modifier = Modifier.size(220.dp).clip(RoundedCornerShape(14.dp)),
                    contentScale = ContentScale.Fit,
                )
            }

            Spacer(Modifier.height(8.dp))
            Text(text = "我的设备标识 ${state.deviceId}", style = MaterialTheme.typography.labelSmall)

            Spacer(Modifier.height(16.dp))
            Text(
                text = "扫完之后，再扫描对方的二维码（或交换身份包），双方才能互相看到。",
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = onScan) { Text("扫描对方") }
                OutlinedButton(onClick = onPickFromGallery) { Text("从相册选择") }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = onExportIdentity) { Text("导出身份包") }
                OutlinedButton(onClick = onImportIdentity) { Text("导入身份包") }
            }

            Spacer(Modifier.height(20.dp))
            Text(
                text = state.peerDeviceId?.let { "已配对：$it" } ?: "还没有配对",
                style = MaterialTheme.typography.bodyMedium,
            )
            if (state.peerDeviceId != null) {
                TextButton(onClick = onUnpair) { Text("解除配对") }
            }

            state.message?.let { message ->
                Spacer(Modifier.height(12.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
