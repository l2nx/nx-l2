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
package app.l2nx.highfive.scripts.quests.Q00099_SagaOfTheFortuneSeeker;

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
 * Saga of the Fortune Seeker (99)
 * @author Emperorc
 */
@RequiredArgsConstructor
public final class Q00099_SagaOfTheFortuneSeeker implements Script {
    private static final Saga SAGA = Saga.builder()
            .questId(99)
            .classes(Map.of(PlayerClass.BOUNTY_HUNTER, PlayerClass.FORTUNE_SEEKER))
            .firstLine(9950)
            .master(31594)
            .crystalSmith(31623)
            .informant(31600)
            .stoneReader(31600)
            .hunter(31600)
            .ally(31601)
            .tablets(List.of(31646, 31649, 31650, 31654, 31655, 31657))
            .letter(7109)
            .crystal(7608)
            .halishaMark(7514)
            .amulets(List.of(7297, 7328, 7359, 7390, 7421, 7452))
            .spectre(27259)
            .archon(27248)
            .rival(27309)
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
