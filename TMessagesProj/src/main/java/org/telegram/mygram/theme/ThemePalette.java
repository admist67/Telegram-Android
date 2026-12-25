package org.telegram.mygram.theme;

import android.graphics.Bitmap;

import androidx.palette.graphics.Palette;

import org.telegram.messenger.R;

import java.util.Random;

/** A few colors from which a whole theme is made. */
public class ThemePalette {

    public boolean dark;
    public int accent;
    /** 0: made from the accent */
    public int background;
    public int inBubble;
    /** 1..4 colors of the bubbles of my messages */
    public int[] out;
    /** 1..4 colors */
    public int[] wallpaper;
    public int pattern = ThemeWallpaper.PATTERN_NONE;
    public float patternAlpha = 0.35f;

    private ThemePalette(boolean dark, int accent, int[] out, int[] wallpaper, int pattern) {
        this.dark = dark;
        this.accent = accent;
        // bright bubbles look good only with white text: make them dark enough for it
        boolean bright = false;
        for (int color : out) {
            bright |= ThemeColorMath.contrast(0xffffffff, color) > 2;
        }
        for (int i = 0; i < out.length; ++i) {
            while (bright && ThemeColorMath.contrast(0xffffffff, out[i]) < 3.3) {
                out[i] = ThemeColorMath.darker(out[i], 0.04f);
            }
        }
        this.out = out;
        this.wallpaper = wallpaper;
        this.pattern = pattern;
    }

    private ThemePalette background(int background, int inBubble) {
        this.background = background;
        this.inBubble = inBubble;
        return this;
    }

    public static class Preset {
        public final int title;
        public final ThemePalette palette;

        Preset(int title, ThemePalette palette) {
            this.title = title;
            this.palette = palette;
        }
    }

    public static final Preset[] PRESETS = {
        new Preset(R.string.MyGramThemePresetAmethyst, new ThemePalette(false, 0xff7a5af0,
            new int[]{0xff7a5af0, 0xffb06bf3}, new int[]{0xffe6defc, 0xfff7dff2, 0xffdfe6ff, 0xffeadcff}, ThemeWallpaper.PATTERN_NONE)),
        new Preset(R.string.MyGramThemePresetOcean, new ThemePalette(false, 0xff0a84d6,
            new int[]{0xff0a84d6, 0xff14b3c8}, new int[]{0xffc8ecf7, 0xffd9f5ec, 0xffbfdcf8, 0xffe3f3fb}, ThemeWallpaper.PATTERN_WAVES)),
        new Preset(R.string.MyGramThemePresetSakura, new ThemePalette(false, 0xffe0568c,
            new int[]{0xffffd6e5}, new int[]{0xffffe3ec, 0xfffff2ea, 0xffffd5e4, 0xfffbe4f6}, ThemeWallpaper.PATTERN_HEARTS)),
        new Preset(R.string.MyGramThemePresetForest, new ThemePalette(false, 0xff2f8f5b,
            new int[]{0xffd3f0cf}, new int[]{0xffd9e8c4, 0xff9ecfae, 0xffe8ebc2, 0xffb7d9b0}, ThemeWallpaper.PATTERN_HEXAGONS)),
        new Preset(R.string.MyGramThemePresetSunset, new ThemePalette(false, 0xffe8613c,
            new int[]{0xffe8613c, 0xffd9437a, 0xff9a4fd0}, new int[]{0xffffd9b8, 0xffffb8b0, 0xfff7c6e0, 0xffffe6c2}, ThemeWallpaper.PATTERN_NONE)),
        new Preset(R.string.MyGramThemePresetCoffee, new ThemePalette(false, 0xff9a6a42,
            new int[]{0xffeeddc6}, new int[]{0xffeadfce, 0xffd9c3a5}, ThemeWallpaper.PATTERN_DOTS).background(0xfffdfaf5, 0xfffffdf9)),
        new Preset(R.string.MyGramThemePresetGraphite, new ThemePalette(true, 0xff8ea6c4,
            new int[]{0xff44566e}, new int[]{0xff15181d, 0xff20262e}, ThemeWallpaper.PATTERN_LINES).background(0xff1b1e23, 0xff262b32)),
        new Preset(R.string.MyGramThemePresetAmoled, new ThemePalette(true, 0xff4c9dff,
            new int[]{0xff1d4e89}, new int[]{0xff000000}, ThemeWallpaper.PATTERN_NONE).background(0xff000000, 0xff17181a)),
        new Preset(R.string.MyGramThemePresetNeon, new ThemePalette(true, 0xffff4fd8,
            new int[]{0xff7b2ff7, 0xfff107a3}, new int[]{0xff120726, 0xff2b0a4f, 0xff06203d, 0xff170933}, ThemeWallpaper.PATTERN_GRID).background(0xff130c22, 0xff241839)),
        new Preset(R.string.MyGramThemePresetMidnight, new ThemePalette(true, 0xff6f8cff,
            new int[]{0xff3a4fc4, 0xff6a45c9}, new int[]{0xff0d1330, 0xff1c1d4a, 0xff101b3d, 0xff241a45}, ThemeWallpaper.PATTERN_STARS).background(0xff12162a, 0xff20263f)),
        new Preset(R.string.MyGramThemePresetEmerald, new ThemePalette(true, 0xff35c98f,
            new int[]{0xff13694c, 0xff1b7f7a}, new int[]{0xff07201a, 0xff0d3329, 0xff0a2330, 0xff104034}, ThemeWallpaper.PATTERN_RINGS).background(0xff0e1a17, 0xff1a2b27)),
        new Preset(R.string.MyGramThemePresetWine, new ThemePalette(true, 0xffe2657f,
            new int[]{0xff7c2741, 0xff9c3b3b}, new int[]{0xff220b14, 0xff3a1220, 0xff2a1020, 0xff451b1b}, ThemeWallpaper.PATTERN_ZIGZAG).background(0xff1b1014, 0xff2e1c23)),
    };

    public static ThemePalette random(boolean dark) {
        final Random random = new Random();
        final float hue = random.nextFloat() * 360;
        // neighbours, opposite colors or a triad
        final float[] shifts = {28, -32, 45, 180, 120, -120};
        final float shift = shifts[random.nextInt(shifts.length)];
        final float saturation = 0.5f + random.nextFloat() * 0.4f;
        final int accent = ThemeColorMath.hsl(hue, saturation, dark ? 0.66f : 0.47f);

        final int count = 1 + random.nextInt(3);
        final int[] out = new int[count];
        final boolean pale = !dark && random.nextInt(3) == 0;
        for (int i = 0; i < count; ++i) {
            out[i] = ThemeColorMath.hsl(hue + (count == 1 ? 0 : shift * 0.6f * i / (count - 1)), saturation * (dark ? 0.75f : 1), pale ? 0.88f : dark ? 0.34f : 0.5f);
        }
        final int[] wallpaper = new int[random.nextInt(4) == 0 ? 2 : 4];
        for (int i = 0; i < wallpaper.length; ++i) {
            final float h = hue + shift * (i % 2) + 14 * i;
            wallpaper[i] = dark ? ThemeColorMath.hsl(h, saturation * 0.6f, 0.08f + 0.06f * random.nextFloat()) : ThemeColorMath.hsl(h, saturation * 0.8f, 0.83f + 0.08f * random.nextFloat());
        }
        return new ThemePalette(dark, accent, out, wallpaper, random.nextInt(ThemeWallpaper.PATTERNS_COUNT));
    }

    /** Slow: not for the UI thread. */
    public static ThemePalette fromImage(Bitmap bitmap, boolean dark) {
        final Palette palette = Palette.from(bitmap).maximumColorCount(24).generate();
        final int dominant = palette.getDominantColor(0xff5b7fa6);
        final int vivid = palette.getVibrantColor(palette.getLightVibrantColor(palette.getDarkVibrantColor(palette.getMutedColor(dominant))));
        final float[] main = ThemeColorMath.toHsl(vivid), back = ThemeColorMath.toHsl(dominant);
        final float saturation = Math.max(0.3f, main[1]);
        final ThemePalette result = new ThemePalette(dark, ThemeColorMath.hsl(main[0], saturation, dark ? 0.66f : 0.45f),
            new int[]{ThemeColorMath.hsl(main[0], saturation * (dark ? 0.7f : 0.9f), dark ? 0.32f : 0.47f), ThemeColorMath.hsl(back[0], Math.max(0.25f, back[1] * 0.8f), dark ? 0.34f : 0.47f)},
            new int[]{ThemeColorMath.opaque(dominant)}, ThemeWallpaper.PATTERN_NONE);
        if (dark) {
            result.background(ThemeColorMath.hsl(back[0], Math.min(0.25f, back[1]), 0.09f), ThemeColorMath.hsl(back[0], Math.min(0.22f, back[1]), 0.16f));
        }
        return result;
    }

    /** Replaces all the colors of the draft; the picture stays only when the caller sets it again. */
    public void applyTo(ThemeDraft draft) {
        draft.setBase(dark ? ThemeDraft.Base.NIGHT : ThemeDraft.Base.DAY);
        final float[] hsl = ThemeColorMath.toHsl(accent);
        final float tint = Math.min(0.3f, hsl[1] * 0.4f);

        final int back = background != 0 ? background : dark ? ThemeColorMath.hsl(hsl[0], tint * 0.6f, 0.1f) : 0xffffffff;
        final int backGray = dark ? ThemeColorMath.mix(back, 0xff000000, 0.35f) : ThemeColorMath.mix(ThemeColorMath.darker(back, 0.045f), accent, 0.04f);
        final int text = dark ? ThemeColorMath.hsl(hsl[0], 0.1f, 0.95f) : ThemeColorMath.hsl(hsl[0], 0.18f, 0.12f);
        final int gray = ThemeColorMath.readable(dark ? ThemeColorMath.hsl(hsl[0], 0.12f, 0.6f) : ThemeColorMath.hsl(hsl[0], 0.1f, 0.52f), 3.2, back);
        final int bubble = inBubble != 0 ? inBubble : dark ? ThemeColorMath.mix(back, ThemeColorMath.hsl(hsl[0], tint, 0.4f), 0.3f) : 0xffffffff;
        final int link = ThemeColorMath.readable(accent, 3.2, back);

        draft.setColor(ThemeRole.ACCENT, accent);
        draft.setColor(ThemeRole.BACKGROUND, back);
        draft.setColor(ThemeRole.BACKGROUND_GRAY, backGray);
        draft.setColor(ThemeRole.TEXT, text);
        draft.setColor(ThemeRole.TEXT_SECONDARY, gray);
        draft.setColor(ThemeRole.HEADER, back);
        draft.setColor(ThemeRole.HEADER_TEXT, text);

        draft.setColor(ThemeRole.LINKS, link);
        draft.setColor(ThemeRole.TABS, link);
        draft.setColor(ThemeRole.BUTTON, accent);
        draft.setColor(ThemeRole.BUTTON_TEXT, ThemeColorMath.textOn(accent));
        draft.setColor(ThemeRole.CONTROLS, accent);
        draft.setColor(ThemeRole.BADGE, accent);
        draft.setColor(ThemeRole.BADGE_TEXT, ThemeColorMath.textOn(accent));
        draft.setColor(ThemeRole.BADGE_MUTED, ThemeColorMath.mix(back, gray, 0.6f));
        draft.setColor(ThemeRole.CHECKS, link);

        final int outText = ThemeColorMath.textOn(out);
        final boolean lightText = outText == 0xffffffff;
        for (int i = 0; i < ThemeDraft.OUT_BUBBLES.length; ++i) {
            if (i < out.length) {
                draft.setColor(ThemeDraft.OUT_BUBBLES[i], out[i]);
            }
        }
        draft.setOutColorsCount(out.length);
        draft.animatedBubbles = out.length > 2;
        draft.setColor(ThemeRole.OUT_TEXT, outText);
        draft.setColor(ThemeRole.OUT_SECONDARY, ThemeColorMath.readable(ThemeColorMath.mix(out[0], outText, lightText ? 0.75f : 0.55f), 2, out));
        final int outAccent = lightText ? 0xffffffff : ThemeColorMath.readable(accent, 3, out);
        draft.setColor(ThemeRole.OUT_ACCENT, outAccent);
        draft.setColor(ThemeRole.OUT_CHECK, outAccent);

        draft.setColor(ThemeRole.IN_BUBBLE, bubble);
        draft.setColor(ThemeRole.IN_TEXT, text);
        draft.setColor(ThemeRole.IN_SECONDARY, ThemeColorMath.readable(gray, 3, bubble));
        draft.setColor(ThemeRole.IN_ACCENT, ThemeColorMath.readable(accent, 3, bubble));

        draft.setColor(ThemeRole.PANEL, dark ? ThemeColorMath.mix(back, bubble, 0.5f) : back);
        draft.setColor(ThemeRole.PANEL_TEXT, text);
        draft.setColor(ThemeRole.PANEL_ICONS, gray);
        draft.setColor(ThemeRole.SEND, link);

        draft.wallpaper = new ThemeWallpaper();
        draft.wallpaper.colors = wallpaper.clone();
        draft.wallpaper.pattern = pattern;
        draft.wallpaper.patternAlpha = patternAlpha;

        final float[] wall = ThemeColorMath.toHsl(draft.wallpaper.averageColor());
        final boolean darkWall = ThemeColorMath.isDark(draft.wallpaper.averageColor());
        draft.setColor(ThemeRole.SERVICE, ThemeColorMath.withAlpha(ThemeColorMath.hsl(wall[0], Math.min(0.45f, wall[1]), darkWall ? 0.3f : 0.38f), darkWall ? 0.6f : 0.5f));
        draft.setColor(ThemeRole.SERVICE_TEXT, 0xffffffff);
    }
}
