package com.example.autotapper;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class TacticalBoardView extends View {

    public interface OnStepsChangedListener {
        void onStepsChanged(int count, String lastSummary);
    }

    private final Bitmap bgBitmap;
    private final List<Playbook.Action> actions = new ArrayList<>();
    private final OnStepsChangedListener listener;

    private final Paint dimPaint = new Paint();
    private final Paint tapFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pressFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pressRing = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint previewPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint badgeBg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint subTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint waitHintPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private boolean touching = false;
    private float downX, downY, curX, curY;
    private long downTimeMs = 0;

    private final float density;
    private final float dragThresholdPx;

    public TacticalBoardView(Context ctx, Bitmap bgBitmap, List<Playbook.Action> initial,
                             OnStepsChangedListener listener) {
        super(ctx);
        this.bgBitmap = bgBitmap;
        this.listener = listener;
        if (initial != null) {
            this.actions.addAll(initial);
        }

        density = ctx.getResources().getDisplayMetrics().density;
        dragThresholdPx = 18f * density;

        dimPaint.setColor(0x44000000);

        tapFill.setColor(0xDD22C55E);
        tapFill.setStyle(Paint.Style.FILL);

        pressFill.setColor(0xDDF59E0B);
        pressFill.setStyle(Paint.Style.FILL);

        pressRing.setColor(0xFFFDE047);
        pressRing.setStyle(Paint.Style.STROKE);
        pressRing.setStrokeWidth(2.5f * density);

        linePaint.setColor(0xFF38BDF8);
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(4f * density);
        linePaint.setStrokeCap(Paint.Cap.ROUND);

        previewPaint.setColor(0xCCFFFFFF);
        previewPaint.setStyle(Paint.Style.STROKE);
        previewPaint.setStrokeWidth(3.5f * density);
        previewPaint.setStrokeCap(Paint.Cap.ROUND);

        badgeBg.setColor(0xCC0F172A);
        badgeBg.setStyle(Paint.Style.FILL);

        textPaint.setColor(Color.WHITE);
        textPaint.setTextSize(12f * density);
        textPaint.setTypeface(Typeface.DEFAULT_BOLD);
        textPaint.setTextAlign(Paint.Align.CENTER);

        subTextPaint.setColor(0xFFFDE047);
        subTextPaint.setTextSize(11f * density);
        subTextPaint.setTypeface(Typeface.DEFAULT_BOLD);
        subTextPaint.setTextAlign(Paint.Align.CENTER);

        waitHintPaint.setColor(0xFFE2E8F0);
        waitHintPaint.setTextSize(12f * density);
        waitHintPaint.setTextAlign(Paint.Align.CENTER);
    }

    public List<Playbook.Action> getActions() {
        return new ArrayList<>(actions);
    }

    public void addWaitStep(int ms) {
        actions.add(Playbook.Action.waitStep(ms));
        notifyChanged("等待 " + (ms / 1000) + " 秒");
        invalidate();
    }

    public void undo() {
        if (!actions.isEmpty()) {
            actions.remove(actions.size() - 1);
            notifyChanged("已撤回上一步");
            invalidate();
        }
    }

    public void clearAll() {
        actions.clear();
        notifyChanged("已清空全部步骤");
        invalidate();
    }

    private void notifyChanged(String summary) {
        if (listener != null) {
            listener.onStepsChanged(actions.size(), summary);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int vw = Math.max(1, getWidth());
        int vh = Math.max(1, getHeight());

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                touching = true;
                downX = event.getX();
                downY = event.getY();
                curX = downX;
                curY = downY;
                downTimeMs = SystemClock.uptimeMillis();
                invalidate();
                return true;

            case MotionEvent.ACTION_MOVE:
                if (touching) {
                    curX = event.getX();
                    curY = event.getY();
                    invalidate();
                }
                return true;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (!touching) return true;
                touching = false;
                curX = event.getX();
                curY = event.getY();
                int dur = (int) Math.max(60L, Math.min(8000L, SystemClock.uptimeMillis() - downTimeMs));
                float dist = (float) Math.hypot(curX - downX, curY - downY);

                float fx1 = clamp01(downX / vw);
                float fy1 = clamp01(downY / vh);
                float fx2 = clamp01(curX / vw);
                float fy2 = clamp01(curY / vh);

                if (dist >= dragThresholdPx) {
                    int lineDur = Math.max(250, Math.min(4000, dur));
                    actions.add(Playbook.Action.line(fx1, fy1, fx2, fy2, lineDur));
                    notifyChanged(String.format(Locale.US, "划线铺兵 %.1fs", lineDur / 1000.0));
                } else if (dur >= 280) {
                    actions.add(Playbook.Action.press(fx1, fy1, dur));
                    notifyChanged(String.format(Locale.US, "长按放兵 %.1fs", dur / 1000.0));
                } else {
                    actions.add(Playbook.Action.tap(fx1, fy1));
                    notifyChanged("单点");
                }
                invalidate();
                return true;
        }
        return super.onTouchEvent(event);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();

        if (bgBitmap != null && !bgBitmap.isRecycled()) {
            canvas.drawBitmap(bgBitmap, null, new Rect(0, 0, w, h), null);
        }
        canvas.drawRect(0, 0, w, h, dimPaint);

        float rTap = 13f * density;
        float rPress = 17f * density;

        for (int i = 0; i < actions.size(); i++) {
            Playbook.Action a = actions.get(i);
            String num = String.valueOf(i + 1);
            float x1 = a.fx1 * w;
            float y1 = a.fy1 * h;

            switch (a.kind) {
                case TAP:
                    canvas.drawCircle(x1, y1, rTap, tapFill);
                    canvas.drawText(num, x1, y1 + 4f * density, textPaint);
                    break;

                case PRESS:
                    canvas.drawCircle(x1, y1, rPress, pressFill);
                    canvas.drawCircle(x1, y1, rPress + 4f * density, pressRing);
                    canvas.drawText(num, x1, y1 + 4f * density, textPaint);
                    canvas.drawText(String.format(Locale.US, "%.1fs", a.durMs / 1000.0),
                            x1, y1 - rPress - 6f * density, subTextPaint);
                    break;

                case LINE: {
                    float x2 = a.fx2 * w;
                    float y2 = a.fy2 * h;
                    canvas.drawLine(x1, y1, x2, y2, linePaint);
                    drawArrowHead(canvas, x1, y1, x2, y2, linePaint);
                    canvas.drawCircle(x1, y1, rTap, badgeBg);
                    canvas.drawText(num, x1, y1 + 4f * density, textPaint);
                    float mx = (x1 + x2) * 0.5f;
                    float my = (y1 + y2) * 0.5f - 8f * density;
                    canvas.drawText(String.format(Locale.US, "%.1fs", a.durMs / 1000.0),
                            mx, my, subTextPaint);
                    break;
                }

                case WAIT:
                    // WAIT steps are summarized in the top toolbar & step count
                    break;
            }
        }

        // Live drawing preview while finger is held down
        if (touching) {
            float dist = (float) Math.hypot(curX - downX, curY - downY);
            long heldMs = Math.max(0L, SystemClock.uptimeMillis() - downTimeMs);
            if (dist >= dragThresholdPx) {
                canvas.drawLine(downX, downY, curX, curY, previewPaint);
                drawArrowHead(canvas, downX, downY, curX, curY, previewPaint);
            } else {
                float rad = rTap + Math.min(20f * density, heldMs * 0.01f * density);
                canvas.drawCircle(downX, downY, rad, previewPaint);
                if (heldMs >= 280) {
                    canvas.drawText(String.format(Locale.US, "按住 %.1fs", heldMs / 1000.0),
                            downX, downY - rad - 8f * density, subTextPaint);
                    postInvalidateDelayed(80);
                }
            }
        }

        if (actions.isEmpty() && !touching) {
            canvas.drawText("轻点=单点选兵/放英雄   按住=长按放兵   拖动=一字划铺兵",
                    w * 0.5f, h * 0.5f, waitHintPaint);
        }
    }

    private void drawArrowHead(Canvas canvas, float x1, float y1, float x2, float y2, Paint p) {
        double angle = Math.atan2(y2 - y1, x2 - x1);
        float len = 12f * density;
        float ax1 = (float) (x2 - len * Math.cos(angle - Math.PI / 6));
        float ay1 = (float) (y2 - len * Math.sin(angle - Math.PI / 6));
        float ax2 = (float) (x2 - len * Math.cos(angle + Math.PI / 6));
        float ay2 = (float) (y2 - len * Math.sin(angle + Math.PI / 6));
        canvas.drawLine(x2, y2, ax1, ay1, p);
        canvas.drawLine(x2, y2, ax2, ay2, p);
    }

    private static float clamp01(float v) {
        if (v < 0f) return 0f;
        if (v > 1f) return 1f;
        return v;
    }
}
