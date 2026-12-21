package com.androidworkspace.ui.chat

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color as AndroidColor
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebSettings
import android.webkit.WebView
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.androidworkspace.ui.i18n.AppLocalization
import com.androidworkspace.ui.i18n.t
import kotlinx.coroutines.delay
import org.json.JSONObject

private const val KATEX_BASE_URL = "file:///android_asset/katex/"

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

private fun formatInlineTextToHtml(rawText: String): String {
    val tokenRegex = Regex("""(`[^`]+`|\*\*\*[^*]+\*\*\*|\*\*[^*]+\*\*|\*[^*]+\*|~~[^~]+~~)""")
    val sb = StringBuilder()
    var last = 0
    for (match in tokenRegex.findAll(rawText)) {
        if (match.range.first > last) {
            sb.append(escapeHtml(rawText.substring(last, match.range.first)))
        }
        val tok = match.value
        when {
            tok.startsWith("`") && tok.endsWith("`") && tok.length >= 2 -> {
                sb.append("<code>").append(escapeHtml(tok.substring(1, tok.length - 1))).append("</code>")
            }
            tok.startsWith("***") && tok.endsWith("***") && tok.length >= 6 -> {
                sb.append("<strong><em>").append(escapeHtml(tok.substring(3, tok.length - 3))).append("</em></strong>")
            }
            tok.startsWith("**") && tok.endsWith("**") && tok.length >= 4 -> {
                sb.append("<strong>").append(escapeHtml(tok.substring(2, tok.length - 2))).append("</strong>")
            }
            tok.startsWith("*") && tok.endsWith("*") && tok.length >= 2 -> {
                sb.append("<em>").append(escapeHtml(tok.substring(1, tok.length - 1))).append("</em>")
            }
            tok.startsWith("~~") && tok.endsWith("~~") && tok.length >= 4 -> {
                sb.append("<del>").append(escapeHtml(tok.substring(2, tok.length - 2))).append("</del>")
            }
            else -> sb.append(escapeHtml(tok))
        }
        last = match.range.last + 1
    }
    if (last < rawText.length) {
        sb.append(escapeHtml(rawText.substring(last)))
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
    overflow-y: hidden;
    overflow-x: hidden;
    font-size: 16px;
  }
  #wrap {
    padding: 10px 12px;
    overflow-x: auto;
    -webkit-overflow-scrolling: touch;
    text-align: center;
  }
  .katex-display {
    margin: 0.15em 0 !important;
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
  function reportHeight() {
    try {
      var wrap = document.getElementById('wrap');
      var h = Math.ceil(wrap ? wrap.scrollHeight : document.body.scrollHeight);
      if (window.AndroidMath && typeof window.AndroidMath.onHeight === 'function') {
        window.AndroidMath.onHeight(h);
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
  reportHeight();
  window.addEventListener('load', reportHeight);
  setTimeout(reportHeight, 120);
  setTimeout(reportHeight, 350);
  if (document.fonts && document.fonts.ready) {
    document.fonts.ready.then(reportHeight, reportHeight);
  }
  if (window.requestAnimationFrame) {
    window.requestAnimationFrame(reportHeight);
  }
</script>
</body>
</html>"""
}

private fun buildInlineMathHtml(
    segments: List<InlineMathSegment>,
    textColorHex: String,
    codeColorHex: String,
    codeBgRgba: String,
    fontSizeSp: Float,
    isItalic: Boolean
): String {
    val bodyHtml = StringBuilder()
    for (seg in segments) {
        when (seg) {
            is InlineMathSegment.Text -> bodyHtml.append(formatInlineTextToHtml(seg.text))
            is InlineMathSegment.Math -> {
                val escapedTex = escapeHtml(seg.latex)
                bodyHtml.append("<span class=\"km\" data-tex=\"").append(escapedTex).append("\">")
                    .append(escapedTex)
                    .append("</span>")
            }
        }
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
    overflow-x: auto;
    overflow-y: hidden;
    -webkit-overflow-scrolling: touch;
  }
  #wrap {
    padding: 2px 0;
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
    white-space: nowrap;
  }
</style>
</head>
<body>
<div id="wrap">$bodyHtml</div>
<script src="katex.min.js"></script>
<script>
  function reportHeight() {
    try {
      var wrap = document.getElementById('wrap');
      var h = Math.ceil(wrap ? wrap.scrollHeight : document.body.scrollHeight);
      if (window.AndroidMath && typeof window.AndroidMath.onHeight === 'function') {
        window.AndroidMath.onHeight(h);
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
  reportHeight();
  window.addEventListener('load', reportHeight);
  setTimeout(reportHeight, 120);
  setTimeout(reportHeight, 350);
  if (document.fonts && document.fonts.ready) {
    document.fonts.ready.then(reportHeight, reportHeight);
  }
  if (window.requestAnimationFrame) {
    window.requestAnimationFrame(reportHeight);
  }
</script>
</body>
</html>"""
}

private class MathHeightBridge(private val onMeasured: (Int) -> Unit) {
    @JavascriptInterface
    fun onHeight(cssHeightPx: Int) {
        if (cssHeightPx > 0) {
            onMeasured(cssHeightPx)
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun configureMathWebView(webView: WebView) {
    webView.setBackgroundColor(AndroidColor.TRANSPARENT)
    webView.isVerticalScrollBarEnabled = false
    webView.isHorizontalScrollBarEnabled = false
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
fun KaTeXDisplayBlockCard(
    latex: String,
    isStreaming: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isCopied by remember { mutableStateOf(false) }
    var webViewFailed by remember(latex) { mutableStateOf(false) }
    var measuredHeightDp by remember(latex) { mutableIntStateOf(64) }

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
    val fallbackText = remember(latex) {
        LatexUnicodeFormatter.formatToReadableUnicode(latex)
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
                Text(
                    text = t("MATH", "FÓRMULA"),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = fallbackText.ifBlank { latex },
                        fontSize = 16.sp,
                        lineHeight = 22.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            } else {
                val safeHeight = measuredHeightDp.coerceIn(44, 900).dp
                AndroidView(
                    factory = { ctx ->
                        runCatching {
                            WebView(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.WRAP_CONTENT
                                )
                                configureMathWebView(this)
                                addJavascriptInterface(
                                    MathHeightBridge { h ->
                                        post { measuredHeightDp = h.coerceIn(44, 900) }
                                    },
                                    "AndroidMath"
                                )
                                tag = html
                                loadDataWithBaseURL(KATEX_BASE_URL, html, "text/html", "UTF-8", null)
                            }
                        }.getOrElse {
                            webViewFailed = true
                            android.view.View(ctx)
                        }
                    },
                    update = { view ->
                        if (view is WebView && view.tag != html) {
                            view.tag = html
                            view.loadDataWithBaseURL(KATEX_BASE_URL, html, "text/html", "UTF-8", null)
                        }
                    },
                    onRelease = { view ->
                        if (view is WebView) {
                            runCatching {
                                view.stopLoading()
                                view.removeJavascriptInterface("AndroidMath")
                                view.destroy()
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(safeHeight)
                )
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
    modifier: Modifier = Modifier
) {
    val textColorHex = textColor.toCssHex()
    val codeColorHex = codeTextColor.toCssHex()
    val codeBgRgba = codeBgColor.toCssRgba()
    val html = remember(segments, textColorHex, codeColorHex, codeBgRgba, fontSizeSp, isItalic) {
        buildInlineMathHtml(
            segments = segments,
            textColorHex = textColorHex,
            codeColorHex = codeColorHex,
            codeBgRgba = codeBgRgba,
            fontSizeSp = fontSizeSp,
            isItalic = isItalic
        )
    }
    var webViewFailed by remember(html) { mutableStateOf(false) }
    var measuredHeightDp by remember(html) { mutableIntStateOf(36) }

    if (webViewFailed) {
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
            modifier = modifier
        )
    } else {
        val safeHeight = measuredHeightDp.coerceIn(28, 900).dp
        AndroidView(
            factory = { ctx ->
                runCatching {
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        )
                        configureMathWebView(this)
                        addJavascriptInterface(
                            MathHeightBridge { h ->
                                post { measuredHeightDp = h.coerceIn(28, 900) }
                            },
                            "AndroidMath"
                        )
                        tag = html
                        loadDataWithBaseURL(KATEX_BASE_URL, html, "text/html", "UTF-8", null)
                    }
                }.getOrElse {
                    webViewFailed = true
                    android.view.View(ctx)
                }
            },
            update = { view ->
                if (view is WebView && view.tag != html) {
                    view.tag = html
                    view.loadDataWithBaseURL(KATEX_BASE_URL, html, "text/html", "UTF-8", null)
                }
            },
            onRelease = { view ->
                if (view is WebView) {
                    runCatching {
                        view.stopLoading()
                        view.removeJavascriptInterface("AndroidMath")
                        view.destroy()
                    }
                }
            },
            modifier = modifier
                .fillMaxWidth()
                .height(safeHeight)
        )
    }
}

/**
 * Renders simple inline LaTeX into a Compose AnnotatedString using Unicode math symbols
 * plus real superscript/subscript BaselineShift spans.
 */
fun appendInlineLatexToAnnotatedString(builder: AnnotatedString.Builder, rawLatex: String) {
    val formatted = LatexUnicodeFormatter.formatToReadableUnicode(rawLatex)
    var i = 0
    while (i < formatted.length) {
        val ch = formatted[i]
        if ((ch == '^' || ch == '_') && i + 1 < formatted.length) {
            val isSup = ch == '^'
            val start = i + 1
            val scriptText: String
            if (formatted[start] == '(') {
                val close = formatted.indexOf(')', start + 1)
                if (close > start) {
                    scriptText = formatted.substring(start + 1, close)
                    i = close + 1
                } else {
                    builder.append(ch)
                    i++
                    continue
                }
            } else {
                scriptText = formatted[start].toString()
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
        builder.append(ch)
        i++
    }
}
