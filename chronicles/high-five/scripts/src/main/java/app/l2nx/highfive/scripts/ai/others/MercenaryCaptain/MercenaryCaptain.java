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
package app.l2nx.highfive.scripts.ai.others.MercenaryCaptain;

import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.managers.TerritoryWarManager.Territory;
import app.l2nx.highfive.managers.TerritoryWarManager.TerritoryNPCSpawn;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.npcservice.NpcService;
import app.l2nx.highfive.npcservice.NpcServices;
import app.l2nx.highfive.shop.Multisells;
import app.l2nx.highfive.territory.view.TerritoryWarShown;
import java.util.HashMap;
import java.util.Map;
import java.util.StringTokenizer;
import lombok.extern.slf4j.Slf4j;

/**
 * @author malyelfik
 */
@Slf4j
public class MercenaryCaptain extends Script {
    private static final Map<Integer, Integer> NPCS = new HashMap<>();

    static {
        NPCS.put(36481, 13757); // Mercenary Captain (Gludio)
        NPCS.put(36482, 13758); // Mercenary Captain (Dion)
        NPCS.put(36483, 13759); // Mercenary Captain (Giran)
        NPCS.put(36484, 13760); // Mercenary Captain (Oren)
        NPCS.put(36485, 13761); // Mercenary Captain (Aden)
        NPCS.put(36486, 13762); // Mercenary Captain (Innadril)
        NPCS.put(36487, 13763); // Mercenary Captain (Goddard)
        NPCS.put(36488, 13764); // Mercenary Captain (Rune)
        NPCS.put(36489, 13765); // Mercenary Captain (Schuttgart)
    }

    private static final int STRIDER_WIND = 4422;
    private static final int STRIDER_STAR = 4423;
    private static final int STRIDER_TWILIGHT = 4424;
    private static final int GUARDIAN_STRIDER = 14819;
    private static final int ELITE_MERCENARY_CERTIFICATE = 13767;
    private static final int TOP_ELITE_MERCENARY_CERTIFICATE = 13768;

    private static final int DELAY = 3600000; // 1 hour
    private static final int MIN_LEVEL = 40;
    private static final int CLASS_LEVEL = 2;

    private MercenaryCaptain() {
        for (int id : NPCS.keySet()) {
            addStartNpc(id);
            addFirstTalkId(id);
            addTalkId(id);
            addSpawnId(id);
        }

        for (Territory terr : TerritoryWarManager.getInstance().getAllTerritories()) {
            for (TerritoryNPCSpawn spawn : terr.getSpawnList()) {
                if (NPCS.containsKey(spawn.getId()) && (spawn.getNpc() != null)) {
                    onSpawn(spawn.getNpc());
                }
            }
        }
    }

    /** It comes with the owner of its castle and goes with it. */
    @Override
    public void onSpawn(Npc npc) {
        startQuestTimer("say", DELAY, npc, null, true);
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        String htmltext = null;
        if (player != null) {
            final StringTokenizer st = new StringTokenizer(event, " ");
            switch (st.nextToken()) {
                case "36481-02.html": {
                    htmltext = event;
                    break;
                }
                case "36481-03.html": {
                    final HtmlDialog html = new HtmlDialog(npc.getObjectId());
                    html.setHtml(getHtm(player, "36481-03.html"));
                    html.replace(
                            "%strider%",
                            String.valueOf(TerritoryWarManager.getInstance().getMinTwBadgeForStriders()));
                    html.replace(
                            "%gstrider%",
                            String.valueOf(TerritoryWarManager.getInstance().getMinTwBadgeForBigStrider()));
                    player.showHtml(html);
                    break;
                }
                case "territory": {
                    NpcServices.open(player, NpcService.TERRITORY_WAR_REGISTRATION, npc);
                    player.tell(TerritoryWarShown.of(npc.getCastle().getResidenceId(), player));
                    break;
                }
                case "strider": {
                    final String type = st.nextToken();
                    final int price = (type.equals("3"))
                            ? TerritoryWarManager.getInstance().getMinTwBadgeForBigStrider()
                            : TerritoryWarManager.getInstance().getMinTwBadgeForStriders();
                    final int badgeId = NPCS.get(npc.getId());
                    if (getQuestItemsCount(player, badgeId) < price) {
                        return "36481-07.html";
                    }

                    final int striderId;
                    switch (type) {
                        case "0": {
                            striderId = STRIDER_WIND;
                            break;
                        }
                        case "1": {
                            striderId = STRIDER_STAR;
                            break;
                        }
                        case "2": {
                            striderId = STRIDER_TWILIGHT;
                            break;
                        }
                        case "3": {
                            striderId = GUARDIAN_STRIDER;
                            break;
                        }
                        default: {
                            log.warn("Unknown strider type: {}", type);
                            return null;
                        }
                    }

                    takeItems(player, badgeId, price);
                    giveItems(player, striderId, 1);
                    htmltext = "36481-09.html";
                    break;
                }
                case "elite": {
                    if (!hasQuestItems(player, ELITE_MERCENARY_CERTIFICATE)) {
                        htmltext = "36481-10.html";
                    } else {
                        final int listId = 676 + npc.getCastle().getResidenceId();
                        Multisells.getInstance().open(npc, player, listId);
                    }
                    break;
                }
                case "top-elite": {
                    if (!hasQuestItems(player, TOP_ELITE_MERCENARY_CERTIFICATE)) {
                        htmltext = "36481-10.html";
                    } else {
                        final int listId = 685 + npc.getCastle().getResidenceId();
                        Multisells.getInstance().open(npc, player, listId);
                    }
                    break;
                }
            }
        } else if (event.equalsIgnoreCase("say")) {
            if (npc.isDecayed()) {
                cancelQuestTimer("say", npc, null);
            } else if (TerritoryWarManager.getInstance().isTWInProgress()) {
                npc.say(ChatType.NPC_SHOUT, NpcStringId.CHARGE_CHARGE_CHARGE);
            } else if (getRandom(2) == 0) {
                npc.say(
                        ChatType.NPC_SHOUT,
                        NpcStringId
                                .COURAGE_AMBITION_PASSION_MERCENARIES_WHO_WANT_TO_REALIZE_THEIR_DREAM_OF_FIGHTING_IN_THE_TERRITORY_WAR_COME_TO_ME_FORTUNE_AND_GLORY_ARE_WAITING_FOR_YOU);
            } else {
                npc.say(
                        ChatType.NPC_SHOUT,
                        NpcStringId
                                .DO_YOU_WISH_TO_FIGHT_ARE_YOU_AFRAID_NO_MATTER_HOW_HARD_YOU_TRY_YOU_HAVE_NOWHERE_TO_RUN_BUT_IF_YOU_FACE_IT_HEAD_ON_OUR_MERCENARY_TROOP_WILL_HELP_YOU_OUT);
            }
        }

        return htmltext;
    }

    @Override
    public String onFirstTalk(Npc npc, Player player) {
        final String htmltext;
        if ((player.getLevel() < MIN_LEVEL) || (player.getPlayerClass().level() < CLASS_LEVEL)) {
            htmltext = "36481-08.html";
        } else if (npc.isMyLord(player)) {
            htmltext = (npc.getCastle().getSiege().isInProgress()
                            || TerritoryWarManager.getInstance().isTWInProgress())
                    ? "36481-05.html"
                    : "36481-04.html";
        } else {
            htmltext = (npc.getCastle().getSiege().isInProgress()
                            || TerritoryWarManager.getInstance().isTWInProgress())
                    ? "36481-06.html"
                    : npc.getId() + "-01.html";
        }

        return htmltext;
    }

    public static void main(String[] args) {
        new MercenaryCaptain();
    }
}
