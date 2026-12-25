/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.html;

import java.util.List;
import java.util.stream.Stream;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * The languages a player may read the server in; their texts are in {@code data/lang}.
 *
 * @param fallback for a player who has not chosen; every protocol offers it
 * @param command {@code .lang}, by which a player changes the language; the question at the first entry needs it too
 */
@ConfigurationProperties("l2nx.languages")
public record LanguageSettings(
        @DefaultValue Offered offered,
        @DefaultValue("en") String fallback,
        @DefaultValue("true") boolean command) {
    public LanguageSettings {
        final String everywhere = fallback;
        if (!Stream.of(offered.p267(), offered.p557()).allMatch(languages -> has(languages, everywhere))) {
            throw new IllegalArgumentException("the fallback " + fallback + " is not offered to every protocol");
        }
    }

    /**
     * For each client protocol, in the order a player sees them. The letters of all four were seen in an English
     * client of 267 on a Windows with Russian; one without Cyrillic was not tried.
     *
     * @param p267 to a client of High Five
     * @param p557 to a client of protocol 557
     */
    public record Offered(
            @DefaultValue({"ru", "en", "uk", "es"}) List<Language> p267,
            @DefaultValue({"ru", "en", "uk", "es"}) List<Language> p557) {
        public List<Language> to(String protocol) {
            return switch (protocol) {
                case "p267" -> p267;
                case "p557" -> p557;
                default -> List.of();
            };
        }
    }

    /** @return the chosen one, where the protocol offers it */
    public String read(String protocol, String chosen) {
        return has(offered.to(protocol), chosen) ? chosen : fallback;
    }

    // Asked for every text that is sent.
    private static boolean has(List<Language> languages, String code) {
        for (Language language : languages) {
            if (language.code().equals(code)) {
                return true;
            }
        }
        return false;
    }
}
