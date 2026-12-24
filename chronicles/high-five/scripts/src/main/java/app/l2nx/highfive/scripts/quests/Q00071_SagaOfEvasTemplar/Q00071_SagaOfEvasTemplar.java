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
package app.l2nx.highfive.scripts.quests.Q00071_SagaOfEvasTemplar;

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
 * Saga of Eva's Templar (71)
 * @author Emperorc
 */
@RequiredArgsConstructor
public final class Q00071_SagaOfEvasTemplar implements Script {
    private static final Saga SAGA = Saga.builder()
            .questId(71)
            .classes(Map.of(PlayerClass.TEMPLE_KNIGHT, PlayerClass.EVA_TEMPLAR))
            .firstLine(7150)
            .master(30852)
            .crystalSmith(31624)
            .informant(31278)
            .stoneReader(30852)
            .hunter(31281)
            .ally(31638)
            .tablets(List.of(31646, 31648, 31651, 31654, 31655, 31658))
            .letter(7094)
            .crystal(7535)
            .halishaMark(7486)
            .amulets(List.of(7269, 7300, 7331, 7362, 7393, 7424))
            .material(6482)
            .spectre(27287)
            .archon(27220)
            .rival(27279)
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
