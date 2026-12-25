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
package app.l2nx.highfive.scripts.quests.Q00005_MinersFavor;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.ai.others.NewbieGuide.NewbieGuide;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Miner's Favor (5)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00005_MinersFavor implements Script {
    // NPCs
    private static final int BOLTER = 30554;
    private static final int SHARI = 30517;
    private static final int GARITA = 30518;
    private static final int REED = 30520;
    private static final int BRUNON = 30526;

    // Items
    private static final int BOLTERS_LIST = 1547;
    private static final int MINING_BOOTS = 1548;
    private static final int MINERS_PICK = 1549;
    private static final int BOOMBOOM_POWDER = 1550;
    private static final int REDSTONE_BEER = 1551;
    private static final int BOLTERS_SMELLY_SOCKS = 1552;
    private static final int NECKLACE = 906;

    // Misc
    private static final int MIN_LEVEL = 2;
    private static final int GUIDE_ERRAND = 1;
    private static final Map<Integer, Integer> SHOPS = Map.of(
            REED, REDSTONE_BEER,
            SHARI, BOOMBOOM_POWDER,
            GARITA, MINING_BOOTS);
    private static final QuestCounter SOCKS_SHOWN = QuestCounter.named("socksShown");

    private static final int FETCH_THE_SUPPLIES = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 5)
                .items(BOLTERS_LIST, MINING_BOOTS, MINERS_PICK, BOOMBOOM_POWDER, REDSTONE_BEER, BOLTERS_SMELLY_SOCKS);

        quest.start(BOLTER)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30554-01.html")
                .offer("30554-02.htm")
                .accept("30554-03.htm", this::begin);
        quest.link(BOLTER, "30554-05.html").atStep(FETCH_THE_SUPPLIES).open();
        quest.talk(BOLTER).atStep(FETCH_THE_SUPPLIES).open("30554-04.html");
        quest.talk(BOLTER).atStep(RETURN).run(this::reward);

        quest.talk(BRUNON).atStep(FETCH_THE_SUPPLIES, RETURN).run(this::visitTheSmith);
        quest.link(BRUNON, "30526-02.html").atStep(FETCH_THE_SUPPLIES, RETURN).run(this::showTheSocks);

        SHOPS.forEach((shop, supply) ->
                quest.talk(shop).atStep(FETCH_THE_SUPPLIES, RETURN).run(talk -> buy(talk, supply)));

        quest.giveAgain(
                items, BOLTER, BOLTERS_SMELLY_SOCKS, progress -> progress.get(SOCKS_SHOWN) == 0, FETCH_THE_SUPPLIES);
        quest.giveAgain(items, BRUNON, MINERS_PICK, progress -> progress.get(SOCKS_SHOWN) > 0, FETCH_THE_SUPPLIES);
    }

    private void begin(QuestClick click) {
        items.give(click.player(), BOLTERS_LIST, 1);
        items.give(click.player(), BOLTERS_SMELLY_SOCKS, 1);
        click.open("30554-03.htm");
    }

    private void visitTheSmith(QuestTalk talk) {
        if (!items.has(talk.player(), MINERS_PICK)) {
            talk.open("30526-01.html");
            return;
        }

        // A pick given again may be the last of the supplies.
        checkTheSupplies(talk.player(), talk.progress());
        talk.open("30526-03.html");
    }

    private void showTheSocks(QuestClick click) {
        final Player player = click.player();
        if (!items.has(player, BOLTERS_SMELLY_SOCKS)) {
            click.open("30526-04.html");
            return;
        }

        items.takeAll(player, BOLTERS_SMELLY_SOCKS);
        items.give(player, MINERS_PICK, 1);
        click.progress().set(SOCKS_SHOWN, 1);
        checkTheSupplies(player, click.progress());
        click.open("30526-02.html");
    }

    private void buy(QuestTalk talk, int supply) {
        final Player player = talk.player();
        if (items.has(player, supply)) {
            talk.open(talk.npc().getId() + "-02.html");
            return;
        }

        items.giveQuestItem(player, supply, 1);
        checkTheSupplies(player, talk.progress());
        talk.open(talk.npc().getId() + "-01.html");
    }

    private void checkTheSupplies(Player player, QuestProgress progress) {
        if (progress.isAtStep(FETCH_THE_SUPPLIES)
                && items.hasAll(player, MINING_BOOTS, MINERS_PICK, BOOMBOOM_POWDER, REDSTONE_BEER)) {
            progress.advanceTo(RETURN);
        }
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        items.give(player, NECKLACE, 1);
        quests.rewardExperience(player, 5672, 446);
        items.rewardAdena(player, 2466);
        talk.progress().finish();
        NewbieGuide.finishErrand(player, GUIDE_ERRAND, NpcStringId.DELIVERY_DUTY_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE);
        talk.open("30554-06.html");
    }
}
