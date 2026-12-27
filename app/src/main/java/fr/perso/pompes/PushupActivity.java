package fr.perso.pompes;

import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.activity.ComponentActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.lifecycle.ProcessCameraProvider;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.mediapipe.framework.image.BitmapImageBuilder;
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark;
import com.google.mediapipe.tasks.core.BaseOptions;
import com.google.mediapipe.tasks.vision.core.RunningMode;
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** La caméra regarde, MediaPipe repère le corps, RepCounter compte. Rien n'est enregistré. */
public class PushupActivity extends ComponentActivity {
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final RepCounter counter = new RepCounter();
    private PoseLandmarker detector;
    private ToneGenerator beep;
    private TextView big, hint;
    private String app;
    private int goal;
    private boolean finished;
    private long lastStamp, greenUntil;
    private BodyView view;
    private ImageAnalysis analysis;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        app = getIntent().getStringExtra("app"); // null : simple essai
        goal = app == null ? 0 : Rules.price(new Store(this).unlocks());

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Ui.BG);
        view = new BodyView(this);
        root.addView(view);
        LinearLayout info = Ui.column(this);
        info.setGravity(Gravity.CENTER_HORIZONTAL);
        big = Ui.text(this, "", 56, Ui.MINT);
        big.setGravity(Gravity.CENTER);
        big.setShadowLayer(12, 0, 0, Ui.BG);
        hint = Ui.text(this, "Pose le téléphone à l'horizontale, loin de toi : on doit voir tout ton corps de côté.", 18, Ui.INK);
        hint.setGravity(Gravity.CENTER);
        hint.setShadowLayer(12, 0, 0, Ui.BG);
        info.addView(big);
        info.addView(hint);
        root.addView(info);
        setContentView(root);
        update();

        try {
            beep = new ToneGenerator(AudioManager.STREAM_MUSIC, 100);
            detector = PoseLandmarker.createFromOptions(this, PoseLandmarker.PoseLandmarkerOptions.builder()
                    .setBaseOptions(BaseOptions.builder().setModelAssetPath("pose_landmarker_lite.task").build())
                    .setRunningMode(RunningMode.VIDEO).setNumPoses(1).build());
        } catch (RuntimeException e) {
            hint.setText("Impossible de démarrer le compteur : " + e.getMessage());
            return;
        }
        ListenableFuture<ProcessCameraProvider> future = ProcessCameraProvider.getInstance(this);
        future.addListener(() -> {
            try {
                ProcessCameraProvider provider = future.get();
                analysis = new ImageAnalysis.Builder()
                        .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build();
                analysis.setAnalyzer(worker, this::analyze);
                provider.unbindAll();
                CameraSelector camera = provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
                        ? CameraSelector.DEFAULT_FRONT_CAMERA : CameraSelector.DEFAULT_BACK_CAMERA;
                view.mirror(camera == CameraSelector.DEFAULT_FRONT_CAMERA);
                provider.bindToLifecycle(this, camera, analysis);
            } catch (Exception e) {
                hint.setText("Caméra indisponible : " + e.getMessage());
            }
        }, getMainExecutor());
    }

    private void analyze(ImageProxy image) {
        try {
            Matrix turn = new Matrix();
            turn.postRotate(image.getImageInfo().getRotationDegrees());
            Bitmap raw = image.toBitmap();
            Bitmap upright = Bitmap.createBitmap(raw, 0, 0, raw.getWidth(), raw.getHeight(), turn, true);
            long now = Math.max(lastStamp + 1, SystemClock.elapsedRealtime());
            lastStamp = now;
            List<List<NormalizedLandmark>> people = detector.detectForVideo(new BitmapImageBuilder(upright).build(), now).landmarks();
            boolean rep = false;
            float[][][] lines = new float[0][][];
            int w = upright.getWidth(), h = upright.getHeight();
            if (people.isEmpty()) counter.refuse("Je ne te vois pas. Recule un peu.", now);
            else {
                List<NormalizedLandmark> body = people.get(0);
                // Le côté le mieux visible : gauche (11,13,15,23,25) ou droit (12,14,16,24,26).
                int side = seen(body, 11, 13, 15, 23) >= seen(body, 12, 14, 16, 24) ? 0 : 1;
                lines = new float[][][]{
                        chain(body, w, h, 11 + side, 13 + side, 15 + side),
                        chain(body, w, h, 11 + side, 23 + side, 25 + side, 27 + side)};
                if (seen(body, 11 + side, 13 + side, 15 + side, 23 + side) < 0.3f)
                    counter.refuse("Montre ton épaule, ton bras et tes hanches.", now);
                else rep = counter.add(point(body, 11 + side, w, h), point(body, 13 + side, w, h), point(body, 15 + side, w, h),
                        point(body, 23 + side, w, h), seen(body, 25 + side) < 0.3f ? null : point(body, 25 + side, w, h), now);
            }
            if (rep) greenUntil = now + 700;
            int color = now < greenUntil ? BodyView.GREEN : counter.good() ? BodyView.YELLOW : BodyView.RED;
            boolean done = rep;
            float[][][] drawn = lines;
            runOnUiThread(() -> {
                view.show(upright, drawn, color);
                // Le téléphone peut être retourné : l'image doit rester à l'endroit.
                if (analysis != null && view.getDisplay() != null) analysis.setTargetRotation(view.getDisplay().getRotation());
                if (done && beep != null) beep.startTone(ToneGenerator.TONE_PROP_BEEP, 150);
                update();
            });
        } finally {
            image.close();
        }
    }

    private static float seen(List<NormalizedLandmark> body, int... points) {
        float lowest = 1;
        for (int p : points) lowest = Math.min(lowest, body.get(p).visibility().orElse(0f));
        return lowest;
    }

    /** Les points visibles d'une suite (bras, ou dos et jambe). */
    private static float[][] chain(List<NormalizedLandmark> body, int width, int height, int... points) {
        java.util.List<float[]> out = new java.util.ArrayList<>();
        for (int i : points) if (seen(body, i) >= 0.3f) out.add(point(body, i, width, height));
        return out.toArray(new float[0][]);
    }

    private static float[] point(List<NormalizedLandmark> body, int i, int width, int height) {
        return new float[]{body.get(i).x() * width, body.get(i).y() * height};
    }

    private void update() {
        if (finished) return;
        big.setText(app == null ? String.valueOf(counter.count()) : counter.count() + " / " + goal);
        if (counter.count() > 0 || detector != null && lastStamp > 0) hint.setText(counter.hint());
        if (app != null && counter.count() >= goal) {
            finished = true;
            new Store(this).unlock(app);
            big.setText("Bravo !");
            hint.setText("15 minutes débloquées.");
            big.postDelayed(() -> {
                android.content.Intent back = getPackageManager().getLaunchIntentForPackage(app);
                if (back != null) startActivity(back);
                finish();
            }, 1500);
        }
    }

    @Override protected void onDestroy() {
        // Le détecteur est fermé sur son propre fil, après la dernière image.
        worker.execute(() -> { if (detector != null) detector.close(); });
        worker.shutdown();
        if (beep != null) beep.release();
        super.onDestroy();
    }
}
