package com.malayalam.livecaption;

import android.Manifest;
import android.app.Service;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import java.io.ByteArrayOutputStream;
import java.util.concurrent.atomic.AtomicBoolean;

public class CaptionOverlayService extends Service {

    private static final int SAMPLE_RATE = 16000;
    private static final int CHANNELS = 1;
    private static final int BITS_PER_SAMPLE = 16;
    private static final int CHUNK_DURATION_MS = 3000;

    private WindowManager windowManager;
    private View overlayView;
    private TextView subtitleText;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final LiveTranslator translator = new LiveTranslator();
    private final AtomicBoolean isCapturing = new AtomicBoolean(false);
    private Thread captureThread;
    private AudioRecord audioRecord;

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);

        subtitleText = new TextView(this);
        subtitleText.setText("മലയാളം ലൈവ് സബ്‌ടൈറ്റിൽ സജ്ജം...");
        subtitleText.setTextColor(Color.WHITE);
        subtitleText.setTextSize(18f);
        subtitleText.setBackgroundColor(Color.parseColor("#CC000000"));
        subtitleText.setPadding(32, 20, 32, 20);
        subtitleText.setGravity(Gravity.CENTER);
        overlayView = subtitleText;

        int layoutType = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                layoutType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
        );
        params.gravity = Gravity.BOTTOM;
        params.y = 140;

        overlayView.setOnTouchListener(new View.OnTouchListener() {
            private int initialY;
            private float initialTouchY;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        initialY = params.y;
                        initialTouchY = event.getRawY();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        params.y = initialY - (int) (event.getRawY() - initialTouchY);
                        windowManager.updateViewLayout(overlayView, params);
                        return true;
                }
                return false;
            }
        });

        windowManager.addView(overlayView, params);
        startAudioCaptureLoop();
    }

    private void startAudioCaptureLoop() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            updateSubtitle("ഓഡിയോ പെർമിഷൻ (RECORD_AUDIO) ആവശ്യമാണ്");
            return;
        }

        int channelConfig = AudioFormat.CHANNEL_IN_MONO;
        int audioFormat = AudioFormat.ENCODING_PCM_16BIT;
        int minBufferSize = AudioRecord.getMinBufferSize(SAMPLE_RATE, channelConfig, audioFormat);
        if (minBufferSize <= 0) {
            updateSubtitle("ഓഡിയോ ബഫർ സജ്ജമാക്കാൻ കഴിഞ്ഞില്ല");
            return;
        }

        try {
            audioRecord = new AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    SAMPLE_RATE,
                    channelConfig,
                    audioFormat,
                    minBufferSize * 2
            );
            audioRecord.startRecording();
            isCapturing.set(true);
            updateSubtitle("ഓഡിയോ ശ്രവിക്കുന്നു...");

            captureThread = new Thread(() -> {
                byte[] buffer = new byte[minBufferSize];
                int targetBytesPerChunk = (SAMPLE_RATE * CHANNELS * (BITS_PER_SAMPLE / 8) * CHUNK_DURATION_MS) / 1000;

                while (isCapturing.get() && audioRecord != null) {
                    ByteArrayOutputStream chunkStream = new ByteArrayOutputStream();
                    int totalRead = 0;

                    while (isCapturing.get() && totalRead < targetBytesPerChunk) {
                        int read = audioRecord.read(buffer, 0, Math.min(buffer.length, targetBytesPerChunk - totalRead));
                        if (read > 0) {
                            chunkStream.write(buffer, 0, read);
                            totalRead += read;
                        }
                    }

                    byte[] pcmChunk = chunkStream.toByteArray();
                    if (pcmChunk.length > 0 && isCapturing.get()) {
                        try {
                            byte[] wavBytes = WavHelper.pcmToWav(pcmChunk, SAMPLE_RATE, CHANNELS, BITS_PER_SAMPLE);
                            translator.translateAudioChunk(wavBytes, new LiveTranslator.CallbackListener() {
                                @Override
                                public void onMalayalamCaption(String malayalamText) {
                                    updateSubtitle(malayalamText);
                                }

                                @Override
                                public void onError(String errorMessage) {
                                    updateSubtitle("പിശക്: " + errorMessage);
                                }
                            });
                        } catch (Exception e) {
                            updateSubtitle("WAV മാറ്റുന്നതിൽ പിശക്: " + e.getMessage());
                        }
                    }
                }
            });
            captureThread.start();
        } catch (Exception e) {
            updateSubtitle("ഓഡിയോ റെക്കോർഡിംഗ് തുടങ്ങാനായില്ല: " + e.getMessage());
        }
    }

    public void updateSubtitle(String malayalamLine) {
        mainHandler.post(() -> {
            if (subtitleText != null && malayalamLine != null && !malayalamLine.isEmpty()) {
                subtitleText.setText(malayalamLine);
            }
        });
    }

    @Override
    public void onDestroy() {
        isCapturing.set(false);
        if (captureThread != null) {
            captureThread.interrupt();
        }
        if (audioRecord != null) {
            try {
                audioRecord.stop();
                audioRecord.release();
            } catch (Exception ignored) {
            }
            audioRecord = null;
        }
        super.onDestroy();
        if (overlayView != null && windowManager != null) {
            windowManager.removeView(overlayView);
        }
    }
}
