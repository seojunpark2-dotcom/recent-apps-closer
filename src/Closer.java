package io.github.seojunpark2.recentcloser;

import android.accessibilityservice.*;
import android.app.KeyguardManager;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.graphics.Path;
import android.os.*;
import android.util.DisplayMetrics;
import android.view.accessibility.*;
import java.util.*;

public final class Closer extends AccessibilityService {
    static Closer connected;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private KeyguardManager keyguard;
    private PowerManager power;
    private PowerManager.WakeLock wake;
    private boolean running;
    private boolean restoreScreenOff;
    private int generation;
    private final Set<String> launchers = new HashSet<>();

    @Override protected void onServiceConnected() {
        keyguard = getSystemService(KeyguardManager.class);
        power = getSystemService(PowerManager.class);
        connected = this;
        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        for (ResolveInfo entry : getPackageManager().queryIntentActivities(home, 0)) {
            launchers.add(entry.activityInfo.packageName);
        }
        launchers.add("com.sec.android.app.launcher");
        launchers.add("com.android.systemui");
        launchers.add("com.google.android.apps.nexuslauncher");
        launchers.add("com.android.launcher3");
    }

    private WakeActivity wakeActivity;
    void runScheduled() {
        if (running) return;
        if (secureLocked()) {
            Schedule.failure(this, "보안 잠금 상태라 실행하지 못했습니다.");
            return;
        }
        running = true;
        restoreScreenOff = !power.isInteractive();
        wake = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "recentcloser:automation");
        wake.acquire(22000);
        if (!restoreScreenOff && !keyguard.isKeyguardLocked()) {
            later(100, () -> unlock(0));
            return;
        }
        try {
            startActivity(new Intent(this, WakeActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra("generation", generation));
            later(7000, () -> {
                if (wakeActivity == null) finish("화면을 켜는 창이 열리지 않았습니다.");
            });
        } catch (RuntimeException e) {
            finish("화면을 켜는 창을 열 수 없습니다.");
        }
    }

    boolean registerWakeActivity(WakeActivity activity, int token) {
        if (!running || token != generation || wakeActivity != null) return false;
        wakeActivity = activity;
        later(250, () -> waitForScreen(0));
        return true;
    }

    private void waitForScreen(int attempt) {
        if (power.isInteractive()) {
            dismissKeyguard(0);
        } else if (attempt < 24) {
            later(250, () -> waitForScreen(attempt + 1));
        } else {
            finish("화면이 켜지지 않아 실행하지 못했습니다.");
        }
    }

    private void dismissKeyguard(int attempt) {
        if (keyguard.isKeyguardLocked()) {
            if (keyguard.isKeyguardSecure()) {
                finish("보안 잠금 상태라 실행하지 못했습니다.");
                return;
            }
            // Keep the requesting window visible until Android dismisses the swipe lock.
            if (attempt == 0) {
                try {
                    keyguard.requestDismissKeyguard(wakeActivity, null);
                } catch (RuntimeException unavailable) {
                    finishWakeWindow();
                    return;
                }
            }
            if (attempt < 10 && power.isInteractive()) {
                later(200, () -> dismissKeyguard(attempt + 1));
                return;
            }
        }
        finishWakeWindow();
    }

    private void finishWakeWindow() {
        wakeActivity.finishAndRemoveTask();
        later(600, () -> unlock(0));
    }

    private boolean secureLocked() {
        return keyguard.isKeyguardLocked() && keyguard.isKeyguardSecure();
    }

    private void unlock(int tries) {
        if (secureLocked()) {
            finish("보안 잠금 상태라 실행하지 못했습니다.");
            return;
        }
        if (!power.isInteractive()) {
            finish("잠금 해제 중 화면이 꺼졌습니다.");
            return;
        }
        if (!keyguard.isKeyguardLocked()) {
            if (performGlobalAction(GLOBAL_ACTION_RECENTS)) later(550, () -> closeAll(0));
            else finish("최근 앱을 열 수 없습니다.");
            return;
        }
        if (tries == 2) {
            finish("밀어서 여는 잠금화면을 해제할 수 없습니다.");
            return;
        }
        DisplayMetrics screen = new DisplayMetrics();
        getSystemService(android.view.WindowManager.class).getDefaultDisplay().getRealMetrics(screen);
        Path path = new Path();
        path.moveTo(screen.widthPixels * .5f, screen.heightPixels * .77f);
        path.lineTo(screen.widthPixels * .5f, screen.heightPixels * .24f);
        GestureDescription gesture = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(path, 0, 350)).build();
        if (dispatchGesture(gesture, null, null)) later(950, () -> unlock(tries + 1));
        else finish("잠금화면에 밀기 동작을 전달할 수 없습니다.");
    }

    private void closeAll(int attempt) {
        if (keyguard.isKeyguardLocked()) {
            finish("실행 중 화면이 잠겼습니다.");
            return;
        }
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root != null && root.getPackageName() != null && launchers.contains(root.getPackageName().toString())
                && clickCloseAll(root)) {
            later(450, () -> finish(null));
        } else if (attempt < 5) {
            later(350, () -> closeAll(attempt + 1));
        } else {
            finish("최근 앱 화면에서 모두 닫기 버튼을 찾을 수 없습니다.");
        }
    }

    private boolean clickCloseAll(AccessibilityNodeInfo root) {
        ArrayDeque<AccessibilityNodeInfo> queue = new ArrayDeque<>();
        queue.add(root);
        for (int visited = 0; !queue.isEmpty() && visited < 450; visited++) {
            AccessibilityNodeInfo node = queue.removeFirst();
            String id = node.getViewIdResourceName();
            if (node.isVisibleToUser() && (closeLabel(node.getText()) || closeLabel(node.getContentDescription())
                    || id != null && (id.endsWith(":id/clear_all") || id.endsWith(":id/clear_all_button")))) {
                AccessibilityNodeInfo target = node;
                for (int depth = 0; target != null && depth < 3; depth++, target = target.getParent()) {
                    if (target.isClickable() && target.isEnabled()) {
                        return target.performAction(AccessibilityNodeInfo.ACTION_CLICK);
                    }
                }
            }
            for (int i = 0; i < node.getChildCount(); i++) {
                AccessibilityNodeInfo child = node.getChild(i);
                if (child != null) queue.addLast(child);
            }
        }
        return false;
    }

    private boolean closeLabel(CharSequence text) {
        if (text == null) return false;
        String label = text.toString().trim().toLowerCase(Locale.ROOT);
        return label.equals("모두 닫기") || label.equals("모두 지우기") || label.equals("모두 삭제")
                || label.equals("close all") || label.equals("clear all");
    }

    private void later(long delay, Runnable action) {
        int current = generation;
        handler.postDelayed(() -> {
            if (running && current == generation) action.run();
        }, delay);
    }

    private void finish(String error) {
        cleanup();
        if (error == null) Schedule.prefs(this).edit().putString("result", "최근 앱 모두 닫기를 눌렀습니다.").apply();
        else Schedule.failure(this, error);
    }

    void cancel() {
        if (running) cleanup();
    }

    private void cleanup() {
        if (wakeActivity != null && !wakeActivity.isFinishing()) wakeActivity.finishAndRemoveTask();
        wakeActivity = null;
        generation++;
        running = false;
        if (wake != null && wake.isHeld()) wake.release();
        wake = null;
        if (restoreScreenOff && power.isInteractive()) performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN);
        restoreScreenOff = false;
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {}
    @Override public void onInterrupt() { cancel(); }
    @Override public void onDestroy() {
        cancel();
        if (connected == this) connected = null;
        super.onDestroy();
    }
}
