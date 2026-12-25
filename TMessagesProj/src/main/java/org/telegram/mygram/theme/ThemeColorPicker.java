package org.telegram.mygram.theme;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.RectF;
import android.graphics.Shader;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;

import java.util.LinkedHashSet;

/** Takes the place of the panel of the editor, so the preview is seen all the time while a color is being chosen. */
public class ThemeColorPicker extends LinearLayout {

    public interface Delegate {
        void onColorChanged(int color);

        void onReset();

        void onHexClick(int color);

        void onClose(boolean save);
    }

    private final Delegate delegate;
    private final Spectrum spectrum;
    private final Swatch swatch;
    private final TextView hexView;
    private final LinearLayout shades;
    private final int initialColor;

    private final float[] hsv = new float[3];
    private int alpha;

    /** @param palette colors to choose from: of the theme and the recent ones */
    public ThemeColorPicker(Context context, String title, int color, boolean withAlpha, boolean canReset, int[] palette, Delegate delegate) {
        super(context);
        this.delegate = delegate;
        initialColor = color;
        setOrientation(VERTICAL);
        setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite));
        setClickable(true); // do not let touches through to the panel

        final LinearLayout header = new LinearLayout(context);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(button(R.drawable.ic_ab_close, R.string.Cancel, v -> delegate.onClose(false)), LayoutHelper.createLinear(48, 48));
        final TextView titleView = new TextView(context);
        titleView.setText(title);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
        titleView.setTypeface(AndroidUtilities.bold());
        titleView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        titleView.setMaxLines(2);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        header.addView(titleView, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f, 4, 0, 4, 0));
        if (canReset) {
            header.addView(button(R.drawable.msg_reset, R.string.MyGramThemeReset, v -> delegate.onReset()), LayoutHelper.createLinear(48, 48));
        }
        final ImageView done = button(R.drawable.ic_ab_done, R.string.Done, v -> delegate.onClose(true));
        done.setColorFilter(Theme.getColor(Theme.key_windowBackgroundWhiteBlueHeader), PorterDuff.Mode.SRC_IN);
        header.addView(done, LayoutHelper.createLinear(48, 48));
        addView(header, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 48));

        spectrum = new Spectrum(context, withAlpha);
        addView(spectrum, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 0, 1f, 0, 0, 0, 0));

        final LinearLayout info = new LinearLayout(context);
        info.setGravity(Gravity.CENTER_VERTICAL);
        swatch = new Swatch(context);
        info.addView(swatch, LayoutHelper.createLinear(76, 32));
        hexView = new TextView(context);
        hexView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
        hexView.setTypeface(AndroidUtilities.getTypeface(AndroidUtilities.TYPEFACE_ROBOTO_MONO));
        hexView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        hexView.setGravity(Gravity.CENTER);
        hexView.setPadding(dp(12), 0, dp(12), 0);
        hexView.setBackground(Theme.createSimpleSelectorRoundRectDrawable(dp(10), Theme.getColor(Theme.key_windowBackgroundGray), Theme.getColor(Theme.key_listSelector)));
        hexView.setContentDescription("HEX");
        hexView.setOnClickListener(v -> delegate.onHexClick(getColor()));
        info.addView(hexView, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, 32, 0f, 10, 0, 10, 0));
        shades = new LinearLayout(context);
        info.addView(scroll(shades), LayoutHelper.createLinear(0, 36, 1f));
        addView(info, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 36, 14, 6, 0, 4));

        final LinearLayout paletteView = new LinearLayout(context);
        paletteView.setPadding(dp(12), 0, dp(12), 0);
        for (int item : palette) {
            paletteView.addView(circle(item), LayoutHelper.createLinear(36, 36, 0f, 1, 0, 1, 0));
        }
        addView(scroll(paletteView), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 36, 0, 2, 0, 8));

        set(color);
        update();
    }

    private HorizontalScrollView scroll(View content) {
        final HorizontalScrollView scroll = new HorizontalScrollView(getContext());
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setHorizontalFadingEdgeEnabled(true);
        scroll.setFadingEdgeLength(dp(16));
        scroll.addView(content);
        return scroll;
    }

    private ImageView button(int icon, int description, OnClickListener listener) {
        final ImageView view = new ImageView(getContext());
        view.setImageResource(icon);
        view.setScaleType(ImageView.ScaleType.CENTER);
        view.setColorFilter(Theme.getColor(Theme.key_windowBackgroundWhiteGrayIcon), PorterDuff.Mode.SRC_IN);
        view.setBackground(Theme.createSelectorDrawable(Theme.getColor(Theme.key_listSelector), 1));
        view.setContentDescription(getString(description));
        view.setOnClickListener(listener);
        return view;
    }

    private View circle(int color) {
        final ThemeViews.Circle view = new ThemeViews.Circle(getContext(), color, 13);
        view.setOnClickListener(v -> {
            // the transparency is chosen separately
            set(ColorUtils.setAlphaComponent(color, spectrum.withAlpha ? alpha : 255));
            changed();
        });
        return view;
    }

    private void set(int color) {
        final float hue = hsv[0], saturation = hsv[1];
        Color.colorToHSV(color, hsv);
        // gray has no hue and black has no saturation: keep the thumbs where they were
        if (hsv[1] == 0 || hsv[2] == 0) {
            hsv[0] = hue;
        }
        if (hsv[2] == 0) {
            hsv[1] = saturation;
        }
        alpha = spectrum.withAlpha ? Color.alpha(color) : 255;
    }

    public void setColor(int color) {
        set(color);
        changed();
    }

    public int getInitialColor() {
        return initialColor;
    }

    public int getColor() {
        return Color.HSVToColor(alpha, hsv);
    }

    private void changed() {
        update();
        delegate.onColorChanged(getColor());
    }

    private void update() {
        final int color = getColor();
        spectrum.invalidate();
        swatch.invalidate();
        hexView.setText(ThemeColorMath.toHex(color));
        if (!spectrum.touched) {
            updateShades(color);
        }
    }

    private void updateShades(int color) {
        final LinkedHashSet<Integer> colors = new LinkedHashSet<>();
        final float[] hsl = ThemeColorMath.toHsl(color);
        for (float shift : new float[]{0.3f, 0.15f, -0.12f, -0.24f}) {
            colors.add(ThemeColorMath.hsl(hsl[0], hsl[1], hsl[2] + shift));
        }
        if (hsl[1] > 0.05f) {
            for (float turn : new float[]{-30, 30, 180, 120, -120}) {
                colors.add(ThemeColorMath.hsl(hsl[0] + turn, hsl[1], hsl[2]));
            }
        }
        shades.removeAllViews();
        for (int shade : colors) {
            shades.addView(circle(shade), LayoutHelper.createLinear(34, 36));
        }
    }

    /** The color before and after. A tap returns the old one. */
    private class Swatch extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();

        Swatch(Context context) {
            super(context);
            setContentDescription(getString(R.string.MyGramThemeColorBefore));
            setOnClickListener(v -> setColor(initialColor));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            rect.set(0, 0, getWidth(), getHeight());
            for (int i = 0; i < 2; ++i) {
                canvas.save();
                canvas.clipRect(i * getWidth() / 2f, 0, (i + 1) * getWidth() / 2f, getHeight());
                final int color = i == 0 ? initialColor : getColor();
                if (Color.alpha(color) < 255) {
                    paint.setColor(0xffb8b8b8);
                    canvas.drawRoundRect(rect, dp(10), dp(10), paint);
                }
                paint.setColor(color);
                canvas.drawRoundRect(rect, dp(10), dp(10), paint);
                canvas.restore();
            }
            ThemeViews.drawEdge(canvas, rect, dp(10));
        }
    }

    /** Saturation and brightness, hue, transparency. */
    private class Spectrum extends View {
        final boolean withAlpha;
        boolean touched;

        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF square = new RectF(), hueBar = new RectF(), alphaBar = new RectF();
        private RectF active;
        private Shader saturationShader, brightnessShader, hueShader;

        Spectrum(Context context, boolean withAlpha) {
            super(context);
            this.withAlpha = withAlpha;
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            final float left = dp(16), right = w - dp(16), bar = dp(20), gap = dp(12);
            float bottom = h - dp(4);
            if (withAlpha) {
                alphaBar.set(left, bottom - bar, right, bottom);
                bottom -= bar + gap;
            }
            hueBar.set(left, bottom - bar, right, bottom);
            bottom -= bar + gap;
            square.set(left, dp(13), right, Math.max(dp(10), bottom));
            saturationShader = new LinearGradient(left, 0, right, 0, 0xffffffff, 0x00ffffff, Shader.TileMode.CLAMP);
            brightnessShader = new LinearGradient(0, square.top, 0, square.bottom, 0x00000000, 0xff000000, Shader.TileMode.CLAMP);
            final int[] hues = new int[13];
            for (int i = 0; i < hues.length; ++i) {
                hues[i] = Color.HSVToColor(new float[]{i * 30f % 360, 1, 1});
            }
            hueShader = new LinearGradient(left + bar / 2, 0, right - bar / 2, 0, hues, null, Shader.TileMode.CLAMP);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            final int pure = Color.HSVToColor(new float[]{hsv[0], 1, 1}), opaque = Color.HSVToColor(hsv);
            rounded(canvas, square, dp(14), null, pure);
            rounded(canvas, square, dp(14), saturationShader, Color.WHITE);
            rounded(canvas, square, dp(14), brightnessShader, Color.WHITE);
            rounded(canvas, hueBar, hueBar.height() / 2, hueShader, Color.WHITE);
            thumb(canvas, square.left + hsv[1] * square.width(), square.top + (1 - hsv[2]) * square.height(), opaque);
            thumb(canvas, barX(hueBar, hsv[0] / 360), hueBar.centerY(), pure);
            if (withAlpha) {
                rounded(canvas, alphaBar, alphaBar.height() / 2, null, 0xffb8b8b8);
                rounded(canvas, alphaBar, alphaBar.height() / 2,
                    new LinearGradient(alphaBar.left, 0, alphaBar.right, 0, opaque & 0xffffff, opaque, Shader.TileMode.CLAMP), Color.WHITE);
                thumb(canvas, barX(alphaBar, alpha / 255f), alphaBar.centerY(), opaque);
            }
        }

        private float barX(RectF bar, float value) {
            return bar.left + bar.height() / 2 + value * (bar.width() - bar.height());
        }

        private void rounded(Canvas canvas, RectF rect, float radius, Shader shader, int color) {
            paint.setShader(shader);
            paint.setColor(color);
            canvas.drawRoundRect(rect, radius, radius, paint);
            paint.setShader(null);
        }

        private void thumb(Canvas canvas, float x, float y, int color) {
            paint.setShader(null);
            paint.setColor(0x40000000);
            canvas.drawCircle(x, y, dp(14), paint);
            paint.setColor(Color.WHITE);
            canvas.drawCircle(x, y, dp(13), paint);
            paint.setColor(color);
            canvas.drawCircle(x, y, dp(10), paint);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            final float x = event.getX(), y = event.getY();
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    active = y < (square.bottom + hueBar.top) / 2 ? square : !withAlpha || y < (hueBar.bottom + alphaBar.top) / 2 ? hueBar : alphaBar;
                    touched = true;
                    getParent().requestDisallowInterceptTouchEvent(true);
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                    move(x, y);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    move(x, y);
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    touched = false;
                    update();
                    return true;
            }
            return super.onTouchEvent(event);
        }

        private void move(float x, float y) {
            if (active == square) {
                hsv[1] = ThemeColorMath.clamp((x - square.left) / square.width());
                hsv[2] = 1 - ThemeColorMath.clamp((y - square.top) / square.height());
            } else {
                final float value = ThemeColorMath.clamp((x - active.left - active.height() / 2) / (active.width() - active.height()));
                if (active == hueBar) {
                    hsv[0] = Math.min(359.9f, value * 360);
                    if (hsv[1] == 0 || hsv[2] == 0) {
                        // otherwise nothing changes for white, gray and black, and the bar looks broken
                        hsv[1] = Math.max(hsv[1], 0.6f);
                        hsv[2] = Math.max(hsv[2], 0.8f);
                    }
                } else {
                    alpha = Math.round(value * 255);
                }
            }
            changed();
        }
    }
}
