package com.example.autotapper;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.HardwareBuffer;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Display;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

public class AutoService extends AccessibilityService {

    private static final String TAG = "AutoService";
    private static final String KEY_PANEL_X = "panel_x";
    private static final String KEY_PANEL_Y = "panel_y";

    public static class Shot {
        public final int[] px;
        public final int w;
        public final int h;

        public Shot(int[] px, int w, int h) {
            this.px = px;
            this.w = w;
            this.h = h;
        }
    }

    private WindowManager windowManager;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Random random = new Random();

    private LinearLayout panelView;
    private LinearLayout expandedRow;
    private TextView miniBubble;
    private WindowManager.LayoutParams panelParams;
    private Button toggleBtn;
    private Button pickBtn;
    private Button calibBtn;
    private Button tacticBtn;
    private TextView statusText;
    private boolean panelCollapsed = false;

    private volatile int panelX = 0;
    private volatile int panelY = 0;
    private volatile int panelW = 0;
    private volatile int panelH = 0;

    private View pickerView;
    private View calibMenuView;
    private View tacticalOverlayView;
    private Bitmap tacticalBgBitmap;
    private String lastTestResult = null;

    private volatile boolean running = false;
    private Thread runnerThread;
    private long lastShotTimeMs = 0;

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        showFloatingPanel();
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        // No-op
    }

    @Override
    public void onInterrupt() {
        stopScript();
    }

    @Override
    public boolean onUnbind(Intent intent) {
        stopScript();
        removeOverlays();
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        stopScript();
        removeOverlays();
        super.onDestroy();
    }

    public int[] getScreenSize() {
        DisplayManager dm = (DisplayManager) getSystemService(Context.DISPLAY_SERVICE);
        Point pt = new Point();
        if (dm != null) {
            Display d = dm.getDisplay(Display.DEFAULT_DISPLAY);
            if (d != null) {
                d.getRealSize(pt);
                if (pt.x > 0 && pt.y > 0) {
                    return new int[]{pt.x, pt.y};
                }
            }
        }
        return new int[]{
                getResources().getDisplayMetrics().widthPixels,
                getResources().getDisplayMetrics().heightPixels
        };
    }

    private void showFloatingPanel() {
        if (windowManager == null || panelView != null) {
            return;
        }

        panelView = new LinearLayout(this);
        panelView.setOrientation(LinearLayout.HORIZONTAL);
        panelView.setGravity(Gravity.CENTER_VERTICAL);

        // ---- 展开态工具栏 ----
        expandedRow = new LinearLayout(this);
        expandedRow.setOrientation(LinearLayout.HORIZONTAL);
        expandedRow.setGravity(Gravity.CENTER_VERTICAL);
        int padH = dp(5);
        int padV = dp(4);
        expandedRow.setPadding(padH, padV, padH, padV);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xCC222222);
        bg.setCornerRadius(dp(10));
        expandedRow.setBackground(bg);

        // 拖动手柄
        TextView handle = new TextView(this);
        handle.setText("≡");
        handle.setTextColor(Color.LTGRAY);
        handle.setTextSize(17);
        handle.setGravity(Gravity.CENTER);
        handle.setPadding(dp(5), dp(2), dp(6), dp(2));
        handle.setOnTouchListener(new View.OnTouchListener() {
            private int startX;
            private int startY;
            private float touchStartX;
            private float touchStartY;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (panelParams == null || windowManager == null) {
                    return false;
                }
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        startX = panelParams.x;
                        startY = panelParams.y;
                        touchStartX = event.getRawX();
                        touchStartY = event.getRawY();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        panelParams.x = Math.max(0, startX + Math.round(event.getRawX() - touchStartX));
                        panelParams.y = Math.max(0, startY + Math.round(event.getRawY() - touchStartY));
                        panelX = panelParams.x;
                        panelY = panelParams.y;
                        try {
                            windowManager.updateViewLayout(panelView, panelParams);
                        } catch (Exception e) {
                            Log.w(TAG, "updateViewLayout failed", e);
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        savePanelPos();
                        return true;
                    default:
                        return false;
                }
            }
        });
        expandedRow.addView(handle);

        // 收起按钮
        Button collapseBtn = createPanelButton("收", 0xFF475569);
        collapseBtn.setMinWidth(dp(34));
        collapseBtn.setMinimumWidth(dp(34));
        collapseBtn.setPadding(dp(6), dp(2), dp(6), dp(2));
        collapseBtn.setOnClickListener(v -> setPanelCollapsed(true));
        expandedRow.addView(collapseBtn);

        LinearLayout.LayoutParams btnGap = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        btnGap.leftMargin = dp(4);

        // 开始 / 停止
        toggleBtn = createPanelButton("▶ 开始", 0xFF2E7D32);
        toggleBtn.setOnClickListener(v -> {
            if (running) {
                stopScript();
            } else {
                startAction();
            }
        });
        expandedRow.addView(toggleBtn, btnGap);

        // 取点
        pickBtn = createPanelButton("取点", 0xFF1565C0);
        LinearLayout.LayoutParams pickGap = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        pickGap.leftMargin = dp(4);
        pickBtn.setOnClickListener(v -> {
            if (!running) {
                showClipboardPicker();
            }
        });
        expandedRow.addView(pickBtn, pickGap);

        // 校准
        calibBtn = createPanelButton("校准", 0xFFEF6C00);
        LinearLayout.LayoutParams calibGap = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        calibGap.leftMargin = dp(4);
        calibBtn.setOnClickListener(v -> {
            if (!running) {
                showCalibMenu();
            }
        });
        expandedRow.addView(calibBtn, calibGap);

        // 战术板
        tacticBtn = createPanelButton("战术", 0xFF7C3AED);
        LinearLayout.LayoutParams tacticGap = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        tacticGap.leftMargin = dp(4);
        tacticBtn.setOnClickListener(v -> {
            if (!running) {
                openTacticalBoard();
            }
        });
        expandedRow.addView(tacticBtn, tacticGap);

        // 状态文字
        statusText = new TextView(this);
        statusText.setText("就绪");
        statusText.setTextColor(Color.WHITE);
        statusText.setTextSize(11);
        statusText.setMaxWidth(dp(150));
        statusText.setSingleLine(true);
        statusText.setPadding(dp(6), 0, dp(4), 0);
        expandedRow.addView(statusText);

        panelView.addView(expandedRow);

        // ---- 收起态迷你胶囊（支持拖动贴边 + 轻点展开） ----
        miniBubble = new TextView(this);
        miniBubble.setText("☰");
        miniBubble.setTextColor(Color.WHITE);
        miniBubble.setTextSize(15);
        miniBubble.setTypeface(Typeface.DEFAULT_BOLD);
        miniBubble.setGravity(Gravity.CENTER);
        miniBubble.setMinWidth(dp(38));
        miniBubble.setMinHeight(dp(34));
        miniBubble.setPadding(dp(10), dp(4), dp(10), dp(4));
        updateMiniBubbleAppearance(false);
        miniBubble.setVisibility(View.GONE);
        miniBubble.setOnTouchListener(new View.OnTouchListener() {
            private int startX;
            private int startY;
            private float touchStartX;
            private float touchStartY;
            private boolean dragged;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (panelParams == null || windowManager == null) {
                    return false;
                }
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        startX = panelParams.x;
                        startY = panelParams.y;
                        touchStartX = event.getRawX();
                        touchStartY = event.getRawY();
                        dragged = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx = event.getRawX() - touchStartX;
                        float dy = event.getRawY() - touchStartY;
                        if (Math.hypot(dx, dy) >= dp(6)) {
                            dragged = true;
                        }
                        if (dragged) {
                            panelParams.x = Math.max(0, startX + Math.round(dx));
                            panelParams.y = Math.max(0, startY + Math.round(dy));
                            panelX = panelParams.x;
                            panelY = panelParams.y;
                            try {
                                windowManager.updateViewLayout(panelView, panelParams);
                            } catch (Exception e) {
                                Log.w(TAG, "updateViewLayout failed", e);
                            }
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (dragged) {
                            savePanelPos();
                        } else {
                            setPanelCollapsed(false);
                        }
                        return true;
                    default:
                        return false;
                }
            }
        });
        panelView.addView(miniBubble);

        panelView.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or2, ob) -> {
            panelW = r - l;
            panelH = b - t;
        });

        int[] scr = getScreenSize();
        SharedPreferences prefs = getSharedPreferences(MainActivity.PREFS_NAME, MODE_PRIVATE);
        int defX = Math.round(scr[0] * 0.35f);
        int savedX = prefs.getInt(KEY_PANEL_X, defX);
        int savedY = prefs.getInt(KEY_PANEL_Y, 0);
        if (savedX < 0 || savedX > Math.max(0, scr[0] - dp(80))) {
            savedX = defX;
        }
        if (savedY < 0 || savedY > Math.max(0, scr[1] - dp(40))) {
            savedY = 0;
        }

        panelParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        panelParams.gravity = Gravity.TOP | Gravity.START;
        panelParams.x = savedX;
        panelParams.y = savedY;
        panelX = savedX;
        panelY = savedY;

        try {
            windowManager.addView(panelView, panelParams);
        } catch (Exception e) {
            Log.e(TAG, "Failed to add floating panel", e);
            panelView = null;
        }
    }

    private void savePanelPos() {
        if (panelParams == null) return;
        getSharedPreferences(MainActivity.PREFS_NAME, MODE_PRIVATE)
                .edit()
                .putInt(KEY_PANEL_X, panelParams.x)
                .putInt(KEY_PANEL_Y, panelParams.y)
                .apply();
    }

    private void setPanelCollapsed(boolean collapsed) {
        panelCollapsed = collapsed;
        if (expandedRow != null) {
            expandedRow.setVisibility(collapsed ? View.GONE : View.VISIBLE);
        }
        if (miniBubble != null) {
            miniBubble.setVisibility(collapsed ? View.VISIBLE : View.GONE);
            updateMiniBubbleAppearance(running);
        }
        if (!collapsed && panelParams != null && windowManager != null && panelView != null) {
            int[] scr = getScreenSize();
            int maxLeft = Math.max(0, scr[0] - dp(320));
            if (panelParams.x > maxLeft) {
                panelParams.x = maxLeft;
                panelX = panelParams.x;
                try {
                    windowManager.updateViewLayout(panelView, panelParams);
                } catch (Exception e) {
                    Log.w(TAG, "updateViewLayout on expand failed", e);
                }
            }
        }
    }

    private void updateMiniBubbleAppearance(boolean isRunning) {
        if (miniBubble == null) return;
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(17));
        if (isRunning) {
            miniBubble.setText("●");
            miniBubble.setTextColor(0xFF4ADE80);
            bg.setColor(0xD80F172A);
            bg.setStroke(dp(2), 0xFF22C55E);
        } else {
            miniBubble.setText("☰");
            miniBubble.setTextColor(Color.WHITE);
            bg.setColor(0xCC1E293B);
            bg.setStroke(dp(1), 0xFF38BDF8);
        }
        miniBubble.setBackground(bg);
    }

    private Button createPanelButton(String text, int color) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setTextColor(Color.WHITE);
        btn.setTextSize(12);
        btn.setAllCaps(false);
        btn.setMinWidth(dp(50));
        btn.setMinimumWidth(dp(50));
        btn.setMinHeight(dp(30));
        btn.setMinimumHeight(dp(30));
        btn.setPadding(dp(8), dp(2), dp(8), dp(2));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(6));
        btn.setBackground(bg);
        return btn;
    }

    private void setButtonColor(Button btn, int color) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(6));
        btn.setBackground(bg);
    }

    private void startAction() {
        SharedPreferences prefs = getSharedPreferences(MainActivity.PREFS_NAME, MODE_PRIVATE);
        String mode = prefs.getString(MainActivity.KEY_MODE, MainActivity.MODE_SCRIPT);
        if (MainActivity.MODE_COC.equals(mode)) {
            startCocBot(prefs);
        } else {
            startGenericScript(prefs);
        }
    }

    private void startCocBot(SharedPreferences prefs) {
        boolean walls = prefs.getBoolean(MainActivity.KEY_COC_WALLS, true);
        List<Calib.Item> missing = Calib.missingRequired(this, walls);
        if (!missing.isEmpty()) {
            StringBuilder sb = new StringBuilder("请先校准必填项：");
            for (int i = 0; i < missing.size(); i++) {
                if (i > 0) sb.append("、");
                sb.append(missing.get(i).label);
            }
            Toast.makeText(this, sb.toString(), Toast.LENGTH_LONG).show();
            return;
        }

        int[] savedScr = Calib.getSavedScreenSize(this);
        int[] curScr = getScreenSize();
        if (savedScr[0] > 0 && savedScr[1] > 0 && (savedScr[0] != curScr[0] || savedScr[1] != curScr[1])) {
            Toast.makeText(this, "分辨率/方向变化，请重新校准", Toast.LENGTH_LONG).show();
            return;
        }

        CocBot.Config cfg = new CocBot.Config(
                prefs.getInt(MainActivity.KEY_COC_BATTLES, 4),
                walls,
                prefs.getInt(MainActivity.KEY_COC_MAX_WALLS, 30),
                prefs.getInt(MainActivity.KEY_COC_TROOP_SLOTS, 5),
                prefs.getInt(MainActivity.KEY_COC_TROOP_TIME_V2, 25),
                prefs.getInt(MainActivity.KEY_COC_HERO_SLOTS, 4),
                prefs.getInt(MainActivity.KEY_COC_HERO_SKILL_DELAY, 3),
                prefs.getInt(MainActivity.KEY_COC_BATTLE_WAIT, 240),
                prefs.getBoolean(MainActivity.KEY_COC_LOOT_FILTER, true),
                prefs.getInt(MainActivity.KEY_COC_LOOT_MIN_WAN, 100) * 10000,
                prefs.getInt(MainActivity.KEY_COC_MAX_SKIPS, 50),
                prefs.getBoolean(MainActivity.KEY_COC_USE_PLAYBOOK, false),
                prefs.getBoolean(MainActivity.KEY_COC_PLAYBOOK_SWEEP, true)
        );

        removePicker();
        removeCalibMenu();
        removeTacticalBoard();
        running = true;
        updatePanelState(true, "启动中...");

        CocBot bot = new CocBot(this, cfg);
        runnerThread = new Thread(() -> {
            try {
                bot.run();
            } finally {
                running = false;
                String msg = bot.getStopMessage();
                final String endStatus = (msg != null) ? msg : "已停止";
                mainHandler.post(() -> updatePanelState(false, endStatus));
            }
        }, "AutoTapper-CoC");
        runnerThread.start();
    }

    private void startGenericScript(SharedPreferences prefs) {
        String script = prefs.getString(MainActivity.KEY_SCRIPT, MainActivity.DEFAULT_SCRIPT);
        int loops = prefs.getInt(MainActivity.KEY_LOOPS, 0);
        boolean jitter = prefs.getBoolean(MainActivity.KEY_JITTER, true);

        final List<ScriptParser.Step> steps;
        try {
            steps = ScriptParser.parse(script);
        } catch (ScriptParser.ParseException e) {
            Toast.makeText(this, "脚本错误：" + e.getMessage(), Toast.LENGTH_LONG).show();
            return;
        }

        if (steps.isEmpty()) {
            Toast.makeText(this, "脚本为空，请先在主界面编写并保存脚本", Toast.LENGTH_LONG).show();
            return;
        }

        removePicker();
        removeCalibMenu();
        running = true;
        updatePanelState(true, "启动中...");

        runnerThread = new Thread(() -> {
            boolean completedNormally = false;
            try {
                int round = 1;
                while (running && (loops == 0 || round <= loops)) {
                    for (int i = 0; i < steps.size() && running; i++) {
                        ScriptParser.Step step = steps.get(i);
                        final String progress = "第" + round + "轮 步骤" + (i + 1) + "/" + steps.size();
                        setStatus(progress);
                        executeScriptStep(step, jitter);
                    }
                    round++;
                }
                completedNormally = running;
            } finally {
                running = false;
                final String endLabel = completedNormally ? "已完成" : "已停止";
                mainHandler.post(() -> updatePanelState(false, endLabel));
            }
        }, "AutoTapper-Runner");
        runnerThread.start();
    }

    private void stopScript() {
        running = false;
        Thread t = runnerThread;
        if (t != null) {
            t.interrupt();
        }
    }

    public boolean isRunning() {
        return running;
    }

    public void setStatus(String text) {
        mainHandler.post(() -> {
            if (statusText != null) {
                statusText.setText(text);
            }
        });
    }

    public void back() {
        performGlobalAction(GLOBAL_ACTION_BACK);
    }

    public void sleepMs(long ms) {
        sleepInterruptibly(ms);
    }

    private void updatePanelState(boolean isRunning, String status) {
        if (toggleBtn != null) {
            toggleBtn.setText(isRunning ? "■ 停止" : "▶ 开始");
            setButtonColor(toggleBtn, isRunning ? 0xFFC62828 : 0xFF2E7D32);
        }
        if (pickBtn != null) {
            pickBtn.setEnabled(!isRunning);
            pickBtn.setAlpha(isRunning ? 0.45f : 1.0f);
        }
        if (calibBtn != null) {
            calibBtn.setEnabled(!isRunning);
            calibBtn.setAlpha(isRunning ? 0.45f : 1.0f);
        }
        if (tacticBtn != null) {
            tacticBtn.setEnabled(!isRunning);
            tacticBtn.setAlpha(isRunning ? 0.45f : 1.0f);
        }
        if (statusText != null) {
            statusText.setText(status);
        }
        updateMiniBubbleAppearance(isRunning);
        if (panelView != null && panelParams != null && windowManager != null) {
            if (isRunning) {
                panelParams.flags |= WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON;
            } else {
                panelParams.flags &= ~WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON;
            }
            try {
                windowManager.updateViewLayout(panelView, panelParams);
            } catch (Exception e) {
                Log.w(TAG, "Failed to update keep-screen-on flag", e);
            }
        }
    }

    // ---- Screenshot helpers ----

    public void captureAsync(Consumer<Bitmap> callback) {
        try {
            takeScreenshot(Display.DEFAULT_DISPLAY, getMainExecutor(), new TakeScreenshotCallback() {
                @Override
                public void onSuccess(ScreenshotResult result) {
                    HardwareBuffer hb = result.getHardwareBuffer();
                    Bitmap copy = null;
                    try {
                        Bitmap hw = Bitmap.wrapHardwareBuffer(hb, result.getColorSpace());
                        if (hw != null) {
                            copy = hw.copy(Bitmap.Config.ARGB_8888, false);
                            hw.recycle();
                        }
                    } catch (Exception e) {
                        Log.e(TAG, "Failed to convert screenshot bitmap", e);
                    } finally {
                        hb.close();
                    }
                    callback.accept(copy);
                }

                @Override
                public void onFailure(int errorCode) {
                    Log.w(TAG, "takeScreenshot failed with errorCode=" + errorCode);
                    callback.accept(null);
                }
            });
        } catch (Exception e) {
            Log.e(TAG, "takeScreenshot threw exception", e);
            callback.accept(null);
        }
    }

    public Shot captureSync() {
        return captureSyncInternal(true);
    }

    private Shot captureSyncInternal(boolean abortWhenStopped) {
        for (int attempt = 0; attempt < 3; attempt++) {
            if (abortWhenStopped && !running) {
                return null;
            }
            long now = System.currentTimeMillis();
            long waitGap = 400L - (now - lastShotTimeMs);
            if (waitGap > 0) {
                if (!sleepRaw(waitGap, abortWhenStopped)) {
                    return null;
                }
            }

            CountDownLatch latch = new CountDownLatch(1);
            AtomicReference<Bitmap> ref = new AtomicReference<>();
            lastShotTimeMs = System.currentTimeMillis();

            captureAsync(bmp -> {
                ref.set(bmp);
                latch.countDown();
            });

            try {
                latch.await(3000, TimeUnit.MILLISECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return null;
            }

            Bitmap bmp = ref.get();
            if (bmp != null) {
                int bw = bmp.getWidth();
                int bh = bmp.getHeight();
                int[] scr = getScreenSize();
                boolean bmpLand = bw > bh;
                boolean scrLand = scr[0] > scr[1];
                if (bmpLand != scrLand) {
                    bmp.recycle();
                    setStatus("截图方向异常");
                    return null;
                }
                int[] px = new int[bw * bh];
                bmp.getPixels(px, 0, bw, 0, 0, bw, bh);
                bmp.recycle();
                return new Shot(px, bw, bh);
            }

            if (attempt < 2) {
                if (!sleepRaw(450L, abortWhenStopped)) {
                    return null;
                }
            }
        }
        return null;
    }

    private boolean sleepRaw(long ms, boolean abortWhenStopped) {
        long deadline = System.currentTimeMillis() + ms;
        while (!abortWhenStopped || running) {
            long rem = deadline - System.currentTimeMillis();
            if (rem <= 0) {
                return true;
            }
            try {
                Thread.sleep(Math.min(100L, rem));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
        return false;
    }

    // ---- Gestures for CoC bot ----

    private void checkPanelOverlap(int x, int y) {
        if (panelW > 0 && panelH > 0
                && x >= panelX && x <= panelX + panelW
                && y >= panelY && y <= panelY + panelH) {
            setStatus("悬浮窗挡住了点击点，请拖开");
        }
    }

    public void tap(int x, int y) {
        int[] scr = getScreenSize();
        int tx = Math.max(0, Math.min(scr[0] - 1, x + random.nextInt(13) - 6));
        int ty = Math.max(0, Math.min(scr[1] - 1, y + random.nextInt(13) - 6));
        checkPanelOverlap(tx, ty);
        Path path = new Path();
        path.moveTo(tx, ty);
        GestureDescription.StrokeDescription stroke =
                new GestureDescription.StrokeDescription(path, 0, 60);
        dispatchAndWait(new GestureDescription.Builder().addStroke(stroke).build(), 60 + 3000);
    }

    public void press(int x, int y, long ms) {
        int[] scr = getScreenSize();
        int tx = Math.max(0, Math.min(scr[0] - 1, x));
        int ty = Math.max(0, Math.min(scr[1] - 1, y));
        checkPanelOverlap(tx, ty);
        long dur = Math.max(1, ms);
        Path path = new Path();
        path.moveTo(tx, ty);
        GestureDescription.StrokeDescription stroke =
                new GestureDescription.StrokeDescription(path, 0, dur);
        dispatchAndWait(new GestureDescription.Builder().addStroke(stroke).build(), dur + 3000);
    }

    public void multiPress(int[][] points, long ms) {
        if (points == null || points.length == 0) {
            return;
        }
        int[] scr = getScreenSize();
        long dur = Math.max(50, ms);
        GestureDescription.Builder builder = new GestureDescription.Builder();
        int[][] added = new int[points.length][2];
        int count = 0;

        for (int[] p : points) {
            int tx = Math.max(0, Math.min(scr[0] - 1, p[0]));
            int ty = Math.max(0, Math.min(scr[1] - 1, p[1]));
            boolean tooClose = false;
            for (int j = 0; j < count; j++) {
                int dx = tx - added[j][0];
                int dy = ty - added[j][1];
                if (dx * dx + dy * dy < 24 * 24) {
                    tooClose = true;
                    break;
                }
            }
            if (tooClose) {
                continue;
            }
            checkPanelOverlap(tx, ty);
            Path path = new Path();
            path.moveTo(tx, ty);
            long startDelay = count * 40L;
            builder.addStroke(new GestureDescription.StrokeDescription(path, startDelay, dur));
            added[count][0] = tx;
            added[count][1] = ty;
            count++;
        }

        if (count > 0) {
            dispatchAndWait(builder.build(), dur + count * 40L + 3000L);
        }
    }

    public void pinchZoomOut() {
        int[] scr = getScreenSize();
        int w = scr[0];
        int h = scr[1];
        Path p1 = new Path();
        p1.moveTo(w * 0.22f, h * 0.24f);
        p1.lineTo(w * 0.44f, h * 0.44f);
        Path p2 = new Path();
        p2.moveTo(w * 0.78f, h * 0.68f);
        p2.lineTo(w * 0.56f, h * 0.48f);

        GestureDescription.StrokeDescription s1 =
                new GestureDescription.StrokeDescription(p1, 0, 450);
        GestureDescription.StrokeDescription s2 =
                new GestureDescription.StrokeDescription(p2, 0, 450);
        GestureDescription gd = new GestureDescription.Builder()
                .addStroke(s1)
                .addStroke(s2)
                .build();
        dispatchAndWait(gd, 450 + 3000);
    }

    public void swipe(int x1, int y1, int x2, int y2, long ms) {
        long dur = Math.max(250, ms);
        Path path = new Path();
        path.moveTo(x1, y1);
        path.lineTo(x2, y2);
        GestureDescription.StrokeDescription stroke =
                new GestureDescription.StrokeDescription(path, 0, dur);
        dispatchAndWait(new GestureDescription.Builder().addStroke(stroke).build(), dur + 3000);
    }

    // ---- Gestures for generic script mode ----

    private void executeScriptStep(ScriptParser.Step step, boolean jitter) {
        switch (step.type) {
            case TAP: {
                int x = applyCoordJitter(step.args[0], jitter);
                int y = applyCoordJitter(step.args[1], jitter);
                Path path = new Path();
                path.moveTo(x, y);
                GestureDescription.StrokeDescription stroke =
                        new GestureDescription.StrokeDescription(path, 0, 60);
                dispatchAndWait(new GestureDescription.Builder().addStroke(stroke).build(), 60 + 3000);
                break;
            }
            case PRESS: {
                int x = applyCoordJitter(step.args[0], jitter);
                int y = applyCoordJitter(step.args[1], jitter);
                long ms = Math.max(1, step.args[2]);
                Path path = new Path();
                path.moveTo(x, y);
                GestureDescription.StrokeDescription stroke =
                        new GestureDescription.StrokeDescription(path, 0, ms);
                dispatchAndWait(new GestureDescription.Builder().addStroke(stroke).build(), ms + 3000);
                break;
            }
            case DRAG: {
                int x1 = applyCoordJitter(step.args[0], jitter);
                int y1 = applyCoordJitter(step.args[1], jitter);
                int x2 = applyCoordJitter(step.args[2], jitter);
                int y2 = applyCoordJitter(step.args[3], jitter);
                long ms = Math.max(1, step.args[4]);

                Path p1 = new Path();
                p1.moveTo(x1, y1);
                p1.lineTo(x1 + 1, y1 + 1);
                GestureDescription.StrokeDescription s1 =
                        new GestureDescription.StrokeDescription(p1, 0, 200, true);
                dispatchAndWait(new GestureDescription.Builder().addStroke(s1).build(), 200 + 3000);
                if (!running) return;

                Path p2 = new Path();
                p2.moveTo(x1 + 1, y1 + 1);
                p2.lineTo(x2, y2);
                GestureDescription.StrokeDescription s2 = s1.continueStroke(p2, 0, ms, false);
                dispatchAndWait(new GestureDescription.Builder().addStroke(s2).build(), ms + 3000);
                break;
            }
            case WAIT: {
                long ms = applyWaitJitter(step.args[0], jitter);
                sleepInterruptibly(ms);
                break;
            }
        }
    }

    private void dispatchAndWait(GestureDescription gesture, long timeoutMs) {
        if (!running) {
            return;
        }
        CountDownLatch latch = new CountDownLatch(1);
        boolean ok = dispatchGesture(gesture, new GestureResultCallback() {
            @Override
            public void onCompleted(GestureDescription gestureDescription) {
                latch.countDown();
            }

            @Override
            public void onCancelled(GestureDescription gestureDescription) {
                Log.w(TAG, "Gesture cancelled");
                latch.countDown();
            }
        }, null);

        if (!ok) {
            Log.w(TAG, "dispatchGesture returned false");
            return;
        }

        try {
            if (!latch.await(timeoutMs, TimeUnit.MILLISECONDS)) {
                Log.w(TAG, "Gesture timed out after " + timeoutMs + "ms");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void sleepInterruptibly(long totalMs) {
        long deadline = System.currentTimeMillis() + totalMs;
        while (running) {
            long remaining = deadline - System.currentTimeMillis();
            if (remaining <= 0) {
                break;
            }
            try {
                Thread.sleep(Math.min(100L, remaining));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }

    private int applyCoordJitter(int coord, boolean jitter) {
        if (!jitter) {
            return Math.max(0, coord);
        }
        int delta = random.nextInt(17) - 8;
        return Math.max(0, coord + delta);
    }

    private long applyWaitJitter(int ms, boolean jitter) {
        if (!jitter || ms <= 0) {
            return Math.max(0, ms);
        }
        double factor = 0.9 + random.nextDouble() * 0.2;
        return Math.max(0L, Math.round(ms * factor));
    }

    // ---- Calibration Menu & Picker ----

    private void showCalibMenu() {
        if (windowManager == null || running) {
            return;
        }
        removeCalibMenu();

        int[] scr = getScreenSize();
        int menuW = Math.max(dp(260), Math.round(scr[0] * 0.45f));
        int menuH = Math.max(dp(240), Math.round(scr[1] * 0.85f));

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(10);
        container.setPadding(pad, pad, pad, pad);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xEE1E1E1E);
        bg.setCornerRadius(dp(12));
        bg.setStroke(dp(1), 0xFF555555);
        container.setBackground(bg);

        TextView title = new TextView(this);
        title.setText("部落冲突校准（请先切到对应游戏界面）");
        title.setTextColor(Color.WHITE);
        title.setTextSize(14);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(0, 0, 0, dp(6));
        container.addView(title);

        if (lastTestResult != null && !lastTestResult.isEmpty()) {
            TextView testView = new TextView(this);
            testView.setText("上次识别测试：\n" + lastTestResult);
            testView.setTextColor(0xFFFFF59D);
            testView.setTextSize(11);
            testView.setPadding(dp(4), dp(2), dp(4), dp(6));
            container.addView(testView);
        }

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list);

        for (Calib.Item item : Calib.Item.values()) {
            boolean done = Calib.isCalibrated(this, item);
            Button itemBtn = new Button(this);
            itemBtn.setText((done ? "✓ " : "✗ ") + item.label);
            itemBtn.setTextColor(done ? 0xFFA5D6A7 : Color.WHITE);
            itemBtn.setTextSize(12);
            itemBtn.setAllCaps(false);
            itemBtn.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            itemBtn.setPadding(dp(10), dp(4), dp(10), dp(4));
            itemBtn.setMinHeight(dp(34));
            itemBtn.setMinimumHeight(dp(34));

            GradientDrawable itemBg = new GradientDrawable();
            itemBg.setColor(done ? 0xFF263829 : 0xFF333333);
            itemBg.setCornerRadius(dp(6));
            itemBtn.setBackground(itemBg);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(4);
            itemBtn.setOnClickListener(v -> beginCalibItem(item));
            list.addView(itemBtn, lp);
        }

        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1.0f);
        container.addView(scroll, scrollLp);

        LinearLayout bottomRow = new LinearLayout(this);
        bottomRow.setOrientation(LinearLayout.HORIZONTAL);
        bottomRow.setPadding(0, dp(8), 0, 0);

        Button testBtn = createPanelButton("识别测试", 0xFF1565C0);
        LinearLayout.LayoutParams bLp1 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f);
        bLp1.rightMargin = dp(6);
        testBtn.setOnClickListener(v -> runRecognitionTest());
        bottomRow.addView(testBtn, bLp1);

        Button closeBtn = createPanelButton("关闭", 0xFF616161);
        LinearLayout.LayoutParams bLp2 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f);
        closeBtn.setOnClickListener(v -> removeCalibMenu());
        bottomRow.addView(closeBtn, bLp2);

        container.addView(bottomRow);

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                menuW,
                menuH,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.CENTER;

        calibMenuView = container;
        try {
            windowManager.addView(calibMenuView, lp);
        } catch (Exception e) {
            Log.e(TAG, "Failed to add calib menu", e);
            calibMenuView = null;
        }
    }

    private void beginCalibItem(Calib.Item item) {
        removeCalibMenu();
        mainHandler.postDelayed(() -> {
            if (running) return;
            captureAsync(bmp -> {
                if (bmp == null) {
                    Toast.makeText(this, "截图失败，请重试", Toast.LENGTH_SHORT).show();
                    showCalibMenu();
                    return;
                }
                showCalibPicker(item, bmp);
            });
        }, 400);
    }

    private void showCalibPicker(Calib.Item item, Bitmap preShot) {
        if (windowManager == null || pickerView != null || running) {
            preShot.recycle();
            return;
        }

        FrameLayout overlay = new FrameLayout(this);
        overlay.setBackgroundColor(0x55000000);

        TextView hint = new TextView(this);
        hint.setText("【校准：" + item.label + "】\n" + item.hint);
        hint.setTextColor(Color.WHITE);
        hint.setTextSize(16);
        hint.setTypeface(Typeface.DEFAULT_BOLD);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(dp(24), dp(12), dp(24), dp(12));
        GradientDrawable hintBg = new GradientDrawable();
        hintBg.setColor(0xAA000000);
        hintBg.setCornerRadius(dp(10));
        hint.setBackground(hintBg);

        FrameLayout.LayoutParams hintLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER);
        overlay.addView(hint, hintLp);

        overlay.setOnTouchListener((v, event) -> {
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                int[] scr = getScreenSize();
                int rx = Math.round(event.getRawX());
                int ry = Math.round(event.getRawY());
                float fx = (float) rx / Math.max(1, scr[0]);
                float fy = (float) ry / Math.max(1, scr[1]);

                Calib.savePoint(this, item, fx, fy, scr[0], scr[1]);

                if (item.hasPatch) {
                    int bw = preShot.getWidth();
                    int bh = preShot.getHeight();
                    int bx = Math.round(fx * bw);
                    int by = Math.round(fy * bh);
                    int side = Calib.patchSide(item, bw, bh);
                    int left = Math.max(0, Math.min(bw - side, bx - side / 2));
                    int top = Math.max(0, Math.min(bh - side, by - side / 2));
                    Bitmap patch = Bitmap.createBitmap(preShot, left, top, side, side);
                    Calib.savePatch(this, item, patch);
                    patch.recycle();
                }
                preShot.recycle();

                Toast.makeText(this, "已校准：" + item.label, Toast.LENGTH_SHORT).show();
                removePicker();
                showCalibMenu();
                return true;
            }
            return false;
        });

        WindowManager.LayoutParams lp = createFullScreenOverlayParams();
        pickerView = overlay;
        try {
            windowManager.addView(pickerView, lp);
        } catch (Exception e) {
            Log.e(TAG, "Failed to add calib picker", e);
            preShot.recycle();
            pickerView = null;
        }
    }

    private void runRecognitionTest() {
        removeCalibMenu();
        mainHandler.postDelayed(() -> new Thread(() -> {
            Shot shot = captureSyncInternal(false);
            if (shot == null) {
                mainHandler.post(() -> {
                    Toast.makeText(this, "截图失败，请重试", Toast.LENGTH_SHORT).show();
                    showCalibMenu();
                });
                return;
            }

            StringBuilder sb = new StringBuilder();
            for (Calib.Item item : Calib.Item.values()) {
                if (!item.hasPatch) continue;
                Calib.Patch patch = Calib.loadPatch(this, item);
                if (sb.length() > 0) sb.append(" / ");
                if (patch == null) {
                    sb.append(item.label).append(" 未校准");
                    continue;
                }
                if (item == Calib.Item.WALL_ENTRY) {
                    int rx = Math.round(0.66f * shot.w);
                    int ry = Math.round(0.09f * shot.h);
                    int rh = Math.round(0.84f * shot.h) - ry;
                    int[] best = ImageMatcher.findBest(
                            shot.px, shot.w, shot.h,
                            patch.px, patch.w, patch.h,
                            rx, ry, shot.w - rx, rh);
                    double sc = best[2] / 100.0;
                    boolean ok = best[0] >= 0 && sc <= CocBot.WALL_MATCH;
                    sb.append(item.label).append(" ").append(Math.round(sc))
                            .append(ok ? " ✓(" + best[0] + "," + best[1] + ")" : " ✗");
                } else {
                    int[] pt = Calib.point(this, item, shot.w, shot.h);
                    double sc = ImageMatcher.matchNear(
                            shot.px, shot.w, shot.h,
                            patch.px, patch.w, patch.h,
                            pt[0], pt[1], 8);
                    boolean ok = sc <= CocBot.MATCH;
                    if (!ok && item == Calib.Item.LOBBY_BATTLE) {
                        int ySide = Math.max(24, Math.round(0.12f * Math.min(shot.w, shot.h)));
                        int[] buildPt = Calib.point(this, Calib.Item.BUILD, shot.w, shot.h);
                        double ly = ImageMatcher.yellowRatio(shot.px, shot.w, shot.h, pt[0], pt[1], ySide);
                        double ry = ImageMatcher.yellowRatio(shot.px, shot.w, shot.h, buildPt[0], buildPt[1], ySide);
                        if (ly >= 0.18 && ry >= 0.20) {
                            sb.append(item.label).append(" 双黄大厅✓");
                            continue;
                        }
                    } else if (!ok && item == Calib.Item.RETURN) {
                        int rw = Math.max(30, Math.round(0.14f * shot.w));
                        int rh = Math.max(20, Math.round(0.09f * shot.h));
                        double gr = ImageMatcher.limeGreenRatio(shot.px, shot.w, shot.h, pt[0], pt[1], rw, rh);
                        if (gr >= 0.35) {
                            sb.append(item.label).append(" 绿按钮✓");
                            continue;
                        }
                    }
                    sb.append(item.label).append(" ").append(Math.round(sc))
                            .append(ok ? " ✓" : " ✗");
                }
            }

            int[] loot = LootReader.readLoot(shot.px, shot.w, shot.h);
            if (loot[0] >= 0 || loot[1] >= 0) {
                if (sb.length() > 0) sb.append(" / ");
                sb.append("战利品 金").append(loot[0]).append(" 水").append(loot[1]);
            }

            final String result = sb.toString();
            lastTestResult = result;
            mainHandler.post(() -> {
                Toast.makeText(this, result, Toast.LENGTH_LONG).show();
                showCalibMenu();
            });
        }, "AutoTapper-Test").start(), 400);
    }

    private void showClipboardPicker() {
        if (windowManager == null || pickerView != null || running) {
            return;
        }

        FrameLayout overlay = new FrameLayout(this);
        overlay.setBackgroundColor(0x55000000);

        TextView hint = new TextView(this);
        hint.setText("点击屏幕任意位置获取坐标");
        hint.setTextColor(Color.WHITE);
        hint.setTextSize(18);
        hint.setTypeface(Typeface.DEFAULT_BOLD);
        hint.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams hintLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER);
        overlay.addView(hint, hintLp);

        overlay.setOnTouchListener((v, event) -> {
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                int x = Math.round(event.getRawX());
                int y = Math.round(event.getRawY());
                String coords = x + " " + y;

                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) {
                    cm.setPrimaryClip(ClipData.newPlainText("coords", coords));
                }
                Toast.makeText(this, "坐标 " + coords + " 已复制", Toast.LENGTH_SHORT).show();
                removePicker();
                return true;
            }
            return false;
        });

        pickerView = overlay;
        try {
            windowManager.addView(pickerView, createFullScreenOverlayParams());
        } catch (Exception e) {
            Log.e(TAG, "Failed to add picker overlay", e);
            pickerView = null;
        }
    }

    private WindowManager.LayoutParams createFullScreenOverlayParams() {
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            lp.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        return lp;
    }

    private void removePicker() {
        if (windowManager != null && pickerView != null) {
            try {
                windowManager.removeView(pickerView);
            } catch (Exception e) {
                Log.w(TAG, "removePicker failed", e);
            }
            pickerView = null;
        }
    }

    private void removeCalibMenu() {
        if (windowManager != null && calibMenuView != null) {
            try {
                windowManager.removeView(calibMenuView);
            } catch (Exception e) {
                Log.w(TAG, "removeCalibMenu failed", e);
            }
            calibMenuView = null;
        }
    }

    // ---- Tactical Playbook Board ----

    private void openTacticalBoard() {
        if (windowManager == null || running) {
            return;
        }
        removeCalibMenu();
        removePicker();
        removeTacticalBoard();

        if (panelView != null) {
            panelView.setVisibility(View.INVISIBLE);
        }
        mainHandler.postDelayed(() -> {
            if (running) {
                if (panelView != null) panelView.setVisibility(View.VISIBLE);
                return;
            }
            captureAsync(bmp -> {
                if (bmp == null) {
                    if (panelView != null) panelView.setVisibility(View.VISIBLE);
                    Toast.makeText(this, "截图失败，请重试", Toast.LENGTH_SHORT).show();
                    return;
                }
                showTacticalBoardOverlay(bmp);
            });
        }, 320);
    }

    private void showTacticalBoardOverlay(Bitmap bgBmp) {
        if (windowManager == null || running) {
            bgBmp.recycle();
            if (panelView != null) panelView.setVisibility(View.VISIBLE);
            return;
        }
        tacticalBgBitmap = bgBmp;

        FrameLayout root = new FrameLayout(this);
        List<Playbook.Action> existing = Playbook.load(this);

        TextView infoText = new TextView(this);
        infoText.setTextColor(Color.WHITE);
        infoText.setTextSize(12);
        infoText.setTypeface(Typeface.DEFAULT_BOLD);
        infoText.setText("战术板(" + existing.size() + "步)");
        infoText.setPadding(dp(4), 0, dp(6), 0);

        TacticalBoardView boardView = new TacticalBoardView(this, bgBmp, existing, (count, summary) -> {
            infoText.setText("战术板(" + count + "步) " + summary);
        });
        root.addView(boardView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setPadding(dp(8), dp(5), dp(8), dp(5));
        GradientDrawable tbBg = new GradientDrawable();
        tbBg.setColor(0xE60F172A);
        tbBg.setCornerRadius(dp(10));
        tbBg.setStroke(dp(1), 0xFF38BDF8);
        toolbar.setBackground(tbBg);

        toolbar.addView(infoText);

        LinearLayout.LayoutParams btnGap = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        btnGap.leftMargin = dp(4);

        Button waitBtn = createPanelButton("+等3秒", 0xFF0284C7);
        waitBtn.setOnClickListener(v -> {
            boardView.addWaitStep(3000);
            Toast.makeText(this, "已插入：等待 3 秒", Toast.LENGTH_SHORT).show();
        });
        toolbar.addView(waitBtn, btnGap);

        Button undoBtn = createPanelButton("撤回", 0xFFD97706);
        undoBtn.setOnClickListener(v -> boardView.undo());
        toolbar.addView(undoBtn, btnGap);

        Button clearBtn = createPanelButton("清空", 0xFF64748B);
        clearBtn.setOnClickListener(v -> boardView.clearAll());
        toolbar.addView(clearBtn, btnGap);

        Button saveBtn = createPanelButton("保存", 0xFF16A34A);
        saveBtn.setOnClickListener(v -> {
            List<Playbook.Action> acts = boardView.getActions();
            Playbook.save(this, acts);
            SharedPreferences prefs = getSharedPreferences(MainActivity.PREFS_NAME, MODE_PRIVATE);
            if (!acts.isEmpty()) {
                prefs.edit().putBoolean(MainActivity.KEY_COC_USE_PLAYBOOK, true).apply();
                Toast.makeText(this, "战术已保存（共 " + acts.size() + " 步），已自动启用！", Toast.LENGTH_LONG).show();
            } else {
                prefs.edit().putBoolean(MainActivity.KEY_COC_USE_PLAYBOOK, false).apply();
                Toast.makeText(this, "战术已清空，已切回默认自动放兵", Toast.LENGTH_SHORT).show();
            }
            removeTacticalBoard();
        });
        toolbar.addView(saveBtn, btnGap);

        Button cancelBtn = createPanelButton("取消", 0xFF475569);
        cancelBtn.setOnClickListener(v -> removeTacticalBoard());
        toolbar.addView(cancelBtn, btnGap);

        FrameLayout.LayoutParams tbLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        tbLp.topMargin = dp(6);
        root.addView(toolbar, tbLp);

        tacticalOverlayView = root;
        try {
            windowManager.addView(tacticalOverlayView, createFullScreenOverlayParams());
        } catch (Exception e) {
            Log.e(TAG, "Failed to show tactical board", e);
            removeTacticalBoard();
        }
    }

    private void removeTacticalBoard() {
        if (windowManager != null && tacticalOverlayView != null) {
            try {
                windowManager.removeView(tacticalOverlayView);
            } catch (Exception e) {
                Log.w(TAG, "removeTacticalBoard failed", e);
            }
            tacticalOverlayView = null;
        }
        if (tacticalBgBitmap != null) {
            if (!tacticalBgBitmap.isRecycled()) {
                tacticalBgBitmap.recycle();
            }
            tacticalBgBitmap = null;
        }
        if (panelView != null) {
            panelView.setVisibility(View.VISIBLE);
        }
    }

    private void removeOverlays() {
        removePicker();
        removeCalibMenu();
        removeTacticalBoard();
        if (windowManager != null && panelView != null) {
            try {
                windowManager.removeView(panelView);
            } catch (Exception e) {
                Log.w(TAG, "removePanel failed", e);
            }
            panelView = null;
            expandedRow = null;
            miniBubble = null;
            panelParams = null;
            toggleBtn = null;
            pickBtn = null;
            calibBtn = null;
            tacticBtn = null;
            statusText = null;
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
