package de.gammaproduction.freevideowall;

import android.Manifest;
import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import java.io.IOException;

public final class Player extends Activity {
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private Screen screen;
    private TextView message;
    private MediaPlayer player;
    private Surface surface;
    private boolean ready, paused, played, waiting;
    private int generation, index;
    private long remaining, deadline;
    private List<MediaFiles.Item> items = Collections.emptyList();
    private final Runnable advance = () -> next(false);
    private final Runnable timeout = () -> next(true);
    private final Runnable retry = this::scan;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        screen = new Screen(this);
        root.addView(screen);
        message = new TextView(this);
        message.setGravity(Gravity.CENTER);
        message.setTextColor(Color.WHITE);
        message.setTextSize(20);
        message.setPadding(32, 24, 32, 24);
        message.setBackgroundColor(0xe008121f);
        root.addView(message);
        root.setOnClickListener(v -> action());
        setContentView(root);
        message.setText("Free Videowall");
        if (checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}, 1);
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused) getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE |
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    @Override public void onResume() {
        super.onResume();
        screen.onResume();
        scan();
    }

    @Override public void onPause() {
        reset();
        screen.onPause();
        super.onPause();
    }

    @Override public void onDestroy() {
        io.shutdownNow();
        super.onDestroy();
    }

    private void reset() {
        generation++;
        screen.hold();
        ui.removeCallbacksAndMessages(null);
        if (player != null) {
            player.release();
            player = null;
        }
        if (surface != null) {
            surface.release();
            surface = null;
        }
        ready = paused = waiting = false;
        remaining = 0;
    }

    private void scan() {
        reset();
        final int request = generation;
        String tree = getPreferences(0).getString("tree", null);
        io.execute(() -> {
            List<MediaFiles.Item> found;
            try { found = MediaFiles.scan(this, tree); }
            catch (RuntimeException e) { found = Collections.emptyList(); }
            final List<MediaFiles.Item> result = found;
            ui.post(() -> {
                if (generation != request) return;
                items = result;
                index = 0;
                played = false;
                if (items.isEmpty()) waitForUsb();
                else play();
            });
        });
    }

    private void waitForUsb() {
        waiting = true;
        message.setText("Free Videowall\n\n" + getString(R.string.waiting));
        message.setVisibility(View.VISIBLE);
        ui.postDelayed(retry, 5000);
    }

    private void play() {
        final MediaFiles.Item item = items.get(index);
        final int request = generation;
        ui.postDelayed(timeout, 20000);
        if (item.entry.image) {
            io.execute(() -> {
                Bitmap bitmap = null;
                try { bitmap = MediaFiles.image(getContentResolver(), item.uri); }
                catch (RuntimeException | IOException ignored) {}
                final Bitmap photo = bitmap;
                ui.post(() -> {
                    if (generation != request) return;
                    if (photo == null) { next(true); return; }
                    screen.photo(item.entry.fade, () -> show(item.entry), photo);
                });
            });
            return;
        }
        screen.video(item.entry.fade, () -> show(item.entry), output -> {
            surface = output;
            openVideo(item);
        });
    }

    private void openVideo(MediaFiles.Item item) {
        player = new MediaPlayer();
        player.setOnErrorListener((mp, what, extra) -> {
            if (mp == player) next(true);
            return true;
        });
        player.setOnVideoSizeChangedListener((mp, w, h) -> {
            if (mp == player) screen.size(w, h);
        });
        player.setOnPreparedListener(mp -> {
            if (mp != player) return;
            // One full-length video can loop in the native decoder without replacing the surface.
            mp.setLooping(items.size() == 1 && item.entry.duration == 0);
            screen.size(mp.getVideoWidth(), mp.getVideoHeight());
            mp.start();
        });
        player.setOnCompletionListener(mp -> { if (mp == player) next(!ready); });
        try {
            player.setSurface(surface);
            player.setDataSource(this, item.uri);
            player.prepareAsync();
        } catch (IOException | RuntimeException e) { next(true); }
    }

    private void show(Playlist.Entry entry) {
        ui.removeCallbacks(timeout);
        played = ready = true;
        message.setVisibility(View.GONE);
        remaining = entry.duration;
        schedule();
    }

    private void schedule() {
        if (remaining > 0) {
            deadline = SystemClock.uptimeMillis() + remaining;
            ui.postDelayed(advance, remaining);
        }
    }

    private void next(boolean failed) {
        reset();
        if (++index < items.size()) ui.postDelayed(this::play, failed ? 100 : 0);
        else if (played) scan();
        else waitForUsb();
    }

    private void action() {
        if (waiting) { chooseFolder(); return; }
        if (!ready) return;
        paused = !paused;
        if (paused) {
            if (player != null) player.pause();
            if (remaining > 0) remaining = Math.max(1, deadline - SystemClock.uptimeMillis());
            ui.removeCallbacks(advance);
            message.setText(R.string.paused);
            message.setVisibility(View.VISIBLE);
        } else {
            if (player != null) player.start();
            message.setVisibility(View.GONE);
            schedule();
        }
    }

    private void chooseFolder() {
        Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try { startActivityForResult(picker, 2); }
        catch (ActivityNotFoundException e) { Toast.makeText(this, R.string.no_picker, Toast.LENGTH_LONG).show(); }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != 2 || result != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        try { getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION); }
        catch (SecurityException ignored) { /* Current grant still works for this session. */ }
        getPreferences(0).edit().putString("tree", uri.toString()).apply();
    }

    @Override public boolean onKeyDown(int key, KeyEvent event) {
        switch (key) {
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                if (event.getRepeatCount() == 0) action();
                return true;
            case KeyEvent.KEYCODE_MEDIA_PLAY:
            case KeyEvent.KEYCODE_MEDIA_PAUSE:
                if (ready && paused == (key == KeyEvent.KEYCODE_MEDIA_PLAY)) action();
                return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_MEDIA_NEXT:
                if (ready && event.getRepeatCount() == 0) next(false);
                return true;
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_MEDIA_PREVIOUS:
                if (ready && event.getRepeatCount() == 0) {
                    int previous = (index + items.size() - 1) % items.size();
                    reset();
                    index = previous;
                    play();
                }
                return true;
            case KeyEvent.KEYCODE_MENU:
                if (event.getRepeatCount() == 0) chooseFolder();
                return true;
            default: return super.onKeyDown(key, event);
        }
    }
}
