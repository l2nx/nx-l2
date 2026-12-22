/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.util;

import java.util.regex.Pattern;

/** What a player may use in the name of a character, a pet, a clan, one of its units or an alliance. */
public final class Names {
    // A list of what is allowed: some letters are invisible, and the collation of the database takes a name of them for
    // an empty one, which it refuses. The owner of such a name would no longer be saved.
    private static final Pattern PLAIN = Pattern.compile(
            "[0-9[\\p{IsLatin}\\p{IsCyrillic}\\p{IsGreek}&&[\\p{Lu}\\p{Ll}]]\\p{IsHiragana}\\p{IsKatakana}\\p{IsHan}ー가-힣&&[\\p{L}\\p{Nd}]]+");

    private Names() {}

    public static boolean isPlain(String name) {
        return PLAIN.matcher(name).matches();
    }
}
