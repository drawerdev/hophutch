// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.ui;

import android.app.Activity;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.graphics.Bitmap;
import android.os.Build;
import android.util.DisplayMetrics;
import android.view.View;
import android.widget.AdapterView;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import io.github.drawerdev.lanshare.R;
import io.github.drawerdev.lanshare.compat.ApiCompat;
import io.github.drawerdev.lanshare.transfer.TransferEngine;

/** The settings screen. Every change takes effect at once; there is no save button. */
final class SettingsPanel {

    interface Host {
        void onThemeChanged();

        void onSettingsChanged();
    }

    private static final int DEFAULT_PORT = 8080;
    private static final int MIN_PORT = 1024;

    private final Activity activity;
    private final SharedPreferences prefs;
    private final TransferEngine engine;
    private final Host host;
    private final EditText etAlias;
    private final EditText etPort;
    private final CheckBox cbPinRequired;
    private final CheckBox cbPinInQr;
    private final CheckBox cbLocalsend;
    private final Spinner spIdle;
    private final Spinner spTheme;
    private boolean aboutShown;

    SettingsPanel(Activity activity, SharedPreferences prefs, TransferEngine engine, Host host) {
        this.activity = activity;
        this.prefs = prefs;
        this.engine = engine;
        this.host = host;
        etAlias = (EditText) activity.findViewById(R.id.et_alias);
        etPort = (EditText) activity.findViewById(R.id.et_port);
        cbPinRequired = (CheckBox) activity.findViewById(R.id.cb_pin_required);
        cbPinInQr = (CheckBox) activity.findViewById(R.id.cb_pin_in_qr);
        cbLocalsend = (CheckBox) activity.findViewById(R.id.cb_localsend);
        spIdle = (Spinner) activity.findViewById(R.id.sp_idle);
        spTheme = (Spinner) activity.findViewById(R.id.sp_theme);
    }

    /** Fills the parts of "About" that are not fixed text. Done when the screen is first opened. */
    void showAbout() {
        if (aboutShown) {
            return;
        }
        aboutShown = true;
        ((TextView) activity.findViewById(R.id.tv_about_app_version)).setText(appNameAndVersion());

        ImageView image = (ImageView) activity.findViewById(R.id.iv_about_official_qr);
        DisplayMetrics m = activity.getResources().getDisplayMetrics();
        int target = (int) Math.min(m.widthPixels * 0.6, 180 * m.density);
        Bitmap qr = QrBitmapHelper.createQrBitmap(activity.getString(R.string.about_official_qr_url), target);
        image.setImageBitmap(qr);
        image.setVisibility(qr != null ? View.VISIBLE : View.GONE);

        activity.findViewById(R.id.btn_about_copy_report).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                boolean ok = ApiCompat.getClipboardPort().setText(activity, errorReport());
                Toast.makeText(activity, ok ? R.string.about_report_copied : R.string.about_report_copy_failed,
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    @SuppressWarnings("deprecation")
    private String appNameAndVersion() {
        String name = "";
        int code = 0;
        try {
            PackageInfo info = activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0);
            name = info.versionName;
            code = info.versionCode;
        } catch (Exception ignored) {
        }
        return activity.getString(R.string.about_app_name_version_format,
                activity.getString(R.string.app_name), name, code);
    }

    /** Only the app version, the Android version and the device model. */
    private String errorReport() {
        return appNameAndVersion() + "\n"
                + "Android " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")\n"
                + activity.getString(R.string.about_report_device_format, Build.MANUFACTURER, Build.MODEL);
    }

    private static String defaultAlias() {
        return Build.MODEL != null && Build.MODEL.length() > 0 ? Build.MODEL : "Android Device";
    }

    int port() {
        return prefs.getInt(MainActivity.KEY_PORT, DEFAULT_PORT);
    }

    /** Shows the stored values, hands them to the engine, and starts listening. */
    void load(boolean dark) {
        String alias = prefs.getString(MainActivity.KEY_ALIAS, defaultAlias());
        if (alias.length() == 0) {
            alias = defaultAlias();
        }
        boolean pinRequired = prefs.getBoolean(MainActivity.KEY_PIN_REQUIRED, true);
        boolean localsend = prefs.getBoolean(MainActivity.KEY_LOCALSEND_COMPAT, false);
        int idle = clamp(prefs.getInt(MainActivity.KEY_IDLE_TIMEOUT, 1), 3);
        int theme = clamp(prefs.getInt(MainActivity.KEY_THEME, 0), 2);

        engine.setDeviceAlias(alias);
        engine.setPinRequired(pinRequired);
        engine.setLocalSendEnabled(localsend);
        engine.setIdleTimeoutMinutes(UiLogic.idleMinutes(idle));

        etAlias.setText(alias);
        etPort.setText(String.valueOf(port()));
        cbPinRequired.setChecked(pinRequired);
        cbPinInQr.setChecked(prefs.getBoolean(MainActivity.KEY_PIN_IN_QR, false));
        cbLocalsend.setChecked(localsend);
        setAdapters(dark, idle, theme);
        listen();
    }

    private static int clamp(int value, int max) {
        return Math.max(0, Math.min(max, value));
    }

    void refreshAdapters(boolean dark) {
        setAdapters(dark, clamp(prefs.getInt(MainActivity.KEY_IDLE_TIMEOUT, 1), 3),
                clamp(prefs.getInt(MainActivity.KEY_THEME, 0), 2));
    }

    private void setAdapters(boolean dark, int idle, int theme) {
        spIdle.setAdapter(new ThemeHelper.ThemedSpinnerAdapter(activity, new String[]{
                activity.getString(R.string.timeout_5min), activity.getString(R.string.timeout_15min),
                activity.getString(R.string.timeout_30min), activity.getString(R.string.timeout_never)}, dark));
        spIdle.setSelection(idle);
        spTheme.setAdapter(new ThemeHelper.ThemedSpinnerAdapter(activity, new String[]{
                activity.getString(R.string.theme_system), activity.getString(R.string.theme_light),
                activity.getString(R.string.theme_dark)}, dark));
        spTheme.setSelection(theme);
    }

    private void listen() {
        CompoundButton.OnCheckedChangeListener toggles = new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton button, boolean checked) {
                if (button == cbPinRequired) {
                    prefs.edit().putBoolean(MainActivity.KEY_PIN_REQUIRED, checked).apply();
                    engine.setPinRequired(checked);
                } else if (button == cbPinInQr) {
                    prefs.edit().putBoolean(MainActivity.KEY_PIN_IN_QR, checked).apply();
                } else {
                    prefs.edit().putBoolean(MainActivity.KEY_LOCALSEND_COMPAT, checked).apply();
                    engine.setLocalSendEnabled(checked);
                }
                host.onSettingsChanged();
            }
        };
        cbPinRequired.setOnCheckedChangeListener(toggles);
        cbPinInQr.setOnCheckedChangeListener(toggles);
        cbLocalsend.setOnCheckedChangeListener(toggles);

        // Spinners report a selection on layout too, so only a different value is saved
        AdapterView.OnItemSelectedListener choices = new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                boolean theme = parent == spTheme;
                String key = theme ? MainActivity.KEY_THEME : MainActivity.KEY_IDLE_TIMEOUT;
                if (position < 0 || position == prefs.getInt(key, theme ? 0 : 1)) {
                    return;
                }
                prefs.edit().putInt(key, position).apply();
                if (theme) {
                    host.onThemeChanged();
                } else {
                    engine.setIdleTimeoutMinutes(UiLogic.idleMinutes(position));
                    host.onSettingsChanged();
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        };
        spIdle.setOnItemSelectedListener(choices);
        spTheme.setOnItemSelectedListener(choices);
    }

    /** Stores the name and the port; called when the screen is left. */
    void commitTexts() {
        String alias = etAlias.getText().toString().trim();
        if (alias.length() == 0) {
            alias = defaultAlias();
            etAlias.setText(alias);
        }
        if (!alias.equals(prefs.getString(MainActivity.KEY_ALIAS, defaultAlias()))) {
            prefs.edit().putString(MainActivity.KEY_ALIAS, alias).apply();
            engine.setDeviceAlias(alias);
        }

        int port = UiLogic.parsePort(etPort.getText().toString(), MIN_PORT);
        if (port < 0) {
            etPort.setText(String.valueOf(port()));
            Toast.makeText(activity, R.string.invalid_port_warning, Toast.LENGTH_SHORT).show();
        } else if (port != port()) {
            prefs.edit().putInt(MainActivity.KEY_PORT, port).apply();
            if (engine.isRunning()) {
                Toast.makeText(activity, R.string.port_next_time, Toast.LENGTH_SHORT).show();
            }
        }
    }
}
