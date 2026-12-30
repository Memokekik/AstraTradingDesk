package com.astra.tradingdesk;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** Animated neon iris core for the IRIS assistant welcome screen. */
public final class IrisCoreView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();
    private final ValueAnimator orbit = ValueAnimator.ofFloat(0f, 360f);
    private float phase;

    public IrisCoreView(Context context) {
        super(context);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        orbit.setDuration(9000L);
        orbit.setRepeatCount(ValueAnimator.INFINITE);
        orbit.setInterpolator(new LinearInterpolator());
        orbit.addUpdateListener(a -> { phase = (float) a.getAnimatedValue(); invalidate(); });
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!orbit.isStarted()) orbit.start();
    }

    @Override protected void onDetachedFromWindow() {
        orbit.cancel();
        super.onDetachedFromWindow();
    }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        float cx = getWidth() * .5f, cy = getHeight() * .5f;
        float r = Math.min(getWidth(), getHeight()) * .43f;
        c.drawColor(Color.TRANSPARENT);
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.rgb(20, 12, 36));
        p.setShadowLayer(r * .35f, 0, 0, Color.rgb(132, 55, 220));
        c.drawCircle(cx, cy, r, p);
        p.clearShadowLayer();

        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1.5f, r * .035f));
        p.setColor(Color.argb(105, 179, 105, 255));
        c.drawCircle(cx, cy, r * .91f, p);
        p.setStrokeWidth(Math.max(1f, r * .018f));
        p.setColor(Color.argb(150, 92, 224, 255));
        c.drawCircle(cx, cy, r * .73f, p);

        oval.set(cx-r*.82f, cy-r*.82f, cx+r*.82f, cy+r*.82f);
        p.setStrokeWidth(Math.max(2f, r*.07f));
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(Color.rgb(205, 132, 255));
        c.drawArc(oval, phase, 112f, false, p);
        p.setColor(Color.rgb(93, 218, 255));
        c.drawArc(oval, phase+180f, 72f, false, p);

        for (int i=0; i<3; i++) {
            float a = (float)Math.toRadians(phase * (i%2==0 ? 1 : -1) + i*120f);
            float rr = r * (i==1 ? .98f : .72f);
            float x = cx + (float)Math.cos(a)*rr, y = cy + (float)Math.sin(a)*rr;
            p.setStyle(Paint.Style.FILL);
            p.setColor(i==1 ? Color.rgb(100,225,255) : Color.rgb(221,157,255));
            p.setShadowLayer(r*.16f, 0, 0, p.getColor());
            c.drawCircle(x,y,Math.max(2.5f,r*.055f),p);
            p.clearShadowLayer();
        }

        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.rgb(105, 52, 165));
        c.drawCircle(cx,cy,r*.48f,p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1.5f,r*.035f));
        p.setColor(Color.rgb(225,190,255));
        c.drawCircle(cx,cy,r*.48f,p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.rgb(12,8,24));
        c.drawCircle(cx,cy,r*.27f,p);
        p.setColor(Color.rgb(104,225,255));
        c.drawCircle(cx-r*.085f,cy-r*.095f,r*.075f,p);
        p.setColor(Color.WHITE);
        c.drawCircle(cx-r*.105f,cy-r*.115f,r*.027f,p);
    }
}
