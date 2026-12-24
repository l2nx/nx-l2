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
package app.l2nx.highfive.scripts.quests.Q00083_SagaOfTheMoonlightSentinel;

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
 * Saga of the Moonlight Sentinel (83)
 * @author Emperorc
 */
@RequiredArgsConstructor
public final class Q00083_SagaOfTheMoonlightSentinel implements Script {
    private static final Saga SAGA = Saga.builder()
            .questId(83)
            .classes(Map.of(PlayerClass.SILVER_RANGER, PlayerClass.MOONLIGHT_SENTINEL))
            .firstLine(8350)
            .master(30702)
            .crystalSmith(31627)
            .informant(31604)
            .stoneReader(31640)
            .hunter(31641)
            .ally(31634)
            .tablets(List.of(31646, 31648, 31652, 31654, 31655, 31658))
            .letter(7106)
            .crystal(7520)
            .halishaMark(7498)
            .amulets(List.of(7281, 7312, 7343, 7374, 7405, 7436))
            .spectre(27297)
            .archon(27232)
            .rival(27306)
            .spectrePlace(new Location(161719, -92823, -1893))
            .rivalPlace(new Location(181227, 36703, -4816))
            .allyPlace(new Location(181215, 36676, -4812))
            .build();

    private final SagaCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, SAGA);
    }
}
