package com.suno.bitmapfix;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

public final class MainActivity extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_VERTICAL);
        root.setPadding(48, 48, 48, 48);
        TextView title = new TextView(this);
        title.setText("BitmapFix 1.1.3");
        title.setTextSize(24);
        root.addView(title);
        TextView info = new TextView(this);
        info.setTextSize(16);
        info.setText("\nИсправляет передачу Bitmap в MediaMetadata.Builder.\n\n"
                + "Приложения автоматически НЕ добавляются.\n"
                + "Откройте Vector → BitmapFix → Scope и вручную отметьте только нужные приложения.\n\n"
                + "После изменения списка полностью перезапустите выбранные приложения.");
        root.addView(info);
        setContentView(root);
    }
}
