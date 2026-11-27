package fr.accentweb.kadenz.online;

import static org.junit.Assert.*;

import fr.accentweb.kadenz.session.Difficulty;
import fr.accentweb.kadenz.session.LocalTrainingNetwork;
import fr.accentweb.kadenz.session.TrainingSetup;

import java.util.HashSet;
import java.util.List;

import org.junit.Test;

public class ProductPureTest {

    // ---- langues

    @Test public void thereAreExactlyTheFourteenLanguages() {
        assertEquals(14, Languages.ALL.size());
        HashSet<String> tags = new HashSet<>();
        for (Languages.Lang l : Languages.ALL) { assertTrue(tags.add(l.tag)); assertFalse(l.name.isEmpty()); }
        assertNotNull(Languages.byTag("es-419"));
        assertNotNull(Languages.byTag("PA"));
        assertNull(Languages.byTag("de"));
    }

    @Test public void systemLanguagesMapToTheNearestSupportedOne() {
        assertEquals("fr-FR", Languages.nearest("fr-BE"));
        assertEquals("fr-CA", Languages.nearest("fr_CA"));
        assertEquals("es-419", Languages.nearest("es-MX"));
        assertEquals("es-ES", Languages.nearest("es"));
        assertEquals("es-US", Languages.nearest("es-US"));
        assertEquals("pt-PT", Languages.nearest("pt-PT"));
        assertEquals("pt-BR", Languages.nearest("pt"));
        assertEquals("zh-CN", Languages.nearest("zh-Hans-CN"));
        assertEquals("zh-CN", Languages.nearest("zh-TW"));
        assertEquals("en-GB", Languages.nearest("en-GB"));
        assertEquals("en-AU", Languages.nearest("en-NZ"));
        assertEquals("en-US", Languages.nearest("de-DE"));          // langue non prise en charge : anglais
        assertEquals("en-US", Languages.nearest(""));
        assertEquals("pa", Languages.nearest("pa-IN"));
        assertEquals("ru", Languages.nearest("ru-RU"));
        for (String tag : new String[]{"en", "fr", "es", "it", "pt", "ru", "zh", "pa", "ja", "ar"}) {
            assertNotNull(tag, Languages.byTag(Languages.nearest(tag)));      // toujours une langue valide
        }
    }

    // ---- ligues (mêmes seuils que le serveur)

    @Test public void leagueThresholds() {
        assertEquals("BRONZE", Leagues.idOf(1000));
        assertEquals("ARGENT", Leagues.idOf(1100));
        assertEquals("OR", Leagues.idOf(1399));
        assertEquals("PLATINE", Leagues.idOf(1549));
        assertEquals("DIAMANT", Leagues.idOf(2300));
        assertEquals(2, Leagues.indexOfId("OR"));
        assertEquals(0, Leagues.indexOfId("???"));
    }

    // ---- clés d'erreur

    @Test public void errorKeysBecomeResourceNames() {
        assertTrue(ErrorKeys.isKey(ErrorKeys.of("ROOM_NOT_FOUND")));
        assertEquals("err_room_not_found", ErrorKeys.resourceName(ErrorKeys.of("ROOM_NOT_FOUND")));
        assertEquals("err_not_configured", ErrorKeys.resourceName(ErrorKeys.NOT_CONFIGURED));
        assertFalse(ErrorKeys.isKey("Code introuvable"));
        assertNull(ErrorKeys.resourceName("Code introuvable"));
        assertNull(ErrorKeys.resourceName(null));
    }

    // ---- entraînement

    @Test public void trainingTableHasThreeBotsAtTheChosenLevel() {
        for (Difficulty d : Difficulty.values()) {
            List<LocalTrainingNetwork.BotSpec> bots = TrainingSetup.bots(d);
            assertEquals(3, bots.size());
            HashSet<String> ids = new HashSet<>();
            for (int i = 0; i < 3; i++) {
                assertEquals(d, bots.get(i).difficulty);
                assertTrue(bots.get(i).info.isBot);
                assertEquals(i + 1, bots.get(i).info.playerIndex);
                assertTrue(ids.add(bots.get(i).info.id));
            }
        }
    }
}
