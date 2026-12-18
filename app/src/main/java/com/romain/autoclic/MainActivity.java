package com.romain.autoclic;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        SharedPreferences prefs = getSharedPreferences("cfg", MODE_PRIVATE);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 120, 48, 48);

        TextView info = new TextView(this);
        info.setTextSize(16);
        info.setText(
                "Mode d'emploi :\n\n"
                + "1. Appuie sur « Activer AutoClic » et active AutoClic dans la liste.\n"
                + "2. Un rond rouge et un bouton ▶ apparaissent à l'écran.\n"
                + "3. Ouvre Cookie Clicker, glisse le rond rouge sur le cookie.\n"
                + "4. Appuie sur ▶ pour lancer, ■ pour arrêter.\n"
                + "5. Pour tout faire disparaître, désactive AutoClic dans l'accessibilité.\n\n"
                + "Intervalle entre deux clics (en millisecondes, 10 = ~100 clics/s) :");
        layout.addView(info);

        EditText interval = new EditText(this);
        interval.setInputType(InputType.TYPE_CLASS_NUMBER);
        interval.setText(String.valueOf(prefs.getInt("interval", 10)));
        layout.addView(interval);

        Button save = new Button(this);
        save.setText("Enregistrer l'intervalle");
        save.setOnClickListener(v -> {
            int ms;
            try {
                ms = Integer.parseInt(interval.getText().toString().trim());
            } catch (NumberFormatException e) {
                ms = 10;
            }
            ms = Math.max(1, ms);
            prefs.edit().putInt("interval", ms).apply();
            interval.setText(String.valueOf(ms));
            Toast.makeText(this, "Intervalle : " + ms + " ms (au prochain ▶)", Toast.LENGTH_SHORT).show();
        });
        layout.addView(save);

        Button open = new Button(this);
        open.setText("Activer AutoClic (réglages d'accessibilité)");
        open.setOnClickListener(v ->
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        layout.addView(open);

        setContentView(layout);
    }
}
