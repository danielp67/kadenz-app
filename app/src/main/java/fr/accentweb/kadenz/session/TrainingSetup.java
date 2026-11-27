package fr.accentweb.kadenz.session;

import java.util.ArrayList;
import java.util.List;

/** Composition de la table d'entraînement : 3 adversaires IA, tous au niveau choisi par le joueur. */
public final class TrainingSetup {
    public static final String[] NAMES = {"Alex", "Maria", "Tom"};

    private TrainingSetup() {}

    public static List<LocalTrainingNetwork.BotSpec> bots(Difficulty level) {
        List<LocalTrainingNetwork.BotSpec> bots = new ArrayList<>();
        for (int i = 0; i < NAMES.length; i++) {
            bots.add(new LocalTrainingNetwork.BotSpec(new PlayerInfo("bot" + (i + 1), NAMES[i], true, i + 1), level));
        }
        return bots;
    }
}
