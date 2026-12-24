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
package app.l2nx.highfive.scripts.quests.Q00076_SagaOfTheGrandKhavatari;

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
 * Saga of the Grand Khavatari (76)
 * @author Emperorc
 */
@RequiredArgsConstructor
public final class Q00076_SagaOfTheGrandKhavatari implements Script {
    private static final Saga SAGA = Saga.builder()
            .questId(76)
            .classes(Map.of(PlayerClass.TYRANT, PlayerClass.GRAND_KHAVATARI))
            .firstLine(7650)
            .master(31339)
            .crystalSmith(31624)
            .informant(31589)
            .stoneReader(31290)
            .hunter(31290)
            .ally(31637)
            .tablets(List.of(31646, 31647, 31652, 31654, 31655, 31659))
            .letter(7099)
            .crystal(7539)
            .halishaMark(7491)
            .amulets(List.of(7274, 7305, 7336, 7367, 7398, 7429))
            .spectre(27293)
            .archon(27226)
            .rival(27284)
            .spectrePlace(new Location(161719, -92823, -1893))
            .rivalPlace(new Location(124355, 82155, -2803))
            .allyPlace(new Location(124376, 82127, -2796))
            .build();

    private final SagaCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, SAGA);
    }
}
