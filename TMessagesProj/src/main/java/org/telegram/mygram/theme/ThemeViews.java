package org.telegram.mygram.theme;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.LruCache;
import android.view.View;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.Theme;

/** Small views of the theme editor. */
class ThemeViews {

    private static final Paint edgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    /** A thin line around a color: it may be the same as the color of the screen. */
    static void drawEdge(Canvas canvas, RectF rect, float radius) {
        edgePaint.setStyle(Paint.Style.STROKE);
        edgePaint.setStrokeWidth(dp(1));
        edgePaint.setColor(Theme.multAlpha(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText), 0.16f));
        final float half = edgePaint.getStrokeWidth() / 2;
        canvas.drawRoundRect(rect.left + half, rect.top + half, rect.right - half, rect.bottom - half, radius, radius, edgePaint);
    }

    /** A color sample. */
    static class Circle extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final float radius;
        private final int color;
        private boolean chosen;

        Circle(Context context, int color, int radiusDp) {
            super(context);
            this.color = color;
            radius = dp(radiusDp);
            setContentDescription(ThemeColorMath.toHex(color));
        }

        void setChosen(boolean chosen) {
            this.chosen = chosen;
            setSelected(chosen);
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            final float cx = getWidth() / 2f, cy = getHeight() / 2f, r = chosen ? radius - dp(4) : radius;
            if (Color.alpha(color) < 255) {
                paint.setColor(0xffb8b8b8);
                canvas.drawCircle(cx, cy, r, paint);
            }
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(color);
            canvas.drawCircle(cx, cy, r, paint);
            rect.set(cx - r, cy - r, cx + r, cy + r);
            drawEdge(canvas, rect, r);
            if (chosen) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(2));
                canvas.drawCircle(cx, cy, radius - dp(1), paint);
                paint.setStyle(Paint.Style.FILL);
            }
        }
    }

    private static final LruCache<String, Bitmap> thumbs = new LruCache<>(80);

    /** A chat background, optionally with two messages of a theme. */
    static class Thumb extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final RectF rect = new RectF();
        private final ThemeWallpaper wallpaper;
        private final int[] out;
        private final int in, accent;
        private final boolean chosen;
        private Bitmap bitmap;

        Thumb(Context context, ThemeWallpaper wallpaper, int[] out, int in, int accent, boolean chosen) {
            super(context);
            this.wallpaper = wallpaper.copy();
            this.out = out;
            this.in = in;
            this.accent = accent;
            this.chosen = chosen;
        }

        static Thumb of(Context context, ThemeDraft draft) {
            return new Thumb(context, draft.wallpaper, draft.getOutColors(), draft.getColor(ThemeRole.IN_BUBBLE), draft.getColor(ThemeRole.SEND), false);
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            if (w <= 0 || h <= 0) {
                return;
            }
            final String key = w + "x" + h + wallpaper.cacheKey();
            bitmap = thumbs.get(key);
            if (bitmap == null) {
                Utilities.globalQueue.postRunnable(() -> {
                    final Bitmap result = wallpaper.render(w, h, AndroidUtilities.density * 0.7f);
                    AndroidUtilities.runOnUIThread(() -> {
                        thumbs.put(key, result);
                        bitmap = result;
                        invalidate();
                    });
                });
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            final float w = getWidth(), h = getHeight(), radius = dp(12);
            rect.set(0, 0, w, h);
            if (chosen) {
                rect.inset(dp(3), dp(3));
            }
            if (bitmap != null) {
                paint.setShader(new BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
            } else {
                paint.setColor(ThemeColorMath.opaque(wallpaper.averageColor()));
            }
            canvas.drawRoundRect(rect, radius, radius, paint);
            paint.setShader(null);
            if (out != null) {
                final float bubble = h * 0.17f, r = Math.min(bubble / 2, dp(8));
                paint.setColor(in);
                canvas.drawRoundRect(w * 0.1f, h * 0.3f, w * 0.64f, h * 0.3f + bubble, r, r, paint);
                paint.setColor(Color.WHITE);
                if (out.length > 1) {
                    paint.setShader(new LinearGradient(w * 0.36f, 0, w * 0.9f, 0, out, null, Shader.TileMode.CLAMP));
                } else {
                    paint.setColor(out[0]);
                }
                canvas.drawRoundRect(w * 0.36f, h * 0.54f, w * 0.9f, h * 0.54f + bubble, r, r, paint);
                paint.setShader(null);
                paint.setColor(accent);
                canvas.drawCircle(w * 0.82f, h * 0.86f, h * 0.07f, paint);
            }
            drawEdge(canvas, rect, radius);
            if (chosen) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(2));
                paint.setColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlueHeader));
                canvas.drawRoundRect(dp(1), dp(1), w - dp(1), h - dp(1), radius + dp(2), radius + dp(2), paint);
                paint.setStyle(Paint.Style.FILL);
            }
        }
    }
}
