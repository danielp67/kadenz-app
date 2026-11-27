package fr.accentweb.kadenz.ui;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.ValueEventListener;

import fr.accentweb.kadenz.R;
import fr.accentweb.kadenz.online.Firebases;
import fr.accentweb.kadenz.online.OnlineApi;
import fr.accentweb.kadenz.online.OnlineSession;
import fr.accentweb.kadenz.online.RoomState;

import java.util.Map;

/** Lobby (DA) : code de la partie, joueurs et leur état, DÉMARRER (hôte) ou PRÊT (invité). */
public class LobbyActivity extends AppCompatActivity {
    public static final String EXTRA_CODE = "code";

    private String code, myUid;
    private DatabaseReference roomRef;
    private ValueEventListener roomListener;
    private boolean launched, leaving;
    private RoomState state;

    private TextView countText, hintText;
    private LinearLayout playersList;
    private Button actionButton;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_lobby);
        Fonts.apply(findViewById(android.R.id.content));

        code = getIntent().getStringExtra(EXTRA_CODE);
        myUid = OnlineSession.uid();
        if (code == null || myUid == null) { finish(); return; }

        TextView codeText = findViewById(R.id.tvCode);
        codeText.setText(code);
        codeText.setOnClickListener(v -> copyCode());
        countText = findViewById(R.id.tvCount);
        hintText = findViewById(R.id.tvHint);
        playersList = findViewById(R.id.playersList);
        actionButton = findViewById(R.id.btnAction);
        actionButton.setEnabled(false);

        findViewById(R.id.btnBack).setOnClickListener(v -> leave());
        findViewById(R.id.btnShare).setOnClickListener(v -> share());
        actionButton.setOnClickListener(v -> onAction());
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { leave(); }
        });

        roomRef = Firebases.database().getReference("rooms").child(code);

        // Présence : "connecté" tant que l'app est ouverte ; le serveur l'utilise pour passer la main si l'hôte disparaît
        DatabaseReference connected = roomRef.child("players").child(myUid).child("connected");
        connected.setValue(true);
        connected.onDisconnect().setValue(false);

        roomListener = new ValueEventListener() {
            @SuppressWarnings("unchecked")
            @Override public void onDataChange(DataSnapshot snap) {
                if (!snap.exists()) {
                    if (!leaving) Ui.toast(LobbyActivity.this, getString(R.string.room_closed));
                    finish();
                    return;
                }
                Object v = snap.getValue();
                state = RoomState.fromMap(v instanceof Map ? (Map<String, Object>) v : null);
                if (state != null) render();
            }
            @Override public void onCancelled(DatabaseError e) { Ui.toast(LobbyActivity.this, getString(R.string.connection_lost)); }
        };
        roomRef.addValueEventListener(roomListener);
    }

    private void render() {
        if (state.player(myUid) == null) { finish(); return; }          // on nous a retiré de la partie
        if (state.isPlaying() && !launched) { launched = true; startGame(); return; }

        countText.setText(getString(R.string.players_count, state.count(), state.maxPlayers));
        playersList.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);
        int i = 0;
        for (RoomState.Player p : state.players) {
            View row = inflater.inflate(R.layout.item_player, playersList, false);
            ((AvatarView) row.findViewById(R.id.avatar)).set(p.name, Palette.AVATARS[i % Palette.AVATARS.length]);
            TextView name = row.findViewById(R.id.tvName);
            name.setText(p.uid.equals(myUid) ? getString(R.string.you_suffix, p.name) : p.name);
            row.findViewById(R.id.ivCrown).setVisibility(state.isHost(p.uid) ? View.VISIBLE : View.GONE);
            TextView status = row.findViewById(R.id.tvStatus);
            if (!p.connected) { status.setText(R.string.status_offline); status.setTextColor(Palette.CORAL); }
            else if (p.ready) { status.setText(R.string.status_ready); status.setTextColor(Palette.TEAL); }
            else { status.setText(R.string.status_waiting); status.setTextColor(Palette.TEXT_DIM); }
            Fonts.apply(row);
            playersList.addView(row);
            i++;
        }

        boolean host = state.isHost(myUid);
        if (host) {
            actionButton.setText(R.string.start);
            actionButton.setEnabled(state.canStart());
            hintText.setText(state.count() < 2 ? R.string.hint_need_players
                    : state.canStart() ? R.string.hint_all_ready : R.string.hint_wait_ready);
        } else {
            boolean ready = state.player(myUid).ready;
            actionButton.setText(ready ? R.string.not_ready : R.string.im_ready);
            actionButton.setEnabled(true);
            hintText.setText(R.string.hint_wait_host);
        }
    }

    private void onAction() {
        if (state == null) return;
        actionButton.setEnabled(false);       // réactivé par la prochaine mise à jour de la room
        if (state.isHost(myUid)) {
            OnlineApi.startGame(code, new OnlineApi.Callback<Map<String, Object>>() {
                @Override public void onSuccess(Map<String, Object> v) { /* la room passe en PLAYING : render() lance la partie */ }
                @Override public void onError(String message, String c) { Ui.toast(LobbyActivity.this, Ui.errorText(LobbyActivity.this, message)); render(); }
            });
        } else {
            boolean next = !state.player(myUid).ready;
            OnlineApi.setReady(code, next, new OnlineApi.Callback<Boolean>() {
                @Override public void onSuccess(Boolean v) { }
                @Override public void onError(String message, String c) { Ui.toast(LobbyActivity.this, Ui.errorText(LobbyActivity.this, message)); render(); }
            });
        }
    }

    private void startGame() {
        Intent i = new Intent(this, GameActivity.class);
        i.putExtra(GameActivity.EXTRA_ONLINE_CODE, code);
        startActivity(i);
        finish();
    }

    private void leave() {
        leaving = true;
        OnlineApi.leaveRoom(code, null);
        finish();
    }

    private void copyCode() {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("code", code));
        Ui.toast(this, getString(R.string.code_copied));
    }

    private void share() {
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_TEXT, getString(R.string.share_message, code));
        startActivity(Intent.createChooser(send, getString(R.string.share_title)));
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        if (roomRef != null && roomListener != null) roomRef.removeEventListener(roomListener);
    }
}
