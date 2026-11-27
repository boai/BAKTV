package com.boai.baktv.ui.components

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import com.google.zxing.common.BitMatrix

/** 把 ZXing BitMatrix 转成 Compose 可显示的二维码。 */
@Composable
fun QrPanel(matrix: BitMatrix, modifier: Modifier = Modifier) {
    val bitmap = remember(matrix) {
        val width = matrix.width
        val height = matrix.height
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                pixels[y * width + x] = if (matrix[x, y]) Color.BLACK else Color.WHITE
            }
        }
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, width, 0, 0, width, height)
        }
    }
    Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = "局域网上传二维码",
        modifier = modifier,
    )
}
