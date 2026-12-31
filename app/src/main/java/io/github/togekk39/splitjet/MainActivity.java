package io.github.togekk39.splitjet;

import android.app.Activity;
import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.format.Formatter;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.net.URL;
import java.util.Objects;

public class MainActivity extends Activity {
    private Transfer current;
    private Button start, cancel;
    private TextView status;
    private ProgressBar bar;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        ScrollView scroll = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int p = (int)(24 * getResources().getDisplayMetrics().density);
        scroll.setOnApplyWindowInsetsListener((view, insets) -> {
            view.setPadding(p + insets.getSystemWindowInsetLeft(), p + insets.getSystemWindowInsetTop(),
                p + insets.getSystemWindowInsetRight(), p + insets.getSystemWindowInsetBottom());
            return insets;
        });
        scroll.addView(body);
        setContentView(scroll);
        TextView title = new TextView(this);
        title.setText("SplitJet");
        title.setTextSize(34);
        title.setTextColor(0xff005c58);
        body.addView(title);
        EditText link = new EditText(this);
        link.setHint("https://");
        link.setSingleLine();
        if (Intent.ACTION_SEND.equals(getIntent().getAction()))
            link.setText(getIntent().getStringExtra(Intent.EXTRA_TEXT));
        body.addView(link);
        Spinner count = new Spinner(this);
        count.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item,
            new String[]{"1 條連線", "2 條連線", "4 條連線", "8 條連線"}));
        count.setSelection(2);
        body.addView(count);
        start = new Button(this);
        start.setText("下載到 Downloads");
        start.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff006962));
        start.setTextColor(0xffffffff);
        body.addView(start);
        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        body.addView(bar);
        status = new TextView(this);
        status.setTextSize(16);
        body.addView(status);
        cancel = new Button(this);
        cancel.setText("取消下載");
        cancel.setEnabled(false);
        body.addView(cancel);
        cancel.setOnClickListener(v -> {
            if (current != null) current.cancelled = true;
            cancel.setEnabled(false);
        });
        start.setOnClickListener(v -> {
            try {
                URL url = new URL(link.getText().toString().trim());
                if (!url.getProtocol().equals("https") || url.getHost().isEmpty()) throw new IOException();
                Transfer job = new Transfer(url);
                current = job;
                start.setEnabled(false);
                cancel.setEnabled(true);
                int threads = 1 << count.getSelectedItemPosition();
                String name = Uri.parse(url.toString()).getLastPathSegment();
                String filename = name == null ? "download.bin" : name.replaceAll("[^\\p{L}\\p{N}._ -]", "_");
                update(job);
                new Thread(() -> runJob(job, threads, filename)).start();
            } catch (IOException e) { link.setError("請輸入完整的 HTTPS 下載網址"); }
        });
    }

    private void update(Transfer job) {
        if (current != job || isDestroyed()) return;
        long done = job.bytes.get();
        bar.setIndeterminate(job.size <= 0);
        if (job.size > 0) bar.setProgress((int)(100.0 * done / job.size));
        status.setText(job.cancelled ? "正在取消…" : job.connections + " 條連線 · " +
            Formatter.formatFileSize(this, done) +
            (job.size > 0 ? " / " + Formatter.formatFileSize(this, job.size) : ""));
        bar.postDelayed(() -> update(job), 300);
    }

    private void runJob(Transfer job, int threads, String name) {
        File temp = null;
        Uri pending = null;
        ContentResolver resolver = getContentResolver();
        String message;
        try {
            temp = File.createTempFile("jet", ".part", getCacheDir());
            job.download(temp, threads);
            if (job.cancelled) throw new InterruptedIOException();
            ContentValues values = new ContentValues();
            values.put(MediaStore.Downloads.DISPLAY_NAME, name);
            values.put(MediaStore.Downloads.IS_PENDING, 1);
            pending = Objects.requireNonNull(resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values));
            try (InputStream in = new FileInputStream(temp);
                 OutputStream out = Objects.requireNonNull(resolver.openOutputStream(pending))) {
                byte[] buffer = new byte[65536];
                int n;
                while ((n = in.read(buffer)) != -1) {
                    if (job.cancelled) throw new InterruptedIOException();
                    out.write(buffer, 0, n);
                }
            }
            values.clear();
            values.put(MediaStore.Downloads.IS_PENDING, 0);
            if (job.cancelled || resolver.update(pending, values, null, null) != 1) throw new IOException();
            pending = null;
            message = "已儲存到 Downloads · " + name;
        } catch (Exception e) {
            message = job.cancelled ? "已取消" : "下載失敗，請檢查網址、儲存空間或改用單一連線。";
        } finally {
            if (temp != null) temp.delete();
            if (pending != null) {
                try { resolver.delete(pending, null, null); } catch (RuntimeException ignored) {}
            }
        }
        String result = message;
        runOnUiThread(() -> {
            if (isDestroyed()) return;
            current = null;
            bar.setIndeterminate(false);
            bar.setProgress(result.startsWith("已儲存") ? 100 : 0);
            status.setText(result);
            start.setEnabled(true);
            cancel.setEnabled(false);
        });
    }

    @Override protected void onDestroy() {
        if (current != null) current.cancelled = true;
        super.onDestroy();
    }
}
