/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.mount;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.cursedweapon.CursedHolders;
import app.l2nx.highfive.data.holders.PetLevelData;
import app.l2nx.highfive.data.xml.PetDataTable;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.enums.player.MountType;
import app.l2nx.highfive.entity.actor.enums.player.TeleportWhereType;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.entity.zone.type.WaterZone;
import app.l2nx.highfive.fishing.Angling;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.handler.IItemHandler;
import app.l2nx.highfive.handler.ItemHandler;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.message.Gauge;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.GaugeShown;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.mount.view.MountChanged;
import app.l2nx.highfive.movement.Breath;
import app.l2nx.highfive.movement.Seats;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.skill.SkillList;
import app.l2nx.highfive.skill.SkillSource;
import app.l2nx.highfive.skill.Skills;
import app.l2nx.highfive.util.LocationUtil;
import java.util.List;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/** A player rides its own pet, a rented one, or one a skill or an NPC has given. */
public final class Mounts {
    static final ComponentKey<Ride> RIDE = ComponentKey.of(Ride.class);
    private static final int REACH = 200;
    private static final int COMBAT_FLAG = 9_819;
    private static final int MEAL_SECONDS = 10;
    /** The gauge is a clock: it shows how long the food lasts. */
    private static final int MILLIS_OF_A_MEAL = 10_000;

    private static final int LONGEST_WAY_DOWN = 300;
    private static final int TOO_HIGH_TO_DISMOUNT = 10_000;
    private static final int LANDING_IN_WATER_MILLIS = 1_500;

    private Mounts() {}

    public static MountType typeOf(Player player) {
        final Ride ride = RIDE.get(player);
        return ride == null ? MountType.NONE : ride.type;
    }

    /** 0 on foot. */
    public static int npcIdOf(Player player) {
        final Ride ride = RIDE.get(player);
        return ride == null ? 0 : ride.npcId;
    }

    /** 0 on foot. */
    public static int levelOf(Player player) {
        final Ride ride = RIDE.get(player);
        return ride == null ? 0 : ride.level;
    }

    /** Whether the player rides the pet that is called with this item. */
    public static boolean isCalledWith(Player player, int item) {
        final Ride ride = RIDE.get(player);
        return (ride != null) && (ride.collar != 0) && (ride.collar == item);
    }

    /** A hungry mount is slower, and the rider can neither get off nor on. */
    public static boolean isHungry(Player player) {
        final Ride ride = RIDE.get(player);
        return (ride != null) && isHungry(ride);
    }

    /** The button: up on the pet, or down from whatever the player rides. */
    public static boolean mountOrDismount(Player player, Summon pet) {
        if ((pet != null) && pet.isMountable() && !player.isMounted() && !player.isBetrayed()) {
            if (!mayMount(player, pet)) {
                return false;
            }
            mount(player, pet);
            return true;
        }
        if (isRented(player)) {
            endRent(player);
            return true;
        }
        if (!player.isMounted()) {
            player.tell(ActionCancelled.INSTANCE);
            return false;
        }
        if ((typeOf(player) == MountType.WYVERN) && player.isInsideZone(ZoneId.NO_LANDING) && !player.isGM()) {
            return refuse(player, MessageKey.YOU_ARE_NOT_ALLOWED_TO_DISMOUNT_IN_THIS_LOCATION);
        }
        if (isHungry(RIDE.require(player))) {
            return refuse(player, MessageKey.A_HUNGRY_STRIDER_CANNOT_BE_MOUNTED_OR_DISMOUNTED);
        }
        dismount(player);
        return true;
    }

    private static boolean refuse(Player player, MessageKey reason) {
        player.tell(ActionCancelled.INSTANCE);
        player.tell(reason);
        return false;
    }

    private static boolean mayMount(Player player, Summon pet) {
        if (player.isDead()) {
            return refuse(player, MessageKey.A_STRIDER_CANNOT_BE_RIDDEN_WHEN_DEAD);
        }
        if (pet.isDead()) {
            return refuse(player, MessageKey.A_DEAD_STRIDER_CANNOT_BE_RIDDEN);
        }
        if (pet.isInCombat() || pet.isRooted()) {
            return refuse(player, MessageKey.A_STRIDER_IN_BATTLE_CANNOT_BE_RIDDEN);
        }
        if (Seats.isSitting(player)) {
            return refuse(player, MessageKey.A_STRIDER_CAN_BE_RIDDEN_ONLY_WHEN_STANDING);
        }
        if (Angling.isFishing(player)) {
            return refuse(player, MessageKey.YOU_CANNOT_DO_THAT_WHILE_FISHING_2);
        }
        if (Shapes.isTransformed(player) || CursedHolders.isHolder(player)) {
            // The client has no button for it then.
            player.tell(ActionCancelled.INSTANCE);
            return false;
        }
        if (player.getInventory().getItemByItemId(COMBAT_FLAG) != null) {
            player.tell(ActionCancelled.INSTANCE);
            // TODO: replace with the client system message for mounting while holding a flag
            player.tell(ServerText.CANNOT_MOUNT_WITH_FLAG);
            return false;
        }
        if (pet.isHungry()) {
            return refuse(player, MessageKey.A_HUNGRY_STRIDER_CANNOT_BE_MOUNTED_OR_DISMOUNTED);
        }
        return LocationUtil.checkIfInRange(REACH, player, pet, true)
                || refuse(player, MessageKey.YOU_ARE_TOO_FAR_AWAY_FROM_YOUR_MOUNT_TO_RIDE);
    }

    private static void mount(Player player, Summon pet) {
        if (!GameSettings.MOUNT.get().inSieges()
                && player.isInsideZone(ZoneId.SIEGE)
                && !isLordOnAStrider(player, MountType.findByNpcId(pet.getId()))) {
            player.tell(ServerText.CANNOT_MOUNT_IN_SIEGE);
            return;
        }
        if (!makesRoom(player)) {
            return;
        }
        final Ride ride = begin(player, pet.getId(), pet.getLevel(), pet.getControlObjectId());
        beginToEat(player, ride);
        show(player);
        pet.unSummon(player);
    }

    private static boolean isLordOnAStrider(Player player, MountType type) {
        final Castle castle = CastleManager.getInstance().getCastle(player);
        return (type == MountType.STRIDER)
                && (castle != null)
                && player.isClanLeader()
                && (player.getClanId() == castle.getOwnerId());
    }

    /** @param eats else it is never hungry */
    public static boolean mount(Player player, int npcId, boolean eats) {
        if (!makesRoom(player)) {
            return false;
        }
        final Ride ride = begin(player, npcId, player.getLevel(), 0);
        show(player);
        if (eats) {
            beginToEat(player, ride);
        }
        return true;
    }

    private static boolean makesRoom(Player player) {
        if (!player.disarmWeapons() || !player.disarmShield() || Shapes.isTransformed(player)) {
            return false;
        }
        player.getEffectList().stopAllToggles();
        return true;
    }

    private static Ride begin(Player player, int npcId, int level, int collar) {
        end(player);
        final Ride ride = new Ride(MountType.findByNpcId(npcId), npcId, level, collar);
        RIDE.attach(player, ride);
        if (ride.type == MountType.WYVERN) {
            player.setFlying(true);
            Skills.grant(player, SkillSource.MOUNT, List.of(CommonSkill.WYVERN_BREATH.getSkill()));
            SkillList.showSoon(player);
        }
        return ride;
    }

    private static void show(Player player) {
        Replication.emit(player, MountChanged.of(player));
        player.broadcastUserInfo();
    }

    /** @return {@code false} where the player would fall too deep, and it is told so */
    public static boolean dismount(Player player) {
        final MessageKey refusal = refusalToDismount(player);
        if (refusal != null) {
            player.tell(refusal);
            player.tell(ActionCancelled.INSTANCE);
            return false;
        }
        getOff(player);
        return true;
    }

    /** @return {@code null} where the player may get off */
    private static MessageKey refusalToDismount(Player player) {
        if (isOverWater(player)) {
            return null;
        }
        if (!player.isGM() && !Breath.isHeld(player) && (player.getZ() > TOO_HIGH_TO_DISMOUNT)) {
            return MessageKey.YOU_ARE_NOT_ALLOWED_TO_DISMOUNT_IN_THIS_LOCATION;
        }
        if (!player.isInsideZone(ZoneId.NO_LANDING)
                && ((Geo.height(player.getX(), player.getY(), player.getZ()) + LONGEST_WAY_DOWN) < player.getZ())) {
            return MessageKey.YOU_CANNOT_DISMOUNT_FROM_THIS_ELEVATION;
        }
        return null;
    }

    /** From any height: who calls it takes care of a rider in the air. */
    private static void getOff(Player player) {
        if (isOverWater(player)) {
            WorldPartition.loop()
                    .schedule(
                            () -> {
                                if (Breath.isHeld(player)) {
                                    player.broadcastUserInfo();
                                }
                            },
                            LANDING_IN_WATER_MILLIS,
                            TimeUnit.MILLISECONDS);
        }

        player.tell(GaugeShown.gone(player, Gauge.MOUNT));
        end(player);
        show(player);
    }

    private static boolean isOverWater(Player player) {
        return ZoneManager.getInstance()
                        .getZone(player.getX(), player.getY(), player.getZ() - LONGEST_WAY_DOWN, WaterZone.class)
                != null;
    }

    private static void end(Player player) {
        final Ride ride = RIDE.get(player);
        if (ride == null) {
            return;
        }
        cancel(ride.meals);
        cancel(ride.rent);
        cancel(ride.landing);
        saveFood(player, ride);
        RIDE.detach(player);
        if (ride.type == MountType.WYVERN) {
            Skills.revoke(player, SkillSource.MOUNT);
            player.setFlying(false);
            SkillList.showSoon(player);
        }
    }

    private static void cancel(ScheduledFuture<?> timer) {
        if (timer != null) {
            timer.cancel(false);
        }
    }

    /** The food of its own pet is saved, and a rented mount goes back. */
    public static void leaveTheGame(Player player) {
        stopEating(player);
        final Ride ride = RIDE.get(player);
        if (ride != null) {
            saveFood(player, ride);
        }
        endRent(player);
        if (ride != null) {
            // High in the air the ride goes on.
            cancel(ride.rent);
        }
    }

    /** The mount is given back when the time is over, wherever the player is then. */
    public static void rent(Player player, int npcId, int seconds) {
        if (mount(player, npcId, false)) {
            RIDE.require(player).rent =
                    WorldPartition.loop().schedule(() -> takeBack(player), seconds, TimeUnit.SECONDS);
        }
    }

    private static void takeBack(Player player) {
        final boolean toTown =
                (typeOf(player) == MountType.WYVERN) && (mayNotLand(player) || (refusalToDismount(player) != null));
        getOff(player);
        if (toTown) {
            player.teleToLocation(TeleportWhereType.TOWN);
        }
    }

    public static boolean isRented(Player player) {
        final Ride ride = RIDE.get(player);
        return (ride != null) && (ride.rent != null);
    }

    public static void endRent(Player player) {
        if (!isRented(player)) {
            return;
        }
        if ((typeOf(player) == MountType.WYVERN) && mayNotLand(player)) {
            player.teleToLocation(TeleportWhereType.TOWN);
        }
        dismount(player);
    }

    private static boolean mayNotLand(Player player) {
        if (player.isInsideZone(ZoneId.NO_LANDING)) {
            return true;
        }
        return player.isInsideZone(ZoneId.SIEGE)
                && ((player.getClan() == null)
                        || (CastleManager.getInstance().getCastle(player)
                                != CastleManager.getInstance().getCastleByOwner(player.getClan()))
                        || (player != player.getClan().getLeaderPlayer()));
    }

    /** The wyvern is over ground where it may not land: it is taken after that time. */
    public static void landWithin(Player player, int seconds) {
        final Ride ride = RIDE.get(player);
        if (ride != null) {
            cancel(ride.landing);
            ride.landing = WorldPartition.loop().schedule(() -> dismount(player), seconds, TimeUnit.SECONDS);
        }
    }

    /** It has left that ground. */
    public static void flyOn(Player player) {
        final Ride ride = RIDE.get(player);
        if (ride != null) {
            cancel(ride.landing);
            ride.landing = null;
        }
    }

    private static void beginToEat(Player player, Ride ride) {
        if (ride.type == MountType.NONE) {
            return;
        }
        ride.eats = true;
        final boolean isStillThere = (player.getSummon() instanceof Pet pet)
                && (ride.collar != 0)
                && (pet.getControlObjectId() == ride.collar);
        setFood(
                player,
                ride,
                isStillThere
                        ? ((Pet) player.getSummon()).getCurrentFed()
                        : numbers(ride).getPetMaxFeed());
        serveMeals(player, ride);
    }

    private static void serveMeals(Player player, Ride ride) {
        if (!player.isDead()) {
            ride.meals = WorldPartition.loop()
                    .scheduleAtFixedRate(() -> eat(player, ride), MEAL_SECONDS, MEAL_SECONDS, TimeUnit.SECONDS);
        }
    }

    /** The dead do not feed it. */
    public static void stopEating(Player player) {
        final Ride ride = RIDE.get(player);
        if (ride != null) {
            cancel(ride.meals);
            ride.meals = null;
        }
    }

    /** The player lives again, and the mount goes on with the food it had. */
    public static void eatAgain(Player player) {
        final Ride ride = RIDE.get(player);
        if ((ride != null) && ride.eats) {
            setFood(player, ride, ride.food);
            serveMeals(player, ride);
        }
    }

    public static int foodOf(Player player) {
        final Ride ride = RIDE.get(player);
        return ride == null ? 0 : ride.food;
    }

    public static void feed(Player player, int amount) {
        final Ride ride = RIDE.require(player);
        setFood(player, ride, ride.food + amount);
    }

    private static void eat(Player player, Ride ride) {
        final int meal = meal(player, ride);
        if (ride.food <= meal) {
            setFood(player, ride, 0);
            final boolean falls = ride.type == MountType.WYVERN;
            getOff(player);
            if (falls) {
                player.teleToLocation(TeleportWhereType.TOWN);
            }
            player.tell(MessageKey.YOU_ARE_OUT_OF_FEED_MOUNT_STATUS_CANCELED);
            return;
        }
        setFood(player, ride, ride.food - meal);
        if (isHungry(ride)) {
            eatFromTheBagOf(player, ride);
        }
    }

    private static void eatFromTheBagOf(Player player, Ride ride) {
        for (int id : PetDataTable.getInstance().getPetData(ride.npcId).getFood()) {
            final Item food = player.getInventory().getItemByItemId(id);
            if (food == null) {
                continue;
            }
            final IItemHandler handler = ItemHandler.getInstance().getHandler(food.getEtcItem());
            if (handler != null) {
                handler.onItemUse(player, food, false);
                player.tell(MessageShown.builder(MessageKey.YOUR_PET_WAS_HUNGRY_SO_IT_ATE_S1)
                        .item(food.getId())
                        .build());
            }
            return;
        }
    }

    private static void setFood(Player player, Ride ride, int food) {
        final boolean before = isHungry(ride);
        final int most = numbers(ride).getPetMaxFeed();
        final int meal = meal(player, ride);
        ride.food = Math.min(food, most);
        player.tell(GaugeShown.partly(
                player, Gauge.MOUNT, (ride.food * MILLIS_OF_A_MEAL) / meal, (most * MILLIS_OF_A_MEAL) / meal));
        if (before != isHungry(ride)) {
            player.broadcastUserInfo();
        }
    }

    private static boolean isHungry(Ride ride) {
        return ride.eats
                && (ride.food
                        < ((PetDataTable.getInstance().getPetData(ride.npcId).getHungryLimit() / 100f)
                                * numbers(ride).getPetMaxFeed()));
    }

    private static int meal(Player player, Ride ride) {
        return player.isAttackingNow()
                ? numbers(ride).getPetFeedBattle()
                : numbers(ride).getPetFeedNormal();
    }

    private static PetLevelData numbers(Ride ride) {
        return PetDataTable.getInstance().getPetData(ride.npcId).getPetLevelData(ride.level);
    }

    private static void saveFood(Player player, Ride ride) {
        final Item collar = ride.collar == 0 ? null : player.getInventory().getItemByObjectId(ride.collar);
        if ((collar != null) && (collar.getPet() != null)) {
            collar.setPet(collar.getPet().toBuilder().fed(ride.food).build());
        }
    }
}
