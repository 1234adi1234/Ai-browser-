package com.example.domain.browser

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import com.example.domain.models.InteractiveElement
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import java.io.File
import java.io.FileOutputStream

class BrowserController {

    private var activeWebView: WebView? = null

    private val _currentUrl = MutableStateFlow("https://www.google.com")
    val currentUrl: StateFlow<String> = _currentUrl.asStateFlow()

    private val _pageTitle = MutableStateFlow("Google")
    val pageTitle: StateFlow<String> = _pageTitle.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _tabs = MutableStateFlow(listOf("https://www.google.com"))
    val tabs: StateFlow<List<String>> = _tabs.asStateFlow()

    private val _activeTabIdx = MutableStateFlow(0)
    val activeTabIdx: StateFlow<Int> = _activeTabIdx.asStateFlow()

    private val _downloads = MutableStateFlow(listOf<String>())
    val downloads: StateFlow<List<String>> = _downloads.asStateFlow()

    fun bindWebView(webView: WebView) {
        activeWebView = webView
        _currentUrl.value = webView.url ?: "about:blank"
        _pageTitle.value = webView.title ?: "Empty Page"
    }

    fun unbindWebView() {
        activeWebView = null
    }

    fun updateUrl(url: String) {
        _currentUrl.value = url
        val currentList = _tabs.value.toMutableList()
        if (_activeTabIdx.value in currentList.indices) {
            currentList[_activeTabIdx.value] = url
            _tabs.value = currentList
        }
    }

    fun updateLoading(loading: Boolean) {
        _isLoading.value = loading
    }

    fun updateTitle(title: String) {
        _pageTitle.value = title
    }

    // --- Action Methods ---

    fun loadUrl(url: String) {
        Handler(Looper.getMainLooper()).post {
            var finalUrl = url.trim()
            if (!finalUrl.startsWith("http://") && !finalUrl.startsWith("https://")) {
                finalUrl = "https://$finalUrl"
            }
            activeWebView?.loadUrl(finalUrl)
            _currentUrl.value = finalUrl
        }
    }

    fun navigateBack(): Boolean {
        var success = false
        Handler(Looper.getMainLooper()).post {
            if (activeWebView?.canGoBack() == true) {
                activeWebView?.goBack()
                success = true
            }
        }
        return success
    }

    fun navigateForward(): Boolean {
        var success = false
        Handler(Looper.getMainLooper()).post {
            if (activeWebView?.canGoForward() == true) {
                activeWebView?.goForward()
                success = true
            }
        }
        return success
    }

    fun refreshPage() {
        Handler(Looper.getMainLooper()).post {
            activeWebView?.reload()
        }
    }

    fun executeJs(script: String, callback: (String) -> Unit) {
        Handler(Looper.getMainLooper()).post {
            activeWebView?.evaluateJavascript(script) { result ->
                callback(result ?: "null")
            }
        }
    }

    fun clickElement(selector: String, onResult: (Boolean, String) -> Unit) {
        val cleanSelector = selector.replace("'", "\\'")
        val script = """
            (function() {
              const sel = '$cleanSelector';
              let el = document.querySelector(sel);
              if (!el) {
                try {
                  const result = document.evaluate(sel, document, null, XPathResult.FIRST_ORDERED_NODE_TYPE, null);
                  el = result.singleNodeValue;
                } catch(e) {}
              }
              if (!el && sel.startsWith('index:')) {
                const idx = parseInt(sel.split(':')[1]);
                const elements = document.querySelectorAll('button, a, input, select, textarea, [role="button"], [onclick]');
                el = elements[idx];
              }
              if (el) {
                el.scrollIntoView({ behavior: 'smooth', block: 'center' });
                
                // Highlight element visibly
                const originalOutline = el.style.outline;
                el.style.outline = '4px solid #ef4444';
                setTimeout(() => {
                  el.style.outline = originalOutline;
                }, 1000);
                
                // Simulate click
                el.click();
                
                // If it's a visual element inside form, trigger submit if necessary
                return "SUCCESS: Clicked element";
              }
              return "ERROR: Element not found with selector: " + sel;
            })()
        """.trimIndent()

        executeJs(script) { result ->
            val cleanResult = result.removePrefix("\"").removeSuffix("\"").trim()
            val ok = cleanResult.startsWith("SUCCESS")
            onResult(ok, cleanResult)
        }
    }

    fun fillForm(selector: String, text: String, onResult: (Boolean, String) -> Unit) {
        val cleanSelector = selector.replace("'", "\\'")
        val cleanText = text.replace("'", "\\'")
        val script = """
            (function() {
              const sel = '$cleanSelector';
              const val = '$cleanText';
              let el = document.querySelector(sel);
              if (!el) {
                try {
                  const result = document.evaluate(sel, document, null, XPathResult.FIRST_ORDERED_NODE_TYPE, null);
                  el = result.singleNodeValue;
                } catch(e) {}
              }
              if (!el && sel.startsWith('index:')) {
                const idx = parseInt(sel.split(':')[1]);
                const elements = document.querySelectorAll('button, a, input, select, textarea, [role="button"], [onclick]');
                el = elements[idx];
              }
              if (el) {
                el.scrollIntoView({ behavior: 'smooth', block: 'center' });
                el.value = val;
                
                // Fire input/change events so react/vue/angular registers change
                el.dispatchEvent(new Event('input', { bubbles: true }));
                el.dispatchEvent(new Event('change', { bubbles: true }));
                return "SUCCESS: Filled form element";
              }
              return "ERROR: Element not found with selector: " + sel;
            })()
        """.trimIndent()

        executeJs(script) { result ->
            val cleanResult = result.removePrefix("\"").removeSuffix("\"").trim()
            val ok = cleanResult.startsWith("SUCCESS")
            onResult(ok, cleanResult)
        }
    }

    fun scroll(direction: String, onResult: (Boolean, String) -> Unit) {
        val script = when (direction.lowercase()) {
            "down" -> "window.scrollBy({ top: 400, behavior: 'smooth' }); 'SUCCESS: Scrolled down'"
            "up" -> "window.scrollBy({ top: -400, behavior: 'smooth' }); 'SUCCESS: Scrolled up'"
            "top" -> "window.scrollTo({ top: 0, behavior: 'smooth' }); 'SUCCESS: Scrolled to top'"
            "bottom" -> "window.scrollTo({ top: document.body.scrollHeight, behavior: 'smooth' }); 'SUCCESS: Scrolled to bottom'"
            else -> "'ERROR: Invalid direction'"
        }
        executeJs(script) { result ->
            val cleanResult = result.removePrefix("\"").removeSuffix("\"").trim()
            onResult(cleanResult.startsWith("SUCCESS"), cleanResult)
        }
    }

    fun getInteractiveMap(callback: (List<InteractiveElement>) -> Unit) {
        val script = """
            (function() {
              const elements = document.querySelectorAll('button, a, input, select, textarea, [role="button"], [onclick]');
              let results = [];
              elements.forEach((el, index) => {
                const rect = el.getBoundingClientRect();
                const isVisible = rect.width > 0 && rect.height > 0 && window.getComputedStyle(el).display !== 'none';
                if (isVisible) {
                  const text = (el.innerText || el.placeholder || el.value || el.title || el.getAttribute('aria-label') || '').trim();
                  const tag = el.tagName.toLowerCase();
                  const id = el.id || '';
                  const type = el.type || '';
                  const classes = el.className || '';
                  results.push({
                    index: index,
                    tag: tag,
                    text: text.substring(0, 80),
                    id: id,
                    type: type,
                    classes: classes.substring(0, 50)
                  });
                }
              });
              return JSON.stringify(results.slice(0, 45));
            })()
        """.trimIndent()

        executeJs(script) { result ->
            val list = mutableListOf<InteractiveElement>()
            try {
                // evaluateJavascript returns JSON-encoded string sometimes, or raw values. Decode it properly.
                val rawJson = if (result.startsWith("\"") && result.endsWith("\"") && result.length > 2) {
                    // It is a JSON string containing JSON string, so we need tounescape it
                    // Simple replacement of escaped characters
                    result.substring(1, result.length - 1)
                        .replace("\\\"", "\"")
                        .replace("\\\\", "\\")
                        .replace("\\n", "\n")
                } else {
                    result
                }

                val arr = JSONArray(rawJson)
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    list.add(
                        InteractiveElement(
                            index = obj.getInt("index"),
                            tagName = obj.getString("tag"),
                            text = obj.getString("text"),
                            type = obj.optString("type", ""),
                            id = obj.optString("id", ""),
                            className = obj.optString("classes", "")
                        )
                    )
                }
            } catch (e: Exception) {
                Log.e("BrowserController", "Failed parsing elements map: ${e.localizedMessage}. Result: $result")
            }
            callback(list)
        }
    }

    fun captureScreenshot(context: Context, callback: (String?) -> Unit) {
        Handler(Looper.getMainLooper()).post {
            val view = activeWebView
            if (view == null) {
                callback(null)
                return@post
            }
            try {
                val width = view.width
                val height = view.height
                if (width <= 0 || height <= 0) {
                    callback(null)
                    return@post
                }
                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bitmap)
                view.draw(canvas)

                val name = "screenshot_${System.currentTimeMillis()}"
                val file = File(context.cacheDir, "$name.png")
                FileOutputStream(file).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 90, out)
                }
                callback(file.absolutePath)
            } catch (e: Exception) {
                Log.e("BrowserController", "Failed to capture screenshot: ${e.localizedMessage}")
                callback(null)
            }
        }
    }

    // --- Tab Management ---

    fun addNewTab(url: String = "https://www.google.com") {
        val currentTabs = _tabs.value.toMutableList()
        currentTabs.add(url)
        _tabs.value = currentTabs
        _activeTabIdx.value = currentTabs.size - 1
        loadUrl(url)
    }

    fun switchTab(index: Int) {
        if (index in _tabs.value.indices) {
            _activeTabIdx.value = index
            loadUrl(_tabs.value[index])
        }
    }

    fun closeTab(index: Int) {
        val currentTabs = _tabs.value.toMutableList()
        if (currentTabs.size <= 1) return // Keep at least one tab

        currentTabs.removeAt(index)
        _tabs.value = currentTabs

        val nextIndex = if (_activeTabIdx.value >= currentTabs.size) {
            currentTabs.size - 1
        } else {
            _activeTabIdx.value
        }
        _activeTabIdx.value = nextIndex
        loadUrl(currentTabs[nextIndex])
    }

    fun logDownload(fileName: String) {
        val currentDownloads = _downloads.value.toMutableList()
        currentDownloads.add(fileName)
        _downloads.value = currentDownloads
    }

    fun clearCacheAndCookies(context: Context) {
        Handler(Looper.getMainLooper()).post {
            activeWebView?.clearCache(true)
            CookieManager.getInstance().removeAllCookies(null)
            WebStorage.getInstance().deleteAllData()
        }
    }
}
