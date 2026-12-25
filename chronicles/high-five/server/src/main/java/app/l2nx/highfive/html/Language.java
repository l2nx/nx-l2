/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.html;

import java.util.Locale;

/** @param name what the language calls itself; found out once, for the JDK reads whole tables for the first one asked */
public record Language(String code, String name) {
    /** @param code two letters */
    public static Language of(String code) {
        final Locale locale = Locale.of(code.trim().toLowerCase(Locale.ROOT));
        return new Language(locale.getLanguage(), locale.getDisplayLanguage(locale));
    }
}
