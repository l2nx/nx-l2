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
package app.l2nx.highfive.scripts.quests.Q10503_FrintezzaEmbroideredSoulCloak;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.soulcloak.SoulCloak;
import app.l2nx.highfive.scripts.quests.soulcloak.SoulCloakCourse;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Frintezza Embroidered Soul Cloak (10503)
 * @author Zoey76
 */
@RequiredArgsConstructor
public final class Q10503_FrintezzaEmbroideredSoulCloak implements Script {
    // Monster
    private static final int SCARLET_VAN_HALISHA = 29047;

    // Items
    private static final int FRINTEZZAS_SOUL_FRAGMENT = 21724;
    private static final int SOUL_CLOAK_OF_FRINTEZZA = 21721;

    // Misc
    private static final int MIN_LEVEL = 80;

    private final SoulCloakCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(
                on,
                SoulCloak.builder()
                        .questId(10503)
                        .minLevel(MIN_LEVEL)
                        .bosses(List.of(SCARLET_VAN_HALISHA))
                        .fragment(FRINTEZZAS_SOUL_FRAGMENT)
                        .cloak(SOUL_CLOAK_OF_FRINTEZZA)
                        .build());
    }
}
