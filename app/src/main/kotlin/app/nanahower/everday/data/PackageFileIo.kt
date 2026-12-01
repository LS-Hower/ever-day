package app.nanahower.everday.data

import android.content.Context
import android.net.Uri
import java.io.IOException

/**
 * `.everday` 文件的读写。内容始终是 UTF-8 文本（规范 §2）。
 */
object PackageFileIo {

    fun read(context: Context, uri: Uri): String {
        val stream = context.contentResolver.openInputStream(uri)
            ?: throw IOException("无法打开文件")
        return stream.use { it.readBytes().toString(Charsets.UTF_8) }
    }

    fun write(context: Context, uri: Uri, text: String) {
        val stream = context.contentResolver.openOutputStream(uri)
            ?: throw IOException("无法写入文件")
        stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
    }
}
