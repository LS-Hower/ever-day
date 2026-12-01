package app.nanahower.everday.ui

import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.nanahower.everday.AppContainer
import app.nanahower.everday.BuildConfig
import app.nanahower.everday.core.PairingFormatException
import app.nanahower.everday.core.PairingIdentity
import app.nanahower.everday.core.PairingIdentityCodec
import app.nanahower.everday.data.PackageFileIo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Instant

data class PairingUiState(
    val deviceId: String = "",
    val identityText: String = "",
    val qr: ImageBitmap? = null,
    val peerDeviceId: String? = null,
    val message: String? = null,
)

class PairingViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(PairingUiState())
    val state: StateFlow<PairingUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        val deviceId = container.settings.deviceId
        val identity = PairingIdentityCodec.encode(
            PairingIdentity(
                deviceId = deviceId,
                appVersion = BuildConfig.VERSION_NAME,
                createdAt = Instant.now(),
            ),
        )

        _state.value = PairingUiState(
            deviceId = deviceId,
            identityText = identity,
            qr = _state.value.qr.takeIf { _state.value.identityText == identity },
            peerDeviceId = container.settings.peerDeviceId,
            message = _state.value.message,
        )

        viewModelScope.launch(Dispatchers.Default) {
            val qr = QrCode.render(identity)
            if (_state.value.identityText == identity) {
                _state.value = _state.value.copy(qr = qr)
            }
        }
    }

    /** 扫描结果或身份包内容都走这里。 */
    fun pairWith(text: String?) {
        if (text.isNullOrBlank()) {
            _state.value = _state.value.copy(message = "没有读到配对码")
            return
        }

        viewModelScope.launch(Dispatchers.IO) {
            val message = runCatching {
                val identity = PairingIdentityCodec.decode(text)
                when {
                    identity.deviceId == container.settings.deviceId ->
                        "这是你自己的配对码，请扫描对方的"
                    identity.deviceId == container.settings.peerDeviceId ->
                        "已经和这台设备配对了"
                    else -> {
                        container.settings.peerDeviceId = identity.deviceId
                        "已和 ${identity.deviceId} 配对。记得让对方也扫你的码，这样双方都能看到对方。"
                    }
                }
            }.getOrElse { error ->
                if (error is PairingFormatException) error.message ?: "配对码无法识别"
                else "配对失败：${error.message ?: "未知错误"}"
            }

            _state.value = _state.value.copy(peerDeviceId = container.settings.peerDeviceId, message = message)
        }
    }

    fun unpair() {
        container.settings.peerDeviceId = null
        _state.value = _state.value.copy(peerDeviceId = null, message = "已解除配对")
    }

    fun exportIdentityTo(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val message = runCatching {
                PackageFileIo.write(container.applicationContext, uri, _state.value.identityText)
                "已导出身份包"
            }.getOrElse { "导出失败：${it.message ?: "未知错误"}" }
            _state.value = _state.value.copy(message = message)
        }
    }

    fun importIdentityFrom(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val text = runCatching { PackageFileIo.read(container.applicationContext, uri) }.getOrNull()
            if (text == null) {
                _state.value = _state.value.copy(message = "读取文件失败")
                return@launch
            }
            pairWith(text)
        }
    }

    /** 从相册里的截图识别配对码。 */
    fun pairFromImage(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val text = runCatching { QrDecoder.decode(container.applicationContext, uri) }.getOrNull()
            if (text.isNullOrBlank()) {
                _state.value = _state.value.copy(message = "这张图片里没有找到配对码")
                return@launch
            }
            pairWith(text)
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            PairingViewModel(container) as T
    }
}
