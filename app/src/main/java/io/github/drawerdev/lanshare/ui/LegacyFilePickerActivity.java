// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.ui;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;
import io.github.drawerdev.lanshare.R;
import io.github.drawerdev.lanshare.transfer.TransferItem;
import io.github.drawerdev.lanshare.compat.Api33Back;
import io.github.drawerdev.lanshare.compat.Api35Insets;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Lightweight standard View file picker for API 9–18 where Storage Access Framework (SAF)
 * is not available, and up to Android 9 to pick received files. Supports directory navigation
 * and multi-file selection.
 */
public class LegacyFilePickerActivity extends Activity {

    public static final String EXTRA_SELECTED_PATHS = "io.github.drawerdev.lanshare.SELECTED_PATHS";
    public static final String EXTRA_START_PATH = "io.github.drawerdev.lanshare.START_PATH";

    private File currentDirectory;
    private File startDirectory;
    private final List<FileItem> fileItems = new ArrayList<FileItem>();
    private final Set<String> selectedPaths = new HashSet<String>();

    private TextView tvPath;
    private ListView lvFiles;
    private TextView tvEmpty;
    private View btnUp;
    private Button btnSelectAll;
    private Button btnConfirm;
    private FileAdapter adapter;
    private Object backCallbackToken;

    private static class FileItem {
        final File file;
        final boolean isDirectory;
        final String displayName;
        final long size;

        FileItem(File file) {
            this.file = file;
            this.isDirectory = file.isDirectory();
            this.displayName = file.getName();
            this.size = isDirectory ? 0 : file.length();
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_legacy_file_picker);
        if (Build.VERSION.SDK_INT >= 35) {
            Api35Insets.apply(findViewById(R.id.layout_picker_root));
        }

        SharedPreferences prefs = getSharedPreferences(MainActivity.PREFS_NAME, MODE_PRIVATE);
        int themePref = prefs.getInt(MainActivity.KEY_THEME, ThemeHelper.THEME_SYSTEM);
        boolean dark = ThemeHelper.isDark(this, themePref);
        ThemeHelper.applyTheme(findViewById(android.R.id.content), dark);

        tvPath = (TextView) findViewById(R.id.tv_picker_path);
        lvFiles = (ListView) findViewById(R.id.lv_file_picker);
        tvEmpty = (TextView) findViewById(R.id.tv_picker_empty);
        btnUp = findViewById(R.id.btn_picker_up);
        btnSelectAll = (Button) findViewById(R.id.btn_picker_select_all);
        btnConfirm = (Button) findViewById(R.id.btn_picker_confirm);

        adapter = new FileAdapter(this, fileItems, selectedPaths, dark);
        lvFiles.setAdapter(adapter);

        lvFiles.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (position < 0 || position >= fileItems.size()) {
                    return;
                }
                FileItem item = fileItems.get(position);
                if (item.isDirectory) {
                    navigateTo(item.file);
                } else {
                    String path = item.file.getAbsolutePath();
                    if (selectedPaths.contains(path)) {
                        selectedPaths.remove(path);
                    } else {
                        selectedPaths.add(path);
                    }
                    adapter.notifyDataSetChanged();
                    updateConfirmButton();
                }
            }
        });

        btnUp.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                navigateUp();
            }
        });

        btnSelectAll.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleSelectAll();
            }
        });

        btnConfirm.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmSelection();
            }
        });

        File initialDir = Environment.getExternalStorageDirectory();
        if (initialDir == null || !initialDir.exists()) {
            initialDir = new File("/");
        }
        String startPath = getIntent().getStringExtra(EXTRA_START_PATH);
        if (startPath != null) {
            File requested = new File(startPath);
            if (requested.isDirectory() && requested.canRead()) {
                initialDir = requested;
            }
        }
        startDirectory = initialDir;
        navigateTo(initialDir);
    }

    // TextView's ellipsize="start" draws a gap and cuts the end on Android 2.x,
    // so the path is shortened here to the label's width, keeping its end.
    private void showPath(final String path) {
        tvPath.setText(path);
        tvPath.post(new Runnable() {
            @Override
            public void run() {
                int avail = tvPath.getWidth() - tvPath.getPaddingLeft() - tvPath.getPaddingRight();
                if (avail > 0) {
                    tvPath.setText(TextUtils.ellipsize(path, tvPath.getPaint(), avail, TextUtils.TruncateAt.START));
                }
            }
        });
    }

    private void navigateTo(File dir) {
        if (dir == null || !dir.exists() || !dir.canRead()) {
            Toast.makeText(this, R.string.storage_not_mounted, Toast.LENGTH_SHORT).show();
            return;
        }
        currentDirectory = dir;
        showPath(dir.getAbsolutePath());

        fileItems.clear();
        File[] files = dir.listFiles();
        if (files != null) {
            for (int i = 0; i < files.length; i++) {
                File f = files[i];
                if (f.isHidden()) {
                    continue;
                }
                fileItems.add(new FileItem(f));
            }
            Collections.sort(fileItems, new Comparator<FileItem>() {
                @Override
                public int compare(FileItem o1, FileItem o2) {
                    if (o1.isDirectory && !o2.isDirectory) {
                        return -1;
                    }
                    if (!o1.isDirectory && o2.isDirectory) {
                        return 1;
                    }
                    return o1.displayName.compareToIgnoreCase(o2.displayName);
                }
            });
        }

        if (fileItems.isEmpty()) {
            tvEmpty.setVisibility(View.VISIBLE);
            lvFiles.setVisibility(View.GONE);
        } else {
            tvEmpty.setVisibility(View.GONE);
            lvFiles.setVisibility(View.VISIBLE);
        }

        adapter.notifyDataSetChanged();
        updateConfirmButton();
        updateBackCallbackRegistration();
    }

    private void navigateUp() {
        if (currentDirectory != null) {
            File parent = currentDirectory.getParentFile();
            if (parent != null && parent.canRead()) {
                navigateTo(parent);
            }
        }
    }

    private void toggleSelectAll() {
        boolean allSelected = true;
        for (int i = 0; i < fileItems.size(); i++) {
            FileItem item = fileItems.get(i);
            if (!item.isDirectory && !selectedPaths.contains(item.file.getAbsolutePath())) {
                allSelected = false;
                break;
            }
        }

        for (int i = 0; i < fileItems.size(); i++) {
            FileItem item = fileItems.get(i);
            if (!item.isDirectory) {
                if (allSelected) {
                    selectedPaths.remove(item.file.getAbsolutePath());
                } else {
                    selectedPaths.add(item.file.getAbsolutePath());
                }
            }
        }
        adapter.notifyDataSetChanged();
        updateConfirmButton();
    }

    private void updateConfirmButton() {
        int count = selectedPaths.size();
        String format = getString(R.string.btn_confirm_selection);
        btnConfirm.setText(String.format(format, count));
        btnConfirm.setEnabled(count > 0);
    }

    private void confirmSelection() {
        Intent resultIntent = new Intent();
        ArrayList<String> list = new ArrayList<String>(selectedPaths);
        resultIntent.putStringArrayListExtra(EXTRA_SELECTED_PATHS, list);
        setResult(RESULT_OK, resultIntent);
        finish();
    }

    @Override
    @SuppressWarnings("deprecation")
    @android.annotation.SuppressLint("GestureBackNavigation")
    public void onBackPressed() {
        if (!handleBack()) {
            super.onBackPressed();
        }
    }

    private File getBackParent() {
        if (currentDirectory != null) {
            File parent = currentDirectory.getParentFile();
            File storage = Environment.getExternalStorageDirectory();
            if (parent != null && parent.canRead() && !currentDirectory.equals(startDirectory)
                    && !currentDirectory.equals(storage) && !currentDirectory.equals(new File("/"))) {
                return parent;
            }
        }
        return null;
    }

    private boolean handleBack() {
        File parent = getBackParent();
        if (parent != null) {
            navigateTo(parent);
            return true;
        }
        return false;
    }

    private boolean shouldInterceptBack() {
        return getBackParent() != null;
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
        if (Build.VERSION.SDK_INT >= 33 && backCallbackToken != null) {
            Api33Back.unregister(this, backCallbackToken);
        }
        backCallbackToken = null;
    }

    private static class FileAdapter extends BaseAdapter {
        private final Context context;
        private final List<FileItem> items;
        private final Set<String> selectedPaths;
        private final LayoutInflater inflater;
        private final boolean dark;

        FileAdapter(Context context, List<FileItem> items, Set<String> selectedPaths, boolean dark) {
            this.context = context;
            this.items = items;
            this.selectedPaths = selectedPaths;
            this.inflater = LayoutInflater.from(context);
            this.dark = dark;
        }

        @Override
        public int getCount() {
            return items.size();
        }

        @Override
        public Object getItem(int position) {
            return items.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            ViewHolder holder;
            if (convertView == null) {
                convertView = inflater.inflate(R.layout.item_file_picker, parent, false);
                ThemeHelper.applyTheme(convertView, dark);
                holder = new ViewHolder();
                holder.icon = (IconView) convertView.findViewById(R.id.iv_item_icon);
                holder.tvName = (TextView) convertView.findViewById(R.id.tv_item_name);
                holder.tvDetails = (TextView) convertView.findViewById(R.id.tv_item_details);
                holder.cbSelected = (CheckBox) convertView.findViewById(R.id.cb_item_selected);
                convertView.setTag(holder);
            } else {
                holder = (ViewHolder) convertView.getTag();
            }

            final FileItem item = items.get(position);
            holder.tvName.setText(item.displayName);

            if (item.isDirectory) {
                holder.icon.setIcon(IconView.FOLDER);
                holder.tvDetails.setVisibility(View.GONE);
                holder.cbSelected.setVisibility(View.GONE);
            } else {
                String mime = TransferItem.guessMimeType(item.displayName);
                holder.icon.setIcon(mime.startsWith("image/") || mime.startsWith("video/")
                        ? IconView.IMAGE : IconView.FILE);
                holder.tvDetails.setVisibility(View.VISIBLE);
                holder.tvDetails.setText(formatFileSize(item.size));
                holder.cbSelected.setVisibility(View.VISIBLE);
                holder.cbSelected.setChecked(selectedPaths.contains(item.file.getAbsolutePath()));
            }

            return convertView;
        }

        private static class ViewHolder {
            IconView icon;
            TextView tvName;
            TextView tvDetails;
            CheckBox cbSelected;
        }

        private static String formatFileSize(long bytes) {
            if (bytes <= 0) {
                return "0 B";
            }
            if (bytes < 1024) {
                return bytes + " B";
            }
            if (bytes < 1024 * 1024) {
                return String.format("%.1f KB", (double) bytes / 1024.0);
            }
            if (bytes < 1024 * 1024 * 1024) {
                return String.format("%.1f MB", (double) bytes / (1024.0 * 1024.0));
            }
            return String.format("%.2f GB", (double) bytes / (1024.0 * 1024.0 * 1024.0));
        }
    }
}
