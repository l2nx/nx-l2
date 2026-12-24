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
package app.l2nx.highfive.scripts.quests.Q00088_SagaOfTheArchmage;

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
 * Saga of the Archmage (88)
 * @author Emperorc
 */
@RequiredArgsConstructor
public final class Q00088_SagaOfTheArchmage implements Script {
    private static final Saga SAGA = Saga.builder()
            .questId(88)
            .classes(Map.of(PlayerClass.SORCERER, PlayerClass.ARCHMAGE))
            .firstLine(8850)
            .master(30176)
            .crystalSmith(31627)
            .informant(31282)
            .stoneReader(31282)
            .hunter(31282)
            .ally(31590)
            .tablets(List.of(31646, 31647, 31650, 31654, 31655, 31657))
            .letter(7082)
            .crystal(7529)
            .halishaMark(7503)
            .amulets(List.of(7286, 7317, 7348, 7379, 7410, 7441))
            .spectre(27250)
            .archon(27237)
            .rival(27254)
            .spectrePlace(new Location(191046, -40640, -3042))
            .rivalPlace(new Location(46066, -36396, -1685))
            .allyPlace(new Location(46087, -36372, -1685))
            .build();

    private final SagaCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, SAGA);
    }
}
