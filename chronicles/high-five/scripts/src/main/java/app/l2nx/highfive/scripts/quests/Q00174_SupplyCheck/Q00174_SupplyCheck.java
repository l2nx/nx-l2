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
package app.l2nx.highfive.scripts.quests.Q00174_SupplyCheck;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.ai.others.NewbieGuide.NewbieGuide;
import lombok.RequiredArgsConstructor;

/**
 * Supply Check (174)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00174_SupplyCheck implements Script {
    // NPCs
    private static final int NIKA = 32167;
    private static final int BENIS = 32170;
    private static final int MARCELA = 32173;

    // Items
    private static final int WAREHOUSE_MANIFEST = 9792;
    private static final int GROCERY_STORE_MANIFEST = 9793;
    private static final int[] REWARD = {
        23, // Wooden Breastplate
        43, // Wooden Helmet
        49, // Gloves
        2386, // Wooden Gaiters
        37, // Leather Shoes
    };

    // Misc
    private static final int MIN_LEVEL = 2;
    private static final int GUIDE_ERRAND = 1;

    private static final int GO_TO_THE_WAREHOUSE = 1;
    private static final int BRING_THE_WAREHOUSE_MANIFEST = 2;
    private static final int GO_TO_THE_GROCERY_STORE = 3;
    private static final int BRING_THE_GROCERY_MANIFEST = 4;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 174).items(WAREHOUSE_MANIFEST, GROCERY_STORE_MANIFEST);

        quest.start(MARCELA)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32173-02.htm")
                .offer("32173-01.htm")
                .accept("32173-03.htm");
        quest.talk(MARCELA).atStep(GO_TO_THE_WAREHOUSE).open("32173-04.html");
        quest.talk(MARCELA).atStep(BRING_THE_WAREHOUSE_MANIFEST).run(this::takeTheWarehouseManifest);
        quest.talk(MARCELA).atStep(GO_TO_THE_GROCERY_STORE).open("32173-06.html");
        quest.talk(MARCELA).atStep(BRING_THE_GROCERY_MANIFEST).run(this::reward);

        quest.talk(BENIS).atStep(GO_TO_THE_WAREHOUSE).run(this::handOverTheWarehouseManifest);
        quest.talk(BENIS).atStep(BRING_THE_WAREHOUSE_MANIFEST).open("32170-02.html");
        quest.talk(BENIS)
                .atStep(GO_TO_THE_GROCERY_STORE, BRING_THE_GROCERY_MANIFEST)
                .open("32170-03.html");

        quest.talk(NIKA)
                .atStep(GO_TO_THE_WAREHOUSE, BRING_THE_WAREHOUSE_MANIFEST)
                .open("32167-01.html");
        quest.talk(NIKA).atStep(GO_TO_THE_GROCERY_STORE).run(this::handOverTheGroceryManifest);
        quest.talk(NIKA).atStep(BRING_THE_GROCERY_MANIFEST).open("32167-03.html");

        quest.giveAgain(items, BENIS, WAREHOUSE_MANIFEST, BRING_THE_WAREHOUSE_MANIFEST);
        quest.giveAgain(items, NIKA, GROCERY_STORE_MANIFEST, BRING_THE_GROCERY_MANIFEST);
    }

    private void handOverTheWarehouseManifest(QuestTalk talk) {
        items.give(talk.player(), WAREHOUSE_MANIFEST, 1);
        talk.progress().advanceTo(BRING_THE_WAREHOUSE_MANIFEST);
        talk.open("32170-01.html");
    }

    private void takeTheWarehouseManifest(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.has(player, WAREHOUSE_MANIFEST)) {
            talk.open("32173-04.html");
            return;
        }

        items.takeAll(player, WAREHOUSE_MANIFEST);
        talk.progress().advanceTo(GO_TO_THE_GROCERY_STORE);
        talk.open("32173-05.html");
    }

    private void handOverTheGroceryManifest(QuestTalk talk) {
        items.give(talk.player(), GROCERY_STORE_MANIFEST, 1);
        talk.progress().advanceTo(BRING_THE_GROCERY_MANIFEST);
        talk.open("32167-02.html");
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.has(player, GROCERY_STORE_MANIFEST)) {
            talk.open("32173-06.html");
            return;
        }

        for (int item : REWARD) {
            items.give(player, item, 1);
        }
        quests.rewardExperience(player, 5672, 446);
        items.rewardAdena(player, 2466);
        talk.progress().finish();
        NewbieGuide.finishErrand(player, GUIDE_ERRAND, NpcStringId.DELIVERY_DUTY_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE);
        talk.open("32173-07.html");
    }
}
