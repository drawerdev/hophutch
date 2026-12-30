// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.DisplayMetrics;
import android.view.View;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import io.github.drawerdev.lanshare.LanShareApp;
import io.github.drawerdev.lanshare.R;
import io.github.drawerdev.lanshare.compat.Api11Dialog;
import io.github.drawerdev.lanshare.compat.Api19Storage;
import io.github.drawerdev.lanshare.compat.Api33Back;
import io.github.drawerdev.lanshare.compat.Api35Insets;
import io.github.drawerdev.lanshare.compat.ApiCompat;
import io.github.drawerdev.lanshare.compat.DiscoveryPort;
import io.github.drawerdev.lanshare.compat.OpenFile;
import io.github.drawerdev.lanshare.compat.TetherSettings;
import io.github.drawerdev.lanshare.core.ConsentQueue;
import io.github.drawerdev.lanshare.core.PeerQrParser;
import io.github.drawerdev.lanshare.core.PeerQrUrl;
import io.github.drawerdev.lanshare.core.ReceivedText;
import io.github.drawerdev.lanshare.core.Utf8;
import io.github.drawerdev.lanshare.net.LocalIpResolver;
import io.github.drawerdev.lanshare.transfer.ConsentRequest;
import io.github.drawerdev.lanshare.transfer.ReceivedGroup;
import io.github.drawerdev.lanshare.transfer.TransferEngine;
import io.github.drawerdev.lanshare.transfer.TransferItem;
import io.github.drawerdev.lanshare.transfer.TransferSession;
import java.io.File;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * The main screen: moving between screens, choosing what to send and to whom, receiving, and the
 * consent sheet. One transfer is drawn by TransferPanel, the settings by SettingsPanel.
 */
public class MainActivity extends Activity implements TransferPanel.Host, SettingsPanel.Host {

    // Old name on purpose: renaming it would lose the saved settings of 1.0.0 users
    public static final String PREFS_NAME = "pockethop_prefs";
    public static final String KEY_ALIAS = "pref_device_alias";
    public static final String KEY_PORT = "pref_server_port";
    public static final String KEY_PIN_REQUIRED = "pref_pin_required";
    public static final String KEY_PIN_IN_QR = "pref_pin_in_qr";
    public static final String KEY_IDLE_TIMEOUT = "pref_idle_timeout";
    public static final String KEY_THEME = "pref_theme";
    public static final String KEY_LOCALSEND_COMPAT = "pref_localsend_compat";

    private static final int HOME = 0;
    private static final int WHAT = 1;
    private static final int TEXT = 2;
    private static final int WHO = 3;
    private static final int RECEIVE = 4;
    private static final int TRANSFER = 5;
    private static final int SETTINGS = 6;
    private static final int[] PANELS = {R.id.panel_home, R.id.panel_what, R.id.panel_text, R.id.panel_who,
            R.id.panel_receive, R.id.panel_transfer, R.id.panel_settings};

    private static final int REQUEST_SAF_PICK = 1001;
    private static final int REQUEST_LEGACY_PICK = 1002;
    private static final int REQUEST_PHOTO_PICK = 1003;
    private static final int REQUEST_QR_SCAN = 1004;
    private static final int REQUEST_PERMISSION_STORAGE = 2001;
    private static final int REQUEST_PERMISSION_NOTIF = 2002;

    private static final String STATE_SCREEN = "screen";
    private static final String STATE_SESSION = "session";
    private static final String STATE_PICKUP = "pickup";
    private static final String STATE_PEER = "peer";
    private static final String STATE_OPEN = "open";
    private static final String TEXT_FILE_NAME = ReceivedText.FILE_NAME;

    private static final long NOT_FOUND_DELAY_MS = 6000L;
    private static final long TICK_MS = 1000L;
    /** Screens lower than this hide extras and put the QR code and PIN side by side. */
    private static final int SHORT_SCREEN_DP = 560;
    private static final int MAX_CONSENT_FILES = 5;

    private TransferEngine engine;
    private SharedPreferences prefs;
    private SettingsPanel settings;
    private TransferPanel transferPanel;
    private final Handler uiHandler = new Handler(Looper.getMainLooper());

    private int screen = HOME;
    private TransferSession shownSession;
    /** The incoming transfer last opened, so that leaving it does not open it again. */
    private TransferSession openedIncoming;
    /** How the "what to send" screen was opened; see UiLogic. */
    private int openMode = UiLogic.OPEN_NEW;
    /** The whole list of chosen items is open on the device screen. */
    private boolean showAllItems;
    private int bottomInset;
    /** Receiving was opened to let the other side fetch the chosen files. */
    private boolean pickup;
    /** Shown first in the device list after "send more". */
    private DiscoveryPort.DiscoveredPeer preferredPeer;
    private List<String> peerOrder = new ArrayList<String>();
    private List<String> peerKeys = new ArrayList<String>();
    private boolean notFoundDue;
    private int stopReason;
    private List<TransferSession> homeSessions = new ArrayList<TransferSession>();

    private final List<String> candidateIps = new ArrayList<String>();
    private String ipKey = "";
    private String selectedIp = "";
    /** The addresses last drawn on the receiving screen, or null after a new start. */
    private String netKey;
    private int netTicks;
    private String qrKey = "";
    private Bitmap qrBitmap;
    private Object backCallbackToken;

    /** The consent question shown in the sheet, or null (UI thread only). */
    private ConsentQueue.Entry<ConsentRequest> shownConsent;
    /** Buttons stay off this long after a question appears, so a double tap on the previous one cannot answer it. */
    private static final long CONSENT_ARM_DELAY_MS = 700L;
    private boolean consentArmed;

    private final TransferEngine.ConsentListener consentListener = new TransferEngine.ConsentListener() {
        @Override
        public void onConsentChanged() {
            syncConsentOverlay();
        }
    };

    private final TransferEngine.ServerStateListener serverListener = new TransferEngine.ServerStateListener() {
        @Override
        public void onServerStarted(String ip, int port) {
            stopReason = 0;
            selectedIp = "";
            renderScreen();
        }

        @Override
        public void onServerStopped() {
            // Stopping the server also stops the search, which the device list still needs
            if (screen == WHO) {
                engine.startDiscovery();
            }
            renderScreen();
        }
    };

    private final TransferEngine.PeerDiscoveryListener peerListener = new TransferEngine.PeerDiscoveryListener() {
        @Override
        public void onPeersUpdated(List<DiscoveryPort.DiscoveredPeer> peers) {
            if (screen == WHO) {
                renderPeers();
            }
        }
    };

    private final TransferEngine.SharedFilesListener filesListener = new TransferEngine.SharedFilesListener() {
        @Override
        public void onSharedFilesChanged(List<TransferItem> items) {
            if (screen == WHAT || screen == WHO || screen == RECEIVE) {
                renderScreen();
            }
        }
    };

    private final TransferEngine.TransferProgressListener progressListener =
            new TransferEngine.TransferProgressListener() {
                @Override
                public void onProgress(TransferSession session) {
                    onSessionChanged(session);
                }
            };

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            if (screen == TRANSFER && shownSession != null && !shownSession.isFinished()) {
                transferPanel.render(shownSession);
            }
            if (shownConsent != null) {
                updateConsentTime();
            }
            // Switching Wi-Fi or the hotspot from the notification shade does not call onResume
            if (screen == RECEIVE && ++netTicks % 2 == 0
                    && !networkKey(engine.getAllCandidateIps(), engine.getTetherAddresses()).equals(netKey)) {
                renderReceive();
            }
            uiHandler.postDelayed(this, TICK_MS);
        }
    };

    private final Runnable notFoundTimer = new Runnable() {
        @Override
        public void run() {
            notFoundDue = true;
            renderPeers();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        if (Build.VERSION.SDK_INT >= 35) {
            Api35Insets.apply(findViewById(R.id.layout_root), new Api35Insets.BottomListener() {
                @Override
                public void onBottomInset(int px) {
                    bottomInset = px;
                    applyBottomInset();
                }
            });
        }

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        engine = ((LanShareApp) getApplication()).getTransferEngine();
        settings = new SettingsPanel(this, prefs, engine, this);
        transferPanel = new TransferPanel(this, this);

        setupListeners();
        settings.load(isDark());
        applyTheme();
        placeViews();

        int start = HOME;
        if (savedInstanceState != null) {
            start = restore(savedInstanceState);
        }
        if (start != WHO && !engine.isRunning()) {
            engine.stopDiscovery();
        }
        showScreen(start);
        // A rebuilt screen must not add the same shared files a second time
        if (savedInstanceState == null) {
            handleIncomingShareIntent(getIntent());
        }
    }

    private int restore(Bundle state) {
        int saved = state.getInt(STATE_SCREEN, HOME);
        pickup = state.getBoolean(STATE_PICKUP);
        openMode = state.getInt(STATE_OPEN, UiLogic.OPEN_NEW);
        String[] peer = state.getStringArray(STATE_PEER);
        if (peer != null && peer.length == 6) {
            preferredPeer = new DiscoveryPort.DiscoveredPeer(peer[0], peer[1], peer[2],
                    Integer.parseInt(peer[3]), Boolean.parseBoolean(peer[4]), peer[5]);
        }
        String id = state.getString(STATE_SESSION);
        List<TransferSession> sessions = engine.getVisibleSessions();
        for (int i = 0; i < sessions.size(); i++) {
            if (sessions.get(i).getSessionId().equals(id)) {
                shownSession = sessions.get(i);
            }
        }
        if (engine.getSharedItems().isEmpty()) {
            pickup = false;
        }
        return saved == TRANSFER && shownSession == null ? HOME : saved;
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt(STATE_SCREEN, screen);
        state.putBoolean(STATE_PICKUP, pickup);
        state.putInt(STATE_OPEN, openMode);
        if (shownSession != null) {
            state.putString(STATE_SESSION, shownSession.getSessionId());
        }
        if (preferredPeer != null) {
            state.putStringArray(STATE_PEER, new String[]{preferredPeer.id, preferredPeer.name, preferredPeer.ip,
                    String.valueOf(preferredPeer.port), String.valueOf(preferredPeer.isLocalSend),
                    preferredPeer.fingerprint});
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        engine.setServerStateListener(serverListener);
        engine.setPeerDiscoveryListener(peerListener);
        engine.setSharedFilesListener(filesListener);
        engine.setTransferProgressListener(progressListener);
        engine.setConsentListener(consentListener);
        engine.setConsentUiInFront(true);
        syncConsentOverlay();
        if (screen == TRANSFER && shownSession != null) {
            onSessionChanged(shownSession);
        } else {
            renderScreen();
        }
        uiHandler.removeCallbacks(ticker);
        uiHandler.postDelayed(ticker, TICK_MS);
    }

    @Override
    protected void onPause() {
        super.onPause();
        engine.setConsentUiInFront(false);
        uiHandler.removeCallbacks(ticker);
        if (screen == SETTINGS) {
            settings.commitTexts();
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIncomingShareIntent(intent);
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        placeViews();
        renderScreen();
    }

    // Theme

    @Override
    public boolean isDark() {
        return ThemeHelper.isDark(this, prefs.getInt(KEY_THEME, 0));
    }

    private void applyTheme() {
        ThemeHelper.applyTheme(findViewById(R.id.layout_root), isDark());
    }

    @Override
    public void onThemeChanged() {
        applyTheme();
        settings.refreshAdapters(isDark());
        ipKey = "";
        peerKeys = new ArrayList<String>();
        homeSessions = new ArrayList<TransferSession>();
        ((LinearLayout) findViewById(R.id.ll_sessions)).removeAllViews();
        renderScreen();
    }

    @Override
    public void onSettingsChanged() {
        renderScreen();
    }

    // Wiring

    private void click(int id, final Runnable action) {
        findViewById(id).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                action.run();
            }
        });
    }

    private void setupListeners() {
        click(R.id.btn_back, new Runnable() {
            @Override
            public void run() {
                handleBack();
            }
        });
        click(R.id.btn_bar_settings, new Runnable() {
            @Override
            public void run() {
                showScreen(SETTINGS);
            }
        });
        click(R.id.btn_bar_stop, new Runnable() {
            @Override
            public void run() {
                confirmStopReceiving();
            }
        });

        // Home
        click(R.id.btn_send, new Runnable() {
            @Override
            public void run() {
                TransferSession active = activeSend();
                if (active != null) {
                    showSession(active);
                } else {
                    dropSentItems();
                    openWhat(UiLogic.OPEN_NEW);
                }
            }
        });
        click(R.id.btn_receive, new Runnable() {
            @Override
            public void run() {
                showReceive(false);
            }
        });
        click(R.id.line_name, new Runnable() {
            @Override
            public void run() {
                showScreen(SETTINGS);
            }
        });

        // What to send
        click(R.id.row_photo, new Runnable() {
            @Override
            public void run() {
                launchPhotoPicker();
            }
        });
        click(R.id.row_file, new Runnable() {
            @Override
            public void run() {
                launchFilePicker();
            }
        });
        click(R.id.row_received, new Runnable() {
            @Override
            public void run() {
                launchReceivedPicker();
            }
        });
        click(R.id.row_write, new Runnable() {
            @Override
            public void run() {
                showScreen(TEXT);
            }
        });
        click(R.id.btn_continue, new Runnable() {
            @Override
            public void run() {
                showScreen(WHO);
            }
        });
        click(R.id.row_chosen, new Runnable() {
            @Override
            public void run() {
                showScreen(WHO);
            }
        });
        click(R.id.btn_clear_chosen, new Runnable() {
            @Override
            public void run() {
                engine.clearSharedItems();
                renderScreen();
            }
        });

        // Text
        click(R.id.btn_paste, new Runnable() {
            @Override
            public void run() {
                pasteText();
            }
        });
        click(R.id.btn_text_next, new Runnable() {
            @Override
            public void run() {
                addText();
            }
        });

        // Who
        click(R.id.btn_choose_again, new Runnable() {
            @Override
            public void run() {
                openWhat(UiLogic.OPEN_REPLACE);
            }
        });
        click(R.id.btn_add_more, new Runnable() {
            @Override
            public void run() {
                openWhat(UiLogic.OPEN_ADD);
            }
        });
        click(R.id.btn_show_all, new Runnable() {
            @Override
            public void run() {
                showAllItems = true;
                renderWho();
            }
        });
        click(R.id.btn_refresh, new Runnable() {
            @Override
            public void run() {
                engine.stopDiscovery();
                startSearch();
                renderPeers();
            }
        });
        click(R.id.row_scan, new Runnable() {
            @Override
            public void run() {
                startActivityForResult(new Intent(MainActivity.this, ScanActivity.class), REQUEST_QR_SCAN);
            }
        });
        click(R.id.row_pickup, new Runnable() {
            @Override
            public void run() {
                showReceive(true);
            }
        });
        click(R.id.row_address, new Runnable() {
            @Override
            public void run() {
                askAddress();
            }
        });

        // Receive
        Runnable start = new Runnable() {
            @Override
            public void run() {
                if (engine.isRunning()) {
                    engine.stop(); // running without a LAN address: start again to pick it up
                }
                startReceiving();
            }
        };
        click(R.id.btn_start, start);
        click(R.id.btn_start_outline, start);
        click(R.id.btn_open_tether, new Runnable() {
            @Override
            public void run() {
                if (!TetherSettings.open(MainActivity.this)) {
                    toast(R.string.open_no_app);
                }
            }
        });
        click(R.id.btn_copy_url, new Runnable() {
            @Override
            public void run() {
                String url = ((TextView) findViewById(R.id.tv_url)).getText().toString();
                if (engine.isRunning() && url.startsWith("http")) {
                    ApiCompat.getClipboardPort().setText(MainActivity.this, url);
                    toast(R.string.url_copied);
                }
            }
        });
        click(R.id.btn_regen_pin, new Runnable() {
            @Override
            public void run() {
                engine.regeneratePin();
                renderReceive();
                toast(R.string.pin_regenerated);
            }
        });
        click(R.id.btn_pickup_cancel, new Runnable() {
            @Override
            public void run() {
                pickup = false;
                engine.setOffering(false);
                engine.clearSharedItems();
                renderScreen();
            }
        });
        ((Spinner) findViewById(R.id.sp_ip)).setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < candidateIps.size() && !candidateIps.get(position).equals(selectedIp)) {
                    selectedIp = candidateIps.get(position);
                    renderReceive();
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        // Consent sheet
        click(R.id.btn_accept, new Runnable() {
            @Override
            public void run() {
                answerShownConsent(true);
            }
        });
        click(R.id.btn_reject, new Runnable() {
            @Override
            public void run() {
                answerShownConsent(false);
            }
        });
    }

    private void toast(int message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    // Moving between screens

    private void openWhat(int mode) {
        openMode = mode;
        showScreen(WHAT);
    }

    private void showScreen(int target) {
        if ((target == WHO || target == WHAT) && engine.getSharedItems().isEmpty()) {
            target = WHAT;
            openMode = UiLogic.OPEN_NEW;
        }
        if (screen == SETTINGS && target != SETTINGS) {
            settings.commitTexts();
        }
        // A result that has been seen is not listed again
        if (screen == TRANSFER && target != TRANSFER && shownSession != null) {
            if (shownSession.isFinished()) {
                dropSentItems();
                if (shownSession.isIncoming()) {
                    dismissSeenResults();
                }
                engine.dismissSession(shownSession);
            }
            shownSession = null;
        }
        if (screen == TRANSFER && target != TRANSFER) {
            transferPanel.clear();
        }
        if (screen == WHO && target != WHO) {
            uiHandler.removeCallbacks(notFoundTimer);
            // While receiving, the search also keeps this device visible to LocalSend
            if (!engine.isRunning()) {
                engine.stopDiscovery();
            }
        }
        boolean entering = screen != target;
        screen = target;
        // Chosen items are offered only while receiving was opened for them to be fetched
        if (target != RECEIVE && target != TRANSFER) {
            pickup = false;
        }
        engine.setOffering(pickup);
        if (target == HOME) {
            preferredPeer = null;
            openMode = UiLogic.OPEN_NEW;
        }
        for (int i = 0; i < PANELS.length; i++) {
            findViewById(PANELS[i]).setVisibility(i == target ? View.VISIBLE : View.GONE);
        }
        applyBottomInset();
        if (target == SETTINGS) {
            settings.showAbout();
        }
        if (entering) {
            hideKeyboard();
            ((ScrollView) findViewById(PANELS[target])).scrollTo(0, 0);
            if (target == WHO) {
                showAllItems = false;
                peerOrder = new ArrayList<String>();
                startSearch();
            }
        }
        renderScreen();
        updateBackCallbackRegistration();
    }

    /** Files that have arrived must not go out again with the next ones. */
    private void dropSentItems() {
        if (engine.getSharedItems().isEmpty()) {
            return;
        }
        List<TransferSession> sessions = engine.getVisibleSessions();
        for (int i = 0; i < sessions.size(); i++) {
            TransferSession s = sessions.get(i);
            if (!s.isIncoming() && s.getState() == TransferSession.STATE_COMPLETED) {
                List<TransferItem> items = s.getItems();
                for (int j = 0; j < items.size(); j++) {
                    engine.removeSharedItem(items.get(j).getId());
                }
            }
        }
    }

    /** The other finished incoming transfers were listed on the same result screen. */
    private void dismissSeenResults() {
        List<TransferSession> seen = receivedGroup().getSessions();
        for (int i = 0; i < seen.size(); i++) {
            if (seen.get(i).isFinished()) {
                engine.dismissSession(seen.get(i));
            }
        }
    }

    @Override
    public ReceivedGroup receivedGroup() {
        return ReceivedGroup.of(engine.getVisibleSessions());
    }

    /** Shows one transfer. */
    private void showSession(TransferSession session) {
        if (session.isIncoming()) {
            openedIncoming = session;
        }
        // Finished incoming transfers stay, to be listed together
        if (screen == TRANSFER && shownSession != null && shownSession != session && shownSession.isFinished()
                && !(shownSession.isIncoming() && session.isIncoming())) {
            engine.dismissSession(shownSession);
        }
        shownSession = session;
        showScreen(TRANSFER);
        ((ScrollView) findViewById(R.id.panel_transfer)).scrollTo(0, 0);
    }

    private void showReceive(boolean forPickup) {
        pickup = forPickup;
        stopReason = 0;
        showScreen(RECEIVE);
        if (!engine.isRunning()) {
            startReceiving();
        }
    }

    private void renderScreen() {
        renderBar();
        if (screen == HOME) {
            renderHome();
        } else if (screen == WHAT) {
            renderWhat();
        } else if (screen == WHO) {
            renderWho();
        } else if (screen == RECEIVE) {
            renderReceive();
        } else if (screen == TRANSFER && shownSession != null) {
            transferPanel.render(shownSession);
        }
    }

    private void renderBar() {
        int title = R.string.app_name;
        if (screen == WHAT) {
            title = whatTitle();
        } else if (screen == TEXT) {
            title = R.string.title_text;
        } else if (screen == WHO) {
            title = R.string.title_who;
        } else if (screen == RECEIVE) {
            title = pickup ? R.string.title_pickup : R.string.title_receive;
        } else if (screen == TRANSFER) {
            title = shownSession != null && shownSession.isIncoming()
                    ? R.string.title_receiving : R.string.title_sending;
        } else if (screen == SETTINGS) {
            title = R.string.title_settings;
        }
        // On a tall screen these titles head the content instead
        boolean headed = !isShortScreen()
                && (screen == WHAT || screen == TEXT || screen == WHO || screen == TRANSFER);
        ((TextView) findViewById(R.id.tv_bar_title)).setText(headed ? "" : getString(title));
        show(R.id.btn_back, screen != HOME);
        show(R.id.btn_bar_settings, screen == HOME);
        show(R.id.btn_bar_stop, screen == RECEIVE && engine.isRunning());
    }

    private int whatTitle() {
        return openMode == UiLogic.OPEN_ADD ? R.string.title_add : R.string.title_what;
    }

    /** On the first screen the rabbit reaches the bottom edge, behind the system bar. */
    private void applyBottomInset() {
        View root = findViewById(R.id.layout_root);
        root.setPadding(root.getPaddingLeft(), root.getPaddingTop(), root.getPaddingRight(),
                screen == HOME ? 0 : bottomInset);
        findViewById(R.id.overlay_consent).setPadding(0, 0, 0, screen == HOME ? bottomInset : 0);
        ((RabbitView) findViewById(R.id.view_rabbit)).setInset(bottomInset);
    }

    private void show(int id, boolean visible) {
        findViewById(id).setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    // Layout for the screen size

    private boolean isLandscape() {
        DisplayMetrics m = getResources().getDisplayMetrics();
        return m.widthPixels > m.heightPixels;
    }

    @Override
    public boolean isShortScreen() {
        DisplayMetrics m = getResources().getDisplayMetrics();
        return m.heightPixels / m.density < SHORT_SCREEN_DP;
    }

    /** Keeps the content narrow and centered, starting at a height that the hand reaches. */
    private void placePanels() {
        DisplayMetrics m = getResources().getDisplayMetrics();
        int max = ThemeHelper.dpToPx(this, isLandscape() ? 760 : 460);
        int side = Math.max(ThemeHelper.dpToPx(this, 16), (m.widthPixels - max) / 2);
        int height = (int) (m.heightPixels / m.density);
        for (int i = 0; i < PANELS.length; i++) {
            int top = i == SETTINGS ? 4 : UiLogic.topSpace(height, i == RECEIVE ? 640 : 460);
            ((ViewGroup) findViewById(PANELS[i])).getChildAt(0).setPadding(side,
                    ThemeHelper.dpToPx(this, top), side, i == HOME ? 0 : ThemeHelper.dpToPx(this, 16));
        }
        View sheet = findViewById(R.id.consent_sheet);
        ViewGroup.LayoutParams lp = sheet.getLayoutParams();
        lp.width = Math.min(m.widthPixels - ThemeHelper.dpToPx(this, 32), ThemeHelper.dpToPx(this, 420));
        sheet.setLayoutParams(lp);
    }

    private void placeViews() {
        boolean land = isLandscape();
        boolean beside = isShortScreen() && !land;

        placePanels();
        show(R.id.tv_home_lead, !isShortScreen());
        show(R.id.tv_title_what, !isShortScreen());
        show(R.id.tv_title_text, !isShortScreen());
        show(R.id.tv_title_who, !isShortScreen());
        int tileHeight = ThemeHelper.dpToPx(this, isShortScreen() ? 84 : 104);
        findViewById(R.id.row_photo).setMinimumHeight(tileHeight);
        findViewById(R.id.row_file).setMinimumHeight(tileHeight);
        findViewById(R.id.row_received).setMinimumHeight(tileHeight);
        findViewById(R.id.row_write).setMinimumHeight(tileHeight);
        int buttonHeight = ThemeHelper.dpToPx(this, isShortScreen() ? 84 : 120);
        findViewById(R.id.btn_send).setMinimumHeight(buttonHeight);
        findViewById(R.id.btn_receive).setMinimumHeight(buttonHeight);
        columns(R.id.ll_home_buttons, R.id.btn_send, R.id.btn_receive, land);

        columns(R.id.who_columns, R.id.who_left, R.id.who_right, land);
        move(R.id.who_others, land ? R.id.who_left : R.id.who_root, -1);

        columns(R.id.rc_columns, R.id.rc_left, R.id.rc_right, land);
        move(R.id.card_pin, beside ? R.id.rc_pin_slot : R.id.rc_right, 0);
        ((LinearLayout.LayoutParams) findViewById(R.id.card_pin).getLayoutParams()).topMargin =
                beside ? 0 : ThemeHelper.dpToPx(this, 12);
        move(R.id.rc_url_group, land ? R.id.rc_right : beside ? R.id.rc_left : R.id.card_qr, land ? 0 : -1);
        // Beside the QR code, so that the whole code is visible without scrolling
        move(R.id.rc_ip, land ? R.id.rc_right : R.id.rc_running, land ? -1 : 0);
        // After rc_ip, so that it stays above the address choice; beside the code in landscape
        move(R.id.box_pickup, land ? R.id.rc_right : R.id.rc_running, 0);
        ((LinearLayout) findViewById(R.id.rc_qr_row))
                .setOrientation(beside ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        size(R.id.card_qr, beside ? ViewGroup.LayoutParams.WRAP_CONTENT : ViewGroup.LayoutParams.MATCH_PARENT, 0, 0);
        ((LinearLayout) findViewById(R.id.pin_row))
                .setOrientation(beside ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        size(R.id.pin_texts, beside ? ViewGroup.LayoutParams.MATCH_PARENT : 0, beside ? 0 : 1, 0);
        size(R.id.rc_pin_slot, beside ? 0 : ViewGroup.LayoutParams.MATCH_PARENT, beside ? 1 : 0, beside ? 10 : 0);
    }

    private void columns(int container, int first, int second, boolean side) {
        ((LinearLayout) findViewById(container))
                .setOrientation(side ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        int width = side ? 0 : ViewGroup.LayoutParams.MATCH_PARENT;
        size(first, width, side ? 1 : 0, 0);
        size(second, width, side ? 1 : 0, side ? 12 : 0);
    }

    private void size(int id, int width, float weight, int leftMarginDp) {
        View view = findViewById(id);
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) view.getLayoutParams();
        lp.width = width;
        lp.weight = weight;
        lp.leftMargin = ThemeHelper.dpToPx(this, leftMarginDp);
        view.setLayoutParams(lp);
    }

    private void move(int childId, int parentId, int index) {
        View child = findViewById(childId);
        ViewGroup parent = (ViewGroup) findViewById(parentId);
        if (child.getParent() != parent) {
            ((ViewGroup) child.getParent()).removeView(child);
            parent.addView(child, index);
        }
    }

    // Home

    private void renderHome() {
        ((TextView) findViewById(R.id.tv_home_name)).setText(engine.getDeviceAlias());
        boolean running = engine.isRunning();
        ((TextView) findViewById(R.id.tv_receive_desc)).setText(
                running ? R.string.home_receiving_desc : R.string.home_receive_desc);
        show(R.id.view_receive_dot, running);
        renderHomeSessions();
    }

    private void renderHomeSessions() {
        List<TransferSession> sessions = engine.getVisibleSessions();
        for (int i = sessions.size() - 1; i >= 0; i--) {
            TransferSession s = sessions.get(i);
            // Nothing to show for a cancelled transfer that moved no file
            if (s.getState() == TransferSession.STATE_CANCELLED && s.getCompletedCount() == 0) {
                engine.dismissSession(s);
                sessions.remove(i);
            }
        }
        LinearLayout card = (LinearLayout) findViewById(R.id.ll_sessions);
        card.setVisibility(sessions.isEmpty() ? View.GONE : View.VISIBLE);
        List<View> rows = new ArrayList<View>();
        if (!sessions.equals(homeSessions)) {
            homeSessions = sessions;
            card.removeAllViews();
            for (int i = 0; i < sessions.size(); i++) {
                final TransferSession s = sessions.get(i);
                View row = Rows.add(card, isDark());
                row.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showSession(s);
                    }
                });
            }
        }
        for (int i = 0; i < card.getChildCount(); i++) {
            // Every other child is a dividing line
            if (i % 2 == 0) {
                rows.add(card.getChildAt(i));
            }
        }
        for (int i = 0; i < sessions.size() && i < rows.size(); i++) {
            TransferSession s = sessions.get(i);
            Rows.bind(rows.get(i), s.isIncoming() ? IconView.DOWN : IconView.UP,
                    TransferPanel.headline(this, s), TransferPanel.summary(this, s));
        }
        renderHomeChosen();
    }

    /** Items that stay chosen are shown, so that they are not forgotten. */
    private void renderHomeChosen() {
        boolean sending = activeSend() != null;
        if (!sending) {
            dropSentItems();
        }
        List<TransferItem> items = engine.getSharedItems();
        boolean visible = !sending && !items.isEmpty();
        show(R.id.row_chosen, visible);
        if (visible) {
            Rows.chosen(findViewById(R.id.chosen_home), getString(R.string.home_chosen), items);
        }
    }

    // What to send

    private void renderWhat() {
        ((TextView) findViewById(R.id.tv_title_what)).setText(whatTitle());
        bindTile(R.id.row_photo, IconView.IMAGE,
                Build.VERSION.SDK_INT >= 19 ? R.string.what_photos_videos : R.string.what_photos);
        bindTile(R.id.row_file, IconView.FILE, R.string.what_files);
        bindTile(R.id.row_received, IconView.DOWN, R.string.what_received);
        show(R.id.row_received, ApiCompat.getReceivedFolder(this) != null);
        bindTile(R.id.row_write, IconView.TEXT, R.string.what_text);

        List<TransferItem> items = engine.getSharedItems();
        show(R.id.box_chosen, !items.isEmpty());
        if (!items.isEmpty()) {
            Rows.chosen(findViewById(R.id.chosen_what),
                    getString(R.string.what_chosen) + getString(R.string.dot_separator) + countAndSize(items), items);
            ((TextView) findViewById(R.id.tv_chosen_hint)).setText(UiLogic.chosenHint(openMode));
        }
    }

    private void bindTile(int id, int icon, int title) {
        View tile = findViewById(id);
        ((IconView) tile.findViewById(R.id.tile_icon)).setIcon(icon);
        ((TextView) tile.findViewById(R.id.tile_title)).setText(title);
    }

    private void pasteText() {
        String text = ApiCompat.getClipboardPort().getText(this);
        if (text == null || text.length() == 0) {
            toast(R.string.clipboard_empty);
            return;
        }
        EditText et = (EditText) findViewById(R.id.et_text);
        int at = Math.max(0, et.getSelectionStart());
        et.getText().insert(at, text);
    }

    private void addText() {
        EditText et = (EditText) findViewById(R.id.et_text);
        String text = et.getText().toString();
        if (text.trim().length() == 0) {
            toast(R.string.text_empty_warning);
            return;
        }
        if (UiLogic.replacesItems(openMode)) {
            engine.clearSharedItems();
        } else {
            // Only one typed text at a time
            List<TransferItem> items = engine.getSharedItems();
            for (int i = 0; i < items.size(); i++) {
                TransferItem item = items.get(i);
                if (item.getUriOrFile() instanceof byte[] && TEXT_FILE_NAME.equals(item.getName())) {
                    engine.removeSharedItem(item.getId());
                }
            }
        }
        byte[] bytes = Utf8.encode(text);
        engine.addSharedItem(new TransferItem(TEXT_FILE_NAME, bytes.length, "text/plain", bytes));
        et.setText("");
        showScreen(WHO);
    }

    // Choosing a device

    private void startSearch() {
        notFoundDue = false;
        peerKeys = new ArrayList<String>();
        uiHandler.removeCallbacks(notFoundTimer);
        uiHandler.postDelayed(notFoundTimer, NOT_FOUND_DELAY_MS);
        engine.startDiscovery();
    }

    private void renderWho() {
        renderItems();

        Rows.bind(findViewById(R.id.row_scan), IconView.QR, getString(R.string.scan_row),
                getString(R.string.scan_row_desc));
        show(R.id.row_scan, getPackageManager().hasSystemFeature(PackageManager.FEATURE_CAMERA));
        Rows.bind(findViewById(R.id.row_pickup), IconView.COMPUTER, getString(R.string.pickup_row),
                getString(R.string.pickup_row_desc));
        Rows.bind(findViewById(R.id.row_address), IconView.KEYBOARD, getString(R.string.address_row), null);
        renderPeers();
    }

    /** "3 items · 5.2 MB" */
    private String countAndSize(List<TransferItem> items) {
        long total = 0;
        for (int i = 0; i < items.size(); i++) {
            total += Math.max(0L, items.get(i).getSize());
        }
        return getResources().getQuantityString(R.plurals.items_count, items.size(), items.size())
                + getString(R.string.dot_separator) + ApiCompat.formatFileSize(total);
    }

    /** The box that lists what is about to be sent. */
    private void renderItems() {
        List<TransferItem> items = engine.getSharedItems();
        ((TextView) findViewById(R.id.tv_items_summary)).setText(countAndSize(items));

        int shown = UiLogic.visibleItems(items.size(), isShortScreen(), showAllItems);
        LinearLayout list = (LinearLayout) findViewById(R.id.ll_items);
        list.removeAllViews();
        for (int i = 0; i < shown; i++) {
            final TransferItem item = items.get(i);
            View row = LayoutInflater.from(this).inflate(R.layout.item_queued, list, false);
            ThemeHelper.applyTheme(row, isDark());
            ((IconView) row.findViewById(R.id.queued_icon)).setIcon(Rows.iconFor(item));
            ((TextView) row.findViewById(R.id.queued_name)).setText(item.getName());
            View remove = row.findViewById(R.id.queued_remove);
            remove.setContentDescription(getString(R.string.remove_item_description, item.getName()));
            remove.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    engine.removeSharedItem(item.getId());
                    if (engine.getSharedItems().isEmpty()) {
                        openWhat(UiLogic.OPEN_NEW);
                    } else {
                        renderScreen();
                    }
                }
            });
            list.addView(row);
        }
        int rest = items.size() - shown;
        show(R.id.btn_show_all, rest > 0);
        if (rest > 0) {
            ((TextView) findViewById(R.id.btn_show_all)).setText(getString(R.string.show_more_items, rest));
        }
    }

    private void renderPeers() {
        if (screen != WHO) {
            return;
        }
        List<DiscoveryPort.DiscoveredPeer> peers = engine.getDiscoveredPeers();
        String first = null;
        if (preferredPeer != null) {
            for (int i = 0; i < peers.size(); i++) {
                DiscoveryPort.DiscoveredPeer p = peers.get(i);
                if (p.id.equals(preferredPeer.id) || (p.ip.equals(preferredPeer.ip) && p.port == preferredPeer.port)) {
                    first = p.id;
                    if (preferredPeer.fingerprint != null) {
                        // Known from its QR code: sending on must not drop that check
                        peers.set(i, new DiscoveryPort.DiscoveredPeer(p.id, p.name, p.ip, p.port, false,
                                preferredPeer.fingerprint));
                    }
                }
            }
            if (first == null) {
                peers.add(preferredPeer);
                first = preferredPeer.id;
            }
        }
        List<String> ids = new ArrayList<String>();
        for (int i = 0; i < peers.size(); i++) {
            ids.add(peers.get(i).id);
        }
        peerOrder = UiLogic.keepOrder(peerOrder, ids);
        if (first != null) {
            peerOrder.remove(first);
            peerOrder.add(0, first);
        }
        final List<DiscoveryPort.DiscoveredPeer> ordered = new ArrayList<DiscoveryPort.DiscoveredPeer>();
        List<String> names = new ArrayList<String>();
        for (int i = 0; i < peerOrder.size(); i++) {
            DiscoveryPort.DiscoveredPeer p = peers.get(ids.indexOf(peerOrder.get(i)));
            ordered.add(p);
            names.add(p.name);
        }

        show(R.id.ll_peers, !ordered.isEmpty());
        show(R.id.tv_searching, !(notFoundDue && ordered.isEmpty()));
        show(R.id.card_not_found, notFoundDue && ordered.isEmpty());
        if (notFoundDue && ordered.isEmpty()) {
            TextView vpn = (TextView) findViewById(R.id.tv_not_found_vpn);
            boolean on = engine.isVpnActive();
            vpn.setVisibility(on ? View.VISIBLE : View.GONE);
            if (on) {
                vpn.setText(R.string.not_found_vpn);
                vpn.setTag("text_danger");
                ThemeHelper.applyTheme(vpn, isDark());
            }
        }

        List<String> keys = new ArrayList<String>();
        List<String> kinds = new ArrayList<String>();
        for (int i = 0; i < ordered.size(); i++) {
            DiscoveryPort.DiscoveredPeer p = ordered.get(i);
            String kind = getString(p.isLocalSend ? R.string.peer_badge_localsend : R.string.peer_badge_app);
            if (UiLogic.isDuplicateName(names, i)) {
                kind += getString(R.string.dot_separator) + p.ip;
            }
            kinds.add(kind);
            // The fingerprint too: a kept row would go on sending with the old one
            keys.add(p.id + '\n' + p.name + '\n' + p.ip + '\n' + p.port + '\n' + kind + '\n' + p.fingerprint);
        }
        // Rebuilding a row would cancel a press in progress, so the unchanged ones at the top stay
        int keep = UiLogic.commonPrefix(peerKeys, keys);
        peerKeys = keys;
        LinearLayout list = (LinearLayout) findViewById(R.id.ll_peers);
        if (list.getChildCount() > keep) {
            list.removeViews(keep, list.getChildCount() - keep);
        }
        for (int i = keep; i < ordered.size(); i++) {
            final DiscoveryPort.DiscoveredPeer peer = ordered.get(i);
            View card = LayoutInflater.from(this).inflate(R.layout.item_peer, list, false);
            ThemeHelper.applyTheme(card, isDark());
            if (i == 0) {
                ((LinearLayout.LayoutParams) card.getLayoutParams()).topMargin = 0;
            }
            ((IconView) card.findViewById(R.id.peer_icon))
                    .setIcon(peer.isLocalSend ? IconView.COMPUTER : IconView.PHONE);
            ((TextView) card.findViewById(R.id.peer_name)).setText(peer.name);
            ((TextView) card.findViewById(R.id.peer_kind)).setText(kinds.get(i));
            View send = card.findViewById(R.id.peer_send);
            send.setContentDescription(getString(R.string.send_to_device, peer.name));
            send.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startSend(peer);
                }
            });
            list.addView(card);
        }
    }

    private TransferSession activeSend() {
        List<TransferSession> sessions = engine.getVisibleSessions();
        for (int i = 0; i < sessions.size(); i++) {
            if (!sessions.get(i).isIncoming() && !sessions.get(i).isFinished()) {
                return sessions.get(i);
            }
        }
        return null;
    }

    private void startSend(DiscoveryPort.DiscoveredPeer peer) {
        TransferSession session = activeSend();
        if (session == null) {
            List<TransferItem> items = engine.getSharedItems();
            if (items.isEmpty()) {
                showScreen(WHAT);
                return;
            }
            session = engine.sendFilesToPeer(peer, items);
        }
        if (session != null) {
            preferredPeer = null;
            showSession(session);
        }
    }

    private DiscoveryPort.DiscoveredPeer manualPeer(String ip, int port) {
        return manualPeer(ip, port, null);
    }

    private DiscoveryPort.DiscoveredPeer manualPeer(String ip, int port, String fingerprint) {
        // A fingerprint means HopHutch: LocalSend would not check it
        return new DiscoveryPort.DiscoveredPeer("manual_" + ip + "_" + port, ip, ip, port,
                fingerprint == null && port == 53317, fingerprint);
    }

    private AlertDialog.Builder dialogBuilder() {
        return Build.VERSION.SDK_INT >= 11 ? Api11Dialog.builder(this, isDark()) : new AlertDialog.Builder(this);
    }

    private void askAddress() {
        AlertDialog.Builder builder = dialogBuilder();
        final EditText input = new EditText(
                Build.VERSION.SDK_INT >= 11 ? Api11Dialog.context(builder) : this);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        input.setHint(R.string.address_hint);
        FrameLayout frame = new FrameLayout(this);
        int side = ThemeHelper.dpToPx(this, 20);
        frame.setPadding(side, ThemeHelper.dpToPx(this, 8), side, 0);
        frame.addView(input);
        final AlertDialog dialog = builder
                .setTitle(R.string.address_row)
                .setView(frame)
                .setPositiveButton(R.string.btn_send, null)
                .setNegativeButton(R.string.btn_cancel, null)
                .create();
        dialog.show();
        // Replaced after show so that a wrong form leaves the window open
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String[] address = UiLogic.parseAddress(input.getText().toString());
                if (address == null) {
                    input.setError(getString(R.string.invalid_address));
                    toast(R.string.invalid_address);
                    return;
                }
                dialog.dismiss();
                startSend(manualPeer(address[0], Integer.parseInt(address[1])));
            }
        });
    }

    private void handleScannedQr(String qrText) {
        final PeerQrParser.PeerEndpoint endpoint = PeerQrParser.parse(qrText);
        if (endpoint == null) {
            toast(R.string.toast_not_app_qr);
            return;
        }
        int count = engine.getSharedItems().size();
        if (count == 0) {
            showScreen(WHAT);
            return;
        }
        AlertDialog.Builder builder = dialogBuilder();
        builder.setMessage(getResources().getQuantityString(R.plurals.send_to_peer_format, count, count,
                endpoint.toAddress()));
        builder.setPositiveButton(R.string.btn_yes, new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                startSend(manualPeer(endpoint.ip, endpoint.port, endpoint.fingerprint));
            }
        });
        builder.setNegativeButton(R.string.btn_cancel, null);
        builder.show();
    }

    // Receiving

    private void startReceiving() {
        stopReason = 0;
        if (!ApiCompat.hasStoragePermission(this)) {
            stopReason = R.string.permission_denied_storage;
            requestPermission(REQUEST_PERMISSION_STORAGE, "android.permission.WRITE_EXTERNAL_STORAGE",
                    "android.permission.READ_EXTERNAL_STORAGE");
            renderScreen();
            return;
        }
        if (Build.VERSION.SDK_INT >= 33 && !ApiCompat.hasNotificationPermission(this)) {
            requestPermission(REQUEST_PERMISSION_NOTIF, "android.permission.POST_NOTIFICATIONS");
        }
        netKey = null;
        if (!engine.start(settings.port())) {
            stopReason = R.string.start_failed;
        }
        selectedIp = "";
        renderScreen();
    }

    private void requestPermission(int request, String... permissions) {
        if (Build.VERSION.SDK_INT >= 23) {
            try {
                Method m = Activity.class.getMethod("requestPermissions", String[].class, int.class);
                m.invoke(this, permissions, request);
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        if (requestCode == REQUEST_PERMISSION_STORAGE && ApiCompat.hasStoragePermission(this)) {
            startReceiving();
        }
    }

    private boolean hasActiveIncoming() {
        List<TransferSession> sessions = engine.getVisibleSessions();
        for (int i = 0; i < sessions.size(); i++) {
            if (sessions.get(i).isIncoming() && !sessions.get(i).isFinished()) {
                return true;
            }
        }
        return false;
    }

    private void stopReceiving() {
        engine.stop();
        showScreen(HOME);
    }

    private void confirmStopReceiving() {
        if (!hasActiveIncoming()) {
            stopReceiving();
            return;
        }
        dialogBuilder()
                .setMessage(R.string.confirm_stop_receiving)
                .setPositiveButton(R.string.btn_yes, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        stopReceiving();
                    }
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private void renderReceive() {
        if (screen != RECEIVE) {
            return;
        }
        renderBar();
        boolean running = engine.isRunning();
        List<String> ips = engine.getAllCandidateIps();
        List<String> tether = engine.getTetherAddresses();
        String net = networkKey(ips, tether);
        if (netKey != null && !net.equals(netKey)) {
            engine.announceAgain();
        }
        netKey = net;
        // An address that is gone must not stay on the screen
        String ip = running && ips.contains(selectedIp) ? selectedIp : engine.getPrimaryIp();
        boolean reachable = ip != null && ip.length() > 0 && !"127.0.0.1".equals(ip) && !"0.0.0.0".equals(ip);
        boolean ready = running && reachable;
        show(R.id.rc_status, ready);
        show(R.id.rc_running, ready);
        show(R.id.rc_stopped, !ready);
        show(R.id.tv_vpn, running && engine.isVpnActive());
        if (!ready) {
            boolean noNetwork = running || (stopReason == 0 && !LocalIpResolver.isLanAddress(ip));
            show(R.id.rc_no_wifi, noNetwork);
            show(R.id.tv_stop_reason, !noNetwork);
            show(R.id.btn_start, !noNetwork);
            // A running server turns to the QR code by itself once there is an address
            show(R.id.btn_start_outline, noNetwork && !running);
            ((TextView) findViewById(R.id.tv_stop_reason))
                    .setText(stopReason != 0 ? stopReason : R.string.receive_stopped);
            return;
        }

        long minutes = engine.getIdleTimeoutMinutes();
        ((TextView) findViewById(R.id.tv_auto_stop)).setText(minutes > 0
                ? getString(R.string.auto_stop_after, (int) minutes) : getString(R.string.auto_stop_never));
        renderIps(ips, tether, ip);
        boolean tethered = tether.contains(selectedIp);
        show(R.id.rc_tether_steps, tethered);
        renderQr(selectedIp, tethered);

        show(R.id.card_pin, engine.isPinRequired());
        ((TextView) findViewById(R.id.tv_pin)).setText(engine.getPin());
        List<TransferItem> items = engine.getSharedItems();
        boolean offered = pickup && !items.isEmpty();
        show(R.id.box_pickup, offered);
        if (offered) {
            Rows.chosen(findViewById(R.id.chosen_pickup),
                    getString(R.string.pickup_items) + getString(R.string.dot_separator) + countAndSize(items), items);
        }
        View hint = findViewById(R.id.row_peer_hint);
        Rows.bind(hint, IconView.PHONE, getString(R.string.peer_hint_title),
                getString(R.string.peer_hint_desc, engine.getDeviceAlias()));
        Rows.passive(hint);
    }

    private static String networkKey(List<String> ips, List<String> tether) {
        return ips.toString() + tether;
    }

    private void renderIps(List<String> ips, List<String> tether, String current) {
        if (ips.isEmpty()) {
            ips.add(current);
        }
        if (!ips.contains(selectedIp)) {
            selectedIp = ips.contains(current) ? current : ips.get(0);
        }
        show(R.id.rc_ip, ips.size() > 1);
        ((TextView) findViewById(R.id.tv_ip_hint))
                .setText(tether.isEmpty() ? R.string.ip_hint : R.string.ip_hint_tether);
        String key = networkKey(ips, tether) + isDark();
        if (!key.equals(ipKey)) {
            ipKey = key;
            candidateIps.clear();
            candidateIps.addAll(ips);
            List<String> labels = new ArrayList<String>(ips.size());
            for (int i = 0; i < ips.size(); i++) {
                labels.add(getString(tether.contains(ips.get(i)) ? R.string.ip_label_tether
                        : R.string.ip_label_lan, ips.get(i)));
            }
            Spinner spinner = (Spinner) findViewById(R.id.sp_ip);
            spinner.setAdapter(new ThemeHelper.ThemedSpinnerAdapter(this, labels, isDark()));
            spinner.setSelection(Math.max(0, candidateIps.indexOf(selectedIp)));
        }
    }

    private void renderQr(String ip, boolean tethered) {
        String pin = prefs.getBoolean(KEY_PIN_IN_QR, false) && engine.isPinRequired() ? engine.getPin() : null;
        // The address shown as text stays short; only the code carries the fingerprint
        String url = PeerQrUrl.build(ip, engine.getServerPort(), pin, null);
        String content = PeerQrUrl.build(ip, engine.getServerPort(), pin, engine.getTlsFingerprint());
        ((TextView) findViewById(R.id.tv_url)).setText(url);

        DisplayMetrics m = getResources().getDisplayMetrics();
        int target;
        if (isLandscape()) {
            // The hotspot steps stand above the code and take some of the height
            target = (int) Math.min(m.widthPixels * 0.35,
                    m.heightPixels - (tethered ? 240 : 190) * m.density);
        } else if (isShortScreen()) {
            target = (int) Math.min(m.widthPixels * 0.45, 150 * m.density);
        } else {
            target = (int) Math.min(m.widthPixels * 0.6, 220 * m.density);
        }
        // 111 gives a code with a fingerprint (33 modules and a margin of 2) 3 pixels per module
        target = Math.max(111, target);

        String key = content + ' ' + target;
        if (key.equals(qrKey)) {
            return;
        }
        ImageView image = (ImageView) findViewById(R.id.iv_qr);
        Bitmap qr = QrBitmapHelper.createQrBitmap(content, target);
        if (qr != null) {
            // Already in screen pixels: a changed display size must not stretch it
            qr.setDensity(Bitmap.DENSITY_NONE);
        }
        image.setImageBitmap(qr);
        image.setVisibility(qr != null ? View.VISIBLE : View.GONE);
        recycleQr();
        qrBitmap = qr;
        qrKey = qr != null ? key : "";
    }

    private void recycleQr() {
        if (qrBitmap != null && !qrBitmap.isRecycled()) {
            qrBitmap.recycle();
        }
        qrBitmap = null;
    }

    // One transfer

    private void onSessionChanged(TransferSession session) {
        if (screen == HOME) {
            renderHomeSessions();
            return;
        }
        // Accepted while a send was on screen
        if (screen == RECEIVE && session.isIncoming() && session != openedIncoming
                && session.getState() != TransferSession.STATE_CANCELLED) {
            showSession(session);
            return;
        }
        if (screen != TRANSFER || shownSession == null) {
            return;
        }
        if (session != shownSession) {
            // The incoming screen also lists the other incoming transfers
            if (session.isIncoming() && shownSession.isIncoming()) {
                transferPanel.render(shownSession);
            }
            return;
        }
        boolean cancelled = session.getState() == TransferSession.STATE_CANCELLED;
        if (cancelled && !session.isIncoming()) {
            // No result screen: back to the device list with the files still chosen
            showScreen(WHO);
        } else if (cancelled && session.getCompletedCount() == 0) {
            TransferSession next = receivedGroup().newestFinished();
            if (next != null) {
                showSession(next);
            } else {
                showScreen(engine.isRunning() ? RECEIVE : HOME);
            }
        } else {
            renderScreen();
        }
    }

    @Override
    public void cancel(TransferSession session) {
        engine.cancelSession(session);
        onSessionChanged(session);
    }

    @Override
    public void finishSend() {
        engine.clearSharedItems();
        showScreen(HOME);
    }

    @Override
    public void sendMore(TransferSession session) {
        DiscoveryPort.DiscoveredPeer peer = engine.getPeer(session);
        engine.clearSharedItems();
        preferredPeer = peer;
        openWhat(UiLogic.OPEN_NEW);
    }

    @Override
    public void retry(TransferSession session) {
        DiscoveryPort.DiscoveredPeer peer = engine.getPeer(session);
        if (peer == null) {
            otherPeer(session);
            return;
        }
        TransferSession next = activeSend();
        if (next == null) {
            next = engine.sendFilesToPeer(peer, session.getItems());
        }
        if (next != null) {
            showSession(next);
        }
    }

    @Override
    public void sendWithoutEncryption(TransferSession session) {
        DiscoveryPort.DiscoveredPeer peer = engine.getPeer(session);
        if (peer == null) {
            otherPeer(session);
            return;
        }
        TransferSession next = activeSend();
        if (next == null) {
            next = engine.sendFilesToPeer(peer, session.getItems(), true);
        }
        if (next != null) {
            showSession(next);
        }
    }

    @Override
    public void otherPeer(TransferSession session) {
        if (engine.getSharedItems().isEmpty()) {
            List<TransferItem> items = session.getItems();
            for (int i = 0; i < items.size(); i++) {
                engine.addSharedItem(items.get(i).copyForSending());
            }
        }
        showScreen(WHO);
    }

    @Override
    public void receiveMore() {
        showReceive(pickup);
    }

    @Override
    public void endReceiving() {
        if (!hasActiveIncoming() && engine.getConsentCount() == 0) {
            engine.stop();
        }
        showScreen(HOME);
    }

    @Override
    public void open(TransferItem item) {
        int result = OpenFile.open(this, item);
        if (result == OpenFile.NOT_READY) {
            Toast.makeText(this, getString(R.string.open_not_ready,
                    ApiCompat.getStoragePort().getStorageDirectoryDescription(this)), Toast.LENGTH_LONG).show();
        } else if (result == OpenFile.NO_APP) {
            toast(R.string.open_no_app);
        }
    }

    @Override
    public void copyText(String text) {
        boolean ok = ApiCompat.getClipboardPort().setText(this, text);
        toast(ok ? R.string.text_copied : R.string.about_report_copy_failed);
    }

    @Override
    public void openLink(String url) {
        if (OpenFile.openUrl(this, url) != OpenFile.OPENED) {
            toast(R.string.open_no_app);
        }
    }

    // Choosing files

    private void launchPhotoPicker() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        if (Build.VERSION.SDK_INT >= 19) {
            intent.setType("*/*");
            intent.putExtra("android.intent.extra.MIME_TYPES", new String[]{"image/*", "video/*"});
        } else {
            intent.setType("image/*");
        }
        if (Build.VERSION.SDK_INT >= 18) {
            intent.putExtra("android.intent.extra.ALLOW_MULTIPLE", true);
        }
        try {
            startActivityForResult(Intent.createChooser(intent, getString(R.string.what_photos)), REQUEST_PHOTO_PICK);
        } catch (Exception e) {
            startActivityForResult(new Intent(this, LegacyFilePickerActivity.class), REQUEST_LEGACY_PICK);
        }
    }

    private void launchFilePicker() {
        if (Build.VERSION.SDK_INT >= 19) {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            intent.putExtra("android.intent.extra.ALLOW_MULTIPLE", true);
            if (Build.VERSION.SDK_INT < 29) {
                // "Downloads" in the chooser lists only what was registered with DownloadManager (up to 7.1),
                // so received files are missing there. They are not registered on purpose: from Android 6 to 9,
                // uninstalling an app also deletes the files it registered. This shows the internal storage
                // and SD card entries without a trip to the chooser's menu.
                intent.putExtra("android.content.extra.SHOW_ADVANCED", true);
            }
            try {
                startActivityForResult(intent, REQUEST_SAF_PICK);
                return;
            } catch (Exception ignored) {
                // No system file chooser on this device
            }
        }
        startActivityForResult(new Intent(this, LegacyFilePickerActivity.class), REQUEST_LEGACY_PICK);
    }

    private void launchReceivedPicker() {
        File folder = ApiCompat.getReceivedFolder(this);
        if (folder == null) {
            // Deleted since the row was drawn
            renderScreen();
            return;
        }
        Intent intent = new Intent(this, LegacyFilePickerActivity.class);
        intent.putExtra(LegacyFilePickerActivity.EXTRA_START_PATH, folder.getAbsolutePath());
        startActivityForResult(intent, REQUEST_LEGACY_PICK);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null) {
            return;
        }
        if (requestCode == REQUEST_QR_SCAN) {
            handleScannedQr(data.getStringExtra(ScanActivity.EXTRA_QR_TEXT));
            return;
        }
        // Read everything first: a choice with nothing usable in it must not clear the earlier one
        List<TransferItem> picked = new ArrayList<TransferItem>();
        boolean leftOut = false;
        if (requestCode == REQUEST_SAF_PICK || requestCode == REQUEST_PHOTO_PICK) {
            if (Build.VERSION.SDK_INT >= 19) {
                List<Uri> uris = Api19Storage.extractUris(data);
                for (int i = 0; i < uris.size(); i++) {
                    leftOut |= !readUri(data, uris.get(i), picked);
                }
            } else if (data.getData() != null) {
                leftOut |= !readUri(data, data.getData(), picked);
            }
        } else if (requestCode == REQUEST_LEGACY_PICK) {
            ArrayList<String> paths = data.getStringArrayListExtra(LegacyFilePickerActivity.EXTRA_SELECTED_PATHS);
            for (int i = 0; paths != null && i < paths.size(); i++) {
                File file = new File(paths.get(i));
                if (file.exists() && file.isFile()) {
                    picked.add(TransferItem.fromFile(file));
                }
            }
        } else {
            return;
        }
        if (leftOut) {
            Toast.makeText(this, R.string.files_left_out, Toast.LENGTH_LONG).show();
        }
        if (!picked.isEmpty()) {
            if (UiLogic.replacesItems(openMode)) {
                engine.clearSharedItems();
            }
            for (int i = 0; i < picked.size(); i++) {
                engine.addSharedItem(picked.get(i));
            }
        }
        if (screen == WHAT && !picked.isEmpty()) {
            showScreen(WHO);
        } else {
            renderScreen();
        }
    }

    /** Returns false if the file was left out because it cannot be opened. */
    private boolean readUri(Intent data, Uri uri, List<TransferItem> into) {
        if (uri == null) return true;
        if (Build.VERSION.SDK_INT >= 19) {
            Api19Storage.tryTakePersistableReadPermission(this, data, uri);
        }
        // The media database can still list a file that is gone
        if (UiLogic.isLocalUri(uri.getScheme(), uri.getAuthority()) && !canOpen(uri)) {
            return false;
        }
        String name = Api19Storage.queryDisplayName(this, uri);
        if (name == null || name.length() == 0) {
            name = uri.getLastPathSegment();
        }
        long size = Api19Storage.queryFileSize(this, uri);
        String mime = getContentResolver().getType(uri);
        into.add(TransferItem.fromUri(uri, name, size, mime));
        return true;
    }

    private boolean canOpen(Uri uri) {
        try {
            Utf8.closeQuietly(ApiCompat.getStoragePort().openInputStream(this, uri));
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Content shared by another app. The server is not started here. */
    private void handleIncomingShareIntent(Intent intent) {
        if (intent == null) return;
        String action = intent.getAction();
        List<Uri> uris = new ArrayList<Uri>();
        String text = null;
        if (Intent.ACTION_SEND.equals(action)) {
            Uri uri = (Uri) intent.getParcelableExtra(Intent.EXTRA_STREAM);
            if (uri != null) {
                uris.add(uri);
            }
            text = intent.getStringExtra(Intent.EXTRA_TEXT);
        } else if (Intent.ACTION_SEND_MULTIPLE.equals(action)) {
            ArrayList<Uri> many = intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM);
            if (many != null) {
                uris.addAll(many);
            }
        } else {
            return;
        }
        int target = UiLogic.shareTarget(text != null && text.length() > 0, uris.size());
        if (target == UiLogic.SHARE_FILES) {
            // Read everything first: a share with nothing usable in it changes nothing
            List<TransferItem> shared = new ArrayList<TransferItem>();
            boolean leftOut = false;
            for (int i = 0; i < uris.size(); i++) {
                leftOut |= !readUri(intent, uris.get(i), shared);
            }
            if (leftOut) {
                Toast.makeText(this, R.string.files_left_out, Toast.LENGTH_LONG).show();
            }
            if (shared.isEmpty()) {
                return;
            }
            // Stop offering before the new items come in
            pickup = false;
            engine.setOffering(false);
            engine.clearSharedItems(); // only what was just shared, nothing left over from before
            for (int i = 0; i < shared.size(); i++) {
                engine.addSharedItem(shared.get(i));
            }
            openMode = UiLogic.OPEN_NEW;
            showScreen(WHO);
        } else if (target == UiLogic.SHARE_TEXT) {
            openMode = UiLogic.OPEN_NEW; // the earlier items go when this text is added
            showScreen(TEXT);
            ((EditText) findViewById(R.id.et_text)).setText(text);
        }
    }

    // Consent sheet

    /** Makes the sheet show what the engine's queue currently asks (UI thread). */
    private void syncConsentOverlay() {
        final ConsentQueue.Entry<ConsentRequest> current = engine.getCurrentConsent();
        View overlay = findViewById(R.id.overlay_consent);
        if (current == null) {
            shownConsent = null;
            consentArmed = false;
            overlay.setVisibility(View.GONE);
            updateBackCallbackRegistration();
            return;
        }
        if (current != shownConsent) {
            shownConsent = current;
            hideKeyboard();
            fillConsentOverlay(current.getPayload());
            updateConsentTime();
            setConsentArmed(false);
            overlay.setVisibility(View.VISIBLE);
            updateBackCallbackRegistration();
            uiHandler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    // Ignore if the question changed meanwhile: the newer one has its own timer.
                    if (shownConsent == current) {
                        setConsentArmed(true);
                    }
                }
            }, CONSENT_ARM_DELAY_MS);
        }
        int more = engine.getConsentCount() - 1;
        if (more > 0) {
            ((TextView) findViewById(R.id.tv_consent_waiting)).setText(getString(R.string.consent_more_waiting, more));
        }
        show(R.id.tv_consent_waiting, more > 0);
    }

    private void setConsentArmed(boolean armed) {
        consentArmed = armed;
        ((Button) findViewById(R.id.btn_accept)).setEnabled(armed);
        ((Button) findViewById(R.id.btn_reject)).setEnabled(armed);
    }

    private void updateConsentTime() {
        ConsentRequest request = shownConsent.getPayload();
        String text = getString(R.string.consent_address_time, request.getRemoteAddress(),
                engine.getConsentSecondsLeft(shownConsent));
        int how = UiLogic.linkText(request.getSession().getLink());
        if (how != 0) {
            text += getString(R.string.dot_separator) + getString(how);
        }
        ((TextView) findViewById(R.id.tv_consent_from)).setText(text);
    }

    private void fillConsentOverlay(ConsentRequest request) {
        String alias = request.getRemoteAlias();
        ((TextView) findViewById(R.id.tv_consent_title)).setText(getString(R.string.consent_from,
                alias != null && alias.length() > 0 ? alias : request.getRemoteAddress()));
        ((ScrollView) findViewById(R.id.consent_scroll)).scrollTo(0, 0);
        LinearLayout files = (LinearLayout) findViewById(R.id.ll_consent_files);
        files.removeAllViews();
        TextView preview = (TextView) findViewById(R.id.tv_consent_text);
        TextView summary = (TextView) findViewById(R.id.tv_consent_summary);
        boolean text = request.isText();
        preview.setVisibility(text ? View.VISIBLE : View.GONE);
        files.setVisibility(text ? View.GONE : View.VISIBLE);
        if (text) {
            preview.setText(request.getTextPreview());
            summary.setText(getResources().getQuantityString(R.plurals.consent_text_summary_format,
                    request.getTextLength(), request.getTextLength())
                    + "\n" + getString(R.string.consent_text_destination));
            return;
        }
        TransferSession session = request.getSession();
        List<TransferItem> items = session.getItems();
        for (int i = 0; i < items.size() && i < MAX_CONSENT_FILES; i++) {
            TransferItem item = items.get(i);
            View row = Rows.add(files, isDark());
            Rows.bind(row, Rows.iconFor(item), item.getName(),
                    item.getSize() >= 0 ? ApiCompat.formatFileSize(item.getSize()) : null);
            Rows.oneLine(row);
            Rows.passive(row);
        }
        String more = "";
        int rest = items.size() - MAX_CONSENT_FILES;
        if (rest > 0) {
            more = getResources().getQuantityString(R.plurals.consent_more_files, rest, rest) + "\n";
        }
        summary.setText(more + getString(R.string.consent_summary,
                getResources().getQuantityString(R.plurals.items_count, items.size(), items.size()),
                ApiCompat.formatFileSize(session.getTotalBytes()),
                ApiCompat.getStoragePort().getStorageDirectoryDescription(this)));
    }

    /** Answers the question on screen; ignored while the buttons are still off. */
    private void answerShownConsent(boolean approve) {
        if (!consentArmed || shownConsent == null) {
            return;
        }
        ConsentQueue.Entry<ConsentRequest> entry = shownConsent;
        boolean answered = engine.answerConsent(entry, approve);
        syncConsentOverlay();
        if (answered && approve) {
            boolean watchingSend = screen == TRANSFER && shownSession != null
                    && !shownSession.isIncoming() && !shownSession.isFinished();
            if (!watchingSend) {
                showSession(entry.getPayload().getSession());
            }
        }
    }

    private void hideKeyboard() {
        // Not the focused view: the one the keyboard belongs to may just have been hidden
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.hideSoftInputFromWindow(getWindow().getDecorView().getWindowToken(), 0);
        }
    }

    // Back

    @Override
    @SuppressWarnings("deprecation")
    @android.annotation.SuppressLint("GestureBackNavigation")
    public void onBackPressed() {
        if (!handleBack()) {
            super.onBackPressed();
        }
    }

    private boolean isConsentVisible() {
        return findViewById(R.id.overlay_consent).getVisibility() == View.VISIBLE;
    }

    private boolean handleBack() {
        if (isConsentVisible()) {
            // Back is a refusal, but is only swallowed right after a question appears.
            answerShownConsent(false);
            return true;
        }
        if (screen == HOME) {
            return false;
        }
        if (screen == TEXT) {
            showScreen(WHAT);
        } else if (screen == WHO) {
            openWhat(UiLogic.OPEN_NEW);
        } else if (screen == WHAT && UiLogic.whatReturnsToWho(openMode)) {
            showScreen(WHO);
        } else if (screen == TRANSFER && shownSession != null && !shownSession.isIncoming()
                && shownSession.getState() == TransferSession.STATE_COMPLETED) {
            finishSend();
        } else {
            showScreen(HOME);
        }
        return true;
    }

    private boolean shouldInterceptBack() {
        return isConsentVisible() || screen != HOME;
    }

    private void updateBackCallbackRegistration() {
        if (Build.VERSION.SDK_INT < 33) {
            return;
        }
        if (shouldInterceptBack()) {
            if (backCallbackToken == null) {
                backCallbackToken = Api33Back.register(this, new Runnable() {
                    @Override
                    public void run() {
                        if (!isFinishing() && !handleBack()) {
                            updateBackCallbackRegistration();
                            finish();
                        }
                    }
                });
            }
        } else if (backCallbackToken != null) {
            Api33Back.unregister(this, backCallbackToken);
            backCallbackToken = null;
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        // The question is not declined here: it can still be answered after a rebuild or from the notification.
        engine.clearConsentListener(consentListener);
        engine.clearServerStateListener(serverListener);
        engine.clearPeerDiscoveryListener(peerListener);
        engine.clearSharedFilesListener(filesListener);
        engine.clearTransferProgressListener(progressListener);
        uiHandler.removeCallbacksAndMessages(null);
        if (isFinishing() && screen == WHO && !engine.isRunning()) {
            engine.stopDiscovery();
        }
        if (Build.VERSION.SDK_INT >= 33 && backCallbackToken != null) {
            Api33Back.unregister(this, backCallbackToken);
        }
        backCallbackToken = null;
        recycleQr();
    }
}
