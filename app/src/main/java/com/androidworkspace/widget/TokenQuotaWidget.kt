package com.androidworkspace.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.unit.ColorProvider
import com.androidworkspace.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class GeminiQuotaWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = GeminiQuotaWidget()
}

class ClaudeQuotaWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ClaudeQuotaWidget()
}

class GeminiQuotaWidget : BaseFamilyQuotaWidget(WidgetModelFamily.GEMINI)

class ClaudeQuotaWidget : BaseFamilyQuotaWidget(WidgetModelFamily.CLAUDE_GPT)

internal enum class WidgetLayoutTier {
    COMPACT_2X2,
    MEDIUM_3X2,
    EXTENDED_4X2
}

internal fun classifyWidgetLayoutTier(size: DpSize): WidgetLayoutTier = when {
    size.width >= 268.dp -> WidgetLayoutTier.EXTENDED_4X2
    size.width >= 185.dp -> WidgetLayoutTier.MEDIUM_3X2
    else -> WidgetLayoutTier.COMPACT_2X2
}

abstract class BaseFamilyQuotaWidget(
    private val family: WidgetModelFamily
) : GlanceAppWidget() {

    companion object {
        private val SIZE_2X2_COMPACT = DpSize(110.dp, 110.dp)
        private val SIZE_2X2_MEDIUM = DpSize(128.dp, 120.dp)
        private val SIZE_2X2_STANDARD = DpSize(148.dp, 140.dp)
        private val SIZE_3X2 = DpSize(190.dp, 120.dp)
        private val SIZE_4X2 = DpSize(272.dp, 120.dp)
    }

    override val sizeMode = SizeMode.Responsive(
        sizes = setOf(
            SIZE_2X2_COMPACT,
            SIZE_2X2_MEDIUM,
            SIZE_2X2_STANDARD,
            SIZE_3X2,
            SIZE_4X2
        )
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initialSnapshot = WidgetStateStore.readSnapshot(context)
        provideContent {
            val liveSnapshot by WidgetStateStore.snapshotFlow.collectAsState()
            val snapshot = liveSnapshot ?: initialSnapshot
            val currentSize = LocalSize.current
            AgyaWidgetTheme {
                RedesignedQuotaWidgetContent(
                    context = context,
                    family = family,
                    snapshot = snapshot,
                    size = currentSize
                )
            }
        }
    }
}

private data class RefreshButtonSpec(
    val iconRes: Int,
    val colors: WidgetStatusColors,
    val semanticDesc: String,
    val action: Action?
)

private data class QuotaMetricModel(
    val percentText: String,
    val resetText: String,
    val fraction: Float,
    val activeColor: ColorProvider,
    val trackColor: ColorProvider,
    val semanticDesc: String
)

@Composable
private fun RedesignedQuotaWidgetContent(
    context: Context,
    family: WidgetModelFamily,
    snapshot: WidgetStateSnapshot,
    size: DpSize
) {
    val tier = classifyWidgetLayoutTier(size)
    val isAuthenticated = snapshot.setupCompleted && snapshot.hasCredentials
    val group = WidgetStateStore.selectQuotaGroupForFamily(
        groups = snapshot.quotaGroups,
        family = family
    )
    val dailyTokens = snapshot.dailyCountersFor(family).totalTokens
    val tokenHeroText = if (isAuthenticated) formatWidgetHeroCount(dailyTokens) else "--"

    val fiveHourWindow = if (isAuthenticated) group?.fiveHour else null
    val weeklyWindow = if (isAuthenticated) group?.weekly else null

    val fiveHourMetric = buildQuotaMetricModel(
        windowLabel = "5h Limit",
        window = fiveHourWindow,
        isAuthenticated = isAuthenticated,
        setupCompleted = snapshot.setupCompleted,
        nominalActive = AgyaWidgetColors.fiveHourActive,
        nominalTrack = AgyaWidgetColors.fiveHourTrack
    )
    val weeklyMetric = buildQuotaMetricModel(
        windowLabel = "Weekly",
        window = weeklyWindow,
        isAuthenticated = isAuthenticated,
        setupCompleted = snapshot.setupCompleted,
        nominalActive = AgyaWidgetColors.weeklyActive,
        nominalTrack = AgyaWidgetColors.weeklyTrack
    )

    val primaryAction = if (isAuthenticated) {
        WidgetDeepLinkRouter.activityAction(context, "/usage")
    } else {
        WidgetDeepLinkRouter.activityAction(context, "/setup")
    }
    val refreshSpec = buildRefreshButtonSpec(
        context = context,
        snapshot = snapshot,
        isAuthenticated = isAuthenticated
    )

    val familyTitle = when (family) {
        WidgetModelFamily.GEMINI -> "Gemini"
        WidgetModelFamily.CLAUDE_GPT -> if (tier == WidgetLayoutTier.MEDIUM_3X2 && size.width < 225.dp) {
            "Claude"
        } else {
            "Claude / GPT"
        }
    }

    when (tier) {
        WidgetLayoutTier.EXTENDED_4X2 -> Extended4x2WidgetLayout(
            title = familyTitle,
            tokenHeroText = tokenHeroText,
            fiveHour = fiveHourMetric,
            weekly = weeklyMetric,
            refreshSpec = refreshSpec,
            primaryAction = primaryAction
        )
        WidgetLayoutTier.MEDIUM_3X2 -> Medium3x2WidgetLayout(
            title = familyTitle,
            tokenHeroText = tokenHeroText,
            fiveHour = fiveHourMetric,
            weekly = weeklyMetric,
            refreshSpec = refreshSpec,
            primaryAction = primaryAction
        )
        WidgetLayoutTier.COMPACT_2X2 -> Compact2x2WidgetLayout(
            family = family,
            size = size,
            tokenHeroText = tokenHeroText,
            fiveHour = fiveHourMetric,
            weekly = weeklyMetric,
            refreshSpec = refreshSpec,
            primaryAction = primaryAction
        )
    }
}

@Composable
private fun Extended4x2WidgetLayout(
    title: String,
    tokenHeroText: String,
    fiveHour: QuotaMetricModel,
    weekly: QuotaMetricModel,
    refreshSpec: RefreshButtonSpec,
    primaryAction: Action
) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .agyaWidgetRoot(padding = AgyaWidgetSpacing.outerPaddingStandard)
            .clickable(primaryAction)
    ) {
        // Header Row: AW Logo + Family Title + Manual Refresh Button
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_widget_aw_mark),
                contentDescription = "Android WorkSpace",
                colorFilter = ColorFilter.tint(AgyaWidgetColors.titleInk),
                contentScale = ContentScale.Fit,
                modifier = GlanceModifier
                    .width(28.dp)
                    .height(16.dp)
            )
            Spacer(GlanceModifier.width(7.dp))
            WidgetProductSansText(
                text = title,
                fontSizeSp = 15f,
                color = AgyaWidgetColors.titleInk,
                fontResId = R.font.product_sans_bold,
                modifier = GlanceModifier.defaultWeight(),
                maxWidthDp = 170f
            )
            Spacer(GlanceModifier.width(8.dp))
            ManualRefreshCircleButton(
                spec = refreshSpec,
                buttonSize = 28.dp,
                iconSize = 15.dp
            )
        }

        Spacer(GlanceModifier.height(8.dp))

        // Main Split Row: Left Tonal Hero Card + Right Stacked Quota Cards
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .defaultWeight(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = GlanceModifier
                    .width(108.dp)
                    .fillMaxHeight()
                    .background(AgyaWidgetColors.heroContainerBg)
                    .cornerRadius(AgyaWidgetShapes.cardRadius)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .semantics { contentDescription = "Daily Tokens: $tokenHeroText" },
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = Alignment.Start
            ) {
                val heroSizeSp = when {
                    tokenHeroText.length <= 5 -> 26f
                    tokenHeroText.length == 6 -> 22f
                    else -> 19f
                }
                WidgetProductSansText(
                    text = tokenHeroText,
                    fontSizeSp = heroSizeSp,
                    color = AgyaWidgetColors.onHeroContainer,
                    fontResId = R.font.product_sans_bold,
                    contentDescription = null,
                    maxWidthDp = 84f
                )
                Spacer(GlanceModifier.height(2.dp))
                WidgetProductSansText(
                    text = "Daily Tokens",
                    fontSizeSp = 11f,
                    color = AgyaWidgetColors.onHeroContainerSub,
                    fontResId = R.font.product_sans_regular,
                    contentDescription = null,
                    maxWidthDp = 84f
                )
            }

            Spacer(GlanceModifier.width(8.dp))

            Column(
                modifier = GlanceModifier
                    .defaultWeight()
                    .fillMaxHeight()
            ) {
                LinearWavyQuotaCard(
                    title = "5h Limit",
                    metric = fiveHour,
                    showReset = true,
                    barWidthDp = 62f,
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight()
                )
                Spacer(GlanceModifier.height(6.dp))
                LinearWavyQuotaCard(
                    title = "Weekly",
                    metric = weekly,
                    showReset = true,
                    barWidthDp = 62f,
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight()
                )
            }
        }
    }
}

@Composable
private fun Medium3x2WidgetLayout(
    title: String,
    tokenHeroText: String,
    fiveHour: QuotaMetricModel,
    weekly: QuotaMetricModel,
    refreshSpec: RefreshButtonSpec,
    primaryAction: Action
) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .agyaWidgetRoot(padding = AgyaWidgetSpacing.outerPaddingCompact)
            .clickable(primaryAction)
    ) {
        // Header Row: AW Logo + Title + Token Pill + Manual Refresh Button
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_widget_aw_mark),
                contentDescription = "Android WorkSpace",
                colorFilter = ColorFilter.tint(AgyaWidgetColors.titleInk),
                contentScale = ContentScale.Fit,
                modifier = GlanceModifier
                    .width(24.dp)
                    .height(14.dp)
            )
            Spacer(GlanceModifier.width(5.dp))
            WidgetProductSansText(
                text = title,
                fontSizeSp = 13.5f,
                color = AgyaWidgetColors.titleInk,
                fontResId = R.font.product_sans_bold,
                modifier = GlanceModifier.defaultWeight(),
                maxWidthDp = 82f
            )
            Spacer(GlanceModifier.width(4.dp))
            Box(
                modifier = GlanceModifier
                    .background(AgyaWidgetColors.heroContainerBg)
                    .cornerRadius(AgyaWidgetShapes.pillRadius)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .semantics { contentDescription = "Daily Tokens: $tokenHeroText" },
                contentAlignment = Alignment.Center
            ) {
                WidgetProductSansText(
                    text = "$tokenHeroText tok",
                    fontSizeSp = 10.5f,
                    color = AgyaWidgetColors.onHeroContainer,
                    fontResId = R.font.product_sans_bold,
                    contentAlignment = Alignment.Center,
                    contentDescription = null,
                    maxWidthDp = 64f
                )
            }
            Spacer(GlanceModifier.width(5.dp))
            ManualRefreshCircleButton(
                spec = refreshSpec,
                buttonSize = 25.dp,
                iconSize = 13.5.dp
            )
        }

        Spacer(GlanceModifier.height(6.dp))

        Column(
            modifier = GlanceModifier
                .fillMaxWidth()
                .defaultWeight()
        ) {
            LinearWavyQuotaCard(
                title = "5h Limit",
                metric = fiveHour,
                showReset = false,
                barWidthDp = 100f,
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight()
            )
            Spacer(GlanceModifier.height(6.dp))
            LinearWavyQuotaCard(
                title = "Weekly",
                metric = weekly,
                showReset = false,
                barWidthDp = 100f,
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight()
            )
        }
    }
}

internal data class Compact2x2Spec(
    val outerPadding: Dp,
    val topGap: Dp,
    val pillRefreshGap: Dp,
    val pillHorizontalPad: Dp,
    val logoWidth: Dp,
    val logoHeight: Dp,
    val logoTextGap: Dp,
    val tokenFontSp: Float,
    val tokenMaxWidthDp: Float,
    val refreshButtonSize: Dp,
    val refreshIconSize: Dp,
    val fiveHourRingSize: Dp,
    val weeklyRingSize: Dp,
    val labelFontSp: Float,
    val resetFontSp: Float,
    val textLineGap: Dp,
    val metricMaxWidthDp: Float,
    val fiveHourTextMaxWidthDp: Float
)

internal fun resolveCompact2x2Spec(size: DpSize, tokenHeroText: String): Compact2x2Spec {
    val len = tokenHeroText.length
    return when {
        size.width >= 146.dp && size.height >= 138.dp -> Compact2x2Spec(
            outerPadding = 7.dp,
            topGap = 3.dp,
            pillRefreshGap = 5.dp,
            pillHorizontalPad = 8.dp,
            logoWidth = 24.dp,
            logoHeight = 12.dp,
            logoTextGap = 5.dp,
            tokenFontSp = if (len <= 5) 16.5f else 15.0f,
            tokenMaxWidthDp = 52f,
            refreshButtonSize = 26.dp,
            refreshIconSize = 14.dp,
            fiveHourRingSize = 52.dp,
            weeklyRingSize = 86.dp,
            labelFontSp = 10.0f,
            resetFontSp = 13.5f,
            textLineGap = 1.5.dp,
            metricMaxWidthDp = 44f,
            fiveHourTextMaxWidthDp = 72f
        )
        size.width >= 126.dp && size.height >= 118.dp -> Compact2x2Spec(
            outerPadding = 7.dp,
            topGap = 3.dp,
            pillRefreshGap = 4.dp,
            pillHorizontalPad = 7.dp,
            logoWidth = 21.dp,
            logoHeight = 10.5.dp,
            logoTextGap = 4.dp,
            tokenFontSp = if (len <= 5) 14.0f else 12.5f,
            tokenMaxWidthDp = 42f,
            refreshButtonSize = 24.dp,
            refreshIconSize = 13.dp,
            fiveHourRingSize = 42.dp,
            weeklyRingSize = 70.dp,
            labelFontSp = 8.5f,
            resetFontSp = 11.5f,
            textLineGap = 1.5.dp,
            metricMaxWidthDp = 40f,
            fiveHourTextMaxWidthDp = 62f
        )
        else -> Compact2x2Spec(
            outerPadding = 6.dp,
            topGap = 3.dp,
            pillRefreshGap = 4.dp,
            pillHorizontalPad = 6.dp,
            logoWidth = 18.dp,
            logoHeight = 9.dp,
            logoTextGap = 3.dp,
            tokenFontSp = when {
                len <= 4 -> 12.5f
                len == 5 -> 11.5f
                else -> 10.5f
            },
            tokenMaxWidthDp = 33f,
            refreshButtonSize = 22.dp,
            refreshIconSize = 12.dp,
            fiveHourRingSize = 36.dp,
            weeklyRingSize = 60.dp,
            labelFontSp = 7.5f,
            resetFontSp = 10.0f,
            textLineGap = 1.dp,
            metricMaxWidthDp = 34f,
            fiveHourTextMaxWidthDp = 52f
        )
    }
}

@Composable
private fun Compact2x2WidgetLayout(
    family: WidgetModelFamily,
    size: DpSize,
    tokenHeroText: String,
    fiveHour: QuotaMetricModel,
    weekly: QuotaMetricModel,
    refreshSpec: RefreshButtonSpec,
    primaryAction: Action
) {
    val spec = resolveCompact2x2Spec(size = size, tokenHeroText = tokenHeroText)
    val familyLabel = if (family == WidgetModelFamily.GEMINI) "Gemini" else "Claude and GPT"

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .agyaWidgetRoot(padding = spec.outerPadding)
            .clickable(primaryAction)
    ) {
        // Top Row: Tonal Daily Token Pill ([AW Logo] + Daily Tokens) + Manual Refresh Circle
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = GlanceModifier
                    .defaultWeight()
                    .height(spec.refreshButtonSize)
                    .background(AgyaWidgetColors.heroContainerBg)
                    .cornerRadius(AgyaWidgetShapes.pillRadius)
                    .padding(horizontal = spec.pillHorizontalPad)
                    .semantics { contentDescription = "$familyLabel Daily Tokens: $tokenHeroText" },
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_aw_mark),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(AgyaWidgetColors.onHeroContainer),
                        contentScale = ContentScale.Fit,
                        modifier = GlanceModifier
                            .width(spec.logoWidth)
                            .height(spec.logoHeight)
                    )
                    Spacer(GlanceModifier.width(spec.logoTextGap))
                    WidgetProductSansText(
                        text = tokenHeroText,
                        fontSizeSp = spec.tokenFontSp,
                        color = AgyaWidgetColors.onHeroContainer,
                        fontResId = R.font.product_sans_bold,
                        modifier = GlanceModifier.defaultWeight(),
                        contentAlignment = Alignment.Center,
                        contentDescription = null,
                        maxWidthDp = spec.tokenMaxWidthDp,
                        tightVertical = true
                    )
                }
            }

            Spacer(GlanceModifier.width(spec.pillRefreshGap))

            ManualRefreshCircleButton(
                spec = refreshSpec,
                buttonSize = spec.refreshButtonSize,
                iconSize = spec.refreshIconSize
            )
        }

        Spacer(GlanceModifier.height(spec.topGap))

        // Staggered Diagonal Body (unconstrained Box so Weekly ring can span >50% width):
        // TopStart    = Smaller 5h Ring
        // TopEnd      = 5h Reset Time
        // BottomStart = Weekly Reset Time
        // BottomEnd   = Large Weekly Ring
        Box(
            modifier = GlanceModifier
                .fillMaxWidth()
                .defaultWeight()
        ) {
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .padding(start = 2.dp, top = 2.dp),
                contentAlignment = Alignment.TopStart
            ) {
                CircularDonutQuotaRing(
                    metric = fiveHour,
                    ringSize = spec.fiveHourRingSize
                )
            }

            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .padding(top = 4.dp, end = 2.dp),
                contentAlignment = Alignment.TopEnd
            ) {
                CompactQuotaTextBlock(
                    label = "5H Reset",
                    metric = fiveHour,
                    labelFontSp = spec.labelFontSp,
                    resetFontSp = spec.resetFontSp,
                    lineGap = spec.textLineGap,
                    maxWidthDp = spec.fiveHourTextMaxWidthDp,
                    horizontalAlignment = Alignment.End
                )
            }

            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .padding(start = 2.dp, bottom = 4.dp),
                contentAlignment = Alignment.BottomStart
            ) {
                CompactQuotaTextBlock(
                    label = "Weekly",
                    metric = weekly,
                    labelFontSp = spec.labelFontSp,
                    resetFontSp = spec.resetFontSp,
                    lineGap = spec.textLineGap,
                    maxWidthDp = spec.metricMaxWidthDp,
                    horizontalAlignment = Alignment.Start
                )
            }

            Box(
                modifier = GlanceModifier.fillMaxSize(),
                contentAlignment = Alignment.BottomEnd
            ) {
                CircularDonutQuotaRing(
                    metric = weekly,
                    ringSize = spec.weeklyRingSize
                )
            }
        }
    }
}

@Composable
private fun CompactQuotaTextBlock(
    label: String,
    metric: QuotaMetricModel,
    labelFontSp: Float,
    resetFontSp: Float,
    lineGap: Dp,
    maxWidthDp: Float,
    horizontalAlignment: Alignment.Horizontal,
    modifier: GlanceModifier = GlanceModifier
) {
    val textAlign = when (horizontalAlignment) {
        Alignment.CenterHorizontally -> Alignment.Center
        Alignment.End -> Alignment.CenterEnd
        else -> Alignment.CenterStart
    }
    Column(
        modifier = modifier.semantics { contentDescription = metric.semanticDesc },
        horizontalAlignment = horizontalAlignment
    ) {
        WidgetProductSansText(
            text = label,
            fontSizeSp = labelFontSp,
            color = AgyaWidgetColors.resetLabelInk,
            fontResId = R.font.product_sans_regular,
            contentAlignment = textAlign,
            contentDescription = null,
            maxWidthDp = maxWidthDp,
            tightVertical = true
        )
        Spacer(GlanceModifier.height(lineGap))
        WidgetProductSansText(
            text = metric.resetText.ifEmpty { "--" },
            fontSizeSp = resetFontSp,
            color = AgyaWidgetColors.titleInk,
            fontResId = R.font.product_sans_bold,
            contentAlignment = textAlign,
            contentDescription = null,
            maxWidthDp = maxWidthDp,
            tightVertical = true
        )
    }
}

@Composable
private fun LinearWavyQuotaCard(
    title: String,
    metric: QuotaMetricModel,
    showReset: Boolean,
    barWidthDp: Float,
    modifier: GlanceModifier = GlanceModifier
) {
    val activeMask = remember(metric.fraction, barWidthDp) {
        if (metric.fraction > 0f) {
            renderWavyLinearActiveMask(
                fraction = metric.fraction,
                widthDp = barWidthDp
            )
        } else {
            null
        }
    }
    val trackMask = remember(metric.fraction, barWidthDp) {
        if (metric.fraction < 0.995f) {
            renderWavyLinearTrackMask(
                fraction = metric.fraction,
                widthDp = barWidthDp
            )
        } else {
            null
        }
    }

    Box(
        modifier = modifier
            .background(AgyaWidgetColors.quotaCardBorder)
            .cornerRadius(AgyaWidgetShapes.cardRadius)
            .padding(1.dp)
            .semantics { contentDescription = metric.semanticDesc }
    ) {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(AgyaWidgetColors.quotaCardBg)
                .cornerRadius(AgyaWidgetShapes.innerCardRadius)
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                WidgetProductSansText(
                    text = title,
                    fontSizeSp = 11f,
                    color = AgyaWidgetColors.cardLabelInk,
                    fontResId = R.font.product_sans_regular,
                    contentDescription = null,
                    maxWidthDp = 64f
                )
                if (showReset && metric.resetText.isNotEmpty()) {
                    Spacer(GlanceModifier.defaultWeight())
                    WidgetProductSansText(
                        text = metric.resetText,
                        fontSizeSp = 10.5f,
                        color = AgyaWidgetColors.resetLabelInk,
                        fontResId = R.font.product_sans_regular,
                        contentAlignment = Alignment.CenterEnd,
                        contentDescription = null,
                        maxWidthDp = 56f
                    )
                }
            }

            Spacer(GlanceModifier.defaultWeight())

            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = GlanceModifier.width(42.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    WidgetProductSansText(
                        text = metric.percentText,
                        fontSizeSp = 14.5f,
                        color = metric.activeColor,
                        fontResId = R.font.product_sans_bold,
                        contentDescription = null,
                        maxWidthDp = 42f
                    )
                }
                Spacer(GlanceModifier.width(6.dp))
                Box(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .height(LINEAR_HEIGHT_DP.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (trackMask != null) {
                        Image(
                            provider = ImageProvider(trackMask),
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(metric.trackColor),
                            contentScale = ContentScale.FillBounds,
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .height(LINEAR_HEIGHT_DP.dp)
                        )
                    }
                    if (activeMask != null) {
                        Image(
                            provider = ImageProvider(activeMask),
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(metric.activeColor),
                            contentScale = ContentScale.FillBounds,
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .height(LINEAR_HEIGHT_DP.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CircularDonutQuotaRing(
    metric: QuotaMetricModel,
    ringSize: Dp,
    modifier: GlanceModifier = GlanceModifier
) {
    val ringDpFloat = ringSize.value
    val trackMask = remember(ringDpFloat) {
        renderDonutCircularTrackMask(sizeDp = ringDpFloat)
    }
    val activeMask = remember(metric.fraction, ringDpFloat) {
        if (metric.fraction > 0f) {
            renderDonutCircularActiveMask(
                fraction = metric.fraction,
                sizeDp = ringDpFloat
            )
        } else {
            null
        }
    }

    Box(
        modifier = modifier.size(ringSize),
        contentAlignment = Alignment.Center
    ) {
        Image(
            provider = ImageProvider(trackMask),
            contentDescription = null,
            colorFilter = ColorFilter.tint(metric.trackColor),
            contentScale = ContentScale.Fit,
            modifier = GlanceModifier.size(ringSize)
        )
        if (activeMask != null) {
            Image(
                provider = ImageProvider(activeMask),
                contentDescription = null,
                colorFilter = ColorFilter.tint(metric.activeColor),
                contentScale = ContentScale.Fit,
                modifier = GlanceModifier.size(ringSize)
            )
        }
    }
}

@Composable
private fun ManualRefreshCircleButton(
    spec: RefreshButtonSpec,
    buttonSize: Dp,
    iconSize: Dp
) {
    Box(
        modifier = GlanceModifier
            .size(buttonSize)
            .background(spec.colors.container)
            .cornerRadius(AgyaWidgetShapes.pillRadius)
            .let { base -> if (spec.action != null) base.clickable(spec.action) else base }
            .semantics { contentDescription = spec.semanticDesc },
        contentAlignment = Alignment.Center
    ) {
        Image(
            provider = ImageProvider(spec.iconRes),
            contentDescription = null,
            colorFilter = ColorFilter.tint(spec.colors.onContainer),
            modifier = GlanceModifier.size(iconSize)
        )
    }
}

@Composable
private fun buildQuotaMetricModel(
    windowLabel: String,
    window: WidgetQuotaWindow?,
    isAuthenticated: Boolean,
    setupCompleted: Boolean,
    nominalActive: ColorProvider,
    nominalTrack: ColorProvider
): QuotaMetricModel {
    val hasQuota = isAuthenticated && window != null && window.hasValidQuota
    val fraction = if (hasQuota) window!!.remainingFraction.coerceIn(0f, 1f) else 0f
    val percentInt = if (hasQuota) window!!.remainingPercentInt else 0
    val isExhausted = hasQuota && (fraction <= 0f || percentInt <= 0)

    val activeColor = if (isExhausted) GlanceTheme.colors.error else nominalActive
    val trackColor = if (isExhausted) GlanceTheme.colors.errorContainer else nominalTrack
    val percentText = if (hasQuota) "$percentInt%" else "--%"
    val resetText = when {
        !setupCompleted -> "Setup"
        !isAuthenticated -> "Sign in"
        hasQuota -> formatWidgetResetLabel(window!!.resetsAtEpochMs)
        else -> "--"
    }
    val semanticDesc = if (hasQuota) {
        val resetSuffix = if (resetText.isNotEmpty()) ", resets $resetText" else ""
        "$windowLabel: $percentInt percent remaining$resetSuffix"
    } else {
        "$windowLabel: unavailable"
    }

    return QuotaMetricModel(
        percentText = percentText,
        resetText = resetText,
        fraction = fraction,
        activeColor = activeColor,
        trackColor = trackColor,
        semanticDesc = semanticDesc
    )
}

@Composable
private fun buildRefreshButtonSpec(
    context: Context,
    snapshot: WidgetStateSnapshot,
    isAuthenticated: Boolean
): RefreshButtonSpec {
    val lastStamp = if (snapshot.quotaRefreshedMs > 0L) {
        ". Last updated ${formatLastRefreshedStamp(snapshot.quotaRefreshedMs)}"
    } else {
        ". Tap to refresh"
    }
    return when {
        !snapshot.setupCompleted -> RefreshButtonSpec(
            iconRes = R.drawable.ic_widget_error,
            colors = AgyaWidgetColors.warning,
            semanticDesc = "Setup incomplete. Tap to finish setup",
            action = WidgetDeepLinkRouter.activityAction(context, "/setup")
        )
        !isAuthenticated -> RefreshButtonSpec(
            iconRes = R.drawable.ic_widget_error,
            colors = AgyaWidgetColors.refreshIdle,
            semanticDesc = "Sign in required. Tap to open setup",
            action = WidgetDeepLinkRouter.activityAction(context, "/setup")
        )
        snapshot.refreshState == WidgetRefreshState.SYNCING -> RefreshButtonSpec(
            iconRes = R.drawable.ic_widget_sync,
            colors = AgyaWidgetColors.primary(),
            semanticDesc = "Syncing quota",
            action = refreshQuotaAction()
        )
        snapshot.refreshState == WidgetRefreshState.SYNCED -> RefreshButtonSpec(
            iconRes = R.drawable.ic_widget_check,
            colors = AgyaWidgetColors.success,
            semanticDesc = "Quota synced",
            action = refreshQuotaAction()
        )
        snapshot.refreshState == WidgetRefreshState.ERROR -> RefreshButtonSpec(
            iconRes = R.drawable.ic_widget_error,
            colors = AgyaWidgetColors.error(),
            semanticDesc = "Quota refresh failed. Tap to retry",
            action = refreshQuotaAction()
        )
        else -> RefreshButtonSpec(
            iconRes = R.drawable.ic_widget_refresh,
            colors = AgyaWidgetColors.refreshIdle,
            semanticDesc = "Refresh quota$lastStamp",
            action = refreshQuotaAction()
        )
    }
}

private const val LINEAR_HEIGHT_DP = 16f
private const val LINEAR_STROKE_DP = 3.1f
private const val LINEAR_TRACK_STROKE_DP = 2.8f
private const val LINEAR_AMPLITUDE_DP = 2.4f
private const val LINEAR_WAVELENGTH_DP = 17.5f

private fun renderWavyLinearActiveMask(
    fraction: Float,
    widthDp: Float
): Bitmap {
    val scale = 4f
    val clamped = fraction.coerceIn(0f, 1f)
    val widthPx = (widthDp * scale).toInt().coerceAtLeast(16)
    val heightPx = (LINEAR_HEIGHT_DP * scale).toInt().coerceAtLeast(16)
    val cy = heightPx / 2f
    val strokePx = LINEAR_STROKE_DP * scale
    val amplitudePx = LINEAR_AMPLITUDE_DP * scale
    val wavelengthPx = LINEAR_WAVELENGTH_DP * scale
    val pad = strokePx / 2f + 1.5f * scale
    val usableWidth = (widthPx - pad * 2f).coerceAtLeast(strokePx)
    val fillEndX = (pad + usableWidth * clamped).coerceIn(pad, widthPx - pad)

    val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    if (clamped > 0f && fillEndX > pad + 1f) {
        val taperDist = (6f * scale).coerceAtMost((fillEndX - pad) * 0.45f)
        val path = Path()
        val steps = ((fillEndX - pad) / 1.5f).toInt().coerceAtLeast(8)
        for (i in 0..steps) {
            val t = i.toFloat() / steps.toFloat()
            val x = pad + (fillEndX - pad) * t
            val distToEnd = fillEndX - x
            val taper = if (taperDist > 0f && distToEnd < taperDist) {
                val u = distToEnd / taperDist
                0.5f - 0.5f * cos(PI * u).toFloat()
            } else {
                1f
            }
            val phase = ((x - pad) / wavelengthPx) * (2.0 * PI)
            val y = cy - amplitudePx * taper * sin(phase).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = strokePx
            color = android.graphics.Color.WHITE
        }
        canvas.drawPath(path, strokePaint)
    }

    return bitmap
}

private fun renderWavyLinearTrackMask(
    fraction: Float,
    widthDp: Float
): Bitmap {
    val scale = 4f
    val clamped = fraction.coerceIn(0f, 1f)
    val widthPx = (widthDp * scale).toInt().coerceAtLeast(16)
    val heightPx = (LINEAR_HEIGHT_DP * scale).toInt().coerceAtLeast(16)
    val cy = heightPx / 2f
    val strokePx = LINEAR_STROKE_DP * scale
    val trackStrokePx = LINEAR_TRACK_STROKE_DP * scale
    val pad = strokePx / 2f + 1.5f * scale
    val usableWidth = (widthPx - pad * 2f).coerceAtLeast(strokePx)
    val fillEndX = (pad + usableWidth * clamped).coerceIn(pad, widthPx - pad)

    val trackStartX = if (clamped > 0f) {
        fillEndX + 4.5f * scale
    } else {
        pad
    }
    val trackEndX = widthPx - pad

    val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
    if (trackStartX < trackEndX - 1f) {
        val canvas = Canvas(bitmap)
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = trackStrokePx
            color = android.graphics.Color.WHITE
        }
        canvas.drawLine(trackStartX, cy, trackEndX, cy, trackPaint)
    }
    return bitmap
}

private const val DONUT_STROKE_RATIO = 0.27f

internal fun computeDonutArcAngles(
    fraction: Float,
    strokePx: Float,
    radiusPx: Float,
    roundCaps: Boolean = false
): Pair<Float, Float> {
    val clamped = fraction.coerceIn(0f, 1f)
    if (clamped <= 0f) return -90f to 0f
    if (clamped >= 0.995f) return -90f to 360f
    if (!roundCaps) {
        return -90f to (360f * clamped).coerceAtLeast(0.5f)
    }
    val capAngleDeg = ((strokePx / 2f) / radiusPx.coerceAtLeast(1f)) * (180f / PI.toFloat())
    val totalSweepDeg = 360f * clamped
    val startAngle = -90f + capAngleDeg
    val sweepAngle = if (totalSweepDeg <= capAngleDeg * 2f) {
        0.5f
    } else {
        (totalSweepDeg - capAngleDeg * 2f).coerceAtLeast(0.5f)
    }
    return startAngle to sweepAngle
}

private fun renderDonutCircularTrackMask(
    sizeDp: Float
): Bitmap {
    val scale = 4f
    val sizePx = (sizeDp * scale).toInt().coerceAtLeast(32)
    val center = sizePx / 2f
    val strokePx = sizePx * DONUT_STROKE_RATIO
    val radius = (sizePx - strokePx) / 2f - 1f * scale

    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = strokePx
        color = android.graphics.Color.WHITE
    }
    canvas.drawCircle(center, center, radius, trackPaint)
    return bitmap
}

private fun renderDonutCircularActiveMask(
    fraction: Float,
    sizeDp: Float
): Bitmap {
    val scale = 4f
    val clamped = fraction.coerceIn(0f, 1f)
    val sizePx = (sizeDp * scale).toInt().coerceAtLeast(32)
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    if (clamped <= 0f) return bitmap

    val center = sizePx / 2f
    val strokePx = sizePx * DONUT_STROKE_RATIO
    val radius = (sizePx - strokePx) / 2f - 1f * scale
    val canvas = Canvas(bitmap)
    val activePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.BUTT
        strokeWidth = strokePx
        color = android.graphics.Color.WHITE
    }

    val (startAngle, sweepAngle) = computeDonutArcAngles(
        fraction = clamped,
        strokePx = strokePx,
        radiusPx = radius,
        roundCaps = false
    )
    if (sweepAngle >= 360f) {
        canvas.drawCircle(center, center, radius, activePaint)
    } else {
        val oval = RectF(center - radius, center - radius, center + radius, center + radius)
        canvas.drawArc(oval, startAngle, sweepAngle, false, activePaint)
    }
    return bitmap
}
