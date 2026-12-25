package org.telegram.mygram.theme;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.Layout;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.style.CharacterStyle;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.utils.wallpaper.drawable.MotionBackgroundDrawable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;

/**
 * Three screens of the app painted with the colors of a {@link ThemeDraft}: a chat, the list of chats and settings.
 * A tap on anything tells which {@link ThemeRole} paints it. Drawn by hand, because the cells of the app take
 * their colors from the applied theme and need an account.
 */
public class ThemePreviewView extends View {

    public static final int PAGE_CHAT = 0, PAGE_DIALOGS = 1, PAGE_SETTINGS = 2;
    public static final int PAGES_COUNT = 3;

    public interface Delegate {
        void onRoleClick(ThemeRole role);

        void onWallpaperClick();

        void onPageChanged(int page);
    }

    private static class Target {
        final RectF rect;
        final float radius;
        /** null: the background of the chat */
        final ThemeRole role;

        Target(RectF rect, float radius, ThemeRole role) {
            this.rect = rect;
            this.radius = radius;
            this.role = role;
        }
    }

    private static final float SCALE = 0.86f;

    private final Delegate delegate;
    private ThemeDraft draft;

    private int page;
    /** The page in the center; between two pages while they are being moved. */
    private float position;
    private ValueAnimator animator;
    @SuppressWarnings("unchecked")
    private final ArrayList<Target>[] targets = new ArrayList[]{new ArrayList<>(), new ArrayList<>(), new ArrayList<>()};
    private ArrayList<Target> pageTargets = targets[0];
    private ThemeRole selected;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bubblePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bitmapPaint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private final float[] radii = new float[8];
    private final HashMap<Integer, Drawable> icons = new HashMap<>();
    private final HashMap<String, StaticLayout> layouts = new HashMap<>();
    private final int touchSlop;

    public ThemePreviewView(Context context, ThemeDraft draft, int page, Delegate delegate) {
        super(context);
        this.delegate = delegate;
        this.draft = draft;
        this.page = page;
        position = page;
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        strokePaint.setStyle(Paint.Style.STROKE);
        setContentDescription(LocaleController.getString(R.string.MyGramThemePreview));
    }

    public void setDraft(ThemeDraft draft) {
        this.draft = draft;
        update();
    }

    /** The draft has changed. */
    public void update() {
        requestWallpaper();
        invalidate();
    }

    public int getPage() {
        return page;
    }

    public void setPage(int newPage) {
        newPage = Math.max(0, Math.min(PAGES_COUNT - 1, newPage));
        final boolean changed = newPage != page;
        page = newPage;
        if (animator != null) {
            animator.cancel();
        }
        animator = ValueAnimator.ofFloat(position, page);
        animator.addUpdateListener(a -> {
            position = (float) a.getAnimatedValue();
            invalidate();
        });
        animator.setDuration(280);
        animator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
        animator.start();
        if (changed) {
            delegate.onPageChanged(page);
        }
    }

    /** Shows the page that has something of this color. */
    public void showRole(ThemeRole role) {
        selected = role;
        invalidate();
        if (role == null || role == ThemeRole.ACCENT || hasTarget(page, role)) {
            return;
        }
        for (int i = 0; i < PAGES_COUNT; ++i) {
            if (hasTarget(i, role)) {
                setPage(i);
                return;
            }
        }
    }

    private boolean hasTarget(int inPage, ThemeRole role) {
        if (targets[inPage].isEmpty() && getWidth() > 0) {
            // the page has not been shown yet: draw it nowhere to find out what it has
            final Bitmap bitmap = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888);
            drawPage(new Canvas(bitmap), inPage);
            bitmap.recycle();
        }
        for (Target target : targets[inPage]) {
            if (target.role == role) {
                return true;
            }
        }
        return false;
    }

    // chat background

    private Bitmap wallpaper;
    private String wallpaperKey;
    private String loadingKey;

    private void requestWallpaper() {
        final int width = getMeasuredWidth(), height = getMeasuredHeight();
        if (width <= 0 || height <= 0 || loadingKey != null) {
            return;
        }
        final String key = width + "x" + height + draft.wallpaper.cacheKey();
        if (key.equals(wallpaperKey)) {
            return;
        }
        loadingKey = key;
        final ThemeWallpaper copy = draft.wallpaper.copy();
        Utilities.globalQueue.postRunnable(() -> {
            final Bitmap bitmap = renderWallpaper(copy, width, height);
            AndroidUtilities.runOnUIThread(() -> {
                loadingKey = null;
                wallpaperKey = key;
                wallpaper = bitmap;
                invalidate();
                requestWallpaper(); // it could have changed again
            });
        });
    }

    private static Bitmap renderWallpaper(ThemeWallpaper wallpaper, int width, int height) {
        final float density = AndroidUtilities.density * SCALE;
        final float ratio = (float) Math.max(AndroidUtilities.displaySize.x, AndroidUtilities.displaySize.y) / Math.max(1, Math.min(AndroidUtilities.displaySize.x, AndroidUtilities.displaySize.y));
        final int screenHeight = Math.round(width * ratio);
        if (wallpaper.image == null || screenHeight <= height) {
            return wallpaper.render(width, height, density);
        }
        // a photo fills the tall screen: show the middle of it as large as it will be in a chat
        final Bitmap screen = wallpaper.render(width, screenHeight, density);
        final Bitmap result = Bitmap.createBitmap(screen, 0, (screenHeight - height) / 2, width, height);
        screen.recycle();
        return result;
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w != oldw) {
            layouts.clear();
        }
        requestWallpaper();
    }

    // touches

    private float downX, downY, downPosition;
    private boolean dragging;
    private VelocityTracker velocityTracker;

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        final float step = getWidth() + dp(12);
        if (velocityTracker == null) {
            velocityTracker = VelocityTracker.obtain();
        }
        velocityTracker.addMovement(event);
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getX();
                downY = event.getY();
                downPosition = position;
                dragging = false;
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!dragging && Math.abs(event.getX() - downX) > touchSlop && Math.abs(event.getX() - downX) > Math.abs(event.getY() - downY)) {
                    dragging = true;
                    downX = event.getX();
                    if (animator != null) {
                        animator.cancel();
                    }
                    downPosition = position;
                    getParent().requestDisallowInterceptTouchEvent(true);
                }
                if (dragging) {
                    position = downPosition - (event.getX() - downX) / step;
                    // it is harder to pull beyond the first and the last pages
                    if (position < 0) {
                        position *= 0.3f;
                    } else if (position > PAGES_COUNT - 1) {
                        position = PAGES_COUNT - 1 + (position - PAGES_COUNT + 1) * 0.3f;
                    }
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (dragging) {
                    velocityTracker.computeCurrentVelocity(1000);
                    final float velocity = velocityTracker.getXVelocity();
                    int target = Math.round(position);
                    if (Math.abs(velocity) > dp(400)) {
                        target = velocity < 0 ? (int) Math.ceil(position) : (int) Math.floor(position);
                    }
                    setPage(Math.max(page - 1, Math.min(page + 1, target)));
                } else if (event.getActionMasked() == MotionEvent.ACTION_UP && Math.abs(event.getY() - downY) <= touchSlop) {
                    performClick();
                    click(event.getX(), event.getY());
                }
                dragging = false;
                velocityTracker.recycle();
                velocityTracker = null;
                return true;
        }
        return super.onTouchEvent(event);
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    private void click(float x, float y) {
        final ArrayList<Target> list = targets[page];
        // the smallest things are the last; give them some space for a finger
        for (int extra = 0; extra <= dp(6); extra += dp(6)) {
            Target best = null;
            for (int i = list.size() - 1; i >= 0; --i) {
                final Target target = list.get(i);
                if (x >= target.rect.left - extra && x <= target.rect.right + extra && y >= target.rect.top - extra && y <= target.rect.bottom + extra) {
                    best = target;
                    break;
                }
            }
            if (best != null && (extra > 0 || best.role != null)) {
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                if (best.role == null) {
                    delegate.onWallpaperClick();
                } else {
                    delegate.onRoleClick(best.role);
                }
                return;
            }
        }
    }

    // drawing

    private float u(float dp) {
        return dp * AndroidUtilities.density * SCALE;
    }

    private int color(ThemeRole role) {
        return draft.getColor(role);
    }

    private int color(int key) {
        return draft.getColor(key);
    }

    private void target(float left, float top, float right, float bottom, float radius, ThemeRole role) {
        pageTargets.add(new Target(new RectF(left, top, right, bottom), radius, role));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        final float step = getWidth() + dp(12);
        for (int i = 0; i < PAGES_COUNT; ++i) {
            final float x = (i - position) * step;
            if (Math.abs(x) >= getWidth()) {
                continue;
            }
            canvas.save();
            canvas.translate(x, 0);
            path.rewind();
            path.addRoundRect(0, 0, getWidth(), getHeight(), dp(18), dp(18), Path.Direction.CW);
            canvas.clipPath(path);
            drawPage(canvas, i);
            drawSelection(canvas, i);
            canvas.restore();
            // the edge: the preview may have the same color as the screen around it
            strokePaint.setColor(Theme.multAlpha(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText), 0.12f));
            strokePaint.setStrokeWidth(dp(1));
            canvas.drawRoundRect(x + dp(0.5f), dp(0.5f), x + getWidth() - dp(0.5f), getHeight() - dp(0.5f), dp(18), dp(18), strokePaint);
        }
    }

    private void drawPage(Canvas canvas, int index) {
        pageTargets = targets[index];
        pageTargets.clear();
        if (index == PAGE_CHAT) {
            drawChat(canvas);
        } else if (index == PAGE_DIALOGS) {
            drawDialogs(canvas);
        } else {
            drawSettings(canvas);
        }
    }

    /** Dashes around everything painted with the color being edited. */
    private void drawSelection(Canvas canvas, int index) {
        if (selected == null) {
            return;
        }
        for (Target target : targets[index]) {
            if (target.role != selected || target.rect.width() > getWidth() * 0.95f && target.rect.height() > getHeight() * 0.5f) {
                continue;
            }
            rect.set(target.rect);
            rect.inset(-dp(2), -dp(2));
            for (int i = 0; i < 2; ++i) {
                strokePaint.setStrokeWidth(dp(i == 0 ? 3 : 1.4f));
                strokePaint.setColor(i == 0 ? 0x80000000 : Color.WHITE);
                canvas.drawRoundRect(rect, target.radius + dp(2), target.radius + dp(2), strokePaint);
            }
        }
    }

    private void fill(Canvas canvas, float left, float top, float right, float bottom, float radius, int color) {
        paint.setShader(null);
        paint.setColor(color);
        canvas.drawRoundRect(left, top, right, bottom, radius, radius, paint);
    }

    private void circle(Canvas canvas, float cx, float cy, float radius, int color) {
        paint.setShader(null);
        paint.setColor(color);
        canvas.drawCircle(cx, cy, radius, paint);
    }

    private void icon(Canvas canvas, int res, float cx, float cy, float size, int color) {
        Drawable drawable = icons.get(res);
        if (drawable == null) {
            drawable = getContext().getResources().getDrawable(res).mutate();
            icons.put(res, drawable);
        }
        drawable.setColorFilter(new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN));
        drawable.setBounds(Math.round(cx - size / 2), Math.round(cy - size / 2), Math.round(cx + size / 2), Math.round(cy + size / 2));
        drawable.draw(canvas);
    }

    /** Color of a link changes without a new layout. */
    private static class LinkSpan extends CharacterStyle {
        int color;

        @Override
        public void updateDrawState(TextPaint paint) {
            paint.setColor(color);
        }
    }

    private final LinkSpan linkSpan = new LinkSpan();

    private StaticLayout layout(CharSequence text, float size, boolean bold, float width, int maxLines) {
        final String key = text + "/" + size + bold + width + maxLines;
        StaticLayout layout = layouts.get(key);
        if (layout == null) {
            if (layouts.size() > 120) {
                layouts.clear();
            }
            final TextPaint textPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
            textPaint.setTextSize(u(size));
            textPaint.setTypeface(bold ? AndroidUtilities.bold() : Typeface.DEFAULT);
            if (maxLines == 1) {
                text = TextUtils.ellipsize(text, textPaint, width, TextUtils.TruncateAt.END);
            }
            layout = new StaticLayout(text, textPaint, Math.max(1, (int) Math.ceil(width)), Layout.Alignment.ALIGN_NORMAL, 1f, 0, false);
            layouts.put(key, layout);
        }
        return layout;
    }

    private static float lineWidth(StaticLayout layout) {
        float result = 0;
        for (int i = 0; i < layout.getLineCount(); ++i) {
            result = Math.max(result, layout.getLineWidth(i));
        }
        return result;
    }

    private void text(Canvas canvas, StaticLayout layout, float x, float y, int color) {
        layout.getPaint().setColor(color);
        canvas.save();
        canvas.translate(x, y);
        layout.draw(canvas);
        canvas.restore();
    }

    /** One line; cy is its center. Returns its width. */
    private float line(Canvas canvas, CharSequence text, float size, boolean bold, float x, float cy, float maxWidth, int color, ThemeRole role) {
        final StaticLayout layout = layout(text, size, bold, maxWidth, 1);
        final float width = lineWidth(layout);
        text(canvas, layout, x, cy - layout.getHeight() / 2f, color);
        if (role != null) {
            target(x, cy - layout.getHeight() / 2f, x + width, cy + layout.getHeight() / 2f, u(4), role);
        }
        return width;
    }

    private float lineRight(Canvas canvas, CharSequence text, float size, boolean bold, float right, float cy, int color, ThemeRole role) {
        final float width = lineWidth(layout(text, size, bold, getWidth(), 1));
        return line(canvas, text, size, bold, right - width, cy, getWidth(), color, role);
    }

    private static String string(int res) {
        return LocaleController.getString(res);
    }

    private void avatar(Canvas canvas, float cx, float cy, float radius, int number, String letter) {
        paint.setColor(Color.WHITE);
        paint.setShader(new LinearGradient(0, cy - radius, 0, cy + radius,
            color(Theme.keys_avatar_background[number]), color(Theme.keys_avatar_background2[number]), Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, radius, paint);
        paint.setShader(null);
        final StaticLayout layout = layout(letter, radius / u(1) * 0.85f, true, radius * 2, 1);
        text(canvas, layout, cx - lineWidth(layout) / 2, cy - layout.getHeight() / 2f, color(Theme.key_avatar_text));
    }

    /** Returns the bottom of the header. */
    private float header(Canvas canvas, boolean chat, String title) {
        final float width = getWidth(), height = u(56), cy = height / 2;
        fill(canvas, 0, 0, width, height, 0, color(ThemeRole.HEADER));
        target(0, 0, width, height, 0, ThemeRole.HEADER);
        final int textColor = color(ThemeRole.HEADER_TEXT);
        icon(canvas, R.drawable.ic_ab_other, width - u(26), cy, u(24), color(Theme.key_actionBarDefaultIcon));
        if (chat) {
            icon(canvas, R.drawable.ic_ab_back, u(26), cy, u(24), color(Theme.key_actionBarDefaultIcon));
            avatar(canvas, u(70), cy, u(20), 5, string(R.string.MyGramThemeSampleName).substring(0, 1));
            line(canvas, title, 17, true, u(100), cy - u(10), width - u(160), textColor, ThemeRole.HEADER_TEXT);
            line(canvas, string(R.string.Online), 14, false, u(100), cy + u(11), width - u(160), color(Theme.key_actionBarDefaultSubtitle), null);
        } else {
            line(canvas, title, 20, true, u(20), cy, width - u(120), textColor, ThemeRole.HEADER_TEXT);
            icon(canvas, R.drawable.outline_header_search, width - u(70), cy, u(24), color(Theme.key_actionBarDefaultIcon));
        }
        return height;
    }

    // chat

    private void drawChat(Canvas canvas) {
        final float width = getWidth(), height = getHeight();
        if (wallpaper != null) {
            rect.set(0, 0, width, height);
            canvas.drawBitmap(wallpaper, null, rect, bitmapPaint);
        } else {
            canvas.drawColor(ThemeColorMath.opaque(draft.wallpaper.averageColor()));
        }
        target(0, 0, width, height, 0, null);
        updateBubbleShader(height);

        final float panelHeight = u(56);
        float bottom = height - panelHeight - u(6);
        final float top = u(56);
        canvas.save();
        canvas.clipRect(0, top, width, height);
        // from the last message to the first one, as many as fit
        bottom = outText(canvas, bottom, string(R.string.MyGramThemeSampleOut2), "12:47", false);
        bottom = voice(canvas, bottom - u(8), false, "12:46");
        // the date must be seen even in a small preview
        bottom = serviceText(canvas, bottom - u(9), string(R.string.MyGramThemeSampleToday));
        bottom = outText(canvas, bottom - u(9), string(R.string.MyGramThemeSampleOut1), "21:12", true);
        bottom = inText(canvas, bottom - u(8), string(R.string.MyGramThemeSampleIn1), "21:10");
        if (bottom > top) {
            bottom = voice(canvas, bottom - u(8), true, "21:08");
        }
        if (bottom > top) {
            bottom = inText(canvas, bottom - u(8), string(R.string.MyGramThemeSampleIn2), "21:05");
        }
        if (bottom > top) {
            bottom = outText(canvas, bottom - u(8), string(R.string.MyGramThemeSampleOut3), "21:02", false);
        }
        if (bottom > top) {
            bottom = serviceText(canvas, bottom - u(10), string(R.string.MyGramThemeSampleYesterday));
        }
        if (bottom > top) {
            bottom = inText(canvas, bottom - u(10), string(R.string.MyGramThemeSampleMessage4), "18:33");
        }
        if (bottom > top) {
            bottom = outText(canvas, bottom - u(8), string(R.string.MyGramThemeSampleMessage5), "18:30", false);
        }
        if (bottom > top) {
            inText(canvas, bottom - u(8), string(R.string.MyGramThemeSampleMessage2), "18:24");
        }
        canvas.restore();
        // what is behind the header can not be clicked
        for (int i = pageTargets.size() - 1; i > 0; --i) {
            final RectF r = pageTargets.get(i).rect;
            if (r.bottom <= top + u(8)) {
                pageTargets.remove(i);
            } else {
                r.top = Math.max(r.top, top);
            }
        }

        header(canvas, true, string(R.string.MyGramThemeSampleName));
        drawInputPanel(canvas, height - panelHeight, height);
    }

    private void drawInputPanel(Canvas canvas, float top, float bottom) {
        final float width = getWidth(), cy = (top + bottom) / 2 - u(2), r = u(22);
        final int panel = color(ThemeRole.PANEL), icons = color(ThemeRole.PANEL_ICONS);
        final float right = width - u(8) - 2 * r - u(8);
        fill(canvas, u(8), cy - r, right, cy + r, r, panel);
        target(u(8), cy - r, right, cy + r, r, ThemeRole.PANEL);
        icon(canvas, R.drawable.input_smile, u(32), cy, u(24), icons);
        target(u(20), cy - u(12), u(44), cy + u(12), u(12), ThemeRole.PANEL_ICONS);
        line(canvas, string(R.string.MyGramThemeSampleInput), 16, false, u(54), cy, right - u(100), color(ThemeRole.PANEL_TEXT), ThemeRole.PANEL_TEXT);
        icon(canvas, R.drawable.input_attach, right - u(24), cy, u(24), icons);
        target(right - u(36), cy - u(12), right - u(12), cy + u(12), u(12), ThemeRole.PANEL_ICONS);
        final float cx = width - u(8) - r;
        circle(canvas, cx, cy, r, color(ThemeRole.SEND));
        icon(canvas, R.drawable.input_mic, cx, cy, u(24), ThemeColorMath.textOn(color(ThemeRole.SEND)));
        target(cx - r, cy - r, cx + r, cy + r, r, ThemeRole.SEND);
    }

    private String shaderKey;
    private MotionBackgroundDrawable bubbleGradient;

    private void updateBubbleShader(float height) {
        final int[] colors = draft.getOutColors();
        final String key = Arrays.toString(colors) + draft.animatedBubbles + height + "/" + getWidth();
        if (key.equals(shaderKey)) {
            return;
        }
        shaderKey = key;
        if (colors.length == 1) {
            bubblePaint.setShader(null);
            bubblePaint.setColor(colors[0]);
            return;
        }
        bubblePaint.setColor(Color.WHITE);
        if (draft.animatedBubbles && colors.length > 2) {
            bubbleGradient = new MotionBackgroundDrawable(colors[0], colors[1], colors[2], colors.length > 3 ? colors[3] : 0, true);
            final Bitmap bitmap = bubbleGradient.getBitmap();
            final BitmapShader shader = new BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            final Matrix matrix = new Matrix();
            matrix.setScale((float) getWidth() / bitmap.getWidth(), height / bitmap.getHeight());
            shader.setLocalMatrix(matrix);
            bubblePaint.setShader(shader);
            bubblePaint.setFilterBitmap(true);
        } else {
            // as in MessageDrawable: the first color is at the bottom
            final int[] reversed = new int[colors.length];
            for (int i = 0; i < colors.length; ++i) {
                reversed[i] = colors[colors.length - 1 - i];
            }
            bubblePaint.setShader(new LinearGradient(0, 0, 0, height, reversed, null, Shader.TileMode.CLAMP));
        }
    }

    private void bubble(Canvas canvas, float left, float top, float right, float bottom, boolean out) {
        final float r = Math.min(u(draft.bubbleRadius), (bottom - top) / 2), tail = u(6);
        Arrays.fill(radii, r);
        final int corner = out ? 4 : 6;
        radii[corner] = radii[corner + 1] = 0;
        path.rewind();
        path.addRoundRect(left, top, right, bottom, radii, Path.Direction.CW);
        final float x = out ? right : left, sign = out ? 1 : -1;
        path.moveTo(x, bottom - Math.max(u(8), r * 0.6f));
        path.quadTo(x + sign * u(1), bottom - u(3), x + sign * tail, bottom);
        path.lineTo(x, bottom);
        path.close();
        final Paint bubble;
        if (out) {
            bubble = bubblePaint;
        } else {
            paint.setShader(null);
            paint.setColor(color(ThemeRole.IN_BUBBLE));
            bubble = paint;
        }
        canvas.drawPath(path, bubble);
        target(left, top, right, bottom, r, out ? ThemeRole.OUT_BUBBLE : ThemeRole.IN_BUBBLE);
    }

    private static final float SIDE = 12;

    /** All of these draw a message above the given line and return its top. */
    private float outText(Canvas canvas, float bottom, String message, String time, boolean withReply) {
        return message(canvas, bottom, message, time, true, withReply);
    }

    private float inText(Canvas canvas, float bottom, String message, String time) {
        return message(canvas, bottom, message, time, false, false);
    }

    private float message(Canvas canvas, float bottom, String message, String time, boolean out, boolean withReply) {
        final ThemeRole textRole = out ? ThemeRole.OUT_TEXT : ThemeRole.IN_TEXT, accentRole = out ? ThemeRole.OUT_ACCENT : ThemeRole.IN_ACCENT;
        final float maxWidth = getWidth() * 0.74f, padding = u(11), timeWidth = u(out ? 58 : 38);
        final StaticLayout layout = layout(withLink(message), draft.fontSize, false, maxWidth, 100);
        linkSpan.color = color(accentRole);
        final int last = layout.getLineCount() - 1;
        float width = lineWidth(layout);
        float height = layout.getHeight() + u(14);
        if (layout.getLineWidth(last) + timeWidth <= maxWidth) {
            width = Math.max(width, layout.getLineWidth(last) + timeWidth);
        } else {
            height += u(14);
        }
        final float replyHeight = withReply ? u(44) : 0;
        if (withReply) {
            width = Math.max(width, u(170));
        }
        height += replyHeight;
        final float left = out ? getWidth() - u(SIDE) - width - 2 * padding : u(SIDE), right = left + width + 2 * padding, top = bottom - height;
        bubble(canvas, left, top, right, bottom, out);
        if (withReply) {
            final float y = top + u(8), h = u(36);
            fill(canvas, left + padding, y, right - padding, y + h, u(5), ThemeColorMath.withAlpha(color(accentRole), 0.12f));
            fill(canvas, left + padding, y, left + padding + u(3), y + h, u(1.5f), color(accentRole));
            target(left + padding, y, right - padding, y + h, u(5), accentRole);
            line(canvas, string(R.string.MyGramThemeSampleName), 14, true, left + padding + u(10), y + u(10), width - u(14), color(accentRole), null);
            line(canvas, string(R.string.MyGramThemeSampleIn1), 14, false, left + padding + u(10), y + u(26), width - u(14), color(textRole), null);
        }
        final float y = top + u(7) + replyHeight;
        text(canvas, layout, left + padding, y, color(textRole));
        target(left + padding, y, left + padding + lineWidth(layout), y + layout.getHeight(), u(4), textRole);
        final int linkStart = message.indexOf(LINK);
        if (linkStart >= 0) {
            final int linkLine = layout.getLineForOffset(linkStart);
            final float x = left + padding + layout.getPrimaryHorizontal(linkStart);
            target(x, y + layout.getLineTop(linkLine), Math.min(right, x + layout.getPaint().measureText(LINK)), y + layout.getLineBottom(linkLine), u(4), accentRole);
        }
        time(canvas, right - u(9), bottom - u(11), time, out);
        return top;
    }

    private static final String LINK = "telegram.org";

    private CharSequence withLink(String message) {
        final int index = message.indexOf(LINK);
        if (index < 0) {
            return message;
        }
        final SpannableString result = new SpannableString(message);
        result.setSpan(linkSpan, index, index + LINK.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return result;
    }

    private void time(Canvas canvas, float right, float cy, String time, boolean out) {
        if (out) {
            checks(canvas, right - u(16), cy, color(ThemeRole.OUT_CHECK));
            target(right - u(17), cy - u(6), right, cy + u(6), u(3), ThemeRole.OUT_CHECK);
            right -= u(20);
        }
        lineRight(canvas, time, 12, false, right, cy, color(out ? ThemeRole.OUT_SECONDARY : ThemeRole.IN_SECONDARY), out ? ThemeRole.OUT_SECONDARY : ThemeRole.IN_SECONDARY);
    }

    private void checks(Canvas canvas, float x, float cy, int color) {
        strokePaint.setColor(color);
        strokePaint.setStrokeWidth(u(1.5f));
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        path.rewind();
        path.moveTo(x, cy + u(0.5f));
        path.lineTo(x + u(3.5f), cy + u(4));
        path.lineTo(x + u(10.5f), cy - u(4));
        path.moveTo(x + u(7.5f), cy + u(4));
        path.lineTo(x + u(15), cy - u(4));
        canvas.drawPath(path, strokePaint);
        strokePaint.setStrokeCap(Paint.Cap.BUTT);
    }

    private static final int[] WAVE = {4, 7, 12, 9, 15, 20, 13, 8, 11, 17, 21, 14, 9, 5, 8, 13, 18, 12, 7, 10, 15, 9, 6, 4, 7, 11, 6, 4};

    private float voice(Canvas canvas, float bottom, boolean out, String time) {
        final ThemeRole accentRole = out ? ThemeRole.OUT_ACCENT : ThemeRole.IN_ACCENT, secondaryRole = out ? ThemeRole.OUT_SECONDARY : ThemeRole.IN_SECONDARY;
        final float width = u(226), height = u(62), left = out ? getWidth() - u(SIDE) - width : u(SIDE), top = bottom - height;
        bubble(canvas, left, top, left + width, bottom, out);
        final float cx = left + u(33), cy = top + height / 2, r = u(22);
        final int accent = color(accentRole);
        circle(canvas, cx, cy, r, accent);
        target(cx - r, cy - r, cx + r, cy + r, r, accentRole);
        // play
        path.rewind();
        path.moveTo(cx - u(5), cy - u(8));
        path.lineTo(cx + u(9), cy);
        path.lineTo(cx - u(5), cy + u(8));
        path.close();
        paint.setColor(out ? ThemeColorMath.opaque(color(ThemeRole.OUT_BUBBLE)) : color(ThemeRole.IN_BUBBLE));
        canvas.drawPath(path, paint);
        final float start = left + u(66);
        for (int i = 0; i < WAVE.length; ++i) {
            final float x = start + i * u(5);
            fill(canvas, x, cy + u(3) - u(WAVE[i]), x + u(3), cy + u(3), u(1.5f), i < 11 ? accent : color(out ? Theme.key_chat_outVoiceSeekbar : Theme.key_chat_inVoiceSeekbar));
        }
        line(canvas, "0:14", 13, false, start, cy + u(15), u(60), color(secondaryRole), secondaryRole);
        time(canvas, left + width - u(9), bottom - u(11), time, out);
        return top;
    }

    private float serviceText(Canvas canvas, float bottom, String message) {
        final StaticLayout layout = layout(message, 14, true, getWidth(), 1);
        final float width = lineWidth(layout) + u(22), height = u(27), left = (getWidth() - width) / 2, top = bottom - height;
        fill(canvas, left, top, left + width, bottom, height / 2, color(ThemeRole.SERVICE));
        target(left, top, left + width, bottom, height / 2, ThemeRole.SERVICE);
        line(canvas, message, 14, true, left + u(11), (top + bottom) / 2, getWidth(), color(ThemeRole.SERVICE_TEXT), ThemeRole.SERVICE_TEXT);
        return top;
    }

    // list of chats

    private void drawDialogs(Canvas canvas) {
        final float width = getWidth(), height = getHeight();
        fill(canvas, 0, 0, width, height, 0, color(ThemeRole.BACKGROUND));
        target(0, 0, width, height, 0, ThemeRole.BACKGROUND);
        float y = header(canvas, false, string(R.string.AppName));

        // folders
        final float tabHeight = u(40), cy = y + tabHeight / 2;
        fill(canvas, 0, y, width, y + tabHeight, 0, color(ThemeRole.HEADER));
        target(0, y, width, y + tabHeight, 0, ThemeRole.HEADER);
        final int tabColor = color(ThemeRole.TABS), inactive = color(Theme.key_actionBarTabUnactiveText);
        float x = u(20);
        float w = line(canvas, string(R.string.MyGramThemeSampleTabAll), 15, true, x, cy, width, tabColor, null);
        fill(canvas, x, y + tabHeight - u(3), x + w, y + tabHeight + u(2), u(3), tabColor);
        target(x - u(4), y, x + w + u(4), y + tabHeight, u(8), ThemeRole.TABS);
        x += w + u(26);
        x += line(canvas, string(R.string.MyGramThemeSampleTabPersonal), 15, true, x, cy, width, inactive, null) + u(8);
        badge(canvas, x + u(20), cy, "3", ThemeRole.BADGE_MUTED);
        x += u(46);
        line(canvas, string(R.string.MyGramThemeSampleTabWork), 15, true, x, cy, width, inactive, null);
        y += tabHeight;
        fill(canvas, 0, y, width, y + Math.max(1, u(0.6f)), 0, color(Theme.key_divider));

        final int[] names = {R.string.MyGramThemeSampleName, R.string.MyGramThemeSampleChat2, R.string.MyGramThemeSampleChat3, R.string.MyGramThemeSampleChat4, R.string.MyGramThemeSampleChat5, R.string.MyGramThemeSampleChat6, R.string.MyGramThemeSampleChat7, R.string.MyGramThemeSampleChat8};
        final int[] messages = {R.string.MyGramThemeSampleOut2, R.string.MyGramThemeSampleMessage2, R.string.MyGramThemeSampleMessage3, R.string.MyGramThemeSampleMessage4, R.string.MyGramThemeSampleMessage5, R.string.MyGramThemeSampleMessage6, R.string.MyGramThemeSampleMessage7, R.string.MyGramThemeSampleMessage8};
        final String[] times = {"12:47", "12:31", "11:58", "10:20", "09:44", "09:15", "08:50", "08:02"};
        for (int i = 0; i < names.length && y < height; ++i) {
            dialog(canvas, y, i, string(names[i]), string(messages[i]), times[i]);
            y += u(70);
        }

        // floating bottom tabs and the button
        final float tabsHeight = u(54), tabsBottom = height - u(10), tabsTop = tabsBottom - tabsHeight, tabsLeft = u(16), tabsRight = width - u(16) - tabsHeight - u(8);
        paint.setShadowLayer(u(8), 0, u(2), 0x30000000);
        fill(canvas, tabsLeft, tabsTop, tabsRight, tabsBottom, tabsHeight / 2, color(Theme.key_glass_targetMainTabs));
        paint.clearShadowLayer();
        target(tabsLeft, tabsTop, tabsRight, tabsBottom, tabsHeight / 2, ThemeRole.BACKGROUND);
        final int[] tabIcons = {R.drawable.msg_viewchats, R.drawable.msg_calls, R.drawable.msg_settings};
        final int[] tabTitles = {R.string.MyGramThemeSampleTabChats, R.string.Calls, R.string.Settings};
        final float tabWidth = (tabsRight - tabsLeft) / tabIcons.length;
        for (int i = 0; i < tabIcons.length; ++i) {
            final float cx = tabsLeft + tabWidth * (i + 0.5f);
            final int itemColor = i == 0 ? tabColor : color(Theme.key_glass_tabUnselected);
            if (i == 0) {
                fill(canvas, tabsLeft + u(4), tabsTop + u(4), tabsLeft + tabWidth, tabsBottom - u(4), tabsHeight / 2, ThemeColorMath.withAlpha(tabColor, 0.12f));
                target(tabsLeft + u(4), tabsTop + u(4), tabsLeft + tabWidth, tabsBottom - u(4), tabsHeight / 2, ThemeRole.TABS);
            }
            icon(canvas, tabIcons[i], cx, tabsTop + u(20), u(24), itemColor);
            final StaticLayout title = layout(string(tabTitles[i]), 11, true, tabWidth - u(4), 1);
            text(canvas, title, cx - lineWidth(title) / 2, tabsTop + u(33), itemColor);
        }
        final float cx = width - u(16) - tabsHeight / 2, by = (tabsTop + tabsBottom) / 2;
        circle(canvas, cx, by, tabsHeight / 2, color(ThemeRole.BUTTON));
        target(cx - tabsHeight / 2, tabsTop, cx + tabsHeight / 2, tabsBottom, tabsHeight / 2, ThemeRole.BUTTON);
        icon(canvas, R.drawable.msg_edit, cx, by, u(26), color(ThemeRole.BUTTON_TEXT));
        target(cx - u(12), by - u(12), cx + u(12), by + u(12), u(6), ThemeRole.BUTTON_TEXT);
    }

    private void badge(Canvas canvas, float right, float cy, String count, ThemeRole role) {
        final StaticLayout layout = layout(count, 13, true, u(60), 1);
        final float w = Math.max(u(22), lineWidth(layout) + u(12)), h = u(22);
        fill(canvas, right - w, cy - h / 2, right, cy + h / 2, h / 2, color(role));
        target(right - w, cy - h / 2, right, cy + h / 2, h / 2, role);
        line(canvas, count, 13, true, right - (w + lineWidth(layout)) / 2, cy, w, color(ThemeRole.BADGE_TEXT), role == ThemeRole.BADGE ? ThemeRole.BADGE_TEXT : null);
    }

    private void dialog(Canvas canvas, float y, int index, String name, String message, String time) {
        final float width = getWidth(), cy = y + u(35), left = u(76), first = y + u(22), second = y + u(47), right = width - u(14);
        avatar(canvas, u(39), cy, u(26), (index * 3 + 5) % 7, name.substring(0, 1));
        if (index % 3 == 0) {
            circle(canvas, u(58), cy + u(18), u(8), color(ThemeRole.BACKGROUND));
            circle(canvas, u(58), cy + u(18), u(5.5f), color(ThemeRole.ONLINE));
            target(u(51), cy + u(11), u(65), cy + u(25), u(7), ThemeRole.ONLINE);
        }
        final float timeWidth = lineRight(canvas, time, 13, false, right, first, color(Theme.key_chats_date), ThemeRole.TEXT_SECONDARY);
        if (index == 0) {
            checks(canvas, right - timeWidth - u(20), first, color(ThemeRole.CHECKS));
            target(right - timeWidth - u(21), first - u(6), right - timeWidth - u(3), first + u(6), u(3), ThemeRole.CHECKS);
        }
        final float nameWidth = line(canvas, name, 16, true, left, first, right - timeWidth - left - u(34), color(Theme.key_chats_name), ThemeRole.TEXT);
        final boolean muted = index == 2 || index == 6;
        if (muted) {
            icon(canvas, R.drawable.list_mute, left + nameWidth + u(12), first, u(16), color(Theme.key_chats_muteIcon));
        }
        float messageLeft = left, messageRight = right;
        if (index == 1 || index == 2 || index == 5 || index == 6) {
            badge(canvas, right, second, index == 1 ? "2" : index == 2 ? "184" : index == 5 ? "1" : "37", muted ? ThemeRole.BADGE_MUTED : ThemeRole.BADGE);
            messageRight -= u(48);
        }
        if (index == 3) {
            messageLeft += line(canvas, string(R.string.Draft) + ":", 15, false, left, second, width, color(Theme.key_chats_draft), ThemeRole.DANGER) + u(5);
        } else if (index == 2 || index == 5) {
            messageLeft += line(canvas, string(R.string.MyGramThemeSampleAuthor) + ":", 15, false, left, second, width, color(Theme.key_chats_nameMessage), ThemeRole.LINKS) + u(5);
        }
        line(canvas, message, 15, false, messageLeft, second, messageRight - messageLeft, color(Theme.key_chats_message), ThemeRole.TEXT_SECONDARY);
        fill(canvas, left, y + u(70) - Math.max(1, u(0.6f)), width, y + u(70), 0, color(Theme.key_divider));
    }

    // settings

    private void drawSettings(Canvas canvas) {
        final float width = getWidth(), height = getHeight();
        fill(canvas, 0, 0, width, height, 0, color(ThemeRole.BACKGROUND_GRAY));
        target(0, 0, width, height, 0, ThemeRole.BACKGROUND_GRAY);
        float y = header(canvas, false, string(R.string.Settings)) + u(10);

        float bottom = card(canvas, y, 3 * 46 + 36);
        line(canvas, string(R.string.MyGramThemeSampleSection1), 15, true, u(28), y + u(20), width, color(ThemeRole.LINKS), ThemeRole.LINKS);
        row(canvas, y + u(36), string(R.string.MyGramThemeSampleSetting1), 1, null, true);
        row(canvas, y + u(82), string(R.string.MyGramThemeSampleSetting2), 0, null, true);
        row(canvas, y + u(128), string(R.string.Language), 2, string(R.string.MyGramThemeSampleLanguage), false);
        y = bottom + u(8);
        final StaticLayout info = layout(string(R.string.MyGramThemeSampleInfo), 13, false, width - u(56), 100);
        text(canvas, info, u(28), y, color(Theme.key_windowBackgroundWhiteGrayText4));
        target(u(28), y, width - u(28), y + info.getHeight(), u(4), ThemeRole.TEXT_SECONDARY);
        y += info.getHeight() + u(12);

        // a button is important: it must be seen in a small preview too
        final float buttonHeight = u(46);
        fill(canvas, u(12), y, width - u(12), y + buttonHeight, u(12), color(ThemeRole.BUTTON));
        target(u(12), y, width - u(12), y + buttonHeight, u(12), ThemeRole.BUTTON);
        final StaticLayout button = layout(string(R.string.MyGramThemeSampleButton), 15, true, width, 1);
        line(canvas, string(R.string.MyGramThemeSampleButton), 15, true, (width - lineWidth(button)) / 2, y + buttonHeight / 2, width, color(ThemeRole.BUTTON_TEXT), ThemeRole.BUTTON_TEXT);
        y += buttonHeight + u(12);

        bottom = card(canvas, y, 2 * 46 + 6);
        slider(canvas, y + u(26));
        line(canvas, string(R.string.MyGramThemeSampleDanger), 16, false, u(28), y + u(72), width, color(ThemeRole.DANGER), ThemeRole.DANGER);
        y = bottom + u(12);

        bottom = card(canvas, y, 4 * 46 + 36);
        line(canvas, string(R.string.MyGramThemeSampleSection2), 15, true, u(28), y + u(20), width, color(ThemeRole.LINKS), ThemeRole.LINKS);
        final int[] more = {R.string.NotificationsAndSounds, R.string.PrivacySettings, R.string.DataSettings, R.string.Devices};
        for (int i = 0; i < more.length; ++i) {
            row(canvas, y + u(36 + 46 * i), string(more[i]), i % 2, null, i < more.length - 1);
        }
    }

    private float card(Canvas canvas, float top, float heightDp) {
        final float bottom = top + u(heightDp);
        fill(canvas, u(12), top, getWidth() - u(12), bottom, u(14), color(ThemeRole.BACKGROUND));
        target(u(12), top, getWidth() - u(12), bottom, u(14), ThemeRole.BACKGROUND);
        return bottom;
    }

    /** @param kind 0: a switch that is off, 1: on, 2: a value */
    private void row(Canvas canvas, float y, String title, int kind, String value, boolean divider) {
        final float cy = y + u(23), right = getWidth() - u(28);
        line(canvas, title, 16, false, u(28), cy, right - u(120), color(ThemeRole.TEXT), ThemeRole.TEXT);
        if (kind == 2) {
            lineRight(canvas, value, 16, false, right, cy, color(Theme.key_windowBackgroundWhiteValueText), ThemeRole.LINKS);
        } else {
            final boolean on = kind == 1;
            final int track = color(on ? Theme.key_switchTrackChecked : Theme.key_switchTrack);
            final float left = right - u(34), thumb = on ? right - u(8) : left + u(8);
            fill(canvas, left, cy - u(7), right, cy + u(7), u(7), track);
            circle(canvas, thumb, cy, u(10), track);
            circle(canvas, thumb, cy, u(8), color(Theme.key_windowBackgroundWhite));
            target(left - u(2), cy - u(11), right + u(2), cy + u(11), u(10), on ? ThemeRole.CONTROLS : ThemeRole.TEXT_SECONDARY);
        }
        if (divider) {
            fill(canvas, u(28), y + u(46) - Math.max(1, u(0.6f)), getWidth() - u(12), y + u(46), 0, color(Theme.key_divider));
        }
    }

    private void slider(Canvas canvas, float cy) {
        final float left = u(28), right = getWidth() - u(28), thumb = left + (right - left) * 0.6f;
        fill(canvas, left, cy - u(1.5f), right, cy + u(1.5f), u(1.5f), color(Theme.key_player_progressBackground));
        fill(canvas, left, cy - u(1.5f), thumb, cy + u(1.5f), u(1.5f), color(Theme.key_player_progress));
        circle(canvas, thumb, cy, u(7), color(Theme.key_player_progress));
        target(left, cy - u(8), right, cy + u(8), u(8), ThemeRole.CONTROLS);
    }
}
