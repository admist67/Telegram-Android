package org.telegram.mygram.theme;

import android.graphics.Color;

import androidx.core.graphics.ColorUtils;

import java.util.Locale;

public class ThemeColorMath {

    public static int withAlpha(int color, float multiplier) {
        return ColorUtils.setAlphaComponent(color, Math.round(Color.alpha(color) * multiplier));
    }

    public static int opaque(int color) {
        return color | 0xff000000;
    }

    public static int darker(int color, float amount) {
        return ColorUtils.setAlphaComponent(ColorUtils.blendARGB(opaque(color), Color.BLACK, amount), Color.alpha(color));
    }

    public static int mix(int from, int to, float amount) {
        return ColorUtils.blendARGB(from, to, amount);
    }

    /** @param h 0..360 (any value is wrapped), s and l 0..1 */
    public static int hsl(float h, float s, float l) {
        h %= 360;
        return ColorUtils.HSLToColor(new float[]{h < 0 ? h + 360 : h, clamp(s), clamp(l)});
    }

    public static float[] toHsl(int color) {
        final float[] hsl = new float[3];
        ColorUtils.colorToHSL(color, hsl);
        return hsl;
    }

    public static float clamp(float value) {
        return Math.max(0, Math.min(1, value));
    }

    public static boolean isDark(int color) {
        return ColorUtils.calculateLuminance(opaque(color)) < 0.35;
    }

    /** WCAG contrast, 1..21 */
    public static double contrast(int foreground, int background) {
        final int back = opaque(background);
        return ColorUtils.calculateContrast(foreground, back);
    }

    /** White or almost black, whatever is easier to read on all of the backgrounds. */
    public static int textOn(int... backgrounds) {
        return worst(Color.WHITE, backgrounds) >= Math.min(3, worst(0xff16181c, backgrounds)) ? Color.WHITE : 0xff16181c;
    }

    public static double worst(int foreground, int... backgrounds) {
        double result = 21;
        for (int background : backgrounds) {
            result = Math.min(result, contrast(foreground, background));
        }
        return result;
    }

    /** Moves the color with the accent when it has nearly the same hue. Its lightness stays, so what was readable remains so. */
    public static int shift(int color, int oldAccent, int newAccent) {
        if (opaque(color) == opaque(oldAccent)) {
            return ColorUtils.setAlphaComponent(newAccent, Color.alpha(color));
        }
        final float[] hsl = toHsl(color), from = toHsl(oldAccent), to = toHsl(newAccent);
        final float distance = Math.abs(hsl[0] - from[0]) % 360;
        if (hsl[1] < 0.03f || Math.min(distance, 360 - distance) > 40) {
            return color;
        }
        final int result = hsl(hsl[0] + to[0] - from[0], from[1] < 0.05f ? to[1] : hsl[1] * Math.min(2, to[1] / from[1]), hsl[2]);
        return ColorUtils.setAlphaComponent(result, Color.alpha(color));
    }

    /** The nearest lightness of the same hue that has the contrast; white or black when there is none. */
    public static int readable(int color, double ratio, int... backgrounds) {
        if (worst(color, backgrounds) >= ratio) {
            return color;
        }
        final float[] hsl = toHsl(color);
        final float start = hsl[2];
        for (int step = 1; step <= 50; ++step) {
            for (int sign = -1; sign <= 1; sign += 2) {
                hsl[2] = start + sign * step * 0.02f;
                if (hsl[2] < 0 || hsl[2] > 1) {
                    continue;
                }
                final int candidate = ColorUtils.HSLToColor(hsl);
                if (worst(candidate, backgrounds) >= ratio) {
                    return candidate;
                }
            }
        }
        return worst(Color.WHITE, backgrounds) >= worst(Color.BLACK, backgrounds) ? Color.WHITE : Color.BLACK;
    }

    public static String toHex(int color) {
        return Color.alpha(color) == 255 ?
            String.format(Locale.US, "#%06X", color & 0xffffff) :
            String.format(Locale.US, "#%08X", color);
    }

    /** RGB, RRGGBB or AARRGGBB with or without #; null when it is not a color. */
    public static Integer parseHex(String text) {
        if (text == null) {
            return null;
        }
        String hex = text.trim();
        if (hex.startsWith("#")) {
            hex = hex.substring(1);
        }
        if (!hex.matches("[0-9a-fA-F]{3}|[0-9a-fA-F]{6}|[0-9a-fA-F]{8}")) {
            return null;
        }
        if (hex.length() == 3) {
            hex = "" + hex.charAt(0) + hex.charAt(0) + hex.charAt(1) + hex.charAt(1) + hex.charAt(2) + hex.charAt(2);
        }
        final int value = (int) Long.parseLong(hex, 16);
        return hex.length() == 6 ? opaque(value) : value;
    }
}
