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
package app.l2nx.highfive.movement;

import app.l2nx.engine.geo.GeoEngine;
import app.l2nx.engine.geo.GeoPath;
import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.engine.geo.classic.geodata.Geodata;
import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.WorldRegion;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.entity.zone.type.WaterZone;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.geo.PathSearchLimit;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import io.github.bucket4j.Bucket;
import java.util.ArrayList;
import java.util.List;
import lombok.Builder;

/**
 * The way of a creature to its target when the straight one is blocked: the table of spec 001 §7. A monster in pursuit
 * goes as near as it can get and waits there; any other walk without a path goes straight to its end.
 *
 * <p>TODO (#41): a bean with the geo engine, once its callers are beans.
 */
public final class Routes {
    private static final ComponentKey<WayAround> WAY_AROUND = ComponentKey.of(WayAround.class);
    private static final ComponentKey<LastPathSearch> LAST_PATH_SEARCH = ComponentKey.of(LastPathSearch.class);
    private static final ComponentKey<Searches> SEARCHES = ComponentKey.of(Searches.class);
    private static final int NO_WATER = Integer.MIN_VALUE;

    /** How exactly the place of a door on a way is looked for: nine questions about doors on the longest one. */
    private static final int NEAR_ENOUGH = 8;

    /** What one steps up or down without a jump. */
    private static final int STEP_HEIGHT = 64;

    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

    /** The next two cells. */
    private static final int[] BESIDE = {Geodata.CELL_SIZE, 2 * Geodata.CELL_SIZE};

    private Routes() {}

    /**
     * Where somebody gets off a boat. The client steps on the rim of the pier, which for the geodata is the cell beside it,
     * high above the bottom of the sea, and no way leads up from there.
     *
     * @return the footing next to the place, or the place itself over open water
     */
    public static GeoPoint ashore(GeoPoint place) {
        if (!Geo.covers(place.x(), place.y()) || isFooting(place.x(), place.y(), place.z())) {
            return place;
        }
        for (int step : BESIDE) {
            for (int[] side : SIDES) {
                final int x = place.x() + (side[0] * step);
                final int y = place.y() + (side[1] * step);
                if (Geo.covers(x, y) && isFooting(x, y, place.z())) {
                    return new GeoPoint(x, y, Geo.height(x, y, place.z()));
                }
            }
        }
        return place;
    }

    private static boolean isFooting(int x, int y, int z) {
        return Math.abs(Geo.height(x, y, z) - z) <= STEP_HEIGHT;
    }

    /** An attack or a cast is on its way to the target. */
    public static boolean hasPendingTargetAction(Creature creature) {
        final Intention intention = creature.hasAI() ? creature.getAI().getIntention() : null;
        return (intention == Intention.ATTACK) || (intention == Intention.CAST);
    }

    public static boolean isPursuing(Creature creature) {
        return creature.isAttackable() && hasPendingTargetAction(creature);
    }

    /**
     * The way of an order the straight line does not fulfil.
     *
     * @param target the place asked for
     * @param end the point on the straight line that is {@code distance} before the target
     */
    public static Route around(Creature creature, GeoPoint target, GeoPoint end, int distance) {
        if (isPursuing(creature)) {
            return pursue(creature, target, distance);
        }

        // A player walks to the point before the target, everybody else to the target itself: the point may be out of
        // reach, on a crate or in a ditch.
        final GeoPoint goal = creature.isPlayer() ? end : target;
        if (isClick(creature) && !isKnown(creature, goal)) {
            return hasRoomFor(creature) && maySearch(creature.controller()) ? Route.WAIT : Route.straight(List.of());
        }
        if (!isKnown(creature, goal) && !searchNow(creature, goal)) {
            return Route.WAIT;
        }
        final GeoPath path = search(creature, goal);
        if ((path == null) || !path.complete()) {
            return Route.straight(List.of());
        }
        if (creature.isSummon()) {
            return beforeDoors(creature, path, endBefore(creature, path.turns(), goal, distance), goal);
        }
        if (!creature.isPlayer()) {
            final List<GeoPoint> turns = endBefore(creature, path.turns(), goal, distance);
            return Route.along(turns, turns.size() < path.turns().size());
        }
        return path.turns().size() > 1
                ? Route.along(
                        endAt(
                                path.turns(),
                                new GeoPoint(
                                        goal.x(),
                                        goal.y(),
                                        path.turns().getLast().z())),
                        false)
                : Route.straight(path.turns());
    }

    private static Route pursue(Creature creature, GeoPoint target, int distance) {
        if (Math.max(Math.abs(target.x() - creature.getX()), Math.abs(target.y() - creature.getY()))
                > Geo.longestPath()) {
            return Route.AS_FAR_AS_OPEN;
        }

        if (!isKnown(creature, target) && !searchNow(creature, target)) {
            return Route.WAIT;
        }
        final GeoPath path = search(creature, target);
        final List<GeoPoint> wanted =
                path.complete() ? endBefore(creature, path.turns(), target, distance) : path.turns();
        return beforeDoors(creature, path, wanted, target);
    }

    private static Route beforeDoors(Creature creature, GeoPath path, List<GeoPoint> wanted, GeoPoint goal) {
        final List<GeoPoint> open = openTurns(creature, attackedDoor(creature), wanted, goal);
        return open.isEmpty()
                ? Route.STAND
                : Route.along(
                        open,
                        !path.complete()
                                || !open.equals(wanted)
                                || (wanted.size() < path.turns().size()));
    }

    /** How much of the way that is left a tenth of a second takes. */
    public static double partAhead(Creature creature, double dx, double dy) {
        final double left = Math.hypot(dx, dy);
        return left == 0 ? 0 : Math.min(1, creature.getStat().getMoveSpeed() / 10 / left);
    }

    /** Whether a player is in water; the moat of a castle is walked. */
    public static boolean swims(Player player) {
        return player.isInsideZone(ZoneId.WATER)
                && !player.isInsideZone(ZoneId.CASTLE)
                && !player.isFlying()
                && !Vehicle.isAboard(player)
                // Ashore the flag goes up to 100 units late.
                && (surfaceOver(player) != NO_WATER);
    }

    /** The highest surface of the waters the player is in, as they overlap in places. */
    private static int surfaceOver(Player player) {
        int surface = NO_WATER;
        for (ZoneType zone : ZoneManager.getInstance().getZones(player)) {
            if (zone instanceof WaterZone water) {
                surface = Math.max(surface, water.getWaterZ());
            }
        }
        return surface;
    }

    /**
     * Whether nothing bars the way of a player to a place next to it on its way; a swimmer first rises as high as that place
     * lies. Both places are exact, see {@link GeoEngine#groundAfterStep}.
     */
    public static boolean canStep(Player player, double x, double y, double nextX, double nextY, int nextZ) {
        if (swims(player)) {
            final int aheadX = (int) Math.floor(nextX);
            final int aheadY = (int) Math.floor(nextY);
            final GeoPoint reached = swimStep(player, x, y, nextX, nextY, Math.max(player.getZ(), nextZ));
            return (reached.x() == aheadX) && (reached.y() == aheadY);
        }
        return Geo.groundAfterStep(x, y, player.getZ(), nextX, nextY, player.getInstanceId()) != GeoEngine.NO_WAY;
    }

    /** The ground a step ends on, by the way it takes: straight down there may be another floor. */
    public static int groundAfter(Player player, double x, double y, double nextX, double nextY) {
        final int ground = Geo.groundAfterStep(x, y, player.getZ(), nextX, nextY, player.getInstanceId());
        return ground == GeoEngine.NO_WAY
                ? Geo.height((int) Math.floor(nextX), (int) Math.floor(nextY), player.getZ())
                : ground;
    }

    /** Where a straight swim gets, not above the water unless the ground is. */
    public static GeoPoint swim(Player player, int x, int y, int z) {
        return swimStep(player, player.getX(), player.getY(), x, y, z);
    }

    /** {@link #swim} from the exact place of a player on its way to another one. */
    public static GeoPoint swimStep(Player player, double x, double y, double nextX, double nextY, int nextZ) {
        final int surface = surfaceOver(player);
        return Geo.swim(x, y, player.getZ(), nextX, nextY, Math.min(nextZ, surface), surface, player.getInstanceId());
    }

    /**
     * The height of a step on a way that nothing planned: that of the ground, onto which a player may fall and be hurt, or
     * the one it has when the ground lies under water.
     */
    public static int comeDown(Player player, int x, int y, int ground) {
        final int z = player.getZ();
        if (ground >= z) {
            return ground;
        }

        if (!player.isInsideZone(ZoneId.CASTLE)) {
            // By the surface: the zones of the open sea end above its bottom.
            for (ZoneType zone : ZoneManager.getInstance().getZones(x, y)) {
                if ((zone instanceof WaterZone water)
                        && (water.getWaterZ() > ground)
                        // Its own flag comes up to 100 units late.
                        && ((water.getWaterZ() <= z)
                                || player.isInsideZone(ZoneId.WATER)
                                || water.isInsideZone(player.getX(), player.getY(), z))) {
                    return Math.min(z, water.getWaterZ());
                }
            }
        }
        Falls.isFalling(player, ground);
        return ground;
    }

    /** Whether a closed door or a fence stands on the step it is about to take; a summon passes the door it attacks. */
    public static boolean meetsADoor(Creature creature, GeoPoint next) {
        final WorldRegion region = creature.getWorldRegion();
        return (region != null)
                && (region.hasDoors() || region.hasFences())
                && isObstructed(creature, creature.isSummon() ? attackedDoor(creature) : null, placeOf(creature), next);
    }

    /**
     * Whether it stands where the last search found no place nearer to the target, or a closed door before the next one,
     * and neither end has moved since. Asks for no search.
     */
    public static boolean cannotGetNearer(Creature creature, WorldObject target) {
        final LastPathSearch known = LAST_PATH_SEARCH.get(creature);
        final GeoPoint goal = placeOf(target);
        // Not the door its AI attacks: in the middle of a swing that is the one before.
        final Door attacked = hasPendingTargetAction(creature) && (target instanceof Door door) ? door : null;
        return (known != null)
                && known.from().equals(placeOf(creature))
                && known.goal().equals(goal)
                && openTurns(creature, attacked, known.path().turns(), goal).isEmpty();
    }

    /**
     * Whether the terrain leaves a way to the target; doors do not count, as the target may be one. The order that follows
     * takes the path from memory. True without a search when the player's searches are used up.
     */
    public static boolean canReach(Creature creature, WorldObject target) {
        if (!Geo.pathfinding() || Geo.canMove(creature, target)) {
            return true;
        }

        final GeoPath path = search(creature, placeOf(target));
        return (path == null) || path.complete();
    }

    /** A door closed before the next turn of a monster in pursuit or of a summon. */
    public static boolean isBarred(Creature creature, GeoPoint next) {
        return (isPursuing(creature) || creature.isSummon())
                && isObstructed(creature, attackedDoor(creature), placeOf(creature), next);
    }

    /** A closed door or a fence, but the door the creature attacks: it has to get to that one. */
    private static boolean isObstructed(Creature creature, Door attacked, GeoPoint from, GeoPoint to) {
        return creature.isSummon() || (attacked != null)
                ? Geo.obstructed(from, to, creature.getInstanceId(), attacked)
                : Geo.obstructed(from, to, creature.getInstanceId());
    }

    private static Door attackedDoor(Creature creature) {
        return hasPendingTargetAction(creature) && (creature.getAI().getTarget() instanceof Door door) ? door : null;
    }

    /** Remembers an order carried out by a way around; any other order, {@code null} too, forgets the last one. */
    public static void start(Creature creature, GeoPoint target, int distance, Route route) {
        if ((route != null) && ((route.kind() == Route.Kind.PATH) || route.endsShort())) {
            WAY_AROUND.attach(
                    creature,
                    WayAround.builder()
                            .target(target)
                            .distance(distance)
                            .endsShort(route.endsShort())
                            .build());
        } else {
            WAY_AROUND.detach(creature);
        }
    }

    /** Whether the move under way is the answer to this order already. */
    public static boolean isCarryingOut(Creature creature, GeoPoint target, int distance) {
        final WayAround way = creature.isMoving() ? WAY_AROUND.get(creature) : null;
        if ((way == null) || !keepsDistance(creature, way, distance)) {
            return false;
        }
        return (way.endsShort() && way.target().equals(target))
                || (creature.isOnGeodataPath()
                        && isInCellOf(way.target(), target)
                        && (way.target().z() == target.z()));
    }

    /** Whether the move under way ends before the target, so that the client must be sent the place and not the target. */
    public static boolean endsShort(Creature creature) {
        final WayAround way = creature.isMoving() ? WAY_AROUND.get(creature) : null;
        return (way != null) && way.endsShort();
    }

    /**
     * Not asked of a monster, which decides again every second, nor of a follower, who gets another random distance each
     * time.
     */
    private static boolean keepsDistance(Creature creature, WayAround way, int distance) {
        return !creature.isPlayable()
                || (creature.hasAI() && (creature.getAI().getIntention() == Intention.FOLLOW))
                || (way.distance() == distance);
    }

    private static boolean isInCellOf(GeoPoint a, GeoPoint b) {
        return ((a.x() >> 4) == (b.x() >> 4)) && ((a.y() >> 4) == (b.y() >> 4));
    }

    /**
     * A player and its summon have a limit of their own and are answered at once. Monsters have none, and a pack behind a
     * fence would search for as long as a pass may take.
     *
     * @return {@code false} when others have taken the time of this pass
     */
    private static boolean searchNow(Creature creature, GeoPoint goal) {
        return creature.isPlayable() || MassWork.runNow(Kind.WAY, () -> search(creature, goal));
    }

    /**
     * The order waits for its turn, the newest one in the place of the one before.
     *
     * @param pawn whom the creature goes to, {@code null} for a place
     * @param place where the pawn stands, or the place
     */
    public static void await(Creature creature, WorldObject pawn, GeoPoint place, int offset) {
        final boolean waits = isAwaited(creature);
        stopAwaiting(creature);
        final GeoPoint from = placeOf(creature);
        final PathSearches.Request request = isClick(creature)
                ? Movement.searches().ask(from, place, found -> takeWay(creature, from, place, found))
                : null;
        AwaitedWay.KEY.attach(
                creature,
                AwaitedWay.builder()
                        .intention(creature.getAI().getIntention())
                        .pawnHandle(pawn == null ? 0 : pawn.getObjectId())
                        .place(place)
                        .offset(offset)
                        .request(request)
                        .build());
        if ((request == null) && !waits) {
            MassWork.run(Kind.WAY, () -> giveAgain(creature));
        }
    }

    /** Whether the creature stands only because the way of its last order is not known yet. */
    public static boolean isAwaited(Creature creature) {
        return AwaitedWay.KEY.get(creature) != null;
    }

    /** The creature goes, or has another order, or none. */
    public static void stopAwaiting(Creature creature) {
        final AwaitedWay order = AwaitedWay.KEY.get(creature);
        if (order == null) {
            return;
        }
        if (order.request() != null) {
            Movement.searches().giveUp(order.request());
        }
        AwaitedWay.KEY.detach(creature);
    }

    /** A walk to somebody is not one: whoever it leads to has moved by the time an answer is back. */
    private static boolean isClick(Creature creature) {
        return creature.isPlayer() && creature.hasAI() && (creature.getAI().getIntention() == Intention.MOVE_TO);
    }

    /** A click takes the place of the one before it. */
    private static boolean hasRoomFor(Creature creature) {
        final AwaitedWay order = AwaitedWay.KEY.get(creature);
        return ((order != null) && (order.request() != null))
                || Movement.searches().hasRoom();
    }

    /** @param from where the player stood when it clicked; it may have walked on since */
    private static void takeWay(Creature creature, GeoPoint from, GeoPoint goal, GeoPath found) {
        final GeoPoint here = placeOf(creature);
        try {
            // Otherwise the order that is given again asks for another search.
            if (found.turns().isEmpty()
                    || isInCellOf(from, here)
                    || leadsOn(creature, found.turns().getFirst())) {
                LAST_PATH_SEARCH.attach(
                        creature,
                        LastPathSearch.builder()
                                .from(here)
                                .goal(goal)
                                .path(Geo.straighten(found, here, creature.getInstanceId()))
                                .build());
            }
        } finally {
            giveAgain(creature);
        }
    }

    private static boolean leadsOn(Creature creature, GeoPoint turn) {
        return Geo.canMove(creature, turn.x(), turn.y(), turn.z());
    }

    private static void giveAgain(Creature creature) {
        final AwaitedWay order = AwaitedWay.KEY.get(creature);
        AwaitedWay.KEY.detach(creature);
        if ((order == null)
                || !creature.isSpawned()
                || creature.isDead()
                || !creature.hasAI()
                || !isStillAbout(creature, order)) {
            return;
        }

        if (order.pawnHandle() == 0) {
            final GeoPoint place = order.place();
            final Location goal = new Location(place.x(), place.y(), place.z());
            if (order.request() == null) {
                creature.getAI().moveTo(goal);
            } else {
                // As if it had just come: a toggle meanwhile has changed what the player is about.
                creature.getAI().setIntentionMoveTo(goal);
            }
            return;
        }
        // It may stand elsewhere by now, or be gone.
        final WorldObject pawn = World.findObject(order.pawnHandle());
        if (pawn != null) {
            creature.getAI().moveToPawn(pawn, order.offset());
        }
    }

    /** A toggle and a skill without a time to cast let a player walk on, any other cast has taken the order away. */
    private static boolean isStillAbout(Creature creature, AwaitedWay order) {
        final Intention intention = creature.getAI().getIntention();
        return (intention == order.intention())
                || ((order.request() != null) && (intention == Intention.CAST) && !creature.isCastingNow());
    }

    private static boolean isKnown(Creature creature, GeoPoint goal) {
        final LastPathSearch known = LAST_PATH_SEARCH.get(creature);
        return (known != null)
                && known.from().equals(placeOf(creature))
                && known.goal().equals(goal);
    }

    /** {@code null} over the limit of the player whose click or summon it is; a monster always gets an answer. */
    private static GeoPath search(Creature creature, GeoPoint goal) {
        final GeoPoint from = placeOf(creature);
        if (isKnown(creature, goal)) {
            return LAST_PATH_SEARCH.require(creature).path();
        }

        final Player player = creature.isPlayable() ? creature.controller() : null;
        if ((player != null) && !maySearch(player)) {
            return null;
        }

        final GeoPath path = Geo.findPath(
                from.x(),
                from.y(),
                from.z(),
                goal.x(),
                goal.y(),
                goal.z(),
                creature.getInstanceId(),
                creature.isPlayer());
        LAST_PATH_SEARCH.attach(
                creature,
                LastPathSearch.builder().from(from).goal(goal).path(path).build());
        return path;
    }

    /**
     * The way up to the first closed door or fence, as a search knows the terrain only. None when that leaves only a place no
     * nearer than this one: the monster would walk to and fro.
     */
    private static List<GeoPoint> openTurns(Creature creature, Door attacked, List<GeoPoint> turns, GeoPoint goal) {
        final GeoPoint start = placeOf(creature);
        GeoPoint from = start;
        for (int i = 0; i < turns.size(); i++) {
            final GeoPoint next = turns.get(i);
            if (isObstructed(creature, attacked, from, next)) {
                final GeoPoint end = beforeObstacle(creature, attacked, from, next);
                if (distance(end, goal) >= distance(start, goal)) {
                    return List.of();
                }
                final List<GeoPoint> open = new ArrayList<>(turns.subList(0, i));
                if (!end.equals(from)) {
                    open.add(end);
                }
                return open;
            }
            from = next;
        }
        return turns;
    }

    /**
     * Where the body of the creature stands before what bars the straight way, {@code from} when it stands there already or
     * would come nearer by less than a cell: it would creep up to the door, asking for another way at every step.
     */
    private static GeoPoint beforeObstacle(Creature creature, Door attacked, GeoPoint from, GeoPoint to) {
        final double length = distance(from, to);
        double open = 0;
        double barred = 1;
        while (((barred - open) * length) > NEAR_ENOUGH) {
            final double middle = (open + barred) / 2;
            if (isObstructed(creature, attacked, from, onTheWay(from, to, middle))) {
                barred = middle;
            } else {
                open = middle;
            }
        }
        final double end = (open * length) - creature.getTemplate().getCollisionRadius();
        if (end < Geodata.CELL_SIZE) {
            return from;
        }
        return onTheGround(onTheWay(from, to, end / length));
    }

    private static GeoPoint onTheGround(GeoPoint place) {
        return new GeoPoint(place.x(), place.y(), Geo.height(place.x(), place.y(), place.z()));
    }

    private static GeoPoint onTheWay(GeoPoint from, GeoPoint to, double part) {
        return new GeoPoint(
                from.x() + (int) Math.round((to.x() - from.x()) * part),
                from.y() + (int) Math.round((to.y() - from.y()) * part),
                from.z() + (int) Math.round((to.z() - from.z()) * part));
    }

    /** The way up to the first turn within the distance of the goal, or to the point that far before it. */
    private static List<GeoPoint> endBefore(Creature creature, List<GeoPoint> turns, GeoPoint goal, int distance) {
        // A little nearer, as rounding must not leave it out of range.
        final int offset = Math.max(distance - 5, 0);
        int last = turns.size() - 1;
        while ((last > 0) && (distance(turns.get(last - 1), goal) <= offset)) {
            last--;
        }
        if (last < (turns.size() - 1)) {
            return turns.subList(0, last + 1);
        }

        final GeoPoint from = last == 0 ? placeOf(creature) : turns.get(last - 1);
        final double part = Math.max(0, 1 - (offset / distance(from, goal)));
        return endAt(turns, onTheGround(onTheWay(from, goal, part)));
    }

    private static List<GeoPoint> endAt(List<GeoPoint> turns, GeoPoint end) {
        final List<GeoPoint> ended = new ArrayList<>(turns);
        ended.set(ended.size() - 1, end);
        return ended;
    }

    private static GeoPoint placeOf(WorldObject object) {
        return new GeoPoint(object.getX(), object.getY(), object.getZ());
    }

    private static double distance(GeoPoint from, GeoPoint to) {
        final double dx = to.x() - from.x();
        final double dy = to.y() - from.y();
        final double dz = to.z() - from.z();
        return Math.sqrt((dx * dx) + (dy * dy) + (dz * dz));
    }

    /**
     * The order a creature carries out by a way that is not the straight one to its target. Gone with the next order.
     *
     * @param distance the distance from the target the order asked for
     * @param endsShort the way ends before the target, so the client must be sent the place and not the target
     */
    @Builder(toBuilder = true)
    private record WayAround(GeoPoint target, int distance, boolean endsShort) {}

    private static boolean maySearch(Player player) {
        return searchesOf(player).tryConsume(1);
    }

    private static Bucket searchesOf(Player player) {
        final Searches known = SEARCHES.get(player);
        if (known != null) {
            return known.limit();
        }
        final Searches searches = new Searches(PathSearchLimit.newBucket());
        SEARCHES.attach(player, searches);
        return searches.limit();
    }

    private record Searches(Bucket limit) {}

    /**
     * The last path search of a creature, so that one place and one goal are searched once.
     *
     * @param from where the creature stood
     */
    @Builder(toBuilder = true)
    private record LastPathSearch(GeoPoint from, GeoPoint goal, GeoPath path) {}
}
