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
package app.l2nx.highfive.scripts.quests.Q00067_SagaOfTheDoombringer;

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
 * Saga of the Doombringer (67)
 * @author Emperorc
 */
@RequiredArgsConstructor
public final class Q00067_SagaOfTheDoombringer implements Script {
    private static final Saga SAGA = Saga.builder()
            .questId(67)
            .classes(Map.of(PlayerClass.BERSERKER, PlayerClass.DOOMBRINGER))
            .firstLine(6750)
            .master(32138)
            .crystalSmith(31627)
            .informant(32223)
            .stoneReader(32227)
            .hunter(32227)
            .ally(32254)
            .tablets(List.of(31646, 31647, 31650, 31654, 31655, 31656))
            .letter(9717)
            .crystal(9721)
            .halishaMark(9740)
            .amulets(List.of(9722, 9725, 9728, 9731, 9734, 9737))
            .spectre(27324)
            .archon(27325)
            .rival(27326)
            .spectrePlace(new Location(191046, -40640, -3042))
            .rivalPlace(new Location(47429, -56923, -2383))
            .allyPlace(new Location(47391, -56929, -2370))
            .build();

    private final SagaCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, SAGA);
    }
}
