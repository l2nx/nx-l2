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
package app.l2nx.highfive.scripts.quests.Q00089_SagaOfTheMysticMuse;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.saga.Saga;
import app.l2nx.highfive.scripts.quests.saga.SagaCourse;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Saga of the Mystic Muse (89)
 * @author Emperorc
 */
@RequiredArgsConstructor
public final class Q00089_SagaOfTheMysticMuse implements Script {
    private static final Saga SAGA = Saga.builder()
            .questId(89)
            .classes(Map.of(PlayerClass.SPELLSINGER, PlayerClass.MYSTIC_MUSE))
            .firstLine(8950)
            .master(30174)
            .crystalSmith(31627)
            .informant(31283)
            .stoneReader(31283)
            .hunter(31283)
            .ally(31643)
            .tablets(List.of(31646, 31648, 31651, 31654, 31655, 31658))
            .letter(7083)
            .crystal(7530)
            .halishaMark(7504)
            .amulets(List.of(7287, 7318, 7349, 7380, 7411, 7442))
            .spectre(27251)
            .archon(27238)
            .rival(27255)
            .spectrePlace(new Location(119518, -28658, -3811))
            .rivalPlace(new Location(181227, 36703, -4816))
            .allyPlace(new Location(181215, 36676, -4812))
            .build();

    private final SagaCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, SAGA);
    }
}
