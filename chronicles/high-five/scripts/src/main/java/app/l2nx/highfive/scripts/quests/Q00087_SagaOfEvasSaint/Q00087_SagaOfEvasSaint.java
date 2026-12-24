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
package app.l2nx.highfive.scripts.quests.Q00087_SagaOfEvasSaint;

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
 * Saga of Eva's Saint (87)
 * @author Emperorc
 */
@RequiredArgsConstructor
public final class Q00087_SagaOfEvasSaint implements Script {
    private static final Saga SAGA = Saga.builder()
            .questId(87)
            .classes(Map.of(PlayerClass.ELDER, PlayerClass.EVA_SAINT))
            .firstLine(8750)
            .master(30191)
            .crystalSmith(31626)
            .informant(31588)
            .stoneReader(31280)
            .hunter(31280)
            .ally(31620)
            .tablets(List.of(31646, 31649, 31653, 31654, 31655, 31657))
            .letter(7088)
            .crystal(7524)
            .halishaMark(7502)
            .amulets(List.of(7285, 7316, 7347, 7378, 7409, 7440))
            .spectre(27266)
            .archon(27236)
            .rival(27276)
            .spectrePlace(new Location(164650, -74121, -2871))
            .rivalPlace(new Location(46087, -36372, -1685))
            .allyPlace(new Location(46066, -36396, -1685))
            .build();

    private final SagaCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, SAGA);
    }
}
