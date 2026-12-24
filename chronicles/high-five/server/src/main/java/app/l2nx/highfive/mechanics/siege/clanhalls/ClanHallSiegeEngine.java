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
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.managers.CHSiegeManager;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.mechanics.siege.SiegeClan;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.siege.model.RainbowSpringsAttacker;
import java.util.Collection;
import java.util.List;

/**
 * For the halls whose scripts are of the old API: they change the course of the siege by overriding its steps. Each step goes
 * to {@link ClanHallSiege}, which holds the rules, and comes back from there.
 */
// TODO: goes with the last of these halls, in train 54 at the latest (#384).
public abstract class ClanHallSiegeEngine extends Script {
    protected final SiegableHall hall;
    protected boolean missionAccomplished = false;
    private final PlainRegistrations clans;
    private final Course course;

    public ClanHallSiegeEngine(int hallId, HallSiegeKind kind) {
        hall = CHSiegeManager.getInstance().getSiegableHall(hallId);
        clans = new PlainRegistrations(hallId);
        course = new Course(hall, kind, new OldRegistrations());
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
        course.startItself();
    }

    public void endSiege() {
        if (missionAccomplished) {
            course.setWinner(getWinner());
        }
        missionAccomplished = false;
        course.endSiege();
    }

    public void enlistOwner() {
        course.enlistOwnerItself();
    }

    /** What the siege has stored besides its clans. */
    public void loadAttackers() {}

    public List<RainbowSpringsAttacker> rainbowSpringsAttackerRows() {
        return List.of();
    }

    public int getAttackerCount() {
        return course.getAttackerCount();
    }

    public boolean checkIsAttacker(Clan clan) {
        return course.checkIsAttacker(clan);
    }

    public void addAttacker(SiegeClan clan) {
        course.addAttacker(clan);
    }

    public void removeAttacker(int clanId) {
        course.removeAttacker(clanId);
    }

    public void prepareOwner() {
        course.prepareOwner();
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

    private final class OldRegistrations implements SiegeRegistrations {
        @Override
        public Collection<SiegeClan> attackers() {
            return clans.attackers();
        }

        @Override
        public SiegeClan attacker(int clanId) {
            return clans.attacker(clanId);
        }

        @Override
        public void add(SiegeClan clan) {
            clans.add(clan);
        }

        @Override
        public void remove(int clanId) {
            clans.remove(clanId);
        }

        @Override
        public void clear() {
            clans.clear();
        }

        @Override
        public RegistrationRows rows() {
            return clans.rows().toBuilder()
                    .rainbowSpringsAttackers(rainbowSpringsAttackerRows())
                    .build();
        }

        @Override
        public void load(RegistrationRows rows) {
            clans.load(rows);
            loadAttackers();
        }
    }

    @SingleWriter
    private final class Course extends ClanHallSiege<HallBattle> {
        private Course(SiegableHall hall, HallSiegeKind kind, SiegeRegistrations registrations) {
            super(hall, kind, registrations, () -> null);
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

        private void startItself() {
            super.startSiege();
        }

        @Override
        public void enlistOwner() {
            WorldPartition.assertOwner();
            ClanHallSiegeEngine.this.enlistOwner();
        }

        private void enlistOwnerItself() {
            super.enlistOwner();
        }
    }
}
