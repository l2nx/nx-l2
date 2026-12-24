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
package app.l2nx.highfive.mechanics.siege.clanhalls;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.managers.CHSiegeManager;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.mechanics.siege.SiegeClan;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.siege.model.FlagWarAttacker;
import app.l2nx.highfive.repository.siege.model.FlagWarAttackerMember;
import app.l2nx.highfive.repository.siege.model.RainbowSpringsAttacker;
import java.time.Duration;
import java.util.List;

/**
 * For the halls whose scripts are of the old API: they change the course of the siege by overriding its steps. Each step goes
 * to {@link ClanHallSiege}, which holds the rules, and comes back from there.
 */
// TODO: goes with the last of these halls, in train 54 at the latest (#384).
public abstract class ClanHallSiegeEngine extends Script {
    protected static final Duration TIME_TO_GET_READY = ClanHallSiege.TIME_TO_GET_READY;

    protected final SiegableHall hall;
    protected boolean missionAccomplished = false;
    private final Course course;

    public ClanHallSiegeEngine(int hallId) {
        hall = CHSiegeManager.getInstance().getSiegableHall(hallId);
        course = new Course(hall);
    }

    @Override
    public void onActivate() {
        course.load();
    }

    public ClanHallSiege<?> siege() {
        return course;
    }

    protected void onSiegeStarts() {}

    protected void onSiegeEnds() {}

    public abstract Clan getWinner();

    public void startSiege() {
        course.startSiegeItself();
    }

    public void endSiege() {
        course.endSiegeItself();
    }

    public void enlistOwner() {
        course.enlistOwnerItself();
    }

    public void prepareOwner() {
        course.prepareOwnerItself();
    }

    public void loadAttackers() {
        course.loadAttackersItself();
    }

    public void addAttacker(SiegeClan clan) {
        course.addAttackerItself(clan);
    }

    public void removeAttacker(int clanId) {
        course.removeAttackerItself(clanId);
    }

    public void clearAttackers() {
        course.clearAttackersItself();
    }

    public List<FlagWarAttacker> flagWarAttackerRows() {
        return course.flagWarAttackerRowsItself();
    }

    public List<FlagWarAttackerMember> flagWarMemberRows() {
        return course.flagWarMemberRowsItself();
    }

    public List<RainbowSpringsAttacker> rainbowSpringsAttackerRows() {
        return course.rainbowSpringsAttackerRowsItself();
    }

    public Location getInnerSpawnLoc(Player player) {
        return course.getInnerSpawnLocItself(player);
    }

    public boolean canPlantFlag() {
        return course.canPlantFlagItself();
    }

    public boolean doorIsAutoAttackable() {
        return course.doorIsAutoAttackableItself();
    }

    protected Duration leastTimeToGoOn() {
        return course.leastTimeToGoOnItself();
    }

    protected void beginAnew() {
        course.beginAnewItself();
    }

    public int getAttackerCount() {
        return course.getAttackerCount();
    }

    public boolean checkIsAttacker(Clan clan) {
        return course.checkIsAttacker(clan);
    }

    protected boolean ownsAnotherHall(Clan clan) {
        return course.ownsAnotherHall(clan);
    }

    protected void cancelSiege() {
        course.cancelSiege();
    }

    public void cancelSiegeTask() {
        course.cancelSiegeTask();
    }

    protected void scheduleSiegeStart(long delay) {
        course.scheduleSiegeStart(delay);
    }

    protected void scheduleSiegeEnd() {
        course.scheduleSiegeEnd();
    }

    @SingleWriter
    private final class Course extends ClanHallSiege<Void> {
        private Course(SiegableHall hall) {
            super(hall, () -> null);
        }

        @Override
        protected void onSiegeStarts() {
            ClanHallSiegeEngine.this.onSiegeStarts();
        }

        @Override
        protected void onSiegeEnds() {
            ClanHallSiegeEngine.this.onSiegeEnds();
        }

        @Override
        public void startSiege() {
            WorldPartition.assertOwner();
            ClanHallSiegeEngine.this.startSiege();
        }

        private void startSiegeItself() {
            super.startSiege();
        }

        @Override
        public void endSiege() {
            WorldPartition.assertOwner();
            ClanHallSiegeEngine.this.endSiege();
        }

        private void endSiegeItself() {
            if (missionAccomplished) {
                setWinner(getWinner());
            }
            missionAccomplished = false;
            super.endSiege();
        }

        @Override
        public void enlistOwner() {
            WorldPartition.assertOwner();
            ClanHallSiegeEngine.this.enlistOwner();
        }

        private void enlistOwnerItself() {
            super.enlistOwner();
        }

        @Override
        public void prepareOwner() {
            WorldPartition.assertOwner();
            ClanHallSiegeEngine.this.prepareOwner();
        }

        private void prepareOwnerItself() {
            super.prepareOwner();
        }

        @Override
        public void loadAttackers() {
            WorldPartition.assertOwner();
            ClanHallSiegeEngine.this.loadAttackers();
        }

        private void loadAttackersItself() {
            super.loadAttackers();
        }

        @Override
        public void addAttacker(SiegeClan clan) {
            WorldPartition.assertOwner();
            ClanHallSiegeEngine.this.addAttacker(clan);
        }

        private void addAttackerItself(SiegeClan clan) {
            super.addAttacker(clan);
        }

        @Override
        public void removeAttacker(int clanId) {
            WorldPartition.assertOwner();
            ClanHallSiegeEngine.this.removeAttacker(clanId);
        }

        private void removeAttackerItself(int clanId) {
            super.removeAttacker(clanId);
        }

        @Override
        public void clearAttackers() {
            WorldPartition.assertOwner();
            ClanHallSiegeEngine.this.clearAttackers();
        }

        private void clearAttackersItself() {
            super.clearAttackers();
        }

        @Override
        public List<FlagWarAttacker> flagWarAttackerRows() {
            WorldPartition.assertOwner();
            return ClanHallSiegeEngine.this.flagWarAttackerRows();
        }

        private List<FlagWarAttacker> flagWarAttackerRowsItself() {
            return super.flagWarAttackerRows();
        }

        @Override
        public List<FlagWarAttackerMember> flagWarMemberRows() {
            WorldPartition.assertOwner();
            return ClanHallSiegeEngine.this.flagWarMemberRows();
        }

        private List<FlagWarAttackerMember> flagWarMemberRowsItself() {
            return super.flagWarMemberRows();
        }

        @Override
        public List<RainbowSpringsAttacker> rainbowSpringsAttackerRows() {
            WorldPartition.assertOwner();
            return ClanHallSiegeEngine.this.rainbowSpringsAttackerRows();
        }

        private List<RainbowSpringsAttacker> rainbowSpringsAttackerRowsItself() {
            return super.rainbowSpringsAttackerRows();
        }

        @Override
        public Location getInnerSpawnLoc(Player player) {
            WorldPartition.assertOwner();
            return ClanHallSiegeEngine.this.getInnerSpawnLoc(player);
        }

        private Location getInnerSpawnLocItself(Player player) {
            return super.getInnerSpawnLoc(player);
        }

        @Override
        public boolean canPlantFlag() {
            WorldPartition.assertOwner();
            return ClanHallSiegeEngine.this.canPlantFlag();
        }

        private boolean canPlantFlagItself() {
            return super.canPlantFlag();
        }

        @Override
        public boolean doorIsAutoAttackable() {
            WorldPartition.assertOwner();
            return ClanHallSiegeEngine.this.doorIsAutoAttackable();
        }

        private boolean doorIsAutoAttackableItself() {
            return super.doorIsAutoAttackable();
        }

        @Override
        protected Duration leastTimeToGoOn() {
            return ClanHallSiegeEngine.this.leastTimeToGoOn();
        }

        private Duration leastTimeToGoOnItself() {
            return super.leastTimeToGoOn();
        }

        @Override
        protected void beginAnew() {
            ClanHallSiegeEngine.this.beginAnew();
        }

        private void beginAnewItself() {
            super.beginAnew();
        }
    }
}
