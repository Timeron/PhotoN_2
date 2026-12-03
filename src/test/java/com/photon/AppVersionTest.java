package com.photon;

import com.photon.backup.AgentStatus;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Wersja programu: numer z pom.xml + commit z gita (pliki wygenerowane przy budowaniu). */
class AppVersionTest {

    @Test
    void currentVersionComesFromTheBuild() {
        AppVersion current = AppVersion.current();
        assertNotEquals("?", current.number(), "app.properties z numerem wersji jest w classpath");
        assertTrue(current.number().matches("\\d+\\.\\d+\\.\\d+.*"), current.number());
        assertEquals(current.number(), PhotonApp.APP_VERSION);
        assertTrue(current.text().startsWith(current.number()));
    }

    @Test
    void textShowsCommitAndUncommittedChanges() {
        Properties app = props("version", "2.1.0");
        Properties git = props("git.commit.id.abbrev", "a1b2c3d", "git.dirty", "false",
                "git.commit.time", "2026-12-03T10:15:00+01:00", "git.build.time", "2026-12-03T11:02:00+01:00");
        AppVersion clean = AppVersion.from(app, git);
        assertEquals("2.1.0", clean.shortText());
        assertEquals("2.1.0 (a1b2c3d)", clean.text());
        assertTrue(clean.buildText().startsWith("commit a1b2c3d z "), clean.buildText());
        assertTrue(clean.buildText().contains(", zbudowano "), clean.buildText());

        git.setProperty("git.dirty", "true");
        AppVersion dirty = AppVersion.from(app, git);
        assertEquals("2.1.0 (a1b2c3d+zmiany)", dirty.text());
        assertTrue(dirty.buildText().contains("niezatwierdzone zmiany"));
    }

    @Test
    void buildWithoutGitOrMavenStillHasAVersion() {
        AppVersion noGit = AppVersion.from(props("version", "2.0.0"), new Properties());
        assertEquals("2.0.0", noGit.text());
        assertNull(noGit.commit());
        assertFalse(noGit.dirty());
        assertTrue(noGit.buildText().startsWith("brak danych"));

        // Zasób niepodstawiony (uruchomienie z IDE bez Mavena).
        assertEquals("?", AppVersion.from(props("version", "${project.version}"), new Properties()).number());
    }

    @Test
    void agentStatusKeepsVersionAndReadsOldFilesWithoutIt() throws Exception {
        AgentStatus status = new AgentStatus(AgentStatus.State.RUNNING, 7, Instant.parse("2026-12-03T10:00:00Z"),
                null, List.of(), "2.0.0 (a1b2c3d)");
        String json = Json.mapper().writeValueAsString(status);
        assertEquals("2.0.0 (a1b2c3d)", Json.mapper().readValue(json, AgentStatus.class).version());

        String old = "{\"state\":\"RUNNING\",\"pid\":7,\"startedAt\":\"2026-12-03T10:00:00Z\",\"profiles\":[]}";
        AgentStatus legacy = Json.mapper().readValue(old, AgentStatus.class);
        assertNull(legacy.version(), "stan zapisany przez agenta sprzed wersjonowania");
        assertEquals(7, legacy.pid());
    }

    private static Properties props(String... pairs) {
        Properties p = new Properties();
        for (int i = 0; i < pairs.length; i += 2) {
            p.setProperty(pairs[i], pairs[i + 1]);
        }
        return p;
    }
}
