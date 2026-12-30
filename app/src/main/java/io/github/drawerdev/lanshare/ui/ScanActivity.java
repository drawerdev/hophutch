// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.hardware.Camera;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.widget.Button;
import android.widget.Toast;
import io.github.drawerdev.lanshare.R;
import io.github.drawerdev.lanshare.compat.Api14Camera;
import io.github.drawerdev.lanshare.compat.Api23Permission;
import io.github.drawerdev.lanshare.compat.Api33Back;
import io.github.drawerdev.lanshare.compat.Api35Insets;
import io.github.drawerdev.lanshare.compat.ApiCompat;
import io.github.drawerdev.lanshare.qr.QrYuvDecoder;
import java.util.List;

/**
 * Portrait QR scanner activity using Camera1 preview and intermittent one-shot frame decoding
 * (API 9–36 compatible). Returns decoded QR text via {@link #EXTRA_QR_TEXT}.
 */
@SuppressWarnings("deprecation")
public class ScanActivity extends Activity implements SurfaceHolder.Callback, Camera.PreviewCallback {

    public static final String EXTRA_QR_TEXT = "io.github.drawerdev.lanshare.QR_TEXT";
    private static final int REQUEST_CODE_CAMERA = 1001;

    private SurfaceView surfaceView;
    private ViewFinderView viewFinderView;
    private Button btnCancel;

    private Camera camera;
    private SurfaceHolder surfaceHolder;
    private boolean surfaceReady = false;
    private boolean permissionRequested = false;
    private boolean isScanning = false;
    private boolean isProcessingFrame = false;
    private boolean isAutoFocusing = false;
    // Choose AUTO and call autoFocus() every 2s; use continuous AF without calling autoFocus()
    // only on devices lacking AUTO (fixing focus lock on devices such as Xperia Z5 Compact).
    private boolean needsFocusTrigger = false;
    private int previewWidth = 0;
    private int previewHeight = 0;
    private Handler mainHandler;
    private Object backCallbackToken;

    private final Runnable autoFocusRunnable = new Runnable() {
        @Override
        public void run() {
            triggerAutoFocus();
            if (isScanning && needsFocusTrigger) {
                mainHandler.postDelayed(this, 2000);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_scan);
        if (Build.VERSION.SDK_INT >= 35) {
            Api35Insets.apply(findViewById(R.id.layout_scan_root));
        }

        mainHandler = new Handler(Looper.getMainLooper());
        surfaceView = (SurfaceView) findViewById(R.id.sv_camera_preview);
        viewFinderView = (ViewFinderView) findViewById(R.id.v_finder);
        btnCancel = (Button) findViewById(R.id.btn_scan_cancel);

        ThemeHelper.setViewBackground(btnCancel, ThemeHelper.createButtonSecondaryDrawable(this, true));
        btnCancel.setTextColor(ThemeHelper.COLOR_TEXT_PRIMARY_DARK);

        surfaceHolder = surfaceView.getHolder();
        surfaceHolder.addCallback(this);
        surfaceHolder.setType(SurfaceHolder.SURFACE_TYPE_PUSH_BUFFERS);

        btnCancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setResult(RESULT_CANCELED);
                finish();
            }
        });

        View.OnClickListener focusClickListener = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                triggerAutoFocus();
            }
        };
        surfaceView.setOnClickListener(focusClickListener);
        viewFinderView.setOnClickListener(focusClickListener);

        if (Build.VERSION.SDK_INT >= 33) {
            backCallbackToken = Api33Back.register(this, new Runnable() {
                @Override
                public void run() {
                    if (!isFinishing()) {
                        setResult(RESULT_CANCELED);
                        finish();
                    }
                }
            });
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isFinishing()) {
            return;
        }
        if (ApiCompat.hasCameraPermission(this)) {
            if (surfaceReady) {
                startCamera();
            }
        } else if (!permissionRequested) {
            permissionRequested = true;
            if (Build.VERSION.SDK_INT >= 23) {
                Api23Permission.requestCameraPermission(this, REQUEST_CODE_CAMERA);
            }
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        stopCamera();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (Build.VERSION.SDK_INT >= 33 && backCallbackToken != null) {
            Api33Back.unregister(this, backCallbackToken);
        }
        backCallbackToken = null;
        stopCamera();
    }

    @Override
    @SuppressWarnings("deprecation")
    @android.annotation.SuppressLint("GestureBackNavigation")
    public void onBackPressed() {
        setResult(RESULT_CANCELED);
        finish();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        if (requestCode == REQUEST_CODE_CAMERA) {
            if (grantResults != null && grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                if (surfaceReady) {
                    startCamera();
                }
            } else {
                Toast.makeText(this, R.string.toast_camera_permission_required, Toast.LENGTH_LONG).show();
                setResult(RESULT_CANCELED);
                finish();
            }
        }
    }

    private void setCameraDisplayOrientation() {
        if (camera == null || Camera.getNumberOfCameras() <= 0) {
            return;
        }
        try {
            Camera.CameraInfo info = new Camera.CameraInfo();
            Camera.getCameraInfo(0, info);
            int rotation = getWindowManager().getDefaultDisplay().getRotation();
            int degrees = 0;
            switch (rotation) {
                case Surface.ROTATION_0: degrees = 0; break;
                case Surface.ROTATION_90: degrees = 90; break;
                case Surface.ROTATION_180: degrees = 180; break;
                case Surface.ROTATION_270: degrees = 270; break;
            }
            int result;
            if (info.facing == Camera.CameraInfo.CAMERA_FACING_FRONT) {
                result = (info.orientation + degrees) % 360;
                result = (360 - result) % 360;
            } else {
                result = (info.orientation - degrees + 360) % 360;
            }
            camera.setDisplayOrientation(result);
        } catch (Exception ignored) {
        }
    }

    private Camera.Size getOptimalPreviewSize(List<Camera.Size> sizes, int targetWidth, int targetHeight) {
        if (sizes == null || sizes.isEmpty()) {
            return null;
        }
        int targetW = Math.max(targetWidth, targetHeight);
        int targetH = Math.min(targetWidth, targetHeight);
        double targetRatio = (double) targetW / targetH;

        Camera.Size optimalSize = null;
        double minDiff = Double.MAX_VALUE;

        for (int i = 0; i < sizes.size(); i++) {
            Camera.Size size = sizes.get(i);
            if (size.width > 1280 || size.height > 960) {
                continue;
            }
            double ratio = (double) size.width / size.height;
            if (Math.abs(ratio - targetRatio) > 0.25) {
                continue;
            }
            if (Math.abs(size.height - targetH) < minDiff) {
                optimalSize = size;
                minDiff = Math.abs(size.height - targetH);
            }
        }

        if (optimalSize == null) {
            minDiff = Double.MAX_VALUE;
            for (int i = 0; i < sizes.size(); i++) {
                Camera.Size size = sizes.get(i);
                if (size.width > 1280) {
                    continue;
                }
                if (Math.abs(size.height - targetH) < minDiff) {
                    optimalSize = size;
                    minDiff = Math.abs(size.height - targetH);
                }
            }
        }
        return optimalSize;
    }

    private void startCamera() {
        if (!ApiCompat.hasCameraPermission(this) || camera != null || !surfaceReady) {
            return;
        }
        try {
            camera = Camera.open();
            if (camera == null) {
                showCameraErrorDialog(getString(R.string.error_camera_open));
                return;
            }

            setCameraDisplayOrientation();

            Camera.Parameters params = camera.getParameters();
            params.setPictureFormat(PixelFormat.JPEG);

            try {
                List<Camera.Size> supportedSizes = params.getSupportedPreviewSizes();
                Camera.Size optimalSize = getOptimalPreviewSize(supportedSizes, 720, 1280);
                if (optimalSize != null) {
                    params.setPreviewSize(optimalSize.width, optimalSize.height);
                }
            } catch (Exception ignored) {
            }

            needsFocusTrigger = false;
            try {
                List<String> focusModes = params.getSupportedFocusModes();
                if (focusModes != null && focusModes.contains(Camera.Parameters.FOCUS_MODE_AUTO)) {
                    params.setFocusMode(Camera.Parameters.FOCUS_MODE_AUTO);
                    needsFocusTrigger = true;
                } else if (focusModes != null && focusModes.contains(Camera.Parameters.FOCUS_MODE_MACRO)) {
                    params.setFocusMode(Camera.Parameters.FOCUS_MODE_MACRO);
                    needsFocusTrigger = true;
                } else if (Build.VERSION.SDK_INT >= 14) {
                    Api14Camera.setContinuousPictureFocus(params, focusModes);
                }
            } catch (Exception ignored) {
            }

            camera.setParameters(params);
            Camera.Size actualSize = camera.getParameters().getPreviewSize();
            if (actualSize != null) {
                previewWidth = actualSize.width;
                previewHeight = actualSize.height;
            }

            if (surfaceHolder != null && surfaceHolder.getSurface() != null) {
                camera.setPreviewDisplay(surfaceHolder);
                camera.startPreview();
                isScanning = true;
                isProcessingFrame = false;
                requestNextFrame();
                mainHandler.removeCallbacks(autoFocusRunnable);
                if (needsFocusTrigger) {
                    mainHandler.postDelayed(autoFocusRunnable, 1000);
                }
            }
        } catch (Exception e) {
            stopCamera();
            String msg = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            showCameraErrorDialog(getString(R.string.error_camera_start_format, msg));
        }
    }

    private void triggerAutoFocus() {
        if (camera != null && isScanning && needsFocusTrigger && !isAutoFocusing) {
            try {
                isAutoFocusing = true;
                camera.autoFocus(new Camera.AutoFocusCallback() {
                    @Override
                    public void onAutoFocus(boolean success, Camera cam) {
                        isAutoFocusing = false;
                    }
                });
            } catch (Exception e) {
                isAutoFocusing = false;
            }
        }
    }

    private void stopCamera() {
        isScanning = false;
        isProcessingFrame = false;
        isAutoFocusing = false;
        if (mainHandler != null) {
            mainHandler.removeCallbacks(autoFocusRunnable);
        }
        if (camera != null) {
            try {
                camera.cancelAutoFocus();
            } catch (Exception ignored) {
            }
            try {
                camera.setOneShotPreviewCallback(null);
                camera.stopPreview();
                camera.release();
            } catch (Exception ignored) {
            }
            camera = null;
        }
    }

    private void requestNextFrame() {
        if (camera != null && isScanning && !isProcessingFrame) {
            try {
                camera.setOneShotPreviewCallback(this);
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        surfaceReady = true;
        if (ApiCompat.hasCameraPermission(this)) {
            startCamera();
        }
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
        if (camera != null) {
            try {
                setCameraDisplayOrientation();
                camera.setPreviewDisplay(holder);
                camera.startPreview();
                isScanning = true;
                requestNextFrame();
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        surfaceReady = false;
        stopCamera();
    }

    @Override
    public void onPreviewFrame(final byte[] data, final Camera cam) {
        if (!isScanning || isProcessingFrame || data == null) {
            return;
        }
        int frameW = previewWidth;
        int frameH = previewHeight;
        if (frameW <= 0 || frameH <= 0) {
            try {
                Camera.Size size = cam.getParameters().getPreviewSize();
                frameW = size.width;
                frameH = size.height;
                previewWidth = frameW;
                previewHeight = frameH;
            } catch (Exception ignored) {
                return;
            }
        }
        if (frameW <= 0 || frameH <= 0) {
            return;
        }

        isProcessingFrame = true;
        final int svWidth = surfaceView != null ? surfaceView.getWidth() : 0;
        final int svHeight = surfaceView != null ? surfaceView.getHeight() : 0;
        Rect rawRect = viewFinderView != null ? viewFinderView.getFramingRect() : null;
        final Rect framingRect = rawRect != null ? new Rect(rawRect) : null;

        new Thread(new DecodeTask(this, data, frameW, frameH, framingRect, svWidth, svHeight),
                "PocketHop-QrDecode").start();
    }

    private static class DecodeTask implements Runnable {
        private final ScanActivity activity;
        private final byte[] data;
        private final int previewWidth;
        private final int previewHeight;
        private final Rect framingRect;
        private final int svWidth;
        private final int svHeight;

        DecodeTask(ScanActivity activity, byte[] data, int previewWidth, int previewHeight,
                   Rect framingRect, int svWidth, int svHeight) {
            this.activity = activity;
            this.data = data;
            this.previewWidth = previewWidth;
            this.previewHeight = previewHeight;
            this.framingRect = framingRect;
            this.svWidth = svWidth;
            this.svHeight = svHeight;
        }

        @Override
        public void run() {
            String decodedText = null;
            try {
                byte[] yPlane = QrYuvDecoder.extractYPlane(data, previewWidth, previewHeight);
                byte[] rotatedY = QrYuvDecoder.rotateYPlane90(yPlane, previewWidth, previewHeight);
                int rotatedWidth = previewHeight;
                int rotatedHeight = previewWidth;

                int cropLeft = 0;
                int cropTop = 0;
                int cropWidth = rotatedWidth;
                int cropHeight = rotatedHeight;

                if (framingRect != null && !framingRect.isEmpty() && svWidth > 0 && svHeight > 0) {
                    int rawLeft = framingRect.left * rotatedWidth / svWidth;
                    int rawTop = framingRect.top * rotatedHeight / svHeight;
                    int rawWidth = (framingRect.right - framingRect.left) * rotatedWidth / svWidth;
                    int rawHeight = (framingRect.bottom - framingRect.top) * rotatedHeight / svHeight;

                    // 15% margin prevents clipping the quiet zone
                    int marginX = (int) (rawWidth * 0.15f);
                    int marginY = (int) (rawHeight * 0.15f);
                    cropLeft = Math.max(0, rawLeft - marginX);
                    cropTop = Math.max(0, rawTop - marginY);
                    cropWidth = Math.min(rotatedWidth - cropLeft, rawWidth + marginX * 2);
                    cropHeight = Math.min(rotatedHeight - cropTop, rawHeight + marginY * 2);
                }

                // 1. Cropped framing area in portrait orientation
                decodedText = QrYuvDecoder.decodeYPlane(rotatedY, rotatedWidth, rotatedHeight,
                        cropLeft, cropTop, cropWidth, cropHeight);

                // 2. Full frame in portrait orientation
                if (decodedText == null || decodedText.length() == 0) {
                    decodedText = QrYuvDecoder.decodeYPlane(rotatedY, rotatedWidth, rotatedHeight,
                            0, 0, rotatedWidth, rotatedHeight);
                }

                // 3. Full frame in unrotated landscape buffer
                if (decodedText == null || decodedText.length() == 0) {
                    decodedText = QrYuvDecoder.decodeYPlane(yPlane, previewWidth, previewHeight,
                            0, 0, previewWidth, previewHeight);
                }
            } catch (Exception ignored) {
            }

            activity.mainHandler.post(new DecodeResultPoster(activity, decodedText));
        }
    }

    private static class DecodeResultPoster implements Runnable {
        private final ScanActivity activity;
        private final String result;

        DecodeResultPoster(ScanActivity activity, String result) {
            this.activity = activity;
            this.result = result;
        }

        @Override
        public void run() {
            if (!activity.isScanning || activity.isFinishing()) {
                return;
            }
            if (result != null && result.length() > 0) {
                activity.onQrDecoded(result);
            } else {
                activity.isProcessingFrame = false;
                activity.requestNextFrame();
            }
        }
    }

    private void onQrDecoded(String qrText) {
        isScanning = false;
        stopCamera();
        Intent data = new Intent();
        data.putExtra(EXTRA_QR_TEXT, qrText);
        setResult(RESULT_OK, data);
        finish();
    }

    private void showCameraErrorDialog(String message) {
        if (isFinishing()) {
            return;
        }
        AlertDialog.Builder builder = Build.VERSION.SDK_INT >= 11
                ? io.github.drawerdev.lanshare.compat.Api11Dialog.builder(this, true) : new AlertDialog.Builder(this);
        builder.setTitle(R.string.dialog_camera_error_title);
        builder.setMessage(message);
        builder.setPositiveButton(R.string.btn_close, new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                setResult(RESULT_CANCELED);
                finish();
            }
        });
        builder.setOnCancelListener(new DialogInterface.OnCancelListener() {
            @Override
            public void onCancel(DialogInterface dialog) {
                setResult(RESULT_CANCELED);
                finish();
            }
        });
        builder.show();
    }
}
