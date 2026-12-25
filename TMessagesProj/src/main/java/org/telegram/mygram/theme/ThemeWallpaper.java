package org.telegram.mygram.theme;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;

import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.FileLog;
import org.telegram.messenger.Utilities;
import org.telegram.utils.wallpaper.drawable.MotionBackgroundDrawable;

import java.util.Arrays;
import java.util.Random;

/**
 * The chat background of a {@link ThemeDraft}: up to 4 colors with a pattern drawn here, or a picture.
 * Plain colors are saved as theme keys (the app animates such gradients), everything else as a picture inside the theme file.
 */
public class ThemeWallpaper {

    public static final int PATTERN_NONE = 0;
    public static final int PATTERN_DOTS = 1;
    public static final int PATTERN_GRID = 2;
    public static final int PATTERN_LINES = 3;
    public static final int PATTERN_WAVES = 4;
    public static final int PATTERN_ZIGZAG = 5;
    public static final int PATTERN_RINGS = 6;
    public static final int PATTERN_HEXAGONS = 7;
    public static final int PATTERN_PLUSES = 8;
    public static final int PATTERN_STARS = 9;
    public static final int PATTERN_HEARTS = 10;
    public static final int PATTERN_CONFETTI = 11;
    public static final int PATTERNS_COUNT = 12;

    public static final int MAX_COLORS = 4;

    /** 1 to {@link #MAX_COLORS} */
    public int[] colors = {0xffd8e4f3};
    public int rotation = 45;
    public int pattern = PATTERN_NONE;
    /** 0..1 */
    public float patternAlpha = 0.35f;
    /** 0.5..2 */
    public float patternScale = 1f;
    /** a file of {@link ThemeStorage}; null when there is no picture */
    public String image;
    /** 0..1 */
    public float imageBlur, imageDim;

    public ThemeWallpaper copy() {
        final ThemeWallpaper copy = new ThemeWallpaper();
        copy.colors = colors.clone();
        copy.rotation = rotation;
        copy.pattern = pattern;
        copy.patternAlpha = patternAlpha;
        copy.patternScale = patternScale;
        copy.image = image;
        copy.imageBlur = imageBlur;
        copy.imageDim = imageDim;
        return copy;
    }

    public boolean isPicture() {
        return image != null;
    }

    /** Whether the theme file needs a picture: theme keys can describe only colors. */
    public boolean needsBitmap() {
        return image != null || pattern != PATTERN_NONE;
    }

    /** What the bitmap depends on. */
    public String cacheKey() {
        return Arrays.toString(colors) + rotation + "/" + pattern + "/" + patternAlpha + "/" + patternScale + "/" + image + "/" + imageBlur + "/" + imageDim;
    }

    /** A color which looks like the whole background from afar. */
    public int averageColor() {
        float r = 0, g = 0, b = 0;
        for (int color : colors) {
            r += Color.red(color);
            g += Color.green(color);
            b += Color.blue(color);
        }
        return Color.rgb(Math.round(r / colors.length), Math.round(g / colors.length), Math.round(b / colors.length));
    }

    /** @param density pixels in a dp of this bitmap */
    public Bitmap render(int width, int height, float density) {
        final Bitmap bitmap = Bitmap.createBitmap(Math.max(1, width), Math.max(1, height), Bitmap.Config.ARGB_8888);
        final Canvas canvas = new Canvas(bitmap);
        if (image == null || !drawImage(canvas, width, height)) {
            drawColors(canvas, width, height);
            drawPattern(canvas, width, height, density);
        }
        return bitmap;
    }

    private boolean drawImage(Canvas canvas, int width, int height) {
        try {
            final BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            final String path = ThemeStorage.imageFile(image).getAbsolutePath();
            BitmapFactory.decodeFile(path, options);
            options.inJustDecodeBounds = false;
            options.inSampleSize = 1;
            while (options.outWidth / (options.inSampleSize * 2) >= width && options.outHeight / (options.inSampleSize * 2) >= height) {
                options.inSampleSize *= 2;
            }
            Bitmap source = BitmapFactory.decodeFile(path, options);
            if (source == null) {
                return false;
            }
            if (imageBlur > 0.01f) {
                // a small copy is enough for a blur, and the radius does not depend on the size of the picture
                final float scale = Math.min(1f, 360f / Math.max(source.getWidth(), source.getHeight()));
                final Bitmap small = Bitmap.createBitmap(Math.max(1, Math.round(source.getWidth() * scale)), Math.max(1, Math.round(source.getHeight() * scale)), Bitmap.Config.ARGB_8888);
                new Canvas(small).drawBitmap(source, null, new Rect(0, 0, small.getWidth(), small.getHeight()), new Paint(Paint.FILTER_BITMAP_FLAG));
                source.recycle();
                Utilities.stackBlurBitmap(small, Math.max(1, Math.round(imageBlur * 24)));
                source = small;
            }
            final float scale = Math.max((float) width / source.getWidth(), (float) height / source.getHeight());
            final int w = Math.round(source.getWidth() * scale), h = Math.round(source.getHeight() * scale);
            final int x = (width - w) / 2, y = (height - h) / 2;
            canvas.drawBitmap(source, null, new Rect(x, y, x + w, y + h), new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG));
            source.recycle();
            canvas.drawColor(ColorUtils.setAlphaComponent(Color.BLACK, Math.round(255 * ThemeColorMath.clamp(imageDim))));
            return true;
        } catch (Throwable e) {
            FileLog.e(e);
            return false;
        }
    }

    /** The same drawables as the app itself uses for such themes. */
    private void drawColors(Canvas canvas, int width, int height) {
        final Drawable drawable = colors.length == 1 ?
            new ColorDrawable(ThemeColorMath.opaque(colors[0])) :
            new MotionBackgroundDrawable(color(0), color(1), color(2), color(3), rotation, true);
        drawable.setBounds(0, 0, width, height);
        drawable.draw(canvas);
    }

    public int color(int index) {
        return index < colors.length ? ThemeColorMath.opaque(colors[index]) : 0;
    }

    private void drawPattern(Canvas canvas, int width, int height, float density) {
        final boolean dark = ThemeColorMath.isDark(averageColor());
        drawPattern(canvas, pattern, width, height, density * patternScale,
            ColorUtils.setAlphaComponent(dark ? Color.WHITE : Color.BLACK, Math.round(255 * ThemeColorMath.clamp(patternAlpha) * (dark ? 0.45f : 0.35f))));
    }

    public static void drawPattern(Canvas canvas, int pattern, int width, int height, float unit, int color) {
        if (pattern == PATTERN_NONE) {
            return;
        }
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(color);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStrokeWidth(1.4f * unit);
        final Path path = new Path();
        switch (pattern) {
            case PATTERN_DOTS: {
                final float step = 18 * unit;
                int row = 0;
                for (float y = step / 2; y < height + step; y += step, ++row) {
                    for (float x = row % 2 == 0 ? step / 2 : step; x < width + step; x += step) {
                        path.addCircle(x, y, 2 * unit, Path.Direction.CW);
                    }
                }
                break;
            }
            case PATTERN_GRID: {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(unit);
                final float step = 24 * unit;
                for (float x = step / 2; x < width; x += step) {
                    path.moveTo(x, 0);
                    path.lineTo(x, height);
                }
                for (float y = step / 2; y < height; y += step) {
                    path.moveTo(0, y);
                    path.lineTo(width, y);
                }
                break;
            }
            case PATTERN_LINES: {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(3 * unit);
                final float step = 20 * unit;
                for (float x = -height; x < width; x += step) {
                    path.moveTo(x, height);
                    path.lineTo(x + height, 0);
                }
                break;
            }
            case PATTERN_WAVES: {
                paint.setStyle(Paint.Style.STROKE);
                final float step = 40 * unit, rise = 7 * unit;
                for (float y = 0; y < height + step; y += 18 * unit) {
                    path.moveTo(-step, y);
                    for (float x = -step; x < width; x += step) {
                        path.rQuadTo(step / 4, -rise, step / 2, 0);
                        path.rQuadTo(step / 4, rise, step / 2, 0);
                    }
                }
                break;
            }
            case PATTERN_ZIGZAG: {
                paint.setStyle(Paint.Style.STROKE);
                final float step = 14 * unit;
                for (float y = 0; y < height + step; y += 18 * unit) {
                    path.moveTo(-step, y);
                    boolean up = true;
                    for (float x = 0; x < width + step; x += step, up = !up) {
                        path.lineTo(x, up ? y - 8 * unit : y);
                    }
                }
                break;
            }
            case PATTERN_RINGS: {
                paint.setStyle(Paint.Style.STROKE);
                final float step = 44 * unit;
                int row = 0;
                for (float y = 0; y < height + step; y += step / 2, ++row) {
                    for (float x = row % 2 == 0 ? 0 : step / 2; x < width + step; x += step) {
                        path.addCircle(x, y, 8 * unit, Path.Direction.CW);
                        path.addCircle(x, y, 14 * unit, Path.Direction.CW);
                    }
                }
                break;
            }
            case PATTERN_HEXAGONS: {
                paint.setStyle(Paint.Style.STROKE);
                final float side = 16 * unit, w = (float) Math.sqrt(3) * side;
                int row = 0;
                for (float y = 0; y < height + 2 * side; y += 1.5f * side, ++row) {
                    for (float x = row % 2 == 0 ? 0 : w / 2; x < width + w; x += w) {
                        // three sides of a cell: the others belong to its neighbours
                        path.moveTo(x - w / 2, y + side / 2);
                        path.lineTo(x - w / 2, y - side / 2);
                        path.lineTo(x, y - side);
                        path.lineTo(x + w / 2, y - side / 2);
                    }
                }
                break;
            }
            case PATTERN_PLUSES: {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.8f * unit);
                final float step = 26 * unit, arm = 4 * unit;
                int row = 0;
                for (float y = step / 2; y < height + step; y += step, ++row) {
                    for (float x = row % 2 == 0 ? step / 2 : step; x < width + step; x += step) {
                        path.moveTo(x - arm, y);
                        path.lineTo(x + arm, y);
                        path.moveTo(x, y - arm);
                        path.lineTo(x, y + arm);
                    }
                }
                break;
            }
            case PATTERN_STARS:
            case PATTERN_HEARTS: {
                final float step = 38 * unit;
                int row = 0;
                for (float y = step / 2; y < height + step; y += step, ++row) {
                    int column = 0;
                    for (float x = row % 2 == 0 ? step / 2 : step; x < width + step; x += step, ++column) {
                        final float size = ((row + column) % 3 == 0 ? 8 : 5) * unit;
                        final float angle = ((row * 7 + column * 5) % 5 - 2) * 12;
                        canvas.save();
                        canvas.rotate(angle, x, y);
                        path.rewind();
                        if (pattern == PATTERN_STARS) {
                            star(path, x, y, size);
                        } else {
                            heart(path, x, y, size);
                        }
                        canvas.drawPath(path, paint);
                        canvas.restore();
                    }
                }
                return;
            }
            case PATTERN_CONFETTI: {
                // the same places every time: the saved picture must look like the preview
                final Random random = new Random(7);
                final float step = 22 * unit;
                for (float y = 0; y < height + step; y += step) {
                    for (float x = 0; x < width + step; x += step) {
                        final float cx = x + (random.nextFloat() - 0.5f) * step * 0.8f, cy = y + (random.nextFloat() - 0.5f) * step * 0.8f;
                        final float size = (2 + random.nextFloat() * 2) * unit;
                        canvas.save();
                        canvas.rotate(random.nextFloat() * 180, cx, cy);
                        final int kind = random.nextInt(3);
                        if (kind == 0) {
                            canvas.drawCircle(cx, cy, size * 0.8f, paint);
                        } else if (kind == 1) {
                            canvas.drawRect(cx - size, cy - size * 0.5f, cx + size, cy + size * 0.5f, paint);
                        } else {
                            canvas.drawLine(cx - size, cy, cx + size, cy, paint);
                        }
                        canvas.restore();
                    }
                }
                return;
            }
        }
        canvas.drawPath(path, paint);
    }

    private static void star(Path path, float cx, float cy, float radius) {
        for (int i = 0; i < 10; ++i) {
            final double angle = Math.PI * i / 5 - Math.PI / 2;
            final float r = i % 2 == 0 ? radius : radius * 0.45f;
            final float x = cx + (float) Math.cos(angle) * r, y = cy + (float) Math.sin(angle) * r;
            if (i == 0) {
                path.moveTo(x, y);
            } else {
                path.lineTo(x, y);
            }
        }
        path.close();
    }

    private static void heart(Path path, float cx, float cy, float size) {
        path.moveTo(cx, cy + size);
        path.cubicTo(cx - size * 1.6f, cy - size * 0.1f, cx - size * 0.8f, cy - size * 1.2f, cx, cy - size * 0.4f);
        path.cubicTo(cx + size * 0.8f, cy - size * 1.2f, cx + size * 1.6f, cy - size * 0.1f, cx, cy + size);
        path.close();
    }
}
