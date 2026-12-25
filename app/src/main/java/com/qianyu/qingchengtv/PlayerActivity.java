package com.qianyu.qingchengtv;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Color;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 青橙TV 内置播放器（纯系统 MediaPlayer，无第三方库、无网络上报）。
 *
 * 用于兜底网页内核播放不了的视频（HLS/m3u8、mp4、flv 等）：
 *  - 支持 http/https 直链，自动带上当前页面 Referer 与桌面 UA；
 *  - 遥控器：确定 播放/暂停，左右 快退/快进 10 秒，上下 音量，菜单 切换适应/铺满，返回 退出；
 *  - MediaPlayer 失败时尝试调用电视上已安装的第三方播放器，仍失败则给出明确提示。
 */
public class PlayerActivity extends Activity implements SurfaceHolder.Callback {
    public static final String EXTRA_URL = "url";
    public static final String EXTRA_REFERER = "referer";
    public static final String EXTRA_TITLE = "title";

    private static final int SEEK_STEP_MS = 10000;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private MediaPlayer player;
    private AspectSurfaceView surfaceView;
    private SurfaceHolder holder;
    private boolean surfaceReady = false;
    private boolean prepared = false;
    private boolean completed = false;
    private boolean triedExternal = false;
    private boolean destroyed = false;
    private boolean fillMode = false;
    private AudioManager audioManager;
    private AudioManager.OnAudioFocusChangeListener focusListener;
    private boolean pausedByFocus = false;

    private String url;
    private String referer;
    private String title;
    private int videoW = 0, videoH = 0;
    private int lastBuf = 0;

    private LinearLayout bottomHud;
    private TextView stateText;
    private TextView timeText;
    private TextView hintText;
    private ProgressBar progressBar;
    private TextView centerText;

    private final Runnable hideHud = () -> {
        if (bottomHud != null) bottomHud.setVisibility(View.GONE);
    };
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (destroyed) return;
            if (bottomHud != null && bottomHud.getVisibility() == View.VISIBLE) updateProgress();
            ui.postDelayed(this, 500);
        }
    };

    /** 按视频宽高比做“适应屏幕 / 铺满屏幕”的 SurfaceView */
    private static final class AspectSurfaceView extends SurfaceView {
        int vw = 0, vh = 0;
        boolean fill = false;

        AspectSurfaceView(Activity act) {
            super(act);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int w = MeasureSpec.getSize(widthMeasureSpec);
            int h = MeasureSpec.getSize(heightMeasureSpec);
            if (vw > 0 && vh > 0 && w > 0 && h > 0) {
                float sw = (float) w / (float) vw;
                float sh = (float) h / (float) vh;
                float scale = fill ? Math.max(sw, sh) : Math.min(sw, sh);
                w = Math.round(vw * scale);
                h = Math.round(vh * scale);
            }
            setMeasuredDimension(w, h);
        }
    }

    public static void play(Activity act, String url, String referer, String title) {
        if (act == null || url == null || url.trim().isEmpty()) return;
        try {
            Intent i = new Intent(act, PlayerActivity.class);
            i.putExtra(EXTRA_URL, url.trim());
            i.putExtra(EXTRA_REFERER, referer == null ? "" : referer);
            i.putExtra(EXTRA_TITLE, title == null ? "" : title);
            act.startActivity(i);
        } catch (Throwable t) {
            try {
                Toast.makeText(act, "内置播放器启动失败", Toast.LENGTH_SHORT).show();
            } catch (Throwable ignored) {
            }
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        hideSystemBars();
        Intent intent = getIntent();
        url = intent == null ? "" : intent.getStringExtra(EXTRA_URL);
        referer = intent == null ? "" : intent.getStringExtra(EXTRA_REFERER);
        title = intent == null ? "" : intent.getStringExtra(EXTRA_TITLE);
        if (TextUtils.isEmpty(url)) {
            finish();
            return;
        }
        audioManager = (AudioManager) getSystemService(AUDIO_SERVICE);
        buildViews();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void buildViews() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);

        surfaceView = new AspectSurfaceView(this);
        surfaceView.getHolder().addCallback(this);
        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        slp.gravity = Gravity.CENTER;
        root.addView(surfaceView, slp);

        centerText = new TextView(this);
        centerText.setTextColor(0xFF9FB8B8);
        centerText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        centerText.setGravity(Gravity.CENTER);
        centerText.setText("正在加载视频…");
        root.addView(centerText, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        bottomHud = new LinearLayout(this);
        bottomHud.setOrientation(LinearLayout.VERTICAL);
        bottomHud.setBackgroundColor(0xB3000000);
        bottomHud.setPadding(dp(18), dp(10), dp(18), dp(10));

        stateText = new TextView(this);
        stateText.setTextColor(0xFFEAF6F4);
        stateText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        stateText.setSingleLine(true);
        stateText.setEllipsize(TextUtils.TruncateAt.END);
        stateText.setText(TextUtils.isEmpty(title) ? "内置播放器" : title);
        bottomHud.addView(stateText);

        timeText = new TextView(this);
        timeText.setTextColor(0xFFFFB36B);
        timeText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        timeText.setText("00:00 / 00:00");
        bottomHud.addView(timeText);

        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(1000);
        progressBar.setFocusable(false);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(8));
        plp.topMargin = dp(6);
        bottomHud.addView(progressBar, plp);

        hintText = new TextView(this);
        hintText.setTextColor(0xFF9FB8B8);
        hintText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        hintText.setText("确定：播放/暂停　左右：快退/快进 10 秒　上下：音量　菜单：适应/铺满　返回：退出");
        hintText.setPadding(0, dp(6), 0, 0);
        bottomHud.addView(hintText);

        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.gravity = Gravity.BOTTOM;
        root.addView(bottomHud, blp);

        setContentView(root);
        showHud();
        ui.postDelayed(tick, 500);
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

    private void showHud() {
        if (bottomHud != null) bottomHud.setVisibility(View.VISIBLE);
        ui.removeCallbacks(hideHud);
        ui.postDelayed(hideHud, 4000);
    }

    // ------------------------------------------------------------------ 播放器生命周期

    @Override
    public void surfaceCreated(SurfaceHolder h) {
        holder = h;
        surfaceReady = true;
        initPlayer();
    }

    @Override
    public void surfaceChanged(SurfaceHolder h, int format, int width, int height) {
        holder = h;
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder h) {
        surfaceReady = false;
        releasePlayer();
    }

    private void initPlayer() {
        if (destroyed || !surfaceReady || holder == null) return;
        releasePlayer();
        try {
            final MediaPlayer mp = new MediaPlayer();
            player = mp;
            prepared = false;
            completed = false;
            lastBuf = 0;
            mp.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                    .build());
            requestAudioFocus();
            Map<String, String> headers = new HashMap<>();
            headers.put("User-Agent", DesktopMode.DESKTOP_UA);
            if (!TextUtils.isEmpty(referer) && (referer.startsWith("http://") || referer.startsWith("https://"))) {
                headers.put("Referer", referer);
            }
            mp.setDataSource(this, Uri.parse(url), headers);
            mp.setDisplay(holder);
            mp.setScreenOnWhilePlaying(true);
            mp.setOnPreparedListener(m -> {
                if (destroyed || player != m) return;
                prepared = true;
                try {
                    videoW = m.getVideoWidth();
                    videoH = m.getVideoHeight();
                    surfaceView.vw = videoW;
                    surfaceView.vh = videoH;
                    surfaceView.requestLayout();
                } catch (Throwable ignored) {
                }
                if (centerText != null) centerText.setVisibility(View.GONE);
                try {
                    m.start();
                } catch (Throwable ignored) {
                }
                updateProgress();
                showHud();
            });
            mp.setOnInfoListener((m, what, extra) -> {
                if (what == MediaPlayer.MEDIA_INFO_BUFFERING_START) {
                    if (centerText != null) {
                        centerText.setVisibility(View.VISIBLE);
                        centerText.setText("正在缓冲…");
                    }
                } else if (what == MediaPlayer.MEDIA_INFO_BUFFERING_END
                        || what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                    if (centerText != null) centerText.setVisibility(View.GONE);
                }
                return false;
            });
            mp.setOnBufferingUpdateListener((m, percent) -> lastBuf = percent);
            mp.setOnCompletionListener(m -> {
                if (destroyed || player != m) return;
                completed = true;
                if (stateText != null) stateText.setText("播放完成");
                if (centerText != null) {
                    centerText.setVisibility(View.VISIBLE);
                    centerText.setText("播放完成");
                }
                showHud();
            });
            mp.setOnErrorListener((m, what, extra) -> {
                if (destroyed || player != m) return true;
                handlePlayError(what, extra);
                return true;
            });
            mp.prepareAsync();
        } catch (Throwable t) {
            handlePlayError(-1, 0);
        }
    }

    private void releasePlayer() {
        MediaPlayer mp = player;
        player = null;
        prepared = false;
        if (mp != null) {
            try { mp.reset(); } catch (Throwable ignored) {}
            try { mp.release(); } catch (Throwable ignored) {}
        }
    }

    private void handlePlayError(int what, int extra) {
        if (destroyed) return;
        releasePlayer();
        if (!triedExternal) {
            triedExternal = true;
            if (openWithExternalPlayer()) {
                finish();
                return;
            }
        }
        String msg = "播放失败：网页内核与内置播放器都不支持该视频格式，或视频地址已失效\n(" + what + "/" + extra + ")";
        if (centerText != null) {
            centerText.setVisibility(View.VISIBLE);
            centerText.setText(msg);
        }
        if (stateText != null) stateText.setText("播放失败");
        showHud();
    }

    private void requestAudioFocus() {
        if (audioManager == null) return;
        try {
            if (focusListener == null) {
                focusListener = change -> {
                    if (change == AudioManager.AUDIOFOCUS_LOSS) {
                        pausedByFocus = false;
                        abandonAudioFocus();
                        try { if (player != null && player.isPlaying()) player.pause(); } catch (Throwable ignored) {}
                    } else if (change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                        try {
                            if (player != null && player.isPlaying()) {
                                pausedByFocus = true;
                                player.pause();
                            }
                        } catch (Throwable ignored) {
                        }
                    } else if (change == AudioManager.AUDIOFOCUS_GAIN) {
                        if (pausedByFocus) {
                            pausedByFocus = false;
                            try {
                                if (player != null && prepared && !completed && !player.isPlaying()) player.start();
                            } catch (Throwable ignored) {
                            }
                        }
                    }
                };
            }
            audioManager.requestAudioFocus(focusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
        } catch (Throwable ignored) {
        }
    }

    private void abandonAudioFocus() {
        if (audioManager == null || focusListener == null) return;
        try {
            audioManager.abandonAudioFocus(focusListener);
        } catch (Throwable ignored) {
        }
    }

    /** 尝试交给电视上已安装的第三方播放器（如果有） */
    private boolean openWithExternalPlayer() {
        try {
            String mime = "video/*";
            String low = url == null ? "" : url.toLowerCase(Locale.US);
            int q = low.indexOf('?');
            if (q >= 0) low = low.substring(0, q);
            if (low.endsWith(".m3u8")) mime = "application/x-mpegURL";
            else if (low.endsWith(".flv")) mime = "video/x-flv";
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(Uri.parse(url), mime);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (i.resolveActivity(getPackageManager()) == null) return false;
            startActivity(i);
            return true;
        } catch (ActivityNotFoundException e) {
            return false;
        } catch (Throwable t) {
            return false;
        }
    }

    private void togglePlay() {
        if (completed) {
            completed = false;
            if (centerText != null) centerText.setVisibility(View.GONE);
            initPlayer();
            return;
        }
        if (player == null) {
            initPlayer();
            return;
        }
        try {
            if (player.isPlaying()) {
                player.pause();
            } else {
                player.start();
            }
            updateProgress();
            showHud();
        } catch (Throwable ignored) {
        }
    }

    private void seekBy(int deltaMs) {
        if (player == null || !prepared) return;
        try {
            int dur = player.getDuration();
            int pos = player.getCurrentPosition() + deltaMs;
            if (pos < 0) pos = 0;
            if (dur > 0 && pos > dur - 500) pos = Math.max(0, dur - 1000);
            player.seekTo(pos);
            showHud();
            updateProgress();
        } catch (Throwable ignored) {
        }
    }

    private void adjustVolume(int dir) {
        try {
            AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
            if (am != null) {
                am.adjustStreamVolume(AudioManager.STREAM_MUSIC,
                        dir > 0 ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER,
                        AudioManager.FLAG_SHOW_UI);
                showHud();
            }
        } catch (Throwable ignored) {
        }
    }

    private void toggleFill() {
        fillMode = !fillMode;
        surfaceView.fill = fillMode;
        surfaceView.requestLayout();
        try {
            Toast.makeText(this, fillMode ? "画面已铺满屏幕" : "画面已适应屏幕", Toast.LENGTH_SHORT).show();
        } catch (Throwable ignored) {
        }
        showHud();
    }

    private static String fmtTime(int ms) {
        if (ms < 0) ms = 0;
        int total = ms / 1000;
        int h = total / 3600;
        int m = (total % 3600) / 60;
        int s = total % 60;
        if (h > 0) return String.format(Locale.US, "%d:%02d:%02d", h, m, s);
        return String.format(Locale.US, "%02d:%02d", m, s);
    }

    private void updateProgress() {
        if (destroyed) return;
        MediaPlayer mp = player;
        if (mp == null) return;
        try {
            if (prepared) {
                int pos = mp.getCurrentPosition();
                int dur = mp.getDuration();
                if (timeText != null && dur > 0) {
                    timeText.setText(fmtTime(pos) + " / " + fmtTime(dur)
                            + (lastBuf > 0 && lastBuf < 100 ? "　缓冲 " + lastBuf + "%" : ""));
                }
                if (progressBar != null && dur > 0) {
                    progressBar.setProgress((int) Math.max(0, Math.min(1000, (long) pos * 1000L / dur)));
                }
                boolean playing = false;
                try { playing = mp.isPlaying(); } catch (Throwable ignored) {}
                if (stateText != null && !completed) {
                    stateText.setText((playing ? "▶ " : "⏸ ") + (TextUtils.isEmpty(title) ? "内置播放器" : title));
                }
            }
        } catch (Throwable ignored) {
        }
    }

    // ------------------------------------------------------------------ 按键

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        int code = event.getKeyCode();
        int action = event.getAction();
        if (action == KeyEvent.ACTION_DOWN) {
            showHud();
            switch (code) {
                case KeyEvent.KEYCODE_DPAD_CENTER:
                case KeyEvent.KEYCODE_ENTER:
                case KeyEvent.KEYCODE_NUMPAD_ENTER:
                case KeyEvent.KEYCODE_SPACE:
                case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                case KeyEvent.KEYCODE_MEDIA_PLAY:
                case KeyEvent.KEYCODE_MEDIA_PAUSE:
                    if (event.getRepeatCount() == 0) togglePlay();
                    return true;
                case KeyEvent.KEYCODE_DPAD_LEFT:
                case KeyEvent.KEYCODE_MEDIA_REWIND:
                    if (event.getRepeatCount() == 0 || event.getRepeatCount() % 3 == 0) seekBy(-SEEK_STEP_MS);
                    return true;
                case KeyEvent.KEYCODE_DPAD_RIGHT:
                case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD:
                    if (event.getRepeatCount() == 0 || event.getRepeatCount() % 3 == 0) seekBy(SEEK_STEP_MS);
                    return true;
                case KeyEvent.KEYCODE_DPAD_UP:
                    adjustVolume(1);
                    return true;
                case KeyEvent.KEYCODE_DPAD_DOWN:
                    adjustVolume(-1);
                    return true;
                case KeyEvent.KEYCODE_MENU:
                    if (event.getRepeatCount() == 0) toggleFill();
                    return true;
                case KeyEvent.KEYCODE_BACK:
                    finish();
                    return true;
                default:
                    break;
            }
        } else if (action == KeyEvent.ACTION_UP) {
            if (code == KeyEvent.KEYCODE_BACK) return true;
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    public void onBackPressed() {
        finish();
    }

    @Override
    protected void onPause() {
        super.onPause();
        ui.removeCallbacks(tick);
        try {
            if (player != null && player.isPlaying()) player.pause();
        } catch (Throwable ignored) {
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        hideSystemBars();
        ui.removeCallbacks(tick);
        if (!destroyed) ui.postDelayed(tick, 500);
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        ui.removeCallbacksAndMessages(null);
        abandonAudioFocus();
        releasePlayer();
        super.onDestroy();
    }
}