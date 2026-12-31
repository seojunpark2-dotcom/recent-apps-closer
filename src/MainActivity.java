package io.github.seojunpark2.recentcloser;

import android.content.ActivityNotFoundException;
import android.app.*;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.Locale;

public final class MainActivity extends Activity {
    private static final int BACKGROUND = 0xffeff6f2;
    private static final int INK = 0xff142d29;
    private static final int MUTED = 0xff435e57;
    private static final int ACCENT = 0xff12574e;
    private static final int WHITE = 0xffffffff;
    private static final String[] TABS = {"홈", "예약", "권한"};
    private int page;
    private LinearLayout column;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null) page = state.getInt("page");
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        getWindow().setStatusBarColor(BACKGROUND);
        getWindow().setNavigationBarColor(BACKGROUND);
    }

    @Override protected void onResume() {
        super.onResume();
        Schedule.update(this);
        render();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putInt("page", page);
        super.onSaveInstanceState(state);
    }

    private void render() {
        LinearLayout root = vertical();
        root.setBackgroundColor(BACKGROUND);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            view.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets;
        });
        ScrollView scroll = new ScrollView(this);
        column = vertical();
        column.setPadding(dp(22), dp(24), dp(22), dp(16));
        scroll.addView(column);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout navigation = new LinearLayout(this);
        navigation.setPadding(dp(12), dp(6), dp(12), dp(6));
        navigation.setBackgroundColor(WHITE);
        for (int index = 0; index < TABS.length; index++) {
            final int target = index;
            Button tab = button(TABS[index], index == page, () -> {
                page = target;
                render();
            });
            tab.setSelected(index == page);
            navigation.addView(tab, new LinearLayout.LayoutParams(0, dp(48), 1));
        }
        root.addView(navigation);
        setContentView(root);
        root.requestApplyInsets();

        if (page == 0) home();
        if (page == 1) schedule();
        if (page == 2) permissions();
    }

    private void home() {
        title("최근 앱 닫기");
        LinearLayout overview = card();
        boolean enabled = Schedule.enabled(this);
        boolean selected = Schedule.hasActions(this);
        text(overview, !enabled ? "자동화 꺼짐" : selected ? "자동화 켜짐" : "자동화 일시 정지", 20, ACCENT, true);
        text(overview, "매일 " + scheduledTime(), 32, INK, true);
        if (enabled && !Schedule.authorized(this)) text(overview, "예약 실행에 정확한 알람 권한이 필요합니다.", 15, MUTED, false);
        addButton(overview, "예약 설정", false, () -> { page = 1; render(); });

        LinearLayout actions = card();
        text(actions, "실행할 작업", 18, INK, true);
        addSwitch(actions, "최근 앱 닫기", "closeRecents", Schedule.closeRecents(this));
        addSwitch(actions, "알림 지우기", "clearNotifications", Schedule.clearNotifications(this));
        if (!selected) text(actions, "실행할 작업을 하나 이상 켜 주세요.", 15, MUTED, false);
        else if (Schedule.clearNotifications(this)) {
            text(actions, Schedule.closeRecents(this) ? "최근 앱을 닫은 뒤 지울 수 있는 알림을 지웁니다."
                    : "알림창에서 지울 수 있는 알림만 지웁니다.", 15, MUTED, false);
        }

        LinearLayout results = card();
        text(results, "최근 실행 결과", 18, INK, true);
        text(results, Schedule.prefs(this).getString("result", "아직 실행 기록이 없습니다."), 15, MUTED, false);
        addButton(results, "지금 실행", selected, () -> {
            if (Closer.connected == null) {
                Schedule.failure(this, "접근성 서비스를 켜 주세요.");
                render();
            } else {
                moveTaskToBack(true);
                Closer.connected.runScheduled();
            }
        }).setEnabled(selected);
    }

    private void addSwitch(LinearLayout controls, String label, String key, boolean checked) {
        Switch toggle = new Switch(this);
        toggle.setText(label);
        toggle.setTextSize(17);
        toggle.setTextColor(INK);
        toggle.setMinHeight(dp(48));
        toggle.setChecked(checked);
        controls.addView(toggle);
        toggle.setOnCheckedChangeListener((view, enabled) -> {
            Schedule.prefs(this).edit().putBoolean(key, enabled).apply();
            if (Closer.connected != null) Closer.connected.cancel();
            Schedule.update(this);
            render();
        });
    }

    private void schedule() {
        title("예약 설정");
        LinearLayout controls = card();
        addSwitch(controls, "매일 자동 실행", "enabled", Schedule.enabled(this));
        if (!Schedule.hasActions(this)) text(controls, "홈에서 작업을 켜면 예약을 실행합니다.", 15, MUTED, false);
        text(controls, "실행 시간", 15, MUTED, false);
        text(controls, scheduledTime(), 32, INK, true);
        addButton(controls, "시간 변경", true, () -> {
            int minute = Schedule.prefs(this).getInt("minute", 23 * 60);
            new TimePickerDialog(this, (view, hour, minutes) -> {
                Schedule.prefs(this).edit().putInt("minute", hour * 60 + minutes).apply();
                Schedule.update(this);
                render();
            }, minute / 60, minute % 60, true).show();
        });
    }

    private void permissions() {
        title("권한 설정");
        permission("접근성 서비스", Closer.connected != null, "최근 앱의 모두 닫기와 알림창의 지우기 중 선택한 작업을 실행합니다.",
                () -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        if (Build.VERSION.SDK_INT >= 31) {
            permission("정확한 알람", Schedule.authorized(this), "선택한 시각에 자동화를 시작합니다.",
                    () -> startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + getPackageName()))));
        }
        NotificationManager notifications = getSystemService(NotificationManager.class);
        NotificationChannel failures = notifications.getNotificationChannel(Schedule.CHANNEL);
        boolean allowed = notifications.areNotificationsEnabled()
                && (failures == null || failures.getImportance() != NotificationManager.IMPORTANCE_NONE);
        permission("실패 알림", allowed, "보안 잠금 등으로 실행하지 못했을 때 알려 줍니다.",
                this::openFailureNotificationSettings);
    }

    private void openFailureNotificationSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
        } catch (ActivityNotFoundException e) {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName())));
        }
    }

    private void permission(String title, boolean granted, String description, Runnable open) {
        LinearLayout item = card();
        text(item, title, 19, INK, true);
        text(item, granted ? "허용됨" : "설정 필요", 14, ACCENT, true);
        text(item, description, 15, MUTED, false);
        addButton(item, "설정 열기", false, open);
    }

    private String scheduledTime() {
        int minute = Schedule.prefs(this).getInt("minute", 23 * 60);
        return String.format(Locale.KOREA, "%02d:%02d", minute / 60, minute % 60);
    }

    private void title(String title) {
        text(column, title, 29, INK, true);
    }

    private LinearLayout card() {
        LinearLayout view = vertical();
        view.setPadding(dp(18), dp(14), dp(18), dp(14));
        view.setBackground(rounded(WHITE));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(14);
        column.addView(view, params);
        return view;
    }

    private LinearLayout vertical() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private void text(LinearLayout container, String value, int size, int color, boolean emphasized) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (emphasized) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        view.setPadding(0, dp(3), 0, dp(5));
        container.addView(view);
    }

    private Button addButton(LinearLayout container, String label, boolean filled, Runnable action) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(9);
        Button control = button(label, filled, action);
        container.addView(control, params);
        return control;
    }

    private Button button(String label, boolean filled, Runnable action) {
        Button view = new Button(this);
        view.setAllCaps(false);
        view.setText(label);
        view.setTextSize(15);
        view.setMinHeight(dp(48));
        view.setTextColor(filled ? WHITE : ACCENT);
        view.setBackgroundTintList(ColorStateList.valueOf(filled ? ACCENT : 0xffdcefe8));
        view.setOnClickListener(clicked -> action.run());
        return view;
    }

    private GradientDrawable rounded(int color) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(20));
        return shape;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
