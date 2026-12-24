/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.scripts.custom.NoblessMaster;

import app.l2nx.highfive.config.custom.NoblessMasterConfig;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.RankChanges;
import app.l2nx.highfive.mechanics.script.QuestSound;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.rank.Ranks;

/**
 * @author Mobius
 */
public class NoblessMaster extends Script {
    // Item
    private static final int NOBLESS_TIARA = 7694;

    private NoblessMaster() {
        addStartNpc(NoblessMasterConfig.NOBLESS_MASTER_NPCID);
        addTalkId(NoblessMasterConfig.NOBLESS_MASTER_NPCID);
        addFirstTalkId(NoblessMasterConfig.NOBLESS_MASTER_NPCID);
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        if (!NoblessMasterConfig.NOBLESS_MASTER_ENABLED) {
            return null;
        }

        switch (event) {
            case "noblesse": {
                if (Ranks.isNoble(player)) {
                    return "1003000-3.htm";
                }

                if (player.getLevel() < NoblessMasterConfig.NOBLESS_MASTER_LEVEL_REQUIREMENT) {
                    return "1003000-2.htm";
                }

                if (NoblessMasterConfig.NOBLESS_MASTER_ITEM_COUNT > 0) {
                    if (getQuestItemsCount(player, NoblessMasterConfig.NOBLESS_MASTER_ITEM_ID)
                            < NoblessMasterConfig.NOBLESS_MASTER_ITEM_COUNT) {
                        final MessageShownBuilder msg =
                                MessageShown.builder(MessageKey.S2_UNIT_S_OF_THE_ITEM_S1_IS_ARE_REQUIRED);
                        msg.item(NoblessMasterConfig.NOBLESS_MASTER_ITEM_ID);
                        msg.number(NoblessMasterConfig.NOBLESS_MASTER_ITEM_COUNT);
                        player.tell(msg.build());
                        return "1003000-4.htm";
                    }

                    takeItems(
                            player,
                            NoblessMasterConfig.NOBLESS_MASTER_ITEM_ID,
                            NoblessMasterConfig.NOBLESS_MASTER_ITEM_COUNT);
                }

                if (NoblessMasterConfig.NOBLESS_MASTER_REWARD_TIARA) {
                    giveItems(player, NOBLESS_TIARA, 1);
                }

                RankChanges.setNoble(player, true);
                player.tell(QuestSound.ITEMSOUND_QUEST_FINISH.getEvent());
                return "1003000-1.htm";
            }
        }

        return null;
    }

    @Override
    public String onFirstTalk(Npc npc, Player player) {
        return "1003000.htm";
    }

    public static void main(String[] args) {
        new NoblessMaster();
    }
}
