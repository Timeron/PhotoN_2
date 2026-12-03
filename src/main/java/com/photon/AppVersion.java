package com.photon;

import java.io.IOException;
import java.io.InputStream;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Properties;

/**
 * Wersja programu: numer z {@code pom.xml} ({@code <version>}) oraz — gdy budowano z repozytorium git —
 * skrót commita, data commita, data zbudowania i znacznik niezatwierdzonych zmian.
 *
 * <p>Dane trafiają do programu przy budowaniu ({@code com/photon/app.properties} i
 * {@code com/photon/git.properties}), więc ta sama informacja jest w aplikacji, w agencie i w eksporcie.
 *
 * @param number     numer wersji, np. {@code 2.0.0} ({@code ?} gdy nieznany)
 * @param commit     skrót commita albo null (budowa bez gita)
 * @param dirty      zbudowano z niezatwierdzonymi zmianami
 * @param commitTime data commita albo null
 * @param buildTime  data zbudowania albo null
 */
public record AppVersion(String number, String commit, boolean dirty, OffsetDateTime commitTime,
                         OffsetDateTime buildTime) {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final AppVersion CURRENT = load();

    /** Wersja uruchomionego programu. */
    public static AppVersion current() {
        return CURRENT;
    }

    /** Krótko, np. {@code 2.0.0}. */
    public String shortText() {
        return number;
    }

    /** Z commitem, np. {@code 2.0.0 (a1b2c3d)} albo {@code 2.0.0 (a1b2c3d+zmiany)}. */
    public String text() {
        return commit == null ? number : number + " (" + commit + (dirty ? "+zmiany" : "") + ")";
    }

    /** Opis kompilacji do „O programie”, np. {@code commit a1b2c3d z 2026-12-03 10:15, zbudowano 2026-12-03 11:02}. */
    public String buildText() {
        StringBuilder sb = new StringBuilder();
        if (commit != null) {
            sb.append("commit ").append(commit);
            if (commitTime != null) {
                sb.append(" z ").append(format(commitTime));
            }
            if (dirty) {
                sb.append(" + niezatwierdzone zmiany");
            }
        }
        if (buildTime != null) {
            sb.append(sb.isEmpty() ? "zbudowano " : ", zbudowano ").append(format(buildTime));
        }
        return sb.isEmpty() ? "brak danych (zbudowano bez repozytorium git)" : sb.toString();
    }

    private static String format(OffsetDateTime time) {
        return DATE.format(time.atZoneSameInstant(ZoneId.systemDefault()));
    }

    // =====================================================================
    // Odczyt
    // =====================================================================

    static AppVersion load() {
        Properties app = read("app.properties");
        Properties git = read("git.properties");
        return from(app, git);
    }

    static AppVersion from(Properties app, Properties git) {
        String number = app.getProperty("version", "").trim();
        if (number.isEmpty() || number.startsWith("${")) {
            number = "?"; // uruchomione z IDE bez budowania Mavenem
        }
        String commit = blankToNull(git.getProperty("git.commit.id.abbrev"));
        return new AppVersion(number, commit, Boolean.parseBoolean(git.getProperty("git.dirty")),
                time(git.getProperty("git.commit.time")), time(git.getProperty("git.build.time")));
    }

    private static Properties read(String name) {
        Properties properties = new Properties();
        try (InputStream in = AppVersion.class.getResourceAsStream(name)) {
            if (in != null) {
                properties.load(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
            }
        } catch (IOException ignored) {
            // brak danych — wersja „?”
        }
        return properties;
    }

    private static OffsetDateTime time(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return OffsetDateTime.parse(value.trim());
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
