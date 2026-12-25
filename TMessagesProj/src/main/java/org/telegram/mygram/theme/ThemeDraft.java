package org.telegram.mygram.theme;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.util.SparseIntArray;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.SharedConfig;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeColors;
import org.telegram.utils.wallpaper.drawable.MotionBackgroundDrawable;

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.Map;

/**
 * A theme being edited. The color of a key is taken from the first layer that has it:
 * the key itself, its {@link ThemeRole}, the base theme recolored with the accent.
 * So every change can be undone on its own, and the accent can be changed at any time.
 */
public class ThemeDraft {

    /** Built-in themes of the app. */
    public enum Base {
        CLASSIC("Blue"),
        DAY("Day"),
        DARK("Dark Blue"),
        NIGHT("Night"),
        /** the colors of the app at the moment the draft was made */
        CURRENT(null);

        final String themeKey;

        Base(String themeKey) {
            this.themeKey = themeKey;
        }
    }

    private static final EnumMap<Base, SparseIntArray> builtInColors = new EnumMap<>(Base.class);

    private Base base;
    private SparseIntArray baseColors;
    private int baseAccent;
    private boolean baseDark;

    /** 0: as in the base */
    private int accent;
    private final EnumMap<ThemeRole, Integer> roles = new EnumMap<>(ThemeRole.class);
    private final SparseIntArray keys = new SparseIntArray();

    public ThemeWallpaper wallpaper = new ThemeWallpaper();
    public boolean animatedBubbles;
    /** These two are settings of the app, not of the theme: they are changed when the theme is applied. */
    public int bubbleRadius = SharedConfig.bubbleRadius;
    public int fontSize = SharedConfig.fontSize;

    private final SparseIntArray cache = new SparseIntArray();

    private ThemeDraft() {

    }

    public ThemeDraft(Base base) {
        setBase(base);
    }

    public ThemeDraft copy() {
        final ThemeDraft copy = new ThemeDraft();
        copy.base = base;
        copy.baseColors = baseColors; // never changed
        copy.baseAccent = baseAccent;
        copy.baseDark = baseDark;
        copy.accent = accent;
        copy.roles.putAll(roles);
        for (int i = 0; i < keys.size(); ++i) {
            copy.keys.put(keys.keyAt(i), keys.valueAt(i));
        }
        copy.wallpaper = wallpaper.copy();
        copy.animatedBubbles = animatedBubbles;
        copy.bubbleRadius = bubbleRadius;
        copy.fontSize = fontSize;
        return copy;
    }

    // base

    public Base getBase() {
        return base;
    }

    /** Starts from scratch: drops all the changes of colors. */
    public void setBase(Base base) {
        this.base = base;
        accent = 0;
        roles.clear();
        keys.clear();
        cache.clear();
        animatedBubbles = false;
        wallpaper = new ThemeWallpaper();
        final Theme.ThemeInfo info = base.themeKey == null ? null : Theme.getTheme(base.themeKey);
        if (info != null) {
            baseColors = builtInColors.get(base);
            if (baseColors == null) {
                builtInColors.put(base, baseColors = Theme.getThemeFileValues(null, info.assetName, null));
            }
            baseAccent = info.accentBaseColor;
            baseDark = info.isDark();
            if (base == Base.CLASSIC) {
                wallpaper.colors = new int[]{0xffdbddbb, 0xff6ba587, 0xffd5d88d, 0xff88b884};
            }
        } else {
            baseColors = new SparseIntArray();
            for (int key = 0; key < Theme.colorsCount; ++key) {
                // these two are calculated from the chat background unless a theme sets them
                if (Theme.hasThemeKey(key) && key != Theme.key_chat_serviceBackground && key != Theme.key_chat_serviceBackgroundSelected) {
                    baseColors.put(key, Theme.getNonAnimatedColor(key));
                }
            }
            baseAccent = Theme.getNonAnimatedColor(Theme.key_windowBackgroundWhiteBlueHeader);
            baseDark = Theme.isCurrentThemeDark();
            animatedBubbles = baseColors.get(Theme.key_chat_outBubbleGradientAnimated) != 0;
            useCurrentWallpaper();
            return;
        }
        useBaseWallpaper();
    }

    private void useBaseWallpaper() {
        final int color = baseColors.get(Theme.key_chat_wallpaper);
        if (color != 0) {
            final int[] all = {color, baseColors.get(Theme.key_chat_wallpaper_gradient_to1), baseColors.get(Theme.key_chat_wallpaper_gradient_to2), baseColors.get(Theme.key_chat_wallpaper_gradient_to3)};
            int count = 1;
            while (count < all.length && all[count] != 0) {
                count++;
            }
            wallpaper.colors = Arrays.copyOf(all, count);
            wallpaper.rotation = baseColors.get(Theme.key_chat_wallpaper_gradient_rotation, 45);
        }
    }

    /** The background the chats have now. A drawable that is more than colors becomes a picture. */
    private void useCurrentWallpaper() {
        final Drawable drawable = Theme.getCachedWallpaperNonBlocking();
        if (drawable instanceof ColorDrawable) {
            wallpaper.colors = new int[]{ThemeColorMath.opaque(((ColorDrawable) drawable).getColor())};
            return;
        }
        if (drawable instanceof MotionBackgroundDrawable && !((MotionBackgroundDrawable) drawable).hasPattern()) {
            final int[] colors = ((MotionBackgroundDrawable) drawable).getColors();
            int count = 1;
            while (count < colors.length && colors[count] != 0) {
                count++;
            }
            wallpaper.colors = Arrays.copyOf(colors, count);
            return;
        }
        if (drawable == null) {
            useBaseWallpaper();
            return;
        }
        final Rect bounds = drawable.copyBounds();
        try {
            final int width = Math.min(1080, Math.min(AndroidUtilities.displaySize.x, AndroidUtilities.displaySize.y));
            final int height = Math.round(width * 2.1f);
            final Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            int w = width, h = height;
            if (drawable.getIntrinsicWidth() > 0 && drawable.getIntrinsicHeight() > 0) {
                final float scale = Math.max((float) width / drawable.getIntrinsicWidth(), (float) height / drawable.getIntrinsicHeight());
                w = Math.round(drawable.getIntrinsicWidth() * scale);
                h = Math.round(drawable.getIntrinsicHeight() * scale);
            }
            drawable.setBounds((width - w) / 2, (height - h) / 2, (width + w) / 2, (height + h) / 2);
            drawable.draw(new Canvas(bitmap));
            wallpaper.image = ThemeStorage.saveImage(bitmap);
            bitmap.recycle();
        } catch (Throwable e) {
            FileLog.e(e);
            useBaseWallpaper();
        } finally {
            drawable.setBounds(bounds);
        }
    }

    /** Continues with a theme file made anywhere. Null when it is not a theme. */
    public static ThemeDraft fromThemeFile(File file) {
        final SparseIntArray colors = Theme.getThemeFileValues(file, null, null);
        if (colors.size() < 5) {
            return null;
        }
        final ThemeDraft draft = new ThemeDraft();
        draft.base = Base.CURRENT;
        final int offset = colors.get(Theme.key_wallpaperFileOffset, -1);
        colors.delete(Theme.key_wallpaperFileOffset);
        draft.baseColors = colors;
        draft.baseDark = draft.isDark();
        draft.baseAccent = draft.getColor(Theme.key_windowBackgroundWhiteBlueHeader);
        draft.animatedBubbles = colors.get(Theme.key_chat_outBubbleGradientAnimated) != 0;
        draft.useBaseWallpaper();
        if (offset > 0 && colors.get(Theme.key_chat_wallpaper) == 0) {
            draft.wallpaper.image = ThemeStorage.saveImage(file, offset);
        }
        draft.cache.clear();
        return draft;
    }

    /** By the background the user sees, not by the base: it may be repainted. */
    public boolean isDark() {
        return ThemeColorMath.isDark(getColor(Theme.key_windowBackgroundWhite));
    }

    // colors

    public int getAccent() {
        return accent != 0 ? accent : ThemeColorMath.opaque(baseAccent);
    }

    public int getColor(ThemeRole role) {
        return role == ThemeRole.ACCENT ? getAccent() : getColor(role.mainKey());
    }

    public boolean isChanged(ThemeRole role) {
        return role == ThemeRole.ACCENT ? accent != 0 : roles.containsKey(role);
    }

    /** The keys of the role changed one by one before get the color of the role too. */
    public void setColor(ThemeRole role, int color) {
        if (role == ThemeRole.ACCENT) {
            final int old = getAccent();
            accent = ThemeColorMath.opaque(color);
            // the colors chosen before that look like the old accent
            for (Map.Entry<ThemeRole, Integer> entry : roles.entrySet()) {
                entry.setValue(ThemeColorMath.shift(entry.getValue(), old, accent));
            }
        } else {
            roles.put(role, role.hasAlpha() ? color : ThemeColorMath.opaque(color));
            role.forEach(color, (key, ignored) -> keys.delete(key));
        }
        cache.clear();
    }

    public void resetColor(ThemeRole role) {
        if (role == ThemeRole.ACCENT) {
            accent = 0;
        } else {
            roles.remove(role);
            role.forEach(0, (key, ignored) -> keys.delete(key));
        }
        cache.clear();
    }

    public boolean isChanged(int key) {
        return keys.indexOfKey(key) >= 0;
    }

    public void setColor(int key, int color) {
        keys.put(key, color);
        cache.clear();
    }

    public void resetColor(int key) {
        keys.delete(key);
        cache.clear();
    }

    public int changesCount() {
        return (accent != 0 ? 1 : 0) + roles.size() + keys.size();
    }

    /** Number of colors in the bubbles of my messages, 1..4. */
    public int getOutColorsCount() {
        int count = 1;
        while (count < OUT_BUBBLES.length && getColor(OUT_BUBBLES[count]) != 0) {
            count++;
        }
        return count;
    }

    public static final ThemeRole[] OUT_BUBBLES = {ThemeRole.OUT_BUBBLE, ThemeRole.OUT_BUBBLE_2, ThemeRole.OUT_BUBBLE_3, ThemeRole.OUT_BUBBLE_4};

    public void setOutColorsCount(int count) {
        final int now = getOutColorsCount();
        for (int i = 1; i < OUT_BUBBLES.length; ++i) {
            if (i >= count) {
                roles.put(OUT_BUBBLES[i], 0);
                keys.delete(OUT_BUBBLES[i].mainKey());
            } else if (i >= now) {
                // a neighbour hue, so that the new color is seen at once
                final float[] hsl = ThemeColorMath.toHsl(getColor(OUT_BUBBLES[i - 1]));
                roles.put(OUT_BUBBLES[i], ThemeColorMath.hsl(hsl[0] + 28, hsl[1], hsl[2]));
            }
            cache.clear();
        }
        if (count < 2) {
            animatedBubbles = false;
        }
    }

    public int[] getOutColors() {
        final int[] result = new int[getOutColorsCount()];
        for (int i = 0; i < result.length; ++i) {
            result[i] = getColor(OUT_BUBBLES[i]);
        }
        return result;
    }

    /** What the app will show for the key when the theme is applied. */
    public int getColor(int key) {
        int index = cache.indexOfKey(key);
        if (index >= 0) {
            return cache.valueAt(index);
        }
        final int color = calculateColor(key);
        cache.put(key, color);
        return color;
    }

    private final int[] found = new int[1];

    private int calculateColor(int key) {
        if (findColor(key)) {
            return found[0];
        }
        final int fallback = Theme.getFallbackKeys().get(key, -1);
        if (fallback != -1 && findColor(fallback)) {
            return found[0];
        }
        if (isGradientKey(key)) {
            return 0;
        }
        if (key == Theme.key_chat_serviceBackground || key == Theme.key_chat_serviceBackgroundSelected) {
            return serviceColor();
        }
        return recolor(key, Theme.getDefaultColor(key));
    }

    private boolean findColor(int key) {
        int index = keys.indexOfKey(key);
        if (index >= 0) {
            found[0] = keys.valueAt(index);
            return true;
        }
        final ThemeRole role = ThemeRole.ofKey(key);
        final Integer color = role == null ? null : roles.get(role);
        if (color != null) {
            role.forEach(color, (k, c) -> {
                if (k == key) {
                    found[0] = c;
                }
            });
            return true;
        }
        index = baseColors.indexOfKey(key);
        if (index >= 0) {
            found[0] = recolor(key, baseColors.valueAt(index));
            return true;
        }
        return false;
    }

    private static boolean isGradientKey(int key) {
        return key == Theme.key_chat_outBubbleGradient1 || key == Theme.key_chat_outBubbleGradient2 || key == Theme.key_chat_outBubbleGradient3;
    }

    /** Roughly the same as the app does when a theme has no color for these bubbles. */
    private int serviceColor() {
        final int back = wallpaper.averageColor();
        final float[] hsl = ThemeColorMath.toHsl(back);
        final boolean dark = ThemeColorMath.isDark(back);
        return ThemeColorMath.withAlpha(ThemeColorMath.hsl(hsl[0], Math.min(0.5f, hsl[1]), dark ? hsl[2] * 0.5f + 0.12f : hsl[2] * 0.55f), 0.55f);
    }

    private int recolor(int key, int color) {
        if (accent == 0 || color == 0 || isOwnColor(key)) {
            return color;
        }
        return Theme.changeColorAccent(baseAccent, accent, color, baseDark, color);
    }

    private static final String[] OWN_COLORS = {"avatar_", "statisticChart", "premium", "stories_", "voipgroup_", "color_", "code_", "calls_", "gift_", "chat_attach", "wallpaperFileOffset"};

    /** Colors with a meaning (red avatar, green line) do not depend on the accent. */
    private static boolean isOwnColor(int key) {
        final String name = ThemeColors.getStringName(key);
        if (name == null || key == Theme.key_chat_outBubbleGradientAnimated || key == Theme.key_chat_wallpaper_gradient_rotation) {
            return true;
        }
        for (String prefix : OWN_COLORS) {
            if (name.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    // readability

    public static class Problem {
        public final ThemeRole text;
        final int[] backgrounds;
        final double ratio;

        Problem(ThemeRole text, int[] backgrounds, double ratio) {
            this.text = text;
            this.backgrounds = backgrounds;
            this.ratio = ratio;
        }
    }

    public ArrayList<Problem> findProblems() {
        final ArrayList<Problem> result = new ArrayList<>();
        final int background = getColor(ThemeRole.BACKGROUND);
        final int[] out = getOutColors();
        check(result, ThemeRole.TEXT, 4.5, background);
        check(result, ThemeRole.TEXT_SECONDARY, 2.4, background);
        check(result, ThemeRole.LINKS, 2.4, background);
        check(result, ThemeRole.HEADER_TEXT, 4, getColor(ThemeRole.HEADER));
        check(result, ThemeRole.BUTTON_TEXT, 2, getColor(ThemeRole.BUTTON));
        check(result, ThemeRole.BADGE_TEXT, 2, getColor(ThemeRole.BADGE));
        check(result, ThemeRole.OUT_TEXT, 2.2, out);
        check(result, ThemeRole.OUT_SECONDARY, 1.5, out);
        check(result, ThemeRole.OUT_ACCENT, 1.8, out);
        check(result, ThemeRole.IN_TEXT, 4.5, getColor(ThemeRole.IN_BUBBLE));
        check(result, ThemeRole.IN_SECONDARY, 2, getColor(ThemeRole.IN_BUBBLE));
        check(result, ThemeRole.IN_ACCENT, 2, getColor(ThemeRole.IN_BUBBLE));
        check(result, ThemeRole.PANEL_TEXT, 4.5, getColor(ThemeRole.PANEL));
        check(result, ThemeRole.PANEL_ICONS, 1.8, getColor(ThemeRole.PANEL));
        return result;
    }

    private void check(ArrayList<Problem> result, ThemeRole text, double ratio, int... backgrounds) {
        if (ThemeColorMath.worst(getColor(text), backgrounds) < ratio) {
            result.add(new Problem(text, backgrounds, ratio));
        }
    }

    public void fixProblems() {
        final int[] out = getOutColors();
        if (ThemeColorMath.worst(ThemeColorMath.textOn(out), out) < 3) {
            // the gradient has both light and dark colors: no text is seen on all of it
            for (int i = 0; i < out.length; ++i) {
                while (ThemeColorMath.contrast(0xffffffff, out[i]) < 3.3) {
                    out[i] = ThemeColorMath.darker(out[i], 0.05f);
                }
                if (out[i] != getColor(OUT_BUBBLES[i])) {
                    setColor(OUT_BUBBLES[i], out[i]);
                }
            }
        }
        for (Problem problem : findProblems()) {
            // a bit more than needed, so that rounding does not bring the problem back
            setColor(problem.text, ThemeColorMath.readable(ThemeColorMath.opaque(getColor(problem.text)), problem.ratio * 1.1, problem.backgrounds));
        }
    }

    // theme file

    /** Writes a usual .attheme file. Slow when the background is a picture: not for the UI thread. */
    public void writeTheme(File file) throws IOException {
        final StringBuilder text = new StringBuilder();
        for (int key = 0; key < Theme.colorsCount; ++key) {
            if (isWallpaperKey(key) || key == Theme.key_wallpaperFileOffset || isGradientKey(key) || key == Theme.key_chat_outBubbleGradientAnimated) {
                continue;
            }
            if (findColor(key)) {
                line(text, key, found[0]);
            } else if (key != Theme.key_chat_serviceBackground && key != Theme.key_chat_serviceBackgroundSelected) {
                // the base does not have the key: without this line the app would show its usual color, not recolored
                final int fallback = Theme.getFallbackKeys().get(key, -1);
                if (fallback == -1 || !findColor(fallback)) {
                    line(text, key, getColor(key));
                }
            }
        }
        final int[] out = getOutColors();
        for (int i = 1; i < out.length; ++i) {
            line(text, OUT_BUBBLES[i].mainKey(), out[i]);
        }
        if (out.length > 1) {
            line(text, Theme.key_chat_outBubbleGradientAnimated, animatedBubbles ? 1 : 0);
        }
        if (!wallpaper.needsBitmap()) {
            line(text, Theme.key_chat_wallpaper, wallpaper.color(0));
            final int[] to = {Theme.key_chat_wallpaper_gradient_to1, Theme.key_chat_wallpaper_gradient_to2, Theme.key_chat_wallpaper_gradient_to3};
            for (int i = 1; i < wallpaper.colors.length; ++i) {
                line(text, to[i - 1], wallpaper.color(i));
            }
            line(text, Theme.key_chat_wallpaper_gradient_rotation, wallpaper.rotation);
        }
        try (OutputStream stream = new BufferedOutputStream(new FileOutputStream(file))) {
            stream.write(text.toString().getBytes(StandardCharsets.UTF_8));
            if (wallpaper.needsBitmap()) {
                final int width = Math.min(AndroidUtilities.displaySize.x, AndroidUtilities.displaySize.y);
                final int height = Math.max(AndroidUtilities.displaySize.x, AndroidUtilities.displaySize.y) + AndroidUtilities.statusBarHeight;
                final Bitmap bitmap = wallpaper.render(width, height, AndroidUtilities.density);
                stream.write("WPS\n".getBytes(StandardCharsets.UTF_8));
                bitmap.compress(Bitmap.CompressFormat.JPEG, 93, stream);
                stream.write("\nWPE\n".getBytes(StandardCharsets.UTF_8));
                bitmap.recycle();
            }
        }
    }

    private static void line(StringBuilder text, int key, int color) {
        text.append(ThemeColors.getStringName(key)).append('=').append(color).append('\n');
    }

    private static boolean isWallpaperKey(int key) {
        return key == Theme.key_chat_wallpaper || key == Theme.key_chat_wallpaper_gradient_to1 || key == Theme.key_chat_wallpaper_gradient_to2 ||
            key == Theme.key_chat_wallpaper_gradient_to3 || key == Theme.key_chat_wallpaper_gradient_rotation;
    }

    /** Colors that can be edited one by one. */
    public static ArrayList<Integer> editableKeys() {
        final ArrayList<Integer> result = new ArrayList<>();
        for (int key = 0; key < Theme.colorsCount; ++key) {
            if (!TextUtils.isEmpty(ThemeColors.getStringName(key)) && !isWallpaperKey(key) && !isGradientKey(key) &&
                key != Theme.key_wallpaperFileOffset && key != Theme.key_chat_outBubbleGradientAnimated) {
                result.add(key);
            }
        }
        return result;
    }

    // project file

    public JSONObject toJson() throws JSONException {
        final JSONObject json = new JSONObject();
        json.put("base", base.name());
        if (base == Base.CURRENT) {
            json.put("baseColors", colorsToJson(baseColors));
            json.put("baseAccent", baseAccent);
            json.put("baseDark", baseDark);
        }
        json.put("accent", accent);
        final JSONObject jsonRoles = new JSONObject();
        for (Map.Entry<ThemeRole, Integer> entry : roles.entrySet()) {
            jsonRoles.put(entry.getKey().name(), (int) entry.getValue());
        }
        json.put("roles", jsonRoles);
        json.put("keys", colorsToJson(keys));
        json.put("animatedBubbles", animatedBubbles);
        json.put("bubbleRadius", bubbleRadius);
        json.put("fontSize", fontSize);
        final JSONObject wall = new JSONObject();
        final JSONArray colors = new JSONArray();
        for (int color : wallpaper.colors) {
            colors.put(color);
        }
        wall.put("colors", colors);
        wall.put("rotation", wallpaper.rotation);
        wall.put("pattern", wallpaper.pattern);
        wall.put("patternAlpha", wallpaper.patternAlpha);
        wall.put("patternScale", wallpaper.patternScale);
        wall.putOpt("image", wallpaper.image);
        wall.put("imageBlur", wallpaper.imageBlur);
        wall.put("imageDim", wallpaper.imageDim);
        json.put("wallpaper", wall);
        return json;
    }

    public static ThemeDraft fromJson(JSONObject json) throws JSONException {
        final ThemeDraft draft = new ThemeDraft();
        final Base base = Base.valueOf(json.getString("base"));
        if (base == Base.CURRENT) {
            draft.base = base;
            draft.baseColors = colorsFromJson(json.getJSONObject("baseColors"));
            draft.baseAccent = json.getInt("baseAccent");
            draft.baseDark = json.getBoolean("baseDark");
        } else {
            draft.setBase(base);
        }
        draft.accent = json.optInt("accent");
        final JSONObject jsonRoles = json.getJSONObject("roles");
        for (ThemeRole role : ThemeRole.values()) {
            if (jsonRoles.has(role.name())) {
                draft.roles.put(role, jsonRoles.getInt(role.name()));
            }
        }
        final SparseIntArray keys = colorsFromJson(json.getJSONObject("keys"));
        for (int i = 0; i < keys.size(); ++i) {
            draft.keys.put(keys.keyAt(i), keys.valueAt(i));
        }
        draft.animatedBubbles = json.optBoolean("animatedBubbles");
        draft.bubbleRadius = json.optInt("bubbleRadius", draft.bubbleRadius);
        draft.fontSize = json.optInt("fontSize", draft.fontSize);
        final JSONObject wall = json.getJSONObject("wallpaper");
        final JSONArray colors = wall.getJSONArray("colors");
        final ThemeWallpaper wallpaper = draft.wallpaper = new ThemeWallpaper();
        wallpaper.colors = new int[Math.max(1, Math.min(ThemeWallpaper.MAX_COLORS, colors.length()))];
        for (int i = 0; i < wallpaper.colors.length; ++i) {
            wallpaper.colors[i] = colors.getInt(i);
        }
        wallpaper.rotation = wall.optInt("rotation", 45);
        wallpaper.pattern = wall.optInt("pattern");
        wallpaper.patternAlpha = (float) wall.optDouble("patternAlpha", 0.35);
        wallpaper.patternScale = (float) wall.optDouble("patternScale", 1);
        wallpaper.image = wall.has("image") ? wall.getString("image") : null;
        wallpaper.imageBlur = (float) wall.optDouble("imageBlur", 0);
        wallpaper.imageDim = (float) wall.optDouble("imageDim", 0);
        return draft;
    }

    /** By names: the numbers of the keys change from version to version. */
    private static JSONObject colorsToJson(SparseIntArray colors) throws JSONException {
        final JSONObject json = new JSONObject();
        for (int i = 0; i < colors.size(); ++i) {
            final String keyName = ThemeColors.getStringName(colors.keyAt(i));
            if (keyName != null) {
                json.put(keyName, colors.valueAt(i));
            }
        }
        return json;
    }

    private static SparseIntArray colorsFromJson(JSONObject json) throws JSONException {
        final SparseIntArray colors = new SparseIntArray();
        for (Iterator<String> it = json.keys(); it.hasNext(); ) {
            final String keyName = it.next();
            final int key = ThemeColors.stringKeyToInt(keyName);
            if (key >= 0) {
                colors.put(key, json.getInt(keyName));
            }
        }
        return colors;
    }
}
