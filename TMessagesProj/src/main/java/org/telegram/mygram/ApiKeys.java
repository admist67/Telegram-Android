package org.telegram.mygram;

import android.content.Context;
import android.content.SharedPreferences;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.BuildVars;

import java.util.regex.Pattern;

/**
 * api_id / api_hash entered by the user on this device (https://my.telegram.org).
 * They live only in app-private preferences: not in the sources, not in the APK, not in the cloud backup.
 * {@link #load} puts them into {@link BuildVars} once per process; new keys take effect after a restart.
 */
public class ApiKeys {

    private static final String PREFERENCES = "mygram_api_keys";
    private static final String KEY_ID = "api_id";
    private static final String KEY_HASH = "api_hash";

    private static final Pattern HASH_PATTERN = Pattern.compile("[0-9a-f]{32}");

    private static SharedPreferences getPreferences(Context context) {
        return context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE);
    }

    /** Must run in Application.onCreate, before anything that can touch the network. */
    public static void load(Context context) {
        try {
            final SharedPreferences preferences = getPreferences(context);
            final int id = preferences.getInt(KEY_ID, 0);
            final String hash = preferences.getString(KEY_HASH, "");
            if (id > 0 && isValidHash(hash)) {
                BuildVars.APP_ID = id;
                BuildVars.APP_HASH = hash;
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /** Whether this process runs with keys. Never changes during the life of the process. */
    public static boolean isConfigured() {
        return BuildVars.APP_ID > 0;
    }

    /** Synchronous: the process is restarted right after it. */
    public static boolean save(int id, String hash) {
        return getPreferences(ApplicationLoader.applicationContext).edit()
            .putInt(KEY_ID, id)
            .putString(KEY_HASH, hash)
            .commit();
    }

    /** @return 0 when the text is not an api_id */
    public static int parseId(String text) {
        try {
            return Math.max(0, Integer.parseInt(text.trim()));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public static boolean isValidHash(String hash) {
        return hash != null && HASH_PATTERN.matcher(hash).matches();
    }
}
