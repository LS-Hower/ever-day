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
import kotlin.math.ceil

/**
 * 把当天的打卡情况画成一张可以直接发到聊天软件的图片。
 *
 * 用 Canvas 而不是截图 Compose：尺寸、字体、留白都固定，不依赖屏幕密度。
 * 同时启用了多个图源时，图片按两列排布；画布高度按内容动态计算。
 */
object ShareCard {

    const val WIDTH = 1080

    private const val MARGIN = 72f
    private const val BRAND = 0xFF2E7D5B.toInt()
    private const val PAPER = 0xFFF7F4EE.toInt()
    private const val INK = 0xFF2B2722.toInt()
    private const val MUTED = 0xFF6F6860.toInt()

    private val DATE = DateTimeFormatter.ofPattern("yyyy 年 M 月 d 日")

    data class Item(val label: String, val image: ImageBitmap, val credit: String?)

    fun render(
        date: LocalDate,
        checkedTime: String?,
        recordValue: Int,
        totalCheckedDays: Int,
        items: List<Item>,
        quote: String,
        quoteFrom: String? = null,
    ): Bitmap {
        val contentWidth = WIDTH - MARGIN * 2
        val columns = if (items.size <= 1) 1 else 2
        val gap = 24f
        val cell = if (columns == 1) contentWidth else (contentWidth - gap) / 2
        val labelHeight = 34f
        val rowHeight = cell + labelHeight + 16f
        val rows = maxOf(1, ceil(items.size.toDouble() / columns).toInt())

        val quotePaint = textPaint(40f, INK, Typeface.NORMAL)
        val creditPaint = textPaint(24f, MUTED, Typeface.NORMAL)

        val gridTop = 300f
        val gridBottom = gridTop + rows * rowHeight
        val metricsTop = gridBottom + 56f
        val quoteTop = metricsTop + 46f
        val quoteLines = wrapLines(quote, quotePaint, contentWidth).take(4)
        val fromLine = quoteFrom?.takeIf { it.isNotBlank() }?.let { "—— $it" }
        val fromPaint = textPaint(26f, MUTED, Typeface.NORMAL)
        val fromLines = fromLine?.let { wrapLines(it, fromPaint, contentWidth).take(2) }.orEmpty()
        val creditText = creditText(items)
        val creditTop = quoteTop + quoteLines.size * 58f + fromLines.size * 34f + 40f
        val creditLines = creditText?.let { wrapLines(it, creditPaint, contentWidth).take(3) }.orEmpty()
        val height = (creditTop + creditLines.size * 32f + 72f).toInt()

        val bitmap = Bitmap.createBitmap(WIDTH, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(PAPER)
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), 14f, Paint().apply { color = BRAND })

        canvas.drawText(date.format(DATE), MARGIN, 150f, textPaint(72f, INK, Typeface.NORMAL))
        val status = if (checkedTime != null) "已打卡 · $checkedTime" else "今天还没打卡"
        canvas.drawText(status, MARGIN, 236f, textPaint(56f, INK, Typeface.NORMAL))

        // 图片网格：单图占满一行，多图两列
        val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val labelPaint = textPaint(26f, MUTED, Typeface.NORMAL)
        items.forEachIndexed { index, item ->
            val column = index % columns
            val row = index / columns
            val left = MARGIN + column * (cell + gap)
            val top = gridTop + row * rowHeight
            canvas.drawBitmap(
                item.image.asAndroidBitmap(),
                null,
                RectF(left, top, left + cell, top + cell),
                imagePaint,
            )
            canvas.drawText(
                ellipsize(item.label, labelPaint, cell),
                left,
                top + cell + 28f,
                labelPaint,
            )
        }

        canvas.drawText(
            "打卡记录值 $recordValue · 累计 $totalCheckedDays 天",
            MARGIN,
            metricsTop,
            textPaint(44f, MUTED, Typeface.NORMAL),
        )

        quoteLines.forEachIndexed { index, line ->
            canvas.drawText(line, MARGIN, quoteTop + index * 58f, quotePaint)
        }

        fromLines.forEachIndexed { index, line ->
            canvas.drawText(line, MARGIN, quoteTop + quoteLines.size * 58f + 10f + index * 34f, fromPaint)
        }

        creditLines.forEachIndexed { index, line ->
            canvas.drawText(line, MARGIN, creditTop + index * 32f, creditPaint)
        }

        val footerPaint = textPaint(32f, MUTED, Typeface.NORMAL)
        canvas.drawText("ever-day", MARGIN, creditTop + creditLines.size * 32f + 34f, footerPaint)

        return bitmap
    }

    fun fileName(date: LocalDate): String =
        "ever-day-${date.format(DateTimeFormatter.ofPattern("yyyyMMdd"))}.png"

    /** 多图时把各图源的出处拼成一行，交给折行显示。 */
    private fun creditText(items: List<Item>): String? {
        if (items.isEmpty()) return null
        val parts = items.map { item ->
            val credit = item.credit?.takeIf { it.isNotBlank() }
            if (credit == null) item.label else "${item.label}（$credit）"
        }
        return "图片：" + parts.joinToString("；")
    }

    private fun textPaint(size: Float, color: Int, style: Int): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        textSize = size
        typeface = Typeface.create("sans-serif", style)
    }

    /** 按字符折行；中文没有空格，只能逐字量宽度。最后一行超宽时加省略号。 */
    private fun wrapLines(text: String, paint: Paint, maxWidth: Float): List<String> {
        if (text.isEmpty()) return emptyList()

        val lines = ArrayList<String>()
        var start = 0
        var index = 0
        while (index < text.length) {
            val next = index + 1
            if (paint.measureText(text, start, next) > maxWidth && index > start) {
                lines += text.substring(start, index)
                start = index
            }
            index = next
        }
        if (start < text.length) lines += text.substring(start)
        return lines
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text

        var end = text.length
        while (end > 1 && paint.measureText(text, 0, end) + paint.measureText("…") > maxWidth) {
            end -= 1
        }
        return text.substring(0, end) + "…"
    }
}
