/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.entity.item.instance;

import static app.l2nx.highfive.repository.LegacyValues.epochMillisOrZero;
import static app.l2nx.highfive.repository.LegacyValues.instantOrNull;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.session.outbound.Audience;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.ObjectPlace;
import app.l2nx.highfive.entity.Parting;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.WorldRegion;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.InstanceType;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.holders.DropProtection;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.loot.ItemPickedUp;
import app.l2nx.highfive.managers.CursedWeaponsManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ItemsOnGroundManager;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.player.inventory.OnPlayerItemPickup;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.replication.view.GroundItemFell;
import app.l2nx.highfive.replication.view.GroundItemShown;
import app.l2nx.highfive.replication.view.GroundItemTaken;
import app.l2nx.highfive.repository.item.model.GroundPlace;
import app.l2nx.highfive.siege.MercTicketManager;
import app.l2nx.highfive.taskmanagers.ItemsAutoDestroyTaskManager;
import java.util.UUID;

/** An {@link Item} that lies in the world, under the handle of the item: the client knows both as one. */
@SingleWriter
public final class GroundItem extends WorldObject {
    private final Item item;
    private final DropProtection dropProtection = new DropProtection();

    // In wall time; 0 when auto destroy leaves it alone.
    private long droppedAt;
    /** The character that laid it down, itself or by its pet; {@code null} for a monster. */
    private UUID droppedBy;
    /** {@code null} for what nobody drops, as the flag of a fort, and for what lies there no more. */
    private LyingItems.Place countedAt;

    private boolean falling;
    private boolean leftByAnEpic;

    private int lootOwner;
    private long lootOwnerUntil;

    private GroundItem(Item item) {
        super(item.getObjectId());
        setInstanceType(InstanceType.Item);
        setName(item.getName());
        this.item = item;
    }

    /** @param dropper {@code null} for what nobody drops, as the flag of a fort */
    public static GroundItem lay(Item item, Creature dropper, int x, int y, int z) {
        WorldPartition.assertOwner();
        final GroundItem ground = new GroundItem(item);
        ground.fall(
                dropper, dropper == null ? new Location(x, y, z) : Geo.reachable(dropper, x, y, z), keeperOf(dropper));
        return ground;
    }

    /** What a monster leaves at the feet of a player who has no room for it: it was never the player's. */
    public static GroundItem layLoot(Item item, Player looter, int x, int y, int z) {
        WorldPartition.assertOwner();
        final GroundItem ground = new GroundItem(item);
        ground.fall(looter, Geo.reachable(looter, x, y, z), null);
        return ground;
    }

    /** Puts an item read at start back where it lay. */
    public static GroundItem restore(Item item, GroundPlace place) {
        WorldPartition.assertOwner();
        final GroundItem ground = new GroundItem(item);
        LiveItems.add(item);
        World.addObject(ground);
        ground.setXYZ(place.x(), place.y(), place.z());
        ground.setWorldRegion(World.regionAt(ground));
        ground.getWorldRegion().addVisibleObject(ground);
        ground.droppedAt = epochMillisOrZero(place.droppedAt());
        ground.droppedBy = place.droppedBy();
        ground.count();
        ground.storePlace(true);
        ground.setSpawned(true);
        World.addVisibleObject(ground, ground.getWorldRegion());
        return ground;
    }

    /** @param keeper whose it was, {@code null} for nobody's */
    private void fall(Creature dropper, Location place, Player keeper) {
        LiveItems.add(item);
        World.addObject(this);
        setInstanceId(dropper == null ? 0 : Parting.instanceAround(dropper));
        setSpawned(true);
        setXYZ(place.getX(), place.getY(), place.getZ());
        droppedAt = ClockBridge.wallMillis();

        final WorldRegion region = getWorldRegion();
        region.addVisibleObject(this);
        showFalling(dropper, region);

        // A character's drop, or its pet's, stays the character's row while it lies here and the character is loaded;
        // any other has none.
        item.setHolder(null);
        droppedBy = keeper == null ? null : keeper.getCharacterId();
        if (dropper != null) {
            count();
        }
        final boolean kept = (dropper != null)
                && ((keeper != null) || (GameSettings.LOOT.get().ground().monsterLootSaved() && (getInstanceId() == 0)))
                && !item.getTemplate().hasExImmediateEffect()
                && !CursedWeaponsManager.getInstance().isCursed(item.getId());
        storePlace(kept);
        if (keeper != null) {
            item.setHolder(keeper.getItemHolding());
            keeper.getItemHolding().dropped(this);
        } else if (kept) {
            ItemsOnGroundManager.getInstance().dropped(this);
        }
        if (dropper instanceof Player) {
            item.forgetOwnerObject();
        }
    }

    /** From now on it is as if a monster had dropped it: nobody's, and soon gone. */
    public void becomeOfNobody() {
        WorldPartition.assertOwner();
        countNoMore();
        droppedBy = null;
        count();
        storePlace(item.isKeptOnGround());
    }

    private void count() {
        countedAt = new LyingItems.Place(getWorldRegion(), getInstanceId());
        LyingItems.add(droppedBy, countedAt);
    }

    private void countNoMore() {
        if (countedAt != null) {
            LyingItems.remove(droppedBy, countedAt);
            countedAt = null;
        }
    }

    private static Player keeperOf(Creature dropper) {
        if (dropper instanceof Player player) {
            return player;
        }
        return (dropper != null) && dropper.isSummon() ? dropper.asSummon().getOwner() : null;
    }

    private void showFalling(Creature dropper, WorldRegion region) {
        falling = true;
        try {
            World.addVisibleObject(this, region);
        } finally {
            falling = false;
        }
        final GroundItemShown shown = GroundItemShown.of(this);
        Audience.emit(
                dropper == null ? shown : new GroundItemFell(dropper.getObjectId(), shown), this::forEachViewerPort);
    }

    @Override
    public void sendInfo(Player player) {
        WorldPartition.assertOwner();
        if (!falling) {
            player.tell(GroundItemShown.of(this));
        }
    }

    public Item item() {
        WorldPartition.assertOwner();
        return item;
    }

    /** Laid down again, the same item is another one that lies there: both have its handle. */
    @Override
    public boolean equals(Object other) {
        return this == other;
    }

    @Override
    public int hashCode() {
        return super.hashCode();
    }

    @Override
    public int getId() {
        WorldPartition.assertOwner();
        return item.getId();
    }

    /** The item leaves the ground and is in nobody's hands yet. */
    public Item pickUp(Creature picker) {
        WorldPartition.assertOwner();
        Replication.emit(picker, new GroundItemTaken(getObjectId(), picker.getObjectId(), new ObjectPlace(this)));
        final WorldRegion region = getWorldRegion();
        setSpawned(false);
        countNoMore();
        if (MercTicketManager.getInstance().getTicketCastleId(item.getId()) > 0) {
            MercTicketManager.getInstance().removeTicket(this);
        }

        World.removeVisibleObject(this, region);
        setWorldRegion(null);
        ItemsAutoDestroyTaskManager.getInstance().remove(this);
        World.removeObject(this);
        if (item.isKeptOnGround()) {
            forgetThePlace();
            // Joins the move of the pickup, which then waits for a write of the row still running.
            item.saveUnheld();
        }

        if (picker instanceof Player player) {
            tellScripts(player);
            DomainEvents.publish(new ItemPickedUp(player, item.getId()));
        }
        return item;
    }

    private void tellScripts(Player player) {
        final EventDispatcher events = EventDispatcher.getInstance();
        if (events.hasListener(EventType.ON_PLAYER_ITEM_PICKUP, item.getTemplate())) {
            events.notifyEventAsync(new OnPlayerItemPickup(player, item), item.getTemplate());
        } else if (events.hasListener(EventType.ON_PLAYER_ITEM_PICKUP, player)) {
            events.notifyEventAsync(new OnPlayerItemPickup(player, item), player);
        }
    }

    // What vanishes is destroyed: its holder's save deletes the row, or, with no holder, a linked save of the row
    // alone.
    @Override
    public boolean decayMe() {
        WorldPartition.assertOwner();
        // Picked up, the item is somebody's.
        if (!isSpawned()) {
            return false;
        }
        ItemsAutoDestroyTaskManager.getInstance().remove(this);
        countNoMore();
        final ItemHolding holder = item.getHolder();
        if (holder != null) {
            holder.destroyed(item);
        }
        final boolean kept = item.isKeptOnGround();
        if (kept) {
            forgetThePlace();
        }
        if (kept || ((item.getVersion() > 0) && (item.getItemLocation() == ItemLocation.VOID))) {
            item.saveUnheld();
        }
        super.decayMe();
        LiveItems.remove(item);
        // In neither registry any more.
        IdManager.getInstance().releaseId(getObjectId());
        return true;
    }

    private void forgetThePlace() {
        storePlace(false);
        ItemsOnGroundManager.getInstance().left(this);
    }

    private void storePlace(boolean kept) {
        item.storePlace(
                kept
                        ? GroundPlace.builder()
                                .x(getX())
                                .y(getY())
                                .z(getZ())
                                .droppedAt(instantOrNull(droppedAt))
                                .droppedBy(droppedBy)
                                .build()
                        : null);
    }

    public DropProtection getDropProtection() {
        WorldPartition.assertOwner();
        return dropProtection;
    }

    /** For a while only this character and its party may take it. */
    public void leaveToLooter(int handle, long millis) {
        WorldPartition.assertOwner();
        lootOwner = handle;
        lootOwnerUntil = WorldPartition.loop().gameNow() + millis;
    }

    /** @return the handle of who alone may take it now, 0 when anybody may */
    public int lootOwner() {
        WorldPartition.assertOwner();
        return WorldPartition.loop().gameNow() < lootOwnerUntil ? lootOwner : 0;
    }

    /** In wall time, 0 when auto destroy is never to take it. */
    public long droppedAt() {
        WorldPartition.assertOwner();
        return droppedAt;
    }

    public void neverAutoDestroy() {
        WorldPartition.assertOwner();
        droppedAt = 0;
    }

    /** Whoever takes it is stored at once, as the death of the epic was. */
    public boolean isLeftByAnEpic() {
        WorldPartition.assertOwner();
        return leftByAnEpic;
    }

    public void setLeftByAnEpic() {
        WorldPartition.assertOwner();
        leftByAnEpic = true;
    }

    public boolean isLaidDownByAPlayer() {
        WorldPartition.assertOwner();
        return droppedBy != null;
    }
}
