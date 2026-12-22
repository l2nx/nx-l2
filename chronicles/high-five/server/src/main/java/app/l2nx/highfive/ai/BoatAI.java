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
package app.l2nx.highfive.ai;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Boat;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.network.protocol.p267.serverpackets.VehicleDeparture;
import app.l2nx.highfive.network.protocol.p267.serverpackets.VehicleInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.VehicleStarted;
import java.util.Collection;

/**
 * @author DS, Mobius
 */
public class BoatAI extends CreatureAI {
    public BoatAI(Boat boat) {
        super(boat);
    }

    @Override
    protected void moveTo(int x, int y, int z) {
        if (actor.isMovementDisabled()) {
            return;
        }

        if (!actor.isMoving()) {
            actor.broadcastPacket(new VehicleStarted(getActor(), 1));
        }

        actor.moveToLocation(x, y, z, 0);
        actor.broadcastPacket(new VehicleDeparture(getActor()));
    }

    @Override
    public void clientStopMoving(Location loc) {
        if (actor.isMoving()) {
            actor.stopMove(loc);
            actor.broadcastPacket(new VehicleStarted(getActor(), 0));
            actor.broadcastPacket(new VehicleInfo(getActor()));
            return;
        }

        if (loc != null) {
            actor.broadcastPacket(new VehicleStarted(getActor(), 0));
            actor.broadcastPacket(new VehicleInfo(getActor()));
        }
    }

    @Override
    public void describeStateTo(Collection<Player> viewers) {
        if (!actor.isMoving()) {
            return;
        }

        new VehicleDeparture(getActor()).sendToAll(viewers);
    }

    @Override
    public void setIntentionAttack(WorldObject target) {}

    @Override
    public void setIntentionCast(Skill skill, WorldObject target) {}

    @Override
    public void setIntentionFollow(WorldObject target) {}

    @Override
    public void setIntentionPickUp(WorldObject item) {}

    @Override
    public void setIntentionInteract(WorldObject object) {}

    @Override
    public void notifyActionAttacked(WorldObject attacker) {}

    @Override
    public void notifyActionAggression(WorldObject target, int aggro) {}

    @Override
    public void notifyActionStunned() {}

    @Override
    public void notifyActionSleeping() {}

    @Override
    public void notifyActionRooted() {}

    @Override
    public void notifyActionForgetObject(WorldObject object) {}

    @Override
    public void notifyActionCancel() {}

    @Override
    public void notifyActionDeath() {}

    @Override
    public void notifyActionFakeDeath() {}

    @Override
    public void notifyActionFinishCasting() {}

    @Override
    protected void clientActionFailed() {}

    @Override
    public void moveToPawn(WorldObject pawn, int offset) {}

    @Override
    protected void clientStoppedMoving() {}

    @Override
    public Boat getActor() {
        return (Boat) actor;
    }
}
