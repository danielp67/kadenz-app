package fr.accentweb.kadenz.ui;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import fr.accentweb.kadenz.R;


/** Écran d'accueil (DA : JOUER / PARTIE PRIVÉE / ENTRAÎNEMENT). */
public class MainActivity extends AppCompatActivity {

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        findViewById(R.id.btnPlay).setOnClickListener(v -> showOnlineSoon());
        findViewById(R.id.btnPrivate).setOnClickListener(v -> showOnlineSoon());
        findViewById(R.id.btnTraining).setOnClickListener(v ->
                startActivity(new Intent(this, GameActivity.class)));
    }

    /** Le multijoueur en ligne arrive en Phase 4 (Firebase) : on le dit franchement plutôt que de le simuler. */
    private void showOnlineSoon() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.online_soon_title)
                .setMessage(R.string.online_soon_message)
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }
}
