package com.nailongtangwang.amperewriter.ui;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;


public final class BackdropDrawable extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);

    @Override
    public void draw(Canvas canvas) {
        int left = getBounds().left;
        int top = getBounds().top;
        int right = getBounds().right;
        int bottom = getBounds().bottom;
        float w = right - left;
        float h = bottom - top;
        paint.setShader(new LinearGradient(left, top, right, bottom,
                new int[] {0xFF051216, 0xFF071B1E, 0xFF0A2422},
                new float[] {0f, 0.58f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(left, top, right, bottom, paint);
        glow.setShader(new RadialGradient(left + w * 0.93f, top + h * 0.09f,
                Math.max(w, h) * 0.48f,
                new int[] {0x3325C7AE, 0x0018A694, 0x00000000},
                new float[] {0f, 0.48f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(left, top, right, bottom, glow);
        glow.setShader(new RadialGradient(left + w * 0.02f, top + h * 0.86f,
                Math.max(w, h) * 0.42f,
                new int[] {0x24B0D86D, 0x0093BE55, 0x00000000},
                new float[] {0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(left, top, right, bottom, glow);
    }

    @Override public void setAlpha(int alpha) {}
    @Override public void setColorFilter(ColorFilter colorFilter) {}
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
