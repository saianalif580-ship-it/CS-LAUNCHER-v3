package net.kdt.pojavlaunch.services;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.MediaRecorder;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Environment;
import android.os.IBinder;
import android.os.ParcelFileDescriptor;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.WindowManager;
import android.net.Uri;
import android.provider.MediaStore;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

import net.kdt.pojavlaunch.R;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class ScreenRecorderService extends Service {
    public static final String ACTION_START = "net.kdt.pojavlaunch.action.RECORD_START";
    public static final String ACTION_STOP = "net.kdt.pojavlaunch.action.RECORD_STOP";
    public static final String ACTION_RECORDING_STOPPED =
            "net.kdt.pojavlaunch.action.RECORDING_STOPPED";
    public static final String ACTION_RECORDING_FAILED =
            "net.kdt.pojavlaunch.action.RECORDING_FAILED";
    public static final String EXTRA_RESULT_CODE = "result_code";
    public static final String EXTRA_RESULT_DATA = "result_data";
    public static final String EXTRA_ERROR = "error";

    private static final String CHANNEL_ID = "game_screen_recording";
    private static final int NOTIFICATION_ID = 7104;
    private static volatile boolean sRecording;

    private MediaProjection mProjection;
    private MediaRecorder mRecorder;
    private VirtualDisplay mVirtualDisplay;
    private File mOutputFile;
    private Uri mOutputUri;
    private ParcelFileDescriptor mOutputDescriptor;
    private boolean mStopping;

    public static boolean isRecording() {
        return sRecording;
    }

    private void finishOutput(boolean finalized) {
        if (mOutputDescriptor != null) {
            try {
                mOutputDescriptor.close();
            } catch (Exception e) {
                Log.w("ScreenRecorderService", "Could not close recording file", e);
            }
            mOutputDescriptor = null;
        }
        if (mOutputUri != null) {
            try {
                if (finalized) {
                    ContentValues values = new ContentValues();
                    values.put(MediaStore.Video.Media.IS_PENDING, 0);
                    getContentResolver().update(mOutputUri, values, null, null);
                } else {
                    getContentResolver().delete(mOutputUri, null, null);
                }
            } catch (RuntimeException e) {
                Log.w("ScreenRecorderService", "Could not finalize the recording in MediaStore", e);
            }
            mOutputUri = null;
        }
        if (!finalized && mOutputFile != null) mOutputFile.delete();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) {
            stopSelf(startId);
            return START_NOT_STICKY;
        }
        if (ACTION_STOP.equals(intent.getAction())) {
            stopRecording(false);
            return START_NOT_STICKY;
        }
        if (!ACTION_START.equals(intent.getAction())) {
            stopSelf(startId);
            return START_NOT_STICKY;
        }

        try {
            startForegroundForRecording();
            int resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0);
            Intent resultData = getResultData(intent);
            if (resultData == null) {
                failRecording(getString(R.string.cs_screen_record_start_failed));
                return START_NOT_STICKY;
            }
            startRecording(resultCode, resultData);
        } catch (Exception e) {
            Log.e("ScreenRecorderService", "Could not start screen recording", e);
            failRecording(getString(R.string.cs_screen_record_start_failed));
        }
        return START_NOT_STICKY;
    }

    private Intent getResultData(Intent intent) {
        if (Build.VERSION.SDK_INT >= 33) {
            return intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent.class);
        }
        //noinspection deprecation
        return intent.getParcelableExtra(EXTRA_RESULT_DATA);
    }

    private void startForegroundForRecording() {
        createNotificationChannel();
        Notification notification = makeNotification();
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                            | ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
    }

    private void startRecording(int resultCode, Intent resultData) throws Exception {
        MediaProjectionManager manager = (MediaProjectionManager)
                getSystemService(Context.MEDIA_PROJECTION_SERVICE);
        mProjection = manager.getMediaProjection(resultCode, resultData);
        if (mProjection == null) throw new IllegalStateException("Screen capture permission was not granted");

        DisplayMetrics metrics = new DisplayMetrics();
        WindowManager windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        windowManager.getDefaultDisplay().getRealMetrics(metrics);
        int[] size = boundedEvenSize(metrics.widthPixels, metrics.heightPixels);

        String timestamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        String fileName = "CSLauncher_" + timestamp + ".mp4";
        if (Build.VERSION.SDK_INT >= 29) {
            ContentValues values = new ContentValues();
            values.put(MediaStore.Video.Media.DISPLAY_NAME, fileName);
            values.put(MediaStore.Video.Media.MIME_TYPE, "video/mp4");
            values.put(MediaStore.Video.Media.RELATIVE_PATH,
                    Environment.DIRECTORY_MOVIES + "/CS Launcher");
            values.put(MediaStore.Video.Media.IS_PENDING, 1);
            mOutputUri = getContentResolver().insert(
                    MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values);
            if (mOutputUri == null) throw new IllegalStateException("Recording file could not be created");
            mOutputDescriptor = getContentResolver().openFileDescriptor(mOutputUri, "w");
            if (mOutputDescriptor == null) throw new IllegalStateException("Recording file could not be opened");
        } else {
            File directory = getExternalFilesDir(Environment.DIRECTORY_MOVIES);
            if (directory == null || (!directory.exists() && !directory.mkdirs())) {
                throw new IllegalStateException("Recording directory is unavailable");
            }
            mOutputFile = new File(directory, fileName);
        }

        mRecorder = new MediaRecorder();
        mRecorder.setAudioSource(MediaRecorder.AudioSource.MIC);
        mRecorder.setVideoSource(MediaRecorder.VideoSource.SURFACE);
        mRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
        if (mOutputDescriptor != null) {
            mRecorder.setOutputFile(mOutputDescriptor.getFileDescriptor());
        } else {
            mRecorder.setOutputFile(mOutputFile.getAbsolutePath());
        }
        mRecorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264);
        mRecorder.setVideoSize(size[0], size[1]);
        mRecorder.setVideoFrameRate(30);
        mRecorder.setVideoEncodingBitRate(Math.min(20_000_000, Math.max(3_000_000,
                size[0] * size[1] * 5)));
        mRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
        mRecorder.setAudioSamplingRate(44_100);
        mRecorder.setAudioEncodingBitRate(128_000);
        mRecorder.prepare();

        mProjection.registerCallback(mProjectionCallback, null);
        mVirtualDisplay = mProjection.createVirtualDisplay("CSLauncherScreenRecording",
                size[0], size[1], metrics.densityDpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                mRecorder.getSurface(), null, null);
        if (mVirtualDisplay == null) throw new IllegalStateException("Could not create screen capture display");
        mRecorder.start();
        sRecording = true;
    }

    private int[] boundedEvenSize(int width, int height) {
        double scale = Math.min(1d, 1920d / Math.max(width, height));
        int outputWidth = Math.max(2, ((int) (width * scale)) & ~1);
        int outputHeight = Math.max(2, ((int) (height * scale)) & ~1);
        return new int[]{outputWidth, outputHeight};
    }

    private void stopRecording(boolean projectionAlreadyStopped) {
        if (mStopping) return;
        mStopping = true;
        boolean hadRecording = sRecording;
        sRecording = false;

        if (mVirtualDisplay != null) {
            mVirtualDisplay.release();
            mVirtualDisplay = null;
        }
        if (mRecorder != null) {
            boolean finalized = false;
            if (hadRecording) {
                try {
                    mRecorder.stop();
                    finalized = true;
                } catch (RuntimeException e) {
                    Log.w("ScreenRecorderService", "Recording did not produce a valid video", e);
                }
            }
            mRecorder.reset();
            mRecorder.release();
            mRecorder = null;
            finishOutput(finalized);
        }
        if (mProjection != null) {
            mProjection.unregisterCallback(mProjectionCallback);
            if (!projectionAlreadyStopped) mProjection.stop();
            mProjection = null;
        }
        sendBroadcast(new Intent(ACTION_RECORDING_STOPPED).setPackage(getPackageName()));
        stopForegroundCompat();
        stopSelf();
    }

    private final MediaProjection.Callback mProjectionCallback = new MediaProjection.Callback() {
        @Override
        public void onStop() {
            stopRecording(true);
        }
    };

    private void failRecording(String message) {
        releaseResources(false);
        sRecording = false;
        sendBroadcast(new Intent(ACTION_RECORDING_FAILED)
                .setPackage(getPackageName())
                .putExtra(EXTRA_ERROR, message));
        stopForegroundCompat();
        stopSelf();
    }

    private void stopForegroundCompat() {
        if (Build.VERSION.SDK_INT >= 24) {
            stopForeground(STOP_FOREGROUND_REMOVE);
        } else {
            stopForeground(true);
        }
    }

    private void releaseResources(boolean projectionAlreadyStopped) {
        if (mVirtualDisplay != null) {
            mVirtualDisplay.release();
            mVirtualDisplay = null;
        }
        if (mRecorder != null) {
            mRecorder.reset();
            mRecorder.release();
            mRecorder = null;
        }
        finishOutput(false);
        if (mProjection != null) {
            mProjection.unregisterCallback(mProjectionCallback);
            if (!projectionAlreadyStopped) mProjection.stop();
            mProjection = null;
        }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                getString(R.string.cs_screen_record_channel),
                NotificationManager.IMPORTANCE_LOW);
        getSystemService(NotificationManager.class).createNotificationChannel(channel);
    }

    private Notification makeNotification() {
        Intent stopIntent = new Intent(this, ScreenRecorderService.class).setAction(ACTION_STOP);
        PendingIntent stopPendingIntent = PendingIntent.getService(this, 0, stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_media_ff)
                .setContentTitle(getString(R.string.cs_screen_record_notification))
                .setContentText(getString(R.string.cs_screen_record_notification_detail))
                .setOngoing(true)
                .addAction(android.R.drawable.ic_media_pause,
                        getString(R.string.cs_screen_record_stop), stopPendingIntent)
                .build();
    }

    @Override
    public void onDestroy() {
        if (!mStopping && (mRecorder != null || mProjection != null)) {
            stopRecording(false);
        }
        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
