package com.androidworkspace.ui.chat

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color as AndroidColor
import android.view.MotionEvent
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.androidworkspace.ui.i18n.AppLocalization
import com.androidworkspace.ui.i18n.t
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs

private const val KATEX_BASE_URL = "file:///android_asset/katex/"
private const val MAX_MATH_WEBVIEW_WIDTH_DP_INT = 1200
private const val MAX_MATH_WEBVIEW_HEIGHT_DP_INT = 560
private const val MAX_ACTIVE_MATH_WEBVIEWS = 12
private val MAX_MATH_WEBVIEW_WIDTH_DP = MAX_MATH_WEBVIEW_WIDTH_DP_INT.dp
private val activeMathWebViewCount = AtomicInteger(0)

private fun tryAcquireMathWebViewSlot(): Boolean {
    while (true) {
        val current = activeMathWebViewCount.get()
        if (current >= MAX_ACTIVE_MATH_WEBVIEWS) return false
        if (activeMathWebViewCount.compareAndSet(current, current + 1)) return true
    }
}

private fun releaseMathWebViewSlot() {
    while (true) {
        val current = activeMathWebViewCount.get()
        if (current <= 0) return
        if (activeMathWebViewCount.compareAndSet(current, current - 1)) return
    }
}

private data class MathWebViewTag(
    var html: String,
    val isReleased: AtomicBoolean
)

private fun Color.toCssHex(): String {
    val argb = toArgb()
    val r = (argb ushr 16) and 0xFF
    val g = (argb ushr 8) and 0xFF
    val b = argb and 0xFF
    return String.format(java.util.Locale.US, "#%02X%02X%02X", r, g, b)
}

private fun Color.toCssRgba(): String {
    val argb = toArgb()
    val a = ((argb ushr 24) and 0xFF) / 255f
    val r = (argb ushr 16) and 0xFF
    val g = (argb ushr 8) and 0xFF
    val b = argb and 0xFF
    return String.format(java.util.Locale.US, "rgba(%d,%d,%d,%.3f)", r, g, b, a)
}

private fun escapeHtml(raw: String): String {
    val sb = StringBuilder(raw.length + 16)
    for (ch in raw) {
        when (ch) {
            '&' -> sb.append("&amp;")
            '<' -> sb.append("&lt;")
            '>' -> sb.append("&gt;")
            '"' -> sb.append("&quot;")
            '\'' -> sb.append("&#39;")
            else -> sb.append(ch)
        }
    }
    return sb.toString()
}

private const val MATH_SENTINEL_PREFIX = "\uE010KM"
private const val MATH_SENTINEL_SUFFIX = "\uE011"

private fun findClosingHtmlEmphasis(rawText: String, startAfterOpen: Int, delim: String): Int {
    val len = rawText.length
    var j = startAfterOpen
    var inBold = false
    while (j < len) {
        val ch = rawText[j]
        if (ch == '\n') return -1
        if (ch == '\\' && j + 1 < len) {
            j += 2
            continue
        }
        if (ch == '`') {
            val closeTick = rawText.indexOf('`', j + 1)
            val nl = rawText.indexOf('\n', j + 1)
            if (closeTick > j && (nl < 0 || closeTick < nl)) {
                j = closeTick + 1
                continue
            }
            j++
            continue
        }
        if (ch == '\uE010') {
            val endSent = rawText.indexOf(MATH_SENTINEL_SUFFIX, j + 1)
            if (endSent > j) {
                j = endSent + 1
                continue
            }
        }
        when (delim) {
            "*" -> {
                if (rawText.startsWith("**", j)) {
                    inBold = !inBold
                    j += 2
                    continue
                }
                if (ch == '*' && !inBold && j > startAfterOpen && !rawText[j - 1].isWhitespace()) {
                    return j
                }
            }
            else -> {
                if (rawText.startsWith(delim, j) && j > startAfterOpen && !rawText[j - 1].isWhitespace()) {
                    return j
                }
            }
        }
        j++
    }
    return -1
}

private fun formatInlineTextToHtml(rawText: String, depth: Int = 0): String {
    if (depth > 6) return escapeHtml(rawText)
    val sb = StringBuilder(rawText.length + 16)
    val len = rawText.length
    var i = 0
    while (i < len) {
        val ch = rawText[i]

        // Preserve math sentinels verbatim for post-formatting substitution
        if (ch == '\uE010') {
            val endSent = rawText.indexOf(MATH_SENTINEL_SUFFIX, i + 1)
            if (endSent > i) {
                sb.append(rawText, i, endSent + 1)
                i = endSent + 1
                continue
            }
        }

        // Inline code `...`
        if (ch == '`') {
            val closeTick = rawText.indexOf('`', i + 1)
            val nl = rawText.indexOf('\n', i + 1)
            if (closeTick > i + 1 && (nl < 0 || closeTick < nl)) {
                sb.append("<code>").append(escapeHtml(rawText.substring(i + 1, closeTick))).append("</code>")
                i = closeTick + 1
                continue
            }
            sb.append('`')
            i++
            continue
        }

        // Escaped markdown characters (\* and \$)
        if (ch == '\\' && i + 1 < len && (rawText[i + 1] == '*' || rawText[i + 1] == '$')) {
            sb.append(escapeHtml(rawText[i + 1].toString()))
            i += 2
            continue
        }

        // Emphasis delimiters (***, **, *, ~~)
        val delim = when {
            rawText.startsWith("***", i) -> "***"
            rawText.startsWith("**", i) -> "**"
            ch == '*' -> "*"
            rawText.startsWith("~~", i) -> "~~"
            else -> null
        }
        if (delim != null) {
            val nextIdx = i + delim.length
            if (nextIdx < len && !rawText[nextIdx].isWhitespace()) {
                val closeIdx = findClosingHtmlEmphasis(rawText, nextIdx, delim)
                if (closeIdx > nextIdx) {
                    val innerHtml = formatInlineTextToHtml(rawText.substring(nextIdx, closeIdx), depth + 1)
                    when (delim) {
                        "***" -> sb.append("<strong><em>").append(innerHtml).append("</em></strong>")
                        "**" -> sb.append("<strong>").append(innerHtml).append("</strong>")
                        "*" -> sb.append("<em>").append(innerHtml).append("</em>")
                        else -> sb.append("<del>").append(innerHtml).append("</del>")
                    }
                    i = closeIdx + delim.length
                    continue
                }
            }
            sb.append(escapeHtml(ch.toString()))
            i++
            continue
        }

        sb.append(escapeHtml(ch.toString()))
        i++
    }
    return sb.toString()
}

private fun buildDisplayMathHtml(latex: String, textColorHex: String): String {
    val quotedLatex = JSONObject.quote(latex)
    return """<!DOCTYPE html>
<html>
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1.0,maximum-scale=1.0,user-scalable=no">
<link rel="stylesheet" href="katex.min.css">
<style>
  html, body {
    margin: 0;
    padding: 0;
    background: transparent;
    color: $textColorHex;
    overflow: visible;
    font-size: 16px;
  }
  #wrap {
    display: inline-block;
    min-width: 100%;
    box-sizing: border-box;
    padding: 10px 14px;
    text-align: center;
    white-space: nowrap;
  }
  .katex-display {
    margin: 0.15em 0 !important;
    display: inline-block !important;
  }
  .katex-display > .katex {
    white-space: nowrap;
  }
  .katex {
    color: $textColorHex;
    font-size: 1.08em;
  }
  .katex-error {
    color: $textColorHex;
    font-family: monospace;
    font-size: 13px;
    white-space: pre-wrap;
    text-align: left;
  }
</style>
</head>
<body>
<div id="wrap"><div id="math"></div></div>
<script src="katex.min.js"></script>
<script>
  function reportSize() {
    try {
      var wrap = document.getElementById('wrap');
      var mathEl = document.getElementById('math');
      var wrapRect = wrap && wrap.getBoundingClientRect ? wrap.getBoundingClientRect() : null;
      var wrapRW = wrapRect ? Math.ceil(wrapRect.width) : 0;
      var wrapSW = wrap ? Math.ceil(wrap.scrollWidth) : 0;
      var mathSW = mathEl ? Math.ceil(mathEl.scrollWidth + 28) : 0;
      var docSW = document.documentElement ? Math.ceil(document.documentElement.scrollWidth) : 0;
      var w = Math.max(wrapRW, wrapSW, mathSW, docSW);
      var wrapRH = wrapRect ? Math.ceil(wrapRect.height) : 0;
      var wrapSH = wrap ? Math.ceil(wrap.scrollHeight) : 0;
      var bodySH = document.body ? Math.ceil(document.body.scrollHeight) : 0;
      var h = Math.max(wrapRH, wrapSH, bodySH);
      if (w > 0 && h > 0 && window.AndroidMath && typeof window.AndroidMath.onSize === 'function') {
        window.AndroidMath.onSize(w, h);
      }
    } catch (e) {}
  }
  try {
    var tex = $quotedLatex;
    var target = document.getElementById('math');
    if (window.katex && target) {
      window.katex.render(tex, target, {
        displayMode: true,
        throwOnError: false,
        trust: false,
        strict: false
      });
    } else if (target) {
      target.textContent = tex;
    }
  } catch (e) {
    var fallback = document.getElementById('math');
    if (fallback) fallback.textContent = $quotedLatex;
  }
  reportSize();
  window.addEventListener('load', reportSize);
  setTimeout(reportSize, 120);
  setTimeout(reportSize, 350);
  setTimeout(reportSize, 700);
  if (document.fonts && document.fonts.ready) {
    document.fonts.ready.then(reportSize, reportSize);
  }
  if (window.requestAnimationFrame) {
    window.requestAnimationFrame(reportSize);
  }
</script>
</body>
</html>"""
}

internal fun buildInlineMathHtml(
    segments: List<InlineMathSegment>,
    textColorHex: String,
    codeColorHex: String,
    codeBgRgba: String,
    fontSizeSp: Float,
    isItalic: Boolean,
    containerWidthCss: Int
): String {
    val combined = StringBuilder()
    val mathSpans = mutableListOf<Pair<String, String>>()
    for (seg in segments) {
        when (seg) {
            is InlineMathSegment.Text -> combined.append(seg.text)
            is InlineMathSegment.Math -> {
                val sentinel = "$MATH_SENTINEL_PREFIX${mathSpans.size}$MATH_SENTINEL_SUFFIX"
                val escapedTex = escapeHtml(seg.latex)
                val htmlSpan = "<span class=\"km\" data-tex=\"$escapedTex\">$escapedTex</span>"
                mathSpans.add(sentinel to htmlSpan)
                combined.append(sentinel)
            }
        }
    }
    var bodyHtml = formatInlineTextToHtml(combined.toString())
    for ((sentinel, htmlSpan) in mathSpans) {
        bodyHtml = bodyHtml.replace(sentinel, htmlSpan)
    }
    val fontStyleCss = if (isItalic) "italic" else "normal"
    return """<!DOCTYPE html>
<html>
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1.0,maximum-scale=1.0,user-scalable=no">
<link rel="stylesheet" href="katex.min.css">
<style>
  html, body {
    margin: 0;
    padding: 0;
    background: transparent;
    color: $textColorHex;
    overflow: visible;
  }
  #wrap {
    width: ${containerWidthCss}px;
    box-sizing: border-box;
    padding: 2px 0;
    overflow: visible;
    font-family: sans-serif;
    font-size: ${fontSizeSp}px;
    font-style: $fontStyleCss;
    line-height: 1.5;
    word-wrap: break-word;
    overflow-wrap: break-word;
    color: $textColorHex;
  }
  code {
    font-family: monospace;
    font-size: 0.9em;
    color: $codeColorHex;
    background: $codeBgRgba;
    padding: 1px 4px;
    border-radius: 4px;
  }
  .katex {
    color: $textColorHex;
    font-size: 1.02em;
  }
  .km {
    display: inline-block;
    white-space: nowrap;
  }
</style>
</head>
<body>
<div id="wrap">$bodyHtml</div>
<script src="katex.min.js"></script>
<script>
  function reportSize() {
    try {
      var wrap = document.getElementById('wrap');
      var wrapRect = wrap && wrap.getBoundingClientRect ? wrap.getBoundingClientRect() : null;
      var wrapSW = wrap ? Math.ceil(wrap.scrollWidth) : 0;
      var docSW = document.documentElement ? Math.ceil(document.documentElement.scrollWidth) : 0;
      var w = Math.max(wrapSW, docSW);
      var wrapRH = wrapRect ? Math.ceil(wrapRect.height) : 0;
      var wrapSH = wrap ? Math.ceil(wrap.scrollHeight) : 0;
      var bodySH = document.body ? Math.ceil(document.body.scrollHeight) : 0;
      var h = Math.max(wrapRH, wrapSH, bodySH);
      if (w > 0 && h > 0 && window.AndroidMath && typeof window.AndroidMath.onSize === 'function') {
        window.AndroidMath.onSize(w, h);
      }
    } catch (e) {}
  }
  try {
    var nodes = document.getElementsByClassName('km');
    for (var i = 0; i < nodes.length; i++) {
      var el = nodes[i];
      var tex = el.getAttribute('data-tex') || '';
      if (window.katex) {
        window.katex.render(tex, el, {
          displayMode: false,
          throwOnError: false,
          trust: false,
          strict: false
        });
      }
    }
  } catch (e) {}
  reportSize();
  window.addEventListener('load', reportSize);
  setTimeout(reportSize, 120);
  setTimeout(reportSize, 350);
  setTimeout(reportSize, 700);
  if (document.fonts && document.fonts.ready) {
    document.fonts.ready.then(reportSize, reportSize);
  }
  if (window.requestAnimationFrame) {
    window.requestAnimationFrame(reportSize);
  }
</script>
</body>
</html>"""
}

/**
 * WebView that passes all touch events through so Compose handles horizontal scrolling,
 * vertical list scrolling, and drawer swipes cleanly (including on Android 8.1 WebView).
 */
private class PassThroughMathWebView(context: Context) : WebView(context) {
    override fun dispatchTouchEvent(ev: MotionEvent?): Boolean = false
    override fun onTouchEvent(event: MotionEvent?): Boolean = false
}

private class MathSizeBridge(private val onMeasured: (Int, Int) -> Unit) {
    @JavascriptInterface
    fun onSize(cssWidthPx: Int, cssHeightPx: Int) {
        if (cssWidthPx > 0 && cssHeightPx > 0) {
            onMeasured(cssWidthPx, cssHeightPx)
        }
    }
}

private fun safeDestroyMathWebView(view: WebView, isReleased: AtomicBoolean) {
    if (isReleased.compareAndSet(false, true)) {
        releaseMathWebViewSlot()
    }
    runCatching {
        view.stopLoading()
        (view.parent as? ViewGroup)?.removeView(view)
        view.removeJavascriptInterface("AndroidMath")
        view.destroy()
    }
}

private fun attachSafeMathWebViewClient(
    webView: WebView,
    isReleased: AtomicBoolean,
    onRenderGone: () -> Unit
) {
    webView.webViewClient = object : WebViewClient() {
        override fun onRenderProcessGone(
            view: WebView?,
            detail: RenderProcessGoneDetail?
        ): Boolean {
            if (isReleased.compareAndSet(false, true)) {
                releaseMathWebViewSlot()
            }
            runCatching {
                view?.let { deadView ->
                    (deadView.parent as? ViewGroup)?.removeView(deadView)
                    deadView.removeJavascriptInterface("AndroidMath")
                    deadView.destroy()
                }
            }
            onRenderGone()
            return true
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun configureMathWebView(webView: WebView) {
    webView.setBackgroundColor(AndroidColor.TRANSPARENT)
    webView.isVerticalScrollBarEnabled = false
    webView.isHorizontalScrollBarEnabled = false
    webView.isFocusable = false
    webView.isClickable = false
    webView.isLongClickable = false
    webView.overScrollMode = WebView.OVER_SCROLL_NEVER
    val s: WebSettings = webView.settings
    s.javaScriptEnabled = true
    s.allowFileAccess = true
    s.allowContentAccess = false
    s.allowFileAccessFromFileURLs = false
    s.allowUniversalAccessFromFileURLs = false
    s.builtInZoomControls = false
    s.displayZoomControls = false
    s.setSupportZoom(false)
    s.domStorageEnabled = false
    s.cacheMode = WebSettings.LOAD_NO_CACHE
    s.loadWithOverviewMode = false
    s.useWideViewPort = false
}

@Composable
private fun HorizontalMathScrollIndicator(
    scrollValue: Int,
    maxScrollValue: Int,
    viewportWidthDp: Dp,
    horizontalPadding: Dp = 12.dp
) {
    if (maxScrollValue <= 0) return
    val density = LocalDensity.current
    var trackWidthPx by remember { mutableIntStateOf(0) }
    val viewportPx = with(density) { viewportWidthDp.toPx() }.coerceAtLeast(1f)
    val totalPx = viewportPx + maxScrollValue.toFloat()
    val thumbFraction = (viewportPx / totalPx).coerceIn(0.18f, 1f)
    val scrollFraction = (scrollValue.toFloat() / maxScrollValue.toFloat()).coerceIn(0f, 1f)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding, vertical = 5.dp)
            .height(3.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            .onSizeChanged { trackWidthPx = it.width }
    ) {
        if (trackWidthPx > 0) {
            val trackWidthDp = with(density) { trackWidthPx.toDp() }
            val thumbWidth = trackWidthDp * thumbFraction
            val thumbOffset = (trackWidthDp - thumbWidth) * scrollFraction
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .width(thumbWidth)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.75f))
            )
        }
    }
}

@Composable
fun KaTeXDisplayBlockCard(
    latex: String,
    isStreaming: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val initialWidthDp = (LocalConfiguration.current.screenWidthDp - 44).coerceAtLeast(180).dp
    var containerWidthDp by remember { mutableStateOf(initialWidthDp) }
    var isCopied by remember { mutableStateOf(false) }
    var webViewFailed by remember(latex) { mutableStateOf(false) }
    var measuredWidthDp by remember(latex) { mutableIntStateOf(0) }
    var measuredHeightDp by remember(latex) { mutableIntStateOf(64) }
    val hScrollState = rememberScrollState()

    LaunchedEffect(isCopied) {
        if (isCopied) {
            delay(2000L)
            isCopied = false
        }
    }

    val textColorHex = MaterialTheme.colorScheme.onSurface.toCssHex()
    val html = remember(latex, textColorHex) {
        buildDisplayMathHtml(latex, textColorHex)
    }
    val fallbackAnnotated = remember(latex) {
        buildAnnotatedString {
            appendInlineLatexToAnnotatedString(this, latex)
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(start = 12.dp, end = 4.dp, top = 0.dp, bottom = 0.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = t("MATH", "FÓRMULA"),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!isStreaming && !webViewFailed && hScrollState.maxValue > 0) {
                        Text(
                            text = t("← swipe →", "← deslize →"),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                IconButton(
                    onClick = {
                        runCatching {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("LaTeX", latex))
                        }.onSuccess {
                            isCopied = true
                            Toast.makeText(
                                context,
                                AppLocalization.tr(context, "Copied LaTeX formula!", "Fórmula LaTeX copiada!"),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = if (isCopied) Icons.Default.Check else Icons.Default.ContentCopy,
                        contentDescription = t("Copy LaTeX", "Copiar LaTeX"),
                        tint = if (isCopied) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            if (isStreaming || webViewFailed) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (fallbackAnnotated.text.isNotBlank()) fallbackAnnotated else AnnotatedString(latex),
                        fontSize = 16.sp,
                        lineHeight = 22.sp,
                        softWrap = false,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            } else {
                val targetWidth = maxOf(containerWidthDp, measuredWidthDp.dp)
                    .coerceAtMost(MAX_MATH_WEBVIEW_WIDTH_DP)
                val safeHeight = measuredHeightDp.coerceIn(44, MAX_MATH_WEBVIEW_HEIGHT_DP_INT).dp

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged { size ->
                            if (size.width > 0) {
                                val dp = with(density) { size.width.toDp() }.coerceAtLeast(160.dp)
                                if (abs(dp.value - containerWidthDp.value) > 2f) {
                                    containerWidthDp = dp
                                }
                            }
                        }
                ) {
                    DisableSelection {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(hScrollState)
                        ) {
                            AndroidView(
                                factory = { ctx ->
                                    if (!tryAcquireMathWebViewSlot()) {
                                        webViewFailed = true
                                        return@AndroidView android.view.View(ctx)
                                    }
                                    val isReleased = AtomicBoolean(false)
                                    runCatching {
                                        PassThroughMathWebView(ctx).apply {
                                            layoutParams = ViewGroup.LayoutParams(
                                                ViewGroup.LayoutParams.MATCH_PARENT,
                                                ViewGroup.LayoutParams.MATCH_PARENT
                                            )
                                            configureMathWebView(this)
                                            attachSafeMathWebViewClient(this, isReleased) {
                                                webViewFailed = true
                                            }
                                            addJavascriptInterface(
                                                MathSizeBridge { w, h ->
                                                    if (isReleased.get()) return@MathSizeBridge
                                                    val clampedW = w.coerceIn(1, MAX_MATH_WEBVIEW_WIDTH_DP_INT)
                                                    val clampedH = h.coerceIn(44, MAX_MATH_WEBVIEW_HEIGHT_DP_INT)
                                                    post {
                                                        if (isReleased.get()) return@post
                                                        if (abs(clampedW - measuredWidthDp) > 2) {
                                                            measuredWidthDp = clampedW
                                                        }
                                                        if (abs(clampedH - measuredHeightDp) > 1) {
                                                            measuredHeightDp = clampedH
                                                        }
                                                    }
                                                },
                                                "AndroidMath"
                                            )
                                            tag = MathWebViewTag(html, isReleased)
                                            loadDataWithBaseURL(KATEX_BASE_URL, html, "text/html", "UTF-8", null)
                                        }
                                    }.getOrElse {
                                        if (isReleased.compareAndSet(false, true)) {
                                            releaseMathWebViewSlot()
                                        }
                                        webViewFailed = true
                                        android.view.View(ctx)
                                    }
                                },
                                update = { view ->
                                    if (view is WebView) {
                                        val holder = view.tag as? MathWebViewTag
                                        if (holder != null && !holder.isReleased.get() && holder.html != html) {
                                            holder.html = html
                                            view.loadDataWithBaseURL(KATEX_BASE_URL, html, "text/html", "UTF-8", null)
                                        }
                                    }
                                },
                                onRelease = { view ->
                                    if (view is WebView) {
                                        val holder = view.tag as? MathWebViewTag
                                        safeDestroyMathWebView(view, holder?.isReleased ?: AtomicBoolean(false))
                                    }
                                },
                                modifier = Modifier
                                    .width(targetWidth)
                                    .height(safeHeight)
                            )
                        }
                    }
                    HorizontalMathScrollIndicator(
                        scrollValue = hScrollState.value,
                        maxScrollValue = hScrollState.maxValue,
                        viewportWidthDp = containerWidthDp
                    )
                }
            }
        }
    }
}

@Composable
fun KaTeXInlineParagraphView(
    segments: List<InlineMathSegment>,
    textColor: Color,
    codeTextColor: Color,
    codeBgColor: Color,
    fontSizeSp: Float = 16f,
    isItalic: Boolean = false,
    modifier: Modifier = Modifier,
    fallbackContent: (@Composable () -> Unit)? = null
) {
    val density = LocalDensity.current
    val initialWidthDp = (LocalConfiguration.current.screenWidthDp - 48).coerceAtLeast(160).dp
    var containerWidthDp by remember { mutableStateOf(initialWidthDp) }
    val containerWidthCss = containerWidthDp.value.toInt().coerceAtLeast(160)

    val textColorHex = textColor.toCssHex()
    val codeColorHex = codeTextColor.toCssHex()
    val codeBgRgba = codeBgColor.toCssRgba()
    val html = remember(segments, textColorHex, codeColorHex, codeBgRgba, fontSizeSp, isItalic, containerWidthCss) {
        buildInlineMathHtml(
            segments = segments,
            textColorHex = textColorHex,
            codeColorHex = codeColorHex,
            codeBgRgba = codeBgRgba,
            fontSizeSp = fontSizeSp,
            isItalic = isItalic,
            containerWidthCss = containerWidthCss
        )
    }

    var webViewFailed by remember(segments) { mutableStateOf(false) }
    var measuredWidthDp by remember(html) { mutableIntStateOf(0) }
    var measuredHeightDp by remember(html) { mutableIntStateOf(36) }
    val hScrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { size ->
                if (size.width > 0) {
                    val dp = with(density) { size.width.toDp() }.coerceAtLeast(160.dp)
                    if (abs(dp.value - containerWidthDp.value) > 4f) {
                        containerWidthDp = dp
                    }
                }
            }
    ) {
        if (webViewFailed) {
            if (fallbackContent != null) {
                fallbackContent()
            } else {
                val fallback = remember(segments) {
                    segments.joinToString("") { seg ->
                        when (seg) {
                            is InlineMathSegment.Text -> seg.text
                            is InlineMathSegment.Math -> LatexUnicodeFormatter.formatToReadableUnicode(seg.latex)
                        }
                    }
                }
                Text(
                    text = fallback,
                    fontSize = fontSizeSp.sp,
                    fontStyle = if (isItalic) FontStyle.Italic else FontStyle.Normal,
                    color = textColor,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            val targetWidth = maxOf(containerWidthDp, measuredWidthDp.dp)
                .coerceAtMost(MAX_MATH_WEBVIEW_WIDTH_DP)
            val safeHeight = measuredHeightDp.coerceIn(28, MAX_MATH_WEBVIEW_HEIGHT_DP_INT).dp

            DisableSelection {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(hScrollState)
                ) {
                    AndroidView(
                        factory = { ctx ->
                            if (!tryAcquireMathWebViewSlot()) {
                                webViewFailed = true
                                return@AndroidView android.view.View(ctx)
                            }
                            val isReleased = AtomicBoolean(false)
                            runCatching {
                                PassThroughMathWebView(ctx).apply {
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                    configureMathWebView(this)
                                    attachSafeMathWebViewClient(this, isReleased) {
                                        webViewFailed = true
                                    }
                                    addJavascriptInterface(
                                        MathSizeBridge { w, h ->
                                            if (isReleased.get()) return@MathSizeBridge
                                            val clampedW = w.coerceIn(1, MAX_MATH_WEBVIEW_WIDTH_DP_INT)
                                            val clampedH = h.coerceIn(28, MAX_MATH_WEBVIEW_HEIGHT_DP_INT)
                                            post {
                                                if (isReleased.get()) return@post
                                                if (abs(clampedW - measuredWidthDp) > 2) {
                                                    measuredWidthDp = clampedW
                                                }
                                                if (abs(clampedH - measuredHeightDp) > 1) {
                                                    measuredHeightDp = clampedH
                                                }
                                            }
                                        },
                                        "AndroidMath"
                                    )
                                    tag = MathWebViewTag(html, isReleased)
                                    loadDataWithBaseURL(KATEX_BASE_URL, html, "text/html", "UTF-8", null)
                                }
                            }.getOrElse {
                                if (isReleased.compareAndSet(false, true)) {
                                    releaseMathWebViewSlot()
                                }
                                webViewFailed = true
                                android.view.View(ctx)
                            }
                        },
                        update = { view ->
                            if (view is WebView) {
                                val holder = view.tag as? MathWebViewTag
                                if (holder != null && !holder.isReleased.get() && holder.html != html) {
                                    holder.html = html
                                    view.loadDataWithBaseURL(KATEX_BASE_URL, html, "text/html", "UTF-8", null)
                                }
                            }
                        },
                        onRelease = { view ->
                            if (view is WebView) {
                                val holder = view.tag as? MathWebViewTag
                                safeDestroyMathWebView(view, holder?.isReleased ?: AtomicBoolean(false))
                            }
                        },
                        modifier = Modifier
                            .width(targetWidth)
                            .height(safeHeight)
                    )
                }
            }
            HorizontalMathScrollIndicator(
                scrollValue = hScrollState.value,
                maxScrollValue = hScrollState.maxValue,
                viewportWidthDp = containerWidthDp,
                horizontalPadding = 0.dp
            )
        }
    }
}

/**
 * Renders simple inline LaTeX into a Compose AnnotatedString using Unicode math symbols
 * plus real superscript/subscript BaselineShift spans.
 */
fun appendInlineLatexToAnnotatedString(builder: AnnotatedString.Builder, rawLatex: String) {
    val formatted = LatexUnicodeFormatter.formatToReadableUnicode(
        rawLatex = rawLatex,
        keepEscapedUnderscorePlaceholder = true
    )
    val underscoreChar = LatexUnicodeFormatter.UNDERSCORE_PLACEHOLDER[0]
    var i = 0
    while (i < formatted.length) {
        val ch = formatted[i]
        if ((ch == '^' || ch == '_') && i + 1 < formatted.length) {
            val isSup = ch == '^'
            val start = i + 1
            if (formatted[start].isWhitespace()) {
                builder.append(ch)
                i++
                continue
            }
            val scriptText: String
            if (formatted[start] == '(') {
                var depth = 1
                var k = start + 1
                var close = -1
                while (k < formatted.length) {
                    when (formatted[k]) {
                        '(' -> depth++
                        ')' -> {
                            depth--
                            if (depth == 0) {
                                close = k
                                break
                            }
                        }
                    }
                    k++
                }
                if (close > start) {
                    scriptText = formatted.substring(start + 1, close)
                        .replace(LatexUnicodeFormatter.UNDERSCORE_PLACEHOLDER, "_")
                    i = close + 1
                } else {
                    builder.append(ch)
                    i++
                    continue
                }
            } else {
                scriptText = if (formatted[start] == underscoreChar) "_" else formatted[start].toString()
                i += 2
            }
            val unicodeConverted = if (isSup) {
                LatexUnicodeFormatter.toSuperscriptUnicode(scriptText)
            } else {
                LatexUnicodeFormatter.toSubscriptUnicode(scriptText)
            }
            if (unicodeConverted != null) {
                builder.append(unicodeConverted)
            } else {
                builder.pushStyle(
                    SpanStyle(
                        fontSize = 12.sp,
                        baselineShift = if (isSup) BaselineShift.Superscript else BaselineShift.Subscript
                    )
                )
                builder.append(scriptText)
                builder.pop()
            }
            continue
        }
        if (ch == underscoreChar) {
            builder.append('_')
        } else {
            builder.append(ch)
        }
        i++
    }
}
