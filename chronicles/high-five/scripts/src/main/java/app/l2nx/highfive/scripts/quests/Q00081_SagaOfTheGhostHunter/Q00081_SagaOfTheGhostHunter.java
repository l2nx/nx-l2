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
package app.l2nx.highfive.scripts.quests.Q00081_SagaOfTheGhostHunter;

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
 * Saga of the Ghost Hunter (81)
 * @author Emperorc
 */
@RequiredArgsConstructor
public final class Q00081_SagaOfTheGhostHunter implements Script {
    private static final Saga SAGA = Saga.builder()
            .questId(81)
            .classes(Map.of(PlayerClass.ABYSS_WALKER, PlayerClass.GHOST_HUNTER))
            .firstLine(8150)
            .master(31603)
            .crystalSmith(31624)
            .informant(31286)
            .stoneReader(31615)
            .hunter(31616)
            .ally(31617)
            .tablets(List.of(31646, 31649, 31653, 31654, 31655, 31656))
            .letter(7104)
            .crystal(7518)
            .halishaMark(7496)
            .amulets(List.of(7279, 7310, 7341, 7372, 7403, 7434))
            .spectre(27301)
            .archon(27230)
            .rival(27304)
            .spectrePlace(new Location(164650, -74121, -2871))
            .rivalPlace(new Location(47391, -56929, -2370))
            .allyPlace(new Location(47429, -56923, -2383))
            .build();

    private final SagaCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, SAGA);
    }
}
