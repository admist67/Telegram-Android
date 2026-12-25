package org.telegram.mygram.theme;

import android.graphics.Bitmap;
import android.util.Log;
import android.util.SparseIntArray;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeColors;

import java.io.File;

/** Test only. */
public class StudioCheck {
    private static int failures;

    public static void run() {
        try {
            for (ThemeDraft.Base base : ThemeDraft.Base.values()) {
                check("base " + base, new ThemeDraft(base));
            }
            for (ThemePalette.Preset preset : ThemePalette.PRESETS) {
                final ThemeDraft draft = new ThemeDraft(ThemeDraft.Base.DAY);
                preset.palette.applyTo(draft);
                check("preset " + org.telegram.messenger.LocaleController.getString(preset.title), draft);
                for (int accent : new int[]{0xffe8a317, 0xff2fa866, 0xffffffff, 0xff000000}) {
                    final ThemeDraft copy = draft.copy();
                    copy.setColor(ThemeRole.ACCENT, accent);
                    final int before = copy.findProblems().size();
                    copy.fixProblems();
                    expect(copy.findProblems().isEmpty(), "fix after accent " + ThemeColorMath.toHex(accent) + " had " + before + ": " + names(copy));
                }
            }
            for (int i = 0; i < 400; ++i) {
                final ThemeDraft draft = new ThemeDraft(ThemeDraft.Base.DAY);
                ThemePalette.random(i % 2 == 0).applyTo(draft);
                if (i < 40) check("random " + i, draft);
                expect(draft.findProblems().isEmpty(), "random problems " + names(draft));
            }
            Log.i("StudioCheck", "finished, failures: " + failures);
        } catch (Throwable e) {
            Log.e("StudioCheck", "finished with a crash", e);
        }
    }

    private static String names(ThemeDraft draft) {
        final StringBuilder s = new StringBuilder();
        for (ThemeDraft.Problem p : draft.findProblems()) {
            s.append(p.text).append(' ');
        }
        return s.toString();
    }

    private static void expect(boolean ok, String what) {
        if (!ok) {
            failures++;
            Log.e("StudioCheck", "FAILED " + what);
        }
    }

    private static void check(String name, ThemeDraft draft) throws Exception {
        final long start = System.currentTimeMillis();
        final File file = new File(ApplicationLoader.applicationContext.getCacheDir(), "check.attheme");
        draft.writeTheme(file);
        final long time = System.currentTimeMillis() - start;
        final SparseIntArray colors = Theme.getThemeFileValues(file, null, null);
        int wrong = 0;
        for (int key : ThemeDraft.editableKeys()) {
            // the rule of the app: the theme, the fallback key, the default
            int shown;
            if (colors.indexOfKey(key) >= 0) {
                shown = colors.get(key);
            } else {
                final int fallback = Theme.getFallbackKeys().get(key, -1);
                shown = fallback != -1 && colors.indexOfKey(fallback) >= 0 ? colors.get(fallback) : Theme.getDefaultColor(key);
            }
            if (shown != draft.getColor(key) && key != Theme.key_chat_serviceBackground && key != Theme.key_chat_serviceBackgroundSelected) {
                if (wrong++ < 4) {
                    Log.e("StudioCheck", name + ": " + ThemeColors.getStringName(key) + " file " + ThemeColorMath.toHex(shown) + " preview " + ThemeColorMath.toHex(draft.getColor(key)));
                }
            }
        }
        expect(wrong == 0, name + ": different colors " + wrong);
        final ThemeDraft again = ThemeDraft.fromJson(new org.json.JSONObject(draft.toJson().toString()));
        final ThemeDraft imported = ThemeDraft.fromThemeFile(file);
        int json = 0, file2 = 0;
        for (int key : ThemeDraft.editableKeys()) {
            json += again.getColor(key) != draft.getColor(key) ? 1 : 0;
            if (key != Theme.key_chat_serviceBackground && key != Theme.key_chat_serviceBackgroundSelected) {
                file2 += imported.getColor(key) != draft.getColor(key) ? 1 : 0;
            }
        }
        expect(json == 0, name + ": json differs " + json);
        expect(file2 == 0, name + ": import differs " + file2);
        expect(again.wallpaper.cacheKey().equals(draft.wallpaper.cacheKey()), name + ": wallpaper of json");
        expect(imported.wallpaper.isPicture() == draft.wallpaper.needsBitmap(), name + ": wallpaper of the file");
        Log.i("StudioCheck", name + " dark=" + draft.isDark() + " size=" + file.length() / 1024 + "K " + time + "ms problems: " + names(draft));
    }
}
