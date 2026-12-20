package io.horizontalsystems.walletkit.modules.ai

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.horizontalsystems.designkit.theme.ComposeAppTheme
import io.horizontalsystems.designkit.theme.zerekMonoFont
import io.horizontalsystems.walletkit.R

internal val ZerekMono = zerekMonoFont

@Composable
internal fun ZerekMark(modifier: Modifier = Modifier, cornerRadius: Dp = 8.dp) {
    val bitmap = ImageBitmap.imageResource(R.drawable.zerek_brand_icon)
    val painter = remember(bitmap) {
        // The kit's 1024 px preview includes a backdrop around the app icon.
        BitmapPainter(bitmap, srcOffset = IntOffset(157, 157), srcSize = IntSize(710, 710))
    }
    Image(painter = painter, contentDescription = null, modifier = modifier.clip(RoundedCornerShape(cornerRadius)))
}

@Composable
internal fun ZerekAiPanel(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = ComposeAppTheme.colors
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.lawrence)
            .border(1.dp, colors.abraham, shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}
