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

import static app.l2nx.highfive.repository.LegacyValues.instantOrNull;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.residences.ClanHall;
import app.l2nx.highfive.entity.zone.type.ResidenceHallTeleportZone;
import app.l2nx.highfive.entity.zone.type.SiegableHallZone;
import app.l2nx.highfive.entity.zone.type.SiegeZone;
import app.l2nx.highfive.managers.ClanHallSiegeAggregate;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.siege.SiegeClan;
import app.l2nx.highfive.mechanics.siege.SiegeClanType;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.residence.model.ClanHallFunctionRow;
import app.l2nx.highfive.repository.residence.model.SiegableClanHallState;
import app.l2nx.highfive.siege.SiegeWindows;
import app.l2nx.highfive.util.StatSet;
import java.time.Duration;
import java.time.Instant;
import java.util.Calendar;
import java.util.List;
import java.util.UUID;

/**
 * @author BiggBoss
 */
@SingleWriter
public class SiegableHall extends ClanHall {
    private Calendar siegeDate;

    private final long siegeLength;

    // Days, months and years to the next siege, then its hour and minute.
    private final int[] scheduleConfig;

    private SiegeStatus siegeStatus = SiegeStatus.REGISTERING;

    // Null while no siege is under way. The end is counted from it, over a restart too.
    private Instant siegeBeganAt;

    private ClanHallSiege<?> siege;

    private final UUID persistentId;

    /**
     * @param siegeBeganAt the begin of the siege the server went down in, {@code null} when there was none
     * @param functions the stored functions of the hall, restored when an owner holds it
     */
    public SiegableHall(StatSet set, Instant siegeBeganAt, List<ClanHallFunctionRow> functions) {
        super(set);
        persistentId = AggregateIds.named(ClanHallSiegeAggregate.TYPE, getId());
        siegeLength = set.getLong("siegeLength");
        this.siegeBeganAt = siegeBeganAt;
        scheduleConfig = new int[] {
            set.getInt("scheduleDays"),
            set.getInt("scheduleMonths"),
            set.getInt("scheduleYears"),
            set.getInt("siegeHour"),
            set.getInt("siegeMinute")
        };

        siegeDate = ClockBridge.calendar();
        final long nextSiege = set.getLong("nextSiege");
        // A siege whose hour came while the server was down begins late, unless it would be over by now.
        if ((siegeBeganAt == null) && ((nextSiege + siegeLength) < ClockBridge.wallMillis())) {
            updateNextSiege();
        } else {
            siegeDate.setTimeInMillis(nextSiege);
        }

        if (!free) {
            loadFunctions(functions);
        }
    }

    @Override
    public UUID getPersistentId() {
        WorldPartition.assertOwner();
        return persistentId;
    }

    /**
     * @return a copy of the next siege date; {@link #setNextSiegeDate} changes it
     */
    public Calendar getSiegeDate() {
        WorldPartition.assertOwner();
        return (Calendar) siegeDate.clone();
    }

    public SiegeStatus getSiegeStatus() {
        WorldPartition.assertOwner();
        return siegeStatus;
    }

    public SiegeZone getSiegeZone() {
        WorldPartition.assertOwner();
        return ZoneManager.getInstance().getZoneByResidenceId(getId(), SiegeZone.class);
    }

    public ClanHallSiege<?> getSiege() {
        WorldPartition.assertOwner();
        return siege;
    }

    public void spawnDoor() {
        WorldPartition.assertOwner();
        spawnDoor(false);
    }

    public void spawnDoor(boolean isDoorWeak) {
        WorldPartition.assertOwner();
        for (Door door : getDoors()) {
            door.rebuild(isDoorWeak ? door.getMaxHp() / 2 : door.getMaxHp());

            if (door.isOpen()) {
                Doors.close(door);
            }
        }
    }

    public List<SiegableClanHallState> stateRows() {
        WorldPartition.assertOwner();
        return List.of(SiegableClanHallState.builder()
                .clanHallId(getId())
                .ownerClanId(
                        ClanTable.getInstance().findPersistentId(getOwnerId()).orElse(null))
                .nextSiegeAt(instantOrNull(getNextSiegeTime()))
                .siegeBeganAt(siegeBeganAt)
                .build());
    }

    public void setSiege(ClanHallSiege<?> siegable) {
        WorldPartition.assertOwner();
        siege = siegable;
        getSiegeZone().setSiegeInstance(siegable);
    }

    public long getNextSiegeTime() {
        WorldPartition.assertOwner();
        return siegeDate.getTimeInMillis();
    }

    public void setNextSiegeDate(long date) {
        WorldPartition.assertOwner();
        siegeDate.setTimeInMillis(date);
    }

    public void updateNextSiege() {
        WorldPartition.assertOwner();
        final Calendar callendar = ClockBridge.calendar();
        callendar.add(Calendar.DAY_OF_YEAR, scheduleConfig[0]);
        callendar.add(Calendar.MONTH, scheduleConfig[1]);
        callendar.add(Calendar.YEAR, scheduleConfig[2]);
        callendar.set(Calendar.HOUR_OF_DAY, scheduleConfig[3]);
        callendar.set(Calendar.MINUTE, scheduleConfig[4]);
        callendar.set(Calendar.SECOND, 0);
        siegeDate.setTimeInMillis(callendar.getTimeInMillis());
    }

    /** Whoever stands in the camp is taken out of it in half a minute. */
    public void openTeleport(int camp) {
        WorldPartition.assertOwner();
        for (ResidenceHallTeleportZone zone : ZoneManager.getInstance().getAllZones(ResidenceHallTeleportZone.class)) {
            if ((zone.getResidenceId() == getId()) && (zone.getResidenceZoneId() == camp)) {
                zone.checkTeleportTask();
                break;
            }
        }
    }

    public void addAttacker(Clan clan) {
        WorldPartition.assertOwner();
        if (siege != null) {
            siege.addAttacker(new SiegeClan(clan.getId(), SiegeClanType.ATTACKER));
        }
    }

    public void removeAttacker(Clan clan) {
        WorldPartition.assertOwner();
        if (siege != null) {
            siege.removeAttacker(clan.getId());
        }
    }

    public boolean isRegistered(Clan clan) {
        WorldPartition.assertOwner();
        return (siege != null) && siege.checkIsAttacker(clan);
    }

    public boolean isRegistering() {
        WorldPartition.assertOwner();
        return siegeStatus == SiegeStatus.REGISTERING;
    }

    public boolean isInSiege() {
        WorldPartition.assertOwner();
        return siegeStatus == SiegeStatus.RUNNING;
    }

    public boolean isWaitingBattle() {
        WorldPartition.assertOwner();
        return siegeStatus == SiegeStatus.WAITING_BATTLE;
    }

    public void updateSiegeStatus(SiegeStatus status) {
        WorldPartition.assertOwner();
        siegeStatus = status;
        if (status == SiegeStatus.REGISTERING) {
            siegeBeganAt = null;
        } else if ((status == SiegeStatus.RUNNING) && (siegeBeganAt == null)) {
            siegeBeganAt = Instant.ofEpochMilli(ClockBridge.wallMillis());
        }
    }

    /** {@code null} while no siege is under way. */
    public Instant getSiegeBeganAt() {
        WorldPartition.assertOwner();
        return siegeBeganAt;
    }

    /** Until the usual end of the siege under way; negative when that passed while the server was down. */
    public Duration getSiegeTimeLeft() {
        WorldPartition.assertOwner();
        return Duration.between(Instant.ofEpochMilli(ClockBridge.wallMillis()), siegeBeganAt.plusMillis(siegeLength));
    }

    public void updateSiegeZone(boolean active) {
        WorldPartition.assertOwner();
        getSiegeZone().setActive(active);
        getSiegeZone().updateZoneStatusForCharactersInside();
    }

    public void showSiegeInfo(Player player) {
        WorldPartition.assertOwner();
        player.tell(SiegeWindows.of(this, player));
    }

    @Override
    public boolean isSiegableHall() {
        WorldPartition.assertOwner();
        return true;
    }

    @Override
    public SiegableHallZone getZone() {
        WorldPartition.assertOwner();
        return (SiegableHallZone) super.getZone();
    }

    @Override
    protected Class<SiegableHallZone> zoneType() {
        return SiegableHallZone.class;
    }
}
