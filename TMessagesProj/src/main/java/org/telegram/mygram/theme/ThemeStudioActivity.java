package org.telegram.mygram.theme;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.formatString;
import static org.telegram.messenger.LocaleController.getString;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.PorterDuff;
import android.graphics.Typeface;
import android.net.Uri;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.core.content.FileProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.ActionBarMenu;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeColors;
import org.telegram.ui.Components.AlertsCreator;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.EditTextBoldCursor;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.SeekBarView;
import org.telegram.ui.Components.Switch;
import org.telegram.ui.ThemePreviewActivity;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;

/**
 * "Theme studio": a preview at the top, a panel with everything that can be changed at the bottom.
 * The result is a usual theme of the app, so the editors of the app can work with it too.
 */
public class ThemeStudioActivity extends BaseFragment implements ThemePreviewView.Delegate {

    private static final int MENU_UNDO = 1, MENU_REDO = 2, MENU_MORE = 3, MENU_PROJECTS = 4, MENU_NEW = 5, MENU_COPY = 6, MENU_RENAME = 7,
        MENU_REAL_PREVIEW = 8, MENU_NIGHT = 9, MENU_SHARE = 10, MENU_IMPORT = 11;
    private static final int REQUEST_WALLPAPER = 7301, REQUEST_PALETTE = 7302, REQUEST_THEME = 7303;

    private static final int TAB_STYLE = 0, TAB_INTERFACE = 1, TAB_MESSAGES = 2, TAB_WALLPAPER = 3, TAB_ALL = 4;
    private static final int[] TABS = {R.string.MyGramThemeTabStyle, R.string.MyGramThemeTabInterface, R.string.MyGramThemeTabMessages, R.string.MyGramThemeTabWallpaper, R.string.MyGramThemeTabAll};
    private static final int[] PAGES = {R.string.MyGramThemePageChat, R.string.MyGramThemePageDialogs, R.string.MyGramThemePageSettings};

    private static final int HISTORY_SIZE = 60;

    private ThemeStorage.Project project;
    private ThemeDraft draft;
    private final ArrayDeque<ThemeDraft> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();
    /** The draft before the change that is being made: a slider is dragged or the color picker is open. */
    private ThemeDraft before;

    private int page = ThemePreviewView.PAGE_CHAT;
    private int tab = TAB_STYLE;
    private String search = "";
    private boolean onlyChanged;

    private Root root;
    private ThemePreviewView preview;
    private FrameLayout panel;
    private LinearLayout pageTabs, panelTabs;
    private FrameLayout tabContent;
    private ScrollView tabScroll;
    private ImageView expandButton;
    private ActionBarMenuItem undoItem, redoItem;
    private ThemeColorPicker picker;

    /** 1: the panel is open, 0: the preview takes the whole screen */
    private float panelProgress = 1;
    private boolean expanded;
    private ValueAnimator expandAnimator;

    @Override
    public boolean onFragmentCreate() {
        ThemeStorage.deleteUnusedImages();
        final ArrayList<ThemeStorage.Project> projects = ThemeStorage.list();
        final String last = preferences().getString("last", null);
        for (ThemeStorage.Project item : projects) {
            if (item.id.equals(last)) {
                project = item;
            }
        }
        if (project == null) {
            project = ThemeStorage.create(new ThemeDraft(ThemeDraft.Base.CURRENT));
        }
        draft = project.draft;
        return super.onFragmentCreate();
    }

    @Override
    public void onFragmentDestroy() {
        super.onFragmentDestroy();
        saveNow();
    }

    @Override
    public void onPause() {
        super.onPause();
        saveNow();
    }

    private static SharedPreferences preferences() {
        return ApplicationLoader.applicationContext.getSharedPreferences("mygram_themes", Context.MODE_PRIVATE);
    }

    // view

    @Override
    public View createView(Context context) {
        // the real message cells of the preview in the app need them, usually the chat list does it
        Theme.createChatResources(context, false);
        picker = null;
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setAllowOverlayTitle(false);
        actionBar.setTitle(getString(R.string.MyGramThemeStudio));
        final ActionBarMenu menu = actionBar.createMenu();
        undoItem = menu.addItem(MENU_UNDO, R.drawable.iv_undo);
        undoItem.setContentDescription(getString(R.string.Undo));
        redoItem = menu.addItem(MENU_REDO, R.drawable.iv_redo);
        redoItem.setContentDescription(getString(R.string.MyGramThemeRedo));
        final ActionBarMenuItem more = menu.addItem(MENU_MORE, R.drawable.ic_ab_other);
        more.setContentDescription(getString(R.string.AccDescrMoreOptions));
        more.addSubItem(MENU_PROJECTS, R.drawable.msg_theme, getString(R.string.MyGramThemeProjects));
        more.addSubItem(MENU_NEW, R.drawable.msg_add, getString(R.string.MyGramThemeNew));
        more.addSubItem(MENU_COPY, R.drawable.msg_copy, getString(R.string.MyGramThemeDuplicate));
        more.addSubItem(MENU_RENAME, R.drawable.msg_edit, getString(R.string.Rename));
        more.addSubItem(MENU_REAL_PREVIEW, R.drawable.msg_view_file, getString(R.string.MyGramThemeRealPreview));
        more.addSubItem(MENU_NIGHT, R.drawable.msg_download_settings, getString(R.string.MyGramThemeMakeNight));
        more.addSubItem(MENU_SHARE, R.drawable.msg_share, getString(R.string.ShareFile));
        more.addSubItem(MENU_IMPORT, R.drawable.msg_download, getString(R.string.MyGramThemeImport));
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                onMenuClick(id);
            }
        });

        root = new Root(context);
        root.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite));

        final LinearLayout previewHeader = new LinearLayout(context);
        previewHeader.setGravity(Gravity.CENTER_VERTICAL);
        previewHeader.setPadding(dp(8), 0, dp(4), 0);
        pageTabs = new LinearLayout(context);
        previewHeader.addView(pageTabs, LayoutHelper.createLinear(0, 32, 1f));
        for (int i = 0; i < PAGES.length; ++i) {
            final int index = i;
            pageTabs.addView(chip(context, getString(PAGES[i]), v -> preview.setPage(index)), LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, 32));
        }
        expandButton = new ImageView(context);
        expandButton.setScaleType(ImageView.ScaleType.CENTER);
        expandButton.setColorFilter(Theme.getColor(Theme.key_windowBackgroundWhiteGrayIcon), PorterDuff.Mode.SRC_IN);
        expandButton.setBackground(Theme.createSelectorDrawable(Theme.getColor(Theme.key_listSelector), 1));
        expandButton.setOnClickListener(v -> setExpanded(!expanded));
        previewHeader.addView(expandButton, LayoutHelper.createLinear(44, 40));
        root.header = previewHeader;
        root.addView(previewHeader);

        preview = new ThemePreviewView(context, draft, page, this);
        root.addView(preview);

        panel = new FrameLayout(context);
        final LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        panelTabs = new LinearLayout(context);
        panelTabs.setPadding(dp(8), 0, dp(8), 0);
        for (int i = 0; i < TABS.length; ++i) {
            final int index = i;
            panelTabs.addView(chip(context, getString(TABS[i]), v -> setTab(index)), LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, 34));
        }
        content.addView(horizontalScroll(panelTabs), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 34, 0, 8, 0, 4));
        tabContent = new FrameLayout(context);
        content.addView(tabContent, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 0, 1f));

        final LinearLayout buttons = new LinearLayout(context);
        buttons.setPadding(dp(12), dp(6), dp(12), dp(8));
        buttons.addView(button(context, getString(R.string.MyGramThemeApply), true, v -> apply(false)), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 44));
        content.addView(buttons, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 58));
        panel.addView(content, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        root.addView(panel);

        updateExpandButton();
        onPageChanged(page);
        setTab(tab);
        updateTitle();
        return fragmentView = root;
    }

    /** The preview and the panel share the height; when the keyboard leaves little of it, the panel takes everything. */
    private class Root extends ViewGroup {
        View header;

        Root(Context context) {
            super(context);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            final int width = MeasureSpec.getSize(widthMeasureSpec), height = MeasureSpec.getSize(heightMeasureSpec);
            final boolean onlyPanel = height < dp(520) && !expanded;
            final int headerHeight = onlyPanel ? 0 : dp(44);
            final int fullPanel = onlyPanel ? height : Math.min(dp(420), Math.round(height * 0.52f));
            final int previewHeight = onlyPanel ? 0 : height - headerHeight - Math.round(fullPanel * panelProgress) - dp(4 + 4 * (1 - panelProgress));
            header.measure(exactly(width), exactly(headerHeight));
            preview.measure(exactly(width - dp(24)), exactly(Math.max(0, previewHeight)));
            panel.measure(exactly(width), exactly(fullPanel));
            setMeasuredDimension(width, height);
        }

        private int exactly(int size) {
            return MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY);
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            final int width = r - l, height = b - t;
            header.layout(0, 0, width, header.getMeasuredHeight());
            preview.layout(dp(12), header.getMeasuredHeight(), width - dp(12), header.getMeasuredHeight() + preview.getMeasuredHeight());
            final int top = height - Math.round(panel.getMeasuredHeight() * panelProgress);
            panel.layout(0, top, width, top + panel.getMeasuredHeight());
        }
    }

    private void setExpanded(boolean value) {
        if (expanded == value) {
            return;
        }
        AndroidUtilities.hideKeyboard(root);
        expanded = value;
        updateExpandButton();
        if (expandAnimator != null) {
            expandAnimator.cancel();
        }
        expandAnimator = ValueAnimator.ofFloat(panelProgress, expanded ? 0 : 1);
        expandAnimator.addUpdateListener(a -> {
            panelProgress = (float) a.getAnimatedValue();
            root.requestLayout();
        });
        expandAnimator.setDuration(300);
        expandAnimator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
        expandAnimator.start();
    }

    private void updateExpandButton() {
        expandButton.setImageResource(expanded ? R.drawable.msg_customize : R.drawable.iv_fullscreen);
        expandButton.setContentDescription(getString(expanded ? R.string.MyGramThemeShowPanel : R.string.MyGramThemeFullPreview));
    }

    private void updateTitle() {
        actionBar.setSubtitle(project.name);
        undoItem.setAlpha(undo.isEmpty() ? 0.35f : 1);
        undoItem.setEnabled(!undo.isEmpty());
        redoItem.setAlpha(redo.isEmpty() ? 0.35f : 1);
        redoItem.setEnabled(!redo.isEmpty());
    }

    // changes

    /** One change that can be undone. */
    private void change(Runnable action) {
        closePicker(true);
        begin();
        action.run();
        commit();
        updatePanel();
    }

    /** Begins a change that has many steps. */
    private void begin() {
        if (before == null) {
            before = draft.copy();
        }
    }

    private void commit() {
        if (before == null) {
            return;
        }
        undo.addLast(before);
        if (undo.size() > HISTORY_SIZE) {
            undo.removeFirst();
        }
        redo.clear();
        before = null;
        onDraftChanged();
    }

    private void setDraft(ThemeDraft newDraft) {
        draft = project.draft = newDraft;
        if (preview != null) {
            preview.setDraft(draft);
        }
    }

    private void onDraftChanged() {
        preview.update();
        updateTitle();
        AndroidUtilities.cancelRunOnUIThread(save);
        AndroidUtilities.runOnUIThread(save, 700);
        needsSave = true;
    }

    private boolean needsSave;
    private final Runnable save = this::saveNow;

    private void saveNow() {
        AndroidUtilities.cancelRunOnUIThread(save);
        if (!needsSave || project == null) {
            return;
        }
        needsSave = false;
        ThemeStorage.save(project);
        preferences().edit().putString("last", project.id).apply();
    }

    private void moveInHistory(ArrayDeque<ThemeDraft> from, ArrayDeque<ThemeDraft> to) {
        closePicker(true);
        if (from.isEmpty()) {
            return;
        }
        to.addLast(draft);
        setDraft(from.removeLast());
        onDraftChanged();
        updatePanel();
    }

    private void openProject(ThemeStorage.Project newProject, boolean isNew) {
        closePicker(true);
        saveNow();
        undo.clear();
        redo.clear();
        project = newProject;
        setDraft(project.draft);
        if (isNew) {
            onDraftChanged();
        } else {
            preferences().edit().putString("last", project.id).apply();
        }
        updateTitle();
        updatePanel();
    }

    // panel

    private void setTab(int newTab) {
        closePicker(true);
        final boolean changed = tab != newTab;
        tab = newTab;
        selectChip(panelTabs, tab);
        final View chip = panelTabs.getChildAt(tab);
        chip.post(() -> ((HorizontalScrollView) panelTabs.getParent()).smoothScrollTo(chip.getLeft() - dp(60), 0));
        if (changed) {
            AndroidUtilities.hideKeyboard(root);
            tabScroll = null;
        }
        updatePanel();
    }

    /** Where the horizontal lists are scrolled: the panel is built anew after each change. */
    private final HashMap<String, Integer> stripScrolls = new HashMap<>();

    private void updatePanel() {
        if (panel == null) {
            return;
        }
        final int scroll = tabScroll == null ? 0 : tabScroll.getScrollY();
        if (tabScroll != null) {
            final ViewGroup old = (ViewGroup) tabScroll.getChildAt(0);
            for (int i = 0; i < old.getChildCount(); ++i) {
                final View view = old.getChildAt(i);
                if (view instanceof HorizontalScrollView && view.getTag() != null) {
                    stripScrolls.put((String) view.getTag(), view.getScrollX());
                }
            }
        }
        tabContent.removeAllViews();
        final Context context = tabContent.getContext();
        if (tab == TAB_ALL) {
            tabScroll = null;
            tabContent.addView(createAllColors(context), LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
            return;
        }
        final LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(0, 0, 0, dp(12));
        if (tab == TAB_STYLE) {
            fillStyle(layout);
        } else if (tab == TAB_INTERFACE) {
            addRoles(layout, ThemeRole.Group.MAIN);
            addRoles(layout, ThemeRole.Group.ELEMENTS);
        } else if (tab == TAB_MESSAGES) {
            fillMessages(layout);
        } else {
            fillWallpaper(layout);
        }
        final ScrollView newScroll = tabScroll = new ScrollView(context);
        newScroll.setVerticalScrollBarEnabled(false);
        newScroll.addView(layout);
        tabContent.addView(newScroll, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        if (scroll > 0) {
            scrollBeforeDraw(newScroll, 0, scroll);
        }
    }

    private static void scrollBeforeDraw(View view, int x, int y) {
        view.getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                view.getViewTreeObserver().removeOnPreDrawListener(this);
                view.scrollTo(x, y);
                return true;
            }
        });
    }

    private HorizontalScrollView strip(View content, String name) {
        final HorizontalScrollView scroll = horizontalScroll(content);
        scroll.setTag(name);
        final Integer x = stripScrolls.get(name);
        if (x != null && x > 0) {
            scroll.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                @Override
                public void onViewAttachedToWindow(View v) {
                    v.removeOnAttachStateChangeListener(this);
                    scrollBeforeDraw(v, x, 0);
                }

                @Override
                public void onViewDetachedFromWindow(View v) {
                }
            });
        }
        return scroll;
    }

    private void fillStyle(LinearLayout layout) {
        final Context context = layout.getContext();
        addHeader(layout, R.string.MyGramThemePresets);
        final LinearLayout presets = new LinearLayout(context);
        presets.setPadding(dp(12), 0, dp(12), 0);
        for (ThemePalette.Preset preset : ThemePalette.PRESETS) {
            final ThemePalette palette = preset.palette;
            final ThemeWallpaper wallpaper = new ThemeWallpaper();
            wallpaper.colors = palette.wallpaper;
            wallpaper.pattern = palette.pattern;
            wallpaper.patternAlpha = palette.patternAlpha;
            final int in = palette.inBubble != 0 ? palette.inBubble : 0xffffffff;
            final ThemeViews.Thumb thumb = new ThemeViews.Thumb(context, wallpaper, palette.out, in, palette.accent, false);
            presets.addView(titled(thumb, getString(preset.title), 72, 92, v -> change(() -> palette.applyTo(draft))));
        }
        layout.addView(strip(presets, "presets"), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 114));

        final LinearLayout actions = new LinearLayout(context);
        actions.setPadding(dp(12), 0, dp(12), 0);
        actions.addView(button(context, getString(R.string.MyGramThemeRandom), false, v -> change(() -> ThemePalette.random(draft.isDark()).applyTo(draft))),
            LayoutHelper.createLinear(0, 40, 1f, 0, 0, 4, 0));
        actions.addView(button(context, getString(R.string.MyGramThemeFromPhoto), false, v -> pickFile("image/*", REQUEST_PALETTE)),
            LayoutHelper.createLinear(0, 40, 1f, 4, 0, 0, 0));
        layout.addView(actions, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 40, 0, 8, 0, 0));

        addHeader(layout, R.string.MyGramThemeAccent);
        final LinearLayout accents = new LinearLayout(context);
        accents.setPadding(dp(12), 0, dp(12), 0);
        final ColorTarget accentTarget = new RoleTarget(ThemeRole.ACCENT);
        boolean found = false;
        for (int color : ACCENTS) {
            final ThemeViews.Circle circle = new ThemeViews.Circle(context, color, 17);
            circle.setChosen(color == draft.getAccent());
            found |= color == draft.getAccent();
            circle.setOnClickListener(v -> change(() -> draft.setColor(ThemeRole.ACCENT, color)));
            accents.addView(circle, LayoutHelper.createLinear(42, 42));
        }
        final ThemeViews.Circle own = new ThemeViews.Circle(context, draft.getAccent(), 17);
        own.setChosen(true);
        if (!found) {
            accents.addView(own, 0, LayoutHelper.createLinear(42, 42));
            own.setOnClickListener(v -> openPicker(accentTarget));
        }
        final TextView custom = chip(context, getString(R.string.MyGramThemeOwnColor), v -> openPicker(accentTarget));
        accents.addView(custom, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, 34, 0f, 4, 4, 0, 4));
        styleChip(custom, true);
        layout.addView(strip(accents, "accents"), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 42));

        addHeader(layout, R.string.MyGramThemeReadability);
        final ArrayList<ThemeDraft.Problem> problems = draft.findProblems();
        if (problems.isEmpty()) {
            addInfo(layout, getString(R.string.MyGramThemeReadabilityOk));
        } else {
            final StringBuilder names = new StringBuilder();
            for (ThemeDraft.Problem problem : problems) {
                names.append(names.length() == 0 ? "" : ", ").append(fullTitle(problem.text));
            }
            addInfo(layout, formatString(R.string.MyGramThemeReadabilityBad, names));
            final LinearLayout fix = new LinearLayout(context);
            fix.addView(button(context, getString(R.string.MyGramThemeReadabilityFix), false, v -> change(draft::fixProblems)), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 40));
            layout.addView(fix, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 40, 12, 8, 12, 0));
        }

        addHeader(layout, R.string.MyGramThemeBase);
        final LinearLayout bases = new LinearLayout(context);
        bases.setPadding(dp(8), 0, dp(8), 0);
        final ThemeDraft.Base[] values = {ThemeDraft.Base.CURRENT, ThemeDraft.Base.CLASSIC, ThemeDraft.Base.DAY, ThemeDraft.Base.DARK, ThemeDraft.Base.NIGHT};
        final int[] titles = {R.string.MyGramThemeBaseCurrent, R.string.MyGramThemeBaseClassic, R.string.MyGramThemeBaseDay, R.string.MyGramThemeBaseDark, R.string.MyGramThemeBaseNight};
        for (int i = 0; i < values.length; ++i) {
            final ThemeDraft.Base base = values[i];
            final TextView chip = chip(context, getString(titles[i]), v -> change(() -> draft.setBase(base)));
            styleChip(chip, draft.getBase() == base);
            bases.addView(chip, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, 34));
        }
        layout.addView(strip(bases, "bases"), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 34));
        addInfo(layout, getString(R.string.MyGramThemeBaseInfo));
    }

    private static final int[] ACCENTS = {0xff2f8be6, 0xff14a5b8, 0xff2fa866, 0xff8fae2f, 0xffe8a317, 0xffe8663c, 0xffdf4a5f, 0xffd9508f, 0xffa95be0, 0xff6f5fe8, 0xff6d7f94};

    private void fillMessages(LinearLayout layout) {
        final Context context = layout.getContext();
        addHeader(layout, R.string.MyGramThemeGroupOut);
        final int count = draft.getOutColorsCount();
        final LinearLayout counts = new LinearLayout(context);
        counts.setPadding(dp(8), 0, dp(8), 0);
        final int[] titles = {R.string.MyGramThemeOneColor, R.string.MyGramThemeTwoColors, R.string.MyGramThemeThreeColors, R.string.MyGramThemeFourColors};
        for (int i = 1; i <= titles.length; ++i) {
            final int number = i;
            final TextView chip = chip(context, getString(titles[i - 1]), v -> change(() -> draft.setOutColorsCount(number)));
            styleChip(chip, count == i);
            counts.addView(chip, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, 34));
        }
        layout.addView(strip(counts, "counts"), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 34, 0, 0, 0, 4));
        final ArrayList<ThemeRole> outRoles = ThemeRole.Group.OUT.roles();
        for (int i = count; i < ThemeDraft.OUT_BUBBLES.length; ++i) {
            outRoles.remove(ThemeDraft.OUT_BUBBLES[i]);
        }
        addRoles(layout, outRoles);
        if (count > 2) {
            addSwitch(layout, getString(R.string.MyGramThemeAnimated), draft.animatedBubbles, value -> change(() -> draft.animatedBubbles = value));
        }

        addRoles(layout, ThemeRole.Group.IN);
        addHeader(layout, R.string.MyGramThemeForm);
        addSlider(layout, getString(R.string.BubbleRadius), 0, 17, draft.bubbleRadius, value -> String.valueOf(Math.round(value)), value -> draft.bubbleRadius = Math.round(value));
        addSlider(layout, getString(R.string.TextSizeHeader), 12, 30, draft.fontSize, value -> String.valueOf(Math.round(value)), value -> draft.fontSize = Math.round(value));
        addInfo(layout, getString(R.string.MyGramThemeFormInfo));
        addRoles(layout, ThemeRole.Group.CHAT);
    }

    private void fillWallpaper(LinearLayout layout) {
        final Context context = layout.getContext();
        final ThemeWallpaper wallpaper = draft.wallpaper;
        final LinearLayout kinds = new LinearLayout(context);
        kinds.setPadding(dp(8), 0, dp(8), 0);
        final TextView colors = chip(context, getString(R.string.MyGramThemeWallpaperColors), v -> {
            if (draft.wallpaper.isPicture()) {
                change(() -> draft.wallpaper.image = null);
            }
        });
        styleChip(colors, !wallpaper.isPicture());
        kinds.addView(colors, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, 34));
        final TextView photo = chip(context, getString(R.string.MyGramThemeWallpaperPhoto), v -> pickFile("image/*", REQUEST_WALLPAPER));
        styleChip(photo, wallpaper.isPicture());
        kinds.addView(photo, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, 34));
        layout.addView(kinds, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 34, 0, 6, 0, 0));

        final Format percent = value -> Math.round(value * 100) + "%";
        if (wallpaper.isPicture()) {
            addSlider(layout, getString(R.string.MyGramThemeBlur), 0, 1, wallpaper.imageBlur, percent, value -> draft.wallpaper.imageBlur = value);
            addSlider(layout, getString(R.string.MyGramThemeDim), 0, 0.9f, wallpaper.imageDim, percent, value -> draft.wallpaper.imageDim = value);
            final LinearLayout other = new LinearLayout(context);
            other.addView(button(context, getString(R.string.MyGramThemeOtherPhoto), false, v -> pickFile("image/*", REQUEST_WALLPAPER)), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 40));
            layout.addView(other, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 40, 12, 8, 12, 0));
            return;
        }

        addHeader(layout, R.string.MyGramThemeWallpaperColors);
        final LinearLayout row = new LinearLayout(context);
        row.setPadding(dp(12), 0, dp(12), 0);
        for (int i = 0; i < wallpaper.colors.length; ++i) {
            final int index = i;
            final ThemeViews.Circle circle = new ThemeViews.Circle(context, wallpaper.color(i), 19);
            circle.setOnClickListener(v -> openPicker(new WallpaperTarget(index)));
            row.addView(circle, LayoutHelper.createLinear(46, 46));
        }
        if (wallpaper.colors.length < ThemeWallpaper.MAX_COLORS) {
            row.addView(iconButton(context, R.drawable.msg_add, R.string.MyGramThemeAddColor, v -> change(() -> {
                final int[] old = draft.wallpaper.colors, now = Arrays.copyOf(old, old.length + 1);
                final float[] hsl = ThemeColorMath.toHsl(old[old.length - 1]);
                now[old.length] = ThemeColorMath.hsl(hsl[0] + 30, hsl[1], hsl[2] > 0.9f ? hsl[2] - 0.08f : hsl[2] + 0.04f);
                draft.wallpaper.colors = now;
            })), LayoutHelper.createLinear(42, 46));
        }
        if (wallpaper.colors.length > 1) {
            row.addView(iconButton(context, R.drawable.msg_delete, R.string.MyGramThemeRemoveColor, v -> change(() ->
                draft.wallpaper.colors = Arrays.copyOf(draft.wallpaper.colors, draft.wallpaper.colors.length - 1))), LayoutHelper.createLinear(42, 46));
            row.addView(iconButton(context, R.drawable.msg_retry, R.string.MyGramThemeRotate, v -> change(() -> {
                // the first color goes to the end: the places of the colors change
                final int[] old = draft.wallpaper.colors, now = new int[old.length];
                for (int i = 0; i < old.length; ++i) {
                    now[i] = old[(i + 1) % old.length];
                }
                draft.wallpaper.colors = now;
            })), LayoutHelper.createLinear(42, 46));
        }
        layout.addView(strip(row, "wallpaper"), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 46));
        if (wallpaper.colors.length == 2) {
            // more colors are a cloud without a direction
            addSlider(layout, getString(R.string.MyGramThemeAngle), 0, 7, Math.round(wallpaper.rotation / 45f), value -> Math.round(value) * 45 + "°", value -> draft.wallpaper.rotation = Math.round(value) * 45);
        }

        addHeader(layout, R.string.MyGramThemePattern);
        final LinearLayout patterns = new LinearLayout(context);
        patterns.setPadding(dp(12), 0, dp(12), 0);
        for (int i = 0; i < ThemeWallpaper.PATTERNS_COUNT; ++i) {
            final int pattern = i;
            final ThemeWallpaper sample = wallpaper.copy();
            sample.pattern = pattern;
            sample.patternScale = 1;
            sample.patternAlpha = 0.7f;
            final ThemeViews.Thumb thumb = new ThemeViews.Thumb(context, sample, null, 0, 0, wallpaper.pattern == pattern);
            patterns.addView(titled(thumb, getString(PATTERN_TITLES[i]), 62, 62, v -> change(() -> draft.wallpaper.pattern = pattern)));
        }
        layout.addView(strip(patterns, "patterns"), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 84));
        if (wallpaper.pattern != ThemeWallpaper.PATTERN_NONE) {
            addSlider(layout, getString(R.string.MyGramThemePatternAlpha), 0.05f, 1, wallpaper.patternAlpha, percent, value -> draft.wallpaper.patternAlpha = value);
            addSlider(layout, getString(R.string.MyGramThemePatternScale), 0.5f, 2, wallpaper.patternScale, percent, value -> draft.wallpaper.patternScale = value);
        }
    }

    private static final int[] PATTERN_TITLES = {R.string.MyGramThemePatternNone, R.string.MyGramThemePatternDots, R.string.MyGramThemePatternGrid, R.string.MyGramThemePatternLines,
        R.string.MyGramThemePatternWaves, R.string.MyGramThemePatternZigzag, R.string.MyGramThemePatternRings, R.string.MyGramThemePatternHexagons, R.string.MyGramThemePatternPluses,
        R.string.MyGramThemePatternStars, R.string.MyGramThemePatternHearts, R.string.MyGramThemePatternConfetti};

    private View createAllColors(Context context) {
        final LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        final KeysAdapter adapter = new KeysAdapter();

        final LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        final EditTextBoldCursor field = new EditTextBoldCursor(context);
        field.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
        field.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        field.setHintTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteHintText));
        field.setHint(getString(R.string.MyGramThemeSearch));
        field.setSingleLine(true);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        field.setCursorColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlueText));
        field.setBackground(Theme.createRoundRectDrawable(dp(12), Theme.getColor(Theme.key_windowBackgroundGray)));
        field.setPadding(dp(14), 0, dp(14), 0);
        field.setText(search);
        field.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                search = s.toString();
                adapter.update();
            }
        });
        row.addView(field, LayoutHelper.createLinear(0, 38, 1f, 12, 0, 0, 0));
        final TextView changed = chip(context, getString(R.string.MyGramThemeOnlyChanged), null);
        styleChip(changed, onlyChanged);
        changed.setOnClickListener(v -> {
            onlyChanged = !onlyChanged;
            styleChip(changed, onlyChanged);
            adapter.update();
        });
        row.addView(changed, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, 34, 0f, 4, 0, 8, 0));
        layout.addView(row, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 44));

        final RecyclerListView list = new RecyclerListView(context);
        list.setLayoutManager(new LinearLayoutManager(context));
        list.setAdapter(adapter);
        list.setOnItemClickListener((view, position) -> {
            AndroidUtilities.hideKeyboard(field);
            openPicker(new KeyTarget(adapter.keys.get(position)));
        });
        layout.addView(list, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 0, 1f));
        adapter.update();
        if (allColorsPosition > 0) {
            ((LinearLayoutManager) list.getLayoutManager()).scrollToPositionWithOffset(allColorsPosition, 0);
        }
        list.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(RecyclerView recyclerView, int dx, int dy) {
                allColorsPosition = Math.max(0, ((LinearLayoutManager) list.getLayoutManager()).findFirstVisibleItemPosition());
            }
        });
        return layout;
    }

    private int allColorsPosition;

    private class KeysAdapter extends RecyclerListView.SelectionAdapter {
        private final ArrayList<Integer> all = ThemeDraft.editableKeys();
        final ArrayList<Integer> keys = new ArrayList<>();

        void update() {
            keys.clear();
            final String[] words = search.trim().toLowerCase().split("[\\s_]+");
            for (int key : all) {
                final ThemeRole role = ThemeRole.ofKey(key);
                if (onlyChanged && !draft.isChanged(key) && (role == null || !draft.isChanged(role))) {
                    continue;
                }
                final String text = (ThemeColors.getStringName(key) + " " + (role == null ? "" : fullTitle(role))).toLowerCase();
                boolean matches = true;
                for (String word : words) {
                    matches &= text.contains(word);
                }
                if (matches) {
                    keys.add(key);
                }
            }
            notifyDataSetChanged();
        }

        @Override
        public boolean isEnabled(RecyclerView.ViewHolder holder) {
            return true;
        }

        @Override
        public int getItemCount() {
            return keys.size();
        }

        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
            final KeyRow row = new KeyRow(parent.getContext());
            row.setLayoutParams(new RecyclerView.LayoutParams(RecyclerView.LayoutParams.MATCH_PARENT, dp(48)));
            return new RecyclerListView.Holder(row);
        }

        @Override
        public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
            final int key = keys.get(position);
            ((KeyRow) holder.itemView).set(key);
        }
    }

    private class KeyRow extends LinearLayout {
        private final FrameLayout sample;
        private final TextView title, subtitle, hex;

        KeyRow(Context context) {
            super(context);
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(dp(12), 0, dp(16), 0);
            sample = new FrameLayout(context);
            addView(sample, LayoutHelper.createLinear(36, 36));
            final LinearLayout texts = new LinearLayout(context);
            texts.setOrientation(VERTICAL);
            title = text(context, 14, Theme.key_windowBackgroundWhiteBlackText);
            texts.addView(title);
            subtitle = text(context, 12, Theme.key_windowBackgroundWhiteGrayText);
            texts.addView(subtitle);
            addView(texts, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f, 8, 0, 8, 0));
            hex = text(context, 12, Theme.key_windowBackgroundWhiteGrayText);
            hex.setTypeface(AndroidUtilities.getTypeface(AndroidUtilities.TYPEFACE_ROBOTO_MONO));
            addView(hex);
        }

        void set(int key) {
            final int color = draft.getColor(key);
            sample.removeAllViews();
            sample.addView(new ThemeViews.Circle(getContext(), color, 14));
            title.setText(ThemeColors.getStringName(key));
            title.setTypeface(draft.isChanged(key) ? AndroidUtilities.bold() : Typeface.DEFAULT);
            final ThemeRole role = ThemeRole.ofKey(key);
            subtitle.setVisibility(role == null ? GONE : VISIBLE);
            subtitle.setText(role == null ? "" : fullTitle(role));
            hex.setText(ThemeColorMath.toHex(color));
        }
    }

    // color picker

    private abstract class ColorTarget {
        abstract String title();

        abstract int get();

        /** Changes the current draft. */
        abstract void set(int color);

        boolean canReset() {
            return false;
        }

        void reset() {
        }

        boolean hasAlpha() {
            return false;
        }

        ThemeRole role() {
            return null;
        }
    }

    private class RoleTarget extends ColorTarget {
        private final ThemeRole role;

        RoleTarget(ThemeRole role) {
            this.role = role;
        }

        @Override
        String title() {
            return fullTitle(role);
        }

        @Override
        int get() {
            return draft.getColor(role);
        }

        @Override
        void set(int color) {
            draft.setColor(role, color);
        }

        @Override
        boolean canReset() {
            return draft.isChanged(role);
        }

        @Override
        void reset() {
            draft.resetColor(role);
        }

        @Override
        boolean hasAlpha() {
            return role.hasAlpha();
        }

        @Override
        ThemeRole role() {
            return role;
        }
    }

    private class KeyTarget extends ColorTarget {
        private final int key;

        KeyTarget(int key) {
            this.key = key;
        }

        @Override
        String title() {
            return ThemeColors.getStringName(key);
        }

        @Override
        int get() {
            return draft.getColor(key);
        }

        @Override
        void set(int color) {
            draft.setColor(key, color);
        }

        @Override
        boolean canReset() {
            return draft.isChanged(key);
        }

        @Override
        void reset() {
            draft.resetColor(key);
        }

        @Override
        boolean hasAlpha() {
            return true;
        }

        @Override
        ThemeRole role() {
            return ThemeRole.ofKey(key);
        }
    }

    private class WallpaperTarget extends ColorTarget {
        private final int index;

        WallpaperTarget(int index) {
            this.index = index;
        }

        @Override
        String title() {
            return formatString(R.string.MyGramThemeWallpaperColor, index + 1);
        }

        @Override
        int get() {
            return draft.wallpaper.color(index);
        }

        @Override
        void set(int color) {
            draft.wallpaper.colors[index] = ThemeColorMath.opaque(color);
        }
    }

    private void openPicker(ColorTarget target) {
        if (picker != null) {
            closePicker(true);
        }
        if (expanded) {
            setExpanded(false);
        }
        begin();
        picker = new ThemeColorPicker(panel.getContext(), target.title(), target.get(), target.hasAlpha(), target.canReset(), pickerPalette(), new ThemeColorPicker.Delegate() {
            @Override
            public void onColorChanged(int color) {
                // every time from the same state: the accent changes other colors too
                setDraft(before.copy());
                target.set(color);
                preview.update();
            }

            @Override
            public void onReset() {
                setDraft(before.copy());
                target.reset();
                finishPicker();
                commit();
                updatePanel();
            }

            @Override
            public void onHexClick(int color) {
                enterHex(color);
            }

            @Override
            public void onClose(boolean save) {
                closePicker(save);
                updatePanel();
            }
        });
        panel.addView(picker, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        picker.setAlpha(0);
        picker.setTranslationY(dp(40));
        picker.animate().alpha(1).translationY(0).setDuration(220).setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT).start();
        preview.showRole(target.role());
    }

    private void closePicker(boolean save) {
        if (picker == null) {
            return;
        }
        final int color = picker.getColor();
        final boolean changed = color != picker.getInitialColor();
        finishPicker();
        if (save && changed) {
            addRecentColor(color);
            commit();
        } else {
            setDraft(before);
            before = null;
        }
    }

    private void finishPicker() {
        final View view = picker;
        picker = null;
        panel.removeView(view);
        preview.showRole(null);
    }

    private void enterHex(int color) {
        AlertsCreator.createSimpleTextInputAlert(getContext(), this, getString(R.string.MyGramThemeHexTitle), getString(R.string.MyGramThemeHexInfo), "#RRGGBB",
            ThemeColorMath.toHex(color), 9, getString(R.string.OK), null, text -> {
                final Integer entered = ThemeColorMath.parseHex(text);
                if (entered == null) {
                    BulletinFactory.of(this).createErrorBulletin(getString(R.string.MyGramThemeHexError)).show();
                } else if (picker != null) {
                    picker.setColor(entered);
                }
            });
    }

    /** Recent colors, then the main colors of the theme. */
    private int[] pickerPalette() {
        final LinkedHashSet<Integer> colors = new LinkedHashSet<>(recentColors());
        for (ThemeRole role : ThemeRole.values()) {
            final int color = draft.getColor(role);
            if (color != 0) {
                colors.add(ThemeColorMath.opaque(color));
            }
        }
        for (int i = 0; i < draft.wallpaper.colors.length; ++i) {
            colors.add(draft.wallpaper.color(i));
        }
        final int[] result = new int[colors.size()];
        int i = 0;
        for (int color : colors) {
            result[i++] = color;
        }
        return result;
    }

    private static ArrayList<Integer> recentColors() {
        final ArrayList<Integer> result = new ArrayList<>();
        for (String item : preferences().getString("recent", "").split(",")) {
            final Integer color = ThemeColorMath.parseHex(item);
            if (color != null) {
                result.add(color);
            }
        }
        return result;
    }

    private static void addRecentColor(int color) {
        final ArrayList<Integer> recent = recentColors();
        recent.remove((Integer) ThemeColorMath.opaque(color));
        recent.add(0, ThemeColorMath.opaque(color));
        final StringBuilder text = new StringBuilder();
        for (int i = 0; i < Math.min(8, recent.size()); ++i) {
            text.append(i == 0 ? "" : ",").append(ThemeColorMath.toHex(recent.get(i)));
        }
        preferences().edit().putString("recent", text.toString()).apply();
    }

    // preview

    @Override
    public void onRoleClick(ThemeRole role) {
        openPicker(new RoleTarget(role));
    }

    @Override
    public void onWallpaperClick() {
        if (expanded) {
            setExpanded(false);
        }
        setTab(TAB_WALLPAPER);
    }

    @Override
    public void onPageChanged(int newPage) {
        page = newPage;
        selectChip(pageTabs, page);
    }

    // menu

    private void onMenuClick(int id) {
        if (id == -1) {
            if (onBackPressed(true)) {
                finishFragment();
            }
        } else if (id == MENU_UNDO) {
            moveInHistory(undo, redo);
        } else if (id == MENU_REDO) {
            moveInHistory(redo, undo);
        } else if (id == MENU_PROJECTS) {
            showProjects();
        } else if (id == MENU_NEW) {
            openProject(ThemeStorage.create(new ThemeDraft(ThemeDraft.Base.CURRENT)), true);
            setTab(TAB_STYLE);
        } else if (id == MENU_COPY) {
            closePicker(true);
            openProject(ThemeStorage.create(draft.copy(), project.name), true);
            BulletinFactory.of(this).createSimpleBulletin(R.raw.copy, formatString(R.string.MyGramThemeDuplicated, project.name)).show();
        } else if (id == MENU_RENAME) {
            AlertsCreator.createSimpleTextInputAlert(getContext(), this, getString(R.string.Rename), null, getString(R.string.MyGramThemeName), project.name, 40, getString(R.string.Save), null, text -> {
                project.name = ThemeStorage.uniqueName(text, project.id);
                onDraftChanged();
            });
        } else if (id == MENU_REAL_PREVIEW) {
            closePicker(true);
            makeFile(file -> {
                final Theme.ThemeInfo info = Theme.applyThemeFile(file, project.name, null, true);
                if (info != null) {
                    presentFragment(new ThemePreviewActivity(info));
                }
            });
        } else if (id == MENU_NIGHT) {
            apply(true);
        } else if (id == MENU_SHARE) {
            share();
        } else if (id == MENU_IMPORT) {
            pickFile("*/*", REQUEST_THEME);
        }
    }

    @Override
    public boolean onBackPressed(boolean invoked) {
        if (picker != null || expanded) {
            if (invoked) {
                if (picker != null) {
                    closePicker(false);
                    updatePanel();
                } else {
                    setExpanded(false);
                }
            }
            return false;
        }
        return super.onBackPressed(invoked);
    }

    @Override
    public void onResume() {
        super.onResume();
        updateNavigationBar();
    }

    private void updateNavigationBar() {
        if (getParentActivity() != null && !isFinishing()) {
            setNavigationBarColor(getNavigationBarColor());
        }
    }

    @Override
    public int getNavigationBarColor() {
        return Theme.getColor(Theme.key_windowBackgroundWhite);
    }

    /** Horizontal gestures belong to the preview, the sliders and the lists. */
    @Override
    public boolean isSwipeBackEnabled(MotionEvent event) {
        return false;
    }

    private void showProjects() {
        closePicker(true);
        saveNow();
        final Context context = getContext();
        final ArrayList<ThemeStorage.Project> projects = ThemeStorage.list();
        final LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        final BottomSheet.Builder builder = new BottomSheet.Builder(context);
        builder.setTitle(getString(R.string.MyGramThemeProjects), true);
        final BottomSheet[] sheet = new BottomSheet[1];
        if (projects.isEmpty()) {
            addInfo(layout, getString(R.string.MyGramThemeNoProjects));
        }
        for (ThemeStorage.Project item : projects) {
            final LinearLayout row = new LinearLayout(context);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(18), dp(4), dp(6), dp(4));
            row.setBackground(Theme.createSelectorDrawable(Theme.getColor(Theme.key_listSelector), 2));
            row.addView(ThemeViews.Thumb.of(context, item.draft), LayoutHelper.createLinear(48, 60));
            final LinearLayout texts = new LinearLayout(context);
            texts.setOrientation(LinearLayout.VERTICAL);
            final TextView title = text(context, 16, Theme.key_dialogTextBlack);
            title.setTypeface(AndroidUtilities.bold());
            title.setText(item.name);
            texts.addView(title);
            final TextView date = text(context, 13, Theme.key_dialogTextGray3);
            final boolean current = item.id.equals(project.id);
            date.setText(current ? getString(R.string.MyGramThemeOpened) : LocaleController.formatDateTime(item.modified / 1000, true));
            texts.addView(date);
            row.addView(texts, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f, 14, 0, 4, 0));
            row.setOnClickListener(v -> {
                sheet[0].dismiss();
                if (!current) {
                    openProject(item, false);
                }
            });
            row.addView(iconButton(context, R.drawable.msg_delete, R.string.Delete, v -> new AlertDialog.Builder(context)
                .setTitle(getString(R.string.MyGramThemeDelete))
                .setMessage(formatString(R.string.MyGramThemeDeleteInfo, item.name))
                .setNegativeButton(getString(R.string.Cancel), null)
                .setPositiveButton(getString(R.string.Delete), (dialog, which) -> {
                    ThemeStorage.delete(item);
                    layout.removeView(row);
                    if (current) {
                        sheet[0].dismiss();
                        needsSave = false;
                        openProject(projects.size() > 1 ? projects.get(projects.get(0) == item ? 1 : 0) : ThemeStorage.create(new ThemeDraft(ThemeDraft.Base.CURRENT)), false);
                    }
                    projects.remove(item);
                })
                .makeRed(AlertDialog.BUTTON_POSITIVE)
                .show()), LayoutHelper.createLinear(48, 48));
            layout.addView(row, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 68));
        }
        final ScrollView scroll = new ScrollView(context);
        scroll.addView(layout);
        builder.setCustomView(scroll);
        sheet[0] = builder.show();
    }

    // files

    private void pickFile(String type, int request) {
        closePicker(true);
        try {
            final Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
            intent.setType(type);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(intent, request);
        } catch (Exception e) {
            FileLog.e(e);
            showError();
        }
    }

    @Override
    public void onActivityResultFragment(int request, int result, Intent data) {
        final Uri uri = result == Activity.RESULT_OK && data != null ? data.getData() : null;
        if (uri == null) {
            return;
        }
        if (request == REQUEST_THEME) {
            inBackground(() -> {
                final File file = new File(AndroidUtilities.getCacheDir(), "mygram_import.attheme");
                try (InputStream in = ApplicationLoader.applicationContext.getContentResolver().openInputStream(uri); FileOutputStream out = new FileOutputStream(file)) {
                    final byte[] buffer = new byte[64 * 1024];
                    int count;
                    while ((count = in.read(buffer)) > 0) {
                        out.write(buffer, 0, count);
                    }
                }
                final ThemeDraft imported = ThemeDraft.fromThemeFile(file);
                file.delete();
                return imported;
            }, imported -> openProject(ThemeStorage.create(imported, importedName(uri)), true));
        } else if (request == REQUEST_WALLPAPER) {
            inBackground(() -> ThemeStorage.saveImage(uri), image -> change(() -> setPicture(image, 0)));
        } else if (request == REQUEST_PALETTE) {
            final boolean dark = draft.isDark();
            inBackground(() -> {
                final String image = ThemeStorage.saveImage(uri);
                final Bitmap bitmap = image == null ? null : AndroidUtilities.getScaledBitmap(400, 400, ThemeStorage.imageFile(image).getAbsolutePath(), null, 0);
                if (bitmap == null) {
                    return null;
                }
                final ThemePalette palette = ThemePalette.fromImage(bitmap, dark);
                bitmap.recycle();
                return new Object[]{image, palette};
            }, found -> change(() -> {
                ((ThemePalette) found[1]).applyTo(draft);
                setPicture((String) found[0], dark ? 0.35f : 0);
            }));
        }
    }

    private void setPicture(String image, float dim) {
        draft.wallpaper.image = image;
        draft.wallpaper.imageBlur = 0;
        draft.wallpaper.imageDim = dim;
    }

    private static String importedName(Uri uri) {
        String name = MediaNames.of(uri);
        if (name != null && name.toLowerCase().endsWith(".attheme")) {
            name = name.substring(0, name.length() - ".attheme".length());
        }
        return name == null ? getString(R.string.MyGramThemeDefaultName) : name;
    }

    private static class MediaNames {
        static String of(Uri uri) {
            try (android.database.Cursor cursor = ApplicationLoader.applicationContext.getContentResolver().query(uri, new String[]{android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null)) {
                return cursor != null && cursor.moveToFirst() ? cursor.getString(0) : null;
            } catch (Exception e) {
                FileLog.e(e);
                return null;
            }
        }
    }

    private interface Task<T> {
        /** Null means a failure. */
        T run() throws Exception;
    }

    private <T> void inBackground(Task<T> task, Utilities.Callback<T> done) {
        final AlertDialog progress = new AlertDialog(getContext(), AlertDialog.ALERT_TYPE_SPINNER);
        progress.setCanCancel(false);
        progress.showDelayed(250);
        Utilities.globalQueue.postRunnable(() -> {
            T value = null;
            try {
                value = task.run();
            } catch (Throwable e) {
                FileLog.e(e);
            }
            final T result = value;
            AndroidUtilities.runOnUIThread(() -> {
                progress.dismiss();
                if (isFinished || getParentActivity() == null) {
                    return;
                }
                if (result == null) {
                    showError();
                } else {
                    done.run(result);
                }
            });
        });
    }

    private void showError() {
        BulletinFactory.of(this).createErrorBulletin(getString(R.string.MyGramThemeError)).show();
    }

    private void makeFile(Utilities.Callback<File> done) {
        final ThemeDraft copy = draft.copy();
        final String name = project.name;
        inBackground(() -> {
            final File file = new File(FileLoader.getDirectory(FileLoader.MEDIA_DIR_CACHE), FileLoader.fixFileName(name + ".attheme"));
            copy.writeTheme(file);
            return file;
        }, done);
    }

    private void share() {
        closePicker(true);
        makeFile(file -> {
            try {
                final Intent intent = new Intent(Intent.ACTION_SEND);
                intent.setType("text/xml");
                intent.putExtra(Intent.EXTRA_STREAM, FileProvider.getUriForFile(getParentActivity(), ApplicationLoader.getApplicationId() + ".provider", file));
                intent.setFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivityForResult(Intent.createChooser(intent, getString(R.string.ShareFile)), 500);
            } catch (Exception e) {
                FileLog.e(e);
                showError();
            }
        });
    }

    /** @param night only make it the theme for the night mode, the current one stays */
    private void apply(boolean night) {
        closePicker(true);
        final int bubbleRadius = draft.bubbleRadius, fontSize = draft.fontSize;
        makeFile(file -> {
            final Theme.ThemeInfo current = Theme.getCurrentTheme();
            final String old = project.appliedName;
            if (old == null && Theme.getTheme(project.name + ".attheme") != null) {
                // do not overwrite a theme made elsewhere
                String name;
                int number = 2;
                do {
                    name = ThemeStorage.uniqueName(project.name + " " + number++, project.id);
                } while (Theme.getTheme(name + ".attheme") != null);
                project.name = name;
            }
            if (!night) {
                applyForm(bubbleRadius, fontSize);
            }
            final Theme.ThemeInfo info = Theme.applyThemeFile(file, project.name, null, false);
            if (info == null) {
                showError();
                return;
            }
            if (old != null && !old.equals(project.name)) {
                // the project has been renamed
                final Theme.ThemeInfo oldInfo = Theme.getTheme(old + ".attheme");
                if (oldInfo != null && !(night && oldInfo == current)) {
                    final boolean wasNight = Theme.getCurrentNightTheme() == oldInfo;
                    Theme.deleteTheme(oldInfo);
                    if (wasNight) {
                        Theme.setCurrentNightTheme(info);
                    }
                }
            }
            project.appliedName = project.name;
            needsSave = true;
            saveNow();
            if (night) {
                Theme.setCurrentNightTheme(info);
                Theme.saveAutoNightThemeConfig();
                if (current != null && current != info) {
                    Theme.applyTheme(current);
                }
            } else {
                // as the app does when a theme is chosen
                ApplicationLoader.applicationContext.getSharedPreferences("themeconfig", Activity.MODE_PRIVATE).edit().putString("lastDayTheme", info.getKey()).apply();
                Theme.turnOffAutoNight(this);
            }
            if (getParentLayout() != null) {
                getParentLayout().rebuildAllFragmentViews(true, true);
            }
            AndroidUtilities.runOnUIThread(this::updateNavigationBar, 100);
            BulletinFactory.of(this).createSimpleBulletin(R.raw.contact_check, getString(night ? R.string.MyGramThemeNightDone : R.string.MyGramThemeApplied)).show();
        });
    }

    /** The same settings as in the chat settings of the app. */
    private static void applyForm(int bubbleRadius, int fontSize) {
        if (SharedConfig.bubbleRadius != bubbleRadius) {
            SharedConfig.bubbleRadius = bubbleRadius;
            MessagesController.getGlobalMainSettings().edit().putInt("bubbleRadius", bubbleRadius).apply();
        }
        if (SharedConfig.fontSize != fontSize) {
            SharedConfig.fontSize = fontSize;
            SharedConfig.fontSizeIsDefault = false;
            ApplicationLoader.applicationContext.getSharedPreferences("mainconfig", Activity.MODE_PRIVATE).edit().putInt("fons_size", fontSize).apply();
            Theme.createCommonMessageResources();
        }
    }

    // controls

    private static String fullTitle(ThemeRole role) {
        final String title = getString(role.title);
        if (role.group == ThemeRole.Group.OUT || role.group == ThemeRole.Group.IN) {
            return getString(role.group.title) + " · " + title;
        }
        return title;
    }

    private static HorizontalScrollView horizontalScroll(View content) {
        final HorizontalScrollView scroll = new HorizontalScrollView(content.getContext());
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.addView(content);
        return scroll;
    }

    private static TextView text(Context context, int size, int colorKey) {
        final TextView view = new TextView(context);
        view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
        view.setTextColor(Theme.getColor(colorKey));
        view.setSingleLine(true);
        view.setEllipsize(TextUtils.TruncateAt.END);
        return view;
    }

    private static TextView chip(Context context, String title, View.OnClickListener listener) {
        final TextView view = new TextView(context);
        view.setText(title);
        view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        view.setTypeface(AndroidUtilities.bold());
        view.setGravity(Gravity.CENTER);
        view.setSingleLine(true);
        view.setPadding(dp(14), 0, dp(14), 0);
        view.setOnClickListener(listener);
        styleChip(view, false);
        return view;
    }

    private static void styleChip(TextView chip, boolean chosen) {
        final int accent = Theme.getColor(Theme.key_windowBackgroundWhiteBlueHeader);
        chip.setTextColor(chosen ? accent : Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
        chip.setBackground(Theme.createSimpleSelectorRoundRectDrawable(dp(17), chosen ? Theme.multAlpha(accent, 0.12f) : 0, Theme.multAlpha(accent, 0.12f)));
        chip.setSelected(chosen);
    }

    private static void selectChip(LinearLayout chips, int index) {
        for (int i = 0; i < chips.getChildCount(); ++i) {
            styleChip((TextView) chips.getChildAt(i), i == index);
        }
    }

    private static TextView button(Context context, String title, boolean main, View.OnClickListener listener) {
        final int accent = Theme.getColor(Theme.key_featuredStickers_addButton);
        final TextView view = new TextView(context);
        view.setText(title);
        view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, main ? 15 : 14);
        view.setTypeface(AndroidUtilities.bold());
        view.setGravity(Gravity.CENTER);
        view.setSingleLine(true);
        view.setEllipsize(TextUtils.TruncateAt.END);
        view.setPadding(dp(8), 0, dp(8), 0);
        view.setTextColor(Theme.getColor(main ? Theme.key_featuredStickers_buttonText : Theme.key_windowBackgroundWhiteBlueHeader));
        view.setBackground(Theme.createSimpleSelectorRoundRectDrawable(dp(12), main ? accent : Theme.multAlpha(accent, 0.12f), main ? Theme.getColor(Theme.key_featuredStickers_addButtonPressed) : Theme.multAlpha(accent, 0.24f)));
        view.setOnClickListener(listener);
        return view;
    }

    private static ImageView iconButton(Context context, int icon, int description, View.OnClickListener listener) {
        final ImageView view = new ImageView(context);
        view.setImageResource(icon);
        view.setScaleType(ImageView.ScaleType.CENTER);
        view.setColorFilter(Theme.getColor(Theme.key_windowBackgroundWhiteGrayIcon), PorterDuff.Mode.SRC_IN);
        view.setBackground(Theme.createSelectorDrawable(Theme.getColor(Theme.key_listSelector), 1));
        view.setContentDescription(getString(description));
        view.setOnClickListener(listener);
        return view;
    }

    private static View titled(View view, String title, int width, int height, View.OnClickListener listener) {
        final Context context = view.getContext();
        final LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(4), 0, dp(4), 0);
        layout.addView(view, LayoutHelper.createLinear(width, height));
        final TextView label = text(context, 12, Theme.key_windowBackgroundWhiteGrayText);
        label.setText(title);
        label.setGravity(Gravity.CENTER);
        layout.addView(label, LayoutHelper.createLinear(width, 20, 0, 2, 0, 0));
        layout.setContentDescription(title);
        layout.setOnClickListener(listener);
        return layout;
    }

    private static void addHeader(LinearLayout layout, int title) {
        final TextView view = text(layout.getContext(), 14, Theme.key_windowBackgroundWhiteBlueHeader);
        view.setTypeface(AndroidUtilities.bold());
        view.setText(getString(title));
        layout.addView(view, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 18, 12, 18, 8));
    }

    private static void addInfo(LinearLayout layout, String message) {
        final TextView view = text(layout.getContext(), 13, Theme.key_windowBackgroundWhiteGrayText);
        view.setSingleLine(false);
        view.setText(message);
        layout.addView(view, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 18, 6, 18, 2));
    }

    private void addRoles(LinearLayout layout, ThemeRole.Group group) {
        addHeader(layout, group.title);
        final ArrayList<ThemeRole> roles = group.roles();
        roles.remove(ThemeRole.ACCENT); // it is on the first tab
        addRoles(layout, roles);
    }

    /** Two in a row. */
    private void addRoles(LinearLayout layout, ArrayList<ThemeRole> roles) {
        final Context context = layout.getContext();
        LinearLayout row = null;
        for (int i = 0; i < roles.size(); ++i) {
            final ThemeRole role = roles.get(i);
            if (i % 2 == 0) {
                row = new LinearLayout(context);
                row.setPadding(dp(8), 0, dp(8), 0);
                row.setWeightSum(2);
                layout.addView(row, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 46));
            }
            final LinearLayout cell = new LinearLayout(context);
            cell.setGravity(Gravity.CENTER_VERTICAL);
            cell.setPadding(dp(6), 0, dp(6), 0);
            cell.setBackground(Theme.createSimpleSelectorRoundRectDrawable(dp(12), 0, Theme.getColor(Theme.key_listSelector)));
            cell.addView(new ThemeViews.Circle(context, draft.getColor(role), 14), LayoutHelper.createLinear(34, 34));
            final TextView title = text(context, 14, Theme.key_windowBackgroundWhiteBlackText);
            title.setSingleLine(false);
            title.setMaxLines(2);
            title.setText(getString(role.title));
            if (draft.isChanged(role)) {
                title.setTypeface(AndroidUtilities.bold());
            }
            cell.addView(title, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f, 6, 0, 0, 0));
            cell.setOnClickListener(v -> openPicker(new RoleTarget(role)));
            row.addView(cell, LayoutHelper.createLinear(0, LayoutHelper.MATCH_PARENT, 1f));
        }
    }

    private void addSwitch(LinearLayout layout, String title, boolean value, Utilities.Callback<Boolean> changed) {
        final Context context = layout.getContext();
        final LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(18), 0, dp(18), 0);
        row.setBackground(Theme.createSelectorDrawable(Theme.getColor(Theme.key_listSelector), 2));
        final TextView label = text(context, 15, Theme.key_windowBackgroundWhiteBlackText);
        label.setText(title);
        row.addView(label, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f));
        final Switch view = new Switch(context);
        view.setColors(Theme.key_switchTrack, Theme.key_switchTrackChecked, Theme.key_windowBackgroundWhite, Theme.key_windowBackgroundWhite);
        view.setChecked(value, false);
        row.addView(view, LayoutHelper.createLinear(37, 20));
        row.setOnClickListener(v -> changed.run(!value));
        layout.addView(row, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 44));
    }

    private interface Format {
        String format(float value);
    }

    private void addSlider(LinearLayout layout, String title, float min, float max, float value, Format format, Utilities.Callback<Float> changed) {
        final Context context = layout.getContext();
        final LinearLayout labels = new LinearLayout(context);
        final TextView label = text(context, 14, Theme.key_windowBackgroundWhiteBlackText);
        label.setText(title);
        labels.addView(label, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f));
        final TextView number = text(context, 14, Theme.key_windowBackgroundWhiteValueText);
        number.setText(format.format(value));
        labels.addView(number);
        layout.addView(labels, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 18, 8, 18, 0));
        final SeekBarView bar = new SeekBarView(context);
        bar.setReportChanges(true);
        bar.setContentDescription(title);
        bar.setDelegate((stop, progress) -> {
            begin();
            final float newValue = min + (max - min) * progress;
            changed.run(newValue);
            number.setText(format.format(newValue));
            if (stop) {
                commit();
            } else {
                preview.update();
            }
        });
        bar.setProgress((value - min) / (max - min));
        layout.addView(bar, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 38, 6, 0, 6, 0));
    }
}
