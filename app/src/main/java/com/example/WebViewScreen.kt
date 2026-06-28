package com.example

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.View
import android.view.ViewGroup
import android.webkit.*
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.*

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebViewScreen(onBackToSplash: () -> Unit) {
    val context = LocalContext.current
    val activity = context as? Activity

    // Target Base URL of CarsFixs
    val baseUrl = "https://carsfixs.xyz/"

    // WebView and Loading States
    var webViewInstance by remember { mutableStateOf<WebView?>(null) }
    var popupWebViewInstance by remember { mutableStateOf<WebView?>(null) }
    var progress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var isOffline by remember { mutableStateOf(false) }

    // Geolocation Callback State
    var geoCallback by remember { mutableStateOf<GeolocationPermissions.Callback?>(null) }
    var geoOrigin by remember { mutableStateOf<String?>(null) }

    // Fullscreen Video States
    var customVideoView by remember { mutableStateOf<View?>(null) }
    var customVideoCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    // File Upload States
    var fileUploadCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    var cameraPhotoUri by remember { mutableStateOf<Uri?>(null) }

    // Check internet connection
    fun isNetworkAvailable(context: Context): Boolean {
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val activeNetwork = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    // Launchers for Runtime Permissions
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                      permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            geoCallback?.invoke(geoOrigin, true, false)
        } else {
            geoCallback?.invoke(geoOrigin, false, false)
            Toast.makeText(context, "Location access denied. Cannot use GPS in site.", Toast.LENGTH_SHORT).show()
        }
        geoCallback = null
        geoOrigin = null
    }

    // Camera/Storage Permission Launcher for Uploads
    val uploadPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        // Proceed with file selection even if camera permission is denied, camera option will just be unavailable
    }

    // File chooser result launcher
    val fileChooserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val data = result.data
            var results: Array<Uri>? = null

            // Check if there is data returned from system file picker
            if (data != null) {
                val dataString = data.dataString
                val clipData = data.clipData
                if (clipData != null) {
                    results = Array(clipData.itemCount) { i -> clipData.getItemAt(i).uri }
                } else if (dataString != null) {
                    results = arrayOf(Uri.parse(dataString))
                }
            }

            // Fallback: Check if camera capture returned an image
            if (results == null && cameraPhotoUri != null) {
                val file = File(cameraPhotoUri!!.path ?: "")
                if (file.exists() && file.length() > 0) {
                    results = arrayOf(cameraPhotoUri!!)
                }
            }

            fileUploadCallback?.onReceiveValue(results)
        } else {
            // Cancelled
            fileUploadCallback?.onReceiveValue(null)
        }
        fileUploadCallback = null
    }

    // Handle Back Press inside WebView
    BackHandler(enabled = popupWebViewInstance != null || customVideoView != null || (webViewInstance?.canGoBack() == true)) {
        if (popupWebViewInstance != null) {
            if (popupWebViewInstance?.canGoBack() == true) {
                popupWebViewInstance?.goBack()
            } else {
                popupWebViewInstance?.destroy()
                popupWebViewInstance = null
            }
        } else if (customVideoView != null) {
            // Exit Fullscreen Video
            customVideoCallback?.onCustomViewHidden()
        } else if (webViewInstance?.canGoBack() == true) {
            webViewInstance?.goBack()
        }
    }

    // Main UI Box Layout
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (isOffline) {
            // Stunning "No Internet" Error view
            OfflineView(
                onRetry = {
                    isOffline = !isNetworkAvailable(context)
                    if (!isOffline) {
                        webViewInstance?.reload()
                    } else {
                        Toast.makeText(context, "لا يزال غير متصل بالإنترنت", Toast.LENGTH_SHORT).show()
                    }
                }
            )
        } else {
            // Active Layout: WebView
            Box(modifier = Modifier.fillMaxSize()) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            
                            // Prevent standard white screen flash before load
                            setBackgroundColor(0) 

                            // WebSettings configuration
                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                databaseEnabled = true
                                useWideViewPort = true
                                loadWithOverviewMode = true
                                cacheMode = WebSettings.LOAD_DEFAULT
                                allowFileAccess = true
                                allowContentAccess = true
                                setGeolocationEnabled(true)
                                setSupportMultipleWindows(true)
                                javaScriptCanOpenWindowsAutomatically = true
                                mediaPlaybackRequiresUserGesture = false
                                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                                
                                // Clean User-Agent to allow Google Sign-In and prevent "disallowed_useragent" error
                                val defaultUserAgent = userAgentString
                                val customUserAgent = defaultUserAgent
                                    .replace("; wv", "")
                                    .replace(Regex("Version/[0-9.]+\\s"), "")
                                userAgentString = customUserAgent
                            }

                            // Enable cookies
                            CookieManager.getInstance().setAcceptCookie(true)
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                            // Setup Download Listener
                            setDownloadListener { url, userAgent, contentDisposition, mimetype, contentLength ->
                                try {
                                    val request = DownloadManager.Request(Uri.parse(url)).apply {
                                        setMimeType(mimetype)
                                        val cookies = CookieManager.getInstance().getCookie(url)
                                        addRequestHeader("cookie", cookies)
                                        addRequestHeader("User-Agent", userAgent)
                                        setDescription("جاري تنزيل الملف...")
                                        setTitle(URLUtil.guessFileName(url, contentDisposition, mimetype))
                                        setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                        setDestinationInExternalPublicDir(
                                            Environment.DIRECTORY_DOWNLOADS,
                                            URLUtil.guessFileName(url, contentDisposition, mimetype)
                                        )
                                    }
                                    val dm = ctx.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                                    dm.enqueue(request)
                                    Toast.makeText(ctx, "بدأ تنزيل الملف", Toast.LENGTH_SHORT).show()
                                } catch (e: Exception) {
                                    // Fallback: Open in external browser
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                    ctx.startActivity(intent)
                                }
                            }

                            // Setup WebViewClient
                            webViewClient = object : WebViewClient() {
                                override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                                    super.onPageStarted(view, url, favicon)
                                    isLoading = true
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    isLoading = false
                                    isOffline = false
                                }

                                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                    val url = request?.url?.toString() ?: return false
                                    
                                    // Support deep links (WhatsApp, Phone, Mail, Maps)
                                    if (url.startsWith("tel:") || 
                                        url.startsWith("mailto:") || 
                                        url.startsWith("whatsapp:") || 
                                        url.startsWith("sms:") || 
                                        url.startsWith("intent:")
                                    ) {
                                        try {
                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                            ctx.startActivity(intent)
                                            return true
                                        } catch (e: Exception) {
                                            // Handle case where custom app is not installed
                                            if (url.startsWith("whatsapp:")) {
                                                Toast.makeText(ctx, "تطبيق واتساب غير مثبت على جهازك", Toast.LENGTH_SHORT).show()
                                            } else {
                                                Toast.makeText(ctx, "لا يمكن فتح الرابط الخارجي", Toast.LENGTH_SHORT).show()
                                            }
                                            return true
                                        }
                                    }

                                    // Helper to check if it's our site or an authentication/OAuth service
                                    val isAuthOrLocal = url.contains("carsfixs.xyz") ||
                                            url.contains("accounts.google") ||
                                            url.contains("google.com/accounts") ||
                                            url.contains("google.com/oauth") ||
                                            url.contains("facebook.com/dialog") ||
                                            url.contains("facebook.com/v") ||
                                            url.contains("appleid.apple.com") ||
                                            url.contains("oauth") ||
                                            url.contains("ghardaia") // in case of renaming or local domains

                                    // For standard URLs, open inside the app if it's our site or an auth site, otherwise open externally
                                    if (!isAuthOrLocal) {
                                        try {
                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                            ctx.startActivity(intent)
                                            return true
                                        } catch (e: Exception) {
                                            return false
                                        }
                                    }

                                    return false
                                }

                                override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                                    super.onReceivedError(view, request, error)
                                    // If main page fails to load, trigger offline layout
                                    if (request?.isForMainFrame == true) {
                                        isOffline = true
                                    }
                                }
                            }

                            // Setup WebChromeClient
                            webChromeClient = object : WebChromeClient() {
                                // Create popup window for Google Sign-In or other OAuth dialogs
                                override fun onCreateWindow(
                                    view: WebView?,
                                    isDialog: Boolean,
                                    isUserGesture: Boolean,
                                    resultMsg: android.os.Message?
                                ): Boolean {
                                    val popupWebView = WebView(ctx).apply {
                                        layoutParams = ViewGroup.LayoutParams(
                                            ViewGroup.LayoutParams.MATCH_PARENT,
                                            ViewGroup.LayoutParams.MATCH_PARENT
                                        )
                                        settings.apply {
                                            javaScriptEnabled = true
                                            domStorageEnabled = true
                                            databaseEnabled = true
                                            setSupportMultipleWindows(true)
                                            javaScriptCanOpenWindowsAutomatically = true
                                            allowFileAccess = true
                                            allowContentAccess = true
                                            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                                            
                                            // Browser-like user agent to prevent Google Auth block
                                            val defaultUserAgent = userAgentString
                                            userAgentString = defaultUserAgent
                                                .replace("; wv", "")
                                                .replace(Regex("Version/[0-9.]+\\s"), "")
                                        }
                                        
                                        CookieManager.getInstance().setAcceptCookie(true)
                                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                                        
                                        webViewClient = object : WebViewClient() {
                                            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                                val url = request?.url?.toString() ?: return false
                                                
                                                // Close dialog on successful login redirect back to our main website
                                                if (url.contains("carsfixs.xyz") && !url.contains("oauth")) {
                                                    webViewInstance?.loadUrl(url)
                                                    popupWebViewInstance = null
                                                    return true
                                                }
                                                return false
                                            }
                                        }
                                        
                                        webChromeClient = object : WebChromeClient() {
                                            override fun onCloseWindow(window: WebView?) {
                                                super.onCloseWindow(window)
                                                popupWebViewInstance = null
                                            }
                                        }
                                    }
                                    
                                    val transport = resultMsg?.obj as? WebView.WebViewTransport
                                    if (transport != null) {
                                        transport.webView = popupWebView
                                        resultMsg.sendToTarget()
                                        popupWebViewInstance = popupWebView
                                        return true
                                    }
                                    return false
                                }

                                // Progress updates
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    super.onProgressChanged(view, newProgress)
                                    progress = newProgress
                                }

                                // Geolocation prompts
                                override fun onGeolocationPermissionsShowPrompt(
                                    origin: String?,
                                    callback: GeolocationPermissions.Callback?
                                ) {
                                    geoCallback = callback
                                    geoOrigin = origin
                                    
                                    // Check system permission
                                    val fineLocation = ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION)
                                    val coarseLocation = ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION)
                                    
                                    if (fineLocation == PackageManager.PERMISSION_GRANTED || coarseLocation == PackageManager.PERMISSION_GRANTED) {
                                        callback?.invoke(origin, true, false)
                                    } else {
                                        // Request system permission
                                        locationPermissionLauncher.launch(
                                            arrayOf(
                                                Manifest.permission.ACCESS_FINE_LOCATION,
                                                Manifest.permission.ACCESS_COARSE_LOCATION
                                            )
                                        )
                                    }
                                }

                                // File upload support (onShowFileChooser)
                                override fun onShowFileChooser(
                                    webView: WebView?,
                                    filePathCallback: ValueCallback<Array<Uri>>?,
                                    fileChooserParams: FileChooserParams?
                                ): Boolean {
                                    fileUploadCallback?.onReceiveValue(null)
                                    fileUploadCallback = filePathCallback

                                    // Request Camera and Media permissions at runtime if not granted
                                    val requiredPermissions = mutableListOf<String>()
                                    if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                                        requiredPermissions.add(Manifest.permission.CAMERA)
                                    }
                                    
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_MEDIA_IMAGES) != PackageManager.PERMISSION_GRANTED) {
                                            requiredPermissions.add(Manifest.permission.READ_MEDIA_IMAGES)
                                        }
                                    } else {
                                        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                                            requiredPermissions.add(Manifest.permission.READ_EXTERNAL_STORAGE)
                                        }
                                    }

                                    if (requiredPermissions.isNotEmpty()) {
                                        uploadPermissionsLauncher.launch(requiredPermissions.toTypedArray())
                                    }

                                    // Build Camera Intent for capturing new photos
                                    var takePictureIntent: Intent? = null
                                    try {
                                        val imageFile = createImageFile(ctx)
                                        val authority = "${ctx.packageName}.fileprovider"
                                        cameraPhotoUri = FileProvider.getUriForFile(ctx, authority, imageFile)
                                        
                                        takePictureIntent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
                                            putExtra(MediaStore.EXTRA_OUTPUT, cameraPhotoUri)
                                            addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                                        }
                                    } catch (e: IOException) {
                                        cameraPhotoUri = null
                                    }

                                    // Build File Chooser Intent
                                    val contentSelectionIntent = Intent(Intent.ACTION_GET_CONTENT).apply {
                                        addCategory(Intent.CATEGORY_OPENABLE)
                                        type = "*/*" // Accept any file type, user can choose image/video
                                        putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/*", "video/*", "application/pdf"))
                                    }

                                    val chooserIntent = Intent(Intent.ACTION_CHOOSER).apply {
                                        putExtra(Intent.EXTRA_INTENT, contentSelectionIntent)
                                        putExtra(Intent.EXTRA_TITLE, "اختر الملف أو التقط صورة")
                                        if (takePictureIntent != null) {
                                            putExtra(Intent.EXTRA_INITIAL_INTENTS, arrayOf(takePictureIntent))
                                        }
                                    }

                                    try {
                                        fileChooserLauncher.launch(chooserIntent)
                                    } catch (e: Exception) {
                                        fileUploadCallback?.onReceiveValue(null)
                                        fileUploadCallback = null
                                        return false
                                    }

                                    return true
                                }

                                // Fullscreen Video Support
                                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                                    super.onShowCustomView(view, callback)
                                    customVideoView = view
                                    customVideoCallback = callback
                                    
                                    // Lock orientation to landscape for full screen video
                                    activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_USER_LANDSCAPE
                                    // Hide System Bar decor
                                    activity?.window?.decorView?.systemUiVisibility = (
                                        View.SYSTEM_UI_FLAG_FULLSCREEN or
                                        View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                                        View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                                    )
                                }

                                override fun onHideCustomView() {
                                    super.onHideCustomView()
                                    customVideoView = null
                                    customVideoCallback = null
                                    
                                    // Restore orientation and system bars
                                    activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT
                                    activity?.window?.decorView?.systemUiVisibility = View.SYSTEM_UI_FLAG_VISIBLE
                                }
                            }

                            // Check connection on start
                            if (!isNetworkAvailable(ctx)) {
                                isOffline = true
                            } else {
                                loadUrl(baseUrl)
                            }

                            webViewInstance = this
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Sleek Custom Linear Progress Bar during loading (Material 3 style)
                if (isLoading) {
                    LinearProgressIndicator(
                        progress = { progress / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .align(Alignment.TopCenter),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                    )
                }
            }
        }

        // Full Screen Video Overlay
        if (customVideoView != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                AndroidView(
                    factory = { _ ->
                        FrameLayout(context).apply {
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            // Add custom video view to layout
                            addView(customVideoView)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Popup Dialog for OAuth/Google Sign-In Multiple Windows
        if (popupWebViewInstance != null) {
            androidx.compose.ui.window.Dialog(
                onDismissRequest = {
                    popupWebViewInstance?.destroy()
                    popupWebViewInstance = null
                },
                properties = androidx.compose.ui.window.DialogProperties(
                    usePlatformDefaultWidth = false
                )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.5f))
                        .padding(top = 24.dp) // Status bar padding
                ) {
                    Card(
                        modifier = Modifier.fillMaxSize(),
                        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            // Elegant Header with Close Button
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "تسجيل الدخول الآمن",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                IconButton(onClick = {
                                    popupWebViewInstance?.destroy()
                                    popupWebViewInstance = null
                                }) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "إغلاق",
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                                thickness = 1.dp
                            )

                            AndroidView(
                                factory = { popupWebViewInstance!! },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }
    }
}

// Helper to create a storage file for the captured image
@Throws(IOException::class)
private fun createImageFile(context: Context): File {
    val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
    val imageFileName = "JPEG_" + timeStamp + "_"
    val storageDir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
    return File.createTempFile(
        imageFileName,
        ".jpg",
        storageDir
    )
}

@Composable
fun OfflineView(onRetry: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surface
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.85f)
                .padding(16.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .padding(28.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // Sleek Glowing Wireless Off Icon
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .background(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                            shape = RoundedCornerShape(20.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = "لا يوجد اتصال بالإنترنت",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(44.dp)
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Title
                Text(
                    text = "عفوًا! لا يوجد اتصال بالإنترنت",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Subtitle
                Text(
                    text = "يرجى التحقق من اتصال شبكتك اللاسلكية أو بيانات الهاتف ثم إعادة المحاولة للوصول إلى كارز فيكس.",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp
                )

                Spacer(modifier = Modifier.height(32.dp))

                // Retry Button
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "تحديث"
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "إعادة المحاولة",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}
