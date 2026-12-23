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
package app.l2nx.highfive.entity.zone.type;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.ScratchBuffers.Snapshot;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.InstanceType;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.siege.SiegeSides;
import app.l2nx.highfive.world.view.StandingView.SiegeSide;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * A damage zone
 * @author durgus
 */
@SingleWriter
public class DamageZone extends ZoneType {
    private int hpDamagePerSecond;
    private int mpDamagePerSecond;

    private int castleId;
    private Castle castle;

    private int startTask;
    private int reuseTask;
    private ScheduledFuture<?> task;

    public DamageZone(int id) {
        super(id, InstanceType.Playable);
        hpDamagePerSecond = 200;
        mpDamagePerSecond = 0;

        startTask = 10;
        reuseTask = 5000;

        castleId = 0;
        castle = null;
    }

    @Override
    public void setParameter(String name, String value) {
        WorldPartition.assertOwner();
        if (name.equals("dmgHPSec")) {
            hpDamagePerSecond = Integer.parseInt(value);
        } else if (name.equals("dmgMPSec")) {
            mpDamagePerSecond = Integer.parseInt(value);
        } else if (name.equals("castleId")) {
            castleId = Integer.parseInt(value);
        } else if (name.equalsIgnoreCase("initialDelay")) {
            startTask = Integer.parseInt(value);
        } else if (name.equalsIgnoreCase("reuse")) {
            reuseTask = parsePositiveParameter(name, value, reuseTask);
        } else {
            super.setParameter(name, value);
        }
    }

    @Override
    protected void onEnter(Creature creature) {
        if ((task == null) && ((hpDamagePerSecond != 0) || (mpDamagePerSecond != 0))) {
            final Player player = creature.controller();
            final Castle castle = getCastle();
            if (castle != null) {
                if (!(castle.getSiege().isInProgress()
                        && (player != null)
                        && (SiegeSides.of(player, castle.getResidenceId()) != SiegeSide.DEFENDER))) {
                    return;
                }
            }

            task = WorldPartition.loop()
                    .scheduleAtFixedRate(new ApplyDamage(), startTask, reuseTask, TimeUnit.MILLISECONDS);
        }
    }

    @Override
    protected void onExit(Creature creature) {
        if (!hasCharactersInside() && (task != null)) {
            task.cancel(true);
            task = null;
        }
    }

    protected int getHPDamagePerSecond() {
        return hpDamagePerSecond;
    }

    protected int getMPDamagePerSecond() {
        return mpDamagePerSecond;
    }

    protected Castle getCastle() {
        if ((castleId > 0) && (castle == null)) {
            castle = CastleManager.getInstance().getCastleById(castleId);
        }

        return castle;
    }

    private class ApplyDamage implements Runnable {
        private final Castle castle;

        protected ApplyDamage() {
            castle = getCastle();
        }

        @Override
        public void run() {
            if (!hasCharactersInside()) {
                if (task != null) {
                    task.cancel(false);
                    task = null;
                }
                return;
            }

            if (!isEnabled()) {
                return;
            }

            boolean siege = false;
            if (castle != null) {
                siege = castle.getSiege().isInProgress();

                if (!siege) {
                    task.cancel(false);
                    task = null;
                    return;
                }
            }

            // Damage may kill and so move a creature, so the walk runs over a copy.
            try (Snapshot<Creature> inside = ScratchBuffers.empty()) {
                collectCharactersInside(inside);
                for (Creature character : inside) {
                    if ((character instanceof Player player) && !character.isDead()) {
                        if (siege) {
                            if (SiegeSides.of(player, castle.getResidenceId()) == SiegeSide.DEFENDER) {
                                continue;
                            }
                        }

                        final double multiplier = 1 + (character.calcStat(Stat.DAMAGE_ZONE_VULN, 0, null, null) / 100);
                        if (getHPDamagePerSecond() != 0) {
                            character.reduceCurrentHp(getHPDamagePerSecond() * multiplier, character, null);
                        }

                        if (getMPDamagePerSecond() != 0) {
                            character.reduceCurrentMp(getMPDamagePerSecond() * multiplier);
                        }
                    }
                }
            }
        }
    }
}
