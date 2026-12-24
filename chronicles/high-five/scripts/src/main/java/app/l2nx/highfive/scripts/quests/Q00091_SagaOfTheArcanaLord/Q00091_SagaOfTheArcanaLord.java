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
package app.l2nx.highfive.scripts.quests.Q00091_SagaOfTheArcanaLord;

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
 * Saga of the Arcana Lord (91)
 * @author Emperorc
 */
@RequiredArgsConstructor
public final class Q00091_SagaOfTheArcanaLord implements Script {
    private static final Saga SAGA = Saga.builder()
            .questId(91)
            .classes(Map.of(PlayerClass.WARLOCK, PlayerClass.ARCANA_LORD))
            .firstLine(9150)
            .master(31605)
            .crystalSmith(31622)
            .informant(31585)
            .stoneReader(31608)
            .hunter(31608)
            .ally(31586)
            .tablets(List.of(31646, 31647, 31651, 31654, 31655, 31658))
            .letter(7110)
            .crystal(7604)
            .halishaMark(7506)
            .amulets(List.of(7289, 7320, 7351, 7382, 7413, 7444))
            .spectre(27313)
            .archon(27240)
            .rival(27310)
            .spectrePlace(new Location(119518, -28658, -3811))
            .rivalPlace(new Location(181215, 36676, -4812))
            .allyPlace(new Location(181227, 36703, -4816))
            .build();

    private final SagaCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, SAGA);
    }
}
