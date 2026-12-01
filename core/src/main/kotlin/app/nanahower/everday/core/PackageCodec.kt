package app.nanahower.everday.core

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.JsonSyntaxException
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeParseException

/**
 * 数据包的编解码与硬校验（规范 §3、§4、§7.1、§8）。
 *
 * 解析必须是纯数据解析：不执行任何内容，不按字段做路径或命令处理。
 */
object PackageCodec {

    const val FORMAT = "everday-data-package"
    const val FORMAT_VERSION = 1
    const val MAX_BYTES = 20 * 1024 * 1024
    const val MAX_RECORDS = 200_000

    private val prettyGson: Gson = GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create()
    private val compactGson: Gson = GsonBuilder().disableHtmlEscaping().create()

    private val DEVICE_ID = Regex("^[a-z0-9-]{6,32}$")
    private val DATE = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    private val TIMESTAMP = Regex("^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}Z$")

    fun encode(pkg: DataPackage): String = prettyGson.toJson(toJson(pkg))

    fun decode(text: String): DataPackage {
        if (text.toByteArray(Charsets.UTF_8).size > MAX_BYTES) {
            throw PackageFormatException("数据包超过 20 MB 上限")
        }

        val root = try {
            JsonParser.parseString(text)
        } catch (e: JsonSyntaxException) {
            throw PackageFormatException("不是合法的 JSON：${e.message}")
        }
        val obj = requireObject(root, "数据包")

        val format = requireString(obj, "format")
        if (format != FORMAT) throw PackageFormatException("format 必须是 $FORMAT，实际为 $format")

        val version = requireInt(obj, "formatVersion")
        if (version > FORMAT_VERSION) {
            throw PackageFormatException("数据包版本 $version 高于本应用支持的 $FORMAT_VERSION，请升级应用")
        }
        if (version < 1) throw PackageFormatException("formatVersion 必须 >= 1")

        val generatedAt = parseInstant(requireString(obj, "generatedAt"), "generatedAt")

        val generatorObj = requireObject(obj.get("generator"), "generator")
        val generator = Generator(
            app = requireString(generatorObj, "app"),
            appVersion = requireString(generatorObj, "appVersion"),
        )

        val deviceId = requireString(obj, "deviceId")
        if (!DEVICE_ID.matches(deviceId)) throw PackageFormatException("deviceId 不合法：$deviceId")

        val scopeWire = requireString(obj, "scope")
        val scope = Scope.fromWire(scopeWire)
            ?: throw PackageFormatException("scope 必须是 full 或 incremental，实际为 $scopeWire")

        val algorithms = obj.get("algorithms")?.let { parseAlgorithms(it) } ?: emptyMap()

        val recordsElement = obj.get("records") ?: throw PackageFormatException("缺少字段 records")
        val recordsArray = requireArray(recordsElement, "records")
        if (recordsArray.size() > MAX_RECORDS) {
            throw PackageFormatException("记录数超过 $MAX_RECORDS 条上限")
        }
        val records = recordsArray.mapIndexed { index, element -> parseRecord(element, index) }

        return DataPackage(
            generatedAt = generatedAt,
            generator = generator,
            deviceId = deviceId,
            scope = scope,
            algorithms = algorithms,
            records = records,
            formatVersion = version,
        )
    }

    /** 记录的全序比较基准：字段名升序、无空白，保证两端得出同一字符串。 */
    fun canonical(record: Record): String {
        val obj = JsonObject()
        obj.addProperty("checkedAt", record.checkedAt.toString())
        obj.addProperty("date", record.date.toString())
        obj.addProperty("resetOffsetMinutes", record.resetOffsetMinutes)
        obj.addProperty("tzOffsetMinutes", record.tzOffsetMinutes)
        obj.addProperty("user", record.user)
        return compactGson.toJson(obj)
    }

    private fun toJson(pkg: DataPackage): JsonObject {
        val obj = JsonObject()
        obj.addProperty("format", FORMAT)
        obj.addProperty("formatVersion", pkg.formatVersion)
        obj.addProperty("generatedAt", pkg.generatedAt.toString())
        obj.add("generator", JsonObject().apply {
            addProperty("app", pkg.generator.app)
            addProperty("appVersion", pkg.generator.appVersion)
        })
        obj.addProperty("deviceId", pkg.deviceId)
        obj.addProperty("scope", pkg.scope.wire)
        if (pkg.algorithms.isNotEmpty()) {
            obj.add("algorithms", JsonObject().apply {
                pkg.algorithms.toSortedMap().forEach { (key, value) -> addProperty(key, value) }
            })
        }
        obj.add("records", JsonArray().apply {
            pkg.records.forEach { record ->
                add(JsonObject().apply {
                    addProperty("user", record.user)
                    addProperty("date", record.date.toString())
                    addProperty("checkedAt", record.checkedAt.toString())
                    addProperty("tzOffsetMinutes", record.tzOffsetMinutes)
                    addProperty("resetOffsetMinutes", record.resetOffsetMinutes)
                })
            }
        })
        return obj
    }

    private fun parseRecord(element: JsonElement, index: Int): Record {
        val obj = requireObject(element, "records[$index]")

        val user = requireString(obj, "user", index)
        if (!DEVICE_ID.matches(user)) throw PackageFormatException("records[$index].user 不合法：$user")

        val dateText = requireString(obj, "date", index)
        if (!DATE.matches(dateText)) throw PackageFormatException("records[$index].date 格式不是 YYYY-MM-DD")
        val date = try {
            LocalDate.parse(dateText)
        } catch (e: DateTimeParseException) {
            throw PackageFormatException("records[$index].date 不是合法日期：$dateText")
        }

        val checkedAt = parseInstant(requireString(obj, "checkedAt", index), "records[$index].checkedAt")

        val tz = requireInt(obj, "tzOffsetMinutes", index)
        if (tz !in -720..840) throw PackageFormatException("records[$index].tzOffsetMinutes 越界：$tz")

        val reset = requireInt(obj, "resetOffsetMinutes", index)
        if (reset !in 0..1439) throw PackageFormatException("records[$index].resetOffsetMinutes 越界：$reset")

        return Record(user = user, date = date, checkedAt = checkedAt, tzOffsetMinutes = tz, resetOffsetMinutes = reset)
    }

    private fun parseAlgorithms(element: JsonElement): Map<String, Int> {
        val obj = requireObject(element, "algorithms")
        val result = LinkedHashMap<String, Int>()
        obj.entrySet().forEach { (key, value) ->
            val number = value.asIntOrNull()
                ?: throw PackageFormatException("algorithms.$key 必须是整数")
            if (number < 1) throw PackageFormatException("algorithms.$key 必须 >= 1")
            result[key] = number
        }
        return result
    }

    private fun parseInstant(text: String, field: String): Instant {
        if (!TIMESTAMP.matches(text)) {
            throw PackageFormatException("$field 必须是形如 2026-12-01T11:30:00Z 的 UTC 时刻")
        }
        return try {
            Instant.parse(text)
        } catch (e: DateTimeParseException) {
            throw PackageFormatException("$field 不是合法时刻：$text")
        }
    }

    private fun requireObject(element: JsonElement?, field: String): JsonObject {
        if (element == null || !element.isJsonObject) throw PackageFormatException("$field 必须是对象")
        return element.asJsonObject
    }

    private fun requireArray(element: JsonElement, field: String): JsonArray {
        if (!element.isJsonArray) throw PackageFormatException("$field 必须是数组")
        return element.asJsonArray
    }

    private fun requireString(obj: JsonObject, field: String, index: Int? = null): String {
        val where = if (index == null) "" else "records[$index]."
        val element = obj.get(field)
        if (element == null || !element.isJsonPrimitive || !element.asJsonPrimitive.isString) {
            throw PackageFormatException("${where}$field 必须是字符串")
        }
        return element.asString
    }

    private fun requireInt(obj: JsonObject, field: String, index: Int? = null): Int {
        val where = if (index == null) "" else "records[$index]."
        return obj.get(field).asIntOrNull()
            ?: throw PackageFormatException("${where}$field 必须是整数")
    }

    private fun JsonElement?.asIntOrNull(): Int? {
        val primitive = this?.takeIf { it.isJsonPrimitive }?.asJsonPrimitive ?: return null
        if (!primitive.isNumber) return null
        val asString = primitive.asString
        return asString.toIntOrNull()
    }
}
