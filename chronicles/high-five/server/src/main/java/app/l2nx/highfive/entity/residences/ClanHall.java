/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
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
package app.l2nx.highfive.entity.residences;

import static app.l2nx.highfive.repository.LegacyValues.epochMillisOrZero;
import static app.l2nx.highfive.repository.LegacyValues.instantOrNull;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.clan.ClanWindows;
import app.l2nx.highfive.data.sql.ClanHallTable;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.ScratchBuffers.Snapshot;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.residences.function.AbstractResidenceFunction;
import app.l2nx.highfive.entity.residences.function.ResidenceFunctions;
import app.l2nx.highfive.entity.zone.type.ClanHallZone;
import app.l2nx.highfive.item.ItemContainer;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.residence.model.ClanHallFunctionRow;
import app.l2nx.highfive.util.StatSet;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectLists;
import java.util.List;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.LoggerFactory;

@Slf4j
@SingleWriter
public abstract class ClanHall {

    final int id;

    // Registration order of the doors, which open and close in it.
    private final List<Door> doors = new ObjectArrayList<>();

    private final String name;

    private int ownerId;

    private final String desc;

    private final String location;

    protected boolean free = true;

    private final ResidenceFunctions<ClanHallFunction> functions = new ResidenceFunctions<>();

    public static final int FUNC_TELEPORT = 1;

    public static final int FUNC_ITEM_CREATE = 2;
    public static final int FUNC_RESTORE_HP = 3;
    public static final int FUNC_RESTORE_MP = 4;
    public static final int FUNC_RESTORE_EXP = 5;
    public static final int FUNC_SUPPORT = 6;
    public static final int FUNC_DECO_FRONTPLATEFORM = 7; // Only Auctionable Halls
    public static final int FUNC_DECO_CURTAINS = 8; // Only Auctionable Halls

    @SingleWriter
    public class ClanHallFunction extends AbstractResidenceFunction {
        public ClanHallFunction(int type, int lvl, int lease, long rate, long time, boolean cwh) {
            super(type, lvl, lease, rate, time);
            startFee(cwh);
        }

        @Override
        protected int residenceId() {
            return id;
        }

        @Override
        protected boolean isOwned() {
            return !free;
        }

        @Override
        protected UUID residenceAggregateId() {
            return getPersistentId();
        }

        @Override
        protected ItemContainer ownerWarehouse() {
            return ClanTable.getInstance().getClan(ownerId).getWarehouse();
        }

        @Override
        protected void removeUnpaid() {
            removeFunction(getType());
        }
    }

    public ClanHall(StatSet set) {
        id = set.getInt("id");
        name = set.getString("name");
        ownerId = set.getInt("ownerId");
        desc = set.getString("desc");
        location = set.getString("location");
        if (ownerId <= 0) {
            return;
        }

        final Clan clan = ClanTable.getInstance().getClan(ownerId);
        if (clan != null) {
            clan.setHideoutId(id);
            free = false;
        }
    }

    /**
     * Frees a hall whose stored owner clan is not loaded. Called by the loader after construction, because freeing
     * resets state the subclass constructor sets.
     */
    public final void releaseUnloadedOwner() {
        WorldPartition.assertOwner();
        if (!free || (ownerId <= 0)) {
            return;
        }

        log.warn("Clan hall {}: owner clan {} is not loaded, the hall is freed.", id, ownerId);
        free();
    }

    /** The key of the hall's aggregate: an auctionable and a siegable hall are saved as different aggregates. */
    public abstract UUID getPersistentId();

    public int getId() {
        WorldPartition.assertOwner();
        return id;
    }

    public String getName() {
        WorldPartition.assertOwner();
        return name;
    }

    public int getOwnerId() {
        WorldPartition.assertOwner();
        return ownerId;
    }

    public String getDesc() {
        WorldPartition.assertOwner();
        return desc;
    }

    public String getLocation() {
        WorldPartition.assertOwner();
        return location;
    }

    public ClanHallZone getZone() {
        WorldPartition.assertOwner();
        return ZoneManager.getInstance().getZoneByResidenceId(id, zoneType());
    }

    // Every polygon the hall is drawn as counts as the hall.
    private List<? extends ClanHallZone> zones() {
        return ZoneManager.getInstance().getZonesByResidenceId(id, zoneType());
    }

    /** The exact class of this hall's zone, which the zone manager indexes by clan hall id. */
    protected Class<? extends ClanHallZone> zoneType() {
        return ClanHallZone.class;
    }

    public boolean isFree() {
        WorldPartition.assertOwner();
        return free;
    }

    public List<Door> getDoors() {
        WorldPartition.assertOwner();
        return ObjectLists.unmodifiable(new ObjectArrayList<>(doors));
    }

    public void addDoor(Door door) {
        WorldPartition.assertOwner();
        doors.add(door);
    }

    public Door getDoor(int doorId) {
        WorldPartition.assertOwner();
        if (doorId <= 0) {
            return null;
        }

        for (Door door : doors) {
            if (door.getId() == doorId) {
                return door;
            }
        }

        return null;
    }

    public ClanHallFunction getFunction(int type) {
        WorldPartition.assertOwner();
        return functions.get(type);
    }

    public boolean checkIfInZone(int x, int y, int z) {
        WorldPartition.assertOwner();
        for (ClanHallZone zone : zones()) {
            if (zone.isInsideZone(x, y, z)) {
                return true;
            }
        }
        return false;
    }

    public void free() {
        WorldPartition.assertOwner();
        final Clan owner = ClanTable.getInstance().getClan(ownerId);
        ownerId = 0;
        free = true;
        if ((owner != null) && (owner.getHideoutId() == id)) {
            // Some clans have two from the time when the auction sold to the winner of a siege.
            final ClanHall other = ClanHallTable.getInstance().getAbstractHallByOwner(owner);
            owner.setHideoutId(other == null ? 0 : other.getId());
            ClanWindows.tellChanged(owner);
        }
        if (owner != null) {
            owner.saveWithResidence(getPersistentId());
        }

        functions.forEachType(this::removeFunction);
        WorldPartition.writeBehind().join(getPersistentId());
    }

    public void setOwner(Clan clan) {
        WorldPartition.assertOwner();
        if ((ownerId > 0) || (clan == null)) {
            return;
        }

        ownerId = clan.getId();
        free = false;
        clan.setHideoutId(id);

        ClanWindows.tellChanged(clan);
        clan.saveWithResidence(getPersistentId());
    }

    public void openCloseDoor(Player player, int doorId, boolean open) {
        WorldPartition.assertOwner();
        if ((player != null) && (player.getClanId() == ownerId)) {
            openCloseDoor(getDoor(doorId), open);
        }
    }

    public void openCloseDoor(int doorId, boolean open) {
        WorldPartition.assertOwner();
        openCloseDoor(getDoor(doorId), open);
    }

    public void openCloseDoor(Door door, boolean open) {
        WorldPartition.assertOwner();
        if (door != null) {
            if (open) {
                Doors.open(door);
            } else {
                Doors.close(door);
            }
        }
    }

    public void openCloseDoors(Player player, boolean open) {
        WorldPartition.assertOwner();
        if ((player != null) && (player.getClanId() == ownerId)) {
            openCloseDoors(open);
        }
    }

    public void openCloseDoors(boolean open) {
        WorldPartition.assertOwner();
        try (Snapshot<Door> walk = ScratchBuffers.snapshot(doors)) {
            for (Door door : walk) {
                if (door != null) {
                    if (open) {
                        Doors.open(door);
                    } else {
                        Doors.close(door);
                    }
                }
            }
        }
    }

    public void banishForeigners() {
        WorldPartition.assertOwner();
        final List<? extends ClanHallZone> zones = zones();
        if (zones.isEmpty()) {
            LoggerFactory.getLogger(getClass()).warn("Zone is null for clan hall: {} {}", id, name);
        }
        for (ClanHallZone zone : zones) {
            zone.banishForeigners(ownerId);
        }
    }

    protected void loadFunctions(List<ClanHallFunctionRow> stored) {
        for (ClanHallFunctionRow row : stored) {
            functions.put(new ClanHallFunction(
                    row.id().functionType(),
                    row.functionLevel(),
                    row.lease(),
                    row.rateMs(),
                    epochMillisOrZero(row.endsAt()),
                    true));
        }
    }

    public void removeFunction(int functionType) {
        WorldPartition.assertOwner();
        functions.remove(functionType);
    }

    public List<ClanHallFunctionRow> functionRows() {
        WorldPartition.assertOwner();
        return functions.rows(function -> ClanHallFunctionRow.builder()
                .id(new ClanHallFunctionRow.Key(id, function.getType()))
                .functionLevel(function.getLevel())
                .lease(function.getLease())
                .rateMs(function.getRate())
                .endsAt(instantOrNull(function.getEndTime()))
                .build());
    }

    public boolean updateFunctions(Player player, int type, int level, int lease, long rate, boolean addNew) {
        WorldPartition.assertOwner();
        return (player != null)
                && ResidenceFunctions.payFor(
                        player, lease, getPersistentId(), () -> changeFunction(type, level, lease, rate, addNew));
    }

    private void changeFunction(int type, int level, int lease, long rate, boolean addNew) {
        if (addNew) {
            functions.put(new ClanHallFunction(type, level, lease, rate, 0, false));
        } else if ((level == 0) && (lease == 0)) {
            removeFunction(type);
        } else if ((lease - functions.get(type).getLease()) > 0) {
            functions.put(new ClanHallFunction(type, level, lease, rate, -1, false));
        } else {
            functions.get(type).change(level, lease);
        }
    }

    public int getGrade() {
        WorldPartition.assertOwner();
        return 0;
    }

    public long getPaidUntil() {
        WorldPartition.assertOwner();
        return 0;
    }

    public int getLease() {
        WorldPartition.assertOwner();
        return 0;
    }

    public boolean isSiegableHall() {
        WorldPartition.assertOwner();
        return false;
    }
}
