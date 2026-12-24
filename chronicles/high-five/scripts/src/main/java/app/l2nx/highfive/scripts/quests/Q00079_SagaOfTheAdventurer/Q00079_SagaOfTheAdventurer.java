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
package app.l2nx.highfive.scripts.quests.Q00079_SagaOfTheAdventurer;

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
 * Saga of the Adventurer (79)
 * @author Emperorc
 */
@RequiredArgsConstructor
public final class Q00079_SagaOfTheAdventurer implements Script {
    private static final Saga SAGA = Saga.builder()
            .questId(79)
            .classes(Map.of(PlayerClass.TREASURE_HUNTER, PlayerClass.ADVENTURER))
            .firstLine(7950)
            .master(31603)
            .crystalSmith(31584)
            .informant(31579)
            .stoneReader(31615)
            .hunter(31616)
            .ally(31619)
            .tablets(List.of(31646, 31647, 31651, 31654, 31655, 31658))
            .letter(7102)
            .crystal(7516)
            .halishaMark(7494)
            .amulets(List.of(7277, 7308, 7339, 7370, 7401, 7432))
            .spectre(27299)
            .archon(27228)
            .rival(27302)
            .spectrePlace(new Location(119518, -28658, -3811))
            .rivalPlace(new Location(181205, 36676, -4816))
            .allyPlace(new Location(181215, 36676, -4812))
            .build();

    private final SagaCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, SAGA);
    }
}
