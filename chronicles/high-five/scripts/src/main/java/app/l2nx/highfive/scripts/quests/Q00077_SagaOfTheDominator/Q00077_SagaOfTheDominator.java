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
package app.l2nx.highfive.scripts.quests.Q00077_SagaOfTheDominator;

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
 * Saga of the Dominator (77)
 * @author Emperorc
 */
@RequiredArgsConstructor
public final class Q00077_SagaOfTheDominator implements Script {
    private static final Saga SAGA = Saga.builder()
            .questId(77)
            .classes(Map.of(PlayerClass.OVERLORD, PlayerClass.DOMINATOR))
            .firstLine(7750)
            .master(31336)
            .crystalSmith(31624)
            .informant(31371)
            .stoneReader(31290)
            .hunter(31290)
            .ally(31636)
            .tablets(List.of(31646, 31648, 31653, 31654, 31655, 31656))
            .letter(7100)
            .crystal(7539)
            .halishaMark(7492)
            .amulets(List.of(7275, 7306, 7337, 7368, 7399, 7430))
            .spectre(27294)
            .archon(27226)
            .rival(27262)
            .spectrePlace(new Location(162898, -76492, -3096))
            .rivalPlace(new Location(47429, -56923, -2383))
            .allyPlace(new Location(47391, -56929, -2370))
            .build();

    private final SagaCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, SAGA);
    }
}
