package com.androidworkspace.ui.chat

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.util.LruCache
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkInteractionListener
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.util.Collections
import java.util.LinkedHashSet
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.math.roundToInt

private const val MATHJAX_BASE_URL = "file:///android_asset/mathjax/"
private const val MAX_CACHE_KB = 16 * 1024
private const val MAX_FAILED_KEYS = 256
private const val MAX_RECOVERY_ATTEMPTS = 3
private const val ENGINE_READY_TIMEOUT_MS = 12_000L
private const val FORMULA_RENDER_TIMEOUT_MS = 4_500L

data class RenderedMathBitmap(
    val bitmap: ImageBitmap,
    val widthDp: Int,
    val heightDp: Int
)

private fun Color.toCssHex(): String {
    val argb = toArgb()
    val r = (argb ushr 16) and 0xFF
    val g = (argb ushr 8) and 0xFF
    val b = argb and 0xFF
    return String.format(Locale.US, "#%02X%02X%02X", r, g, b)
}

/**
 * Pure ES5 HTML page loading offline MathJax v3.2.2 (`tex-svg-full.js`) and exposing
 * `window.renderFormula(reqId, latex, displayMode, colorHex, fontSizePx, density)`.
 * Avoids the `physics` package (which overrides `\div` from ÷ to ∇·).
 */
internal fun buildMathJaxRendererHtml(): String {
    return """<!DOCTYPE html>
<html>
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1.0">
<script>
  window.MathJax = {
    tex: {
      processEscapes: true
    },
    svg: {
      fontCache: 'none',
      mtextInheritFont: false,
      merrorInheritFont: true
    },
    startup: {
      typeset: false,
      ready: function() {
        MathJax.startup.defaultReady();
        if (window.AndroidMathBridge && typeof window.AndroidMathBridge.onReady === 'function') {
          window.AndroidMathBridge.onReady();
        }
      }
    }
  };
</script>
<script src="tex-svg-full.js"></script>
<script>
  function utf8ToBase64(str) {
    var encoded = encodeURIComponent(str).replace(/%([0-9A-F]{2})/g, function(match, p1) {
      return String.fromCharCode(parseInt(p1, 16));
    });
    return btoa(encoded);
  }

  function safeReportError(reqId, reason) {
    try {
      if (window.AndroidMathBridge && typeof window.AndroidMathBridge.onError === 'function') {
        window.AndroidMathBridge.onError(reqId, String(reason || 'error'));
      }
    } catch (e) {}
  }

  window.renderFormula = function(reqId, latex, displayMode, colorHex, fontSizePx, density) {
    try {
      if (!window.MathJax || typeof MathJax.tex2svg !== 'function') {
        safeReportError(reqId, 'not_ready');
        return;
      }
      var wrapper = MathJax.tex2svg(String(latex || ''), { display: !!displayMode });
      var svg = wrapper ? wrapper.querySelector('svg') : null;
      if (!svg) {
        safeReportError(reqId, 'no_svg');
        return;
      }

      var vbAttr = svg.getAttribute('viewBox') || '';
      var parts = vbAttr.trim().split(/[\s,]+/);
      var vbW = parts.length === 4 ? parseFloat(parts[2]) : 0;
      var vbH = parts.length === 4 ? parseFloat(parts[3]) : 0;
      if (!(vbW > 0 && vbH > 0)) {
        safeReportError(reqId, 'invalid_viewbox');
        return;
      }

      var emPx = (fontSizePx > 0 ? fontSizePx : 16) * (displayMode ? 1.15 : 1.05);
      var cssW = Math.ceil((vbW / 1000.0) * emPx);
      var cssH = Math.ceil((vbH / 1000.0) * emPx);
      if (cssW < 6) cssW = 6;
      if (cssW > 2400) cssW = 2400;
      if (cssH < 12) cssH = 12;
      if (cssH > 800) cssH = 800;

      var padX = displayMode ? 12 : 2;
      var padY = displayMode ? 10 : 2;
      var totalCssW = cssW + padX * 2;
      var totalCssH = cssH + padY * 2;

      var scale = density && density > 0 ? density : 2.0;
      if (scale < 1.5) scale = 1.5;
      if (scale > 3.0) scale = 3.0;
      var maxPxW = 3600;
      var maxPxH = 1400;
      if (totalCssW * scale > maxPxW) scale = maxPxW / totalCssW;
      if (totalCssH * scale > maxPxH) scale = maxPxH / totalCssH;

      var canvasW = Math.max(1, Math.round(totalCssW * scale));
      var canvasH = Math.max(1, Math.round(totalCssH * scale));
      var resolvedColor = String(colorHex || '#FFFFFF');

      svg.setAttribute('xmlns', 'http://www.w3.org/2000/svg');
      svg.setAttribute('xmlns:xlink', 'http://www.w3.org/1999/xlink');
      svg.setAttribute('width', cssW + 'px');
      svg.setAttribute('height', cssH + 'px');
      svg.setAttribute('color', resolvedColor);
      svg.setAttribute('fill', resolvedColor);
      svg.removeAttribute('style');

      var svgStr = new XMLSerializer().serializeToString(svg);
      svgStr = svgStr.replace(/currentColor/g, resolvedColor);
      wrapper = null;

      var dataUrl = 'data:image/svg+xml;base64,' + utf8ToBase64(svgStr);
      var img = new Image();
      img.onload = function() {
        try {
          var canvas = document.createElement('canvas');
          canvas.width = canvasW;
          canvas.height = canvasH;
          var ctx = canvas.getContext('2d');
          if (!ctx) {
            safeReportError(reqId, 'no_canvas');
            return;
          }
          ctx.clearRect(0, 0, canvasW, canvasH);
          ctx.drawImage(
            img,
            Math.round(padX * scale),
            Math.round(padY * scale),
            Math.round(cssW * scale),
            Math.round(cssH * scale)
          );
          var pngUrl = canvas.toDataURL('image/png');
          var prefix = 'data:image/png;base64,';
          var b64 = pngUrl.indexOf(prefix) === 0 ? pngUrl.substring(prefix.length) : '';
          if (!b64) {
            safeReportError(reqId, 'empty_png');
            return;
          }
          if (window.AndroidMathBridge && typeof window.AndroidMathBridge.onRendered === 'function') {
            window.AndroidMathBridge.onRendered(reqId, b64, totalCssW, totalCssH);
          } else {
            safeReportError(reqId, 'no_bridge');
          }
        } catch (err) {
          safeReportError(reqId, err);
        }
      };
      img.onerror = function() {
        safeReportError(reqId, 'img_error');
      };
      img.src = dataUrl;
    } catch (e) {
      safeReportError(reqId, e);
    }
  };
</script>
</head>
<body></body>
</html>"""
}

private class MathJaxBridge {
    @JavascriptInterface
    fun onReady() {
        MathJaxBitmapEngine.onEngineReady()
    }

    @JavascriptInterface
    fun onRendered(reqId: Int, base64Png: String, widthDp: Int, heightDp: Int) {
        MathJaxBitmapEngine.onFormulaRendered(reqId, base64Png, widthDp, heightDp)
    }

    @JavascriptInterface
    fun onError(reqId: Int, reason: String) {
        MathJaxBitmapEngine.onFormulaError(reqId, reason)
    }
}

/**
 * Singleton offscreen MathJax-to-PNG renderer.
 * Ensures at most ONE hidden WebView ever exists, strictly outside LazyColumn/Compose scroll lists,
 * eliminating hardware-accelerated WebView crashes and removing any formula-count cap.
 */
object MathJaxBitmapEngine {
    private val bitmapCache = object : LruCache<String, RenderedMathBitmap>(MAX_CACHE_KB) {
        override fun sizeOf(key: String, value: RenderedMathBitmap): Int {
            val bytes = value.bitmap.width.toLong() * value.bitmap.height.toLong() * 4L
            return (bytes / 1024L).toInt().coerceAtLeast(1)
        }
    }

    private val failedKeys = Collections.synchronizedSet(LinkedHashSet<String>())
    private val inFlightByKey = ConcurrentHashMap<String, CompletableDeferred<RenderedMathBitmap?>>()
    private val pendingByReqId = ConcurrentHashMap<Int, Pair<String, CompletableDeferred<RenderedMathBitmap?>>>()
    private val reqIdGen = AtomicInteger(1)
    private val renderMutex = Mutex()
    private val recoveryAttempts = AtomicInteger(0)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val decodeScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val engineRequested = MutableStateFlow(false)
    val engineGeneration = MutableStateFlow(0)

    @Volatile
    private var activeWebView: WebView? = null

    @Volatile
    private var readyDeferred: CompletableDeferred<Boolean> = CompletableDeferred()

    fun cacheKey(
        latex: String,
        displayMode: Boolean,
        colorHex: String,
        fontSizePx: Int,
        density: Float
    ): String {
        val densityBucket = (density * 10f).roundToInt().coerceIn(5, 60)
        return "${if (displayMode) "D" else "I"}|$colorHex|$fontSizePx|$densityBucket|$latex"
    }

    fun getCached(key: String): RenderedMathBitmap? = bitmapCache.get(key)

    private fun markFailed(key: String) {
        synchronized(failedKeys) {
            if (failedKeys.size >= MAX_FAILED_KEYS) {
                val it = failedKeys.iterator()
                if (it.hasNext()) {
                    it.next()
                    it.remove()
                }
            }
            failedKeys.add(key)
        }
    }

    internal fun onWebViewCreated(webView: WebView) {
        activeWebView = webView
        if (readyDeferred.isCompleted) {
            readyDeferred = CompletableDeferred()
        }
    }

    internal fun onWebViewReleased(webView: WebView) {
        if (activeWebView === webView) {
            activeWebView = null
        }
    }

    internal fun onEngineReady() {
        recoveryAttempts.set(0)
        readyDeferred.complete(true)
    }

    internal fun onRendererProcessGone() {
        val pendingSnapshot = pendingByReqId.values.toList()
        pendingByReqId.clear()
        for ((_, deferred) in pendingSnapshot) {
            deferred.complete(null)
        }
        activeWebView = null
        readyDeferred = CompletableDeferred()
        if (recoveryAttempts.incrementAndGet() <= MAX_RECOVERY_ATTEMPTS) {
            mainHandler.post {
                engineGeneration.value = engineGeneration.value + 1
            }
        }
    }

    internal fun onFormulaRendered(reqId: Int, base64Png: String, widthDp: Int, heightDp: Int) {
        val entry = pendingByReqId.remove(reqId) ?: return
        val (key, deferred) = entry
        if (base64Png.isBlank() || widthDp <= 0 || heightDp <= 0) {
            markFailed(key)
            deferred.complete(null)
            return
        }
        decodeScope.launch {
            var transientFailure = false
            val rendered = try {
                val bytes = Base64.decode(base64Png, Base64.DEFAULT)
                val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                if (decoded != null && decoded.width > 0 && decoded.height > 0) {
                    RenderedMathBitmap(
                        bitmap = decoded.asImageBitmap(),
                        widthDp = widthDp.coerceIn(6, 2400),
                        heightDp = heightDp.coerceIn(12, 800)
                    )
                } else {
                    null
                }
            } catch (_: OutOfMemoryError) {
                transientFailure = true
                null
            } catch (_: Throwable) {
                null
            }

            if (rendered != null) {
                bitmapCache.put(key, rendered)
                deferred.complete(rendered)
            } else {
                if (!transientFailure) {
                    markFailed(key)
                }
                deferred.complete(null)
            }
        }
    }

    internal fun onFormulaError(reqId: Int, reason: String) {
        val entry = pendingByReqId.remove(reqId) ?: return
        if (reason != "not_ready") {
            markFailed(entry.first)
        }
        entry.second.complete(null)
    }

    suspend fun render(
        latex: String,
        displayMode: Boolean,
        colorHex: String,
        fontSizePx: Int,
        density: Float
    ): RenderedMathBitmap? {
        if (latex.isBlank()) return null
        val clampedDensity = density.coerceIn(1.0f, 4.0f)
        val key = cacheKey(latex, displayMode, colorHex, fontSizePx, clampedDensity)
        bitmapCache.get(key)?.let { return it }
        if (failedKeys.contains(key)) return null

        val created = CompletableDeferred<RenderedMathBitmap?>()
        val existing = inFlightByKey.putIfAbsent(key, created)
        if (existing != null) {
            return existing.await()
        }

        return try {
            val result = renderInternal(
                key = key,
                latex = latex,
                displayMode = displayMode,
                colorHex = colorHex,
                fontSizePx = fontSizePx,
                density = clampedDensity
            )
            created.complete(result)
            result
        } catch (e: CancellationException) {
            created.complete(null)
            throw e
        } catch (_: Throwable) {
            created.complete(null)
            null
        } finally {
            inFlightByKey.remove(key, created)
        }
    }

    private suspend fun renderInternal(
        key: String,
        latex: String,
        displayMode: Boolean,
        colorHex: String,
        fontSizePx: Int,
        density: Float
    ): RenderedMathBitmap? {
        if (!engineRequested.value) {
            engineRequested.value = true
        }
        return renderMutex.withLock {
            bitmapCache.get(key)?.let { return@withLock it }
            if (failedKeys.contains(key)) return@withLock null

            val isReady = withTimeoutOrNull(ENGINE_READY_TIMEOUT_MS) {
                readyDeferred.await()
            } ?: false
            if (!isReady) return@withLock null

            val webView = activeWebView ?: return@withLock null
            val reqId = reqIdGen.getAndIncrement()
            val reqDeferred = CompletableDeferred<RenderedMathBitmap?>()
            pendingByReqId[reqId] = key to reqDeferred

            val jsCall = StringBuilder()
                .append("window.renderFormula && window.renderFormula(")
                .append(reqId)
                .append(',')
                .append(JSONObject.quote(latex))
                .append(',')
                .append(displayMode)
                .append(',')
                .append(JSONObject.quote(colorHex))
                .append(',')
                .append(fontSizePx)
                .append(',')
                .append(String.format(Locale.US, "%.2f", density))
                .append(");")
                .toString()

            mainHandler.post {
                val target = activeWebView
                if (target === webView) {
                    runCatching {
                        target.evaluateJavascript(jsCall, null)
                    }.onFailure {
                        pendingByReqId.remove(reqId)
                        reqDeferred.complete(null)
                    }
                } else {
                    pendingByReqId.remove(reqId)
                    reqDeferred.complete(null)
                }
            }

            try {
                withTimeoutOrNull(FORMULA_RENDER_TIMEOUT_MS) {
                    reqDeferred.await()
                }
            } finally {
                pendingByReqId.remove(reqId)
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun configureMathJaxHostWebView(webView: WebView) {
    webView.setBackgroundColor(AndroidColor.TRANSPARENT)
    webView.setLayerType(View.LAYER_TYPE_SOFTWARE, null)
    webView.isVerticalScrollBarEnabled = false
    webView.isHorizontalScrollBarEnabled = false
    webView.isFocusable = false
    webView.isClickable = false
    webView.isLongClickable = false
    webView.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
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

/**
 * Mounts the single hidden offscreen MathJax WebView lazily once any formula is requested.
 * Must be placed ONCE at the app root, completely outside scrollable containers.
 */
@Composable
fun MathJaxEngineHost() {
    val requested by MathJaxBitmapEngine.engineRequested.collectAsState()
    if (!requested) return
    val generation by MathJaxBitmapEngine.engineGeneration.collectAsState()
    val html = remember { buildMathJaxRendererHtml() }

    key(generation) {
        AndroidView(
            factory = { ctx ->
                runCatching {
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(1, 1)
                        configureMathJaxHostWebView(this)
                        webViewClient = object : WebViewClient() {
                            override fun onRenderProcessGone(
                                view: WebView?,
                                detail: RenderProcessGoneDetail?
                            ): Boolean {
                                MathJaxBitmapEngine.onRendererProcessGone()
                                return true
                            }
                        }
                        addJavascriptInterface(MathJaxBridge(), "AndroidMathBridge")
                        MathJaxBitmapEngine.onWebViewCreated(this)
                        loadDataWithBaseURL(MATHJAX_BASE_URL, html, "text/html", "UTF-8", null)
                    }
                }.getOrElse {
                    View(ctx)
                }
            },
            onRelease = { view ->
                if (view is WebView) {
                    MathJaxBitmapEngine.onWebViewReleased(view)
                    runCatching {
                        view.stopLoading()
                        view.removeJavascriptInterface("AndroidMathBridge")
                        view.destroy()
                    }
                }
            },
            modifier = Modifier
                .size(1.dp)
                .alpha(0f)
        )
    }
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
    val hScrollState = rememberScrollState()

    LaunchedEffect(isCopied) {
        if (isCopied) {
            delay(2000L)
            isCopied = false
        }
    }

    val textColorHex = MaterialTheme.colorScheme.onSurface.toCssHex()
    val fontSizePx = 16
    val cacheKey = remember(latex, textColorHex, fontSizePx, density.density) {
        MathJaxBitmapEngine.cacheKey(
            latex = latex,
            displayMode = true,
            colorHex = textColorHex,
            fontSizePx = fontSizePx,
            density = density.density
        )
    }
    val rendered by produceState<RenderedMathBitmap?>(
        initialValue = if (isStreaming) null else MathJaxBitmapEngine.getCached(cacheKey),
        key1 = cacheKey,
        key2 = isStreaming
    ) {
        value = if (isStreaming) {
            null
        } else {
            MathJaxBitmapEngine.render(
                latex = latex,
                displayMode = true,
                colorHex = textColorHex,
                fontSizePx = fontSizePx,
                density = density.density
            )
        }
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
                    if (!isStreaming && hScrollState.maxValue > 0) {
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

            val currentBitmap = rendered
            if (isStreaming || currentBitmap == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(hScrollState)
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
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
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
                            .horizontalScroll(hScrollState)
                    ) {
                        Box(
                            modifier = Modifier.widthIn(min = containerWidthDp),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                bitmap = currentBitmap.bitmap,
                                contentDescription = fallbackAnnotated.text.ifBlank { latex },
                                contentScale = ContentScale.FillBounds,
                                modifier = Modifier
                                    .width(currentBitmap.widthDp.dp)
                                    .height(currentBitmap.heightDp.dp)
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
    rawText: String,
    segments: List<InlineMathSegment>,
    style: TextStyle,
    fontStyle: FontStyle?,
    textColor: Color,
    primaryColor: Color,
    codeTextColor: Color,
    codeBgColor: Color,
    linkInteractionListener: LinkInteractionListener?,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val initialWidthDp = (LocalConfiguration.current.screenWidthDp - 48).coerceAtLeast(160).dp
    var containerWidthDp by remember { mutableStateOf(initialWidthDp) }
    val fontSizeSp = if (style.fontSize.value > 0f) style.fontSize.value else 16f
    val fontSizePx = fontSizeSp.roundToInt().coerceAtLeast(12)
    val textColorHex = textColor.toCssHex()

    val richLatexItems = remember(segments) {
        segments.mapNotNull { seg ->
            if (seg is InlineMathSegment.Math && needsRichKaTeXWebView(listOf(seg))) {
                seg.latex
            } else {
                null
            }
        }.distinct()
    }

    val initialMap = remember(richLatexItems, textColorHex, fontSizePx, density.density) {
        buildMap {
            for (tex in richLatexItems) {
                val key = MathJaxBitmapEngine.cacheKey(
                    latex = tex,
                    displayMode = false,
                    colorHex = textColorHex,
                    fontSizePx = fontSizePx,
                    density = density.density
                )
                MathJaxBitmapEngine.getCached(key)?.let { put(tex, it) }
            }
        }
    }

    val renderedMap by produceState<Map<String, RenderedMathBitmap>>(
        initialValue = initialMap,
        key1 = richLatexItems,
        key2 = textColorHex,
        key3 = "$fontSizePx|${density.density}"
    ) {
        if (richLatexItems.isEmpty()) {
            value = emptyMap()
            return@produceState
        }
        val current = initialMap.toMutableMap()
        value = current.toMap()
        for (tex in richLatexItems) {
            if (current.containsKey(tex)) continue
            val bmp = MathJaxBitmapEngine.render(
                latex = tex,
                displayMode = false,
                colorHex = textColorHex,
                fontSizePx = fontSizePx,
                density = density.density
            )
            if (bmp != null) {
                current[tex] = bmp
                value = current.toMap()
            }
        }
    }

    val (annotated, placeholders) = remember(
        rawText,
        renderedMap.keys,
        primaryColor,
        codeTextColor,
        codeBgColor,
        linkInteractionListener
    ) {
        buildInlineMarkdownWithMath(
            text = rawText,
            primaryColor = primaryColor,
            codeColor = codeTextColor,
            codeBg = codeBgColor,
            richMathLatexSet = renderedMap.keys,
            linkInteractionListener = linkInteractionListener
        )
    }

    val inlineContent = remember(placeholders, renderedMap, containerWidthDp, density) {
        val maxInlineWidthDp = (containerWidthDp.value - 8f).coerceAtLeast(120f)
        buildMap<String, InlineTextContent> {
            for (spec in placeholders) {
                val bmp = renderedMap[spec.latex] ?: continue
                val rawW = bmp.widthDp.toFloat().coerceAtLeast(6f)
                val rawH = bmp.heightDp.toFloat().coerceAtLeast(12f)
                val scale = if (rawW > maxInlineWidthDp) maxInlineWidthDp / rawW else 1f
                val displayWDp = rawW * scale
                val displayHDp = rawH * scale
                val widthSp = with(density) { displayWDp.dp.toSp() }
                val heightSp = with(density) { displayHDp.dp.toSp() }
                put(
                    spec.id,
                    InlineTextContent(
                        placeholder = Placeholder(
                            width = widthSp,
                            height = heightSp,
                            placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter
                        )
                    ) {
                        Image(
                            bitmap = bmp.bitmap,
                            contentDescription = spec.altText,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                )
            }
        }
    }

    Text(
        text = annotated,
        inlineContent = inlineContent,
        style = style,
        fontStyle = fontStyle,
        color = textColor,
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
    )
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
