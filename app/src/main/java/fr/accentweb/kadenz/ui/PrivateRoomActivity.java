package fr.accentweb.kadenz.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import fr.accentweb.kadenz.R;
import fr.accentweb.kadenz.online.OnlineApi;
import fr.accentweb.kadenz.online.OnlineSession;
import fr.accentweb.kadenz.online.Profile;

import java.util.Map;

/** Partie entre amis : créer une room (code à partager) ou en rejoindre une avec un code. */
public class PrivateRoomActivity extends AppCompatActivity {

    private Button createButton, joinButton;
    private EditText codeInput;
    private TextView statusText;
    private boolean busy = true;      // tant que la connexion n'est pas prête

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_private_room);
        Fonts.apply(findViewById(android.R.id.content));

        createButton = findViewById(R.id.btnCreate);
        joinButton = findViewById(R.id.btnJoin);
        codeInput = findViewById(R.id.etCode);
        statusText = findViewById(R.id.tvStatus);
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        setBusy(true, getString(R.string.connecting));
        OnlineSession.ensure(this, Prefs.name(this), new OnlineSession.Callback() {
            @Override public void onReady(String uid, Profile profile) { setBusy(false, ""); }
            @Override public void onError(String message) { setBusyError(message); }
        });

        createButton.setOnClickListener(v -> {
            if (busy) return;
            setBusy(true, getString(R.string.creating_room));
            OnlineApi.createRoom(new OnlineApi.Callback<Map<String, Object>>() {
                @Override public void onSuccess(Map<String, Object> r) { openLobby((String) r.get("code")); }
                @Override public void onError(String message, String code) { setBusyError(message); }
            });
        });

        joinButton.setOnClickListener(v -> {
            if (busy) return;
            String typed = codeInput.getText().toString().trim();
            if (typed.length() < 5) { statusText.setText(R.string.code_too_short); return; }
            setBusy(true, getString(R.string.joining_room));
            OnlineApi.joinRoom(typed, new OnlineApi.Callback<Map<String, Object>>() {
                @Override public void onSuccess(Map<String, Object> r) { openLobby((String) r.get("code")); }
                @Override public void onError(String message, String code) { setBusyError(message); }
            });
        });
    }

    private void openLobby(String code) {
        Intent i = new Intent(this, LobbyActivity.class);
        i.putExtra(LobbyActivity.EXTRA_CODE, code);
        startActivity(i);
        finish();
    }

    private void setBusy(boolean b, String message) {
        busy = b;
        createButton.setEnabled(!b);
        joinButton.setEnabled(!b);
        statusText.setTextColor(Palette.TEXT_DIM);
        statusText.setText(message);
    }

    /** Erreur : on réactive les boutons et on affiche le message du serveur tel quel (ex. "Code introuvable"). */
    private void setBusyError(String message) {
        setBusy(false, "");
        statusText.setTextColor(Palette.CORAL);
        statusText.setText(Ui.errorText(this, message));
    }
}
