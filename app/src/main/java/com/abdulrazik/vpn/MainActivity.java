package com.abdulrazik.vpn;

import android.app.Activity;
import android.app.AlertDialog;
import android.net.VpnService;
import android.net.Uri;
import android.content.Intent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Build;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.net.URLDecoder;
import java.util.ArrayList;


public class MainActivity extends Activity {

    private static final int VPN_REQUEST_CODE = 100;
    private TextView status;
    private TextView powerButton;
    private boolean vpnConnected = false;
    private boolean vpnConnecting = false;
    private boolean checkingServers = false;

    private final BroadcastReceiver vpnStatusReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (!com.abdulrazik.vpn.VpnService.ACTION_STATUS.equals(intent.getAction())) return;

            vpnConnected = intent.getBooleanExtra(
                com.abdulrazik.vpn.VpnService.EXTRA_CONNECTED, false
            );

            String message = intent.getStringExtra(
                com.abdulrazik.vpn.VpnService.EXTRA_MESSAGE
            );

            vpnConnecting = message != null && message.contains("در حال اتصال");
            status.setText(message == null ? "وضعیت نامشخص" : message);
            updatePowerButton();
        }
    };

    private Spinner countries;
    private SharedPreferences prefs;
    private final ArrayList<String> serverUris = new ArrayList<>();
    private final ArrayList<String> serverNames = new ArrayList<>();

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable gradient(int color1, int color2, int radius) {
        GradientDrawable shape = new GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            new int[]{color1, color2}
        );
        shape.setCornerRadius(dp(radius));
        return shape;
    }

    private TextView text(String value, int size, int color) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("abdulrazik_servers", MODE_PRIVATE);
        loadServers();
        showHomeScreen();
    }

    private void showHomeScreen() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(dp(24), dp(15), dp(24), dp(20));
        root.setBackgroundColor(Color.rgb(248, 251, 249));

        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);

        TextView menu = text("☰", 28, Color.rgb(35, 85, 65));
        menu.setGravity(Gravity.CENTER);
        toolbar.addView(menu, new LinearLayout.LayoutParams(dp(55), dp(55)));
        menu.setOnClickListener(v -> showSettings());

        TextView brand = text("ABDULRAZIK VPN", 20, Color.rgb(30, 85, 60));
        brand.setTypeface(null, Typeface.BOLD);
        toolbar.addView(brand, new LinearLayout.LayoutParams(0, dp(55), 1));

        root.addView(toolbar);

        TextView subtitle = text("اتصال سریع و امن", 16, Color.rgb(115, 140, 125));
        root.addView(subtitle, new LinearLayout.LayoutParams(-1, dp(65)));

        View spaceTop = new View(this);
        root.addView(spaceTop, new LinearLayout.LayoutParams(1, 0, 1));

        powerButton = text("⏻\nاتصال", 27, Color.WHITE);
        powerButton.setTypeface(null, Typeface.BOLD);
        powerButton.setBackground(gradient(
            Color.rgb(65, 190, 125),
            Color.rgb(35, 150, 95),
            200
        ));
        LinearLayout.LayoutParams powerParams =
            new LinearLayout.LayoutParams(dp(190), dp(190));
        powerParams.gravity = Gravity.CENTER;
        root.addView(powerButton, powerParams);
        powerButton.setOnClickListener(v -> toggleVpn());

        status = text("متصل نیست", 18, Color.rgb(75, 105, 85));
        LinearLayout.LayoutParams statusParams =
            new LinearLayout.LayoutParams(-1, dp(75));
        statusParams.topMargin = dp(15);
        root.addView(status, statusParams);

        TextView hint = text("برای اتصال، دکمه را لمس کنید", 14, Color.rgb(135, 155, 140));
        root.addView(hint, new LinearLayout.LayoutParams(-1, dp(45)));

        View spaceBottom = new View(this);
        root.addView(spaceBottom, new LinearLayout.LayoutParams(1, 0, 1));

        TextView footer = text("ABDULRAZIK VPN", 12, Color.rgb(150, 170, 155));
        root.addView(footer, new LinearLayout.LayoutParams(-1, dp(35)));

        setContentView(root);
        updatePowerButton();
    }

    private void showSettings() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        page.setPadding(dp(22), dp(18), dp(22), dp(20));
        page.setBackgroundColor(Color.rgb(248, 251, 249));

        TextView back = text("‹     تنظیمات", 22, Color.rgb(35, 85, 65));
        back.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        back.setTypeface(null, Typeface.BOLD);
        page.addView(back, new LinearLayout.LayoutParams(-1, dp(65)));
        back.setOnClickListener(v -> showHomeScreen());

        TextView heading = text("تنظیمات برنامه", 21, Color.rgb(35, 85, 65));
        heading.setTypeface(null, Typeface.BOLD);
        page.addView(heading, new LinearLayout.LayoutParams(-1, dp(75)));

        addSettingsItem(page, "گزارش عیب‌یابی", "مشاهده وضعیت و خطاهای اتصال",
            this::showDiagnostics);

        addSettingsItem(page, "تنظیمات عمومی", "تنظیمات برنامه",
            () -> new AlertDialog.Builder(this)
                .setTitle("تنظیمات عمومی")
                .setMessage("تنظیمات بیشتر در نسخه‌های بعدی اضافه می‌شود.")
                .setPositiveButton("بستن", null).show());

        addSettingsItem(page, "پشتیبانی", "ارتباط با پشتیبانی",
            () -> new AlertDialog.Builder(this)
                .setTitle("پشتیبانی")
                .setMessage("ABDULRAZIK VPN")
                .setPositiveButton("بستن", null).show());

        addSettingsItem(page, "درباره برنامه", "اطلاعات ABDULRAZIK VPN",
            () -> new AlertDialog.Builder(this)
                .setTitle("درباره برنامه")
                .setMessage("ABDULRAZIK VPN\nنسخه آزمایشی")
                .setPositiveButton("بستن", null).show());

        setContentView(page);
    }

    private void addSettingsItem(LinearLayout page, String title,
                                 String description, Runnable action) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER_VERTICAL);
        item.setPadding(dp(16), dp(8), dp(16), dp(8));
        item.setBackground(gradient(
            Color.WHITE, Color.rgb(239, 247, 241), 18
        ));

        TextView name = text(title, 17, Color.rgb(35, 85, 65));
        name.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        name.setTypeface(null, Typeface.BOLD);
        item.addView(name, new LinearLayout.LayoutParams(-1, dp(32)));

        TextView detail = text(description, 13, Color.rgb(120, 145, 128));
        detail.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        item.addView(detail, new LinearLayout.LayoutParams(-1, dp(28)));

        LinearLayout.LayoutParams params =
            new LinearLayout.LayoutParams(-1, dp(82));
        params.bottomMargin = dp(12);
        page.addView(item, params);
        item.setOnClickListener(v -> action.run());
    }

    private void showDiagnostics() {
        File file = new File(getExternalFilesDir(null), "vpn-diagnostic.txt");
        StringBuilder report = new StringBuilder();

        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) {
                report.append(line).append("\n");
            }
        } catch (Exception e) {
            report.append("گزارش هنوز ساخته نشده یا قابل خواندن نیست.\n");
            report.append(e.getMessage());
        }

        new AlertDialog.Builder(this)
            .setTitle("گزارش عیب‌یابی VPN")
            .setMessage(report.toString())
            .setPositiveButton("بستن", null)
            .setNeutralButton("کپی گزارش", (dialog, which) -> {
                android.content.ClipboardManager clipboard =
                    (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                clipboard.setPrimaryClip(
                    android.content.ClipData.newPlainText("VPN diagnostics", report.toString())
                );
                Toast.makeText(this, "گزارش کپی شد", Toast.LENGTH_SHORT).show();
            })
            .show();
    }

    private void loadServers() {
        serverUris.clear();
        serverNames.clear();

        int count = prefs.getInt("count", 0);

        for (int i = 0; i < count; i++) {
            String uri = prefs.getString("server_" + i, null);
            if (uri != null && uri.startsWith("vless://")) {
                serverUris.add(uri);
                serverNames.add(getServerName(uri));
            }
        }
    }

    private String getServerName(String link) {
        try {
            Uri uri = Uri.parse(link);
            String name = uri.getFragment();

            if (name != null && !name.isEmpty()) {
                name = URLDecoder.decode(name, "UTF-8");
                return name;
            }

            return uri.getHost() == null ? "سرور VLESS" : uri.getHost();
        } catch (Exception e) {
            return "سرور VLESS";
        }
    }

    private void refreshServerList() {
        ArrayList<String> items = new ArrayList<>();

        if (serverNames.isEmpty()) {
            items.add("هنوز سروری اضافه نشده");
        } else {
            items.addAll(serverNames);
        }

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
            this,
            android.R.layout.simple_spinner_item,
            items
        );

        adapter.setDropDownViewResource(
            android.R.layout.simple_spinner_dropdown_item
        );

        countries.setAdapter(adapter);

        countries.setOnItemSelectedListener(
            new AdapterView.OnItemSelectedListener() {
                @Override
                public void onItemSelected(
                        AdapterView<?> parent, View view,
                        int position, long id) {
                    if (position < serverUris.size()) {
                        prefs.edit().putInt("selected", position).apply();
                    }
                }

                @Override
                public void onNothingSelected(AdapterView<?> parent) {
                }
            }
        );

        int selected = prefs.getInt("selected", 0);
        if (selected >= 0 && selected < items.size()) {
            countries.setSelection(selected);
        }
    }

    private void showAddServerDialog() {
        EditText input = new EditText(this);
        input.setSingleLine(false);
        input.setMinLines(2);
        input.setTextColor(Color.BLACK);
        input.setHint("لینک VLESS را اینجا وارد کنید");
        input.setPadding(dp(12), dp(12), dp(12), dp(12));

        new AlertDialog.Builder(this)
            .setTitle("افزودن سرور VLESS")
            .setMessage("لینک کامل سرور VLESS را وارد کنید:")
            .setView(input)
            .setNegativeButton("لغو", null)
            .setPositiveButton("ذخیره", (dialog, which) -> {
                String link = input.getText().toString().trim();

                if (!link.startsWith("vless://")) {
                    Toast.makeText(this,
                        "لینک VLESS نامعتبر است", Toast.LENGTH_LONG).show();
                    return;
                }

                Uri parsed = Uri.parse(link);
                if (parsed.getHost() == null || parsed.getUserInfo() == null) {
                    Toast.makeText(this,
                        "لینک سرور ناقص است", Toast.LENGTH_LONG).show();
                    return;
                }

                for (String saved : serverUris) {
                    if (saved.equals(link)) {
                        Toast.makeText(this,
                            "این سرور قبلاً ذخیره شده است", Toast.LENGTH_SHORT).show();
                        return;
                    }
                }

                serverUris.add(link);
                serverNames.add(getServerName(link));

                SharedPreferences.Editor editor = prefs.edit();
                editor.putInt("count", serverUris.size());

                for (int i = 0; i < serverUris.size(); i++) {
                    editor.putString("server_" + i, serverUris.get(i));
                }

                editor.putInt("selected", serverUris.size() - 1);
                editor.apply();

                refreshServerList();

                Toast.makeText(this,
                    "سرور در گوشی ذخیره شد", Toast.LENGTH_LONG).show();
            })
            .show();
    }



    private void fetchServersAutomatically(Button button) {
        button.setEnabled(false);
        button.setText("در حال دریافت سرورها...");
        status.setText("وضعیت: در حال دریافت فهرست سرورها...");

        new Thread(() -> {
            try {
                ArrayList<String> fetched = ServerFeed.fetchRealityServers();

                runOnUiThread(() -> {
                    int added = 0;
                    int firstNewIndex = -1;

                    for (String link : fetched) {
                        if (!serverUris.contains(link)) {
                            if (firstNewIndex < 0) {
                                firstNewIndex = serverUris.size();
                            }
                            serverUris.add(link);
                            serverNames.add(getServerName(link));
                            added++;
                        }
                    }

                    if (added > 0) {
                        SharedPreferences.Editor editor = prefs.edit();
                        editor.putInt("count", serverUris.size());

                        for (int i = 0; i < serverUris.size(); i++) {
                            editor.putString("server_" + i, serverUris.get(i));
                        }

                        editor.putInt("selected", firstNewIndex);
                        editor.apply();
                    }

                    refreshServerList();
                    button.setEnabled(true);
                    button.setText("دریافت خودکار سرورها");

                    status.setText("تعداد سرورهای موجود: " + serverUris.size());

                    Toast.makeText(
                        this,
                        added > 0
                            ? added + " سرور جدید دریافت و ذخیره شد"
                            : "سرور جدیدی پیدا نشد؛ سرورها قبلاً ذخیره شده‌اند",
                        Toast.LENGTH_LONG
                    ).show();
                });

            } catch (Exception e) {
                runOnUiThread(() -> {
                    button.setEnabled(true);
                    button.setText("دریافت خودکار سرورها");
                    status.setText("دریافت سرورها ناموفق بود");
                    Toast.makeText(
                        this,
                        "خطا: " + e.getMessage(),
                        Toast.LENGTH_LONG
                    ).show();
                });
            }
        }).start();
    }

    private void updatePowerButton() {
        if (vpnConnected) {
            powerButton.setText("⏻\nقطع اتصال");
            powerButton.setBackground(gradient(
                Color.rgb(220, 65, 75),
                Color.rgb(165, 35, 55),
                200
            ));
        } else if (checkingServers) {
            powerButton.setText("⏳\nبررسی پینگ");
        } else if (vpnConnecting) {
            powerButton.setText("⏳\nدر حال اتصال");
        } else {
            powerButton.setText("⏻\nاتصال");
            powerButton.setBackground(gradient(
                Color.rgb(65, 190, 125),
                Color.rgb(35, 150, 95),
                200
            ));
        }
    }

    private void toggleVpn() {
        if (checkingServers) {
            checkingServers = false;
            status.setText("بررسی سرورها لغو شد");
            updatePowerButton();
            return;
        }

        if (vpnConnected || vpnConnecting) {
            Intent stopIntent = new Intent(this, com.abdulrazik.vpn.VpnService.class);
            stopIntent.setAction(com.abdulrazik.vpn.VpnService.ACTION_STOP);
            startService(stopIntent);
            vpnConnected = false;
            vpnConnecting = false;
            status.setText("وضعیت: در حال قطع اتصال...");
            updatePowerButton();
        } else {
            requestVpnPermission();
        }
    }

    private void requestVpnPermission() {
        if (checkingServers || vpnConnecting || vpnConnected) {
            return;
        }

        status.setText("در حال دریافت و بررسی پینگ سرورها...");
        fetchServersForConnection();
    }

    private void fetchServersForConnection() {
        checkingServers = true;
        updatePowerButton();

        new Thread(() -> {
            try {
                ArrayList<String> fetched = ServerFeed.fetchRealityServers();

                runOnUiThread(() -> {
                    if (!checkingServers) {
                        return;
                    }

                    if (fetched == null || fetched.isEmpty()) {
                        checkingServers = false;
                        status.setText("سروری دریافت نشد");
                        updatePowerButton();
                        Toast.makeText(this,
                            "دریافت سرورها ناموفق بود", Toast.LENGTH_LONG).show();
                        return;
                    }

                    serverUris.clear();
                    serverNames.clear();

                    for (String link : fetched) {
                        if (link != null && link.startsWith("vless://")
                                && !serverUris.contains(link)) {
                            serverUris.add(link);
                            serverNames.add(getServerName(link));
                        }
                    }

                    if (serverUris.isEmpty()) {
                        checkingServers = false;
                        status.setText("سرور معتبری پیدا نشد");
                        updatePowerButton();
                        return;
                    }

                    SharedPreferences.Editor editor = prefs.edit();
                    editor.putInt("count", serverUris.size());
                    for (int i = 0; i < serverUris.size(); i++) {
                        editor.putString("server_" + i, serverUris.get(i));
                    }
                    editor.putInt("selected", 0);
                    editor.apply();

                    checkingServers = false;
                    vpnConnecting = true;
                    status.setText("سرورها بررسی شدند؛ در حال آماده‌سازی اتصال...");
                    updatePowerButton();
                    askVpnPermission();
                });

            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (!checkingServers) {
                        return;
                    }

                    checkingServers = false;
                    status.setText("دریافت سرورها ناموفق بود");
                    updatePowerButton();
                    Toast.makeText(this,
                        "خطا: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    private void askVpnPermission() {
        Intent permissionIntent = android.net.VpnService.prepare(this);

        if (permissionIntent != null) {
            startActivityForResult(permissionIntent, VPN_REQUEST_CODE);
        } else {
            startVpnService();
        }
    }

    private void startVpnService() {
        int selected = prefs.getInt("selected", 0);

        if (selected < 0 || selected >= serverUris.size()) {
            selected = 0;
        }

        if (serverUris.isEmpty()) {
            vpnConnecting = false;
            status.setText("سروری برای اتصال موجود نیست");
            updatePowerButton();
            return;
        }

        Intent serviceIntent = new Intent(this, com.abdulrazik.vpn.VpnService.class);
        serviceIntent.putExtra(
            com.abdulrazik.vpn.VpnService.EXTRA_SERVER_URI,
            serverUris.get(selected)
        );

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(serviceIntent);
            } else {
                startService(serviceIntent);
            }

            status.setText("در حال اتصال...");
            vpnConnecting = true;
            updatePowerButton();

        } catch (Exception e) {
            vpnConnecting = false;
            status.setText("اجرای سرویس VPN ممکن نشد");
            updatePowerButton();
            Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();

        IntentFilter filter = new IntentFilter(
            com.abdulrazik.vpn.VpnService.ACTION_STATUS
        );

        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(vpnStatusReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(vpnStatusReceiver, filter);
        }
    }

    @Override
    protected void onPause() {
        try {
            unregisterReceiver(vpnStatusReceiver);
        } catch (Exception ignored) {
        }
        super.onPause();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == VPN_REQUEST_CODE) {
            if (resultCode == RESULT_OK) {
                startVpnService();
            } else {
                vpnConnecting = false;
                status.setText("اجازه اتصال VPN داده نشد");
                updatePowerButton();
            }
        }
    }
}
