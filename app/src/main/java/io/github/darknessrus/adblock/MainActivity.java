package io.github.darknessrus.adblock;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

/** Info screen; checks GitHub Releases for a newer APK. Installation is always confirmed by the user. */
public final class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(48, 96, 48, 48);
        TextView text = new TextView(this);
        text.setText("Версия " + BuildConfig.VERSION_NAME
                + "\n\nВключите модуль в Vector, отметьте приложения и перезапустите их."
                + "\nСписки рекламных доменов обновляются сами раз в сутки.\n\nПроверяю обновление…");
        Button open = new Button(this);
        open.setText("Открыть страницу обновления");
        open.setEnabled(false);
        box.addView(text);
        box.addView(open);
        setContentView(box);

        new Thread(() -> {
            String message;
            String page = null;
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(
                        "https://api.github.com/repos/" + BuildConfig.REPO + "/releases/latest").openConnection();
                c.setConnectTimeout(15_000);
                c.setReadTimeout(15_000);
                try (InputStream in = c.getInputStream();
                     Scanner s = new Scanner(in, StandardCharsets.UTF_8.name()).useDelimiter("\\A")) {
                    int latest = Integer.parseInt(new JSONObject(s.next()).getString("tag_name").substring(1));
                    if (latest > BuildConfig.VERSION_CODE) {
                        page = "https://github.com/" + BuildConfig.REPO + "/releases/latest";
                        message = "Есть новая версия: 1." + latest;
                    } else {
                        message = "У вас последняя версия.";
                    }
                }
            } catch (Exception e) {
                message = "Не удалось проверить обновление.";
            }
            String result = message, url = page;
            runOnUiThread(() -> {
                text.setText(text.getText().toString().replace("Проверяю обновление…", result));
                if (url != null) {
                    open.setEnabled(true);
                    open.setOnClickListener(v -> startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))));
                }
            });
        }).start();
    }
}
