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
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.stat.PlayerStat;
import app.l2nx.highfive.mechanics.stats.Formulas;
import app.l2nx.highfive.partition.WorldPartition;

@SingleWriter
public class PlayerStatus extends CreatureStatus {
    public PlayerStatus(Player player) {
        super(player);
    }

    @Override
    public void followMaximum() {
        WorldPartition.assertOwner();
        super.followMaximum();
        final int maxCp = getActiveChar().getMaxCp();
        if (getActiveChar().isDead()) {
            vitals.setCp(vitals.cp(), maxCp);
        } else if (vitals.cp() != maxCp) {
            Health.setCp(getActiveChar(), vitals.cp());
        }
    }

    @Override
    protected void doRegeneration() {
        final Player player = getActiveChar();
        final PlayerStat stat = player.getStat();

        if (vitals.cp() < stat.getMaxRecoverableCp()) {
            Health.giveCp(player, Formulas.calcCpRegen(player));
        }

        if (getCurrentHp() < stat.getMaxRecoverableHp()) {
            Health.giveHp(player, Formulas.calcHpRegen(player));
        }

        if (getCurrentMp() < stat.getMaxRecoverableMp()) {
            Health.giveMp(player, Formulas.calcMpRegen(player));
        }

        player.broadcastStatusUpdate();
    }

    @Override
    public Player getActiveChar() {
        WorldPartition.assertOwner();
        return (Player) super.getActiveChar();
    }
}
