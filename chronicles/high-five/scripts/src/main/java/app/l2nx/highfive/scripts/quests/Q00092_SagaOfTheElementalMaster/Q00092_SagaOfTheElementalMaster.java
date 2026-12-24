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
package app.l2nx.highfive.scripts.quests.Q00092_SagaOfTheElementalMaster;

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
 * Saga of the Elemental Master (92)
 * @author Emperorc
 */
@RequiredArgsConstructor
public final class Q00092_SagaOfTheElementalMaster implements Script {
    private static final Saga SAGA = Saga.builder()
            .questId(92)
            .classes(Map.of(PlayerClass.ELEMENTAL_SUMMONER, PlayerClass.ELEMENTAL_MASTER))
            .firstLine(9250)
            .master(30174)
            .crystalSmith(31281)
            .informant(31614)
            .stoneReader(31614)
            .hunter(31614)
            .ally(31629)
            .tablets(List.of(31646, 31648, 31652, 31654, 31655, 31659))
            .letter(7111)
            .crystal(7605)
            .halishaMark(7507)
            .amulets(List.of(7290, 7321, 7352, 7383, 7414, 7445))
            .spectre(27314)
            .archon(27241)
            .rival(27311)
            .spectrePlace(new Location(161719, -92823, -1893))
            .rivalPlace(new Location(124376, 82127, -2796))
            .allyPlace(new Location(124355, 82155, -2803))
            .build();

    private final SagaCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, SAGA);
    }
}
