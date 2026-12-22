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
package app.l2nx.highfive.entity.actor.instance;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.config.UndergroundColiseumConfig;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.InstanceType;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.html.DialogWindows;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.managers.games.UndergroundColiseumManager;
import app.l2nx.highfive.mechanics.olympiad.OlympiadManager;
import app.l2nx.highfive.mechanics.undergroundColiseum.UCArena;
import app.l2nx.highfive.mechanics.undergroundColiseum.UCBestTeam;
import app.l2nx.highfive.mechanics.undergroundColiseum.UCWaiting;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.List;
import java.util.StringTokenizer;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@SingleWriter
public class UCManager extends Folk {

    public UCManager(NpcTemplate template) {
        super(template);
        setInstanceType(InstanceType.UCManagerInstance);
    }

    @Override
    public void onBypassFeedback(Player player, String command) {
        WorldPartition.assertOwner();
        final HtmlDialog html = new HtmlDialog(getObjectId());
        final StringTokenizer token = new StringTokenizer(command, " ");
        final String actualCommand = token.nextToken();
        if (actualCommand.equalsIgnoreCase("register")) {
            try {
                if (!player.isInParty()) {
                    html.setFile(player, "data/html/undergroundColiseum/noTeam.htm");
                    DialogWindows.show(player, html);
                    return;
                }

                if ((OlympiadManager.getInstance().isRegistered(player)
                        || player.isInOlympiadMode()
                        || player.isOnEvent()
                        || player.isRegisteredOnEvent())) {
                    player.sendPacket(
                            SystemMessageId
                                    .YOU_CANNOT_BE_SIMULTANEOUSLY_REGISTERED_FOR_PVP_MATCHES_SUCH_AS_THE_OLYMPIAD_UNDERGROUND_COLISEUM_AERIAL_CLEFT_KRATEI_S_CUBE_AND_HANDY_S_BLOCK_CHECKERS);
                    return;
                }

                if (player.isCursedWeaponEquipped()) {
                    player.sendPacket(SystemMessageId.YOU_CANNOT_REGISTER_WHILE_IN_POSSESSION_OF_A_CURSED_WEAPON);
                    return;
                }

                if (!UndergroundColiseumManager.getInstance().isStarted()) {
                    html.setFile(player, "data/html/undergroundColiseum/notStarted.htm");
                    DialogWindows.show(player, html);
                    return;
                }

                final Party party = player.getParty();
                if (!party.isLeader(player)) {
                    html.setFile(player, "data/html/undergroundColiseum/notPartyLeader.htm");
                    DialogWindows.show(player, html);
                    return;
                }

                if (party.getUCState() instanceof UCWaiting) {
                    html.setFile(player, "data/html/undergroundColiseum/alreadyRegistered.htm");
                    DialogWindows.show(player, html);
                    return;
                }

                final int val = Integer.parseInt(token.nextToken());
                final UCArena arena = UndergroundColiseumManager.getInstance().getArena(val);
                if (arena == null) {
                    player.sendMessage("This arena is temporarly unavailable.");
                    return;
                }

                if ((arena.getTeam(0).getParty() != null) || (arena.getTeam(1).getParty() != null)) {
                    if ((arena.getTeam(0).getParty() == party)
                            || (arena.getTeam(1).getParty() == party)) {
                        html.setFile(player, "data/html/undergroundColiseum/alreadyRegistered.htm");
                        DialogWindows.show(player, html);
                        return;
                    }
                }

                int realCount = 0;
                try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                    party.collectMembers(members);
                    for (Player member : members) {
                        if (member == null) {
                            continue;
                        }

                        if (member.getPlayerClass().level() < 2) {
                            final HtmlDialog packet = new HtmlDialog(getObjectId());
                            packet.setFile(member, "data/html/undergroundColiseum/wrongLevel.htm");
                            packet.replace("%name%", member.getName());
                            DialogWindows.show(player, packet);
                            return;
                        }

                        if (!((member.getLevel() >= arena.getMinLevel())
                                && (member.getLevel() <= arena.getMaxLevel()))) {
                            final HtmlDialog packet = new HtmlDialog(getObjectId());
                            packet.setFile(member, "data/html/undergroundColiseum/wrongLevel.htm");
                            packet.replace("%name%", member.getName());
                            DialogWindows.show(player, packet);
                            return;
                        }

                        realCount++;
                    }
                }

                if (realCount < UndergroundColiseumConfig.UC_PARTY_SIZE) {
                    final HtmlDialog packet = new HtmlDialog(getObjectId());
                    packet.setFile(player, "data/html/undergroundColiseum/notEnoughMembers.htm");
                    DialogWindows.show(player, packet);
                    return;
                }

                if (arena.getWaitingCount() >= 5) {
                    final HtmlDialog packet = new HtmlDialog(getObjectId());
                    packet.setFile(player, "data/html/undergroundColiseum/arenaFull.htm");
                    DialogWindows.show(player, packet);
                    return;
                }

                final UCWaiting waiting = new UCWaiting(party, arena);
                arena.addWaiting(waiting);
                waiting.setParty(true);
                waiting.hasRegisterdNow();
                html.setFile(player, "data/html/undergroundColiseum/registered.htm");
                DialogWindows.show(player, html);
                if ((arena.getWaitingCount() >= 2) && !arena.isBattleNow()) {
                    arena.runTaskNow();
                }
            } catch (Exception e) {
                log.warn("onBypassFeedback: ", e);
            }
        } else if (actualCommand.equalsIgnoreCase("cancel")) {
            final Party party = player.getParty();
            if ((party == null) || !party.isLeader(player)) {
                return;
            }

            if (party.getUCState() instanceof UCWaiting) {
                final HtmlDialog packet = new HtmlDialog(getObjectId());
                final UCWaiting waiting = (UCWaiting) party.getUCState();

                waiting.setParty(false);
                waiting.clean();
                waiting.getBaseArena().removeWaiting(waiting);
                packet.setFile(player, "data/html/undergroundColiseum/registrantionCanceled.htm");
                DialogWindows.show(player, packet);
            }
        } else if (actualCommand.equalsIgnoreCase("bestTeam")) {
            final int val = Integer.parseInt(token.nextToken());
            final UCArena arena = UndergroundColiseumManager.getInstance().getArena(val);
            final UCBestTeam bestTeam = UndergroundColiseumManager.getInstance().getBestTeam(arena.getId());
            if (bestTeam != null) {
                final HtmlDialog packet = new HtmlDialog(getObjectId());
                packet.setFile(player, "data/html/undergroundColiseum/bestTeam.htm");
                packet.replace("%name%", bestTeam.getLeaderName());
                packet.replace("%best%", String.valueOf(bestTeam.getWins()));
                DialogWindows.show(player, packet);
            } else {
                final HtmlDialog packet = new HtmlDialog(getObjectId());
                packet.setFile(player, "data/html/undergroundColiseum/view-most-wins.htm");
                DialogWindows.show(player, packet);
            }
        } else if (actualCommand.equalsIgnoreCase("listTeams")) {
            final int val = Integer.parseInt(token.nextToken());
            final UCArena arena = UndergroundColiseumManager.getInstance().getArena(val);
            if (arena == null) {
                player.sendMessage("This arena is temporarly unavailable.");
                return;
            }

            final HtmlDialog packet = new HtmlDialog(getObjectId());
            packet.setFile(player, "data/html/undergroundColiseum/view-participating-teams.htm");

            String list = "";
            int i = 0;
            final List<UCWaiting> registered = arena.getWaitingList();
            final int currentReg = registered.size();
            for (i = 1; i <= 5; i++) {
                if (i > currentReg) {
                    list += i + ". (Participating Team: Team)<br>";
                } else {
                    final Party party = registered.get(i - 1).getParty();
                    if (party == null) {
                        list += i + ". (Participating Team: Team)<br>";
                    } else {
                        String teamList = "";
                        try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                            party.collectMembers(members);
                            for (Player m : members) {
                                if (m != null) {
                                    teamList += m.getName() + ";";
                                }
                            }
                        }

                        list += i + ". (Participating Team: <font color=00ffff>" + teamList + "</font>)<br>";
                    }
                }
            }

            packet.replace("%list%", list);
            DialogWindows.show(player, packet);
        } else {
            super.onBypassFeedback(player, command);
        }
    }

    @Override
    public String getHtmlPath(int npcId, int val) {
        WorldPartition.assertOwner();
        String pom = "";

        if (val == 0) {
            pom = String.valueOf(npcId);
        } else {
            pom = npcId + "-" + val;
        }

        return "data/html/undergroundColiseum/" + pom + ".htm";
    }
}
