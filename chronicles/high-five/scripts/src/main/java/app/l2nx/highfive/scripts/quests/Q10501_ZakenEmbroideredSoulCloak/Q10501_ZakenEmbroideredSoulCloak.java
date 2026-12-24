/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.quests.Q10501_ZakenEmbroideredSoulCloak;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.soulcloak.SoulCloak;
import app.l2nx.highfive.scripts.quests.soulcloak.SoulCloakCourse;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Zaken Embroidered Soul Cloak (10501)
 * @author Zoey76
 */
@RequiredArgsConstructor
public final class Q10501_ZakenEmbroideredSoulCloak implements Script {
    // Monster
    private static final int ZAKEN = 29181;

    // Items
    private static final int ZAKENS_SOUL_FRAGMENT = 21722;
    private static final int SOUL_CLOAK_OF_ZAKEN = 21719;

    // Misc
    private static final int MIN_LEVEL = 78;

    private final SoulCloakCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(
                on,
                SoulCloak.builder()
                        .questId(10501)
                        .minLevel(MIN_LEVEL)
                        .bosses(List.of(ZAKEN))
                        .fragment(ZAKENS_SOUL_FRAGMENT)
                        .cloak(SOUL_CLOAK_OF_ZAKEN)
                        .build());
    }
}
