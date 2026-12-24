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
package app.l2nx.highfive.scripts.quests.Q00068_SagaOfTheSoulHound;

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
 * Saga of the Soul Hound (68)
 * @author Emperorc
 */
@RequiredArgsConstructor
public final class Q00068_SagaOfTheSoulHound implements Script {
    private static final Saga SAGA = Saga.builder()
            .questId(68)
            .classes(Map.of(
                    PlayerClass.MALE_SOULBREAKER,
                    PlayerClass.MALE_SOUL_HOUND,
                    PlayerClass.FEMALE_SOULBREAKER,
                    PlayerClass.FEMALE_SOUL_HOUND))
            .firstLine(6851)
            .master(32138)
            .crystalSmith(31272)
            .informant(31269)
            .stoneReader(31317)
            .hunter(32241)
            .ally(32235)
            .tablets(List.of(31646, 31648, 31652, 31654, 31655, 31657))
            .letter(9719)
            .crystal(9802)
            .halishaMark(9741)
            .amulets(List.of(9723, 9726, 9729, 9732, 9735, 9738))
            .spectre(27327)
            .archon(27329)
            .rival(27328)
            .spectrePlace(new Location(161719, -92823, -1893))
            .rivalPlace(new Location(46087, -36372, -1685))
            .allyPlace(new Location(46066, -36396, -1685))
            .build();

    private final SagaCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, SAGA);
    }
}
