package com.avambella.localai.ui

import android.annotation.SuppressLint
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

/**
 * La interfaz visual se sirve desde los HTML originales de /design.
 * WebView conserva CSS, tipografía, animaciones, espaciados y componentes
 * del diseño del usuario en lugar de reconstruirlos de forma aproximada
 * con componentes Compose.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun OdinRoot() {
    val page = remember { mutableStateOf("chat") }

    BackHandler(enabled = page.value == "settings") {
        page.value = "chat"
    }

    key(page.value) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                WebView(context).apply {
                    setBackgroundColor(android.graphics.Color.BLACK)
                    isVerticalScrollBarEnabled = false
                    isHorizontalScrollBarEnabled = false
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = true
                    settings.allowContentAccess = false
                    settings.javaScriptCanOpenWindowsAutomatically = false
                    webChromeClient = WebChromeClient()
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView, url: String) {
                            super.onPageFinished(view, url)
                            view.evaluateJavascript(
                                """
                                (function () {
                                  if (window.__odinNavigationInstalled) return;
                                  window.__odinNavigationInstalled = true;
                                  var settingsButton = document.getElementById('btnDrawerSettings');
                                  if (settingsButton) {
                                    settingsButton.addEventListener('click', function () {
                                      if (window.OdinNative) window.OdinNative.openSettings();
                                    }, true);
                                  }
                                  document.querySelectorAll('.tab[data-tab="Chat"]').forEach(function (tab) {
                                    tab.addEventListener('click', function () {
                                      if (window.OdinNative) window.OdinNative.openChat();
                                    }, true);
                                  });
                                })();
                                """.trimIndent(),
                                null
                            )
                        }
                    }
                    addJavascriptInterface(
                        object {
                            @JavascriptInterface
                            fun openSettings() {
                                page.value = "settings"
                            }

                            @JavascriptInterface
                            fun openChat() {
                                page.value = "chat"
                            }
                        },
                        "OdinNative"
                    )
                    loadUrl(
                        if (page.value == "settings") {
                            "file:///android_asset/settings.html"
                        } else {
                            "file:///android_asset/chat.html"
                        }
                    )
                }
            }
        )
    }
}
