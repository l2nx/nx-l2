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
package app.l2nx.highfive.scripts.quests.Q00132_MatrasCuriosity;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Matras' Curiosity (132)
 * @author GKR, Gladicek
 */
@RequiredArgsConstructor
public final class Q00132_MatrasCuriosity implements Script {
    // NPCs
    private static final int MATRAS = 32245;
    private static final int DEMON_PRINCE = 25540;
    private static final int RANKU = 25542;

    // Items
    private static final int FIRE = 10521;
    private static final int WATER = 10522;
    private static final int EARTH = 10523;
    private static final int WIND = 10524;
    private static final int DARKNESS = 10525;
    private static final int DIVINITY = 10526;
    private static final int[] ORES = {FIRE, WATER, EARTH, WIND, DARKNESS, DIVINITY};
    private static final int BLUEPRINT_RANKU = 9800;
    private static final int BLUEPRINT_PRINCE = 9801;

    // Misc
    private static final int MIN_LEVEL = 76;

    private static final int FIND_THE_BLUEPRINTS = 1;
    private static final int BRING_THE_BLUEPRINTS = 2;
    private static final int WAIT_FOR_THE_CHECK = 3;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 132).items(BLUEPRINT_RANKU, BLUEPRINT_PRINCE);

        quest.start(MATRAS)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32245-02.htm")
                .offer("32245-01.htm")
                .accept("32245-03.htm");
        quest.talk(MATRAS).atStep(FIND_THE_BLUEPRINTS, BRING_THE_BLUEPRINTS).run(this::handOver);
        quest.talk(MATRAS).atStep(WAIT_FOR_THE_CHECK).open("32245-06.htm");
        quest.link(MATRAS, "32245-07.htm").atStep(WAIT_FOR_THE_CHECK).run(this::reward);

        hunt(quest, DEMON_PRINCE, BLUEPRINT_PRINCE);
        hunt(quest, RANKU, BLUEPRINT_RANKU);
    }

    /** Also at the next step: who has lost a blueprint since then finds it again. */
    private void hunt(QuestRegistration quest, int raid, int blueprint) {
        quest.kill(raid)
                .atStep(FIND_THE_BLUEPRINTS, BRING_THE_BLUEPRINTS)
                .byRandomMember(player -> !items.has(player, blueprint))
                .run(kill -> find(kill, blueprint));
    }

    private void find(QuestKill kill, int blueprint) {
        items.give(kill.player(), blueprint, 1);
        if (kill.progress().isAtStep(FIND_THE_BLUEPRINTS)
                && items.hasAll(kill.player(), BLUEPRINT_RANKU, BLUEPRINT_PRINCE)) {
            kill.progress().advanceTo(BRING_THE_BLUEPRINTS);
        } else {
            quests.playFound(kill.player());
        }
    }

    private void handOver(QuestTalk talk) {
        if (items.take(talk.player(), List.of(Items.item(BLUEPRINT_RANKU, 1), Items.item(BLUEPRINT_PRINCE, 1)))) {
            talk.progress().advanceTo(WAIT_FOR_THE_CHECK);
            talk.open("32245-05.htm");
        } else {
            talk.open("32245-04.htm");
        }
    }

    private void reward(QuestClick click) {
        items.rewardAdena(click.player(), 65884);
        quests.rewardExperience(click.player(), 50541, 5094);
        for (int ore : ORES) {
            items.give(click.player(), ore, 1);
        }
        click.progress().finish();
        click.open("32245-07.htm");
    }
}
