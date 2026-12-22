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
package app.l2nx.highfive.managers;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.Duel;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;

@SingleWriter
public class DuelManager {
    private final Int2ObjectLinkedOpenHashMap<Duel> duels = new Int2ObjectLinkedOpenHashMap<>();
    private int currentDuelId;

    protected DuelManager() {}

    public Duel getDuel(int duelId) {
        WorldPartition.assertOwner();
        return duels.get(duelId);
    }

    public void addDuel(Player playerA, Player playerB, int partyDuel) {
        WorldPartition.assertOwner();
        if ((playerA == null) || (playerB == null)) {
            return;
        }

        final String engagedInPvP = "The duel was canceled because a duelist engaged in PvP combat.";
        if (partyDuel == 1) {
            boolean playerInPvP = false;
            try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                playerA.getParty().collectMembers(members);
                for (Player temp : members) {
                    if (temp.getPvpFlag() != 0) {
                        playerInPvP = true;
                        break;
                    }
                }
            }

            if (!playerInPvP) {
                try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                    playerB.getParty().collectMembers(members);
                    for (Player temp : members) {
                        if (temp.getPvpFlag() != 0) {
                            playerInPvP = true;
                            break;
                        }
                    }
                }
            }

            if (playerInPvP) {
                try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                    playerA.getParty().collectMembers(members);
                    for (Player temp : members) {
                        temp.sendMessage(engagedInPvP);
                    }
                }

                try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                    playerB.getParty().collectMembers(members);
                    for (Player temp : members) {
                        temp.sendMessage(engagedInPvP);
                    }
                }
                return;
            }
        } else {
            if ((playerA.getPvpFlag() != 0) || (playerB.getPvpFlag() != 0)) {
                playerA.sendMessage(engagedInPvP);
                playerB.sendMessage(engagedInPvP);
                return;
            }
        }

        final int duelId = ++currentDuelId;
        duels.put(duelId, new Duel(playerA, playerB, partyDuel, duelId));
    }

    public void removeDuel(Duel duel) {
        WorldPartition.assertOwner();
        duels.remove(duel.getId());
    }

    public void doSurrender(Player player) {
        WorldPartition.assertOwner();
        if ((player == null) || !Duels.isInDuel(player)) {
            return;
        }

        final Duel duel = getDuel(Duels.duelOf(player));
        duel.doSurrender(player);
    }

    public void onPlayerDefeat(Player player) {
        WorldPartition.assertOwner();
        if ((player == null) || !Duels.isInDuel(player)) {
            return;
        }

        final Duel duel = getDuel(Duels.duelOf(player));
        if (duel != null) {
            duel.onPlayerDefeat(player);
        }
    }

    /** Registers a buff that is removed when the duel ends. */
    public void onBuff(Player player, Skill buff) {
        WorldPartition.assertOwner();
        if ((player == null) || !Duels.isInDuel(player) || (buff == null)) {
            return;
        }

        final Duel duel = getDuel(Duels.duelOf(player));
        if (duel != null) {
            duel.onBuff(player, buff);
        }
    }

    public void onRemoveFromParty(Player player) {
        WorldPartition.assertOwner();
        if ((player == null) || !Duels.isInDuel(player)) {
            return;
        }

        final Duel duel = getDuel(Duels.duelOf(player));
        if (duel != null) {
            duel.onRemoveFromParty(player);
        }
    }

    public void broadcastToOppositTeam(Player player, ServerPacket packet) {
        WorldPartition.assertOwner();
        if ((player == null) || !Duels.isInDuel(player)) {
            return;
        }

        final Duel duel = getDuel(Duels.duelOf(player));
        if (duel == null) {
            return;
        }

        if ((duel.getPlayerA() == null) || (duel.getPlayerB() == null)) {
            return;
        }

        if (duel.getPlayerA() == player) {
            duel.broadcastToTeam2(packet);
        } else if (duel.getPlayerB() == player) {
            duel.broadcastToTeam1(packet);
        } else if (duel.isPartyDuel()) {
            if ((duel.getPlayerA().getParty() != null)
                    && duel.getPlayerA().getParty().containsPlayer(player)) {
                duel.broadcastToTeam2(packet);
            } else if ((duel.getPlayerB().getParty() != null)
                    && duel.getPlayerB().getParty().containsPlayer(player)) {
                duel.broadcastToTeam1(packet);
            }
        }
    }

    public static DuelManager getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final DuelManager INSTANCE = new DuelManager();
    }
}
