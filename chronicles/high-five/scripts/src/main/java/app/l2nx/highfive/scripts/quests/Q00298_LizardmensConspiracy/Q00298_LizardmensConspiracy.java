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
package app.l2nx.highfive.scripts.quests.Q00298_LizardmensConspiracy;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Lizardmen's Conspiracy (298)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00298_LizardmensConspiracy implements Script {
    // NPCs
    private static final int GUARD_PRAGA = 30333;
    private static final int MAGISTER_ROHMER = 30344;

    // Items
    private static final int PATROLS_REPORT = 7182;
    private static final int SHINING_GEM = 7183;
    private static final int SHINING_RED_GEM = 7184;

    // Monsters
    private static final Map<Integer, Double> CHANCES_OF_A_GEM = Map.of(
            20922, 0.49, // Maille Lizardman Warrior
            20923, 0.70, // Maille Lizardman Shaman
            20924, 0.75); // Maille Lizardman Matriarch
    private static final Map<Integer, Double> CHANCES_OF_A_RED_GEM = Map.of(
            20926, 0.54, // Giant Araneid
            20927, 0.64); // King Araneid

    // Misc
    private static final int MIN_LEVEL = 25;
    private static final int GEMS = 50;

    private static final int BRING_THE_REPORT = 1;
    private static final int COLLECT = 2;
    private static final int RETURN = 3;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 298).items(PATROLS_REPORT, SHINING_GEM, SHINING_RED_GEM);

        quest.start(GUARD_PRAGA)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30333-02.htm")
                .offer("30333-01.htm")
                .accept("30333-03.htm", click -> {
                    items.give(click.player(), PATROLS_REPORT, 1);
                    click.open("30333-03.htm");
                });
        quest.talk(GUARD_PRAGA).atStep(BRING_THE_REPORT).run(this::sendToRohmer);
        quest.talk(MAGISTER_ROHMER).atStep(BRING_THE_REPORT).open("30344-01.html");
        quest.talk(MAGISTER_ROHMER).atStep(COLLECT).open("30344-02.html");
        quest.talk(MAGISTER_ROHMER).atStep(RETURN).open("30344-03.html");
        quest.link(MAGISTER_ROHMER, "30344-04.html").atStep(BRING_THE_REPORT).run(this::takeTheReport);
        quest.link(MAGISTER_ROHMER, "30344-06.html").atAnyStep().run(this::finish);

        CHANCES_OF_A_GEM.forEach((monster, chance) -> registerHunt(quest, monster, SHINING_GEM, chance));
        CHANCES_OF_A_RED_GEM.forEach((monster, chance) -> registerHunt(quest, monster, SHINING_RED_GEM, chance));
    }

    private void registerHunt(QuestRegistration quest, int monster, int gem, double chance) {
        quest.kill(monster)
                .atStep(COLLECT)
                .byRandomMember(player -> items.count(player, gem) < GEMS)
                .run(kill -> collect(kill, gem, chance));
    }

    /** Rohmer sends who has lost the report back for another. */
    private void sendToRohmer(QuestTalk talk) {
        if (!items.has(talk.player(), PATROLS_REPORT)) {
            items.give(talk.player(), PATROLS_REPORT, 1);
        }
        talk.open("30333-04.html");
    }

    private void takeTheReport(QuestClick click) {
        if (!items.has(click.player(), PATROLS_REPORT)) {
            click.open("30344-05.html");
            return;
        }

        items.takeAll(click.player(), PATROLS_REPORT);
        click.progress().advanceTo(COLLECT);
        click.open("30344-04.html");
    }

    private void collect(QuestKill kill, int gem, double chance) {
        if (items.collectUntil(kill.player(), kill.npc(), gem, 1, GEMS, chance, this::hasAll)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void finish(QuestClick click) {
        if (!click.progress().isAtStep(RETURN)) {
            click.open("30344-07.html");
            return;
        }

        quests.rewardExperience(click.player(), 0, 42000);
        click.progress().finishRepeatable();
        click.open("30344-06.html");
    }

    private boolean hasAll(Player player) {
        return (items.count(player, SHINING_GEM) >= GEMS) && (items.count(player, SHINING_RED_GEM) >= GEMS);
    }
}
