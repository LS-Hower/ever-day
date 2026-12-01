package app.nanahower.everday.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.time.format.DateTimeFormatter

internal object DateStyles {
    val DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy 年 M 月 d 日")
}

@Composable
internal fun DailyImage(image: ImageBitmap?, size: Dp = 200.dp) {
    val shape = RoundedCornerShape(14.dp)
    if (image == null) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
        )
    } else {
        Image(
            bitmap = image,
            contentDescription = "每日图片",
            modifier = Modifier.size(size).clip(shape),
            contentScale = ContentScale.Crop,
        )
    }
}
