/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.bot.model;

import lombok.Builder;

/** @param index position in the run, from 0; fixes the ramp offset and the random seed */
@Builder(toBuilder = true)
public record LoadBotIdentity(int index, String account, String password, int characterSlot) {
    /** Nine always fit an {@code int}. */
    private static final int MOST_DIGITS = 9;

    public LoadBotIdentity {
        if (index < 0) {
            throw new IllegalArgumentException("Load bot index must not be negative: " + index);
        }
        if (account == null || account.isBlank()) {
            throw new IllegalArgumentException("Load bot " + index + " has no account");
        }
        if (password == null || password.isEmpty()) {
            throw new IllegalArgumentException("Load bot " + index + " has no password");
        }
        if (characterSlot < 0) {
            throw new IllegalArgumentException("Character slot must not be negative: " + characterSlot);
        }
    }

    /** @return the index a seeded character name ends in, {@code null} for a name that ends in none */
    public static Integer indexIn(String name) {
        int start = name.length();
        while (start > 0 && name.charAt(start - 1) >= '0' && name.charAt(start - 1) <= '9') {
            start--;
        }
        final int digits = name.length() - start;
        return digits == 0 || digits > MOST_DIGITS ? null : Integer.valueOf(name.substring(start));
    }
}
