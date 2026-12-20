package io.github.seojunpark2.recentcloser;

import android.app.Activity;
import android.os.Bundle;

public final class WakeActivity extends Activity {
    private Closer service;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        service = Closer.connected;
        if (service == null || !service.registerWakeActivity(this, getIntent().getIntExtra("generation", -1))) {
            finishAndRemoveTask();
            return;
        }
        setShowWhenLocked(true);
        setTurnScreenOn(true);
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused && !isFinishing() && service != null) service.wakeActivityFocused(this);
    }
}
