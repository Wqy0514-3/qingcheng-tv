package com.qianyu.qingchengtv;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * 电视遥控器友好的输入对话框：
 *  - 系统输入法可用时可按确认键调出（支持电视自带语音输入法）；
 *  - 内置屏幕键盘：方向键移动、确认键输入，不依赖任何输入法；
 *  - 提供「语音」按钮（仅本机离线语音识别）。
 */
public final class InputDialog {
    public static final int MODE_OMNIBOX = 0;
    public static final int MODE_WEB_INPUT = 1;

    public interface OnSubmit {
        void onSubmit(String text, boolean submit);
    }

    public interface OnVoice {
        void onVoice(InputDialog dialog);
    }

    private static final String[][] ROWS = {
            {"1", "2", "3", "4", "5", "6", "7", "8", "9", "0"},
            {"q", "w", "e", "r", "t", "y", "u", "i", "o", "p"},
            {"a", "s", "d", "f", "g", "h", "j", "k", "l", "⌫"},
            {"z", "x", "c", "v", "b", "n", "m", ".", "-", "_"},
            {".com", ".cn", ".tv", ".org", "www.", "/", ":", "?", "@", "空格"}
    };

    private final Activity act;
    private final Dialog dialog;
    private final EditText edit;
    private final TextView listen;
    private final TextView tip;
    private final TextView btnVoice;
    private final TextView btnFill;
    private final int mode;
    private final OnSubmit onSubmit;
    private final OnVoice onVoice;
    private String hintLabel = "";
    /** 对话框关闭时回调（由 Activity 设置：取消语音、恢复焦点） */
    public Runnable onDismiss;

    private InputDialog(Activity act, Dialog dialog, View root, int mode, String engineLabel, OnVoice onVoice, OnSubmit onSubmit) {
        this.act = act;
        this.dialog = dialog;
        this.mode = mode;
        this.onSubmit = onSubmit;
        this.onVoice = onVoice;

        edit = root.findViewById(R.id.inputEdit);
        listen = root.findViewById(R.id.inputListen);
        tip = root.findViewById(R.id.inputTip);
        btnVoice = root.findViewById(R.id.btnInputVoice);
        TextView title = root.findViewById(R.id.inputTitle);
        TextView engine = root.findViewById(R.id.inputEngine);
        TextView btnCancel = root.findViewById(R.id.btnInputCancel);
        TextView btnOk = root.findViewById(R.id.btnInputOk);
        btnFill = root.findViewById(R.id.btnInputFill);
        LinearLayout keyboard = root.findViewById(R.id.keyboardContainer);

        if (mode == MODE_WEB_INPUT) {
            title.setText("输入内容");
            btnOk.setText("填入并提交");
            btnFill.setVisibility(View.VISIBLE);
            engine.setText("网页输入框 · 支持手机输入中文");
            tip.setText("按 ↓ 用屏幕键盘；按确认键调出系统输入法；也可以直接用手机遥控打字\n「仅填入」不提交，方便填写登录/注册等有多个输入框的表单");
        } else {
            title.setText("输入网址或搜索内容");
            btnOk.setText("前往");
            btnFill.setVisibility(View.GONE);
            engine.setText("当前搜索源：" + engineLabel);
            tip.setText("按 ↓ 进入屏幕键盘输入；网址将直接打开，其余内容用当前搜索源搜索\n也可以用手机遥控打字（支持中文）");
        }

        buildKeyboard(keyboard);

        edit.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_DONE
                    || actionId == EditorInfo.IME_ACTION_SEND || actionId == EditorInfo.IME_ACTION_SEARCH) {
                doSubmit();
                return true;
            }
            return false;
        });
        edit.setOnKeyListener((v, keyCode, event) -> {
            if (event.getAction() != KeyEvent.ACTION_DOWN) return false;
            if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                focusFirstKey();
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER
                    || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER) {
                showIme();
                return true;
            }
            return false;
        });

        btnVoice.setOnClickListener(v -> {
            if (onVoice != null) onVoice.onVoice(this);
        });
        btnCancel.setOnClickListener(v -> dismiss());
        btnOk.setOnClickListener(v -> doSubmit());
        btnFill.setOnClickListener(v -> submitWith(false));
    }

    public static InputDialog show(Activity act, int mode, String initial, String hint, String engineLabel,
                                   OnVoice onVoice, OnSubmit onSubmit) {
        View root = LayoutInflater.from(act).inflate(R.layout.dialog_input, null);
        ScrollView scroller = new ScrollView(act);
        scroller.setFillViewport(false);
        scroller.setVerticalScrollBarEnabled(false);
        scroller.addView(root, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        Dialog d = Dialogs.base(act, scroller, 680);
        if (d.getWindow() != null) {
            d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
                    | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        final InputDialog obj = new InputDialog(act, d, root, mode, engineLabel, onVoice, onSubmit);
        obj.hintLabel = hint == null ? "" : hint;
        obj.edit.setHint(hint == null || hint.isEmpty()
                ? (mode == MODE_WEB_INPUT ? "输入要填入的内容" : "输入网址或搜索关键词")
                : hint);
        if (initial != null && !initial.isEmpty()) {
            obj.edit.setText(initial);
            obj.edit.setSelection(obj.edit.getText().length());
        }
        d.setOnShowListener(di -> obj.edit.post(obj.edit::requestFocus));
        d.setOnDismissListener(di -> {
            if (obj.onDismiss != null) obj.onDismiss.run();
        });
        Dialogs.showClamped(act, d, 680);
        return obj;
    }

    private void buildKeyboard(LinearLayout container) {
        final int keyH = Dialogs.dp(act, 32);
        final int gap = Dialogs.dp(act, 2);
        final int cols = 10;
        final int[][] ids = new int[ROWS.length][cols];
        final List<LinearLayout> rowViews = new ArrayList<>();

        for (int r = 0; r < ROWS.length; r++) {
            LinearLayout row = new LinearLayout(act);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rlp.topMargin = r == 0 ? 0 : gap;
            row.setLayoutParams(rlp);
            for (int c = 0; c < ROWS[r].length; c++) {
                final String label = ROWS[r][c];
                TextView key = new TextView(act);
                key.setText(label);
                key.setTextSize(label.length() > 1 ? 12 : 15);
                key.setGravity(Gravity.CENTER);
                key.setTextColor(act.getColorStateList(R.color.key_text));
                key.setBackgroundResource(R.drawable.bg_key);
                key.setFocusable(true);
                key.setFocusableInTouchMode(true);
                key.setClickable(true);
                key.setSingleLine(true);
                key.setIncludeFontPadding(false);
                LinearLayout.LayoutParams klp = new LinearLayout.LayoutParams(0, keyH, 1f);
                klp.setMargins(gap, 0, gap, 0);
                key.setLayoutParams(klp);
                key.setId(View.generateViewId());
                ids[r][c] = key.getId();
                key.setOnClickListener(v -> onKey(label));
                row.addView(key);
            }
            container.addView(row);
            rowViews.add(row);
        }

        // 用 id 显式指定方向键移动路径，保证任何 TV 设备上都能确定地移动
        for (int r = 0; r < ROWS.length; r++) {
            LinearLayout row = rowViews.get(r);
            for (int c = 0; c < ROWS[r].length; c++) {
                View key = row.getChildAt(c);
                key.setNextFocusUpId(r > 0 ? ids[r - 1][c] : R.id.inputEdit);
                key.setNextFocusDownId(r < ROWS.length - 1 ? ids[r + 1][c] : R.id.btnInputOk);
                if (c > 0) key.setNextFocusLeftId(ids[r][c - 1]);
                if (c < ROWS[r].length - 1) key.setNextFocusRightId(ids[r][c + 1]);
            }
        }
        edit.setNextFocusDownId(ids[0][0]);
    }

    private void focusFirstKey() {
        View kb = dialog.findViewById(R.id.keyboardContainer);
        if (kb instanceof LinearLayout && ((LinearLayout) kb).getChildCount() > 0) {
            View firstRow = ((LinearLayout) kb).getChildAt(0);
            if (firstRow instanceof LinearLayout && ((LinearLayout) firstRow).getChildCount() > 0) {
                ((LinearLayout) firstRow).getChildAt(0).requestFocus();
            }
        }
    }

    private void onKey(String label) {
        if ("⌫".equals(label)) {
            backspace();
        } else if ("空格".equals(label)) {
            append(" ");
        } else {
            append(label);
        }
    }

    private void append(String s) {
        int len = edit.getText().length();
        int start = Math.max(0, Math.min(edit.getSelectionStart(), len));
        int end = Math.max(0, Math.min(edit.getSelectionEnd(), len));
        if (start > end) {
            int t = start;
            start = end;
            end = t;
        }
        edit.getText().replace(start, end, s);
        edit.setSelection(start + s.length());
    }

    private void backspace() {
        int len = edit.getText().length();
        if (len == 0) return;
        int start = Math.max(0, Math.min(edit.getSelectionStart(), len));
        int end = Math.max(0, Math.min(edit.getSelectionEnd(), len));
        if (start != end) {
            edit.getText().replace(Math.min(start, end), Math.max(start, end), "");
        } else if (start > 0) {
            edit.getText().delete(start - 1, start);
        }
    }

    private void showIme() {
        edit.requestFocus();
        try {
            InputMethodManager imm = (InputMethodManager) act.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(edit, InputMethodManager.SHOW_IMPLICIT);
        } catch (Throwable ignored) {
        }
    }

    private void hideIme() {
        try {
            InputMethodManager imm = (InputMethodManager) act.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(edit.getWindowToken(), 0);
        } catch (Throwable ignored) {
        }
    }

    /** 语音识别状态提示（正在聆听 / 正在识别 / 错误原因） */
    public void setVoiceNotice(String message) {
        listen.setVisibility(View.VISIBLE);
        listen.setText(message);
        tip.setVisibility(View.GONE);
    }

    public void clearVoiceNotice() {
        listen.setVisibility(View.GONE);
        tip.setVisibility(View.VISIBLE);
    }

    public void setText(String text) {
        edit.setText(text == null ? "" : text);
        edit.setSelection(edit.getText().length());
    }

    public String getText() {
        return edit.getText().toString();
    }

    /** 语音识别出结果：填入并直接提交 */
    public void submitVoiceText(String text) {
        setText(text);
        doSubmit();
    }

    public void doSubmit() {
        submitWith(mode == MODE_WEB_INPUT);
    }

    /** submit=true：填入并提交（网页输入框）/ 打开（地址栏）；false：只填入不提交 */
    private void submitWith(boolean submit) {
        String t = edit.getText().toString();
        if (t.trim().isEmpty()) {
            edit.requestFocus();
            return;
        }
        hideIme();
        dialog.dismiss();
        if (onSubmit != null) onSubmit.onSubmit(t, submit);
    }

    /** 由手机遥控 / 外部程序直接填入并提交（无需先显示软键盘） */
    public void submitExternal(String text, boolean submit) {
        if (!dialog.isShowing()) return;
        setText(text == null ? "" : text);
        if (getText().trim().isEmpty()) {
            dismiss();
            return;
        }
        submitWith(mode == MODE_WEB_INPUT && submit);
    }

    public boolean isWebInput() {
        return mode == MODE_WEB_INPUT;
    }

    /** 当前输入框的提示文字（placeholder），供手机端显示“正在填写哪个输入框” */
    public String hintLabel() {
        return hintLabel == null ? "" : hintLabel;
    }

    public void dismiss() {
        hideIme();
        dialog.dismiss();
    }

    public boolean isShowing() {
        return dialog.isShowing();
    }
}