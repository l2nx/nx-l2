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
package app.l2nx.highfive.scripts.quests.Q00074_SagaOfTheDreadnought;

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
 * Saga of the Dreadnought (74)
 * @author Emperorc
 */
@RequiredArgsConstructor
public final class Q00074_SagaOfTheDreadnought implements Script {
    private static final Saga SAGA = Saga.builder()
            .questId(74)
            .classes(Map.of(PlayerClass.WARLORD, PlayerClass.DREADNOUGHT))
            .firstLine(7450)
            .master(30850)
            .crystalSmith(31624)
            .informant(31298)
            .stoneReader(31276)
            .hunter(31522)
            .ally(31595)
            .tablets(List.of(31646, 31648, 31650, 31654, 31655, 31657))
            .letter(7097)
            .crystal(7538)
            .halishaMark(7489)
            .amulets(List.of(7272, 7303, 7334, 7365, 7396, 7427))
            .material(6480)
            .spectre(27290)
            .archon(27223)
            .rival(27282)
            .spectrePlace(new Location(191046, -40640, -3042))
            .rivalPlace(new Location(46087, -36372, -1685))
            .allyPlace(new Location(46066, -36396, -1685))
            .build();

    private final SagaCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, SAGA);
    }
}
