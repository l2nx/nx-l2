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
package app.l2nx.highfive.entity.actor.instance;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.session.outbound.Audience;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.InstanceType;
import app.l2nx.highfive.entity.actor.stat.ControllableAirShipStat;
import app.l2nx.highfive.entity.actor.templates.CreatureTemplate;
import app.l2nx.highfive.fishing.Angling;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SystemMessage;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.view.Despawned;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

@SingleWriter
public class ControllableAirShip extends AirShip {
    private static final int HELM = 13556;
    private static final int LOW_FUEL = 40;

    private int fuel = 0;

    private int maxFuel = 0;

    private final int ownerId;

    private int helmObjectId;

    private Player captain = null;

    private ScheduledFuture<?> consumeFuelTask;
    private ScheduledFuture<?> checkTask;

    public ControllableAirShip(CreatureTemplate template, int ownerId) {
        super(template);
        setInstanceType(InstanceType.ControllableAirShip);
        this.ownerId = ownerId;
        helmObjectId = IdManager.getInstance().getNextId(); // must be released when the ship is deleted
    }

    @Override
    public int getFuel() {
        WorldPartition.assertOwner();
        return fuel;
    }

    @Override
    public int getMaxFuel() {
        WorldPartition.assertOwner();
        return maxFuel;
    }

    @Override
    public void setMaxFuel(int maxFuel) {
        WorldPartition.assertOwner();
        this.maxFuel = maxFuel;
    }

    @Override
    public int getOwnerId() {
        WorldPartition.assertOwner();
        return ownerId;
    }

    @Override
    public int getHelmObjectId() {
        WorldPartition.assertOwner();
        return helmObjectId;
    }

    @Override
    public ControllableAirShipStat getStat() {
        WorldPartition.assertOwner();
        return (ControllableAirShipStat) super.getStat();
    }

    @Override
    public void initCharStat() {
        WorldPartition.assertOwner();
        setStat(new ControllableAirShipStat(this));
    }

    @Override
    public boolean canBeControlled() {
        WorldPartition.assertOwner();
        return super.canBeControlled() && !isInDock();
    }

    @Override
    public boolean isOwner(Player player) {
        WorldPartition.assertOwner();
        if (ownerId == 0) {
            return false;
        }

        return (player.getClanId() == ownerId) || (player.getObjectId() == ownerId);
    }

    @Override
    public boolean isCaptain(Player player) {
        WorldPartition.assertOwner();
        return (captain != null) && (player == captain);
    }

    @Override
    public int getCaptainId() {
        WorldPartition.assertOwner();
        return captain != null ? captain.getObjectId() : 0;
    }

    @Override
    public int getHelmItemId() {
        WorldPartition.assertOwner();
        return HELM;
    }

    @Override
    public boolean setCaptain(Player player) {
        WorldPartition.assertOwner();
        if (player == null) {
            captain = null;
        } else {
            if ((captain == null) && (player.getAirShip() == this)) {
                final int x = player.getInVehiclePosition().getX() - 0x16e;
                final int y = player.getInVehiclePosition().getY();
                final int z = player.getInVehiclePosition().getZ() - 0x6b;
                if (((x * x) + (y * y) + (z * z)) > 2500) {
                    player.sendPacket(SystemMessageId.YOU_CANNOT_CONTROL_BECAUSE_YOU_ARE_TOO_FAR);
                    return false;
                }
                // TODO: Missing message ID: 2739 Message: You cannot control the helm because you do not meet the
                // requirements.
                else if (player.isInCombat()) {
                    player.sendPacket(SystemMessageId.YOU_CANNOT_CONTROL_THE_HELM_WHILE_IN_A_BATTLE);
                    return false;
                } else if (player.isSitting()) {
                    player.sendPacket(SystemMessageId.YOU_CANNOT_CONTROL_THE_HELM_WHILE_IN_A_SITTING_POSITION);
                    return false;
                } else if (player.isParalyzed()) {
                    player.sendPacket(SystemMessageId.YOU_CANNOT_CONTROL_THE_HELM_WHILE_YOU_ARE_PETRIFIED);
                    return false;
                } else if (player.isCursedWeaponEquipped()) {
                    player.sendPacket(SystemMessageId.YOU_CANNOT_CONTROL_THE_HELM_WHILE_A_CURSED_WEAPON_IS_EQUIPPED);
                    return false;
                } else if (Angling.isFishing(player)) {
                    player.sendPacket(SystemMessageId.YOU_CANNOT_CONTROL_THE_HELM_WHILE_FISHING);
                    return false;
                } else if (player.isDead() || player.isFakeDeath()) {
                    player.sendPacket(SystemMessageId.YOU_CANNOT_CONTROL_THE_HELM_WHEN_YOU_ARE_DEAD);
                    return false;
                } else if (player.isCastingNow()) {
                    player.sendPacket(SystemMessageId.YOU_CANNOT_CONTROL_THE_HELM_WHILE_USING_A_SKILL);
                    return false;
                } else if (player.isTransformed()) {
                    player.sendPacket(SystemMessageId.YOU_CANNOT_CONTROL_THE_HELM_WHILE_TRANSFORMED);
                    return false;
                } else if (player.isCombatFlagEquipped()) {
                    player.sendPacket(SystemMessageId.YOU_CANNOT_CONTROL_THE_HELM_WHILE_HOLDING_A_FLAG);
                    return false;
                } else if (Duels.isInDuel(player)) {
                    player.sendPacket(SystemMessageId.YOU_CANNOT_CONTROL_THE_HELM_WHILE_IN_A_DUEL);
                    return false;
                }

                captain = player;
                player.broadcastUserInfo();
            } else {
                return false;
            }
        }

        updateAbnormalEffect();
        return true;
    }

    @Override
    public void setFuel(int f) {
        WorldPartition.assertOwner();
        final int old = fuel;
        if (f < 0) {
            fuel = 0;
        } else if (f > maxFuel) {
            fuel = maxFuel;
        } else {
            fuel = f;
        }

        if ((fuel == 0) && (old > 0)) {
            broadcastToPassengers(
                    new SystemMessage(
                            SystemMessageId
                                    .THE_AIRSHIP_S_FUEL_EP_HAS_RUN_OUT_THE_AIRSHIP_S_SPEED_WILL_BE_GREATLY_DECREASED_IN_THIS_CONDITION));
        } else if (fuel < LOW_FUEL) {
            broadcastToPassengers(new SystemMessage(SystemMessageId.THE_AIRSHIP_S_FUEL_EP_WILL_SOON_RUN_OUT));
        }
    }

    @Override
    public void removePassenger(Player player) {
        WorldPartition.assertOwner();
        if (player == captain) {
            setCaptain(null);
        }

        super.removePassenger(player);
    }

    @Override
    public void onSpawn() {
        WorldPartition.assertOwner();
        super.onSpawn();
        checkTask = WorldPartition.loop().scheduleAtFixedRate(new CheckTask(), 60000, 10000, TimeUnit.MILLISECONDS);
        consumeFuelTask =
                WorldPartition.loop().scheduleAtFixedRate(new ConsumeFuelTask(), 60000, 60000, TimeUnit.MILLISECONDS);
    }

    @Override
    public boolean deleteMe() {
        WorldPartition.assertOwner();
        if (!super.deleteMe()) {
            return false;
        }

        if (checkTask != null) {
            checkTask.cancel(false);
            checkTask = null;
        }

        if (consumeFuelTask != null) {
            consumeFuelTask.cancel(false);
            consumeFuelTask = null;
        }

        return true;
    }

    @Override
    public void refreshId() {
        WorldPartition.assertOwner();
        super.refreshId();
        IdManager.getInstance().releaseId(helmObjectId);
        helmObjectId = IdManager.getInstance().getNextId();
    }

    @Override
    public void sendInfo(Player player) {
        WorldPartition.assertOwner();
        super.sendInfo(player);
        if ((captain != null) && player.clientView().contains(captain)) {
            captain.sendInfo(player);
        }
    }

    @Override
    protected void sendDespawn(Consumer<Consumer<ClientPort>> viewers) {
        super.sendDespawn(viewers);
        Audience.emit(new Despawned(helmObjectId), viewers);
    }

    protected class ConsumeFuelTask implements Runnable {
        @Override
        public void run() {
            int fuel = getFuel();
            if (fuel > 0) {
                fuel -= 10;
                if (fuel < 0) {
                    fuel = 0;
                }

                setFuel(fuel);
                updateAbnormalEffect();
            }
        }
    }

    protected class CheckTask implements Runnable {
        @Override
        public void run() {
            if (isSpawned() && isEmpty() && !isInDock()) {
                // deleteMe() can't be called from CheckTask because task should not cancel itself
                WorldPartition.loop().execute(new DecayTask());
            }
        }
    }

    protected class DecayTask implements Runnable {
        @Override
        public void run() {
            deleteMe();
        }
    }
}
