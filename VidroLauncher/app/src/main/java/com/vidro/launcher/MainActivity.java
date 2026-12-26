package com.vidro.launcher;

import android.app.Activity;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {
    private GridLayout grid;
    private LinearLayout dock;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            getWindow().getAttributes().layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        LinearLayout root = column();
        root.setFitsSystemWindows(true);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF0B2A5B, 0xFF3D7BD9, 0xFFE8A0BF}));

        TextClock date = clock("EEEE, d 'de' MMMM", 18);
        date.setPadding(0, dp(24), 0, 0);
        root.addView(date);
        TextClock time = clock("HH:mm", 76);
        root.addView(time);
        // Segure o relogio para ajustar o vidro do dock
        time.setOnLongClickListener(v -> {
            SeekBar bar = new SeekBar(this);
            bar.setMax(220);
            bar.setProgress(prefs.getInt("vidro", 64));
            bar.setPadding(dp(24), dp(24), dp(24), dp(24));
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar s, int value, boolean user) {
                    tint(glass, value);
                    prefs.edit().putInt("vidro", value).apply();
                }
                @Override public void onStartTrackingTouch(SeekBar s) { }
                @Override public void onStopTrackingTouch(SeekBar s) { }
            });
            new android.app.AlertDialog.Builder(this)
                    .setTitle("Vidro: de transparente a fosco")
                    .setView(bar)
                    .setPositiveButton("Pronto", null)
                    .show();
            return true;
        });

        ScrollView scroll = new ScrollView(this);
        grid = new GridLayout(this);
        grid.setColumnCount(4);
        scroll.addView(grid);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        dock = new LinearLayout(this);
        dock.setPadding(0, dp(12), 0, dp(8));
        GradientDrawable glass = new GradientDrawable();
        glass.setStroke(dp(1), 0x99FFFFFF);
        glass.setCornerRadius(dp(36));
        SharedPreferences prefs = getPreferences(MODE_PRIVATE);
        int level = prefs.getInt("vidro", 64);
        tint(glass, level);
        dock.setBackground(glass);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.setMargins(dp(12), dp(8), dp(12), dp(12));
        root.addView(dock, p);
        // Barra propria: esconde a do Android apenas nas telas do launcher
        root.addView(new StatusView(this), 0, new LinearLayout.LayoutParams(-1, -2));
        setContentView(root);
        showLock();
    }

    @Override public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (focus) hideBar(getWindow());
    }

    @SuppressWarnings("deprecation")
    private void hideBar(Window w) {
        w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }

    // Cortina de entrada (visual apenas; a senha continua sendo a do Android)
    private void showLock() {
        android.app.Dialog lock = new android.app.Dialog(this,
                android.R.style.Theme_DeviceDefault_NoActionBar_Fullscreen);
        LinearLayout box = column();
        box.setGravity(Gravity.CENTER);
        box.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
                new int[]{0xFF06141F, 0xFF0F6B6B, 0xFF9ED9C3}));
        box.addView(clock("HH", 110));
        box.addView(clock("mm", 110));
        box.addView(clock("EEEE, d 'de' MMMM", 18));
        TextView hint = new TextView(this);
        hint.setText("Deslize para cima");
        hint.setTextColor(Color.WHITE);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, dp(80), 0, 0);
        box.addView(hint);
        final float[] start = new float[1];
        box.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN) start[0] = e.getRawY();
            if (e.getAction() == MotionEvent.ACTION_UP && start[0] - e.getRawY() > dp(80)) lock.dismiss();
            return true;
        });
        lock.setContentView(box);
        lock.show();
        hideBar(lock.getWindow());
    }

    private Set<String> folderApps() {
        return getPreferences(MODE_PRIVATE).getStringSet("pasta", new HashSet<>());
    }

    private void toggleFolder(String pkg) {
        Set<String> set = new HashSet<>(folderApps());
        if (!set.remove(pkg)) set.add(pkg);
        getPreferences(MODE_PRIVATE).edit().putStringSet("pasta", set).apply();
        loadApps();
    }

    private View folder(List<ResolveInfo> inside) {
        TextView f = new TextView(this);
        f.setText("Pasta (" + inside.size() + ")");
        f.setTextColor(Color.WHITE);
        f.setGravity(Gravity.CENTER);
        f.setPadding(0, dp(30), 0, dp(30));
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.argb(getPreferences(MODE_PRIVATE).getInt("vidro", 64), 255, 255, 255));
        g.setCornerRadius(dp(20));
        f.setBackground(g);
        f.setOnClickListener(v -> {
            GridLayout content = new GridLayout(this);
            content.setColumnCount(3);
            content.setBackgroundColor(0xFF24505A);
            for (ResolveInfo r : inside) {
                content.addView(icon(r, true), new ViewGroup.LayoutParams(dp(92), -2));
            }
            new android.app.AlertDialog.Builder(this).setTitle("Pasta").setView(content).show();
        });
        return f;
    }

    private void pickIcon(String pkg) {
        getPreferences(MODE_PRIVATE).edit().putString("escolhendo", pkg).apply();
        startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), 1);
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        if (request != 1 || result != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        String pkg = getPreferences(MODE_PRIVATE).getString("escolhendo", "");
        getPreferences(MODE_PRIVATE).edit().putString("icone:" + pkg, uri.toString()).apply();
        loadApps();
    }

    // Reduz a imagem para nao gastar memoria
    private Bitmap readImage(Uri uri) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            try (java.io.InputStream in = getContentResolver().openInputStream(uri)) {
                BitmapFactory.decodeStream(in, null, o);
            }
            o.inSampleSize = Math.max(1, Math.min(o.outWidth, o.outHeight) / dp(60));
            o.inJustDecodeBounds = false;
            try (java.io.InputStream in = getContentResolver().openInputStream(uri)) {
                return BitmapFactory.decodeStream(in, null, o);
            }
        } catch (Exception e) {
            return null; // imagem apagada: fica o icone do app
        }
    }

    private void tint(GradientDrawable glass, int alpha) {
        glass.setColor(Color.argb(alpha, 255, 255, 255));
    }

    @Override protected void onResume() {
        super.onResume();
        loadApps();
    }

    // Um launcher nao deve fechar com o botao voltar
    @Override public void onBackPressed() { }

    private void loadApps() {
        PackageManager pm = getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> apps = pm.queryIntentActivities(main, 0);
        apps.sort(new ResolveInfo.DisplayNameComparator(pm));

        List<String> favorites = new ArrayList<>();
        Intent[] defaults = {
            new Intent(Intent.ACTION_DIAL),
            new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
            new Intent(Intent.ACTION_VIEW, Uri.parse("https://google.com")),
            new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
        };
        for (Intent i : defaults) {
            ResolveInfo r = pm.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY);
            if (r != null) favorites.add(r.activityInfo.packageName);
        }

        grid.removeAllViews();
        dock.removeAllViews();
        int width = getResources().getDisplayMetrics().widthPixels;
        for (String fav : favorites) {
            for (ResolveInfo r : apps) {
                if (r.activityInfo.packageName.equals(fav)) {
                    dock.addView(icon(r, false), new LinearLayout.LayoutParams(0, -2, 1));
                    break;
                }
            }
        }
        Set<String> chosen = folderApps();
        List<ResolveInfo> inside = new ArrayList<>();
        for (ResolveInfo r : apps) {
            if (chosen.contains(r.activityInfo.packageName)) inside.add(r);
        }
        if (!inside.isEmpty()) grid.addView(folder(inside), new ViewGroup.LayoutParams(width / 4, -2));
        for (ResolveInfo r : apps) {
            if (r.activityInfo.packageName.equals(getPackageName())) continue;
            if (chosen.contains(r.activityInfo.packageName)) continue;
            grid.addView(icon(r, true), new ViewGroup.LayoutParams(width / 4, -2));
        }
    }

    private View icon(ResolveInfo r, boolean label) {
        PackageManager pm = getPackageManager();
        String pkg = r.activityInfo.packageName;
        LinearLayout box = column();
        box.setPadding(0, dp(label ? 10 : 0), 0, dp(label ? 10 : 4));

        ImageView image = new ImageView(this);
        image.setImageDrawable(r.loadIcon(pm));
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        String custom = getPreferences(MODE_PRIVATE).getString("icone:" + pkg, null);
        if (custom != null) {
            Bitmap bitmap = readImage(Uri.parse(custom));
            if (bitmap != null) image.setImageBitmap(bitmap);
        }
        image.setClipToOutline(true);
        image.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), v.getWidth() * 0.28f);
            }
        });
        box.addView(image, new LinearLayout.LayoutParams(dp(60), dp(60)));

        if (label) {
            TextView name = new TextView(this);
            name.setText(r.loadLabel(pm));
            name.setTextColor(Color.WHITE);
            name.setTextSize(12);
            name.setSingleLine();
            name.setGravity(Gravity.CENTER);
            name.setShadowLayer(4, 0, 1, 0x88000000);
            name.setPadding(dp(4), dp(4), dp(4), 0);
            box.addView(name);
        }
        box.setOnClickListener(v -> startActivity(new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setClassName(pkg, r.activityInfo.name)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)));
        box.setOnLongClickListener(v -> {
            new android.app.AlertDialog.Builder(this)
                    .setItems(new String[]{"Colocar ou tirar da pasta", "Informações do app",
                            "Trocar ícone pela galeria", "Voltar ao ícone do app"}, (d, which) -> {
                        if (which == 0) toggleFolder(pkg);
                        else if (which == 1) startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:" + pkg)));
                        else if (which == 2) pickIcon(pkg);
                        else {
                            getPreferences(MODE_PRIVATE).edit().remove("icone:" + pkg).apply();
                            loadApps();
                        }
                    }).show();
            return true;
        });
        return box;
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER_HORIZONTAL);
        return l;
    }

    private TextClock clock(String format, int size) {
        TextClock c = new TextClock(this);
        c.setFormat12Hour(format);
        c.setFormat24Hour(format);
        c.setTextSize(size);
        c.setTextColor(Color.WHITE);
        c.setGravity(Gravity.CENTER);
        return c;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
