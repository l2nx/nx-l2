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
package app.l2nx.highfive.scripts.quests.Q00090_SagaOfTheStormScreamer;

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
 * Saga of the Storm Screamer (90)
 * @author Emperorc
 */
@RequiredArgsConstructor
public final class Q00090_SagaOfTheStormScreamer implements Script {
    private static final Saga SAGA = Saga.builder()
            .questId(90)
            .classes(Map.of(PlayerClass.SPELLHOWLER, PlayerClass.STORM_SCREAMER))
            .firstLine(9050)
            .master(30175)
            .crystalSmith(31627)
            .informant(31287)
            .stoneReader(31287)
            .hunter(31287)
            .ally(31598)
            .tablets(List.of(31646, 31649, 31652, 31654, 31655, 31659))
            .letter(7084)
            .crystal(7531)
            .halishaMark(7505)
            .amulets(List.of(7288, 7319, 7350, 7381, 7412, 7443))
            .spectre(27252)
            .archon(27239)
            .rival(27256)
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
