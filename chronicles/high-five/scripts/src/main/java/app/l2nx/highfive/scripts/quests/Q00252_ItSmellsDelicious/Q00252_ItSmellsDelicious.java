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
package app.l2nx.highfive.scripts.quests.Q00252_ItSmellsDelicious;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * It Smells Delicious! (252)<br>
 * Updated by corbin12, thanks VlLight for help.
 * @author Dumpster, jurchiks
 */
@RequiredArgsConstructor
public final class Q00252_ItSmellsDelicious implements Script {
    // NPC
    private static final int STAN = 30200;

    // Items
    private static final int DIARY = 15500;
    private static final int COOKBOOK_PAGE = 15501;

    // Monsters
    private static final int[] MOBS = {22786, 22787, 22788};
    private static final int CHEF = 18908;

    // Misc
    private static final int MIN_LEVEL = 82;
    private static final double DIARY_CHANCE = 0.599;
    private static final int DIARY_MAX_COUNT = 10;
    private static final double COOKBOOK_PAGE_CHANCE = 0.36;
    private static final int COOKBOOK_PAGE_MAX_COUNT = 5;

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 252).items(DIARY, COOKBOOK_PAGE);

        quest.start(STAN)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30200-02.htm")
                .offer("30200-01.htm")
                .pages("30200-04.htm")
                .accept("30200-05.htm");
        quest.talk(STAN).atStep(COLLECT).open("30200-06.html");
        quest.talk(STAN).atStep(RETURN).run(this::showFinds);
        quest.link(STAN, "30200-08.html").atStep(RETURN).run(this::reward);
        quest.talkAfterwards(STAN).open("30200-03.html");

        // Only the killer gets the page of the chef.
        quest.kill(CHEF).atStep(COLLECT).byKiller().run(this::collectPage);
        quest.kill(MOBS)
                .atStep(COLLECT)
                .byRandomMember(member -> !hasAllDiaries(member))
                .run(this::collectDiary);
    }

    private void collectPage(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), COOKBOOK_PAGE, 1, COOKBOOK_PAGE_MAX_COUNT, COOKBOOK_PAGE_CHANCE)
                && hasAllDiaries(kill.player())) {
            kill.progress().advanceTo(RETURN);
        }
    }

    private void collectDiary(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), DIARY, 1, DIARY_MAX_COUNT, DIARY_CHANCE)
                && hasAllPages(kill.player())) {
            kill.progress().advanceTo(RETURN);
        }
    }

    private void showFinds(QuestTalk talk) {
        if (hasAllDiaries(talk.player()) && hasAllPages(talk.player())) {
            talk.open("30200-07.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void reward(QuestClick click) {
        items.rewardAdena(click.player(), 147656);
        quests.rewardExperience(click.player(), 716238, 78324);
        click.progress().finish();
        click.open("30200-08.html");
    }

    private boolean hasAllDiaries(Player player) {
        return items.count(player, DIARY) >= DIARY_MAX_COUNT;
    }

    private boolean hasAllPages(Player player) {
        return items.count(player, COOKBOOK_PAGE) >= COOKBOOK_PAGE_MAX_COUNT;
    }
}
