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
import app.l2nx.highfive.WorldLoader;
import app.l2nx.highfive.character.PlayTimes;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.data.xml.MapRegionData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.TeleportWhereType;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.script.ServerValue;
import java.util.function.IntFunction;

/**
 * A simple no restart zone
 * @author GKR
 */
@SingleWriter
public class NoRestartZone extends ZoneType {
    private static final IntFunction<ServerValue> CLEARED_AT =
            id -> ServerValue.named("NoRestartZone", "clearedAt" + id);

    private int restartAllowedTime = 0;

    private int restartTime = 0;

    /** Wall time, 0 for never. Stored: on the first minutes after a start everybody may come back, however long they were away. */
    private final ServerValue clearedAt;

    public NoRestartZone(int id) {
        super(id);
        clearedAt = CLEARED_AT.apply(id);
    }

    public void setRestartTime(int restartTime) {
        WorldPartition.assertOwner();
        this.restartTime = restartTime;
    }

    @Override
    public void setParameter(String name, String value) {
        WorldPartition.assertOwner();
        if (name.equalsIgnoreCase("restartAllowedTime")) {
            restartAllowedTime = Integer.parseInt(value) * 1000;
        } else if (name.equalsIgnoreCase("restartTime")) {
            restartTime = Integer.parseInt(value) * 1000;
        } else if (name.equalsIgnoreCase("instanceId")) {
            // Do nothing.
        } else {
            super.setParameter(name, value);
        }
    }

    /** Not for who is inside now, only for who has left the game here. */
    public void letNobodyBack() {
        WorldPartition.assertOwner();
        clearedAt.set(ClockBridge.wallMillis());
    }

    @Override
    protected void onEnter(Creature creature) {
        if (creature.isPlayer()) {
            creature.setInsideZone(ZoneId.NO_RESTART, true);
            // After a crash it would else seem to have left before it came in.
            PlayTimes.seen(creature.controller());
        }
    }

    @Override
    protected void onExit(Creature creature) {
        if (creature.isPlayer()) {
            creature.setInsideZone(ZoneId.NO_RESTART, false);
        }
    }

    @Override
    public Location wayOutAtEntry(Player player) {
        WorldPartition.assertOwner();
        final long leftAt = PlayTimes.previousAccessOf(player);
        if ((leftAt <= clearedAt.get())
                || (((ClockBridge.wallMillis() - leftAt) > restartTime)
                        && ((ClockBridge.gameMillis() - WorldLoader.getStartTime()) > restartAllowedTime))) {
            return MapRegionData.getInstance().getTeleToLocation(player, TeleportWhereType.TOWN);
        }
        return null;
    }
}
