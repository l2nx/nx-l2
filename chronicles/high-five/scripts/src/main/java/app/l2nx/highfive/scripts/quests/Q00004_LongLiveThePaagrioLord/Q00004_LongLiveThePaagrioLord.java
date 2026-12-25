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
package app.l2nx.highfive.scripts.quests.Q00004_LongLiveThePaagrioLord;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.ai.others.NewbieGuide.NewbieGuide;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Long Live the Pa'agrio Lord (4)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00004_LongLiveThePaagrioLord implements Script {
    // NPCs
    private static final int KUNAI = 30559;
    private static final int USKA = 30560;
    private static final int GROOKIN = 30562;
    private static final int VARKEES = 30566;
    private static final int NAKUSIN = 30578;
    private static final int HESTUI = 30585;
    private static final int URUTU = 30587;

    // Items
    private static final int CLUB = 4;
    private static final int HONEY_KHANDAR = 1541;
    private static final int BEAR_FUR_CLOAK = 1542;
    private static final int BLOODY_AXE = 1543;
    private static final int ANCESTOR_SKULL = 1544;
    private static final int SPIDER_DUST = 1545;
    private static final int DEEP_SEA_ORB = 1546;

    // Misc
    private static final int MIN_LEVEL = 2;
    private static final int GUIDE_ERRAND = 1;
    private static final Map<Integer, Integer> TRIBUTES = Map.of(
            VARKEES, HONEY_KHANDAR,
            URUTU, DEEP_SEA_ORB,
            HESTUI, BEAR_FUR_CLOAK,
            KUNAI, SPIDER_DUST,
            USKA, ANCESTOR_SKULL,
            GROOKIN, BLOODY_AXE);

    private static final int GATHER_THE_GIFTS = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 4)
                .items(HONEY_KHANDAR, BEAR_FUR_CLOAK, BLOODY_AXE, ANCESTOR_SKULL, SPIDER_DUST, DEEP_SEA_ORB);

        quest.start(NAKUSIN)
                .requires(player -> player.getRace() == Race.ORC, "30578-00.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30578-01.htm")
                .offer("30578-02.htm")
                .accept("30578-03.htm");
        quest.link(NAKUSIN, "30578-05.html").atStep(GATHER_THE_GIFTS).open();
        quest.talk(NAKUSIN).atStep(GATHER_THE_GIFTS).open("30578-04.html");
        quest.talk(NAKUSIN).atStep(RETURN).run(this::reward);

        TRIBUTES.forEach((tribe, gift) ->
                quest.talk(tribe).atStep(GATHER_THE_GIFTS, RETURN).run(talk -> collect(talk, gift)));
    }

    private void collect(QuestTalk talk, int gift) {
        final Player player = talk.player();
        if (items.has(player, gift)) {
            talk.open(talk.npc().getId() + "-02.html");
            return;
        }

        items.giveQuestItem(player, gift, 1);
        if (talk.progress().isAtStep(GATHER_THE_GIFTS)
                && TRIBUTES.values().stream().allMatch(tribute -> items.has(player, tribute))) {
            talk.progress().advanceTo(RETURN);
        }
        talk.open(talk.npc().getId() + "-01.html");
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        items.give(player, CLUB, 1);
        quests.rewardExperience(player, 4254, 335);
        items.rewardAdena(player, 1850);
        talk.progress().finish();
        NewbieGuide.finishErrand(player, GUIDE_ERRAND, NpcStringId.DELIVERY_DUTY_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE);
        talk.open("30578-06.html");
    }
}
