package com.nailongtangwang.amperewriter.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.Outline;





public final class GlassDrawable extends Drawable {
    private final float radius;
    private final float stroke;
    private final int topAlpha;
    private final int bottomAlpha;
    private final int strokeAlpha;
    private final Paint body = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bloom = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path path = new Path();

    public GlassDrawable(Context context, float radiusDp, int topAlpha, int bottomAlpha, int strokeAlpha) {
        float density = context.getResources().getDisplayMetrics().density;
        radius = radiusDp * density;
        stroke = Math.max(1f, 0.8f * density);
        this.topAlpha = topAlpha;
        this.bottomAlpha = bottomAlpha;
        this.strokeAlpha = strokeAlpha;
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(stroke);
    }

    public static GlassDrawable card(Context context) {
        return new GlassDrawable(context, 27f, 36, 10, 52);
    }

    public static GlassDrawable tile(Context context) {
        return new GlassDrawable(context, 18f, 24, 7, 34);
    }

    public static GlassDrawable soft(Context context) {
        return new GlassDrawable(context, 22f, 28, 8, 40);
    }

    @Override
    public void draw(Canvas canvas) {
        float l = getBounds().left, t = getBounds().top, r = getBounds().right, b = getBounds().bottom;
        if (r <= l || b <= t) return;
        rect.set(l, t, r, b);
        path.reset();
        path.addRoundRect(rect, radius, radius, Path.Direction.CW);
        float w = r - l, h = b - t;
        body.setShader(new LinearGradient(l, t, r, b,
                new int[] {
                        Color.argb(topAlpha, 255, 255, 255),
                        Color.argb(Math.max(4, topAlpha / 4), 215, 248, 244),
                        Color.argb(bottomAlpha, 157, 234, 219)
                }, new float[] {0f, 0.54f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawPath(path, body);

        canvas.save();
        canvas.clipPath(path);
        bloom.setShader(new RadialGradient(l + w * 0.16f, t - h * 0.10f,
                Math.max(w * 0.86f, h * 0.72f),
                new int[] {0x4DFFFFFF, 0x12FFFFFF, 0x00FFFFFF},
                new float[] {0f, 0.42f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(l, t, r, b, bloom);
        
        bloom.setShader(new RadialGradient(r - w * 0.06f, b + h * 0.15f,
                Math.max(w * 0.72f, h * 0.65f),
                new int[] {0x267BFFE0, 0x00000000},
                new float[] {0f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(l, t, r, b, bloom);
        canvas.restore();

        rim.setShader(new LinearGradient(l, t, r, b,
                new int[] {Color.argb(Math.min(255, strokeAlpha + 40), 255, 255, 255),
                        Color.argb(strokeAlpha, 255, 255, 255),
                        Color.argb(Math.max(8, strokeAlpha - 18), 196, 255, 239)},
                new float[] {0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawPath(path, rim);
    }

    @Override
    public void getOutline(Outline outline) {
        if (getBounds().isEmpty()) return;
        outline.setRoundRect(getBounds(), radius);
        outline.setAlpha(0.55f);
    }

    @Override public void setAlpha(int alpha) {}
    @Override public void setColorFilter(ColorFilter colorFilter) {}
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
