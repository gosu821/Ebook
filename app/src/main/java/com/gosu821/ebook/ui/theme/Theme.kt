package com.gosu821.ebook.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.gosu821.ebook.R

object N {
    val Black = Color(0xFF000000)
    val White = Color(0xFFFFFFFF)
    val Grey = Color(0xFF8A8A8A)
    val Line = Color(0xFF2A2A2A)
    val Red = Color(0xFFD71921)
}

val Doto = FontFamily(Font(R.font.doto, FontWeight.Bold))
val SpaceMono = FontFamily(Font(R.font.space_mono), Font(R.font.space_mono_bold, FontWeight.Bold))
val Inter = FontFamily(Font(R.font.inter))

/** True when [text] has only ASCII characters, i.e. the dot-matrix font can render it. */
fun isAsciiLabel(text: String): Boolean = text.all { it.code < 128 }

private val typography = Typography(
    bodyLarge = TextStyle(fontFamily = Inter, fontSize = 16.sp, lineHeight = 24.sp, color = N.White),
    bodyMedium = TextStyle(fontFamily = Inter, fontSize = 15.sp, lineHeight = 22.sp, color = N.White),
    bodySmall = TextStyle(fontFamily = Inter, fontSize = 13.sp, lineHeight = 18.sp, color = N.Grey),
    labelSmall = TextStyle(fontFamily = SpaceMono, fontSize = 11.sp, letterSpacing = 2.sp, color = N.Grey),
    labelMedium = TextStyle(fontFamily = SpaceMono, fontSize = 12.sp, letterSpacing = 1.5.sp, color = N.White),
    titleMedium = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 24.sp, color = N.White),
)

@Composable
fun XauTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = N.White, onPrimary = N.Black,
            secondary = N.Grey, background = N.Black, onBackground = N.White,
            surface = N.Black, onSurface = N.White, surfaceVariant = N.Black, onSurfaceVariant = N.Grey,
            error = N.Red, outline = N.Line,
        ),
        typography = typography,
        content = content,
    )
}
