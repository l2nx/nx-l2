/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character;

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.data.xml.FakePlayerData;
import org.apache.commons.lang3.StringUtils;

/** The rules a new character's name has to meet, apart from being free. */
public final class CharacterNames {
    private CharacterNames() {}

    /** @return {@code null} when the name is valid */
    public static CreateFailure refusal(String name) {
        if (name.isEmpty() || (name.length() > CharacterService.MAX_NAME_LENGTH)) {
            return CreateFailure.NAME_TOO_LONG;
        }
        for (String forbidden : PlayerConfig.FORBIDDEN_NAMES) {
            if (name.toLowerCase().contains(forbidden.toLowerCase())) {
                return CreateFailure.INCORRECT_NAME;
            }
        }
        if ((FakePlayerData.getInstance().getProperName(name) != null)
                || !StringUtils.isAlphanumeric(name)
                || !ServerConfig.CHARNAME_TEMPLATE_PATTERN.matcher(name).matches()) {
            return CreateFailure.INCORRECT_NAME;
        }
        return null;
    }
}
