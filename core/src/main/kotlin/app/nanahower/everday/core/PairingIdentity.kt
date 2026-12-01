package app.nanahower.everday.core

import java.time.Instant

/**
 * 配对身份（需求 §4.3）：一段可以放进二维码或身份包的最小信息。
 *
 * 只有设备标识是必须的；版本与生成时间用于兼容与排障。
 */
data class PairingIdentity(
    val deviceId: String,
    val appVersion: String,
    val createdAt: Instant,
)

class PairingFormatException(message: String) : Exception(message)

object PairingIdentityCodec {

    const val FORMAT = "everday-identity"
    const val FORMAT_VERSION = 1

    private val DEVICE_ID = Regex("^[a-z0-9-]{6,32}$")

    fun encode(identity: PairingIdentity): String = buildString {
        append("{\"format\":\"").append(FORMAT).append("\",")
        append("\"formatVersion\":").append(FORMAT_VERSION).append(',')
        append("\"deviceId\":\"").append(identity.deviceId).append("\",")
        append("\"appVersion\":\"").append(identity.appVersion).append("\",")
        append("\"createdAt\":\"").append(identity.createdAt.toString()).append("\"}")
    }

    fun decode(text: String): PairingIdentity {
        val trimmed = text.trim()
        if (!trimmed.startsWith("{")) throw PairingFormatException("不是配对码")

        val fields = parseFlatObject(trimmed)

        val format = fields["format"] ?: throw PairingFormatException("缺少 format")
        if (format != FORMAT) throw PairingFormatException("不是 ever-day 的配对码")

        val version = fields["formatVersion"]?.toIntOrNull()
            ?: throw PairingFormatException("缺少 formatVersion")
        if (version > FORMAT_VERSION) throw PairingFormatException("配对码版本过高，请升级应用")

        val deviceId = fields["deviceId"] ?: throw PairingFormatException("缺少 deviceId")
        if (!DEVICE_ID.matches(deviceId)) throw PairingFormatException("deviceId 不合法")

        val appVersion = fields["appVersion"] ?: "0.0.0"

        val createdAt = fields["createdAt"]?.let {
            runCatching { Instant.parse(it) }.getOrNull()
        } ?: Instant.EPOCH

        return PairingIdentity(deviceId = deviceId, appVersion = appVersion, createdAt = createdAt)
    }

    /** 只解析平铺的 `"key": value` 对象，够用且不引入 JSON 依赖。 */
    private fun parseFlatObject(text: String): Map<String, String> {
        val body = text.removePrefix("{").removeSuffix("}")
        val result = LinkedHashMap<String, String>()
        val pattern = Regex("\"([A-Za-z0-9_]+)\"\\s*:\\s*(\"([^\"]*)\"|-?\\d+)")
        pattern.findAll(body).forEach { match ->
            val key = match.groupValues[1]
            val raw = match.groupValues[2]
            val stringValue = match.groupValues[3]
            result[key] = if (raw.startsWith("\"")) stringValue else raw
        }
        if (result.isEmpty()) throw PairingFormatException("配对码内容为空")
        return result
    }
}
