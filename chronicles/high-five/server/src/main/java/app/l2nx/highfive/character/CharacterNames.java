/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character;

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.data.xml.FakePlayerData;
import app.l2nx.highfive.util.Names;
import java.util.Locale;

/** The rules a new character's name has to meet, apart from being free. */
public final class CharacterNames {
    private CharacterNames() {}

    /** @return {@code null} when the name is valid */
    public static CreateFailure refusal(String name) {
        if (name.isEmpty() || (name.length() > CharacterService.MAX_NAME_LENGTH)) {
            return CreateFailure.NAME_TOO_LONG;
        }
        for (String forbidden : PlayerConfig.FORBIDDEN_NAMES) {
            if (name.toLowerCase(Locale.ROOT).contains(forbidden.toLowerCase(Locale.ROOT))) {
                return CreateFailure.INCORRECT_NAME;
            }
        }
        if ((FakePlayerData.getInstance().getProperName(name) != null)
                || !Names.isPlain(name)
                || !ServerConfig.CHARNAME_TEMPLATE_PATTERN.matcher(name).matches()) {
            return CreateFailure.INCORRECT_NAME;
        }
        return null;
    }
}
