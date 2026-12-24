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
package app.l2nx.highfive.scripts.custom.FactionSystem;

import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.NpcLine;
import app.l2nx.highfive.config.custom.FactionSystemConfig;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.RankChanges;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.faction.FactionSides;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.repository.character.model.Faction;
import app.l2nx.highfive.scripts.ScriptText;

/**
 * @author Mobius
 */
public class FactionSystem extends Script {
    // NPCs
    private static final int MANAGER = 500;

    private FactionSystem() {
        addSpawnId(MANAGER);
        addStartNpc(MANAGER);
        addTalkId(MANAGER);
        addFirstTalkId(MANAGER);
    }

    @Override
    public void onActivate() {
        if (FactionSystemConfig.FACTION_SYSTEM_ENABLED) {
            addSpawn(MANAGER, FactionSystemConfig.FACTION_MANAGER_LOCATION, false, 0);
        }
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        switch (event) {
            case "selectGoodFaction": {
                if (FactionSystemConfig.FACTION_BALANCE_ONLINE_PLAYERS
                        && (World.getGoodPlayersCount()
                                >= (World.getEvilPlayersCount()
                                        + FactionSystemConfig.FACTION_BALANCE_PLAYER_EXCEED_LIMIT))) {
                    final String htmltext = null;
                    final HtmlDialog packet = new HtmlDialog(npc.getObjectId());
                    packet.setHtml(getHtm(player, "onlinelimit.html"));
                    packet.replace("%name%", player.getName());
                    packet.replace("%more%", FactionSystemConfig.FACTION_GOOD_TEAM_NAME);
                    packet.replace("%less%", FactionSystemConfig.FACTION_EVIL_TEAM_NAME);
                    player.showHtml(packet);
                    return htmltext;
                }

                if (FactionSystemConfig.FACTION_AUTO_NOBLESS) {
                    RankChanges.setNoble(player, true);
                }

                FactionSides.join(player, Faction.GOOD);
                final PlayerAppearance appearance = player.getAppearance();
                appearance.setNameColor(FactionSystemConfig.FACTION_GOOD_NAME_COLOR);
                appearance.setTitleColor(FactionSystemConfig.FACTION_GOOD_NAME_COLOR);
                player.setTitle(FactionSystemConfig.FACTION_GOOD_TEAM_NAME);
                player.tell(ServerTextShown.builder(ScriptText.FIGHTING_FOR_FACTION)
                        .text(FactionSystemConfig.FACTION_GOOD_TEAM_NAME)
                        .build());
                player.teleToLocation(FactionSystemConfig.FACTION_GOOD_BASE_LOCATION);
                tellFactionOfArrival(FactionSystemConfig.FACTION_GOOD_TEAM_NAME, player);
                World.addFactionPlayerToWorld(player);
                break;
            }
            case "selectEvilFaction": {
                if (FactionSystemConfig.FACTION_BALANCE_ONLINE_PLAYERS
                        && (World.getEvilPlayersCount()
                                >= (World.getGoodPlayersCount()
                                        + FactionSystemConfig.FACTION_BALANCE_PLAYER_EXCEED_LIMIT))) {
                    final String htmltext = null;
                    final HtmlDialog packet = new HtmlDialog(npc.getObjectId());
                    packet.setHtml(getHtm(player, "onlinelimit.html"));
                    packet.replace("%name%", player.getName());
                    packet.replace("%more%", FactionSystemConfig.FACTION_EVIL_TEAM_NAME);
                    packet.replace("%less%", FactionSystemConfig.FACTION_GOOD_TEAM_NAME);
                    player.showHtml(packet);
                    return htmltext;
                }

                if (FactionSystemConfig.FACTION_AUTO_NOBLESS) {
                    RankChanges.setNoble(player, true);
                }

                FactionSides.join(player, Faction.EVIL);
                final PlayerAppearance appearance = player.getAppearance();
                appearance.setNameColor(FactionSystemConfig.FACTION_EVIL_NAME_COLOR);
                appearance.setTitleColor(FactionSystemConfig.FACTION_EVIL_NAME_COLOR);
                player.setTitle(FactionSystemConfig.FACTION_EVIL_TEAM_NAME);
                player.tell(ServerTextShown.builder(ScriptText.FIGHTING_FOR_FACTION)
                        .text(FactionSystemConfig.FACTION_EVIL_TEAM_NAME)
                        .build());
                player.teleToLocation(FactionSystemConfig.FACTION_EVIL_BASE_LOCATION);
                tellFactionOfArrival(FactionSystemConfig.FACTION_EVIL_TEAM_NAME, player);
                World.addFactionPlayerToWorld(player);
                break;
            }
            case "SPEAK": {
                if (npc != null) {
                    npc.sayInRange(1500, ChatType.NPC_GENERAL, new NpcLine.Text(getRandomEntry(greetings())));
                }
                break;
            }
        }

        return super.onEvent(event, npc, player);
    }

    @Override
    public String onFirstTalk(Npc npc, Player player) {
        final String htmltext = null;
        final HtmlDialog packet = new HtmlDialog(npc.getObjectId());
        packet.setHtml(getHtm(player, "manager.html"));
        packet.replace("%name%", player.getName());
        packet.replace("%good%", FactionSystemConfig.FACTION_GOOD_TEAM_NAME);
        packet.replace("%evil%", FactionSystemConfig.FACTION_EVIL_TEAM_NAME);
        player.showHtml(packet);
        return htmltext;
    }

    @Override
    public void onSpawn(Npc npc) {
        if (npc.getId() == MANAGER) {
            startQuestTimer("SPEAK", 10000, npc, null, true);
        }
    }

    private void tellFactionOfArrival(String factionName, Player arrived) {
        final ServerTextShown text = ServerTextShown.builder(ScriptText.FACTION_GROWS)
                .text(factionName)
                .player(arrived.getName())
                .build();
        if (factionName.equals(FactionSystemConfig.FACTION_GOOD_TEAM_NAME)) {
            Replication.tell(World.getAllGoodPlayers(), text);
        } else {
            Replication.tell(World.getAllEvilPlayers(), text);
        }
    }

    public static void main(String[] args) {
        new FactionSystem();
    }

    private static String[] greetings() {
        return new String[] {
            FactionSystemConfig.FACTION_GOOD_TEAM_NAME + " or " + FactionSystemConfig.FACTION_EVIL_TEAM_NAME + "?",
            "Select your faction!",
            "The choice is yours!"
        };
    }
}
