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
package app.l2nx.highfive.movement.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.movement.Falls;
import app.l2nx.highfive.movement.ReportedPlaces;
import app.l2nx.highfive.movement.Routes;
import app.l2nx.highfive.movement.WaysOnBoard;
import app.l2nx.highfive.movement.view.PositionCorrected;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.session.GameContexts;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Component;

@Component
class ReportPositionHandler implements ContextCommandHandler<Player, ReportPosition> {
    private static final int MAX_CLIENT_Z = 20_000;
    private static final int FLOATING_DRIFT = 300;
    private static final int GROUND_DRIFT = 150;
    private static final int HEIGHT_DRIFT = 200;
    private static final int BLINK_RESET_MILLIS = 100;

    private final ReportedPlaces places;

    ReportPositionHandler(ReportedPlaces places) {
        this.places = places;
    }

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ReportPosition command) {
        if (player.isTeleporting() || player.inObserverMode() || player.isCastingNow()) {
            return;
        }

        final int x = command.x();
        final int y = command.y();
        final int z = command.z();
        final int realX = player.getX();
        if ((x == 0) && (y == 0) && (realX != 0)) {
            return;
        }

        if (Vehicle.isAboard(player)) {
            return;
        }

        // Before the fall, which is counted from this height.
        if ((z < -MAX_CLIENT_Z) || (z > MAX_CLIENT_Z)) {
            places.correct(player, x, y, z, ReportedPlaces.Reason.DRIFT);
            return;
        }

        // No validation during a fall, or the player jumps.
        if (Falls.isFalling(player, z)) {
            return;
        }

        if (player.isFlyingMounted() && (x > World.GRACIA_MAX_X)) {
            player.untransform();
        }

        if ((command.steps() != null) && player.isCursorKeyMovement() && !player.isBlinkActive()) {
            for (GeoPoint step : command.steps().inOrder()) {
                follow(player, step);
            }
        }

        final GeoPoint reported = new GeoPoint(x, y, z);
        final GeoPoint before = new GeoPoint(player.getX(), player.getY(), player.getZ());
        final double unitsToDeck = WaysOnBoard.unitsToMissedDeck(player, x, y, z);
        if ((unitsToDeck > 0) && places.followStraight(player, unitsToDeck, x, y, z)) {
            Replication.emitPlaceToViewers(player, PositionCorrected.of(player));
            keepLastPlace(player, before, reported);
        } else if (player.isBlinkActive()) {
            // The client is still on its way to where a skill has put the player.
            WorldPartition.loop()
                    .schedule(() -> player.setBlinkActive(false), BLINK_RESET_MILLIS, TimeUnit.MILLISECONDS);
            keepLastPlace(player, before, reported);
        } else if (player.isCursorKeyMovement()) {
            if (follow(player, reported)) {
                Replication.emitPlaceToViewers(player, PositionCorrected.of(player));
                // The ground gives a player its height, the water does not: see ReportedPlaces.refuse.
                if (!ReportedPlaces.floats(player)) {
                    player.getPort().emit(PositionCorrected.of(player));
                }
            }
        } else {
            compare(player, x, y, z);
            keepLastPlace(player, before, reported);
        }
    }

    private boolean follow(Player player, GeoPoint reported) {
        final GeoPoint before = new GeoPoint(player.getX(), player.getY(), player.getZ());
        final boolean moved = places.follow(player, reported.x(), reported.y(), reported.z());
        keepLastPlace(player, before, reported);
        return moved;
    }

    private static void keepLastPlace(Player player, GeoPoint before, GeoPoint reported) {
        if (!Geo.obstructed(before, reported, player.getInstanceId())) {
            player.setLastServerPosition(before.x(), before.y(), before.z());
        }
    }

    /** The server leads the player to where it was sent; the client only learns when it has drifted away from that. */
    private void compare(Player player, int x, int y, int z) {
        if (Routes.swims(player)) {
            // Close under the surface the client swims at half its speed to a goal that lies deeper.
            places.fallBack(player, x, y, z);
        }
        // In double: the client sends any int, and an int square wraps to a small or negative distance.
        final double drift = Math.hypot((double) x - player.getX(), (double) y - player.getY());
        if (ReportedPlaces.floats(player) || !Geo.covers(player.getX(), player.getY())) {
            places.followHeight(player, z);
            if (drift > FLOATING_DRIFT) {
                places.correct(player, x, y, z, ReportedPlaces.Reason.DRIFT);
            }
            return;
        }

        if (Math.abs((double) z - player.getZ()) > HEIGHT_DRIFT) {
            // A straight move from one height to another leaves the ground on a slope.
            player.setXYZ(player.getX(), player.getY(), ground(player, z));
        }
        if ((drift > Math.max(player.getStat().getMoveSpeed(), GROUND_DRIFT))
                || (Math.abs((double) z - player.getZ()) > HEIGHT_DRIFT)) {
            places.correct(player, x, y, z, ReportedPlaces.Reason.DRIFT);
        } else {
            places.agree(player);
        }
    }

    /** The floor the client means, when the ground leads there from the last place; the nearest one otherwise. */
    private static int ground(Player player, int z) {
        final int x = player.getX();
        final int y = player.getY();
        final Location last = player.getLastServerPosition();
        if (last != null) {
            final Location walked =
                    Geo.reachable(last.getX(), last.getY(), last.getZ(), x, y, z, player.getInstanceId());
            if ((walked.getX() == x) && (walked.getY() == y)) {
                return walked.getZ();
            }
        }
        return Geo.height(x, y, player.getZ());
    }
}
