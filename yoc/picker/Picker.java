package io.mihir.onn.formatpicker;

import android.app.Activity;
import android.content.Intent;
import android.media.AudioManager;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Log;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Switch;
import android.widget.Toast;

public final class Picker extends Activity {
    static final String CHOICE = "onn_audio_bypass_preference";
    private static final String MODE = "db_id_droidlogic_audio_digital_mode";
    private static final String POLICY = "encoded_surround_output";
    private static final String FORMATS = "encoded_surround_output_enabled_formats";
    static final String PERMISSION = "android.permission.WRITE_SECURE_SETTINGS";
    private static final int NONE = 0, AUTO = 1, MANUAL = 2, BYPASS = 3, ALWAYS = 4;
    private static final int[] MODES = {AUTO, NONE, BYPASS, ALWAYS, MANUAL};
    private static final String[] LABELS = {"Automatic", "None", "Passthrough", "Always", "Manual"};
    private static final String[] HINTS = {
        "Use formats reported by the HDMI device.",
        "Never use encoded surround audio.",
        "Keep the original format when supported.",
        "Assume all surround formats are supported.",
        "Use the switches on the Sound screen."
    };

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private int get(String key, int fallback) {
        return Settings.Global.getInt(getContentResolver(), key, fallback);
    }

    private int selectedMode() {
        int mode = get(MODE, AUTO);
        int policy = get(POLICY, 0);
        if (get(CHOICE, mode == BYPASS ? 1 : 0) == 1) return BYPASS;
        if (policy == 1) return NONE;
        if (policy == 2) return ALWAYS;

        if (policy == 3) return MANUAL;
        return AUTO;
    }

    private String savedFormats() {
        String list = Settings.Global.getString(getContentResolver(), FORMATS);
        return list == null ? "" : list;
    }

    private String summary() {
        StringBuilder text = new StringBuilder();
        String list = "," + savedFormats() + ",";
        String[] ids = {"5", "6", "18", "14", "7", "8"};
        String[] names = {"AC-3", "DD+", "Atmos", "TrueHD", "DTS", "DTS-HD"};
        for (int i = 0; i < ids.length; i++) {
            if (list.contains("," + ids[i] + ",")) {
                if (text.length() > 0) text.append("  \u00b7  ");
                text.append(names[i]);
            }
        }
        return text.length() == 0 ? "No encoded formats selected" : text.toString();
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        Window w = getWindow();
        w.setBackgroundDrawable(new ColorDrawable(0xff202124));
        w.setGravity(Gravity.END);
        w.setDimAmount(0.35f);
        w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        w.setLayout(Math.min(dp(408), getResources().getDisplayMetrics().widthPixels),
                WindowManager.LayoutParams.MATCH_PARENT);
        ScrollView scroll = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(body);
        TextView title = new TextView(this);
        title.setText("Select formats");
        title.setTextSize(21);
        title.setTextColor(Color.WHITE);
        title.setPadding(dp(24), dp(24), dp(24), dp(16));
        body.addView(title);
        RadioGroup choices = new RadioGroup(this);
        body.addView(choices);
        int current = selectedMode();
        View selected = null;
        for (int i = 0; i < MODES.length; i++) {
            final int mode = MODES[i];
            RadioButton row = new RadioButton(this);
            row.setText(LABELS[i] + "\n" + HINTS[i]);
            row.setTextSize(15);
            row.setTextColor(Color.WHITE);
            row.setButtonTintList(new ColorStateList(
                    new int[][]{{android.R.attr.state_checked}, {}},
                    new int[]{0xff56b6ff, 0xffccd0d4}));
            row.setChecked(mode == current);
            row.setFocusable(true);
            row.setPadding(dp(11), dp(10), dp(12), dp(10));
            row.setMinHeight(dp(62));
            row.setGravity(Gravity.CENTER_VERTICAL);
            StateListDrawable bg = new StateListDrawable();
            bg.addState(new int[]{android.R.attr.state_focused}, new ColorDrawable(0xff404247));
            bg.addState(new int[]{}, new ColorDrawable(0xff202124));
            row.setBackground(bg);
            row.setOnClickListener(v -> applyMode(mode));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.setMargins(dp(13), 0, dp(8), 0);
            choices.addView(row, lp);
            if (row.isChecked()) selected = row;
        }
        TextView info = new TextView(this);
        info.setText("Saved manual formats\n" + summary());
        info.setTextSize(14);
        info.setTextColor(0xff9acbff);
        info.setPadding(dp(24), dp(11), dp(20), dp(11));
        body.addView(info);
        formatsPanel = scroll;
        watchdogRow = new TextView(this);
        styleControl(watchdogRow, 58);
        refreshWatcherRow();
        watchdogRow.setOnClickListener(v -> showWatcher(-1));
        body.addView(watchdogRow);
        setContentView(scroll);
        if (selected != null) selected.requestFocus();
    }

    private boolean watchdogPanel;
    private ScrollView formatsPanel;
    private TextView watchdogRow;

    private void styleControl(TextView item, int height) {
        item.setFocusable(true);
        item.setClickable(true);
        item.setGravity(Gravity.CENTER_VERTICAL);
        item.setTextColor(Color.WHITE);
        item.setTextSize(15);
        item.setMinHeight(dp(height));
        item.setPadding(dp(22), dp(6), dp(22), dp(6));
        StateListDrawable bg = new StateListDrawable();
        bg.addState(new int[]{android.R.attr.state_focused}, new ColorDrawable(0xff45494f));
        bg.addState(new int[]{}, new ColorDrawable(0xff282b30));
        item.setBackground(bg);
    }

    private String watcherState() {
        if (!Watchdog.enabled(this)) return "Off";
        return (get(CHOICE, 0) == 1 ? "On" : "Standby") + "  \u00b7  " + Watchdog.interval(this) + " s";
    }

    private void refreshWatcherRow() {
        String label = "Watchdog     " + watcherState() + "     \u203a";
        String hint = "Restores Passthrough if HDMI mode changes.";
        android.text.SpannableString text = new android.text.SpannableString(label + "\n" + hint);
        text.setSpan(new android.text.style.RelativeSizeSpan(0.89f),
                label.length() + 1, text.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        text.setSpan(new android.text.style.ForegroundColorSpan(0xffc8cbd1),
                label.length() + 1, text.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        watchdogRow.setText(text);
    }

    private void syncWatcher() {
        try {
            Watchdog.sync(this);
        } catch (RuntimeException e) {
            Log.w("OnnFormats", "Watchdog start or stop failed", e);
            Toast.makeText(this, "Could not update watchdog service", Toast.LENGTH_LONG).show();
        }
    }

    private void updateWatcher(String key, int value, int focusIndex) {
        try {
            if (checkSelfPermission(PERMISSION) != PackageManager.PERMISSION_GRANTED)
                throw new SecurityException("Missing picker permission");
            save(key, value);
            syncWatcher();
        } catch (RuntimeException e) {
            Toast.makeText(this, "Could not save watchdog setting", Toast.LENGTH_LONG).show();
        }
        showWatcher(focusIndex);
    }

    private void showWatcher(int focusIndex) {
        watchdogPanel = true;
        ScrollView scroll = new ScrollView(this);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(content);
        TextView title = new TextView(this);
        title.setText("Passthrough watchdog");
        title.setTextSize(21);
        title.setTextColor(Color.WHITE);
        title.setPadding(dp(22), dp(22), dp(12), dp(16));
        content.addView(title);
        Switch enabled = new Switch(this);
        enabled.setText("Enable watchdog");
        styleControl(enabled, 51);
        enabled.setChecked(Watchdog.enabled(this));
        enabled.setOnClickListener(v ->
                updateWatcher(Watchdog.ENABLED, enabled.isChecked() ? 1 : 0, -1));
        content.addView(enabled);
        TextView hint = new TextView(this);
        hint.setText("Checks HDMI every " + Watchdog.interval(this)
                + " seconds and restores\nPassthrough if the mode changes.");
        hint.setTextSize(14);
        hint.setTextColor(0xffc8cbd1);
        hint.setPadding(dp(22), dp(12), dp(16), dp(12));
        content.addView(hint);
        TextView heading = new TextView(this);
        heading.setText("Check interval");
        heading.setTextSize(15);
        heading.setTextColor(0xff9acbff);
        heading.setPadding(dp(22), dp(5), 0, dp(8));
        content.addView(heading);
        RadioGroup group = new RadioGroup(this);
        content.addView(group);
        int interval = Watchdog.interval(this);
        View focus = enabled;
        for (int i = 0; i < Watchdog.SECONDS.length; i++) {
            final int idx = i, seconds = Watchdog.SECONDS[i];
            RadioButton radio = new RadioButton(this);
            radio.setText(seconds + " seconds" + (seconds == 10 ? "     (default)" : ""));
            styleControl(radio, 46);
            radio.setPadding(dp(12), 0, dp(10), 0);
            radio.setChecked(seconds == interval);
            radio.setOnClickListener(v -> updateWatcher(Watchdog.INTERVAL, seconds, idx));
            group.addView(radio, new RadioGroup.LayoutParams(-1, -2));
            if (idx == focusIndex) focus = radio;
        }
        setContentView(scroll);
        focus.requestFocus();
    }

    @Override public void onBackPressed() {
        if (!watchdogPanel) {
            finish();
            return;
        }
        watchdogPanel = false;
        refreshWatcherRow();
        setContentView(formatsPanel);
        watchdogRow.requestFocus();
    }

    private static int policyFor(int mode) {
        switch (mode) {
            case NONE: return AudioManager.ENCODED_SURROUND_OUTPUT_NEVER;
            case MANUAL: return AudioManager.ENCODED_SURROUND_OUTPUT_MANUAL;
            case ALWAYS: return AudioManager.ENCODED_SURROUND_OUTPUT_ALWAYS;
            case AUTO:
            case BYPASS: return AudioManager.ENCODED_SURROUND_OUTPUT_AUTO;
            default: throw new IllegalArgumentException("Unknown sound mode");
        }
    }

    private void save(String key, int value) {
        if (!Settings.Global.putInt(getContentResolver(), key, value) || get(key, -1) != value)
            throw new IllegalStateException("Sound setting did not persist");
    }

    // Amlogic can overwrite MODE without a user gesture. CHOICE records only
    // an explicit picker action. The paired parameter updates the volatile
    // HAL preference synchronously, before Android broadcasts a policy change.
    private void select(int mode, int policy) {
        int previous = get(POLICY, 0);
        String formats = savedFormats();
        if (mode == MANUAL && !formats.matches("[0-9]+(,[0-9]+)*|"))
            throw new IllegalStateException("Invalid saved format list");
        boolean bypass = mode == BYPASS;
        boolean releasing = get(CHOICE, 0) == 1 && !bypass;
        AudioManager audio = getSystemService(AudioManager.class);
        save(CHOICE, bypass ? 1 : 0);
        save(MODE, mode);
        if (bypass) {
            audio.setParameters("onn_menu_bypass=1;hdmi_format=6");
        } else if (releasing || mode == AUTO) {
            audio.setParameters("onn_menu_bypass=0;hdmi_format=5");
        }
        if (previous != policy) {
            save(POLICY, policy);
        } else if (mode == MANUAL) {
            audio.setParameters("hal_param_digital_audio_subformat=" + formats + ";hdmi_format=7");
        } else if (mode == NONE) {
            audio.setParameters("hdmi_format=0");
        }
    }

    // SoundActivity builds its codec rows only at creation. Recreate that
    // one screen when their visibility can change, keeping Back navigation.
    private void returnToSettings(int oldPolicy, int mode) {
        if (mode == MANUAL || oldPolicy == AudioManager.ENCODED_SURROUND_OUTPUT_MANUAL) {
            Intent sound = new Intent(Settings.ACTION_SOUND_SETTINGS)
                    .setClassName("com.droidlogic.tv.settings", "com.droidlogic.tv.settings.SoundActivity")
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NO_ANIMATION);
            try {
                startActivity(sound);
            } catch (RuntimeException unavailable) {
                Log.w("OnnFormats", "Could not refresh the Sound page", unavailable);
                Toast.makeText(this, "Reopen Sound to refresh the switches", Toast.LENGTH_SHORT).show();
            }
        }
        finish();
    }

    private boolean saving;

    // Ignore caller input. Only the five on-screen choices reach this path.
    private void applyMode(int mode) {
        if (saving) return;
        saving = true;
        if (checkSelfPermission(PERMISSION) != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "Grant the picker permission using the Audio Bypass instructions",
                    Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        int oldMode = selectedMode();
        int oldPolicy = get(POLICY, 0);
        try {
            int policy = policyFor(mode);
            select(mode, policy);
        } catch (RuntimeException e) {
            Log.e("OnnFormats", "Sound mode update failed", e);
            try {
                select(oldMode, oldPolicy);
            } catch (RuntimeException rollback) {
                Log.e("OnnFormats", "Could not restore previous mode", rollback);
            }
            Toast.makeText(this, "Could not save sound mode", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        syncWatcher();
        returnToSettings(oldPolicy, mode);
    }

    @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (saving) return true;
        if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
            onBackPressed();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }
}
