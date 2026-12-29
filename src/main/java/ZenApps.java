package vn.labansung;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.TransitionDrawable;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Arrays;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Banner for the other Zen apps, shown in the settings of Zép Lào, Zenboard and ZenBook. The same file
 * lives in all three (only the package line differs) and follows the banner of Zalo Zen; it uses nothing
 * from its host but the colours in {@link Style}.
 */
public final class ZenApps extends LinearLayout {
    public static final int DUO = 0;
    public static final int BOARD = 1;
    public static final int BOOK = 2;
    public static final int ZEN = 3;
    private static final int[] ORDER = { ZEN, DUO, BOARD, BOOK };

    private static final String[] NAMES = { "Zép Lào", "Zenboard", "ZenBook", "Zalo Zen" };
    /** Zalo Zen shares its package with plain Zalo, so being installed says nothing about it. */
    private static final String[] PACKAGES = { "app.zenduo.client", "vn.labansung", "vn.zenbook", "" };
    private static final String[] REPOS = { "zeplao", "Zenboard", "ZenBook", "zensetting-patches" };
    private static final String[] LINES = {
        "Một tài khoản Zalo dùng cùng lúc trên hai máy",
        "Bàn phím tiếng Việt, vuốt phím là ra từ gợi ý",
        "Đọc truyện, đọc PDF với trang lật như giấy thật",
        "Zalo có ghi âm cuộc\u00a0gọi, giữ cả tin bị thu hồi"
    };
    private static final String[][][] FACTS = {
        {
            { "Hai máy cùng trực tuyến", "Quét mã QR để đăng nhập máy thứ hai, máy chính vẫn giữ nguyên." },
            { "Nhiều tài khoản", "Vuốt trên ảnh đại diện để đổi qua lại giữa các tài khoản." },
            { "Cài riêng, không đụng Zalo gốc", "Cài xong, ứng dụng hiện tên Zalo II." }
        },
        {
            { "Từ gợi ý nằm ngay trên phím", "Vuốt lên phím có từ gợi ý, nhấc tay là từ bay vào ô nhập." },
            { "Thêm dấu cho cả câu", "Gõ không dấu từ ba từ trở lên sẽ hiện nút Thêm dấu." },
            { "Gõ được khi ngoại tuyến", "Những gì bàn phím học được đều mã hóa và nằm trên máy." }
        },
        {
            { "Thư viện trên máy", "Truyện đã tải đọc được khi không có mạng, mở lại đúng trang đang dở." },
            { "Truyện web", "Trình duyệt nằm sẵn trong ứng dụng để tìm và lưu truyện." },
            { "Lật trang như giấy thật", "Giấy cong, sách 3D, xếp lớp và nhiều kiểu khác, chỉnh được tốc độ." }
        },
        {
            { "Ghi âm cuộc gọi", "Bản ghi lưu ngay trên máy để nghe lại lúc cần." },
            { "Giữ tin bị thu hồi", "Người gửi thu hồi rồi, bạn vẫn đọc được tin đó." },
            { "Lần đầu cài cần gỡ Zalo cũ", "Hãy sao lưu tin nhắn trước khi gỡ. Các bản sau cài đè lên được." }
        }
    };
    private static final String HIDDEN = "zen_apps_hidden";
    private static final Pattern APK = Pattern.compile("\"browser_download_url\"\\s*:\\s*\"([^\"]+\\.apk)\"");

    /** What the host lends: its own app, card and text colours, and where to remember a hidden banner. */
    public static final class Style {
        final int self;
        final boolean dark;
        final int card;
        final int ink;
        final int soft;
        final float radius;
        final boolean online;
        final SharedPreferences prefs;

        /** {@code online} is false for a host without the internet permission: it opens the download page instead. */
        public Style(int self, boolean dark, int card, int ink, int soft, float radius, boolean online,
                SharedPreferences prefs) {
            this.self = self;
            this.dark = dark;
            this.card = card;
            this.ink = ink;
            this.soft = soft;
            this.radius = radius;
            this.online = online;
            this.prefs = prefs;
        }
    }

    // Hosts rebuild their settings page often; these keep the banner as the user left it.
    private static int lastApp = -1;
    private static boolean lastOpen;
    private static boolean greeted;

    private final Style style;
    private final boolean dark;
    private final int[] apps;
    private final Get[] gets;
    private final LinearLayout[] cells;
    private LinearLayout stage;
    private LinearLayout facts;
    private View art;
    private TextView name;
    private TextView line;
    private TextView more;
    private CloseMark closeMark;
    private int app = -1;
    private boolean asking;

    public ZenApps(Context context, Style style) {
        super(context);
        this.style = style;
        dark = style.dark;
        // Zép Lào has a banner of its own for Zalo Zen.
        apps = Arrays.stream(ORDER).filter(of -> of != style.self && !(of == ZEN && style.self == DUO)).toArray();
        gets = new Get[apps.length];
        cells = new LinearLayout[apps.length];
        setOrientation(VERTICAL);
        GradientDrawable surface = fill(style.card, style.radius);
        setBackground(surface);
        setOutlineProvider(ViewOutlineProvider.BACKGROUND);
        setClipToOutline(true);
        boolean all = true;
        for (int of : apps) all &= installed(of);
        if (all || style.prefs.getBoolean(HIDDEN, false)) buildRow(); else buildBanner();
    }

    // ---- Small row, once hidden or when every app is already installed ----

    private void buildRow() {
        clear();
        LinearLayout row = new LinearLayout(getContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(px(64));
        row.setPaddingRelative(px(16), px(11), px(16), px(11));
        for (int i = 0; i < apps.length; i++) {
            View mark = new View(getContext());
            mark.setBackground(new Mark(apps[i]));
            LayoutParams at = new LayoutParams(px(30), px(30));
            if (i > 0) at.setMarginStart(px(6));
            row.addView(mark, at);
        }
        LinearLayout words = new LinearLayout(getContext());
        words.setOrientation(VERTICAL);
        TextView title = label(15.5f, true);
        title.setText("Ứng dụng nhà Zen");
        title.setTextColor(style.ink);
        words.addView(title);
        TextView names = label(13, false);
        names.setText(Arrays.stream(apps).mapToObj(of -> NAMES[of]).collect(Collectors.joining(", ")));
        names.setTextColor(style.soft);
        LayoutParams namesAt = new LayoutParams(-1, -2);
        namesAt.topMargin = px(3);
        words.addView(names, namesAt);
        LayoutParams wordsAt = new LayoutParams(0, -2, 1f);
        wordsAt.setMarginStart(px(14));
        row.addView(words, wordsAt);
        row.setBackground(new RippleDrawable(ColorStateList.valueOf(press()), null, new ColorDrawable(Color.WHITE)));
        row.setOnClickListener(view -> {
            style.prefs.edit().remove(HIDDEN).apply();
            buildBanner();
            appear(this);
        });
        addView(row, new LayoutParams(-1, -2));
    }

    // ---- Banner ----

    private void buildBanner() {
        clear();
        Context context = getContext();
        FrameLayout top = new FrameLayout(context);
        stage = new LinearLayout(context);
        stage.setGravity(Gravity.CENTER_VERTICAL);
        stage.setMinimumHeight(px(136));
        stage.setForeground(new RippleDrawable(ColorStateList.valueOf(0x24FFFFFF), null, new ColorDrawable(Color.WHITE)));
        stage.setOnClickListener(view -> {
            lastOpen = !lastOpen;
            showFacts();
            if (lastOpen) appear(facts);
        });

        LinearLayout words = new LinearLayout(context);
        words.setOrientation(VERTICAL);
        words.setPaddingRelative(px(16), px(14), px(4), px(14));
        name = label(20, true);
        name.setSingleLine(true);
        words.addView(name);
        line = label(14, false);
        line.setLineSpacing(px(1.5f), 1f);
        line.setBreakStrategy(android.text.Layout.BREAK_STRATEGY_BALANCED);
        LayoutParams lineAt = new LayoutParams(-1, -2);
        lineAt.topMargin = px(3);
        words.addView(line, lineAt);
        more = label(13, true);
        more.setSingleLine(true);
        more.setPadding(px(13), px(6), px(13), px(7));
        LayoutParams moreAt = new LayoutParams(-2, -2);
        moreAt.topMargin = px(10);
        words.addView(more, moreAt);
        stage.addView(words, new LayoutParams(0, -2, 1.45f));
        art = new View(context);
        art.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        stage.addView(art, new LayoutParams(0, px(136), 1f));
        top.addView(stage, new FrameLayout.LayoutParams(-1, -2));

        View close = new View(context);
        closeMark = new CloseMark(px(1.6f), px(5));
        close.setBackground(closeMark);
        close.setContentDescription("Thu gọn quảng cáo");
        close.setOnClickListener(view -> {
            style.prefs.edit().putBoolean(HIDDEN, true).apply();
            lastOpen = false;
            buildRow();
            appear(this);
        });
        top.addView(close, new FrameLayout.LayoutParams(px(48), px(48), Gravity.TOP | Gravity.END));
        addView(top, new LayoutParams(-1, -2));

        facts = new LinearLayout(context);
        facts.setOrientation(VERTICAL);
        facts.setPaddingRelative(px(16), px(4), px(16), px(8));
        addView(facts, new LayoutParams(-1, -2));

        LinearLayout picker = new LinearLayout(context);
        picker.setPadding(px(6), px(6), px(6), px(4));
        LinearLayout buttons = new LinearLayout(context);
        buttons.setPadding(px(10), 0, px(10), px(8));
        for (int i = 0; i < apps.length; i++) {
            int of = apps[i];
            LinearLayout cell = new LinearLayout(context);
            boolean tall = apps.length > 2; // three names do not fit beside their icons
            cell.setOrientation(tall ? VERTICAL : HORIZONTAL);
            cell.setGravity(Gravity.CENTER);
            cell.setMinimumHeight(px(48));
            cell.setPadding(px(tall ? 2 : 8), px(8), px(tall ? 2 : 8), px(8));
            View mark = new View(context);
            mark.setBackground(new Mark(of));
            cell.addView(mark, new LayoutParams(px(tall ? 34 : 30), px(tall ? 34 : 30)));
            TextView text = label(14, false);
            text.setText(NAMES[of]);
            text.setSingleLine(true);
            text.setEllipsize(TextUtils.TruncateAt.END);
            LayoutParams textAt = new LayoutParams(-2, -2);
            if (tall) textAt.topMargin = px(6); else textAt.setMarginStart(px(9));
            cell.addView(text, textAt);
            cell.setContentDescription(NAMES[of]);
            cell.setOnClickListener(view -> show(of));
            LayoutParams cellAt = new LayoutParams(0, -2, 1f);
            if (i > 0) cellAt.setMarginStart(px(4));
            picker.addView(cell, cellAt);
            cells[i] = cell;

            Get button = new Get(context, of, installed(of), !greeted);
            button.setOnClickListener(view -> get(of, button));
            LayoutParams buttonAt = new LayoutParams(0, px(48), 1f);
            if (i > 0) buttonAt.setMarginStart(px(10));
            buttons.addView(button, buttonAt);
            gets[i] = button;
        }
        greeted = true;
        addView(picker, new LayoutParams(-1, -2));
        addView(buttons, new LayoutParams(-1, -2));
        int first = lastApp;
        if (first < 0 || first == style.self) {
            first = apps[0];
            for (int i = apps.length - 1; i >= 0; i--) if (!installed(apps[i])) first = apps[i];
        }
        show(first);
    }

    private void clear() {
        removeAllViews();
        stage = null;
        app = -1;
        for (int i = 0; i < gets.length; i++) gets[i] = null;
    }

    private void show(int next) {
        if (next == app) return;
        boolean move = app >= 0 && isAttachedToWindow() && ValueAnimator.areAnimatorsEnabled();
        Drawable ground = ground(next);
        if (move) {
            TransitionDrawable blend = new TransitionDrawable(new Drawable[] { ground(app), ground });
            stage.setBackground(blend);
            blend.startTransition(200);
        } else {
            stage.setBackground(ground);
        }
        app = lastApp = next;
        name.setText(NAMES[next]);
        name.setTextColor(ink(next, dark));
        line.setText(LINES[next]);
        line.setTextColor(softInk(next, dark));
        more.setTextColor(buttonInk(next, dark));
        more.setBackground(fill(buttonFill(next, dark), 99));
        art.setBackground(new Art(next, dark));
        closeMark.setColor(softInk(next, dark));
        for (int i = 0; i < apps.length; i++) {
            boolean on = apps[i] == next;
            cells[i].setBackground(new RippleDrawable(ColorStateList.valueOf(press()),
                fill(on ? (dark ? 0x1FFFFFFF : 0x0F192A3D) : Color.TRANSPARENT, 12), fill(Color.WHITE, 12)));
            cells[i].setSelected(on);
            TextView text = (TextView) cells[i].getChildAt(1);
            text.setTextColor(on ? style.ink : style.soft);
            text.setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
        showFacts();
        if (move) {
            for (View moving : new View[] { name, line, more, art, facts }) appear(moving);
        }
    }

    private void showFacts() {
        more.setText(lastOpen ? "Thu gọn" : "Xem chi tiết");
        stage.setContentDescription(NAMES[app] + ". " + LINES[app] + ". " + more.getText());
        facts.setVisibility(lastOpen ? VISIBLE : GONE);
        facts.removeAllViews();
        if (!lastOpen) return;
        for (String[] fact : FACTS[app]) {
            TextView title = label(15, true);
            title.setText(fact[0]);
            title.setTextColor(style.ink);
            LayoutParams titleAt = new LayoutParams(-1, -2);
            titleAt.topMargin = px(12);
            facts.addView(title, titleAt);
            TextView text = label(14, false);
            text.setText(fact[1]);
            text.setTextColor(style.soft);
            text.setLineSpacing(px(1.5f), 1f);
            LayoutParams textAt = new LayoutParams(-1, -2);
            textAt.topMargin = px(3);
            facts.addView(text, textAt);
        }
    }

    /** Coming back from the installer or another app: the buttons say Mở as soon as the app is there. */
    @Override public void onWindowFocusChanged(boolean has) {
        super.onWindowFocusChanged(has);
        if (has) for (Get button : gets) if (button != null) button.installed(installed(button.app));
    }

    private static void appear(View view) {
        if (!ValueAnimator.areAnimatorsEnabled()) return;
        view.animate().cancel();
        view.setAlpha(0f);
        view.animate().alpha(1f).setDuration(200).setInterpolator(new DecelerateInterpolator()).start();
    }

    // ---- Opening and downloading ----

    private boolean installed(int of) { return launch(of) != null; }

    private Intent launch(int of) {
        return of == ZEN ? null : getContext().getPackageManager().getLaunchIntentForPackage(PACKAGES[of]);
    }

    private void get(int of, Get button) {
        Intent start = launch(of);
        if (start != null) {
            open(start);
            return;
        }
        if (!style.online) {
            view(page(of));
            return;
        }
        if (asking) return;
        asking = true;
        button.state(Get.BUSY);
        latest(of, link -> {
            asking = false;
            boolean shown = isAttachedToWindow() && view(link);
            button.state(shown && link.endsWith(".apk") ? Get.DONE : Get.IDLE);
        });
    }

    private boolean view(String link) {
        return open(new Intent(Intent.ACTION_VIEW, Uri.parse(link)));
    }

    private boolean open(Intent intent) {
        try {
            getContext().startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return true;
        } catch (ActivityNotFoundException | SecurityException missing) {
            line.setText("Máy chưa có trình duyệt để mở trang tải");
            return false;
        }
    }

    /** The page that always lists the newest version. */
    static String page(int of) { return "https://github.com/MrZen287/" + REPOS[of] + "/releases/latest"; }

    /** The first APK of the app's own repository named in GitHub's answer, or empty; never a clone build. */
    static String apkIn(int of, String answer) {
        Matcher found = APK.matcher(answer);
        String own = "https://github.com/MrZen287/" + REPOS[of] + "/releases/download/";
        while (found.find()) {
            String link = found.group(1);
            if (link.regionMatches(true, 0, own, 0, own.length()) && !link.toLowerCase(Locale.ROOT).contains("clone")) {
                return link;
            }
        }
        return "";
    }

    /** Asks GitHub for the newest APK; answers on the main thread, with the download page when it cannot. */
    private static void latest(int of, Consumer<String> answer) {
        Handler main = new Handler(Looper.getMainLooper());
        Thread ask = new Thread(() -> {
            String link = "";
            HttpURLConnection call = null;
            try {
                call = (HttpURLConnection) new URL(
                    "https://api.github.com/repos/MrZen287/" + REPOS[of] + "/releases/latest").openConnection();
                call.setConnectTimeout(4000);
                call.setReadTimeout(4000);
                call.setRequestProperty("Accept", "application/vnd.github+json");
                call.setRequestProperty("User-Agent", "Zen");
                if (call.getResponseCode() == 200) {
                    try (InputStream in = call.getInputStream()) {
                        ByteArrayOutputStream all = new ByteArrayOutputStream();
                        byte[] part = new byte[8192];
                        for (int n; (n = in.read(part)) > 0 && all.size() < 1 << 20; ) all.write(part, 0, n);
                        link = apkIn(of, all.toString("UTF-8"));
                    }
                }
            } catch (IOException | RuntimeException ignored) {
                // The download page below answers.
            } finally {
                if (call != null) call.disconnect();
            }
            String chosen = link.isEmpty() ? page(of) : link;
            main.post(() -> answer.accept(chosen));
        }, "zen-app-link");
        ask.setDaemon(true);
        ask.start();
    }

    // ---- Colours and small parts ----

    static int[] stage(int app, boolean dark) {
        switch (app) {
            case BOARD: return dark ? new int[] { 0xFF0C5C56, 0xFF052B34 } : new int[] { 0xFF118A80, 0xFF073541 };
            case BOOK: return dark ? new int[] { 0xFF39332A, 0xFF211E19 } : new int[] { 0xFFF6EFE2, 0xFFE6D8BF };
            case ZEN: return dark ? new int[] { 0xFF3B2F96, 0xFF1A1450 } : new int[] { 0xFF6A56F0, 0xFF31209C };
            default: return dark ? new int[] { 0xFF0B3F8F, 0xFF08245A } : new int[] { 0xFF1677FF, 0xFF0050D0 };
        }
    }

    static int ink(int app, boolean dark) {
        return app != BOOK ? Color.WHITE : dark ? 0xFFF3EADB : 0xFF17372E;
    }

    static int softInk(int app, boolean dark) {
        return app != BOOK ? 0xEBFFFFFF : dark ? 0xFFD3C8B6 : 0xFF3F574E;
    }

    /** Fill and label of the main button on a stage. */
    static int buttonFill(int app, boolean dark) {
        return app != BOOK ? Color.WHITE : dark ? 0xFFF3EADB : 0xFF17513F;
    }

    static int buttonInk(int app, boolean dark) {
        if (app == BOOK) return dark ? 0xFF2A251E : Color.WHITE;
        return app == BOARD ? 0xFF075A53 : app == ZEN ? 0xFF3E2CB4 : 0xFF0050D0;
    }

    /** Rounded by itself, so the corners hold even where the outline is not clipped. */
    private Drawable ground(int of) {
        GradientDrawable ground = new GradientDrawable(GradientDrawable.Orientation.TL_BR, stage(of, dark));
        float r = px(style.radius);
        ground.setCornerRadii(new float[] { r, r, r, r, 0, 0, 0, 0 });
        return ground;
    }

    private GradientDrawable fill(int color, float radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(px(radius));
        return shape;
    }

    private TextView label(float sp, boolean bold) {
        TextView view = new TextView(getContext());
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        view.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        view.setIncludeFontPadding(false);
        return view;
    }

    private int press() { return dark ? 0x24FFFFFF : 0x14192A3D; }

    private int px(float dp) { return Math.round(dp * getResources().getDisplayMetrics().density); }

    static int mix(int from, int to, float t) {
        int out = 0;
        for (int shift = 0; shift <= 24; shift += 8) {
            int a = from >>> shift & 0xFF, b = to >>> shift & 0xFF;
            out |= Math.round(a + (b - a) * t) << shift;
        }
        return out;
    }

    /**
     * Download button of one Zen app: a raised key whose arrow drops into a tray drawn for that app (two
     * phones, a space bar, an open book, a speech bubble). It plays once when shown, repeats only while the link is being
     * fetched and is still otherwise.
     */
    static final class Get extends View {
        static final int IDLE = 0;
        static final int BUSY = 1;
        static final int DONE = 2;

        private static final long DROP_MS = 860;

        final int app;
        private final boolean greet;
        private boolean installed;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final Runnable intro = () -> drop(false);
        private final Runnable rest = () -> state(IDLE);
        private ValueAnimator motion;
        private Shader face;
        private float drop;
        private int state;

        Get(Context context, int app, boolean installed, boolean greet) {
            super(context);
            this.app = app;
            this.greet = greet;
            this.installed = installed;
            setMinimumHeight(px(48));
            setClickable(true);
            setFocusable(true);
            paint.setTypeface(Typeface.DEFAULT_BOLD);
            describe();
        }

        /** Face top, face bottom, lip, ink. */
        static int[] colors(int app) {
            switch (app) {
                case BOARD: return new int[] { 0xFF68FFE0, 0xFF2FDDBD, 0xFF0E8A77, 0xFF043B36 };
                case BOOK: return new int[] { 0xFFFFD98A, 0xFFF2B745, 0xFFB57A17, 0xFF3D2704 };
                case ZEN: return new int[] { 0xFF7F6DFF, 0xFF5F4AEC, 0xFF35249E, 0xFFFFFFFF };
                default: return new int[] { 0xFF1F7BFF, 0xFF0A5FEA, 0xFF063C9E, 0xFFFFFFFF };
            }
        }

        static String label(int state, boolean installed) {
            if (state == BUSY) return "Chờ chút";
            if (state == DONE) return "Đang tải";
            if (installed) return "Mở";
            return "Tải về";
        }

        void state(int next) {
            if (state == next) return;
            removeCallbacks(rest);
            state = next;
            if (next == BUSY) drop(true);
            else stop();
            if (next == DONE) postDelayed(rest, 1600);
            describe();
            invalidate();
        }

        void installed(boolean now) {
            if (installed == now) return;
            installed = now;
            stop();
            describe();
            invalidate();
        }

        private void describe() {
            setContentDescription(label(state, installed) + " " + NAMES[app]);
        }

        private void drop(boolean again) {
            stop();
            if (installed || !ValueAnimator.areAnimatorsEnabled() || !isAttachedToWindow()) return;
            ValueAnimator run = ValueAnimator.ofFloat(0f, 1f);
            run.setDuration(DROP_MS);
            run.setInterpolator(null);
            if (again) run.setRepeatCount(ValueAnimator.INFINITE);
            run.addUpdateListener(frame -> {
                drop = (Float) frame.getAnimatedValue();
                invalidate();
            });
            run.addListener(new AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(Animator animation) {
                    drop = 0f;
                    invalidate();
                }
            });
            motion = run;
            run.start();
        }

        private void stop() {
            if (motion != null) motion.cancel();
            motion = null;
            drop = 0f;
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            if (greet) postDelayed(intro, 500 + (app + 1) % 4 * 170L);
        }

        @Override protected void onDetachedFromWindow() {
            removeCallbacks(intro);
            removeCallbacks(rest);
            stop();
            state = IDLE;
            super.onDetachedFromWindow();
        }

        @Override protected void onVisibilityChanged(View changed, int visibility) {
            super.onVisibilityChanged(changed, visibility);
            if (visibility != VISIBLE) stop();
        }

        @Override public boolean onTouchEvent(android.view.MotionEvent event) {
            boolean before = isPressed();
            boolean used = super.onTouchEvent(event);
            if (!before && isPressed()) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            return used;
        }

        @Override protected void drawableStateChanged() {
            super.drawableStateChanged();
            invalidate();
        }

        @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
            int[] c = colors(app);
            face = new LinearGradient(0, 0, 0, h, c[0], c[1], Shader.TileMode.CLAMP);
        }

        /** How far the arrow has fallen (0 resting, 1 in the tray) and the key's dip, at {@code t}. */
        static float fall(float t) {
            if (t <= .42f) { float p = t / .42f; return p * p; }
            if (t <= .56f) return 1f;
            float p = (t - .56f) / .44f;
            float back = 1f - (1f - p) * (1f - p) * (1f - p);
            return -1.1f * (1f - back) + (float) Math.sin(p * Math.PI) * .16f;
        }

        static float dip(float t) {
            if (t <= .36f || t >= .72f) return 0f;
            return (float) Math.sin((t - .36f) / .36f * Math.PI);
        }

        @Override protected void onDraw(Canvas canvas) {
            int[] c = colors(app);
            float w = getWidth(), h = 36 * dp(1), top = (getHeight() - h - dp(3)) / 2f, r = dp(13);
            float down = isPressed() ? dp(3) : dip(drop) * dp(2);
            paint.setShader(null);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(c[2]);
            canvas.drawRoundRect(0, top + dp(4), w, top + h + dp(3), r, r, paint);
            paint.setColor(Color.WHITE);
            paint.setShader(face);
            canvas.drawRoundRect(0, top + down, w, top + h + down, r, r, paint);
            paint.setShader(null);

            String text = label(state, installed);
            paint.setTextAlign(Paint.Align.LEFT);
            paint.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 13,
                getResources().getDisplayMetrics()));
            float glyph = dp(18), gap = dp(5), room = w - dp(12) - glyph - gap;
            float wide = paint.measureText(text);
            if (wide > room && room > 0) {
                paint.setTextSize(paint.getTextSize() * room / wide);
                wide = room;
            }
            float x = (w - glyph - gap - wide) / 2f, middle = top + down + h / 2f;
            paint.setColor(c[3]);
            canvas.drawText(text, x + glyph + gap, middle - (paint.ascent() + paint.descent()) / 2f, paint);

            canvas.save();
            canvas.translate(x + glyph / 2f, middle);
            canvas.scale(glyph / 18f, glyph / 18f);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2.1f);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            if (state == DONE) {
                path.reset();
                path.moveTo(-6, .5f);
                path.lineTo(-1.8f, 4.6f);
                path.lineTo(6.2f, -4.4f);
                canvas.drawPath(path, paint);
            } else if (installed) {
                canvas.rotate(-90);
                arrow(canvas, 1.5f, 1f);
            } else {
                tray(canvas, dip(drop));
                float fall = fall(drop);
                float seen = fall > .55f ? Math.max(0f, 1f - (fall - .55f) / .45f)
                    : fall < -.4f ? Math.max(0f, 1f - (-fall - .4f) / .7f) : 1f;
                arrow(canvas, -2.2f + fall * 6f, seen);
            }
            canvas.restore();
            paint.setStyle(Paint.Style.FILL);
            if (isFocused()) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(2));
                paint.setColor(c[3]);
                canvas.drawRoundRect(dp(3), top + dp(3), w - dp(3), top + h - dp(3), r - dp(3), r - dp(3), paint);
                paint.setStyle(Paint.Style.FILL);
            }
        }

        private void arrow(Canvas canvas, float y, float seen) {
            if (seen <= 0f) return;
            int ink = colors(app)[3];
            paint.setColor((ink & 0x00FFFFFF) | Math.round(255 * seen) << 24);
            canvas.drawLine(0, y - 5.4f, 0, y + 3.2f, paint);
            path.reset();
            path.moveTo(-3.6f, y - .2f);
            path.lineTo(0, y + 3.4f);
            path.lineTo(3.6f, y - .2f);
            canvas.drawPath(path, paint);
            paint.setColor(ink);
        }

        private void tray(Canvas canvas, float dip) {
            path.reset();
            if (app == BOOK) {
                // Two pages that open wider as the arrow lands.
                float lift = 2.6f + dip * 1.8f;
                path.moveTo(-8, 7.6f - lift);
                path.quadTo(-3.5f, 5.2f - dip, 0, 8);
                path.quadTo(3.5f, 5.2f - dip, 8, 7.6f - lift);
            } else if (app == BOARD) {
                // A space bar pushed down.
                float y = 4.2f + dip * 1.6f;
                path.moveTo(-7.5f, y);
                path.lineTo(-7.5f, y + 3.4f);
                path.lineTo(7.5f, y + 3.4f);
                path.lineTo(7.5f, y);
            } else if (app == ZEN) {
                // A speech bubble, open at the top.
                float y = dip * 1.2f;
                path.moveTo(-8, 1.6f + y);
                path.lineTo(-8, 3.4f + y);
                path.quadTo(-8, 7.4f + y, -4, 7.4f + y);
                path.lineTo(-3.4f, 9.4f + y);
                path.lineTo(-.6f, 7.4f + y);
                path.lineTo(4, 7.4f + y);
                path.quadTo(8, 7.4f + y, 8, 3.4f + y);
                path.lineTo(8, 1.6f + y);
            } else {
                // Two phones side by side that part a little.
                float away = dip * 1.3f;
                path.moveTo(-8 - away, 7.6f);
                path.lineTo(-1.9f - away, 7.6f);
                path.moveTo(1.9f + away, 7.6f);
                path.lineTo(8 + away, 7.6f);
            }
            canvas.drawPath(path, paint);
        }

        private float dp(float value) { return value * getResources().getDisplayMetrics().density; }

        private int px(float value) { return Math.round(dp(value)); }
    }

    // ---- Drawings: vectors only, nothing to load ----

    private abstract static class Sketch extends Drawable {
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path path = new Path();

        void box(Canvas canvas, float l, float t, float r, float b, float radius, int color) {
            paint.setColor(color);
            canvas.drawRoundRect(l, t, r, b, radius, radius, paint);
        }

        @Override public void setAlpha(int alpha) { }
        @Override public void setColorFilter(ColorFilter filter) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    private static final class CloseMark extends Sketch {
        private final float reach;

        CloseMark(float width, float reach) {
            this.reach = reach;
            paint.setStrokeWidth(width);
            paint.setStrokeCap(Paint.Cap.ROUND);
        }

        void setColor(int color) {
            paint.setColor(color);
            invalidateSelf();
        }

        @Override public void draw(Canvas canvas) {
            float x = getBounds().exactCenterX(), y = getBounds().exactCenterY();
            canvas.drawLine(x - reach, y - reach, x + reach, y + reach, paint);
            canvas.drawLine(x - reach, y + reach, x + reach, y - reach, paint);
        }
    }

    /** App icon of each app, redrawn from its own launcher icon. */
    static final class Mark extends Sketch {
        private final int app;

        Mark(int app) { this.app = app; }

        @Override public void getOutline(Outline outline) {
            Rect b = getBounds();
            outline.setRoundRect(b, b.width() * .27f);
        }

        @Override public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.isEmpty()) return;
            int save = canvas.save();
            canvas.translate(b.left, b.top);
            canvas.scale(b.width() / 48f, b.height() / 48f);
            if (app == DUO) duo(canvas);
            else if (app == BOARD) board(canvas);
            else if (app == ZEN) zen(canvas);
            else book(canvas);
            canvas.restoreToCount(save);
        }

        private void tile(Canvas canvas, int from, int to) {
            paint.setShader(new LinearGradient(0, 0, 48, 48, from, to, Shader.TileMode.CLAMP));
            paint.setColor(Color.WHITE);
            canvas.drawRoundRect(0, 0, 48, 48, 13, 13, paint);
            paint.setShader(null);
        }

        private void duo(Canvas canvas) {
            tile(canvas, 0xFF1677FF, 0xFF0058E0);
            box(canvas, 8, 9, 40, 35, 11, Color.WHITE);
            path.reset();
            path.moveTo(13, 32);
            path.lineTo(10.5f, 40);
            path.lineTo(21, 34);
            path.close();
            canvas.drawPath(path, paint);
            for (float x : new float[] { 19.6f, 28.4f }) {
                box(canvas, x - 3.3f, 15, x + 3.3f, 17, .6f, 0xFF0062F0);
                box(canvas, x - 1.45f, 15, x + 1.45f, 29, .3f, 0xFF0062F0);
                box(canvas, x - 3.3f, 27, x + 3.3f, 29, .6f, 0xFF0062F0);
            }
        }

        private void zen(Canvas canvas) {
            tile(canvas, 0xFF0068FF, 0xFF00A6E8);
            box(canvas, 7.5f, 8.5f, 40.5f, 35.5f, 11.5f, Color.WHITE);
            path.reset();
            path.moveTo(13.5f, 33.5f);
            path.lineTo(10.2f, 40.2f);
            path.lineTo(20.5f, 35);
            path.close();
            canvas.drawPath(path, paint);
            for (int i = 0; i < 8; i++) {
                int save = canvas.save();
                canvas.rotate(i * 45, 24, 22);
                box(canvas, 22.45f, 13.4f, 25.55f, 16.8f, .8f, 0xFF0068FF);
                canvas.restoreToCount(save);
            }
            canvas.drawCircle(24, 22, 6.2f, paint);
            paint.setColor(Color.WHITE);
            canvas.drawCircle(24, 22, 2.7f, paint);
            sparkle(canvas, paint, path, 37.2f, 10.6f, 3.4f);
        }

        private void board(Canvas canvas) {
            tile(canvas, 0xFF118A80, 0xFF073541);
            int save = canvas.save();
            // The launcher icon's 108 grid, cropped to its visible middle 72.
            canvas.scale(48 / 72f, 48 / 72f);
            canvas.translate(-18, -18);
            path.reset();
            float[] z = { 34,35, 74,35, 74,42, 47,64, 74,64, 74,73, 34,73, 34,65, 61,44, 34,44 };
            path.moveTo(z[0], z[1]);
            for (int i = 2; i < z.length; i += 2) path.lineTo(z[i], z[i + 1]);
            path.close();
            paint.setColor(Color.WHITE);
            canvas.drawPath(path, paint);
            paint.setColor(0xFF68FFE0);
            canvas.drawRect(34, 49, 42, 56, paint);
            canvas.drawRect(66, 52, 74, 59, paint);
            canvas.drawRect(47, 78, 61, 81, paint);
            canvas.restoreToCount(save);
        }

        private void book(Canvas canvas) {
            tile(canvas, 0xFF0A8272, 0xFF00524B);
            canvas.translate(24, 23.5f);
            openBook(canvas, paint, path, 17f, 0xFFFDF8EE, 0xFFD9CDB8);
        }
    }

    private static void sparkle(Canvas canvas, Paint paint, Path path, float x, float y, float r) {
        float in = r * .2f;
        path.reset();
        path.moveTo(x, y - r);
        path.quadTo(x + in, y - in, x + r, y);
        path.quadTo(x + in, y + in, x, y + r);
        path.quadTo(x - in, y + in, x - r, y);
        path.quadTo(x - in, y - in, x, y - r);
        path.close();
        paint.setColor(0xFFFFC83D);
        canvas.drawPath(path, paint);
    }

    /** ZenBook's open book, centred on the origin; {@code half} is the width of one page. */
    private static void openBook(Canvas canvas, Paint paint, Path path, float half, int page, int edge) {
        float u = half / 17f;
        for (int side = -1; side <= 1; side += 2) {
            for (int sheet = 2; sheet >= 0; sheet--) {
                float drop = sheet * 1.9f * u;
                path.reset();
                path.moveTo(0, -6.5f * u);
                path.cubicTo(side * 4 * u, -9.5f * u, side * 9 * u, -11.5f * u, side * 14 * u, -12 * u);
                path.quadTo(side * half, -12 * u, side * half, -9 * u);
                path.lineTo(side * half, 6 * u + drop);
                path.quadTo(side * half, 8.6f * u + drop, side * 14 * u, 8.6f * u + drop);
                path.cubicTo(side * 8 * u, 8.4f * u + drop, side * 3 * u, 9.6f * u + drop * .5f, 0, 12.5f * u);
                path.close();
                paint.setColor(sheet == 0 ? page : mix(page, edge, sheet * .5f));
                canvas.drawPath(path, paint);
            }
        }
        path.reset();
        path.moveTo(-1.3f * u, 11 * u);
        path.lineTo(1.3f * u, 11 * u);
        path.lineTo(1.3f * u, 16.6f * u);
        path.lineTo(0, 15.2f * u);
        path.lineTo(-1.3f * u, 16.6f * u);
        path.close();
        paint.setColor(0xFFD9B469);
        canvas.drawPath(path, paint);
        canvas.drawRoundRect(-.65f * u, -7 * u, .65f * u, 12.6f * u, .5f * u, .5f * u, paint);
    }

    /** Scene beside the words: two phones in step, a key sending its word up, an open book, or a call being recorded. */
    static final class Art extends Sketch {
        private static final float[] VOICE = { 5, 11, 7, 17, 23, 13, 19, 9, 15, 6 };
        private static final String[] ROWS = { "wertyu", "sdfghj", "zxcvb" };
        private final int app;
        private final boolean dark;

        Art(int app, boolean dark) {
            this.app = app;
            this.dark = dark;
        }

        @Override public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.isEmpty()) return;
            int save = canvas.save();
            canvas.clipRect(b);
            float s = Math.min(b.width() / 120f, b.height() / 136f);
            canvas.translate(b.exactCenterX(), b.exactCenterY());
            canvas.scale(s, s);
            if (app == DUO) phones(canvas);
            else if (app == BOARD) keys(canvas);
            else if (app == ZEN) talk(canvas);
            else reading(canvas);
            canvas.restoreToCount(save);
        }

        private void phones(Canvas canvas) {
            phone(canvas, -22, 8, -9, .9f, 0xFFC9DEFF);
            phone(canvas, 20, 12, 7, 1f, Color.WHITE);
        }

        private void phone(Canvas canvas, float x, float y, float turn, float size, int body) {
            int save = canvas.save();
            canvas.translate(x, y);
            canvas.rotate(turn);
            canvas.scale(size, size);
            box(canvas, -25, -43, 25, 47, 9.5f, 0x26001A4D);
            box(canvas, -25, -46, 25, 44, 9.5f, 0xFF0A1F44);
            box(canvas, -22.4f, -43.4f, 22.4f, 41.4f, 7, body);
            int mine = 0xFF1677FF, theirs = mix(body, 0xFF0050D0, .16f);
            box(canvas, -18, -33, 6, -23, 5, theirs);
            box(canvas, -4, -19, 18, -9, 5, mine);
            box(canvas, -18, -5, 10, 5, 5, theirs);
            box(canvas, -10, 9, 18, 19, 5, mine);
            box(canvas, -18, 28, 18, 36, 4, mix(body, 0xFF0050D0, .09f));
            canvas.restoreToCount(save);
        }

        private void keys(Canvas canvas) {
            canvas.rotate(-7);
            paint.setTextAlign(Paint.Align.CENTER);
            float w = 21, gap = 4, h = 24;
            for (int row = 0; row < ROWS.length; row++) {
                float left = -56 + row * 7, top = -23 + row * (h + gap);
                for (int i = 0; i < ROWS[row].length(); i++) {
                    float x = left + i * (w + gap);
                    boolean live = row == 1 && i == 1;
                    box(canvas, x, top + 2, x + w, top + h + 2, 6, 0x33001E24);
                    box(canvas, x, top, x + w, top + h, 6, live ? 0xFF68FFE0 : 0xFF2B8C86);
                    paint.setColor(live ? 0xFF06403F : 0xFFE9FFFB);
                    paint.setTypeface(Typeface.DEFAULT_BOLD);
                    paint.setTextSize(12);
                    canvas.drawText(ROWS[row], i, i + 1, x + w / 2, top + 16.5f, paint);
                }
            }
            // The word leaving the lit key.
            float x = -49 + w + gap + w / 2;
            path.reset();
            path.moveTo(x - 9, 7);
            path.lineTo(x + 9, 7);
            path.lineTo(x + 17, -32);
            path.lineTo(x - 17, -32);
            path.close();
            paint.setShader(new LinearGradient(0, 7, 0, -32, 0x8C68FFE0, 0x1A68FFE0, Shader.TileMode.CLAMP));
            canvas.drawPath(path, paint);
            paint.setShader(null);
            box(canvas, x - 25, -57, x + 25, -32, 12.5f, Color.WHITE);
            paint.setColor(0xFF075A53);
            paint.setTextSize(14);
            canvas.drawText("được", x, -39.7f, paint);
        }

        private void talk(Canvas canvas) {
            canvas.translate(-1, 7);
            canvas.scale(.92f, .92f);
            canvas.rotate(-5);
            // The call being recorded.
            box(canvas, -54, -35, 46, 5, 13, 0x33100848);
            box(canvas, -54, -38, 46, 2, 13, mix(0xFF6A56F0, 0xFFFFFFFF, dark ? .16f : .26f));
            paint.setColor(0xFFFF5A6E);
            canvas.drawCircle(-41, -18, 5.5f, paint);
            for (int i = 0; i < VOICE.length; i++) {
                float x = -28 + i * 6.8f, half = VOICE[i] / 2;
                box(canvas, x, -18 - half, x + 3.4f, -18 + half, 1.7f, i < 7 ? Color.WHITE : 0x73FFFFFF);
            }
            // The message its sender took back, still readable.
            box(canvas, -34, 17, 54, 53, 13, 0x33100848);
            path.reset();
            path.moveTo(47, 40);
            path.quadTo(47, 52, 53, 57);
            path.quadTo(41, 57, 34, 49);
            path.close();
            paint.setColor(Color.WHITE);
            canvas.drawPath(path, paint);
            box(canvas, -34, 14, 54, 50, 13, Color.WHITE);
            box(canvas, -24, 22.5f, 38, 27.5f, 2.5f, 0xFF5F4AEC);
            paint.setColor(0xFF6A6590);
            paint.setTextAlign(Paint.Align.LEFT);
            paint.setTypeface(Typeface.DEFAULT_BOLD);
            paint.setTextSize(11);
            canvas.drawText("Đã thu hồi", -24, 42, paint);
            sparkle(canvas, paint, path, -35, 14, 9);
        }

        private void reading(Canvas canvas) {
            canvas.translate(-2, 6);
            paint.setColor(dark ? 0x40000000 : 0x1F6B4E1E);
            canvas.drawOval(-52, 32, 52, 46, paint);
            canvas.rotate(-5);
            openBook(canvas, paint, path, 52, dark ? 0xFFF4ECDD : 0xFFFFFDF8, dark ? 0xFFB9A988 : 0xFFC9B48D);
            // Left page: a picture. Right page: lines of text.
            int save = canvas.save();
            path.reset();
            path.moveTo(-43, -25);
            path.cubicTo(-31, -25, -19, -20, -9, -14);
            path.lineTo(-9, 20);
            path.cubicTo(-20, 15, -31, 14, -43, 15);
            path.close();
            paint.setColor(0xFF1F6B57);
            canvas.drawPath(path, paint);
            canvas.clipPath(path);
            paint.setColor(0xFFF0C873);
            canvas.drawCircle(-22, -7, 6, paint);
            path.reset();
            path.moveTo(-46, 8);
            path.lineTo(-34, -4);
            path.lineTo(-24, 8);
            path.lineTo(-17, 2);
            path.lineTo(-4, 16);
            path.lineTo(-4, 26);
            path.lineTo(-46, 26);
            path.close();
            paint.setColor(0xFF123F35);
            canvas.drawPath(path, paint);
            canvas.restoreToCount(save);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2.4f);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setColor(0xFFB7AA92);
            for (int i = 0; i < 5; i++) {
                float y = -12 + i * 7.6f, end = i == 4 ? 27 : 43;
                path.reset();
                path.moveTo(10, y);
                path.quadTo(22, y - 8, end, y - (end > 30 ? 10.5f : 8.6f));
                canvas.drawPath(path, paint);
            }
            paint.setStyle(Paint.Style.FILL);
        }
    }
}
