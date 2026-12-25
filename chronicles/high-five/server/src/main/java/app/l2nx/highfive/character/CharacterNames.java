/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.character;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.NameSettings;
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
        final NameSettings settings = GameSettings.NAMES.get();
        for (String forbidden : settings.forbidden()) {
            if (name.toLowerCase(Locale.ROOT).contains(forbidden.toLowerCase(Locale.ROOT))) {
                return CreateFailure.INCORRECT_NAME;
            }
        }
        if ((FakePlayerData.getInstance().getProperName(name) != null)
                || !Names.isPlain(name)
                || !settings.character().matcher(name).matches()) {
            return CreateFailure.INCORRECT_NAME;
        }
        return null;
    }
}
