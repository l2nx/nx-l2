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
package app.l2nx.highfive.scripts.quests.Q00153_DeliverGoods;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Deliver Goods (153)
 * @author Zoey76
 * @version 1.0 Freya (11/16/2010), Based on Naia (EURO)
 */
@RequiredArgsConstructor
public final class Q00153_DeliverGoods implements Script {
    // NPCs
    private static final int JACKSON = 30002;
    private static final int SILVIA = 30003;
    private static final int ARNOLD = 30041;
    private static final int RANT = 30054;

    // Items
    private static final int DELIVERY_LIST = 1012;
    private static final int HEAVY_WOOD_BOX = 1013;
    private static final int CLOTH_BUNDLE = 1014;
    private static final int CLAY_POT = 1015;
    private static final int JACKSONS_RECEIPT = 1016;
    private static final int SILVIAS_RECEIPT = 1017;
    private static final int RANTS_RECEIPT = 1018;

    // Rewards
    private static final int SOULSHOT_NO_GRADE = 1835;
    private static final int RING_OF_KNOWLEDGE = 875;

    // Misc
    private static final int MIN_LEVEL = 2;

    private static final int DELIVER = 1;
    private static final int REPORT = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 153)
                .items(
                        DELIVERY_LIST,
                        HEAVY_WOOD_BOX,
                        CLOTH_BUNDLE,
                        CLAY_POT,
                        JACKSONS_RECEIPT,
                        SILVIAS_RECEIPT,
                        RANTS_RECEIPT);

        quest.start(ARNOLD)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30041-00.htm")
                .offer("30041-01.htm")
                .accept("30041-02.html", click -> {
                    items.give(click.player(), DELIVERY_LIST, 1);
                    items.give(click.player(), HEAVY_WOOD_BOX, 1);
                    items.give(click.player(), CLOTH_BUNDLE, 1);
                    items.give(click.player(), CLAY_POT, 1);
                    click.open("30041-02.html");
                });
        quest.talk(ARNOLD).atStep(DELIVER).open("30041-03.html");
        quest.talk(ARNOLD).atStep(REPORT).run(this::reward);

        quest.talk(JACKSON).atAnyStep().run(talk -> {
            final boolean delivered = handOver(talk, HEAVY_WOOD_BOX, JACKSONS_RECEIPT);
            answer(talk, delivered ? "30002-01.html" : "30002-02.html");
        });
        quest.talk(SILVIA).atAnyStep().run(talk -> {
            final boolean delivered = handOver(talk, CLOTH_BUNDLE, SILVIAS_RECEIPT);
            if (delivered) {
                items.give(talk.player(), SOULSHOT_NO_GRADE, 3);
            }
            answer(talk, delivered ? "30003-01.html" : "30003-02.html");
        });
        quest.talk(RANT).atAnyStep().run(talk -> {
            final boolean delivered = handOver(talk, CLAY_POT, RANTS_RECEIPT);
            answer(talk, delivered ? "30054-01.html" : "30054-02.html");
        });
    }

    /** @return whether the goods changed hands now */
    private boolean handOver(QuestTalk talk, int goods, int receipt) {
        if (!items.has(talk.player(), goods)) {
            return false;
        }

        items.takeAll(talk.player(), goods);
        items.give(talk.player(), receipt, 1);
        return true;
    }

    private void answer(QuestTalk talk, String page) {
        if (talk.progress().isAtStep(DELIVER)
                && items.hasAll(talk.player(), JACKSONS_RECEIPT, SILVIAS_RECEIPT, RANTS_RECEIPT)) {
            talk.progress().advanceTo(REPORT);
        }
        talk.open(page);
    }

    private void reward(QuestTalk talk) {
        // Two rings, one at a time.
        items.give(talk.player(), RING_OF_KNOWLEDGE, 1);
        items.give(talk.player(), RING_OF_KNOWLEDGE, 1);
        quests.rewardExperience(talk.player(), 600, 0);
        talk.progress().finish();
        talk.open("30041-04.html");
    }
}
