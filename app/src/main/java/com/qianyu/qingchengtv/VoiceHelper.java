package com.qianyu.qingchengtv;

import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;

import java.util.ArrayList;

/**
 * 语音输入（仅本机离线识别）。
 *
 * 合规设计：为保证「录音不出本机」，只使用 Android 12+ 系统提供的
 * SpeechRecognizer.createOnDeviceSpeechRecognizer（设备端离线引擎），
 * 绝不回退到会把音频发送到云端的联网识别服务。
 * 如果电视没有内置离线语音引擎，会明确提示并建议使用手机扫码遥控 + 手机输入法语音。
 */
public final class VoiceHelper {
    public interface Listener {
        void onVoiceState(String message, boolean listening);

        void onVoiceResult(String text);

        void onVoiceError(String message);
    }

    private final Activity activity;
    private final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
    private SpeechRecognizer recognizer;
    private Listener listener;
    private boolean listening = false;
    private boolean ready = false;

    /** 看门狗：有些设备的离线语音服务会“绑定失败但不回调”，超时后主动结束并提示，避免界面一直停在“正在启动” */
    private final Runnable startTimeout = new Runnable() {
        @Override
        public void run() {
            if (!listening || ready) return;
            listening = false;
            destroyRecognizer();
            if (listener != null) listener.onVoiceError(noResponseMessage());
        }
    };

    private static String noResponseMessage() {
        return "离线语音识别没有响应。\n\n"
                + "青橙TV 的语音输入只支持系统自带的离线语音识别（需要 Android 12 及以上且电视装有离线语音包）。\n\n"
                + "替代方案：\n"
                + "1. 用手机扫描「手机扫码遥控」二维码，在手机上用输入法的语音键输入并发送；\n"
                + "2. 确认电视系统是 Android 12 及以上，并在系统设置里下载了离线语音识别包。";
    }

    public VoiceHelper(Activity activity) {
        this.activity = activity;
    }

    /** 是否具备本机离线语音识别能力（Android 12+ 且系统内置离线引擎） */
    public boolean isOnDeviceAvailable() {
        if (Build.VERSION.SDK_INT < 31) return false;
        try {
            return SpeechRecognizer.isOnDeviceRecognitionAvailable(activity);
        } catch (Throwable t) {
            return false;
        }
    }

    public boolean isListening() {
        return listening;
    }

    public static String unavailableMessage() {
        return "当前电视没有可用的离线语音识别引擎。\n\n"
                + "青橙TV 的语音输入只支持 Android 12 及以上系统自带的离线语音识别（需要电视内置离线语音包）。\n\n"
                + "替代方案：\n"
                + "1. 用手机扫描「手机扫码遥控」二维码，在手机上用输入法的语音键输入并发送；\n"
                + "2. 如果电视装有带语音功能的输入法，可在输入框里直接按遥控器语音键说话。";
    }

    public void start(final Listener l) {
        this.listener = l;
        if (!isOnDeviceAvailable()) {
            l.onVoiceError(unavailableMessage());
            return;
        }
        try {
            destroyRecognizer();
            ready = false;
            recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(activity);
            recognizer.setRecognitionListener(new RecognitionListener() {
                @Override
                public void onReadyForSpeech(Bundle params) {
                    ready = true;
                    main.removeCallbacks(startTimeout);
                    notifyState("请说出要搜索的内容…", true);
                }

                @Override
                public void onBeginningOfSpeech() {
                    notifyState("正在聆听…", true);
                }

                @Override
                public void onRmsChanged(float rmsdB) {
                }

                @Override
                public void onBufferReceived(byte[] buffer) {
                }

                @Override
                public void onEndOfSpeech() {
                    notifyState("正在识别…", true);
                }

                @Override
                public void onError(int error) {
                    listening = false;
                    main.removeCallbacks(startTimeout);
                    destroyRecognizer();
                    if (listener != null) listener.onVoiceError(describeError(error));
                }

                @Override
                public void onResults(Bundle results) {
                    listening = false;
                    main.removeCallbacks(startTimeout);
                    destroyRecognizer();
                    ArrayList<String> list = results == null ? null : results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    String text = (list != null && !list.isEmpty() && list.get(0) != null) ? list.get(0).trim() : "";
                    if (text.isEmpty()) {
                        if (listener != null) listener.onVoiceError("没有听清，请再试一次。");
                    } else if (listener != null) {
                        listener.onVoiceResult(text);
                    }
                }

                @Override
                public void onPartialResults(Bundle partialResults) {
                }

                @Override
                public void onEvent(int eventType, Bundle params) {
                }
            });
            Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "zh-CN");
            intent.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true);
            intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
            recognizer.startListening(intent);
            listening = true;
            notifyState("正在启动本地语音识别…", true);
            main.removeCallbacks(startTimeout);
            main.postDelayed(startTimeout, 4500);
        } catch (Throwable t) {
            listening = false;
            main.removeCallbacks(startTimeout);
            destroyRecognizer();
            l.onVoiceError("本地语音识别启动失败：" + t.getClass().getSimpleName());
        }
    }

    public void cancel() {
        listening = false;
        main.removeCallbacks(startTimeout);
        try {
            if (recognizer != null) recognizer.cancel();
        } catch (Throwable ignored) {
        }
        destroyRecognizer();
    }

    public void destroy() {
        listening = false;
        main.removeCallbacks(startTimeout);
        destroyRecognizer();
        listener = null;
    }

    private void destroyRecognizer() {
        try {
            if (recognizer != null) recognizer.destroy();
        } catch (Throwable ignored) {
        }
        recognizer = null;
    }

    private void notifyState(String msg, boolean isListening) {
        if (listener != null) listener.onVoiceState(msg, isListening);
    }

    private static String describeError(int error) {
        switch (error) {
            case SpeechRecognizer.ERROR_NO_MATCH:
                return "没有听清，请再试一次。";
            case SpeechRecognizer.ERROR_SPEECH_TIMEOUT:
                return "没有检测到说话声，请再试一次。";
            case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS:
                return "没有获得麦克风权限，无法使用语音输入。";
            case SpeechRecognizer.ERROR_RECOGNIZER_BUSY:
                return "语音识别正忙，请稍后再试。";
            case SpeechRecognizer.ERROR_AUDIO:
                return "录音出错，请检查麦克风后重试。";
            case SpeechRecognizer.ERROR_NETWORK:
            case SpeechRecognizer.ERROR_NETWORK_TIMEOUT:
            case SpeechRecognizer.ERROR_SERVER:
                return "离线语音引擎暂不可用，请稍后再试。";
            case SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED:
            case SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE:
                return "离线语音引擎暂不支持中文识别。可改用手机扫码遥控，在手机上用输入法语音输入。";
            case SpeechRecognizer.ERROR_TOO_MANY_REQUESTS:
            case SpeechRecognizer.ERROR_SERVER_DISCONNECTED:
                return "离线语音引擎暂时不可用，请稍后再试。可改用手机扫码遥控，在手机上用输入法语音输入。";
            default:
                return "语音识别未成功（错误码 " + error + "），请再试一次。";
        }
    }
}