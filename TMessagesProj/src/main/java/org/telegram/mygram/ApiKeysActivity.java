package org.telegram.mygram;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.telegram.messenger.BuildVars;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.ui.LaunchActivity;

import java.util.Locale;

/**
 * Asks for api_id and api_hash: on the first start instead of the client, later from Settings.
 * Uses only framework views: on the first start none of the client (themes, accounts, network) is initialized.
 */
public class ApiKeysActivity extends Activity {

    private static final int ACCENT = 0xFF6657E0;
    private static final String MY_TELEGRAM_URL = "https://my.telegram.org/apps";

    private EditText idField;
    private EditText hashField;
    private boolean dark;

    /**
     * For the activities that other apps and the launcher can open. When it returns true the caller
     * must only call super.onCreate() and finish().
     */
    public static boolean openIfNeeded(Activity activity) {
        if (ApiKeys.isConfigured()) {
            return false;
        }
        open(activity);
        return true;
    }

    public static void open(Context context) {
        context.startActivity(new Intent(context, ApiKeysActivity.class));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        dark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        final int background = dark ? 0xFF17181C : Color.WHITE;
        final int textColor = dark ? 0xFFF2F2F4 : 0xFF1A1B1F;
        final int grayColor = dark ? 0xFFA3A5AD : 0xFF6B6E76;

        final LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(24), dp(32), dp(24), dp(24));

        final ImageView logo = new ImageView(this);
        logo.setImageResource(R.mipmap.ic_launcher_round);
        layout.addView(logo, params(dp(72), dp(72), 0));

        final TextView title = text(LocaleController.getString(R.string.MyGramApiKeys), 22, textColor);
        title.setTypeface(title.getTypeface(), android.graphics.Typeface.BOLD);
        layout.addView(title, params(-1, -2, 20));

        layout.addView(text(LocaleController.getString(R.string.MyGramApiKeysText), 15, grayColor), params(-1, -2, 8));

        final TextView link = text(LocaleController.getString(R.string.MyGramApiKeysGet), 15, dark ? 0xFF9D92FF : ACCENT);
        link.setPadding(0, dp(12), 0, dp(12));
        link.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(MY_TELEGRAM_URL)));
            } catch (ActivityNotFoundException ignore) {

            }
        });
        layout.addView(link, params(-2, -2, 0));

        idField = field("api_id", textColor, grayColor);
        idField.setInputType(InputType.TYPE_CLASS_NUMBER);
        idField.setImeOptions(EditorInfo.IME_ACTION_NEXT);
        layout.addView(idField, params(-1, -2, 8));

        hashField = field("api_hash", textColor, grayColor);
        hashField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        hashField.setImeOptions(EditorInfo.IME_ACTION_DONE);
        // a pasted value may come with spaces around it
        hashField.setFilters(new InputFilter[]{new InputFilter.LengthFilter(64)});
        hashField.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                onSave();
                return true;
            }
            return false;
        });
        layout.addView(hashField, params(-1, -2, 12));

        if (savedInstanceState == null && ApiKeys.isConfigured()) {
            idField.setText(String.valueOf(BuildVars.APP_ID));
            hashField.setText(BuildVars.APP_HASH);
        }

        if (ApiKeys.isConfigured()) {
            layout.addView(text(LocaleController.getString(R.string.MyGramApiKeysChangeText), 14, grayColor), params(-1, -2, 12));
        }

        final TextView button = text(LocaleController.getString(R.string.MyGramApiKeysSave), 16, Color.WHITE);
        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(16), dp(14), dp(16), dp(14));
        button.setBackground(rounded(ACCENT));
        button.setOnClickListener(v -> onSave());
        layout.addView(button, params(-1, -2, 24));

        final ScrollView scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);
        scrollView.setBackgroundColor(background);
        scrollView.addView(layout, new ViewGroup.LayoutParams(-1, -2));
        setContentView(scrollView);

        getWindow().setStatusBarColor(background);
        getWindow().setNavigationBarColor(dark || Build.VERSION.SDK_INT >= 26 ? background : Color.BLACK);
        int flags = 0;
        if (!dark) {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= 26) {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            }
        }
        scrollView.setSystemUiVisibility(flags);
        if (Build.VERSION.SDK_INT >= 30) {
            // edge-to-edge is enforced for targetSdk 35+
            getWindow().setDecorFitsSystemWindows(false);
            scrollView.setOnApplyWindowInsetsListener((v, insets) -> {
                final android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                return WindowInsets.CONSUMED;
            });
        }
    }

    private void onSave() {
        final int id = ApiKeys.parseId(idField.getText().toString());
        final String hash = hashField.getText().toString().trim().toLowerCase(Locale.US);
        if (id == 0) {
            idField.setError(LocaleController.getString(R.string.MyGramApiIdInvalid));
            idField.requestFocus();
            return;
        }
        if (!ApiKeys.isValidHash(hash)) {
            hashField.setError(LocaleController.getString(R.string.MyGramApiHashInvalid));
            hashField.requestFocus();
            return;
        }
        if (id == BuildVars.APP_ID && hash.equals(BuildVars.APP_HASH)) {
            finish();
            return;
        }
        if (ApiKeys.isConfigured()) {
            // The push token is part of initConnection: a new one after the restart makes the existing
            // sessions send initConnection again, now with the new api_id.
            // commit(), not SharedConfig.saveConfig(): the process exits before an asynchronous write.
            SharedConfig.pushString = "";
            getSharedPreferences("userconfing", MODE_PRIVATE).edit().putString("pushString2", "").commit();
        }
        if (ApiKeys.save(id, hash)) {
            restart();
        }
    }

    private void restart() {
        final Intent intent = new Intent(this, LaunchActivity.class);
        intent.setAction(Intent.ACTION_MAIN);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        Runtime.getRuntime().exit(0);
    }

    private TextView text(CharSequence text, int size, int color) {
        final TextView view = new TextView(this);
        view.setText(text);
        view.setTextColor(color);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        return view;
    }

    private EditText field(String hint, int textColor, int hintColor) {
        final EditText view = new EditText(this);
        view.setId(View.generateViewId());
        view.setHint(hint);
        view.setHintTextColor(hintColor);
        view.setTextColor(textColor);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        view.setSingleLine(true);
        view.setPadding(dp(16), dp(14), dp(16), dp(14));
        view.setBackground(rounded(dark ? 0xFF25272D : 0xFFF1F1F5));
        return view;
    }

    private GradientDrawable rounded(int color) {
        final GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(12));
        return drawable;
    }

    private LinearLayout.LayoutParams params(int width, int height, int topMarginDp) {
        final LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(width, height);
        params.topMargin = dp(topMarginDp);
        return params;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
