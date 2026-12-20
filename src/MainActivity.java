package io.github.seojunpark2.recentcloser;

import android.Manifest;
import android.app.*;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Build;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.Locale;

public final class MainActivity extends Activity {
    private LinearLayout content;
    private Button time;
    private TextView status;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        ScrollView scroll = new ScrollView(this);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int padding = Math.round(24 * getResources().getDisplayMetrics().density);
        content.setPadding(padding, padding, padding, padding);
        scroll.setClipToPadding(false);
        scroll.setOnApplyWindowInsetsListener((view, insets) -> {
            view.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets;
        });
        scroll.addView(content);
        setContentView(scroll);
        TextView title = new TextView(this);
        title.setText("최근 앱 닫기");
        title.setTextSize(28);
        content.addView(title);
        Switch toggle = new Switch(this);
        toggle.setText("자동화 켜기");
        toggle.setChecked(Schedule.enabled(this));
        content.addView(toggle);
        toggle.setOnCheckedChangeListener((view, enabled) -> {
            Schedule.prefs(this).edit().putBoolean("enabled", enabled).apply();
            if (!enabled && Closer.connected != null) Closer.connected.cancel();
            refresh();
        });
        time = button("", () -> {
            int minute = Schedule.prefs(this).getInt("minute", 23 * 60);
            new TimePickerDialog(this, (view, hour, minutes) -> {
                Schedule.prefs(this).edit().putInt("minute", hour * 60 + minutes).apply();
                refresh();
            }, minute / 60, minute % 60, true).show();
        });
        button("접근성 설정", () -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        if (Build.VERSION.SDK_INT >= 31) button("정확한 알람 설정", () ->
                startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + getPackageName()))));
        if (Build.VERSION.SDK_INT >= 33) button("실패 알림 허용", () -> {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
            }
        });
        button("지금 실행", () -> {
            if (Closer.connected == null) {
                Schedule.failure(this, "접근성 서비스를 켜 주세요.");
                refresh();
            } else {
                moveTaskToBack(true);
                Closer.connected.runScheduled();
            }
        });
        status = new TextView(this);
        content.addView(status);
    }

    private Button button(String label, Runnable action) {
        Button button = new Button(this);
        button.setText(label);
        button.setOnClickListener(view -> action.run());
        content.addView(button);
        return button;
    }

    @Override protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        Schedule.update(this);
        int minute = Schedule.prefs(this).getInt("minute", 23 * 60);
        time.setText(String.format(Locale.KOREA, "매일 %02d:%02d · 시간 변경", minute / 60, minute % 60));
        status.setText((Closer.connected == null ? "접근성 서비스 필요" : "접근성 서비스 연결됨")
                + "\n" + (Schedule.authorized(this) ? "정확한 알람 허용됨" : "정확한 알람 권한 필요")
                + "\n" + Schedule.prefs(this).getString("result", ""));
    }
}
