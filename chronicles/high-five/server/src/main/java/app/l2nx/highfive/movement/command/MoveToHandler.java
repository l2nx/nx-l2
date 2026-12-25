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
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.GameMasterStates;
import app.l2nx.highfive.entity.actor.GameMasterStates.ClickMove;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.managers.ZoneBuildManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.movement.Flights;
import app.l2nx.highfive.movement.KeyboardMovement;
import app.l2nx.highfive.movement.LastPlace;
import app.l2nx.highfive.movement.MoveInput;
import app.l2nx.highfive.movement.ReportedPlaces;
import app.l2nx.highfive.movement.TalkPause;
import app.l2nx.highfive.movement.WaysOnBoard;
import app.l2nx.highfive.movement.model.Steps;
import app.l2nx.highfive.observer.Observers;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class MoveToHandler implements ContextCommandHandler<Player, MoveTo> {
    private static final int MAX_MOVE_RANGE_SQ = 9_900 * 9_900;

    private final ReportedPlaces places;

    MoveToHandler(ReportedPlaces places) {
        this.places = places;
    }

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, MoveTo command) {
        if (player.isOverloaded()) {
            player.getPort().emit(MessageShown.of(MessageKey.CANNOT_MOVE_TOO_ENCUMBERED));
            player.getPort().emit(ActionCancelled.INSTANCE);
            return;
        }

        if (TalkPause.holds(player)) {
            player.getPort().emit(MessageShown.of(MessageKey.CANNOT_MOVE_WHILE_SPEAKING_TO_NPC));
            player.getPort().emit(ActionCancelled.INSTANCE);
            return;
        }

        // A waiting boat is walked off before the client says that it gets off, a boat at sea is not.
        if (Vehicle.isAboard(player) && Vehicle.of(player).isMoving()) {
            player.getPort().emit(ActionCancelled.INSTANCE);
            return;
        }

        if ((command.steps() != null) && !walkSteps(player, command.steps())) {
            player.getPort().emit(ActionCancelled.INSTANCE);
            return;
        }

        final int targetX = command.targetX();
        final int targetY = command.targetY();
        final int targetZ = command.targetZ();
        if ((targetX == command.originX()) && (targetY == command.originY()) && (targetZ == command.originZ())) {
            player.stopMove(player.getLocation());
            player.getPort().emit(ActionCancelled.INSTANCE);
            return;
        }

        if (!Geo.standable(targetX, targetY, targetZ)) {
            player.getPort().emit(ActionCancelled.INSTANCE);
            return;
        }

        if (stoppedAtADoor(player)) {
            player.getPort().emit(ActionCancelled.INSTANCE);
            return;
        }

        if (command.input() == MoveInput.MOUSE) {
            // The side of a boat has stopped it, often in the water, and it does not wait to be told that it is ashore.
            final double units =
                    WaysOnBoard.unitsToMissedDeck(player, command.originX(), command.originY(), command.originZ());
            if (units > 0) {
                places.followStraight(player, units, command.originX(), command.originY(), command.originZ());
            }
            KeyboardMovement.end(player);
        } else {
            if (!GameSettings.KEYBOARD.get().enabled() && !Observers.isObserver(player)) {
                player.getPort().emit(ActionCancelled.INSTANCE);
                return;
            }

            if (isLedByItsClient(player)) {
                takeStep(player, command.originX(), command.originY(), command.originZ());
            }
            KeyboardMovement.begin(player);
        }

        final ClickMove click = GameMasterStates.clickMoveOf(player);
        if (click != ClickMove.WALKS) {
            if (click == ClickMove.MARKS) {
                ZoneBuildManager.getInstance().addPoint(player, new Location(targetX, targetY, targetZ));
                player.getPort().emit(ActionCancelled.INSTANCE);
                return;
            }

            if (click == ClickMove.JUMPS_ONCE) {
                GameMasterStates.setClickMove(player, ClickMove.WALKS);
            }

            player.getPort().emit(ActionCancelled.INSTANCE);
            player.teleToLocation(new Location(targetX, targetY, targetZ));
            return;
        }

        if (player.isOutOfControl()) {
            player.getPort().emit(ActionCancelled.INSTANCE);
            return;
        }

        final double dx = (double) targetX - player.getX();
        final double dy = (double) targetY - player.getY();
        if (((dx * dx) + (dy * dy)) > MAX_MOVE_RANGE_SQ) {
            player.getPort().emit(ActionCancelled.INSTANCE);
            return;
        }

        player.getAI().setIntentionMoveTo(new Location(targetX, targetY, targetZ));

        player.onActionRequest();
    }

    /** The steps this one stands for, as if each had come alone; {@code false} when a door has stopped the player. */
    private boolean walkSteps(Player player, Steps steps) {
        if (!GameSettings.KEYBOARD.get().enabled() || !isLedByItsClient(player)) {
            return true;
        }
        if (stoppedAtADoor(player)) {
            return false;
        }
        for (GeoPoint step : steps.inOrder()) {
            takeStep(player, step.x(), step.y(), step.z());
        }
        return true;
    }

    /** The next order asks for a door between here and there: a corner taken since the last report would look like one. */
    private void takeStep(Player player, int x, int y, int z) {
        places.follow(player, x, y, z);
        LastPlace.keepPresent(player);
    }

    /** On board its place is that of the vehicle, and the client means one on the deck. */
    private static boolean isLedByItsClient(Player player) {
        return !Flights.isInFlight(player) && !Vehicle.isAboard(player);
    }

    /** A door between the last server position and the current one is the door logout exploit. */
    private static boolean stoppedAtADoor(Player player) {
        if (!Geo.obstructed(
                LastPlace.of(player),
                new GeoPoint(player.getX(), player.getY(), player.getZ()),
                player.getInstanceId())) {
            return false;
        }
        LastPlace.leadBack(player);
        return true;
    }
}
