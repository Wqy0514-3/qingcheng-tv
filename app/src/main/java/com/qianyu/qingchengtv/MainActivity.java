package com.qianyu.qingchengtv;

import android.Manifest;
import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.hardware.input.InputManager;
import android.media.AudioManager;
import android.net.Uri;
import android.net.http.SslError;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.content.ComponentCallbacks2;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.webkit.ClientCertRequest;
import android.webkit.CookieManager;
import android.webkit.GeolocationPermissions;
import android.webkit.HttpAuthHandler;
import android.webkit.JsPromptResult;
import android.webkit.JsResult;
import android.view.LayoutInflater;
import android.webkit.PermissionRequest;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.SslErrorHandler;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * 青橙TV —— 客厅大屏浏览器（Android TV / 电视盒子 / 手机均可运行）。
 *
 * 全部逻辑在本机完成：无统计、无广告、无推送、无自动更新、无第三方云端接口。
 */
public class MainActivity extends Activity {
    public static final String HOME_URL = "file:///android_asset/home.html";
    private static final String ERROR_BASE = "https://qctv.invalid/error";
    // TV 版固定大屏桌面模式（不再提供手机模式 / 桌面版网页切换），UA 与注入脚本见 DesktopMode
    private static final String DESKTOP_UA = DesktopMode.DESKTOP_UA;
    private static final int ZONE_WEB = 0;
    private static final int ZONE_TOP = 1;
    private static final int REQ_MIC = 1001;
    private static final long EXIT_INTERVAL_MS = 2000;

    private static final Pattern DOMAIN_PATTERN = Pattern.compile(
            "^([A-Za-z0-9_\\-\\u4e00-\\u9fa5]+\\.)+[A-Za-z]{2,}(:\\d{1,5})?(/\\S*)?(\\?\\S*)?(#\\S*)?$");
    private static final Pattern IP_PATTERN = Pattern.compile(
            "^(\\d{1,3}\\.){3}\\d{1,3}(:\\d{1,5})?(/\\S*)?$");

    private Prefs prefs;
    private HistoryStore history;
    private RemoteServer remote;
    private VoiceHelper voice;
    private final Handler ui = new Handler(Looper.getMainLooper());

    private WebView webView;
    private FrameLayout webContainer;
    private FrameLayout root;
    private FrameLayout fullscreenContainer;
    private TextView hud;
    private TextView addrTitle;
    private TextView addrUrl;
    private TextView btnEngine;
    private ProgressBar progress;
    private ImageView btnBack;
    private ImageView btnForward;
    private ImageView btnHome;
    private ImageView btnRefresh;
    private ImageView btnVoice;
    private ImageView btnRemote;
    private ImageView btnMenu;
    private ImageView cursorView;
    private TextView cursorHintView;
    private View btnAddress;
    private View toolbar;
    private View[] topButtons;
    private View toolbarHoverView;
    private boolean cursorInTopbar = false;
    private boolean upEdgeChecking = false;
    private long lastUpEdgeCheck = 0;
    private long swipeBusyUntil = 0;

    private String injectJs = "";

    private int focusZone = ZONE_WEB;
    private View lastTopFocused = null;
    private boolean pageLoading = false;
    private String currentTitle = "";
    private String currentUrl = "";
    private boolean isFullscreen = false;
    private View customView;
    private WebChromeClient.CustomViewCallback customViewCallback;
    private long lastBackAt = 0;
    private long lastSeekAt = 0;
    private String lastFailedUrl = null;
    private Dialog videoDialog;
    private InputDialog currentInput;
    private InputDialog pendingVoice;
    private boolean hasMedia = false;
    private boolean mediaPlaying = false;
    private boolean destroyed = false;
    private int rendererCrashCount = 0;
    private long lastRendererCrashAt = 0;
    // v1.1.7：最近捕获到的媒体直链（网页内核播不了时交给内置播放器兜底）
    private final java.util.ArrayList<String> recentMedia = new java.util.ArrayList<>();
    // v1.1.7：刚点了“下一集”的时间戳；新页面加载完成后据此自动开播
    private long autoNextArmedAt = 0;
    private long lastRemoteScrollAt = 0;

    // ---- 虚拟鼠标（没有连接物理鼠标时，用遥控器/手机方向键移动屏幕上的指针）----
    private boolean cursorMode = false;          // 当前网页是否启用虚拟鼠标
    private boolean physicalMouseConnected = false;
    private boolean realMouseMoved = false;      // 是否真的观察到物理鼠标移动事件（电视自带的“幽灵鼠标设备”不会产生移动事件）
    private String videoDiag = "";               // 网页视频诊断信息（遥控 diag 指令查询）
    private String lastWebToast = "";            // 网页最近一次提示（视频播放失败原因等）
    private boolean cursorPositioned = false;    // 是否已经放到过画面中间
    private boolean dialogShowing = false;       // 是否有青橙TV弹窗正在显示（显示时隐藏活动页光标，改由弹窗内光标接管）
    // v1.1.8：虚拟鼠标 10 秒没有操作自动隐藏（屏幕右下角保留小提示条，任意按键/触摸/手机遥控立即恢复）
    private boolean cursorIdleHidden = false;
    private static final long CURSOR_IDLE_HIDE_MS = 10000L;
    // 隐藏提示条只显示几秒就自动消失，不长期占着画面
    private boolean cursorHintVisible = false;
    private static final long CURSOR_HINT_SHOW_MS = 4000L;
    private final Runnable cursorHintTimeout = new Runnable() {
        @Override
        public void run() {
            if (destroyed) return;
            cursorHintVisible = false;
            updateCursorHint();
            DialogCursor.setHintVisibleAll(false);
        }
    };
    private float cursorX = 0f, cursorY = 0f;    // 指针热点（箭头尖端）坐标，相对 WebView 左上角
    private float cursorHotX = 0f, cursorHotY = 0f;
    private int cursorSize = 0;
    private int cursorDir = 0;                   // 当前按住的方向键（0 = 没有）
    private long cursorHoldStart = 0;
    private long lastCursorScroll = 0;
    private long lastHoverAt = 0;
    /** 10 秒无鼠标操作：隐藏网页区指针（以及弹窗内指针），并显示"鼠标已隐藏"小提示 */
    private final Runnable cursorIdleTask = new Runnable() {
        @Override
        public void run() {
            if (destroyed || !cursorMode || isFullscreen) return;
            if (cursorView == null) return;
            boolean baseVisible = cursorView.getVisibility() == View.VISIBLE;
            boolean dialogVisible = DialogCursor.hasDialogs();
            if (!baseVisible && !dialogVisible) return;
            cursorIdleHidden = true;
            cursorHintVisible = true;
            ui.removeCallbacks(cursorHintTimeout);
            ui.postDelayed(cursorHintTimeout, CURSOR_HINT_SHOW_MS);
            applyBaseCursorVisibility();
            DialogCursor.setIdleHiddenAll(true);
            DialogCursor.setHintVisibleAll(true);
            notifyRemote();
        }
    };
    /** 兜底巡检（v1.1.8）：每隔 700ms 校正一次鼠标/弹窗/全屏状态，保证箭头在任何情况下丢失都会自动恢复 */
    private final Runnable cursorWatchdog = new Runnable() {
        @Override
        public void run() {
            if (destroyed) return;
            try {
                ensureCursorPresent();
            } catch (Throwable ignored) {
            }
            ui.postDelayed(this, 700);
        }
    };
    /** 页面加载兜底检查：即使收不到 onPageFinished，也要把鼠标找回来 */
    private final Runnable pageCursorCheck = new Runnable() {
        @Override
        public void run() {
            if (destroyed) return;
            try {
                ensureCursorPresent();
                notifyRemote();
            } catch (Throwable ignored) {
            }
        }
    };
    private final Runnable cursorRepeat = new Runnable() {
        @Override
        public void run() {
            if (cursorDir == 0 || destroyed || !cursorMode) return;
            long held = SystemClock.uptimeMillis() - cursorHoldStart;
            float mult = 1f + Math.min(1.3f, held / 1400f); // 按住越久走得越快
            moveCursor(cursorDir, mult);
            ui.postDelayed(this, 60);
        }
    };
    private final InputManager.InputDeviceListener inputDeviceListener = new InputManager.InputDeviceListener() {
        @Override
        public void onInputDeviceAdded(int deviceId) {
            refreshPhysicalMouse();
        }

        @Override
        public void onInputDeviceRemoved(int deviceId) {
            refreshPhysicalMouse();
        }

        @Override
        public void onInputDeviceChanged(int deviceId) {
            refreshPhysicalMouse();
        }
    };

    private final Runnable hudHide = () -> hud.setVisibility(View.GONE);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = new Prefs(this);
        history = new HistoryStore(this);
        voice = new VoiceHelper(this);
        injectJs = readAsset("tvnav.js");

        setContentView(R.layout.activity_main);
        bindViews();
        setupSystemUi();
        setupToolbar();
        setupWebView();
        QCTVApp.installCrashHandler(this);
        setupRemote();
        setupCursor();

        String startUrl = null;
        boolean crashRecovery = QCTVApp.consumeCrashRecovery(this);
        Intent intent = getIntent();
        if (!crashRecovery && intent != null && Intent.ACTION_VIEW.equals(intent.getAction()) && intent.getData() != null) {
            startUrl = intent.getData().toString();
        }
        if (!crashRecovery && startUrl != null && (startUrl.startsWith("http://") || startUrl.startsWith("https://"))) {
            webView.loadUrl(startUrl);
        } else {
            webView.loadUrl(HOME_URL);
        }
        if (savedInstanceState == null && !crashRecovery) {
            // 打开青橙TV 时首先显示「手机扫码遥控」二维码界面；扫码连上或点关闭后回到首页
            webView.post(this::openRemoteDialog);
        } else {
            webView.post(webView::requestFocus);
        }
        if (crashRecovery) {
            ui.postDelayed(() -> {
                if (!destroyed) toast("上次页面异常，已自动返回首页");
            }, 500);
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (intent != null && Intent.ACTION_VIEW.equals(intent.getAction()) && intent.getData() != null) {
            String u = intent.getData().toString();
            if (u.startsWith("http://") || u.startsWith("https://")) openUrlSmart(u);
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        try {
            if (webView != null) webView.resumeTimers();
        } catch (Throwable ignored) {
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        QCTVApp.installCrashHandler(this);
        hideSystemBars();
        try {
            if (webView != null) webView.onResume();
        } catch (Throwable ignored) {
        }
        // 从内置播放器返回后，恢复虚拟鼠标与遥控状态
        ui.postDelayed(() -> {
            if (destroyed) return;
            try {
                updateCursorMode(false);
                ensureCursorPresent();
                onCursorActivity();
                notifyRemote();
            } catch (Throwable ignored) {
            }
        }, 150);
        ui.removeCallbacks(cursorWatchdog);
        ui.postDelayed(cursorWatchdog, 700);
    }

    @Override
    protected void onPause() {
        super.onPause();
        cancelCursorHold();
        try {
            if (webView != null) webView.onPause();
        } catch (Throwable ignored) {
        }
    }

    @Override
    protected void onStop() {
        try {
            if (webView != null) webView.pauseTimers();
        } catch (Throwable ignored) {
        }
        super.onStop();
    }

    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        try {
            WebView wv = webView;
            if (wv == null) return;
            if (level == ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
                wv.clearCache(false);
            } else if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE) {
                wv.freeMemory();
            }
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onLowMemory() {
        super.onLowMemory();
        try {
            WebView wv = webView;
            if (wv != null) {
                wv.freeMemory();
                wv.clearCache(false);
            }
        } catch (Throwable ignored) {
        }
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        cancelCursorHold();
        try {
            DialogCursor.dismissAllFor(this);
        } catch (Throwable ignored) {
        }
        try {
            if (videoDialog != null) videoDialog.dismiss();
        } catch (Throwable ignored) {
        }
        try {
            if (currentInput != null) currentInput.dismiss();
        } catch (Throwable ignored) {
        }
        ui.removeCallbacksAndMessages(null);
        try {
            InputManager im = (InputManager) getSystemService(INPUT_SERVICE);
            if (im != null) im.unregisterInputDeviceListener(inputDeviceListener);
        } catch (Throwable ignored) {
        }
        try {
            voice.destroy();
        } catch (Throwable ignored) {
        }
        try {
            if (remote != null) remote.stop();
        } catch (Throwable ignored) {
        }
        try {
            if (webView != null) {
                webView.stopLoading();
                webView.removeAllViews();
                webView.destroy();
                webView = null;
            }
        } catch (Throwable ignored) {
        }
        super.onDestroy();
    }

    // ------------------------------------------------------------------ 视图初始化

    private void bindViews() {
        root = findViewById(R.id.root);
        webContainer = findViewById(R.id.webContainer);
        fullscreenContainer = findViewById(R.id.fullscreenContainer);
        hud = findViewById(R.id.hud);
        webView = findViewById(R.id.webView);
        progress = findViewById(R.id.progress);
        addrTitle = findViewById(R.id.addrTitle);
        addrUrl = findViewById(R.id.addrUrl);
        btnEngine = findViewById(R.id.btnEngine);
        btnBack = findViewById(R.id.btnBack);
        btnForward = findViewById(R.id.btnForward);
        btnHome = findViewById(R.id.btnHome);
        btnRefresh = findViewById(R.id.btnRefresh);
        btnVoice = findViewById(R.id.btnVoice);
        btnRemote = findViewById(R.id.btnRemote);
        btnMenu = findViewById(R.id.btnMenu);
        btnAddress = findViewById(R.id.btnAddress);
        toolbar = findViewById(R.id.toolbar);
        cursorView = findViewById(R.id.mouseCursor);
        cursorHintView = findViewById(R.id.cursorHint);
    }

    private void setupSystemUi() {
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        hideSystemBars();
        getWindow().getDecorView().setOnSystemUiVisibilityChangeListener(v -> hideSystemBars());
    }

    private void hideSystemBars() {
        if (Build.VERSION.SDK_INT >= 30) {
            Window w = getWindow();
            w.setDecorFitsSystemWindows(false);
            WindowInsetsController c = w.getInsetsController();
            if (c != null) {
                c.hide(WindowInsets.Type.systemBars());
                c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
            return;
        }
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }

    private void setupToolbar() {
        View.OnFocusChangeListener topFocus = (v, hasFocus) -> {
            if (hasFocus) {
                cancelCursorHold();
                if (focusZone != ZONE_TOP) {
                    focusZone = ZONE_TOP;
                    evaluate("window.QCTV&&QCTV.setActive&&QCTV.setActive(false)");
                }
                lastTopFocused = v;
            }
        };
        View[] tops = {btnBack, btnForward, btnHome, btnRefresh, btnEngine, btnAddress, btnVoice, btnRemote, btnMenu};
        topButtons = tops;
        for (View v : tops) {
            v.setOnFocusChangeListener(topFocus);
            v.setFocusableInTouchMode(false);
            // 真实鼠标移到顶栏按钮上时高亮，点击沿用原生 OnClickListener
            v.setOnHoverListener((view, event) -> {
                int a = event.getActionMasked();
                if (a == MotionEvent.ACTION_HOVER_ENTER) {
                    if (!cursorMode) setToolbarHover(view);
                } else if (a == MotionEvent.ACTION_HOVER_EXIT) {
                    if (toolbarHoverView == view) setToolbarHover(null);
                }
                return false;
            });
        }

        btnBack.setOnClickListener(v -> onBackPressed());
        btnForward.setOnClickListener(v -> {
            if (webView != null && webView.canGoForward()) webView.goForward();
        });
        btnHome.setOnClickListener(v -> goHome());
        btnRefresh.setOnClickListener(v -> {
            if (webView != null) webView.reload();
        });
        btnEngine.setOnClickListener(v -> setEngine(SearchEngine.next(prefs.engine()), true));
        btnAddress.setOnClickListener(v -> openOmniboxDialog(false));
        btnVoice.setOnClickListener(v -> openOmniboxDialog(true));
        btnRemote.setOnClickListener(v -> openRemoteDialog());
        btnMenu.setOnClickListener(v -> openMenu());
        btnEngine.setText(prefs.engine().label + " ▾");
    }

    private void setupWebView() {
        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(false);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setDisplayZoomControls(false);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        s.setSupportMultipleWindows(false);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setAllowFileAccessFromFileURLs(false);
        s.setAllowUniversalAccessFromFileURLs(false);
        // v1.1.7：允许 https 页面播放 http 视频流（很多视频站/直播源仍是 http），兼容更多视频
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setDefaultTextEncodingName("utf-8");
        s.setGeolocationEnabled(false);
        s.setTextZoom(prefs.zoom());
        try {
            s.setSaveFormData(false);
        } catch (Throwable ignored) {
        }
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                // 关闭 Google 安全浏览联网查询，网页地址不发送给任何第三方
                s.setSafeBrowsingEnabled(false);
            } catch (Throwable ignored) {
            }
            try {
                // 关闭系统自动填充，表单数据不进入系统自动填充服务
                webView.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
            } catch (Throwable ignored) {
            }
        }
        applyUserAgent();
        try {
            // 允许第三方 Cookie：很多视频网站的播放器在内嵌 iframe 里，需要 Cookie 才能正常播放
            CookieManager cm = CookieManager.getInstance();
            cm.setAcceptCookie(true);
            cm.setAcceptThirdPartyCookies(webView, true);
        } catch (Throwable ignored) {
        }

        webView.setBackgroundColor(0xFF07171B);
        webView.setVerticalScrollBarEnabled(false);
        webView.setHorizontalScrollBarEnabled(false);
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        webView.setFocusable(true);
        webView.setFocusableInTouchMode(true);
        webView.setLongClickable(false);
        webView.setOnLongClickListener(v -> true);
        webView.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus && focusZone != ZONE_WEB) {
                focusZone = ZONE_WEB;
                if (!cursorMode) {
                    evaluate("window.QCTV&&QCTV.setActive&&QCTV.setActive(true)");
                }
            }
        });
        final WebView wv = webView;
        wv.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (v == webView && cursorMode && cursorView != null && cursorPositioned) applyCursorPosition();
        });
        wv.setWebViewClient(new QWebClient());
        wv.setWebChromeClient(new QChromeClient(wv));
    }

    private void applyUserAgent() {
        try {
            // TV 版固定桌面 UA（服务器端下发电脑版页面）
            webView.getSettings().setUserAgentString(DESKTOP_UA);
        } catch (Throwable ignored) {
        }
    }

    private void setupRemote() {
        String template = readAsset("remote.html");
        remote = new RemoteServer(template, (action, value) -> ui.post(() -> {
            if (!destroyed) handleRemoteCommand(action, value);
        }));
        remote.start();
    }

    private String readAsset(String name) {
        try (InputStream in = getAssets().open(name)) {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            return new String(bos.toByteArray(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }

    // ------------------------------------------------------------------ WebView 回调

    private final class QWebClient extends WebViewClient {
        @Override
        public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
            if (destroyed || view != webView) return super.shouldInterceptRequest(view, request);
            // v1.1.7：顺便记下页面请求过的视频直链（m3u8/mp4/flv 等），供内置播放器兜底使用
            try {
                rememberMediaUrl(request == null || request.getUrl() == null ? null : request.getUrl().toString());
            } catch (Throwable ignored) {
            }
            // 桌面模式：改写主文档 HTML（viewport=1600 + 桌面身份脚本；央视域名追加原生 HLS 播放器补丁）
            try {
                WebResourceResponse r = DesktopHtml.intercept(request, DESKTOP_UA);
                if (r != null) return r;
            } catch (Throwable ignored) {
            }
            return super.shouldInterceptRequest(view, request);
        }

        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            return handleUrl(request == null || request.getUrl() == null ? null : request.getUrl().toString());
        }

        @SuppressWarnings("deprecation")
        @Override
        public boolean shouldOverrideUrlLoading(WebView view, String url) {
            return handleUrl(url);
        }

        @Override
        public void onPageStarted(WebView view, String url, Bitmap favicon) {
            if (destroyed || view != webView) return;
            pageLoading = true;
            currentTitle = "";
            videoDiag = "";
            lastWebToast = "";
            cancelCursorHold();
            // v1.1.8：页面开始加载时不再隐藏指针（部分跳转/重定向收不到 onPageFinished，会把鼠标永久弄丢）：
            // 保留当前位置，交给 onPageFinished 与巡检定时器校正；若正在视频全屏时发生跳转，先收掉全屏状态。
            if (isFullscreen) {
                try { cleanupCustomView(); } catch (Throwable ignored) {}
            }
            if (cursorMode) {
                ensureCursorSize();
                if (!cursorPositioned) centerCursor();
                applyBaseCursorVisibility();
            }
            ui.removeCallbacks(pageCursorCheck);
            ui.postDelayed(pageCursorCheck, 1600);
            if (url != null && !url.isEmpty() && !url.startsWith("about:")) currentUrl = url;
            progress.setVisibility(View.VISIBLE);
            progress.setProgress(5);
            updateAddress(currentUrl);
            notifyRemote();
        }

        @Override
        public void onPageFinished(WebView view, String url) {
            if (destroyed || view != webView) return;
            pageLoading = false;
            progress.setVisibility(View.GONE);
            if (url != null && !url.isEmpty() && !url.startsWith("about:")) currentUrl = url;
            if (!injectJs.isEmpty()) {
                try {
                    view.evaluateJavascript(injectJs, null);
                } catch (Throwable ignored) {
                }
            }
            updateCursorMode(true);
            // v1.2.0：回到内置首页后清空历史栈，避免在首页按返回/点返回又跳回之前浏览过的网站
            if (isHomeUrl(currentUrl)) {
                try { webView.clearHistory(); } catch (Throwable ignored) {}
            }
            updateAddress(currentUrl);
            notifyRemote();
            // v1.1.7：自动连播跳到新页面后，自动尝试开播（跨页面也能续上，不再需要手动点播放）
            if (autoNextArmedAt > 0 && SystemClock.uptimeMillis() - autoNextArmedAt < 60000L) {
                autoNextArmedAt = 0;
                ui.postDelayed(() -> {
                    if (!destroyed) evaluate("window.QCTV&&QCTV.resumeAutoplay&&QCTV.resumeAutoplay()");
                }, 600);
            }
            if (isHttp(currentUrl) && !currentUrl.startsWith(ERROR_BASE) && !currentUrl.startsWith("about:")
                    && !"无法打开网页".equals(currentTitle)) {
                history.record(currentUrl, currentTitle);
                // 兜底：检查页面是否按 1600 宽排版，必要时补装视口守护并做一次缩放校准
                DesktopMode.verify(view);
                DesktopMode.fit(view);
                for (long delay : new long[]{180, 700, 1500}) {
                    ui.postDelayed(() -> {
                        if (!destroyed && webView == view) DesktopMode.fit(view);
                    }, delay);
                }
            }
        }

        @Override
        public void doUpdateVisitedHistory(WebView view, String url, boolean isReload) {
            if (destroyed || view != webView) return;
            if (url != null && !url.isEmpty() && !url.startsWith("about:")) currentUrl = url;
            updateAddress(currentUrl);
            notifyRemote();
        }

        @Override
        public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
            if (destroyed || view != webView) return;
            if (request != null && request.isForMainFrame()) {
                Object d = error == null ? "" : error.getDescription();
                showErrorPage(request.getUrl() == null ? "" : request.getUrl().toString(), String.valueOf(d));
            }
        }

        @Override
        public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
            handler.cancel();
            if (destroyed || view != webView) return;
            toast("证书不安全，已阻止访问");
        }

        @Override
        public void onReceivedClientCertRequest(WebView view, ClientCertRequest request) {
            request.cancel();
        }

        @Override
        public void onReceivedHttpAuthRequest(WebView view, HttpAuthHandler handler, String host, String realm) {
            handler.cancel();
        }

        @Override
        public boolean onRenderProcessGone(WebView view, RenderProcessGoneDetail detail) {
            if (destroyed || view != webView) return true;
            ui.post(() -> recoverFromRendererCrash(view));
            return true;
        }
    }

    /** WebView 渲染进程崩溃后的恢复：销毁损坏的 WebView，在原位置重建并重新加载当前页（连续崩溃回首页） */
    private void recoverFromRendererCrash(WebView dead) {
        if (destroyed || isFinishing() || isDestroyed()) return;
        if (dead != null && webView != null && dead != webView) return;
        long now = SystemClock.uptimeMillis();
        if (lastRendererCrashAt == 0 || now - lastRendererCrashAt > 60000L) rendererCrashCount = 0;
        lastRendererCrashAt = now;
        rendererCrashCount++;

        String fallback;
        boolean currentUsable = currentUrl != null && !currentUrl.isEmpty()
                && !currentUrl.startsWith(ERROR_BASE) && !currentUrl.startsWith("about:")
                && !"无法打开网页".equals(currentTitle);
        if (rendererCrashCount >= 3 || !currentUsable) fallback = HOME_URL;
        else fallback = currentUrl;

        cancelCursorHold();
        WebView old = webView != null ? webView : dead;
        webView = null;
        try { cleanupCustomView(); } catch (Throwable ignored) {}
        try { DialogCursor.dismissAll(); } catch (Throwable ignored) {}
        try { if (videoDialog != null) videoDialog.dismiss(); } catch (Throwable ignored) {}
        try { if (currentInput != null) currentInput.dismiss(); } catch (Throwable ignored) {}
        cursorMode = false;
        cursorPositioned = false;
        dialogShowing = false;
        if (cursorView != null) cursorView.setVisibility(View.GONE);

        if (old != null) {
            try {
                ViewParent parent = old.getParent();
                if (parent instanceof ViewGroup) ((ViewGroup) parent).removeView(old);
            } catch (Throwable ignored) {
            }
            try { old.stopLoading(); } catch (Throwable ignored) {}
            try { old.removeAllViews(); } catch (Throwable ignored) {}
            try { old.destroy(); } catch (Throwable ignored) {}
        }

        WebView nw;
        try {
            nw = new WebView(this);
        } catch (Throwable t) {
            toast("网页内核异常，正在重新启动");
            ui.postDelayed(() -> {
                if (!destroyed && !isFinishing()) {
                    try {
                        finish();
                        startActivity(new Intent(MainActivity.this, MainActivity.class));
                    } catch (Throwable ignored) {
                    }
                }
            }, 300);
            return;
        }
        try { nw.setId(R.id.webView); } catch (Throwable ignored) {}
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT);
        if (webContainer != null) {
            try {
                webContainer.addView(nw, 0, lp);
            } catch (Throwable ignored) {
            }
        }
        webView = nw;
        try {
            setupWebView();
        } catch (Throwable ignored) {
        }
        pageLoading = true;
        currentTitle = "";
        mediaPlaying = false;
        hasMedia = false;
        if (progress != null) {
            progress.setVisibility(View.VISIBLE);
            progress.setProgress(5);
        }
        updateAddress(fallback);
        toast(rendererCrashCount >= 3 ? "网页内核连续异常，已回到首页" : "网页内核异常，已自动恢复");
        try {
            nw.loadUrl(fallback);
        } catch (Throwable ignored) {
        }
        ui.postDelayed(() -> {
            if (destroyed || webView != nw) return;
            try {
                nw.requestFocus();
                focusZone = ZONE_WEB;
                updateCursorMode(true);
                notifyRemote();
            } catch (Throwable ignored) {
            }
        }, 600);
    }

    private final class QChromeClient extends WebChromeClient {
        private final WebView owner;

        QChromeClient(WebView owner) {
            this.owner = owner;
        }

        private boolean stale() {
            return destroyed || owner != webView;
        }

        @Override
        public void onReceivedTitle(WebView view, String title) {
            if (stale() || view != owner) return;
            currentTitle = title == null ? "" : title;
            updateAddress(currentUrl);
            notifyRemote();
        }

        @Override
        public void onProgressChanged(WebView view, int newProgress) {
            if (stale() || view != owner) return;
            if (newProgress >= 100) {
                progress.setVisibility(View.GONE);
            } else {
                progress.setVisibility(View.VISIBLE);
                progress.setProgress(Math.max(5, newProgress));
            }
        }

        @Override
        public void onShowCustomView(View view, CustomViewCallback callback) {
            if (stale() || view == null || fullscreenContainer == null || view == webView) {
                try { if (callback != null) callback.onCustomViewHidden(); } catch (Throwable ignored) {}
                return;
            }
            if (customView != null) {
                try { if (callback != null) callback.onCustomViewHidden(); } catch (Throwable ignored) {}
                return;
            }
            try {
                if (videoDialog != null && videoDialog.isShowing()) videoDialog.dismiss();
            } catch (Throwable ignored) {
            }
            cancelCursorHold();
            if (cursorView != null) cursorView.setVisibility(View.GONE);
            try {
                // 先安全地从旧父容器移除，避免 “specified child already has a parent” 崩溃
                ViewParent oldParent = view.getParent();
                if (oldParent instanceof ViewGroup) ((ViewGroup) oldParent).removeView(view);
                fullscreenContainer.removeAllViews();
                fullscreenContainer.addView(view, new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
                fullscreenContainer.setVisibility(View.VISIBLE);
            } catch (Throwable t) {
                try { fullscreenContainer.removeAllViews(); } catch (Throwable ignored) {}
                try { fullscreenContainer.setVisibility(View.GONE); } catch (Throwable ignored) {}
                customView = null;
                customViewCallback = null;
                isFullscreen = false;
                try { if (callback != null) callback.onCustomViewHidden(); } catch (Throwable ignored) {}
                return;
            }
            customView = view;
            customViewCallback = callback;
            isFullscreen = true;
            cursorIdleHidden = false;
            cursorHintVisible = false;
            ui.removeCallbacks(cursorHintTimeout);
            updateCursorHint();
            DialogCursor.setIdleHiddenAll(false);
            DialogCursor.setHintVisibleAll(false);
            showHudTemporarily();
            notifyRemote();
        }

        @Override
        public void onHideCustomView() {
            WebChromeClient.CustomViewCallback cb = customViewCallback;
            if (!stale() && isFullscreen) {
                cleanupCustomView();
            }
            if (cb != null) {
                try {
                    cb.onCustomViewHidden();
                } catch (Exception ignored) {
                }
            }
        }

        @Override
        public boolean onJsAlert(WebView view, String url, String message, final JsResult result) {
            // v1.1.9：网页 alert 用青橙TV自己的弹窗显示，虚拟鼠标/手机触控板都能移动和点击
            if (stale() || view != owner || isFinishing() || isDestroyed()) {
                try { result.confirm(); } catch (Throwable ignored) {}
                return true;
            }
            final boolean[] done = {false};
            Dialogs.message(MainActivity.this, "网页提示", message == null ? "" : message, () -> {
                if (!done[0]) {
                    done[0] = true;
                    try { result.confirm(); } catch (Throwable ignored) {}
                }
            });
            return true;
        }

        @Override
        public boolean onJsConfirm(WebView view, String url, String message, final JsResult result) {
            // v1.1.9：网页 confirm 改用带虚拟鼠标的自定义弹窗（默认 AlertDialog 在电视上无法用触控板控制）
            if (stale() || view != owner || isFinishing() || isDestroyed()) {
                try { result.cancel(); } catch (Throwable ignored) {}
                return true;
            }
            View content = LayoutInflater.from(MainActivity.this).inflate(R.layout.dialog_js_confirm, null);
            ((TextView) content.findViewById(R.id.jsTitle)).setText("网页确认");
            ((TextView) content.findViewById(R.id.jsText)).setText(message == null ? "" : message);
            final Dialog d = Dialogs.base(MainActivity.this, content, 560);
            final boolean[] done = {false};
            content.findViewById(R.id.btnJsOk).setOnClickListener(x -> {
                if (!done[0]) {
                    done[0] = true;
                    try { result.confirm(); } catch (Throwable ignored) {}
                }
                d.dismiss();
            });
            content.findViewById(R.id.btnJsCancel).setOnClickListener(x -> {
                if (!done[0]) {
                    done[0] = true;
                    try { result.cancel(); } catch (Throwable ignored) {}
                }
                d.dismiss();
            });
            d.setOnDismissListener(di -> {
                if (!done[0]) {
                    done[0] = true;
                    try { result.cancel(); } catch (Throwable ignored) {}
                }
            });
            Dialogs.showClamped(MainActivity.this, d, 560);
            return true;
        }

        @Override
        public boolean onJsPrompt(WebView view, String url, String message, String defaultValue, final JsPromptResult result) {
            if (stale() || view != owner || isFinishing() || isDestroyed()) {
                try { result.cancel(); } catch (Throwable ignored) {}
                return true;
            }
            if (message != null && message.startsWith("QCTV|")) {
                handleJsPrompt(message.substring(5), result);
                return true;
            }
            // v1.1.9：网页 prompt 改用青橙TV输入弹窗（支持虚拟鼠标、手机中文输入）
            final boolean[] done = {false};
            String hint = message == null || message.trim().isEmpty() ? "请输入内容" : message;
            InputDialog dlg = InputDialog.show(MainActivity.this, InputDialog.MODE_WEB_INPUT,
                    defaultValue == null ? "" : defaultValue, hint, prefs.engine().label, null,
                    (text, submit) -> {
                        if (done[0]) return;
                        done[0] = true;
                        try { result.confirm(text); } catch (Throwable ignored) {}
                    });
            if (dlg != null) {
                dlg.onDismiss = () -> ui.postDelayed(() -> {
                    if (!done[0]) {
                        done[0] = true;
                        try { result.cancel(); } catch (Throwable ignored) {}
                    }
                }, 400);
            } else if (!done[0]) {
                done[0] = true;
                try { result.cancel(); } catch (Throwable ignored) {}
            }
            return true;
        }

        @Override
        public void onPermissionRequest(PermissionRequest request) {
            // 只放行受保护媒体（EME / Widevine 加密视频播放所需），摄像头、麦克风等一律拒绝
            try {
                String[] res = request.getResources();
                boolean onlyProtected = res != null && res.length > 0;
                if (res != null) {
                    for (String r : res) {
                        if (!PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID.equals(r)) {
                            onlyProtected = false;
                            break;
                        }
                    }
                }
                if (onlyProtected) {
                    request.grant(new String[]{PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID});
                    return;
                }
            } catch (Throwable ignored) {
            }
            try {
                request.deny();
            } catch (Throwable ignored) {
            }
        }

        @Override
        public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback callback) {
            if (callback != null) callback.invoke(origin, false, false);
        }

        @Override
        public boolean onConsoleMessage(android.webkit.ConsoleMessage consoleMessage) {
            return true; // 不输出网页控制台日志
        }
    }

    // ------------------------------------------------------------------ URL 处理

    private boolean handleUrl(String url) {
        if (url == null) return true;
        if (url.startsWith("file:///android_asset/")) return false;
        String scheme = schemeOf(url);
        if (scheme == null) return false;
        switch (scheme) {
            case "http":
            case "https":
            case "about":
            case "data":
            case "blob":
                return false;
            case "intent":
                toast("已拦截网页拉起外部应用");
                return true;
            default:
                toast("已拦截外部应用跳转（" + scheme + "://）");
                return true;
        }
    }

    private static String schemeOf(String s) {
        if (s == null) return null;
        int i = s.indexOf("://");
        if (i > 0) return s.substring(0, i).toLowerCase(Locale.ROOT);
        if (s.regionMatches(true, 0, "about:", 0, 6)) return "about";
        if (s.regionMatches(true, 0, "javascript:", 0, 11)) return "javascript";
        if (s.regionMatches(true, 0, "data:", 0, 5)) return "data";
        if (s.regionMatches(true, 0, "blob:", 0, 5)) return "blob";
        return null;
    }

    private static boolean isHttp(String url) {
        return url != null && (url.startsWith("http://") || url.startsWith("https://"));
    }

    private static boolean isHomeUrl(String url) {
        return url != null && url.startsWith(HOME_URL);
    }

    private static boolean looksLikeUrl(String s) {
        if (s == null) return false;
        String t = s.trim();
        if (t.isEmpty() || t.contains(" ")) return false;
        String lower = t.toLowerCase(Locale.ROOT);
        if (lower.startsWith("http://") || lower.startsWith("https://")) return true;
        if (lower.contains("://")) return false;
        if (lower.startsWith("javascript:") || lower.startsWith("file:") || lower.startsWith("data:")
                || lower.startsWith("content:") || lower.startsWith("intent:") || lower.startsWith("about:")) return false;
        if (DOMAIN_PATTERN.matcher(t).matches()) return true;
        if (IP_PATTERN.matcher(t).matches()) return true;
        return t.equals("localhost") || t.startsWith("localhost:") || t.startsWith("localhost/");
    }

    /** 智能提交：网址直接打开，其余内容用当前搜索源搜索；forceSearch=true 时一律搜索 */
    private void submitInput(String text, boolean forceSearch) {
        if (webView == null || destroyed) return;
        String s = text == null ? "" : text.trim();
        if (s.isEmpty()) return;
        if (!forceSearch && looksLikeUrl(s)) {
            openUrlSmart(s);
            return;
        }
        String scheme = schemeOf(s);
        if (scheme != null && !scheme.equals("http") && !scheme.equals("https")) {
            toast("仅支持打开 http / https 网页");
            return;
        }
        if (s.contains("://")) {
            openUrlSmart(s);
            return;
        }
        webView.loadUrl(prefs.engine().searchUrl(s));
    }

    /** 打开网址（缺少协议时自动补 https://），只允许 http/https */
    private void openUrlSmart(String raw) {
        if (raw == null || webView == null || destroyed) return;
        String s = raw.trim();
        if (s.isEmpty()) return;
        String scheme = schemeOf(s);
        if (scheme == null) {
            s = "https://" + s;
            scheme = "https";
        }
        if (!scheme.equals("http") && !scheme.equals("https")) {
            toast("仅支持打开 http / https 网页");
            return;
        }
        Uri u = Uri.parse(s);
        String host = u.getHost();
        if (host == null || host.isEmpty()) {
            toast("网址格式不正确");
            return;
        }
        webView.loadUrl(s);
    }

    private void setEngine(SearchEngine e, boolean announce) {
        setEngine(e, announce, true);
    }

    private void setEngine(SearchEngine e, boolean announce, boolean reloadHome) {
        prefs.setEngine(e);
        btnEngine.setText(e.label + " ▾");
        if (announce) toast("搜索源已切换为：" + e.label);
        notifyRemote();
        // 首页自己的搜索源按钮已经就地更新，不需要重载页面（重载会丢失遥控器焦点框）
        if (reloadHome && webView != null && isHomeUrl(currentUrl)) webView.loadUrl(HOME_URL);
    }

    private void goHome() {
        if (webView != null && !isHomeUrl(currentUrl)) {
            webView.loadUrl(HOME_URL);
        }
    }

    private void updateAddress(String url) {
        if (url != null && url.startsWith(ERROR_BASE)) {
            addrTitle.setText("无法打开网页");
            addrUrl.setText(prettyUrl(lastFailedUrl));
            return;
        }
        if (isHomeUrl(url)) {
            addrTitle.setText("青橙TV");
            addrUrl.setText("点此输入网址，或搜索内容");
            return;
        }
        String title = currentTitle == null ? "" : currentTitle.trim();
        if (title.isEmpty()) title = HistoryDialog.hostOf(url);
        addrTitle.setText(title.isEmpty() ? "青橙TV" : title);
        addrUrl.setText(prettyUrl(url));
    }

    private static String prettyUrl(String url) {
        if (url == null) return "";
        String s = url;
        if (s.startsWith("https://")) s = s.substring(8);
        else if (s.startsWith("http://")) s = s.substring(7);
        if (s.startsWith("www.")) s = s.substring(4);
        if (s.endsWith("/") && s.length() > 1) s = s.substring(0, s.length() - 1);
        if (s.length() > 110) s = s.substring(0, 110) + "…";
        return s;
    }

    private void showErrorPage(String url, String desc) {
        if (webView == null) return;
        lastFailedUrl = url;
        currentTitle = "无法打开网页";
        currentUrl = ERROR_BASE;
        String html = "<!doctype html><html><head><meta charset='utf-8'><title>无法打开网页</title>"
                + "<meta name='viewport' content='width=device-width,initial-scale=1'>"
                + "<style>html,body{height:100%;margin:0;background:#07171b;color:#eaf6f4;font-family:sans-serif}"
                + ".w{height:100%;display:flex;flex-direction:column;align-items:center;justify-content:center;text-align:center;padding:0 30px;box-sizing:border-box}"
                + "h1{font-size:26px;margin:0 0 12px;color:#ff8a3d}p{margin:4px 0;color:#9fb8b8;font-size:15px;word-break:break-all}"
                + ".u{color:#eaf6f4}.btns{margin-top:24px;display:flex;gap:16px}"
                + "button{font-size:17px;padding:12px 28px;border-radius:12px;border:1px solid #ffffff44;background:#1a3338;color:#eaf6f4}"
                + "button.p{background:#ff8a3d;color:#1b0e05;font-weight:bold;border:none}</style></head><body><div class='w'>"
                + "<h1>无法打开这个网页</h1><p class='u'>" + escapeHtml(url) + "</p><p>" + escapeHtml(desc) + "</p>"
                + "<div class='btns'><button class='p' onclick=\"window.__err('retry')\">重新加载</button>"
                + "<button onclick=\"window.__err('home')\">返回首页</button></div>"
                + "<p style='margin-top:26px;font-size:13px'>请检查电视的网络连接，或确认网址是否正确</p>"
                + "<script>window.__err=function(a){prompt('QCTV|web:'+(a==='retry'?'retry':'home'))}</script>"
                + "</div></body></html>";
        webView.loadDataWithBaseURL(ERROR_BASE, html, "text/html", "utf-8", ERROR_BASE);
    }

    private static String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    // ------------------------------------------------------------------ JS 桥（prompt 通道）

    private void handleJsPrompt(String body, JsPromptResult result) {
        String cmd = body;
        String arg = "";
        int bar = body.indexOf('|');
        if (bar >= 0) {
            cmd = body.substring(0, bar);
            arg = body.substring(bar + 1);
        }
        switch (cmd) {
            case "home:state":
                result.confirm(buildHomeStateJson());
                return;
            case "home:input":
                result.confirm("ok");
                ui.post(() -> openOmniboxDialog(false));
                return;
            case "home:engine": {
                result.confirm("ok");
                final SearchEngine e = SearchEngine.fromId(arg);
                ui.post(() -> setEngine(e, true, false));
                return;
            }
            case "home:open": {
                result.confirm("ok");
                final String u = arg;
                ui.post(() -> openUrlSmart(u));
                return;
            }
            case "home:search": {
                result.confirm("ok");
                final String q = arg;
                ui.post(() -> submitInput(q, true));
                return;
            }
            case "home:clearHistory":
                result.confirm("ok");
                ui.post(() -> {
                    history.clear();
                    toast("历史记录已清空");
                    notifyRemote();
                });
                return;
            case "web:input": {
                result.confirm("ok");
                String[] sp = arg.split("\\|", -1);
                final String val = decode(sp.length > 0 ? sp[0] : "");
                final String hint = decode(sp.length > 1 ? sp[1] : "");
                ui.post(() -> openWebInputDialog(val, hint));
                return;
            }
            case "web:media": {
                result.confirm("ok");
                String[] sp = arg.split("\\|");
                final boolean playing = sp.length > 0 && "1".equals(sp[0]);
                final boolean present = sp.length > 1 && "1".equals(sp[1]);
                ui.post(() -> {
                    if (mediaPlaying != playing || hasMedia != present) {
                        mediaPlaying = playing;
                        hasMedia = present;
                        notifyRemote();
                    }
                });
                return;
            }
            case "web:toast": {
                result.confirm("ok");
                final String msg = decode(arg);
                ui.post(() -> {
                    if (!destroyed && msg != null && !msg.isEmpty()) {
                        lastWebToast = msg;
                        toast(msg);
                        notifyRemote();
                    }
                });
                return;
            }
            case "web:open": {
                result.confirm("ok");
                final String u = decode(arg);
                ui.post(() -> openUrlSmart(u));
                return;
            }
            case "web:retry":
                result.confirm("ok");
                ui.post(() -> {
                    if (lastFailedUrl != null && !lastFailedUrl.isEmpty()) webView.loadUrl(lastFailedUrl);
                    else goHome();
                });
                return;
            case "web:home":
                result.confirm("ok");
                ui.post(this::goHome);
                return;
            case "web:player": {
                // 网页内核播不了该视频：带地址交给内置原生播放器
                result.confirm("ok");
                String[] sp = arg.split("\\|", -1);
                final String pu = decode(sp.length > 0 ? sp[0] : "");
                final String pt = decode(sp.length > 1 ? sp[1] : "");
                ui.post(() -> openNativePlayer(pu, pt));
                return;
            }
            case "web:neednative":
                // 网页只有 blob: 地址（MSE/hls.js 播放器不兼容）：用最近捕获到的 m3u8/mp4 直链兜底
                result.confirm("ok");
                ui.post(this::openNativePlayerFromPage);
                return;
            case "web:autonext":
                // 自动连播已点击“下一集”：记住时间，新页面加载完帮它自动开播
                result.confirm("ok");
                ui.post(() -> autoNextArmedAt = SystemClock.uptimeMillis());
                return;
            case "web:armplay":
                // 自动连播后站点仍不自动播放：网页放了隐形“播放”按钮，宿主派发真实 Enter 给一次用户手势
                result.confirm("ok");
                ui.post(() -> ui.postDelayed(() -> {
                    if (!destroyed && webView != null) {
                        try {
                            if (!webView.hasFocus() && focusZone == ZONE_WEB) webView.requestFocus();
                            dispatchTrustedEnter();
                        } catch (Throwable ignored) {
                        }
                    }
                }, 50));
                return;
            default:
                result.confirm("ok");
        }
    }

    private static String decode(String s) {
        try {
            return URLDecoder.decode(s, "UTF-8");
        } catch (Exception e) {
            return s == null ? "" : s;
        }
    }

    private String buildHomeStateJson() {
        JSONArray engines = Json.arr();
        for (SearchEngine e : SearchEngine.values()) {
            JSONObject x = Json.obj();
            Json.put(x, "id", e.id);
            Json.put(x, "name", e.label);
            Json.add(engines, x);
        }
        JSONArray his = Json.arr();
        List<HistoryStore.Item> recent = history.recent(2);
        for (HistoryStore.Item it : recent) {
            JSONObject x = Json.obj();
            String title = it.title == null || it.title.trim().isEmpty() ? HistoryDialog.hostOf(it.url) : it.title.trim();
            Json.put(x, "title", title);
            Json.put(x, "url", it.url);
            Json.put(x, "host", HistoryDialog.hostOf(it.url));
            Json.add(his, x);
        }
        JSONObject o = Json.obj();
        Json.put(o, "engine", prefs.engine().id);
        Json.put(o, "engines", engines);
        Json.put(o, "history", his);
        Json.put(o, "desktop", true);
        Json.put(o, "remoteOn", remote != null && remote.isRunning());
        Json.put(o, "remoteAddr", remote != null && remote.addr() != null ? remote.addr() : "");
        Json.put(o, "version", BuildConfig.VERSION_NAME);
        return o.toString();
    }

    private String buildStateJson() {
        JSONObject o = Json.obj();
        String url = currentUrl == null ? "" : currentUrl;
        if (url.isEmpty() && webView != null && webView.getUrl() != null) url = webView.getUrl();
        boolean home = isHomeUrl(url);
        boolean err = url.startsWith(ERROR_BASE);
        Json.put(o, "url", url == null ? "" : url);
        Json.put(o, "title", home ? "青橙TV 首页" : (err ? "无法打开网页" : (currentTitle == null ? "" : currentTitle)));
        Json.put(o, "home", home);
        Json.put(o, "error", err);
        Json.put(o, "loading", pageLoading);
        Json.put(o, "canGoBack", webView != null && webView.canGoBack());
        Json.put(o, "canGoForward", webView != null && webView.canGoForward());
        Json.put(o, "engine", prefs.engine().id);
        Json.put(o, "engineName", prefs.engine().label);
        Json.put(o, "fullscreen", isFullscreen);
        Json.put(o, "playing", mediaPlaying);
        Json.put(o, "hasMedia", hasMedia);
        Json.put(o, "desktop", true);
        Json.put(o, "cursor", cursorMode);
        Json.put(o, "cursorMode", prefs.cursorMode());
        Json.put(o, "mouse", physicalMouseConnected);
        Json.put(o, "mouseSeen", realMouseMoved);
        Json.put(o, "tv", isTelevision());
        String mi = mouseDevicesInfo == null ? "" : mouseDevicesInfo;
        if (mi.length() > 400) mi = mi.substring(0, 400) + "…";
        Json.put(o, "mouseDev", mi);
        String vd = videoDiag == null ? "" : videoDiag;
        if (vd.length() > 600) vd = vd.substring(0, 600) + "…";
        Json.put(o, "vid", vd);
        String tw = lastWebToast == null ? "" : lastWebToast;
        if (tw.length() > 160) tw = tw.substring(0, 160) + "…";
        Json.put(o, "errTip", tw);
        // v1.1.7：手机全控制需要的状态（版本、网页尺寸、当前输入弹窗、是否有可兜底的视频）
        Json.put(o, "version", BuildConfig.VERSION_NAME);
        Json.put(o, "vw", webView != null ? webView.getWidth() : 0);
        Json.put(o, "vh", webView != null ? webView.getHeight() : 0);
        // v1.1.8：鼠标实际显示状态 / 是否因空闲被隐藏 / 是否有弹窗打开
        boolean cursorShown = cursorView != null && cursorView.getVisibility() == View.VISIBLE;
        Json.put(o, "cursorShown", cursorShown);
        Json.put(o, "cursorIdle", cursorIdleHidden);
        Json.put(o, "dialogOpen", dialogShowing);
        boolean inputShown = false, inputWeb = false;
        String inputHint = "";
        try {
            InputDialog idlg = currentInput;
            if (idlg != null && idlg.isShowing()) {
                inputShown = true;
                inputWeb = idlg.isWebInput();
                inputHint = idlg.hintLabel();
            }
        } catch (Throwable ignored) {
        }
        Json.put(o, "inputOpen", inputShown);
        Json.put(o, "inputWeb", inputWeb);
        Json.put(o, "inputHint", inputHint == null ? "" : inputHint);
        Json.put(o, "hasNative", hasMedia || latestMediaUrl() != null);
        return o.toString();
    }

    private void notifyRemote() {
        try {
            if (remote != null) remote.setState(buildStateJson());
        } catch (Throwable ignored) {
        }
    }

    private void evaluate(String js) {
        try {
            if (webView != null) webView.evaluateJavascript(js, null);
        } catch (Throwable ignored) {
        }
    }

    // ------------------------------------------------------------------ 遥控器按键

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (ev != null && ev.getActionMasked() == MotionEvent.ACTION_DOWN) {
            try { onCursorActivity(); } catch (Throwable ignored) {}
        }
        return super.dispatchTouchEvent(ev);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        int code = event.getKeyCode();
        int action = event.getAction();
        if (action == KeyEvent.ACTION_DOWN) {
            try { onCursorActivity(); } catch (Throwable ignored) {}
        }

        if (code == KeyEvent.KEYCODE_BACK) {
            if (action == KeyEvent.ACTION_UP && !event.isCanceled()) onBackPressed();
            return true;
        }
        if (code == KeyEvent.KEYCODE_MENU) {
            if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) openMenu();
            return true;
        }
        if (isMediaKey(code)) {
            if (action == KeyEvent.ACTION_DOWN) handleMediaKey(code, event.getRepeatCount());
            return true;
        }
        if (isFullscreen) {
            switch (code) {
                case KeyEvent.KEYCODE_DPAD_LEFT:
                    if (action == KeyEvent.ACTION_DOWN) seekBy(-10, event.getRepeatCount());
                    return true;
                case KeyEvent.KEYCODE_DPAD_RIGHT:
                    if (action == KeyEvent.ACTION_DOWN) seekBy(10, event.getRepeatCount());
                    return true;
                case KeyEvent.KEYCODE_DPAD_CENTER:
                case KeyEvent.KEYCODE_ENTER:
                case KeyEvent.KEYCODE_NUMPAD_ENTER:
                    if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) mediaCmd("toggle");
                    return true;
                case KeyEvent.KEYCODE_DPAD_UP:
                case KeyEvent.KEYCODE_DPAD_DOWN:
                    if (action == KeyEvent.ACTION_DOWN) showHudTemporarily();
                    return true;
                default:
                    return super.dispatchKeyEvent(event);
            }
        }
        if (code == KeyEvent.KEYCODE_CHANNEL_UP || code == KeyEvent.KEYCODE_CHANNEL_DOWN) {
            // 部分电视遥控器的频道键映射为快进/快退
            if (action == KeyEvent.ACTION_DOWN) seekBy(code == KeyEvent.KEYCODE_CHANNEL_UP ? 10 : -10, event.getRepeatCount());
            return true;
        }

        // 网页区域 / 整屏：虚拟鼠标模式（没有物理鼠标时，方向键移动指针；指针可上移到顶栏按钮，也可在网页边缘滑动）
        if (cursorMode) {
            switch (code) {
                case KeyEvent.KEYCODE_DPAD_UP:
                case KeyEvent.KEYCODE_DPAD_DOWN:
                case KeyEvent.KEYCODE_DPAD_LEFT:
                case KeyEvent.KEYCODE_DPAD_RIGHT:
                    if (action == KeyEvent.ACTION_DOWN) {
                        if (event.getRepeatCount() == 0) startCursorHold(code);
                    } else if (action == KeyEvent.ACTION_UP) {
                        stopCursorHold(code);
                    }
                    return true;
                case KeyEvent.KEYCODE_DPAD_CENTER:
                case KeyEvent.KEYCODE_ENTER:
                case KeyEvent.KEYCODE_NUMPAD_ENTER:
                    if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) sendOk();
                    return true;
                default:
                    return super.dispatchKeyEvent(event);
            }
        }

        if (focusZone == ZONE_TOP) {
            if (action == KeyEvent.ACTION_DOWN && code == KeyEvent.KEYCODE_DPAD_DOWN) {
                enterWebZone();
                return true;
            }
            return super.dispatchKeyEvent(event);
        }

        // 网页区域：传统焦点框导航（首页 / 连接了物理鼠标时）
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_UP:
                if (action == KeyEvent.ACTION_DOWN) sendNav("up");
                return true;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (action == KeyEvent.ACTION_DOWN) sendNav("down");
                return true;
            case KeyEvent.KEYCODE_DPAD_LEFT:
                if (action == KeyEvent.ACTION_DOWN) sendNav("left");
                return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                if (action == KeyEvent.ACTION_DOWN) sendNav("right");
                return true;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
                if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) sendOk();
                return true;
            default:
                return super.dispatchKeyEvent(event);
        }
    }

    private static boolean isMediaKey(int code) {
        return code == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
                || code == KeyEvent.KEYCODE_MEDIA_PLAY
                || code == KeyEvent.KEYCODE_MEDIA_PAUSE
                || code == KeyEvent.KEYCODE_MEDIA_STOP
                || code == KeyEvent.KEYCODE_MEDIA_FAST_FORWARD
                || code == KeyEvent.KEYCODE_MEDIA_REWIND
                || code == KeyEvent.KEYCODE_MEDIA_NEXT
                || code == KeyEvent.KEYCODE_MEDIA_PREVIOUS;
    }

    private void handleMediaKey(int code, int repeatCount) {
        switch (code) {
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                mediaCmd("toggle");
                break;
            case KeyEvent.KEYCODE_MEDIA_PLAY:
                mediaCmd("play");
                break;
            case KeyEvent.KEYCODE_MEDIA_PAUSE:
            case KeyEvent.KEYCODE_MEDIA_STOP:
                mediaCmd("pause");
                break;
            case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD:
            case KeyEvent.KEYCODE_MEDIA_NEXT:
                seekBy(10, repeatCount);
                break;
            case KeyEvent.KEYCODE_MEDIA_REWIND:
            case KeyEvent.KEYCODE_MEDIA_PREVIOUS:
                seekBy(-10, repeatCount);
                break;
            default:
                break;
        }
    }

    @Override
    public void onBackPressed() {
        if (destroyed || isFinishing() || isDestroyed()) return;
        cancelCursorHold();
        if (isFullscreen) {
            exitFullscreen();
            return;
        }
        // v1.2.0：首页是根页面——在首页按返回（遥控器/顶栏/手机返回）绝不回退到之前访问的网站，只做“再按一次退出”
        String cur = currentUrl;
        if ((cur == null || cur.isEmpty()) && webView != null) cur = webView.getUrl();
        if (isHomeUrl(cur)) {
            if (webView != null) {
                try { if (webView.canGoBack()) webView.clearHistory(); } catch (Throwable ignored) {}
            }
            long nowHome = SystemClock.uptimeMillis();
            if (nowHome - lastBackAt < EXIT_INTERVAL_MS) {
                finish();
                return;
            }
            lastBackAt = nowHome;
            toast("再按一次返回键退出青橙TV");
            return;
        }
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
            return;
        }
        if (webView != null && !isHomeUrl(cur)) {
            goHome();
            return;
        }
        long now = SystemClock.uptimeMillis();
        if (now - lastBackAt < EXIT_INTERVAL_MS) {
            finish();
            return;
        }
        lastBackAt = now;
        toast("再按一次返回键退出青橙TV");
    }

    private void sendNav(String dir) {
        if (webView == null) return;
        if (cursorMode) {
            int code = "up".equals(dir) ? KeyEvent.KEYCODE_DPAD_UP
                    : "down".equals(dir) ? KeyEvent.KEYCODE_DPAD_DOWN
                    : "left".equals(dir) ? KeyEvent.KEYCODE_DPAD_LEFT : KeyEvent.KEYCODE_DPAD_RIGHT;
            moveCursor(code, 1f);
            return;
        }
        webView.evaluateJavascript("window.QCTV&&QCTV.nav?QCTV.nav('" + dir + "'):'none'", value -> {
            String r = jsonToStr(value);
            if ("none".equals(r) && "up".equals(dir)) enterTopZone();
        });
    }

    private void sendOk() {
        if (webView == null) return;
        if (cursorMode) {
            cursorClick();
            return;
        }
        // 向 WebView 派发真实的 Enter 按键事件（而不是 evaluateJavascript 调 QCTV.ok()）。
        // 页面脚本在受信任的 keydown 回调里执行点击，网页因此获得用户激活（user activation），
        // 避免 Chromium 的“历史操纵干预”在按返回键时跳过这一页。
        if (!webView.hasFocus() && focusZone == ZONE_WEB) webView.requestFocus();
        dispatchTrustedEnter();
    }

    private void dispatchTrustedEnter() {
        if (webView == null) return;
        long now = SystemClock.uptimeMillis();
        try {
            webView.dispatchKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER, 0));
            webView.dispatchKeyEvent(new KeyEvent(now, now + 12, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER, 0));
        } catch (Throwable ignored) {
        }
    }

    private static String jsonToStr(String v) {
        if (v == null) return "";
        v = v.trim();
        if (v.isEmpty() || v.equals("null")) return "";
        if (v.startsWith("\"")) {
            try {
                JSONArray a = new JSONArray("[" + v + "]");
                Object o = a.get(0);
                return o == null ? "" : String.valueOf(o);
            } catch (Exception e) {
                return v.replace("\"", "");
            }
        }
        return v;
    }

    private void enterTopZone() {
        cancelCursorHold();
        focusZone = ZONE_TOP;
        evaluate("window.QCTV&&QCTV.setActive&&QCTV.setActive(false)");
        View target = lastTopFocused != null ? lastTopFocused : btnAddress;
        target.requestFocus();
    }

    private void enterWebZone() {
        if (webView == null) return;
        focusZone = ZONE_WEB;
        webView.requestFocus();
        if (cursorMode) {
            if (cursorView != null && !isFullscreen) {
                ensureCursorSize();
                if (!cursorPositioned) centerCursor();
                applyBaseCursorVisibility();
            }
            evaluate("window.QCTV&&QCTV.setActive&&QCTV.setActive(false)");
        } else {
            evaluate("window.QCTV&&QCTV.setActive&&QCTV.setActive(true);window.QCTV&&QCTV.focusFirst&&QCTV.focusFirst()");
        }
    }

    private void restoreFocus() {
        if (isFinishing() || isDestroyed()) return;
        if (focusZone == ZONE_TOP && lastTopFocused != null) {
            lastTopFocused.requestFocus();
        } else if (webView != null) {
            focusZone = ZONE_WEB;
            webView.requestFocus();
        }
    }

    private void toast(String msg) {
        try {
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
        } catch (Throwable ignored) {
        }
    }

    // ------------------------------------------------------------------ 视频控制

    // ---- v1.1.7：内置播放器兜底（兼容更多视频） ----

    private static boolean looksLikeMediaUrl(String u) {
        if (u == null) return false;
        String s = u.toLowerCase();
        int q = s.indexOf('?');
        String path = q >= 0 ? s.substring(0, q) : s;
        return path.endsWith(".m3u8") || path.endsWith(".mp4") || path.endsWith(".flv")
                || path.endsWith(".mkv") || path.endsWith(".webm") || path.endsWith(".mov")
                || path.endsWith(".m4v") || path.endsWith(".mp3");
    }

    private void rememberMediaUrl(String u) {
        if (u == null || !looksLikeMediaUrl(u)) return;
        if (!(u.startsWith("http://") || u.startsWith("https://"))) return;
        synchronized (recentMedia) {
            recentMedia.remove(u);
            recentMedia.add(u);
            while (recentMedia.size() > 12) recentMedia.remove(0);
        }
    }

    private String latestMediaUrl() {
        synchronized (recentMedia) {
            return recentMedia.isEmpty() ? null : recentMedia.get(recentMedia.size() - 1);
        }
    }

    private boolean isPlayableMediaUrl(String u) {
        if (u == null) return false;
        String s = u.trim();
        return s.startsWith("http://") || s.startsWith("https://");
    }

    private void openNativePlayer(String url, String title) {
        if (destroyed) return;
        if (!isPlayableMediaUrl(url)) {
            openNativePlayerFromPage();
            return;
        }
        try {
            DialogCursor.dismissAll();
        } catch (Throwable ignored) {
        }
        cancelCursorHold();
        try {
            if (videoDialog != null) videoDialog.dismiss();
        } catch (Throwable ignored) {
        }
        try {
            if (currentInput != null) currentInput.dismiss();
        } catch (Throwable ignored) {
        }
        String t = title == null || title.trim().isEmpty() ? currentTitle : title.trim();
        PlayerActivity.play(this, url.trim(), currentUrl, t);
        toast("已用内置播放器打开");
    }

    /** 从当前页面的 video 元素（或最近捕获到的 m3u8/mp4 直链）启动内置播放器 */
    private void openNativePlayerFromPage() {
        if (destroyed || webView == null) return;
        final String fallback = latestMediaUrl();
        try {
            webView.evaluateJavascript("window.QCTV&&QCTV.videoSrc?QCTV.videoSrc():''", v -> {
                if (destroyed) return;
                String src = jsonToStr(v);
                if (isPlayableMediaUrl(src)) {
                    openNativePlayer(src, currentTitle);
                } else if (fallback != null) {
                    openNativePlayer(fallback, currentTitle);
                } else {
                    toast("当前页面没有检测到可播放的视频地址");
                }
            });
        } catch (Throwable t) {
            if (fallback != null) openNativePlayer(fallback, currentTitle);
        }
    }

    private void mediaCmd(String cmd) {
        if (webView == null) return;
        if ("fullscreen".equals(cmd)) {
            // 全屏需要“用户手势”：先在网页里放一个临时按钮并聚焦，再派发真实的 Enter 键点击它，
            // 这样遥控器/手机遥控触发的全屏也能生效（evaluateJavascript 直接调 requestFullscreen 会被拒绝）。
            cancelCursorHold();
            if (!webView.hasFocus()) {
                focusZone = ZONE_WEB;
                webView.requestFocus();
            }
            webView.evaluateJavascript("window.QCTV&&QCTV.armFs?QCTV.armFs():'na'", value -> {
                String r = jsonToStr(value);
                if ("1".equals(r)) {
                    ui.postDelayed(() -> dispatchTrustedEnter(), 40);
                } else if ("0".equals(r)) {
                    toast("当前页面没有检测到可播放的视频");
                } else {
                    mediaCmdDirect(cmd);
                }
            });
            return;
        }
        mediaCmdDirect(cmd);
    }

    private void mediaCmdDirect(String cmd) {
        if (webView == null) return;
        webView.evaluateJavascript("window.QCTV&&QCTV.media?QCTV.media('" + cmd + "'):'na'", value -> {
            if ("novideo".equals(jsonToStr(value))) toast("当前页面没有检测到可播放的视频");
        });
    }

    private void seekBy(int delta, int repeatCount) {
        long now = SystemClock.uptimeMillis();
        if (repeatCount > 0 && now - lastSeekAt < 220) return;
        lastSeekAt = now;
        mediaCmd(delta < 0 ? "seekback" : "seekfwd");
        if (isFullscreen) showHudTemporarily();
    }

    private void showHudTemporarily() {
        hud.setVisibility(View.VISIBLE);
        ui.removeCallbacks(hudHide);
        ui.postDelayed(hudHide, 2600);
    }

    private void exitFullscreen() {
        if (!isFullscreen && customView == null) return;
        WebChromeClient.CustomViewCallback cb = customViewCallback;
        cleanupCustomView();
        if (cb != null) {
            try {
                cb.onCustomViewHidden();
            } catch (Exception ignored) {
            }
        }
        evaluate("try{if(document.exitFullscreen){document.exitFullscreen()}else if(document.webkitExitFullscreen){document.webkitExitFullscreen()}}catch(e){}");
        if (focusZone == ZONE_WEB && webView != null) {
            try { webView.requestFocus(); } catch (Throwable ignored) {}
        }
    }

    private void cleanupCustomView() {
        if (customView == null && !isFullscreen) return;
        try {
            if (fullscreenContainer != null) {
                fullscreenContainer.removeAllViews();
                fullscreenContainer.setVisibility(View.GONE);
            }
        } catch (Throwable ignored) {
        }
        customView = null;
        customViewCallback = null;
        isFullscreen = false;
        try { if (hud != null) hud.setVisibility(View.GONE); } catch (Throwable ignored) {}
        notifyRemote();
        if (!destroyed) {
            updateCursorMode(false);
            ensureCursorPresent();
            onCursorActivity();
        }
    }

    // ------------------------------------------------------------------ 对话框

    private void openOmniboxDialog(final boolean autoVoice) {
        if (isFinishing() || isDestroyed() || destroyed) return;
        voice.cancel();
        String initial = "";
        String url = currentUrl;
        if (isHttp(url) && !url.startsWith(ERROR_BASE)) initial = url;
        final InputDialog dlg = InputDialog.show(this, InputDialog.MODE_OMNIBOX, initial, null,
                prefs.engine().label, this::requestVoice, (text, submit) -> submitInput(text, false));
        currentInput = dlg;
        dlg.onDismiss = () -> {
            if (currentInput == dlg) currentInput = null;
            voice.cancel();
            restoreFocus();
            notifyRemote();
        };
        notifyRemote();
        if (autoVoice) requestVoice(dlg);
    }

    private void openWebInputDialog(String value, String hint) {
        if (isFinishing() || isDestroyed() || destroyed) return;
        voice.cancel();
        final InputDialog dlg = InputDialog.show(this, InputDialog.MODE_WEB_INPUT, value, hint,
                prefs.engine().label, this::requestVoice, (text, submit) -> {
                    if (webView == null) return;
                    if (!submit) {
                        webView.evaluateJavascript("window.QCTV&&QCTV.applyInput?QCTV.applyInput(" + JSONObject.quote(text) + ",false):'0'", null);
                        return;
                    }
                    // 填入并提交：先让页面脚本记下文本，再由宿主派发真实 Enter 按键触发提交，
                    // 使表单提交带有用户手势，按返回键时能回到这个页面。
                    webView.evaluateJavascript("window.QCTV&&QCTV.prepareSubmit?QCTV.prepareSubmit(" + JSONObject.quote(text) + "):'0'", v -> ui.postDelayed(() -> {
                        if (destroyed || webView == null) return;
                        dispatchTrustedEnter();
                    }, 60));
                });
        currentInput = dlg;
        dlg.onDismiss = () -> {
            if (currentInput == dlg) currentInput = null;
            voice.cancel();
            restoreFocus();
            notifyRemote();
        };
        notifyRemote();
    }

    private void requestVoice(final InputDialog dlg) {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            pendingVoice = dlg;
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC);
            return;
        }
        startVoice(dlg);
    }

    private void startVoice(final InputDialog dlg) {
        voice.start(new VoiceHelper.Listener() {
            @Override
            public void onVoiceState(String message, boolean listening) {
                if (currentInput == dlg) dlg.setVoiceNotice(message);
            }

            @Override
            public void onVoiceResult(String text) {
                if (currentInput == dlg) dlg.submitVoiceText(text);
            }

            @Override
            public void onVoiceError(String message) {
                if (currentInput != dlg) return;
                dlg.clearVoiceNotice();
                showMessage("语音输入不可用", message);
            }
        });
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_MIC) {
            InputDialog dlg = pendingVoice;
            pendingVoice = null;
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                if (dlg != null && currentInput == dlg) startVoice(dlg);
            } else {
                showMessage("未获得麦克风权限", "语音输入需要麦克风权限。\n您可以继续使用屏幕键盘，或用手机扫码遥控输入。");
            }
        }
    }

    private void showMessage(String title, String text) {
        if (isFinishing() || isDestroyed() || destroyed) return;
        Dialogs.message(this, title, text);
    }

    private void openMenu() {
        if (isFinishing() || isDestroyed() || destroyed) return;
        cancelCursorHold();
        if (currentInput != null) {
            voice.cancel();
        }
        MenuDialog.show(this, prefs, hasMedia || latestMediaUrl() != null, new MenuDialog.Callback() {
            @Override
            public void onEngine(SearchEngine e) {
                setEngine(e, true);
            }

            @Override
            public void onNativePlayer() {
                openNativePlayerFromPage();
            }

            @Override
            public void onToggleCursor() {
                String next = prefs.nextCursorMode();
                prefs.setCursorMode(next);
                updateCursorMode(true);
                String label = Prefs.CURSOR_ON.equals(next) ? "始终开启（所有页面都会显示箭头指针）"
                        : Prefs.CURSOR_OFF.equals(next) ? "关闭" : "自动（没接鼠标时显示箭头指针）";
                toast("虚拟鼠标：" + label);
                notifyRemote();
            }

            @Override
            public void onZoomChanged() {
                int z = prefs.nextZoom();
                prefs.setZoom(z);
                if (webView != null) webView.getSettings().setTextZoom(z);
                toast("网页缩放：" + z + "%");
            }

            @Override
            public void onVideo() {
                openVideoDialog();
            }

            @Override
            public void onRemote() {
                openRemoteDialog();
            }

            @Override
            public void onHistory() {
                openHistoryDialog();
            }

            @Override
            public void onClearCache() {
                clearBrowsingData();
            }

            @Override
            public void onPrivacy() {
                PrivacyDialog.show(MainActivity.this, MainActivity.this::restoreFocus, url -> {
                    toast("正在青橙TV中打开官网 qy69.cn");
                    openUrlSmart(url);
                });
            }

            @Override
            public void onExit() {
                finish();
            }
        }, this::restoreFocus);
    }

    private void openVideoDialog() {
        if (isFinishing() || isDestroyed() || destroyed) return;
        View root = getLayoutInflater().inflate(R.layout.dialog_video, null);
        final Dialog d = Dialogs.base(this, root, 640);
        videoDialog = d;
        TextView info = root.findViewById(R.id.videoInfo);
        String t = currentTitle == null ? "" : currentTitle.trim();
        if (t.isEmpty()) t = HistoryDialog.hostOf(currentUrl);
        info.setText((mediaPlaying ? "正在播放：" : "检测到视频：") + t);

        root.findViewById(R.id.btnVBack).setOnClickListener(v -> seekBy(-10, 0));
        root.findViewById(R.id.btnVPlay).setOnClickListener(v -> mediaCmd("toggle"));
        root.findViewById(R.id.btnVFwd).setOnClickListener(v -> seekBy(10, 0));
        root.findViewById(R.id.btnVFull).setOnClickListener(v -> {
            d.dismiss();
            mediaCmd("fullscreen");
        });
        root.findViewById(R.id.btnVVolDown).setOnClickListener(v -> adjustVolume(-1));
        root.findViewById(R.id.btnVVolUp).setOnClickListener(v -> adjustVolume(1));
        root.findViewById(R.id.btnVMute).setOnClickListener(v -> mediaCmd("mute"));
        View nativeBtn = root.findViewById(R.id.btnVNative);
        if (nativeBtn != null) {
            nativeBtn.setOnClickListener(v -> {
                d.dismiss();
                openNativePlayerFromPage();
            });
        }
        View close = root.findViewById(R.id.btnVClose);
        close.setOnClickListener(v -> d.dismiss());
        d.setOnDismissListener(di -> {
            videoDialog = null;
            restoreFocus();
        });
        d.setOnShowListener(di -> root.findViewById(R.id.btnVPlay).post(root.findViewById(R.id.btnVPlay)::requestFocus));
        Dialogs.showClamped(this, d, 640);
    }

    private void openRemoteDialog() {
        if (isFinishing() || isDestroyed() || destroyed) return;
        voice.cancel();
        RemoteDialog.show(this, remote, this::restoreFocus);
    }

    private void openHistoryDialog() {
        if (isFinishing() || isDestroyed() || destroyed) return;
        voice.cancel();
        HistoryDialog.show(this, history, url -> openUrlSmart(url), this::restoreFocus);
    }

    private void clearBrowsingData() {
        try {
            if (webView == null) return;
            history.clear();
            CookieManager cm = CookieManager.getInstance();
            cm.removeAllCookies(null);
            cm.flush();
            WebStorage.getInstance().deleteAllData();
            webView.clearCache(true);
            webView.clearHistory();
            toast("已清除缓存、Cookie 与历史记录");
            if (isHomeUrl(currentUrl)) webView.reload();
            else goHome();
        } catch (Throwable t) {
            toast("清除失败：" + t.getClass().getSimpleName());
        }
    }

    private void adjustVolume(int dir) {
        try {
            AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
            if (am != null) {
                am.adjustStreamVolume(AudioManager.STREAM_MUSIC,
                        dir > 0 ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER,
                        AudioManager.FLAG_SHOW_UI);
            }
        } catch (Throwable ignored) {
        }
    }

    // ------------------------------------------------------------------ 虚拟鼠标（无物理鼠标时）

    private void setupCursor() {
        physicalMouseConnected = detectPhysicalMouse();
        realMouseMoved = false;
        try {
            InputManager im = (InputManager) getSystemService(INPUT_SERVICE);
            if (im != null) im.registerInputDeviceListener(inputDeviceListener, ui);
        } catch (Throwable ignored) {
        }
        ui.removeCallbacks(cursorWatchdog);
        ui.postDelayed(cursorWatchdog, 700);
    }

    /** 当前是不是电视设备（电视上不少机型会自带一个从不产生移动事件的“幽灵鼠标”输入设备） */
    private boolean isTelevision() {
        try {
            int mode = getResources().getConfiguration().uiMode & Configuration.UI_MODE_TYPE_MASK;
            return mode == Configuration.UI_MODE_TYPE_TELEVISION;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** 当前是否有“真正在用”的物理鼠标：电视上必须真的收到过鼠标移动事件才算数 */
    private boolean hasEffectivePhysicalMouse() {
        if (!physicalMouseConnected) return false;
        if (isTelevision() && !realMouseMoved) return false;
        return true;
    }

    /** 真实鼠标移动/悬停事件：收到才认为电视上确实接了物理鼠标；幽灵输入设备不会产生这个事件 */
    @Override
    public boolean dispatchGenericMotionEvent(MotionEvent ev) {
        if (ev != null) {
            try {
                int src = ev.getSource();
                int act = ev.getActionMasked();
                boolean hover = act == MotionEvent.ACTION_HOVER_MOVE || act == MotionEvent.ACTION_HOVER_ENTER;
                if (hover && (src & InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE) {
                    boolean skip = false;
                    InputManager im = (InputManager) getSystemService(INPUT_SERVICE);
                    InputDevice d = im == null ? null : im.getInputDevice(ev.getDeviceId());
                    if (d != null) {
                        int ds = d.getSources();
                        if ((ds & InputDevice.SOURCE_TOUCHSCREEN) == InputDevice.SOURCE_TOUCHSCREEN) skip = true;
                        if (d.getVendorId() == 0x0002 && d.getProductId() == 0x0006) skip = true;
                        if (Build.VERSION.SDK_INT >= 29) {
                            try {
                                if (d.isVirtual()) skip = true;
                            } catch (Throwable ignored) {
                            }
                        }
                    }
                    if (!skip) {
                        boolean changed = !realMouseMoved || !physicalMouseConnected;
                        realMouseMoved = true;
                        physicalMouseConnected = true;
                        if (changed && !destroyed) updateCursorMode(false);
                    }
                } else if (act == MotionEvent.ACTION_SCROLL
                        && (src & InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE) {
                    // 真实鼠标滚轮：交给页面按鼠标所在位置滚动，弹窗/子窗口优先滚自身
                    if (handleMouseWheel(ev)) return true;
                }
            } catch (Throwable ignored) {
            }
        }
        return super.dispatchGenericMotionEvent(ev);
    }

    /** 真实鼠标滚轮：把光标位置和滚动方向交给页面 QCTV.scrollAt，弹窗/子窗口可独立滚动 */
    private boolean handleMouseWheel(MotionEvent ev) {
        if (ev == null || destroyed || webView == null) return false;
        if (webView.getVisibility() != View.VISIBLE || pageLoading) return false;
        if (!isHttp(currentUrl) || isHomeUrl(currentUrl) || currentUrl.startsWith(ERROR_BASE)
                || "无法打开网页".equals(currentTitle)) return false;
        float vScroll = ev.getAxisValue(MotionEvent.AXIS_VSCROLL);
        float hScroll = ev.getAxisValue(MotionEvent.AXIS_HSCROLL);
        if (Math.abs(vScroll) < 0.001f && Math.abs(hScroll) < 0.001f) return false;
        int[] loc = new int[2];
        try {
            webView.getLocationOnScreen(loc);
        } catch (Throwable ignored) {
        }
        // getRawX/Y 是屏幕坐标；换算到网页区坐标后再除以缩放得到 CSS 像素
        float wx = ev.getRawX() - loc[0];
        float wy = ev.getRawY() - loc[1];
        if (wx < 1f || wy < 1f || wx > webView.getWidth() - 1f || wy > webView.getHeight() - 1f) return false;
        float s = webScale();
        if (s <= 0.05f) s = 1f;
        // Android AXIS_VSCROLL：+1 向上、-1 向下；AXIS_HSCROLL：+1 向右、-1 向左
        float dx = hScroll * 160f;
        float dy = -vScroll * 160f;
        final float cssX = wx / s;
        final float cssY = wy / s;
        try {
            String js = "window.QCTV&&QCTV.scrollAt?QCTV.scrollAt(" + cssX + "," + cssY + "," + dx + "," + dy + "):'0'";
            webView.evaluateJavascript(js, null);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** 检测到的带鼠标能力的输入设备摘要（只显示在本机设置/局域网遥控状态里，便于排查电视遥控器误判） */
    private String mouseDevicesInfo = "";

    /** 检测当前是否连接了物理鼠标（触摸屏设备、模拟器虚拟设备、带键盘/方向键的电视飞鼠遥控器都不算） */
    private boolean detectPhysicalMouse() {
        StringBuilder sb = new StringBuilder();
        boolean found = false;
        try {
            InputManager im = (InputManager) getSystemService(INPUT_SERVICE);
            if (im == null) {
                mouseDevicesInfo = "";
                return false;
            }
            for (int id : im.getInputDeviceIds()) {
                InputDevice d = im.getInputDevice(id);
                if (d == null) continue;
                int src = d.getSources();
                if ((src & InputDevice.SOURCE_MOUSE) != InputDevice.SOURCE_MOUSE) continue;
                String name = d.getName() == null ? "?" : d.getName();
                boolean virtual = false;
                if (Build.VERSION.SDK_INT >= 29) {
                    try {
                        virtual = d.isVirtual();
                    } catch (Throwable ignored) {
                    }
                }
                String reason = "";
                if ((src & InputDevice.SOURCE_TOUCHSCREEN) == InputDevice.SOURCE_TOUCHSCREEN) {
                    reason = "touchscreen";
                } else if (d.getVendorId() == 0x0002 && d.getProductId() == 0x0006) {
                    // 安卓模拟器自带的 PS/2 虚拟鼠标不算用户连接的物理鼠标
                    reason = "emulator";
                } else if (virtual) {
                    reason = "virtual";
                } else if ((src & InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD
                        || (src & InputDevice.SOURCE_DPAD) == InputDevice.SOURCE_DPAD
                        || (src & InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
                        || (src & InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK) {
                    // 电视遥控器 / 飞鼠遥控器 / 键鼠套装接收器：同时带键盘或方向键，不是“纯鼠标”
                    reason = "remote";
                }
                if (sb.length() > 0) sb.append("; ");
                sb.append(name).append("[src=0x").append(Integer.toHexString(src))
                        .append(",vid=0x").append(Integer.toHexString(d.getVendorId()))
                        .append(",pid=0x").append(Integer.toHexString(d.getProductId()))
                        .append(reason.isEmpty() ? ",MOUSE" : ",skip:" + reason).append("]");
                if (reason.isEmpty()) found = true;
            }
        } catch (Throwable ignored) {
        }
        mouseDevicesInfo = sb.toString();
        return found;
    }

    /** 鼠标插拔时刷新：拔掉鼠标 → 网页启用虚拟鼠标；插上鼠标 → 回到真实鼠标/焦点框导航 */
    private void refreshPhysicalMouse() {
        boolean now = detectPhysicalMouse();
        realMouseMoved = false;
        if (now == physicalMouseConnected) {
            if (!destroyed) updateCursorMode(false);
            return;
        }
        physicalMouseConnected = now;
        if (!destroyed) updateCursorMode(false);
    }

    /** 弹窗内是否启用虚拟鼠标（电视无物理鼠标且未手动关闭；始终开启时也启用） */
    boolean isDialogCursorActive() {
        if (destroyed || isFullscreen || prefs == null) return false;
        String cm = prefs.cursorMode();
        if (Prefs.CURSOR_OFF.equals(cm)) return false;
        if (Prefs.CURSOR_ON.equals(cm)) return true;
        return !hasEffectivePhysicalMouse();
    }

    void setDialogShowing(boolean showing) {
        if (dialogShowing == showing) return;
        dialogShowing = showing;
        applyBaseCursorVisibility();
    }

    private void applyBaseCursorVisibility() {
        // v1.1.8：加入"10 秒无操作自动隐藏"状态；其余条件不变
        boolean show = cursorMode && cursorPositioned && !isFullscreen && !dialogShowing
                && !cursorIdleHidden && cursorView != null && !destroyed;
        if (cursorView != null) {
            int vis = show ? View.VISIBLE : View.GONE;
            if (cursorView.getVisibility() != vis) cursorView.setVisibility(vis);
            if (show) cursorView.setAlpha(1f);
        }
        updateCursorHint();
    }

    /** 鼠标隐藏后的小提示条：只在"指针因 10 秒无操作被隐藏"且不在全屏/弹窗时显示 */
    private void updateCursorHint() {
        if (cursorHintView == null) return;
        boolean show = cursorMode && cursorIdleHidden && cursorHintVisible && !isFullscreen && !dialogShowing && !destroyed;
        int vis = show ? View.VISIBLE : View.GONE;
        if (cursorHintView.getVisibility() != vis) cursorHintView.setVisibility(vis);
        if (show) {
            try { cursorHintView.bringToFront(); } catch (Throwable ignored) {}
        }
    }

    /** 当前是否应该启用网页区虚拟鼠标（不改变状态，只做计算） */
    private boolean wantCursorMode() {
        if (prefs == null) return false;
        String cm = prefs.cursorMode();
        if (Prefs.CURSOR_ON.equals(cm)) {
            // 用户手动选择“始终开启”：所有页面（包括首页）都显示虚拟鼠标箭头
            return true;
        } else if (Prefs.CURSOR_OFF.equals(cm)) {
            return false;
        }
        // 自动：没接真正在用的物理鼠标且不在内置首页时显示（首页保持焦点框导航）
        // 电视上即使系统里挂着一个从不移动的“幽灵鼠标设备”，也照常显示虚拟鼠标
        return !hasEffectivePhysicalMouse() && !isHomeUrl(currentUrl);
    }

    /** 计算当前页面是否该启用虚拟鼠标，并同步指针显示与网页脚本状态 */
    private void updateCursorMode(boolean resetPos) {
        if (destroyed || webView == null) return;
        boolean want = wantCursorMode();
        boolean changed = false;
        if (want != cursorMode) {
            cursorMode = want;
            changed = true;
            if (want) resetPos = true;
        }
        if (want) {
            if (resetPos) cursorPositioned = false;
            if (cursorView != null) {
                ensureCursorSize();
                if (!cursorPositioned) centerCursor();
                applyBaseCursorVisibility();
            }
            evaluate("window.QCTV&&QCTV.setCursorMode&&QCTV.setCursorMode(true);"
                    + "window.QCTV&&QCTV.setActive&&QCTV.setActive(false)");
            scheduleCursorIdle();
        } else {
            cancelCursorHold();
            cursorIdleHidden = false;
            cursorHintVisible = false;
            ui.removeCallbacks(cursorIdleTask);
            ui.removeCallbacks(cursorHintTimeout);
            DialogCursor.setIdleHiddenAll(false);
            DialogCursor.setHintVisibleAll(false);
            applyBaseCursorVisibility();
            evaluate("window.QCTV&&QCTV.setCursorMode&&QCTV.setCursorMode(false);"
                    + "window.QCTV&&QCTV.setActive&&QCTV.setActive(" + (focusZone == ZONE_WEB) + ")");
        }
        DialogCursor.refreshAll(this);
        if (changed) notifyRemote();
    }

    /** 任何按键 / 触摸 / 手机遥控操作都调用：立即唤回被自动隐藏的鼠标，并重新计时 10 秒 */
    void onCursorActivity() {
        if (destroyed) return;
        if (cursorIdleHidden || cursorHintVisible) {
            cursorIdleHidden = false;
            cursorHintVisible = false;
            ui.removeCallbacks(cursorHintTimeout);
            DialogCursor.setIdleHiddenAll(false);
            DialogCursor.setHintVisibleAll(false);
            applyBaseCursorVisibility();
            notifyRemote();
        }
        scheduleCursorIdle();
    }

    private void scheduleCursorIdle() {
        ui.removeCallbacks(cursorIdleTask);
        if (!destroyed && cursorMode && !isFullscreen) {
            ui.postDelayed(cursorIdleTask, CURSOR_IDLE_HIDE_MS);
        }
    }

    /**
     * v1.1.8 兜底巡检：把 弹窗/全屏/指针位置/显示状态 拉回正常。
     * 解决电视端"用着用着鼠标就不见了"：无论是页面跳转没收到 onPageFinished、
     * 弹窗关闭回调丢失（dialogShowing 卡在 true）、全屏退出异常（isFullscreen 卡在 true），
     * 还是指针被意外隐藏/移出屏幕，都能在 1 秒内自动恢复。
     */
    private void ensureCursorPresent() {
        if (destroyed || webView == null || prefs == null) return;
        boolean dialogs = DialogCursor.hasDialogs();
        if (dialogs != dialogShowing) dialogShowing = dialogs;
        if (isFullscreen && (customView == null || fullscreenContainer == null
                || fullscreenContainer.getVisibility() != View.VISIBLE)) {
            isFullscreen = false;
            try { if (hud != null) hud.setVisibility(View.GONE); } catch (Throwable ignored) {}
            notifyRemote();
        }
        boolean want = wantCursorMode();
        if (want != cursorMode) updateCursorMode(false);
        if (cursorMode && !isFullscreen && cursorView != null) {
            int w = webView.getWidth(), h = webView.getHeight();
            if (w > 0 && h > 0) {
                ensureCursorSize();
                if (!cursorPositioned) centerCursor();
                else clampCursorToBounds();
            }
        }
        applyBaseCursorVisibility();
        DialogCursor.refreshAll(this);
    }

    /** 屏幕分辨率/网页区尺寸变化后，把指针夹回可见范围内 */
    private void clampCursorToBounds() {
        if (webView == null || cursorView == null) return;
        int w = webView.getWidth(), h = webView.getHeight();
        if (w <= 0 || h <= 0) return;
        int cs = ensureCursorSize();
        int offY = webOffsetY();
        float minX = cursorHotX, maxX = Math.max(minX, w - cs + cursorHotX);
        float minY = cursorHotY - offY, maxY = Math.max(minY, h - cs + cursorHotY);
        float nx = clampf(cursorX, minX, maxX);
        float ny = clampf(cursorY, minY, maxY);
        if (nx != cursorX || ny != cursorY) {
            cursorX = nx;
            cursorY = ny;
            applyCursorPosition();
        }
    }

    private int ensureCursorSize() {
        if (cursorView == null || webView == null) return 0;
        int w = webView.getWidth(), h = webView.getHeight();
        int base = Math.min(w, h);
        if (base <= 0) return cursorSize;
        int cs = Math.max(26, Math.min(76, Math.round(base * 0.058f)));
        if (cs != cursorSize) {
            cursorSize = cs;
            cursorView.getLayoutParams().width = cs;
            cursorView.getLayoutParams().height = cs;
            cursorView.requestLayout();
            cursorHotX = cs * (3.5f / 24f);
            cursorHotY = cs * (2.0f / 24f);
        }
        return cs;
    }

    private void centerCursor() {
        if (webView == null) return;
        ensureCursorSize();
        cursorX = webView.getWidth() * 0.5f;
        cursorY = webView.getHeight() * 0.5f;
        cursorPositioned = true;
        applyCursorPosition();
    }

    private void applyCursorPosition() {
        if (cursorView == null || webView == null) return;
        // 指针视图挂在根布局上（覆盖顶栏 + 网页区），按网页区原点换算成根布局坐标
        cursorView.setTranslationX(cursorX - cursorHotX);
        cursorView.setTranslationY(webOffsetY() + cursorY - cursorHotY);
    }

    /** 网页区左上角在根布局中的偏移（上方顶栏高度） */
    private int webOffsetY() {
        if (webView == null || root == null) return 0;
        try {
            int[] wl = new int[2], rl = new int[2];
            webView.getLocationInWindow(wl);
            root.getLocationInWindow(rl);
            int d = wl[1] - rl[1];
            return Math.max(0, d);
        } catch (Throwable ignored) {
            return toolbar != null ? toolbar.getHeight() : 0;
        }
    }

    private void setToolbarHover(View v) {
        if (toolbarHoverView == v) return;
        if (toolbarHoverView != null) toolbarHoverView.setSelected(false);
        toolbarHoverView = v;
        if (v != null) v.setSelected(true);
    }

    /** 当前指针（相对网页区的坐标）落在顶栏时，找出指针下方的顶栏按钮 */
    private View findToolbarButtonAt(float rootX, float rootY) {
        if (topButtons == null || root == null) return null;
        int offY = webOffsetY();
        if (rootY < 0f || rootY >= offY + 1f) return null;
        int[] rl = new int[2];
        root.getLocationInWindow(rl);
        int slop = Math.max(4, Dialogs.dp(this, 4));
        View best = null;
        float bestDist = Float.MAX_VALUE;
        for (View v : topButtons) {
            if (v == null || v.getVisibility() != View.VISIBLE || v.getWidth() <= 0) continue;
            int[] vl = new int[2];
            v.getLocationInWindow(vl);
            float l = vl[0] - rl[0] - slop;
            float t = vl[1] - rl[1] - slop;
            float r = l + v.getWidth() + slop * 2f;
            float b = t + v.getHeight() + slop * 2f;
            if (rootX >= l && rootX <= r && rootY >= t && rootY <= b) {
                float cx = (l + r) * 0.5f, cy = (t + b) * 0.5f;
                float d = Math.abs(rootX - cx) + Math.abs(rootY - cy);
                if (d < bestDist) {
                    bestDist = d;
                    best = v;
                }
            }
        }
        return best;
    }

    /** 指针在顶栏时刷新按钮高亮；离开顶栏时清除高亮并通知网页清理悬停 */
    private void updateTopHoverFromCursor(boolean sendWebHover) {
        int offY = webOffsetY();
        boolean inTop = cursorY < -0.5f;
        if (inTop) {
            if (!cursorInTopbar) {
                cursorInTopbar = true;
                evaluate("window.QCTV&&QCTV.hover&&QCTV.hover(-99999,-99999)");
            }
            setToolbarHover(findToolbarButtonAt(cursorX, offY + cursorY));
        } else {
            if (cursorInTopbar) {
                cursorInTopbar = false;
                setToolbarHover(null);
            }
            if (sendWebHover && cursorY >= 0f) sendHover();
        }
    }

    /** 虚拟鼠标点击顶栏按钮：直接触发该原生按钮的点击（返回/前进/首页/刷新/搜索源/地址栏/语音/遥控/菜单） */
    private boolean cursorClickToolbar() {
        int offY = webOffsetY();
        if (cursorY >= -0.5f) return false;
        View v = findToolbarButtonAt(cursorX, offY + cursorY);
        if (v != null && v.isEnabled()) {
            setToolbarHover(v);
            v.setPressed(true);
            v.postDelayed(() -> v.setPressed(false), 120);
            v.performClick();
        }
        return true;
    }

    private static float clampf(float v, float min, float max) {
        if (max < min) return min;
        return v < min ? min : (v > max ? max : v);
    }

    private void startCursorHold(int keyCode) {
        cancelCursorHold();
        cursorDir = keyCode;
        cursorHoldStart = SystemClock.uptimeMillis();
        moveCursor(keyCode, 1f);
        ui.postDelayed(cursorRepeat, 320);
    }

    private void stopCursorHold(int keyCode) {
        if (cursorDir == keyCode) {
            cursorDir = 0;
            ui.removeCallbacks(cursorRepeat);
        }
    }

    private void cancelCursorHold() {
        cursorDir = 0;
        ui.removeCallbacks(cursorRepeat);
    }

    private float webScale() {
        float s = 1f;
        try {
            if (webView != null) {
                float v = webView.getScale();
                if (v > 0.05f) s = v;
            }
        } catch (Throwable ignored) {
        }
        return s;
    }

    /** 按方向键移动虚拟鼠标：可上移到顶栏按钮；在网页边缘继续按同方向则滑动页面 */
    private void moveCursor(int keyCode, float mult) {
        if (webView == null || cursorView == null) return;
        onCursorActivity();
        int w = webView.getWidth(), h = webView.getHeight();
        if (w <= 0 || h <= 0) return;
        int cs = ensureCursorSize();
        if (!cursorPositioned) {
            cursorX = w * 0.5f;
            cursorY = h * 0.5f;
            cursorPositioned = true;
        }
        int offY = webOffsetY();
        float minX = cursorHotX, maxX = w - cs + cursorHotX;
        float webTopY = cursorHotY;                 // 指针顶到网页区上沿时的网页坐标
        float minY = cursorHotY - offY;             // 指针顶到整屏上沿（顶栏最上方）时的网页坐标
        float maxY = h - cs + cursorHotY;
        float step = Math.max(24f, Math.min(w, h) * 0.045f) * mult;
        boolean atLeft = cursorX <= minX + 0.5f, atRight = cursorX >= maxX - 0.5f;
        boolean atTop = cursorY <= minY + 0.5f, atBottom = cursorY >= maxY - 0.5f;
        int scrollDir = 0; // 1=页面视角向右 2=向左 3=向下
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_LEFT:
                if (atLeft) {
                    if (cursorY >= 0f) scrollDir = 2;
                } else {
                    cursorX = Math.max(minX, cursorX - step);
                }
                break;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                if (atRight) {
                    if (cursorY >= 0f) scrollDir = 1;
                } else {
                    cursorX = Math.min(maxX, cursorX + step);
                }
                break;
            case KeyEvent.KEYCODE_DPAD_UP:
                if (cursorY < 0f) {
                    // 已经在顶栏区域：继续向上，最多到屏幕上沿
                    cursorY = Math.max(minY, cursorY - step);
                } else if (cursorY <= webTopY + 0.5f) {
                    // 到达网页区顶部：页面还能向上滚就先滑动页面；滚到顶了再让箭头进入顶栏
                    if (!upEdgeChecking) checkScrollUpOrEnterToolbar(step);
                    return;
                } else {
                    cursorY = Math.max(webTopY, cursorY - step);
                }
                break;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (atBottom) {
                    if (cursorY >= 0f) scrollDir = 3;
                } else {
                    cursorY = Math.min(maxY, cursorY + step);
                }
                break;
            default:
                return;
        }
        applyCursorPosition();
        if (cursorY < -0.5f) {
            updateTopHoverFromCursor(false);
            return;
        }
        if (cursorInTopbar) updateTopHoverFromCursor(false);
        if (scrollDir != 0) edgeScroll(scrollDir);
        else sendHover();
    }

    /** 虚拟鼠标顶到网页上沿时：先判断页面/内部滚动容器还能否向上滚，否则把指针移入顶栏 */
    private void checkScrollUpOrEnterToolbar(final float step) {
        if (webView == null) return;
        long now = SystemClock.uptimeMillis();
        if (now - lastUpEdgeCheck < 200) return;
        lastUpEdgeCheck = now;
        upEdgeChecking = true;
        final float s = webScale();
        final String js = "window.QCTV&&QCTV.canScrollUp?QCTV.canScrollUp(" + (cursorX / s) + "," + (cursorY / s) + "):"
                + "(((window.pageYOffset||(document.documentElement&&document.documentElement.scrollTop)||0)>2)?'1':'0')";
        try {
            webView.evaluateJavascript(js, v -> {
                upEdgeChecking = false;
                if (destroyed || !cursorMode || webView == null || cursorView == null) return;
                if ("0".equals(jsonToStr(v))) {
                    int offY = webOffsetY();
                    float minY = cursorHotY - offY;
                    cursorY = Math.max(minY, cursorY - step);
                    applyCursorPosition();
                    updateTopHoverFromCursor(false);
                } else {
                    requestCursorScroll(0, -1);
                }
            });
        } catch (Throwable ignored) {
            upEdgeChecking = false;
        }
    }

    private void edgeScroll(int dir) {
        if (webView == null || !cursorMode) return;
        if (dir == 3) requestCursorScroll(0, 1);
        else if (dir == 1) requestCursorScroll(1, 0);
        else if (dir == 2) requestCursorScroll(-1, 0);
    }

    private void requestCursorScroll(final int sx, final int sy) {
        long now = SystemClock.uptimeMillis();
        if (now - lastCursorScroll < 230) return;
        lastCursorScroll = now;
        if (webView == null) return;
        int w = webView.getWidth(), h = webView.getHeight();
        if (w <= 0 || h <= 0) return;
        // v1.1.6：先按鼠标坐标在页面里滚（命中弹窗/子窗口内部滚动容器时只滚它，不带动底层页面）；
        // 页面没有可用的脚本滚动容器时再回退到原来的模拟触摸滑动。
        final float s = webScale();
        final float cssX = clampf(cursorX, 1f, Math.max(1f, w - 1f)) / (s > 0.05f ? s : 1f);
        final float cssY = clampf(cursorY, 1f, Math.max(1f, h - 1f)) / (s > 0.05f ? s : 1f);
        final float dx = sx * 240f;
        final float dy = sy * 190f;
        try {
            String js = "window.QCTV&&QCTV.scrollAt?QCTV.scrollAt(" + cssX + "," + cssY + "," + dx + "," + dy + "):'0'";
            webView.evaluateJavascript(js, v -> {
                if (destroyed || webView == null) return;
                String r = jsonToStr(v);
                if ("1".equals(r) || "2".equals(r) || "3".equals(r)) return;
                if (cursorMode) swipeScroll(sx, sy);
            });
        } catch (Throwable ignored) {
            if (cursorMode) swipeScroll(sx, sy);
        }
    }

    /** 在网页上模拟一次真实的触摸滑动（对普通页面、内部滚动容器、iframe 都有效，不会误触发点击） */
    private void swipeScroll(int sx, int sy) {
        if (webView == null) return;
        int w = webView.getWidth(), h = webView.getHeight();
        if (w <= 0 || h <= 0) return;
        float fromX, fromY, toX, toY;
        boolean anchored = cursorMode && cursorPositioned && cursorView != null;
        if (sy != 0) {
            float x = clampf(cursorX, w * 0.15f, w * 0.85f);
            float dist = Math.max(120f, h * 0.24f);
            float ay = anchored ? clampf(cursorY, h * 0.25f, h * 0.85f) : h * 0.5f;
            if (sy > 0) {
                fromY = Math.min(h - 1f, ay + dist / 2f);
                toY = Math.max(0f, fromY - dist);
            } else {
                fromY = Math.max(0f, ay - dist / 2f);
                toY = Math.min(h - 1f, fromY + dist);
            }
            fromX = x;
            toX = x;
        } else {
            float y = clampf(cursorY, h * 0.15f, h * 0.85f);
            float dist = Math.max(130f, w * 0.22f);
            float ax = anchored ? clampf(cursorX, w * 0.25f, w * 0.85f) : w * 0.5f;
            if (sx > 0) {
                fromX = Math.min(w - 1f, ax + dist / 2f);
                toX = Math.max(0f, fromX - dist);
            } else {
                fromX = Math.max(0f, ax - dist / 2f);
                toX = Math.min(w - 1f, fromX + dist);
            }
            fromY = y;
            toY = y;
        }
        final long downTime = SystemClock.uptimeMillis();
        sendTouch(downTime, downTime, MotionEvent.ACTION_DOWN, fromX, fromY);
        final int steps = 8;
        final int dur = 150;
        for (int i = 1; i <= steps; i++) {
            final float t = i / (float) steps;
            final float px = fromX + (toX - fromX) * t;
            final float py = fromY + (toY - fromY) * t;
            ui.postDelayed(() -> {
                if (!destroyed) sendTouch(downTime, SystemClock.uptimeMillis(), MotionEvent.ACTION_MOVE, px, py);
            }, (long) (dur * t));
        }
        // 结束时停 110ms 再抬手，避免产生惯性甩动
        ui.postDelayed(() -> {
            if (!destroyed) sendTouch(downTime, SystemClock.uptimeMillis(), MotionEvent.ACTION_UP, toX, toY);
        }, dur + 110);
    }

    /** 手机遥控「滑动」：按手指方向在电视网页上模拟一次真实触摸滑动（上下左右） */
    private void remoteSwipe(String dir) {
        if (webView == null || isFullscreen || dir == null) return;
        int w = webView.getWidth(), h = webView.getHeight();
        if (w <= 0 || h <= 0) return;
        long now = SystemClock.uptimeMillis();
        if (now < swipeBusyUntil) return;
        // 以虚拟指针位置为中心做手势（指针在网页弹窗/子容器上时，滑动更容易落在该容器内）
        boolean anchored = cursorMode && cursorPositioned && cursorView != null;
        float anchorX = anchored ? clampf(cursorX, w * 0.2f, w * 0.8f) : w * 0.5f;
        float anchorY = anchored ? clampf(cursorY, h * 0.2f, h * 0.8f) : h * 0.5f;
        float dv = h * 0.26f;
        float dh = w * 0.26f;
        float fromX, fromY, toX, toY;
        if ("up".equals(dir)) {
            fromX = toX = anchorX;
            fromY = Math.min(h - 1f, Math.max(dv, anchorY + dv / 2f));
            toY = fromY - dv;
        } else if ("down".equals(dir)) {
            fromX = toX = anchorX;
            fromY = Math.min(h - dv, Math.max(0f, anchorY - dv / 2f));
            toY = fromY + dv;
        } else if ("left".equals(dir)) {
            fromY = toY = anchorY;
            fromX = Math.min(w - 1f, Math.max(dh, anchorX + dh / 2f));
            toX = fromX - dh;
        } else if ("right".equals(dir)) {
            fromY = toY = anchorY;
            fromX = Math.min(w - dh, Math.max(0f, anchorX - dh / 2f));
            toX = fromX + dh;
        } else {
            return;
        }
        // 每次点击只滑动约 1/4 屏，动画放慢并停顿后再抬手，避免惯性甩动导致“点一下滑过头”
        swipeBusyUntil = now + 620;
        final float fx = fromX, fy = fromY, tx = toX, ty = toY;
        // v1.1.6：指针在弹窗/子窗口内时，手机滑动板也只滚该弹窗/子窗口，不带动底层页面
        boolean canTryInner = !pageLoading && isHttp(currentUrl) && !isHomeUrl(currentUrl)
                && !currentUrl.startsWith(ERROR_BASE) && !"无法打开网页".equals(currentTitle);
        if (!canTryInner) {
            performRemoteSwipeTouch(fx, fy, tx, ty);
            return;
        }
        int probeX = (cursorMode && cursorPositioned) ? Math.round(clampf(cursorX, 1f, w - 1f)) : Math.round(w * 0.5f);
        int probeY = (cursorMode && cursorPositioned && cursorY >= 0f) ? Math.round(clampf(cursorY, 1f, h - 1f)) : Math.round(h * 0.5f);
        float s = webScale();
        if (s <= 0.05f) s = 1f;
        float dx = "left".equals(dir) ? -140f : ("right".equals(dir) ? 140f : 0f);
        float dy = "up".equals(dir) ? -120f : ("down".equals(dir) ? 120f : 0f);
        final float cssX = probeX / s;
        final float cssY = probeY / s;
        try {
            String js = "window.QCTV&&QCTV.scrollInner?QCTV.scrollInner(" + cssX + "," + cssY + "," + dx + "," + dy + "):'0'";
            webView.evaluateJavascript(js, v -> {
                if (destroyed || webView == null) return;
                String r = jsonToStr(v);
                if ("1".equals(r) || "3".equals(r)) return;
                performRemoteSwipeTouch(fx, fy, tx, ty);
            });
        } catch (Throwable ignored) {
            performRemoteSwipeTouch(fx, fy, tx, ty);
        }
    }

    /** 手机遥控滑动：在网页上发送真实触摸滑动（弹窗内部已由脚本滚动时不走这里） */
    private void performRemoteSwipeTouch(final float fromX, final float fromY, final float toX, final float toY) {
        if (webView == null || destroyed) return;
        if (toolbarHoverView != null) setToolbarHover(null);
        if (!webView.hasFocus() && focusZone != ZONE_TOP) webView.requestFocus();
        final long downTime = SystemClock.uptimeMillis();
        sendTouch(downTime, downTime, MotionEvent.ACTION_DOWN, fromX, fromY);
        final int steps = 16;
        final int dur = 420;
        for (int i = 1; i <= steps; i++) {
            final float t = i / (float) steps;
            // 先快后慢的缓出曲线：末尾位移很小，抬手时几乎没有速度，不会触发惯性滑动
            final float eased = 1f - (1f - t) * (1f - t);
            final float px = fromX + (toX - fromX) * eased;
            final float py = fromY + (toY - fromY) * eased;
            ui.postDelayed(() -> {
                if (!destroyed) sendTouch(downTime, SystemClock.uptimeMillis(), MotionEvent.ACTION_MOVE, px, py);
            }, (long) (dur * t));
        }
        // 停住一段时间再抬手，彻底清掉速度
        ui.postDelayed(() -> {
            if (!destroyed) sendTouch(downTime, SystemClock.uptimeMillis(), MotionEvent.ACTION_UP, toX, toY);
        }, dur + 180);
    }

    /** 在指针位置模拟一次真实点击：顶栏按钮直接触发原生点击；网页内用真实触摸点击 */
    private void cursorClick() {
        if (webView == null || cursorView == null || !cursorMode) return;
        onCursorActivity();
        cancelCursorHold();
        if (webView.getWidth() <= 0 || webView.getHeight() <= 0) return;
        if (!cursorPositioned) centerCursor();
        if (cursorClickToolbar()) return;
        final float cx = cursorX, cy = cursorY;
        if (!webView.hasFocus()) {
            focusZone = ZONE_WEB;
            webView.requestFocus();
        }
        final float s = webScale();
        // 先问页面这个位置是不是文本输入框：是就直接弹出青橙TV的输入对话框（点击手感更直接，也不会因为
        // 输入框已经处于焦点而漏弹），不是的话再模拟真实触摸点击。
        webView.evaluateJavascript("window.QCTV&&QCTV.tapProbe?QCTV.tapProbe(" + (cx / s) + "," + (cy / s) + "):'0'", v -> {
            if (destroyed) return;
            if ("1".equals(jsonToStr(v))) return;
            sendCursorTap(cx, cy);
        });
    }

    private void sendCursorTap(final float cx, final float cy) {
        if (destroyed || webView == null || cursorView == null) return;
        final long t = SystemClock.uptimeMillis();
        sendTouch(t, t, MotionEvent.ACTION_DOWN, cx, cy);
        cursorView.setScaleX(0.82f);
        cursorView.setScaleY(0.82f);
        cursorView.postDelayed(() -> {
            if (cursorView != null) {
                cursorView.setScaleX(1f);
                cursorView.setScaleY(1f);
            }
        }, 100);
        ui.postDelayed(() -> {
            if (!destroyed) sendTouch(t, SystemClock.uptimeMillis(), MotionEvent.ACTION_UP, cx, cy);
        }, 55);
    }

    private void sendTouch(long downTime, long eventTime, int action, float x, float y) {
        if (webView == null) return;
        try {
            MotionEvent ev = MotionEvent.obtain(downTime, eventTime, action, x, y, 0);
            ev.setSource(InputDevice.SOURCE_TOUCHSCREEN);
            webView.dispatchTouchEvent(ev);
            ev.recycle();
        } catch (Throwable ignored) {
        }
    }

    /** 指针移动后向网页补发悬停事件（让网页的 hover 菜单、按钮高亮跟着光标走） */
    private void sendHover() {
        if (!cursorMode || webView == null) return;
        long now = SystemClock.uptimeMillis();
        if (now - lastHoverAt < 70) return;
        lastHoverAt = now;
        float s = webScale();
        evaluate("window.QCTV&&QCTV.hover&&QCTV.hover(" + (cursorX / s) + "," + (cursorY / s) + ")");
    }

    // ------------------------------------------------------------------ 局域网遥控指令

    private void handleRemoteCommand(String action, String value) {
        if (destroyed) return;
        onCursorActivity();
        if (webView == null && !"back".equals(action)) return;
        switch (action) {
            case "back":
                // 弹窗打开时手机返回键先关闭弹窗，不再让底层网页后退
                if (!DialogCursor.handleRemoteBack()) onBackPressed();
                break;
            case "forward":
                if (webView.canGoForward()) webView.goForward();
                break;
            case "reload":
                webView.reload();
                break;
            case "home":
                DialogCursor.dismissAll();
                goHome();
                break;
            case "up":
            case "down":
            case "left":
            case "right":
                if (!DialogCursor.handleRemoteDirection(action)) remoteNav(action);
                break;
            case "ok":
                // 弹窗/虚拟鼠标激活时优先点击指针当前位置，避免误点旧焦点按钮（如“返回”）
                if (!DialogCursor.handleRemoteClick()) remoteOk();
                break;
            case "search": {
                String v = value == null ? "" : value.trim();
                if (!v.isEmpty()) {
                    toast("手机遥控：搜索「" + ellipsize(v, 18) + "」");
                    submitInput(v, true);
                }
                break;
            }
            case "open": {
                String v = value == null ? "" : value.trim();
                if (v.isEmpty()) break;
                if (looksLikeUrl(v)) {
                    toast("手机遥控：打开 " + ellipsize(v, 30));
                    DialogCursor.dismissAll();
                    openUrlSmart(v);
                } else {
                    toast("手机遥控：网址格式不正确，要搜索请点「搜索」");
                }
                break;
            }
            case "engine": {
                SearchEngine se = SearchEngine.find(value);
                if (se != null) setEngine(se, true);
                break;
            }
            case "cursor": {
                String next = prefs.nextCursorMode();
                prefs.setCursorMode(next);
                updateCursorMode(true);
                String label = Prefs.CURSOR_ON.equals(next) ? "始终开启"
                        : Prefs.CURSOR_OFF.equals(next) ? "关闭" : "自动";
                toast("手机遥控：虚拟鼠标" + label);
                break;
            }
            case "showcursor": {
                // 唤出被自动隐藏的鼠标，并把指针定位到屏幕中央
                cursorIdleHidden = false;
                cursorHintVisible = false;
                ui.removeCallbacks(cursorHintTimeout);
                DialogCursor.setIdleHiddenAll(false);
                DialogCursor.setHintVisibleAll(false);
                if (cursorMode) {
                    centerCursor();
                }
                applyBaseCursorVisibility();
                DialogCursor.refreshAll(this);
                onCursorActivity();
                notifyRemote();
                break;
            }
            case "swipe":
                remoteSwipe(value == null ? "" : value.trim());
                break;
            case "play":
                mediaCmd("toggle");
                break;
            case "diag": {
                // 读取当前网页的视频/脚本诊断信息，结果放进 /api/poll 的 vid 字段（只在本机局域网可见）
                if (webView != null) {
                    webView.evaluateJavascript("window.QCTV&&QCTV.diag?QCTV.diag():''", res -> {
                        String d = jsonToStr(res);
                        videoDiag = d == null ? "" : d;
                        notifyRemote();
                    });
                }
                break;
            }
            case "seekback":
                seekBy(-10, 0);
                break;
            case "seekfwd":
                seekBy(10, 0);
                break;
            case "fullscreen":
                if (isFullscreen) exitFullscreen();
                else mediaCmd("fullscreen");
                break;
            case "volup":
                adjustVolume(1);
                break;
            case "voldown":
                adjustVolume(-1);
                break;
            case "mute":
                mediaCmd("mute");
                break;
            // ---- v1.1.7：手机全控制新增指令 ----
            case "menu":
                openMenu();
                break;
            case "voice":
                openOmniboxDialog(true);
                break;
            case "history":
                openHistoryDialog();
                break;
            case "native":
                openNativePlayerFromPage();
                break;
            case "webinput": {
                // 手机端把文字填进电视当前网页输入框 / 当前输入弹窗（支持中文）
                String raw = value == null ? "" : value;
                String text;
                boolean submit = false;
                try {
                    JSONObject j = new JSONObject(raw);
                    text = j.optString("text", "");
                    submit = j.optBoolean("submit", false);
                } catch (Throwable t) {
                    text = raw;
                }
                applyRemoteText(text, submit);
                break;
            }
            case "pointer": {
                // 手机触控板拖动：相对移动电视上的虚拟鼠标（弹窗打开时移动弹窗里的鼠标）
                String[] sp = (value == null ? "" : value).split(",");
                try {
                    float dx = Float.parseFloat(sp[0].trim());
                    float dy = sp.length > 1 ? Float.parseFloat(sp[1].trim()) : 0f;
                    if (!DialogCursor.handleRemotePointer(dx, dy)) remotePointerMove(dx, dy);
                } catch (Throwable ignored) {
                }
                break;
            }
            case "tap":
                if (!DialogCursor.handleRemoteTap()) remoteTap();
                break;
            case "scroll": {
                // 手机触控板双指滚动：按指针位置滚动页面 / 弹窗内部滚动容器
                String[] sp = (value == null ? "" : value).split(",");
                try {
                    float dx = Float.parseFloat(sp[0].trim());
                    float dy = sp.length > 1 ? Float.parseFloat(sp[1].trim()) : 0f;
                    if (!DialogCursor.handleRemoteScroll(dx, dy)) remoteScroll(dx, dy);
                } catch (Throwable ignored) {
                }
                break;
            }
            default:
                break;
        }
        // 手指拖动/滚动/滑动属于高频指令，/api/cmd 的响应已经带回状态，无需再广播唤醒所有长轮询
        if (!"pointer".equals(action) && !"scroll".equals(action) && !"swipe".equals(action)) {
            notifyRemote();
        }
    }

    /** 手机输入的文字：优先填进电视当前打开的输入弹窗，否则直接填进网页最近点过的输入框 */
    private void applyRemoteText(String text, boolean submit) {
        if (destroyed) return;
        final String t = text == null ? "" : text;
        InputDialog dlg = currentInput;
        if (dlg != null && dlg.isShowing()) {
            try {
                dlg.submitExternal(t, submit);
                toast("手机输入：已填入" + (dlg.isWebInput() && submit ? "并提交" : ""));
                return;
            } catch (Throwable ignored) {
            }
        }
        if (webView == null) return;
        String js = "window.QCTV&&QCTV.applyText?QCTV.applyText(" + JSONObject.quote(t) + "," + (submit ? "true" : "false") + "):'0'";
        webView.evaluateJavascript(js, v -> {
            if (destroyed) return;
            String r = jsonToStr(v);
            if ("0".equals(r) || r.isEmpty()) {
                toast("没有找到网页输入框：请先在电视上点一下要输入的位置");
            } else {
                toast(submit ? "手机输入：已填入并提交" : "手机输入：已填入");
            }
        });
    }

    /** 弹窗内手机触控板缩放用：当前网页区宽度（像素） */
    int remoteViewWidth() {
        try {
            return webView != null ? webView.getWidth() : 0;
        } catch (Throwable ignored) {
            return 0;
        }
    }

    /** 手机触控板拖动：按手指位移移动电视上的虚拟鼠标（没开虚拟鼠标时自动切到“始终开启”） */
    private void remotePointerMove(float dx, float dy) {
        if (webView == null || destroyed || isFullscreen) return;
        if (!cursorMode || cursorView == null) {
            prefs.setCursorMode(Prefs.CURSOR_ON);
            updateCursorMode(true);
            if (!cursorMode || cursorView == null) return;
        }
        int w = webView.getWidth(), h = webView.getHeight();
        if (w <= 0 || h <= 0) return;
        int cs = ensureCursorSize();
        if (!cursorPositioned) centerCursor();
        int offY = webOffsetY();
        float minX = cursorHotX, maxX = w - cs + cursorHotX;
        float minY = cursorHotY - offY, maxY = h - cs + cursorHotY;
        cursorX = clampf(cursorX + dx, minX, maxX);
        cursorY = clampf(cursorY + dy, minY, maxY);
        applyCursorPosition();
        if (cursorY < -0.5f) {
            updateTopHoverFromCursor(false);
        } else {
            if (cursorInTopbar) updateTopHoverFromCursor(false);
            sendHover();
        }
    }

    private void remoteTap() {
        if (webView == null || destroyed || isFullscreen) return;
        if (!cursorMode || cursorView == null) {
            remoteOk();
            return;
        }
        if (!cursorPositioned) centerCursor();
        cursorClick();
    }

    private void remoteScroll(float dx, float dy) {
        if (webView == null || destroyed || isFullscreen) return;
        long now = SystemClock.uptimeMillis();
        if (now - lastRemoteScrollAt < 90) return;
        lastRemoteScrollAt = now;
        int w = webView.getWidth(), h = webView.getHeight();
        if (w <= 0 || h <= 0) return;
        float s = webScale();
        if (s <= 0.05f) s = 1f;
        float px = (cursorMode && cursorPositioned) ? clampf(cursorX, 1f, w - 1f) : w * 0.5f;
        float py = (cursorMode && cursorPositioned && cursorY >= 0f) ? clampf(cursorY, 1f, h - 1f) : h * 0.5f;
        final float cssX = px / s;
        final float cssY = py / s;
        final float sdx = dx, sdy = dy;
        try {
            String js = "window.QCTV&&QCTV.scrollAt?QCTV.scrollAt(" + cssX + "," + cssY + "," + sdx + "," + sdy + "):'0'";
            webView.evaluateJavascript(js, v -> {
                if (destroyed || webView == null) return;
                String r = jsonToStr(v);
                if ("1".equals(r) || "2".equals(r) || "3".equals(r)) return;
                if (Math.abs(sdy) >= Math.abs(sdx)) remoteSwipe(sdy >= 0 ? "down" : "up");
                else remoteSwipe(sdx >= 0 ? "right" : "left");
            });
        } catch (Throwable ignored) {
        }
    }

    private void remoteNav(String dir) {
        if (webView == null) return;
        if (cursorMode) {
            sendNav(dir);
            return;
        }
        if (focusZone == ZONE_TOP) {
            focusZone = ZONE_WEB;
            webView.requestFocus();
        }
        sendNav(dir);
    }

    private void remoteOk() {
        if (webView == null) return;
        // 虚拟鼠标开启时，手机确认键必须点击虚拟指针所在位置（包括顶栏按钮），不能误点旧焦点视图
        if (cursorMode) {
            sendOk();
            return;
        }
        View f = getCurrentFocus();
        if (f != null && f != webView) {
            f.performClick();
            return;
        }
        sendOk();
    }

    private static String ellipsize(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }
}