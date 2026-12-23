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
package app.l2nx.highfive.mechanics.undergroundColiseum;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Door;
import app.l2nx.highfive.mechanics.variables.PlayerVariables;
import app.l2nx.highfive.minigame.UndergroundColiseum;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.ArrayList;
import java.util.List;

@SingleWriter
public class UCPoint {
    private final Location location;
    private final List<Door> doors;
    private final List<Player> players = new ArrayList<>();

    public UCPoint(List<Door> doors, Location loc) {
        this.doors = doors;
        location = loc;
    }

    public void clearPlayers() {
        WorldPartition.assertOwner();
        players.clear();
    }

    public void teleportPlayer(Player player) {
        WorldPartition.assertOwner();
        if (player == null) {
            return;
        }

        player.getVariables()
                .set(
                        PlayerVariables.RESTORE_LOCATION,
                        player.getLocation().getX() + ";" + player.getLocation().getY() + ";"
                                + player.getLocation().getZ());

        if (player.isDead()) {
            UCTeam.resPlayer(player);
        }

        player.teleToLocation(location, true);
        players.add(player);
    }

    public void actionDoors(boolean open) {
        WorldPartition.assertOwner();
        if (doors.isEmpty()) {
            return;
        }

        for (Door door : doors) {
            if (open) {
                Doors.open(door);
            } else {
                Doors.close(door);
            }
        }
    }

    public boolean checkPlayer(Player player) {
        WorldPartition.assertOwner();
        if (players.contains(player)) {
            actionDoors(true);
            for (Player pl : players) {
                if (pl != null) {
                    UndergroundColiseum.enterArena(pl);
                }
            }

            return true;
        }

        return false;
    }
}
