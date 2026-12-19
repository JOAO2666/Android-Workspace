package com.androidworkspace.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.os.Build
import android.text.TextPaint
import android.text.TextUtils
import androidx.annotation.FontRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.ContentScale
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.material3.ColorProviders
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.unit.ColorProvider
import com.androidworkspace.R
import com.androidworkspace.ui.theme.ExpressiveDarkColorScheme
import com.androidworkspace.ui.theme.ExpressiveLightColorScheme
import com.androidworkspace.ui.theme.OnSemanticSuccessContainerDark
import com.androidworkspace.ui.theme.OnSemanticSuccessContainerLight
import com.androidworkspace.ui.theme.SemanticSuccessContainerDark
import com.androidworkspace.ui.theme.SemanticSuccessContainerLight
import com.androidworkspace.ui.theme.SemanticSuccessDark
import com.androidworkspace.ui.theme.SemanticSuccessLight
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.ceil

val AgyaGlanceColorProviders = ColorProviders(
    light = ExpressiveLightColorScheme,
    dark = ExpressiveDarkColorScheme
)

@Composable
fun AgyaWidgetTheme(content: @Composable () -> Unit) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        GlanceTheme { content() }
    } else {
        GlanceTheme(colors = AgyaGlanceColorProviders) { content() }
    }
}

data class WidgetStatusColors(
    val accent: ColorProvider,
    val container: ColorProvider,
    val onContainer: ColorProvider
)

object AgyaWidgetColors {
    val widgetShellBg = ColorProvider(
        day = Color(0xFFF7F8FC),
        night = Color(0xFF161821)
    )

    val quotaCardBg = ColorProvider(
        day = Color(0xFFFFFFFF),
        night = Color(0xFF212430)
    )

    val quotaCardBorder = ColorProvider(
        day = Color(0xFFE8ECF4),
        night = Color(0xFF2E3343)
    )

    val heroContainerBg = ColorProvider(
        day = Color(0xFFDDE2FF),
        night = Color(0xFF273154)
    )

    val onHeroContainer = ColorProvider(
        day = Color(0xFF171C4B),
        night = Color(0xFFE7EBFF)
    )

    val onHeroContainerSub = ColorProvider(
        day = Color(0xFF2B315E),
        night = Color(0xFFC5CDF2)
    )

    val titleInk = ColorProvider(
        day = Color(0xFF171C3B),
        night = Color(0xFFEEF0FA)
    )

    val cardLabelInk = ColorProvider(
        day = Color(0xFF2B3048),
        night = Color(0xFFD4D8E8)
    )

    val resetLabelInk = ColorProvider(
        day = Color(0xFF555A72),
        night = Color(0xFF9EA4BA)
    )

    val fiveHourActive = ColorProvider(
        day = Color(0xFF2A58F6),
        night = Color(0xFF7FA6FF)
    )

    val fiveHourTrack = ColorProvider(
        day = Color(0xFFDCE4FF),
        night = Color(0xFF313B5E)
    )

    val weeklyActive = ColorProvider(
        day = Color(0xFF8E30EB),
        night = Color(0xFFC898FF)
    )

    val weeklyTrack = ColorProvider(
        day = Color(0xFFEADCFB),
        night = Color(0xFF423159)
    )

    val refreshIdle = WidgetStatusColors(
        accent = ColorProvider(day = Color(0xFF232844), night = Color(0xFFDCE1FA)),
        container = ColorProvider(day = Color(0xFFEBEEF8), night = Color(0xFF272B3A)),
        onContainer = ColorProvider(day = Color(0xFF232844), night = Color(0xFFDCE1FA))
    )

    val success = WidgetStatusColors(
        accent = ColorProvider(day = SemanticSuccessLight, night = SemanticSuccessDark),
        container = ColorProvider(day = SemanticSuccessContainerLight, night = SemanticSuccessContainerDark),
        onContainer = ColorProvider(day = OnSemanticSuccessContainerLight, night = OnSemanticSuccessContainerDark)
    )

    val warning = WidgetStatusColors(
        accent = ColorProvider(day = Color(0xFF785900), night = Color(0xFFF5BF48)),
        container = ColorProvider(day = Color(0xFFFFDEA6), night = Color(0xFF5B4300)),
        onContainer = ColorProvider(day = Color(0xFF261900), night = Color(0xFFFFDEA6))
    )

    @Composable
    fun primary(): WidgetStatusColors = WidgetStatusColors(
        accent = fiveHourActive,
        container = heroContainerBg,
        onContainer = onHeroContainer
    )

    @Composable
    fun error(): WidgetStatusColors = WidgetStatusColors(
        accent = GlanceTheme.colors.error,
        container = GlanceTheme.colors.errorContainer,
        onContainer = GlanceTheme.colors.onErrorContainer
    )
}

object AgyaWidgetShapes {
    val cardRadius = 16.dp
    val innerCardRadius = 15.dp
    val pillRadius = 100.dp
}

object AgyaWidgetSpacing {
    val outerPaddingCompact = 10.dp
    val outerPaddingStandard = 12.dp
}

@Composable
fun GlanceModifier.agyaWidgetRoot(
    padding: Dp = AgyaWidgetSpacing.outerPaddingStandard,
    backgroundColor: ColorProvider = AgyaWidgetColors.widgetShellBg
): GlanceModifier =
    this.appWidgetBackground()
        .background(backgroundColor)
        .cornerRadius(R.dimen.widget_outer_radius)
        .padding(padding)

/**
 * Renders widget text using the app's custom Product Sans font via a supersampled white
 * alpha-mask Bitmap tinted with Glance [ColorFilter.tint]. Tinting at the RemoteViews layer
 * ensures Day/Night [ColorProvider]s update automatically in the launcher when Dark Mode changes.
 */
@Composable
fun WidgetProductSansText(
    text: String,
    fontSizeSp: Float,
    color: ColorProvider = AgyaWidgetColors.titleInk,
    modifier: GlanceModifier = GlanceModifier,
    @FontRes fontResId: Int = R.font.product_sans_bold,
    contentAlignment: Alignment = Alignment.CenterStart,
    contentDescription: String? = text,
    maxWidthDp: Float? = null,
    tightVertical: Boolean = false
) {
    val glanceContext = LocalContext.current
    val scale = 4f
    val textBitmap = remember(text, fontSizeSp, fontResId, scale, maxWidthDp, tightVertical) {
        renderWidgetCustomFontBitmap(
            context = glanceContext,
            text = text,
            fontResId = fontResId,
            fontSizeSp = fontSizeSp,
            textColorArgb = android.graphics.Color.WHITE,
            scale = scale,
            maxWidthDp = maxWidthDp,
            tightVertical = tightVertical
        )
    }
    val widthDp = (textBitmap.width / scale).dp
    val heightDp = (textBitmap.height / scale).dp

    Box(
        modifier = if (contentDescription != null) {
            modifier.semantics { this.contentDescription = contentDescription }
        } else {
            modifier
        },
        contentAlignment = contentAlignment
    ) {
        Image(
            provider = ImageProvider(textBitmap),
            contentDescription = null,
            colorFilter = ColorFilter.tint(color),
            contentScale = ContentScale.Fit,
            modifier = GlanceModifier
                .width(widthDp)
                .height(heightDp)
        )
    }
}

private fun renderWidgetCustomFontBitmap(
    context: Context,
    text: String,
    @FontRes fontResId: Int,
    fontSizeSp: Float,
    textColorArgb: Int,
    scale: Float = 4f,
    maxWidthDp: Float? = null,
    tightVertical: Boolean = false
): Bitmap {
    val safeScale = scale.coerceAtLeast(1f)
    val safeFontSizeSp = fontSizeSp.coerceAtLeast(1f)
    val typeface = runCatching {
        ResourcesCompat.getFont(context, fontResId)
    }.getOrNull() ?: Typeface.create(
        Typeface.SANS_SERIF,
        if (fontResId == R.font.product_sans_bold) Typeface.BOLD else Typeface.NORMAL
    )

    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textColorArgb
        textSize = safeFontSizeSp * safeScale
        this.typeface = typeface
        isSubpixelText = true
    }
    val padX = ceil(1.5f * safeScale)
    val padY = ceil(1.0f * safeScale)
    val displayText = when {
        text.isEmpty() -> ""
        maxWidthDp != null && maxWidthDp <= 0f -> ""
        maxWidthDp != null -> {
            val availableTextWidthPx = (maxWidthDp * safeScale - padX * 2f).coerceAtLeast(1f)
            TextUtils.ellipsize(text, TextPaint(paint), availableTextWidthPx, TextUtils.TruncateAt.END).toString()
        }
        else -> text
    }
    val fm = paint.fontMetrics
    val textWidth = (ceil(paint.measureText(displayText).toDouble()).toInt() + (padX * 2f).toInt()).coerceAtLeast(1)
    val bounds = if (tightVertical && displayText.isNotEmpty()) {
        Rect().also { paint.getTextBounds(displayText, 0, displayText.length, it) }
    } else {
        null
    }
    val useTightBounds = bounds != null && bounds.height() > 0
    val textHeight = if (useTightBounds) {
        (bounds!!.height() + (padY * 2f).toInt()).coerceAtLeast(1)
    } else {
        (ceil((fm.bottom - fm.top).toDouble()).toInt() + (padY * 2f).toInt()).coerceAtLeast(1)
    }
    val bitmap = Bitmap.createBitmap(textWidth, textHeight, Bitmap.Config.ARGB_8888)
    if (displayText.isNotEmpty()) {
        val canvas = Canvas(bitmap)
        val drawY = if (useTightBounds) {
            (-bounds!!.top).toFloat() + padY
        } else {
            -fm.top + padY
        }
        canvas.drawText(displayText, padX, drawY, paint)
    }
    return bitmap
}

fun formatCompactTokens(tokens: Int): String = formatCompactTokens(tokens.toLong())

fun formatCompactTokens(tokens: Long): String = "${formatCompactCount(tokens)} tok"

fun formatCompactCount(tokens: Long): String {
    val safe = tokens.coerceAtLeast(0L)
    return when {
        safe >= 999_950_000L -> String.format(Locale.US, "%.1fB", safe / 1_000_000_000.0)
        safe >= 999_950L -> String.format(Locale.US, "%.1fM", safe / 1_000_000.0)
        safe >= 1_000L -> String.format(Locale.US, "%.1fk", safe / 1_000.0)
        else -> "$safe"
    }
}

/**
 * Formats daily token counts with up to 2 decimal places at M/B scale (e.g. "1.48M")
 * while keeping compact formatting for k and sub-1000 values.
 */
fun formatWidgetHeroCount(tokens: Long): String {
    val safe = tokens.coerceAtLeast(0L)
    return when {
        safe >= 999_950_000L -> trimTwoDecimalSuffix(safe / 1_000_000_000.0, "B")
        safe >= 999_950L -> trimTwoDecimalSuffix(safe / 1_000_000.0, "M")
        safe >= 1_000L -> String.format(Locale.US, "%.1fk", safe / 1_000.0)
        else -> "$safe"
    }
}

private fun trimTwoDecimalSuffix(value: Double, suffix: String): String {
    val raw = String.format(Locale.US, "%.2f", value)
    val trimmed = if (raw.endsWith("0")) raw.dropLast(1) else raw
    return "$trimmed$suffix"
}

/**
 * Formats reset countdowns matching the redesigned M3E widget cards:
 * e.g. "2h 14m", "4d left", "18m", or "soon".
 */
fun formatWidgetResetLabel(
    resetsAtEpochMs: Long,
    nowMs: Long = System.currentTimeMillis()
): String {
    if (resetsAtEpochMs <= 0L) return ""
    val diffMs = resetsAtEpochMs - nowMs
    if (diffMs <= 0L) return "soon"
    val totalMinutes = diffMs / 60_000L
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return when {
        hours >= 24 -> "${hours / 24}d left"
        hours > 0 -> "${hours}h ${minutes}m"
        else -> "${minutes.coerceAtLeast(1)}m"
    }
}

fun formatLastRefreshedStamp(
    refreshedMs: Long,
    nowMs: Long = System.currentTimeMillis()
): String {
    if (refreshedMs <= 0L) return "Tap Refresh"
    val calNow = Calendar.getInstance().apply { timeInMillis = nowMs }
    val calRef = Calendar.getInstance().apply { timeInMillis = refreshedMs }
    val sameDay = calNow.get(Calendar.YEAR) == calRef.get(Calendar.YEAR) &&
        calNow.get(Calendar.DAY_OF_YEAR) == calRef.get(Calendar.DAY_OF_YEAR)
    return if (sameDay) {
        val timeFmt = DateFormat.getTimeInstance(DateFormat.SHORT, Locale.getDefault())
        "↻ ${timeFmt.format(Date(refreshedMs))}"
    } else {
        val dateFmt = SimpleDateFormat("MMM d", Locale.getDefault())
        "↻ ${dateFmt.format(Date(refreshedMs))}"
    }
}
