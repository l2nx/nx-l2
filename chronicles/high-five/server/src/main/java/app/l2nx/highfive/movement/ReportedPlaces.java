/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement;

import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.entity.zone.type.WaterZone;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.movement.model.WalkAllowance;
import app.l2nx.highfive.movement.view.MovementStopped;
import app.l2nx.highfive.movement.view.PositionCorrected;
import app.l2nx.highfive.observer.Observers;
import app.l2nx.highfive.partition.WorldPartition;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * What the server makes of the place a client says its player is at. The place of the server counts. It walks the player
 * by itself, so a report corrects the client and moves nobody; only with the arrow keys the client leads, as far as it
 * can have walked since and along an open way.
 */
@Slf4j
@Component
public class ReportedPlaces {
    /** Walking grows the allowance a little faster than it is used, as the clocks and the rounding differ. */
    private static final double GROWTH = 1.15;

    /** A lag of this long, or the reports it held back, pass as a walk. */
    private static final double LIMIT_SECONDS = 2;

    /**
     * Who stands has no walk to catch up with, and a cast or a root must not save one up. A client that slides along a wall
     * the server has stopped at reports once a second.
     */
    private static final double STANDING_LIMIT_SECONDS = 1.25;

    /** How far behind the server a client can be when something stops it. */
    private static final double BEHIND_SECONDS = 1;

    /** Two cells: the collision of the client is not the geodata of the server. */
    private static final int TOLERANCE = 32;

    /** A client that falls or has sunk under the ground is farther off than this. */
    private static final int HEIGHT_TOLERANCE = 200;

    private static final int OBSERVER_STEP = 1_000;

    /** Beyond the world by a little: a client that falls through its ground is told where it is. */
    private static final int MOST_HEIGHT = 20_000;

    private static final long CORRECTION_MILLIS = 1_000;
    private static final int SUSPICIOUS_REFUSALS = 20;
    private static final long WARNING_MILLIS = 60_000;

    /** Why a client was told another place than it said. */
    public enum Reason {
        /** Farther than it can have walked. */
        TOO_FAR,
        /** Terrain, a door or a fence lies between. */
        BLOCKED,
        /** The player cannot walk now. */
        HELD,
        /** The server has walked the player elsewhere. */
        DRIFT
    }

    private final Map<Reason, Counter> refused = new EnumMap<>(Reason.class);

    public ReportedPlaces(MeterRegistry registry) {
        for (Reason reason : Reason.values()) {
            refused.put(
                    reason,
                    Counter.builder("l2nx.movement.corrections")
                            .description("Places reported by clients that the server did not take over")
                            .tag("reason", reason.name().toLowerCase(Locale.ROOT))
                            .register(registry));
        }
    }

    /** A client may name any place. Asked before anything is counted from it: differences of such numbers do not fit into an int. */
    public static boolean isInWorld(int x, int y, int z) {
        return (x >= World.WORLD_X_MIN)
                && (x < World.WORLD_X_MAX)
                && (y >= World.WORLD_Y_MIN)
                && (y < World.WORLD_Y_MAX)
                && (z >= -MOST_HEIGHT)
                && (z <= MOST_HEIGHT);
    }

    /**
     * Moves a player led by the arrow keys to the place its client reports.
     *
     * @return {@code true} when it was moved, {@code false} when it stays where the server has it: the client was
     *     corrected then, unless it is as good as there
     */
    public boolean follow(Player player, int x, int y, int z) {
        final GeoPoint here = placeOf(player);
        final GeoPoint reported = new GeoPoint(x, y, z);
        if (!isInWorld(x, y, z)) {
            return refuse(player, grown(player, here), reported, Reason.TOO_FAR);
        }
        if (Observers.isObserver(player)) {
            // It is held like a paralysed one and touches nothing: only its view moves.
            final boolean near = flatDistance(here, reported) < OBSERVER_STEP;
            if (near) {
                player.setSyncedXYZ(x, y, z);
            }
            return near;
        }

        final WalkAllowance allowance = grown(player, here);
        if (isHeld(player)) {
            return stay(player, allowance, here, reported, Reason.HELD);
        }

        // Before any question to the geodata, whose price grows with the distance.
        if (flatDistance(allowance.place(), reported) > (allowance.units() + TOLERANCE)) {
            return stay(player, allowance, here, reported, Reason.TOO_FAR);
        }

        final boolean onGround = !floats(player) && Geo.covers(x, y);
        final GeoPoint reached = reached(player, here, reported, onGround);
        if (flatDistance(reached, reported) > TOLERANCE) {
            return refuse(player, allowance, reported, Reason.BLOCKED);
        }

        // On the ground the server chooses the height, so a slope costs nothing, and falling costs nobody anything.
        final double walked = flatDistance(allowance.place(), reached);
        final double climbed = onGround || isFall(here, reported) ? 0 : Math.abs((double) reached.z() - here.z());
        final double used = Math.hypot(walked, climbed);
        if (used > allowance.units()) {
            return climbed > TOLERANCE
                    ? refuse(player, allowance, reported, Reason.TOO_FAR)
                    : stay(player, allowance, here, reported, Reason.TOO_FAR);
        }

        take(player, allowance, reached, used);
        player.setSyncedXYZ(reached.x(), reached.y(), reached.z());
        player.revalidateZone(false);
        return true;
    }

    /**
     * Moves a player to where its client has walked it by itself, in a straight way of so many units at most, or as far as
     * it may walk anyway. Both are spent by it, so nobody gains a step by asking again and again.
     *
     * @return whether it was moved: the place is not farther, and nothing lies between
     */
    public boolean followStraight(Player player, double units, int x, int y, int z) {
        final GeoPoint here = placeOf(player);
        final GeoPoint reported = new GeoPoint(x, y, z);
        final WalkAllowance allowance = grown(player, here);
        if (isHeld(player) || (flatDistance(here, reported) > Math.max(units * GROWTH, allowance.units()))) {
            return false;
        }
        final GeoPoint reached = reached(player, here, reported, !floats(player) && Geo.covers(x, y));
        if (flatDistance(reached, reported) > TOLERANCE) {
            return false;
        }

        take(player, allowance, reached, allowance.units());
        player.setSyncedXYZ(reached.x(), reached.y(), reached.z());
        player.revalidateZone(false);
        return true;
    }

    /**
     * Lets a swimming or flying player, or one without ground in the geodata, move to the height its client reports: down
     * to the ground at any speed, up as far as it can have moved. The rest of the way up is left to the next reports: a
     * client that is told to stop keeps its height, so it would be told so after every click.
     */
    public void followHeight(Player player, int z) {
        final GeoPoint here = placeOf(player);
        final GeoPoint reported = new GeoPoint(here.x(), here.y(), z);
        final WalkAllowance allowance = grown(player, here);
        final int height;
        if (Routes.swims(player)) {
            height = Routes.swim(player, here.x(), here.y(), z).z();
        } else {
            height = z < here.z() ? down(here, reported) : z;
        }
        final double moved = isFall(here, reported) ? 0 : Math.abs((double) height - here.z());
        final double walked = flatDistance(allowance.place(), here);
        final double used = Math.hypot(walked, moved);
        if ((moved == 0) || (used <= allowance.units())) {
            take(player, allowance, new GeoPoint(here.x(), here.y(), height), used);
            player.setXYZ(here.x(), here.y(), height);
            player.revalidateZone(false);
            return;
        }

        final double left = Math.sqrt(Math.max(0, (allowance.units() * allowance.units()) - (walked * walked)));
        final int reached = here.z() + (int) (Math.signum((double) height - here.z()) * left);
        final WalkAllowance rest = spent(allowance, new GeoPoint(here.x(), here.y(), reached), Math.max(walked, left));
        player.setXYZ(here.x(), here.y(), reached);
        player.revalidateZone(false);
        if (Math.abs((double) height - reached) > HEIGHT_TOLERANCE) {
            refuse(player, rest, reported, Reason.TOO_FAR);
        } else {
            WalkAllowance.KEY.attach(player, rest.toBuilder().refusals(0).build());
        }
    }

    /**
     * The server sends a player off on a straight way, of which a longer one has several. What was walked or saved up until
     * now is settled here, so {@link #fallBack} knows this way alone.
     */
    public static void setOff(Player player) {
        final GeoPoint here = placeOf(player);
        final WalkAllowance allowance = grown(player, here);
        WalkAllowance.KEY.attach(player, spent(allowance, here, flatDistance(allowance.place(), here)));
        LastPlace.keep(player, here);
    }

    /** The client of a player the server leads agrees with the server. What the server has walked is counted. */
    public void agree(Player player) {
        final GeoPoint here = placeOf(player);
        final WalkAllowance allowance = grown(player, here);
        take(player, allowance, here, flatDistance(allowance.place(), here));
    }

    /**
     * Puts a player back to where its client is: stopped by a tree or a corner the geodata does not know, or slower in the
     * water. That is behind the server, on the straight way it is leading the player. The player is put on that way and
     * never beside or beyond it, so no number of claims gains anybody a step; and back by a second of its way at most, so
     * nobody leaves a fight by it.
     *
     * @param z counts in the water only: there no ground says how high the player was on its way
     */
    public void fallBack(Player player, int x, int y, int z) {
        final GeoPoint here = placeOf(player);
        final WalkAllowance allowance = grown(player, here);
        if (Routes.swims(player)) {
            swimBack(player, allowance, here, new GeoPoint(x, y, z));
            return;
        }
        final GeoPoint start = allowance.place();
        final double led = flatDistance(start, here);
        if (led < 1) {
            return;
        }

        final double alongX = ((double) here.x() - start.x()) / led;
        final double alongY = ((double) here.y() - start.y()) / led;
        final double along = (((double) x - start.x()) * alongX) + (((double) y - start.y()) * alongY);
        final double beside = (((double) y - start.y()) * alongX) - (((double) x - start.x()) * alongY);
        if ((along > led) || (Math.abs(beside) > TOLERANCE)) {
            return;
        }

        final double part = Math.max(0, Math.max(along, led - (player.getStat().getMoveSpeed() * BEHIND_SECONDS)));
        final GeoPoint onTheWay = new GeoPoint(
                start.x() + (int) Math.round(part * alongX), start.y() + (int) Math.round(part * alongY), here.z());

        // Looked for from the height it had there: under a balcony, the balcony is nearer to the top of the stairs.
        final int walkedAt = start.z() + (int) Math.round((here.z() - start.z()) * (part / led));
        final int height = !floats(player) && Geo.covers(onTheWay.x(), onTheWay.y())
                ? Geo.height(onTheWay.x(), onTheWay.y(), walkedAt)
                : here.z();
        take(player, allowance, new GeoPoint(onTheWay.x(), onTheWay.y(), height), led);
        player.setSyncedXYZ(onTheWay.x(), onTheWay.y(), height);
        player.revalidateZone(false);
    }

    /**
     * {@link #fallBack} in the water. A client dives later than the server or not at all, so it can be behind in its height
     * alone, and still be so when the server has arrived. It pays for the way to where it is put and not for the whole one,
     * or nothing would be left for the height it reports.
     */
    private void swimBack(Player player, WalkAllowance allowance, GeoPoint here, GeoPoint reported) {
        final GeoPoint start = allowance.place();
        // Farther than it can have swum it was not led, but put there.
        if (isHeld(player) || (distance(start, here) > allowance.units())) {
            return;
        }

        double toX = here.x();
        double toY = here.y();
        final double led = flatDistance(start, here);
        if (led >= 1) {
            final double alongX = ((double) here.x() - start.x()) / led;
            final double alongY = ((double) here.y() - start.y()) / led;
            final double fromStartX = (double) reported.x() - start.x();
            final double fromStartY = (double) reported.y() - start.y();
            if (Math.abs((fromStartY * alongX) - (fromStartX * alongY)) > TOLERANCE) {
                return;
            }
            final double part = Math.clamp((fromStartX * alongX) + (fromStartY * alongY), 0, led);
            toX = start.x() + (part * alongX);
            toY = start.y() + (part * alongY);
        }
        final int toZ = Math.clamp(reported.z(), Math.min(start.z(), here.z()), Math.max(start.z(), here.z()));
        final double back = Math.hypot(Math.hypot(toX - here.x(), toY - here.y()), (double) toZ - here.z());
        if (back < 1) {
            return;
        }

        final double share = Math.min(1, (player.getStat().getMoveSpeed() * BEHIND_SECONDS) / back);
        final GeoPoint place = new GeoPoint(
                here.x() + (int) Math.round((toX - here.x()) * share),
                here.y() + (int) Math.round((toY - here.y()) * share),
                here.z() + (int) Math.round((toZ - here.z()) * share));
        final GeoPoint reached = Routes.swim(player, place.x(), place.y(), place.z());
        if ((reached.x() != place.x()) || (reached.y() != place.y())) {
            return;
        }
        take(player, allowance, reached, distance(start, reached));
        player.setSyncedXYZ(reached.x(), reached.y(), reached.z());
        player.revalidateZone(false);
    }

    /** Whether the player moves through water or air, where the ground does not lead it. */
    public static boolean floats(Player player) {
        return player.isFlying() || Routes.swims(player);
    }

    private static void take(Player player, WalkAllowance allowance, GeoPoint place, double used) {
        WalkAllowance.KEY.attach(
                player, spent(allowance, place, used).toBuilder().refusals(0).build());
    }

    private static WalkAllowance spent(WalkAllowance allowance, GeoPoint place, double used) {
        return allowance.toBuilder()
                .place(place)
                .units(Math.max(0, allowance.units() - used))
                .build();
    }

    /** Tells the client where its player is, at most once a second: more would only make it jerk. */
    public void correct(Player player, int x, int y, int z, Reason reason) {
        refuse(player, grown(player, placeOf(player)), new GeoPoint(x, y, z), reason);
    }

    private boolean refuse(Player player, WalkAllowance allowance, GeoPoint reported, Reason reason) {
        refused.get(reason).increment();
        final long now = WorldPartition.loop().gameNow();
        final boolean due = (now - allowance.correctedAtGameMillis()) >= CORRECTION_MILLIS;
        final int refusals = allowance.refusals() + 1;
        final boolean suspicious =
                (refusals >= SUSPICIOUS_REFUSALS) && ((now - allowance.warnedAtGameMillis()) >= WARNING_MILLIS);
        final GeoPoint here = placeOf(player);
        // What the server has walked meanwhile counts too, or a wrong report would make it free.
        WalkAllowance.KEY.attach(
                player,
                allowance.toBuilder()
                        .place(here)
                        .units(Math.max(0, allowance.units() - flatDistance(allowance.place(), here)))
                        .correctedAtGameMillis(due ? now : allowance.correctedAtGameMillis())
                        .refusals(suspicious ? 0 : refusals)
                        .warnedAtGameMillis(suspicious ? now : allowance.warnedAtGameMillis())
                        .build());
        log.debug(
                "{} is at {} and reported {}: {}, {} units left, corrected {}",
                player,
                here,
                reported,
                reason,
                Math.round(allowance.units()),
                due);
        if (due) {
            // In the water a client that gets a corrected position stands on the bottom at once.
            if (floats(player)) {
                stop(player);
            } else {
                player.getPort().emit(PositionCorrected.of(player));
            }
        }
        if (suspicious) {
            log.warn("{} reported {} places in a row it cannot be at, the last one: {}", player, refusals, reason);
        }
        return false;
    }

    /** The client ends its way by the order, so the server ends it too, or it would go on alone until the next click. */
    private static void stop(Player player) {
        if (!player.isMoving()) {
            player.getPort().emit(MovementStopped.of(player));
            return;
        }
        player.stopMove(null);
        if (player.hasAI()) {
            // Whoever was on its way to a target sets out again, and its client is told so.
            player.getAI().notifyActionArrivedBlocked(player.getLocation());
        }
    }

    /**
     * The allowance now. Where the server has moved the player farther than that, by a teleport or a skill, it starts from
     * there and empty: the client catches up with the server, never the other way round.
     */
    private static WalkAllowance grown(Player player, GeoPoint here) {
        final long now = WorldPartition.loop().gameNow();
        final double speed = player.getStat().getMoveSpeed();
        final double limit = speed * (player.isMoving() ? LIMIT_SECONDS : STANDING_LIMIT_SECONDS);
        final WalkAllowance last = WalkAllowance.KEY.get(player);
        if (last == null) {
            return WalkAllowance.builder()
                    .place(here)
                    .units(limit)
                    .atGameMillis(now)
                    .correctedAtGameMillis(now - CORRECTION_MILLIS)
                    .warnedAtGameMillis(now - WARNING_MILLIS)
                    .build();
        }

        final double units = Math.min(limit, last.units() + ((speed * GROWTH * (now - last.atGameMillis())) / 1_000));
        final boolean movedByServer = flatDistance(last.place(), here) > units;
        return last.toBuilder()
                .place(movedByServer ? here : last.place())
                .units(movedByServer ? 0 : units)
                .atGameMillis(now)
                .build();
    }

    private static GeoPoint reached(Player player, GeoPoint here, GeoPoint reported, boolean onGround) {
        if (onGround) {
            final Location reached = Geo.reachable(player, reported.x(), reported.y(), here.z());
            final int surface = surfaceAt(reported, reached.getZ());
            final int height =
                    surface > reached.getZ() ? Math.min(Math.min(reported.z(), here.z()), surface) : reached.getZ();
            return new GeoPoint(reached.getX(), reached.getY(), height);
        }
        if (Routes.swims(player)) {
            return Routes.swim(player, reported.x(), reported.y(), reported.z());
        }
        // In the air the ground says nothing about the way, doors and fences do.
        return Geo.obstructed(here, reported, player.getInstanceId())
                ? here
                : new GeoPoint(
                        reported.x(), reported.y(), reported.z() < here.z() ? down(here, reported) : reported.z());
    }

    /** Nothing but the ground holds it, so the way down takes no time. A layer above says nothing about what is below. */
    private static boolean isFall(GeoPoint here, GeoPoint to) {
        return (to.z() <= here.z())
                && (!Geo.covers(to.x(), to.y()) || (Geo.height(to.x(), to.y(), here.z()) <= here.z()));
    }

    /** How deep it gets on its way down to the height its client reports: not through a floor. */
    private static int down(GeoPoint here, GeoPoint to) {
        if (!Geo.covers(to.x(), to.y())) {
            return to.z();
        }
        final int nearest = Geo.height(to.x(), to.y(), here.z());
        if (nearest <= here.z()) {
            return Math.max(to.z(), nearest);
        }
        final int below = Geo.height(to.x(), to.y(), to.z());
        return below <= here.z() ? Math.max(to.z(), below) : to.z();
    }

    /**
     * Off a pier the ground is the bottom of the sea, and the player floats above it. Its client is still in the air when it
     * says so first, so the zone of the water does not hold the place yet.
     *
     * @return the ground where nobody swims
     */
    private static int surfaceAt(GeoPoint reported, int ground) {
        int surface = ground;
        if ((reported.z() - ground) > TOLERANCE) {
            for (ZoneType zone : ZoneManager.getInstance().getZones(reported.x(), reported.y())) {
                if (zone instanceof WaterZone water) {
                    surface = Math.max(surface, water.getWaterZ());
                }
            }
        }
        return surface;
    }

    /** A client that is as good as where the server has its player is left alone, and starts from there. */
    private boolean stay(Player player, WalkAllowance allowance, GeoPoint here, GeoPoint reported, Reason reason) {
        if ((flatDistance(here, reported) > TOLERANCE)
                || (Math.abs((double) reported.z() - here.z()) > HEIGHT_TOLERANCE)) {
            return refuse(player, allowance, reported, reason);
        }
        WalkAllowance.KEY.attach(player, allowance.toBuilder().refusals(0).build());
        return false;
    }

    private static boolean isHeld(Player player) {
        return player.isMovementDisabled()
                || player.isOutOfControl()
                || Seats.isSitting(player)
                || player.isCastingNow()
                || player.isAttackingNow();
    }

    private static GeoPoint placeOf(Player player) {
        return new GeoPoint(player.getX(), player.getY(), player.getZ());
    }

    private static double distance(GeoPoint from, GeoPoint to) {
        return Math.hypot(flatDistance(from, to), (double) to.z() - from.z());
    }

    // In double: the client sends any int, and an int square wraps to a small or negative distance.
    private static double flatDistance(GeoPoint from, GeoPoint to) {
        return Math.hypot((double) to.x() - from.x(), (double) to.y() - from.y());
    }
}
