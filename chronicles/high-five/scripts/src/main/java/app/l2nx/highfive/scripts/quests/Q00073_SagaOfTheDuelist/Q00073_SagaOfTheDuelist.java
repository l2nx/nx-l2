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
package app.l2nx.highfive.scripts.quests.Q00073_SagaOfTheDuelist;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.saga.Saga;
import app.l2nx.highfive.scripts.quests.saga.SagaCourse;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Saga of the Duelist (73)
 * @author Emperorc
 */
@RequiredArgsConstructor
public final class Q00073_SagaOfTheDuelist implements Script {
    private static final int TUNATUN = 31537;
    private static final int TOP_QUALITY_MEAT = 7546;
    private static final int BRING_AN_ICE_CRYSTAL = 3;

    private static final Saga SAGA = Saga.builder()
            .questId(73)
            .classes(Map.of(PlayerClass.GLADIATOR, PlayerClass.DUELIST))
            .firstLine(7350)
            .master(30849)
            .crystalSmith(31624)
            .informant(31226)
            .stoneReader(31331)
            .hunter(31277)
            .ally(31639)
            .tablets(List.of(31646, 31647, 31653, 31654, 31655, 31656))
            .letter(7096)
            .crystal(7537)
            .halishaMark(7488)
            .amulets(List.of(7271, 7302, 7333, 7364, 7395, 7426))
            .material(TOP_QUALITY_MEAT)
            .spectre(27289)
            .archon(27222)
            .rival(27281)
            .spectrePlace(new Location(164650, -74121, -2871))
            .rivalPlace(new Location(47429, -56923, -2383))
            .allyPlace(new Location(47391, -56929, -2370))
            .build();

    private final SagaCourse course;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, SAGA, TOP_QUALITY_MEAT)
                .talk(TUNATUN)
                .atStep(BRING_AN_ICE_CRYSTAL)
                .run(this::giveMeat);
    }

    private void giveMeat(QuestTalk talk) {
        if (items.has(talk.player(), TOP_QUALITY_MEAT)) {
            talk.open("tunatun_02.htm");
        } else {
            items.give(talk.player(), TOP_QUALITY_MEAT, 1);
            talk.open("tunatun_01.htm");
        }
    }
}
