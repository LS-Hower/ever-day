package app.nanahower.everday.share

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * 把当天的打卡情况画成一张可以直接发到聊天软件的图片。
 *
 * 用 Canvas 而不是截图 Compose：尺寸、字体、留白都固定，不依赖屏幕密度，
 * 而且不需要把界面渲染到离屏缓冲。
 */
object ShareCard {

    const val WIDTH = 1080
    const val HEIGHT = 1760

    private const val MARGIN = 72f
    private const val BRAND = 0xFF2E7D5B.toInt()
    private const val PAPER = 0xFFF7F4EE.toInt()
    private const val INK = 0xFF2B2722.toInt()
    private const val MUTED = 0xFF6F6860.toInt()

    private val DATE = DateTimeFormatter.ofPattern("yyyy 年 M 月 d 日")

    fun render(
        date: LocalDate,
        checkedTime: String?,
        recordValue: Int,
        totalCheckedDays: Int,
        image: ImageBitmap?,
        quote: String,
        sourceName: String? = null,
        credit: String? = null,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(PAPER)

        // 顶部品牌色条
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), 14f, Paint().apply { color = BRAND })

        val datePaint = textPaint(72f, INK, Typeface.NORMAL)
        canvas.drawText(date.format(DATE), MARGIN, 150f, datePaint)

        val statusPaint = textPaint(56f, INK, Typeface.NORMAL)
        val status = if (checkedTime != null) "已打卡 · $checkedTime" else "今天还没打卡"
        canvas.drawText(status, MARGIN, 236f, statusPaint)

        // 每日图片：正方形，居中
        val imageTop = 300f
        val imageSize = WIDTH - MARGIN * 2
        val imageRect = RectF(MARGIN, imageTop, MARGIN + imageSize, imageTop + imageSize)
        if (image != null) {
            canvas.drawBitmap(
                image.asAndroidBitmap(),
                null,
                imageRect,
                Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG),
            )
        } else {
            canvas.drawRect(imageRect, Paint().apply { color = 0xFFE6E1D8.toInt() })
        }

        // 打卡记录值
        val metricsPaint = textPaint(44f, MUTED, Typeface.NORMAL)
        val metrics = "打卡记录值 $recordValue · 累计 $totalCheckedDays 天"
        canvas.drawText(metrics, MARGIN, imageTop + imageSize + 90f, metricsPaint)

        // 一句话
        val quotePaint = textPaint(40f, INK, Typeface.NORMAL)
        drawWrapped(canvas, quote, quotePaint, MARGIN, imageTop + imageSize + 176f, WIDTH - MARGIN * 2, 58f)

        // 图片出处：必应、维基共享资源都要求标注来源
        val creditText = buildCredit(sourceName, credit)
        if (creditText != null) {
            val creditPaint = textPaint(26f, MUTED, Typeface.NORMAL)
            canvas.drawText(
                ellipsize(creditText, creditPaint, WIDTH - MARGIN * 2),
                MARGIN,
                HEIGHT - 140f,
                creditPaint,
            )
        }

        // 页脚
        val footerPaint = textPaint(32f, MUTED, Typeface.NORMAL)
        canvas.drawText("ever-day", MARGIN, HEIGHT - 64f, footerPaint)

        return bitmap
    }

    private fun buildCredit(sourceName: String?, credit: String?): String? {
        val sourcePart = sourceName?.takeIf { it.isNotBlank() }?.let { "图片：$it" }
        val creditPart = credit?.takeIf { it.isNotBlank() }
        return when {
            sourcePart == null && creditPart == null -> null
            sourcePart == null -> creditPart
            creditPart == null -> sourcePart
            else -> "$sourcePart · $creditPart"
        }
    }

    /** 单行显示，超出宽度时截断并加省略号。 */
    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text

        var end = text.length
        while (end > 1 && paint.measureText(text, 0, end) + paint.measureText("…") > maxWidth) {
            end -= 1
        }
        return text.substring(0, end) + "…"
    }

    fun fileName(date: LocalDate): String =
        "ever-day-${date.format(DateTimeFormatter.ofPattern("yyyyMMdd"))}.png"

    private fun textPaint(size: Float, color: Int, style: Int): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        textSize = size
        typeface = Typeface.create("sans-serif", style)
    }

    /** 按字符折行；中文没有空格，只能逐字量宽度。 */
    private fun drawWrapped(
        canvas: Canvas,
        text: String,
        paint: Paint,
        x: Float,
        startY: Float,
        maxWidth: Float,
        lineHeight: Float,
    ) {
        if (text.isEmpty()) return

        var lineStart = 0
        var y = startY
        var index = 0
        while (index < text.length) {
            val candidateEnd = index + 1
            val width = paint.measureText(text, lineStart, candidateEnd)
            if (width > maxWidth && index > lineStart) {
                canvas.drawText(text, lineStart, index, x, y, paint)
                lineStart = index
                y += lineHeight
            }
            index = candidateEnd
        }
        if (lineStart < text.length) {
            canvas.drawText(text, lineStart, text.length, x, y, paint)
        }
    }
}
