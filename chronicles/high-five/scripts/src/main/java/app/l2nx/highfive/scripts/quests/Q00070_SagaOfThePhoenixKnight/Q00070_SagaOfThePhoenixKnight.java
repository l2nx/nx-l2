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
package app.l2nx.highfive.scripts.quests.Q00070_SagaOfThePhoenixKnight;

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
 * Saga of the Phoenix Knight (70)
 * @author Emperorc
 */
@RequiredArgsConstructor
public final class Q00070_SagaOfThePhoenixKnight implements Script {
    private static final Saga SAGA = Saga.builder()
            .questId(70)
            .classes(Map.of(PlayerClass.PALADIN, PlayerClass.PHOENIX_KNIGHT))
            .firstLine(7050)
            .master(30849)
            .crystalSmith(31624)
            .informant(31277)
            .stoneReader(30849)
            .hunter(31277)
            .ally(31631)
            .tablets(List.of(31646, 31647, 31650, 31654, 31655, 31657))
            .letter(7093)
            .crystal(7534)
            .halishaMark(7485)
            .amulets(List.of(7268, 7299, 7330, 7361, 7392, 7423))
            .material(6482)
            .spectre(27286)
            .archon(27219)
            .rival(27278)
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
