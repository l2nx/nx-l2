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
package app.l2nx.highfive.entity.actor.status;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.holders.player.Duel;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.util.LocationUtil;

@SingleWriter
public class SummonStatus extends PlayableStatus {
    public SummonStatus(Summon activeChar) {
        super(activeChar);
    }

    @Override
    public void reduceHp(double amount, Creature attacker, boolean awake, boolean isDOT, boolean isHPConsumption) {
        WorldPartition.assertOwner();
        final Summon summon = getActiveChar();
        if ((attacker == null) || summon.isDead()) {
            return;
        }

        final Player attackerPlayer = attacker.controller();
        if ((attackerPlayer != null)
                && ((summon.getOwner() == null) || (summon.getOwner().getDuelId() != attackerPlayer.getDuelId()))) {
            attackerPlayer.setDuelState(Duel.DUELSTATE_INTERRUPTED);
        }

        double value = amount;
        final Player caster = summon.getTransferingDamageTo();
        if (summon.getOwner().getParty() != null) {
            if ((caster != null)
                    && LocationUtil.checkIfInRange(1000, summon, caster, true)
                    && !caster.isDead()
                    && summon.getParty().containsPlayer(caster)) {
                int transferDmg = Math.min(
                        (int) caster.getCurrentHp() - 1,
                        ((int) value * (int) summon.calcStat(Stat.TRANSFER_DAMAGE_TO_PLAYER, 0, null, null)) / 100);
                if (transferDmg > 0) {
                    int membersInRange = 0;
                    try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                        caster.getParty().collectMembers(members);
                        for (Player member : members) {
                            if (LocationUtil.checkIfInRange(1000, member, caster, false) && (member != caster)) {
                                membersInRange++;
                            }
                        }
                    }

                    if (attacker.isPlayable() && (caster.getCurrentCp() > 0)) {
                        if (caster.getCurrentCp() > transferDmg) {
                            caster.getStatus().reduceCp(transferDmg);
                        } else {
                            transferDmg = (int) (transferDmg - caster.getCurrentCp());
                            caster.getStatus().reduceCp((int) caster.getCurrentCp());
                        }
                    }

                    if (membersInRange > 0) {
                        caster.reduceCurrentHp(transferDmg / membersInRange, attacker, null);
                        value -= transferDmg;
                    }
                }
            }
        } else if ((caster != null)
                && (caster == summon.getOwner())
                && LocationUtil.checkIfInRange(1000, summon, caster, true)
                && !caster.isDead()) {
            int transferDmg = Math.min(
                    (int) caster.getCurrentHp() - 1,
                    ((int) value * (int) summon.calcStat(Stat.TRANSFER_DAMAGE_TO_PLAYER, 0, null, null)) / 100);
            if (transferDmg > 0) {
                if (attacker.isPlayable() && (caster.getCurrentCp() > 0)) {
                    if (caster.getCurrentCp() > transferDmg) {
                        caster.getStatus().reduceCp(transferDmg);
                    } else {
                        transferDmg = (int) (transferDmg - caster.getCurrentCp());
                        caster.getStatus().reduceCp((int) caster.getCurrentCp());
                    }
                }

                caster.reduceCurrentHp(transferDmg, attacker, null);
                value -= transferDmg;
            }
        }

        super.reduceHp(value, attacker, awake, isDOT, isHPConsumption);
    }

    @Override
    public Summon getActiveChar() {
        WorldPartition.assertOwner();
        return (Summon) super.getActiveChar();
    }
}
