/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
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
package app.l2nx.highfive.scripts.ai.others.TerritoryManagers;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.RankChanges;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.mechanics.script.State;
import app.l2nx.highfive.rank.Ranks;
import app.l2nx.highfive.shop.Multisells;
import app.l2nx.highfive.territory.WarPointsOfPlayers;
import java.util.List;

/**
 * @author Zoey76
 * @version 1.1
 */
public class TerritoryManagers extends Script {
    private static final int[] preciousSoul1ItemIds = {7587, 7588, 7589, 7597, 7598, 7599};
    private static final int[] preciousSoul2ItemIds = {7595};
    private static final int[] preciousSoul3ItemIds = {7678, 7591, 7592, 7593};

    private TerritoryManagers() {
        for (int i = 0; i < 9; i++) {
            addFirstTalkId(36490 + i);
            addTalkId(36490 + i);
            addStartNpc(36490 + i);
        }
    }

    @Override
    public String onFirstTalk(Npc npc, Player player) {
        if ((player.getPlayerClass().level() < 2) || (player.getLevel() < 40)) {
            return "36490-08.html";
        }

        return npc.getId() + ".html";
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        String htmltext = null;
        final int npcId = npc.getId();
        final int itemId = 13757 + (npcId - 36490);
        final int territoryId = 81 + (npcId - 36490);
        switch (event) {
            case "36490-03.html": {
                htmltext = event;
                break;
            }
            case "36490-04.html": {
                final HtmlDialog html = new HtmlDialog(npc.getObjectId());
                html.setFile(player, "data/scripts/ai/others/TerritoryManagers/36490-04.html");
                html.replace(
                        "%badge%",
                        String.valueOf(TerritoryWarManager.getInstance().getMinTwBadgeForNobless()));
                player.showHtml(html);
                break;
            }
            case "BuyProducts": {
                if (player.getInventory().getItemByItemId(itemId) != null) {
                    final int multiSellId = 364900001 + ((npcId - 36490) * 10000);
                    Multisells.getInstance().open(npc, player, multiSellId);
                } else {
                    htmltext = "36490-02.html";
                }
                break;
            }
            case "MakeMeNoble": {
                final List<ItemHolder> badges = List.of(
                        new ItemHolder(itemId, TerritoryWarManager.getInstance().getMinTwBadgeForNobless()));
                if (Ranks.isNoble(player)) {
                    htmltext = "36490-05.html";
                } else if (player.getLevel() < 75) {
                    htmltext = "36490-06.html";
                } else if (!Items.chargeAll(ItemProcessType.FEE, player, badges, npc)) {
                    htmltext = "36490-02.html";
                } else {
                    // Possessor of a Precious Soul - 1 (241)
                    processNoblesseQuest(player, 241, preciousSoul1ItemIds);

                    // Possessor of a Precious Soul - 2 (242)
                    processNoblesseQuest(player, 242, preciousSoul2ItemIds);

                    // Possessor of a Precious Soul - 3 (246)
                    processNoblesseQuest(player, 246, preciousSoul3ItemIds);

                    // Possessor of a Precious Soul - 4 (247)
                    processNoblesseQuest(player, 247, null);

                    Items.grant(ItemProcessType.REWARD, player, 7694, 1, npc);

                    RankChanges.setNoble(player, true);
                    player.updateUserInfo();

                    // Seeds of Chaos (236) for Kamael, Mimir's Elixir (235) otherwise.
                    final Quest q = ScriptManager.getInstance().getQuest((player.getRace() == Race.KAMAEL) ? 236 : 235);
                    if (q != null) {
                        QuestState qs = player.getQuestState(q.getName());
                        if (qs == null) {
                            qs = q.newQuestState(player);
                            qs.setState(State.STARTED);
                        }

                        qs.exitQuest(false);
                    }

                    // Caradine's Letter
                    deleteIfExist(player, 7678, npc);

                    // Caradine's Letter
                    deleteIfExist(player, 7679, npc);

                    // Star of Destiny
                    deleteIfExist(player, 5011, npc);

                    // Virgil's Letter
                    deleteIfExist(player, 1239, npc);

                    // Arkenia's Letter
                    deleteIfExist(player, 1246, npc);
                }
                break;
            }
            case "CalcRewards": {
                final int[] reward = TerritoryWarManager.getInstance().calcReward(player);
                final HtmlDialog html = new HtmlDialog(npc.getObjectId());
                if (TerritoryWarManager.getInstance().isTWInProgress() || (reward[0] == 0)) {
                    html.setFile(player, "data/scripts/ai/others/TerritoryManagers/reward-0a.html");
                } else if (reward[0] != territoryId) {
                    html.setFile(player, "data/scripts/ai/others/TerritoryManagers/reward-0b.html");
                    html.replace(
                            "%castle%",
                            CastleManager.getInstance()
                                    .getCastleById(reward[0] - 80)
                                    .getName());
                } else if (reward[1] == 0) {
                    html.setFile(player, "data/scripts/ai/others/TerritoryManagers/reward-0a.html");
                } else {
                    html.setFile(player, "data/scripts/ai/others/TerritoryManagers/reward-1.html");
                    html.replace(
                            "%castle%",
                            CastleManager.getInstance()
                                    .getCastleById(reward[0] - 80)
                                    .getName());
                    html.replace("%badge%", String.valueOf(reward[1]));
                    html.replace("%adena%", String.valueOf(reward[1] * 5000));
                }

                html.replace("%territoryId%", String.valueOf(territoryId));
                html.replace("%objectId%", String.valueOf(npc.getObjectId()));
                player.showHtml(html);
                player.tell(ActionCancelled.INSTANCE);
                break;
            }
            case "ReceiveRewards": {
                final Integer mappedBadge = TerritoryWarManager.TERRITORY_ITEM_IDS.get(territoryId);
                final int badgeId = (mappedBadge != null) ? mappedBadge : 57;

                final int[] reward = TerritoryWarManager.getInstance().calcReward(player);
                final HtmlDialog html = new HtmlDialog(npc.getObjectId());
                if (TerritoryWarManager.getInstance().isTWInProgress() || (reward[0] == 0)) {
                    html.setFile(player, "data/scripts/ai/others/TerritoryManagers/reward-0a.html");
                } else if (reward[0] != territoryId) {
                    html.setFile(player, "data/scripts/ai/others/TerritoryManagers/reward-0b.html");
                    html.replace(
                            "%castle%",
                            CastleManager.getInstance()
                                    .getCastleById(reward[0] - 80)
                                    .getName());
                } else if (reward[1] == 0) {
                    html.setFile(player, "data/scripts/ai/others/TerritoryManagers/reward-0a.html");
                } else {
                    html.setFile(player, "data/scripts/ai/others/TerritoryManagers/reward-2.html");
                    Items.grant(ItemProcessType.REWARD, player, badgeId, reward[1], npc);
                    Items.grant(ItemProcessType.REWARD, player, Inventory.ADENA_ID, reward[1] * 5000, npc);
                    WarPointsOfPlayers.take(player);
                }

                html.replace("%objectId%", String.valueOf(npc.getObjectId()));
                player.showHtml(html);
                player.tell(ActionCancelled.INSTANCE);
                break;
            }
            default: {
                htmltext = event;
                break;
            }
        }

        return htmltext;
    }

    /** Completes the quest unless done, taking {@code itemIds} first; {@code null} takes none. */
    private void processNoblesseQuest(Player player, int questId, int[] itemIds) {
        final Quest q = ScriptManager.getInstance().getQuest(questId);
        if (q == null) {
            return;
        }

        QuestState qs = player.getQuestState(q.getName());
        if (qs == null) {
            qs = q.newQuestState(player);
            qs.setState(State.STARTED);
        }

        if (!qs.isCompleted()) {
            if (itemIds != null) {
                for (int itemId : itemIds) {
                    takeItems(player, itemId, -1);
                }
            }

            qs.exitQuest(false);
        }
    }

    private void deleteIfExist(Player player, int itemId, Npc npc) {
        final long held = player.getInventory().getInventoryItemCount(itemId, -1);
        Items.charge(ItemProcessType.DESTROY, player, itemId, held, npc);
    }

    public static void main(String[] args) {
        new TerritoryManagers();
    }
}
