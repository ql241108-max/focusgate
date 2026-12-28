package com.focusgate.app

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONObject

class LockActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_TARGET_PKG = "target_pkg"
        const val EXTRA_TARGET_NAME = "target_name"
        const val EXTRA_STANDALONE_MODE = "standalone_mode"
    }

    private lateinit var webView: WebView
    private var targetPkg: String = ""
    private var targetName: String = ""
    private var isStandaloneMode: Boolean = false

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        readIntentExtras(intent)

        webView = WebView(this).apply {
            setBackgroundColor(Color.parseColor("#090D16"))
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.allowFileAccess = true
            settings.cacheMode = WebSettings.LOAD_DEFAULT
            webViewClient = WebViewClient()
            webChromeClient = object : WebChromeClient() {
                override fun onPermissionRequest(request: PermissionRequest?) {
                    runOnUiThread {
                        request?.grant(request.resources)
                    }
                }
            }
            addJavascriptInterface(AndroidBridge(), "AndroidBridge")
        }

        setContentView(webView)
        loadFocusGateUrl()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (isStandaloneMode) {
                    finish()
                } else {
                    // Hard lock: pressing Back goes to Home screen instead of the locked app
                    goToHomeScreen()
                }
            }
        })
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readIntentExtras(intent)
        loadFocusGateUrl()
    }

    private fun readIntentExtras(inIntent: Intent?) {
        targetPkg = inIntent?.getStringExtra(EXTRA_TARGET_PKG) ?: ""
        targetName = inIntent?.getStringExtra(EXTRA_TARGET_NAME) ?: ""
        isStandaloneMode = inIntent?.getBooleanExtra(EXTRA_STANDALONE_MODE, false) ?: false
    }

    private fun loadFocusGateUrl() {
        val url = if (!isStandaloneMode && targetPkg.isNotBlank()) {
            val encPkg = Uri.encode(targetPkg)
            val encName = Uri.encode(targetName.ifBlank { targetPkg })
            "file:///android_asset/index.html?nativeLock=1&pkg=$encPkg&appName=$encName"
        } else {
            "file:///android_asset/index.html"
        }
        webView.loadUrl(url)
    }

    private fun goToHomeScreen() {
        val home = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(home)
        finish()
    }

    override fun onDestroy() {
        webView.destroy()
        super.onDestroy()
    }

    inner class AndroidBridge {
        @JavascriptInterface
        fun unlockCurrentApp(minutes: Int) {
            runOnUiThread {
                if (targetPkg.isNotBlank()) {
                    LockPrefs.grantUnlock(this@LockActivity, targetPkg, minutes)
                    val launch = packageManager.getLaunchIntentForPackage(targetPkg)
                    finish()
                    if (launch != null) {
                        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        startActivity(launch)
                    }
                } else {
                    finish()
                }
            }
        }

        @JavascriptInterface
        fun goHome() {
            runOnUiThread {
                goToHomeScreen()
            }
        }

        @JavascriptInterface
        fun getLockedAppInfo(): String {
            return JSONObject().apply {
                put("packageName", targetPkg)
                put("appName", targetName)
                put("nativeLock", !isStandaloneMode && targetPkg.isNotBlank())
            }.toString()
        }
    }
}
