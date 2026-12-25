package org.telegram.mygram.theme;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;

import org.json.JSONException;
import org.json.JSONObject;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.ImageLoader;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;

/** Themes of the editor: a json file for each and the pictures of their backgrounds. */
public class ThemeStorage {

    public static class Project {
        public final String id;
        public String name;
        /** the name of the theme in the app when the project was applied last time */
        public String appliedName;
        public ThemeDraft draft;
        public long modified;

        Project(String id, String name, ThemeDraft draft) {
            this.id = id;
            this.name = name;
            this.draft = draft;
        }

        private JSONObject toJson() throws JSONException {
            final JSONObject json = new JSONObject();
            json.put("name", name);
            json.putOpt("appliedName", appliedName);
            json.put("draft", draft.toJson());
            return json;
        }
    }

    private static final int IMAGE_SIDE = 2400;

    private static File directory() {
        final File directory = new File(ApplicationLoader.getFilesDirFixed(), "mygram_themes");
        directory.mkdirs();
        return directory;
    }

    public static Project create(ThemeDraft draft) {
        return create(draft, LocaleController.getString(R.string.MyGramThemeDefaultName));
    }

    public static Project create(ThemeDraft draft, String name) {
        return new Project(newId(), uniqueName(name, null), draft);
    }

    private static String newId() {
        return Long.toString(System.currentTimeMillis(), 36) + Integer.toString(Utilities.random.nextInt(36 * 36), 36);
    }

    /** The last changed one is the first. */
    public static ArrayList<Project> list() {
        final ArrayList<Project> result = new ArrayList<>();
        final File[] files = directory().listFiles((dir, name) -> name.endsWith(".json"));
        if (files != null) {
            for (File file : files) {
                try {
                    final JSONObject json = new JSONObject(new String(read(file), StandardCharsets.UTF_8));
                    final String fileName = file.getName();
                    final Project project = new Project(fileName.substring(0, fileName.length() - 5), json.getString("name"), ThemeDraft.fromJson(json.getJSONObject("draft")));
                    project.appliedName = json.has("appliedName") ? json.getString("appliedName") : null;
                    project.modified = file.lastModified();
                    result.add(project);
                } catch (Exception e) {
                    FileLog.e(e);
                }
            }
        }
        Collections.sort(result, (a, b) -> Long.compare(b.modified, a.modified));
        return result;
    }

    public static void save(Project project) {
        try {
            // a crash in the middle must not spoil the previous version
            final File file = new File(directory(), project.id + ".json"), temp = new File(directory(), project.id + ".tmp");
            try (FileOutputStream stream = new FileOutputStream(temp)) {
                stream.write(project.toJson().toString().getBytes(StandardCharsets.UTF_8));
            }
            if (!temp.renameTo(file)) {
                throw new IOException("can't save " + file);
            }
            project.modified = System.currentTimeMillis();
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    public static void delete(Project project) {
        new File(directory(), project.id + ".json").delete();
    }

    /** Adds a number when another project has this name: they would overwrite the theme of each other. */
    public static String uniqueName(String name, String exceptId) {
        name = name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", " ").trim();
        if (name.isEmpty()) {
            name = LocaleController.getString(R.string.MyGramThemeDefaultName);
        }
        final HashSet<String> names = new HashSet<>();
        for (Project project : list()) {
            if (!project.id.equals(exceptId)) {
                names.add(project.name.toLowerCase());
            }
        }
        String result = name;
        for (int i = 2; names.contains(result.toLowerCase()); ++i) {
            result = name + " " + i;
        }
        return result;
    }

    // pictures

    public static File imageFile(String name) {
        final File directory = new File(directory(), "images");
        directory.mkdirs();
        return new File(directory, name);
    }

    public static String saveImage(Bitmap bitmap) {
        final String name = newId() + ".jpg";
        try (FileOutputStream stream = new FileOutputStream(imageFile(name))) {
            bitmap.compress(Bitmap.CompressFormat.JPEG, 93, stream);
            return name;
        } catch (IOException e) {
            FileLog.e(e);
            return null;
        }
    }

    /** Copies a picture chosen by the user. Null when it can not be read. */
    public static String saveImage(Uri uri) {
        try {
            final Bitmap bitmap = ImageLoader.loadBitmap(null, uri, IMAGE_SIDE, IMAGE_SIDE, true);
            return bitmap == null ? null : saveImage(bitmap);
        } catch (Throwable e) {
            FileLog.e(e);
            return null;
        }
    }

    /** The picture inside a theme file. */
    static String saveImage(File theme, int offset) {
        try (FileInputStream stream = new FileInputStream(theme)) {
            stream.getChannel().position(offset);
            final Bitmap bitmap = BitmapFactory.decodeStream(stream);
            return bitmap == null ? null : saveImage(bitmap);
        } catch (Throwable e) {
            FileLog.e(e);
            return null;
        }
    }

    /** Only when no editor is open: its undo history may have pictures that are not in the files. */
    public static void deleteUnusedImages() {
        final HashSet<String> used = new HashSet<>();
        for (Project project : list()) {
            used.add(project.draft.wallpaper.image);
        }
        final File[] files = imageFile("x").getParentFile().listFiles();
        if (files != null) {
            for (File file : files) {
                if (!used.contains(file.getName())) {
                    file.delete();
                }
            }
        }
    }

    private static byte[] read(File file) throws IOException {
        final byte[] bytes = new byte[(int) file.length()];
        try (InputStream stream = new FileInputStream(file)) {
            int offset = 0, count;
            while (offset < bytes.length && (count = stream.read(bytes, offset, bytes.length - offset)) > 0) {
                offset += count;
            }
        }
        return bytes;
    }
}
