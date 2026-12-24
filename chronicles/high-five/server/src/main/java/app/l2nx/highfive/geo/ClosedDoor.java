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
package app.l2nx.highfive.geo;

import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.highfive.entity.actor.Door;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;

/**
 * Whether one door bars the way from here to there. Seen from above a door is a box of four corners, up to 800 deep where
 * it is a castle wall. An open or broken one bars nothing.
 */
public final class ClosedDoor {
    private static final int CORNERS = 4;
    /** From the face of a door to who stands before it, where the reach allows it: more than a cell of the geodata. */
    private static final int GAP = 20;
    /** Less than the reach, or a rounded coordinate would lie outside it. */
    private static final int ROUNDING = 5;

    private ClosedDoor() {}

    /**
     * The way of a summon, or of a monster that attacks some door. It may stand in the box: at a wall it attacked before,
     * or where a gate closed around it. Then it leaves the box on its own side, but does not pass the middle. From outside
     * the first face stops it. Everybody else is asked about faces alone, on the way out too.
     */
    public static boolean barsTheWay(Door door, GeoPoint from, GeoPoint to, int instanceId) {
        return contains(door, from)
                ? isClosed(door, instanceId) && crossesTheMiddle(door, from, to)
                : crossesFaces(door, from, to, instanceId, 1);
    }

    /**
     * Whether the straight line goes through this many faces of the box, between its bottom and its top. A walk is stopped
     * by one, sight by two: a door does not hide who stands in it.
     */
    public static boolean crossesFaces(Door door, GeoPoint from, GeoPoint to, int instanceId, int faces) {
        if (!isClosed(door, instanceId)) {
            return false;
        }

        int crossed = 0;
        for (int i = 0; i < CORNERS; i++) {
            if (crossesFace(door, i, (i + 1) % CORNERS, from, to) && (++crossed == faces)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Where somebody goes to strike a closed door: the first place within reach on the shortest way to its face. The straight
     * way to the door itself ends inside its box, and the door bars it.
     *
     * @param reach from the place of the door, which may lie at one end of it
     * @return {@code null} where the door is not in the way: it is open, one stands beside it or in its box, or no place
     *     before it is within reach
     */
    public static GeoPoint placeBefore(Door door, GeoPoint from, int reach) {
        if (!isClosed(door, door.getInstanceId())) {
            return null;
        }

        // Seen from the place of the door: how far through it, and how far along it.
        final Point2D along = direction(door, door.getDepthSide() + 1, (door.getDepthSide() + 2) % CORNERS);
        // Not from its other side: some doors have no depth.
        final Point2D through = new Point2D.Double(along.getY(), -along.getX());
        double front = Double.NEGATIVE_INFINITY;
        double back = Double.POSITIVE_INFINITY;
        double left = Double.POSITIVE_INFINITY;
        double right = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < CORNERS; i++) {
            final double depth = distanceAlong(door, through, door.getX(i), door.getY(i));
            final double width = distanceAlong(door, along, door.getX(i), door.getY(i));
            front = Math.max(front, depth);
            back = Math.min(back, depth);
            left = Math.min(left, width);
            right = Math.max(right, width);
        }

        final double fromDepth = distanceAlong(door, through, from.x(), from.y());
        final double fromWidth = distanceAlong(door, along, from.x(), from.y());
        final double near = reach - ROUNDING;
        final double goalDepth;
        if ((fromDepth > front) && (front < near)) {
            goalDepth = Math.min(fromDepth, front + Math.min(GAP, (near - front) / 2));
        } else if ((fromDepth < back) && (-back < near)) {
            goalDepth = Math.max(fromDepth, back - Math.min(GAP, (near + back) / 2));
        } else {
            return null;
        }
        final double middle = (left + right) / 2;
        final double aside = Math.sqrt((near * near) - (goalDepth * goalDepth));
        final double mostLeft = Math.max(Math.min(left + GAP, middle), -aside);
        final double mostRight = Math.min(Math.max(right - GAP, middle), aside);
        if (mostLeft > mostRight) {
            return null;
        }
        final double goalWidth = Math.clamp(fromWidth, mostLeft, mostRight);

        final double part = partUntilNear(fromDepth, fromWidth, goalDepth - fromDepth, goalWidth - fromWidth, near);
        final double depth = fromDepth + (part * (goalDepth - fromDepth));
        final double width = fromWidth + (part * (goalWidth - fromWidth));
        return new GeoPoint(
                (int) Math.round(door.getX() + (depth * through.getX()) + (width * along.getX())),
                (int) Math.round(door.getY() + (depth * through.getY()) + (width * along.getY())),
                from.z());
    }

    /** What part of the way leads into the circle around 0, 0 where the way ends. */
    private static double partUntilNear(double x, double y, double wayX, double wayY, double radius) {
        final double outside = (x * x) + (y * y) - (radius * radius);
        if (outside <= 0) {
            return 0;
        }
        final double square = (wayX * wayX) + (wayY * wayY);
        final double half = (x * wayX) + (y * wayY);
        // The way may end exactly on the circle.
        return Math.min(1, (-half - Math.sqrt(Math.max(0, (half * half) - (square * outside)))) / square);
    }

    private static Point2D direction(Door door, int corner, int next) {
        final double x = (double) door.getX(next) - door.getX(corner);
        final double y = (double) door.getY(next) - door.getY(corner);
        final double length = Math.hypot(x, y);
        return new Point2D.Double(x / length, y / length);
    }

    private static double distanceAlong(Door door, Point2D direction, int x, int y) {
        return ((x - door.getX()) * direction.getX()) + ((y - door.getY()) * direction.getY());
    }

    private static boolean isClosed(Door door, int instanceId) {
        return (instanceId == door.getInstanceId())
                && !door.isDead()
                && !door.isOpen()
                && door.checkCollision()
                // One door of the data has no box, its corners are all 0, 0.
                && (door.getX(0) != 0);
    }

    private static boolean crossesFace(Door door, int corner, int next, GeoPoint from, GeoPoint to) {
        final int faceX = door.getX(next) - door.getX(corner);
        final int faceY = door.getY(next) - door.getY(corner);
        final int wayX = to.x() - from.x();
        final int wayY = to.y() - from.y();
        final int denominator = (wayX * faceY) - (wayY * faceX);
        // Parallel.
        if (denominator == 0) {
            return false;
        }

        final int offsetX = from.x() - door.getX(corner);
        final int offsetY = from.y() - door.getY(corner);
        final float alongTheWay = (float) ((faceX * offsetY) - (faceY * offsetX)) / denominator;
        final float alongTheFace = (float) ((wayX * offsetY) - (wayY * offsetX)) / denominator;
        if ((alongTheWay < 0) || (alongTheWay > 1) || (alongTheFace < 0) || (alongTheFace > 1)) {
            return false;
        }
        final int height = Math.round(from.z() + (alongTheWay * (to.z() - from.z())));
        return (height > door.getZMin()) && (height < door.getZMax());
    }

    private static boolean contains(Door door, GeoPoint place) {
        if ((place.z() < door.getZMin()) || (place.z() > door.getZMax())) {
            return false;
        }
        boolean left = false;
        boolean right = false;
        for (int i = 0; i < CORNERS; i++) {
            final int next = (i + 1) % CORNERS;
            final int side = Line2D.relativeCCW(
                    door.getX(i), door.getY(i), door.getX(next), door.getY(next), place.x(), place.y());
            left |= side > 0;
            right |= side < 0;
        }
        return !(left && right);
    }

    /**
     * The middle runs from end to end of the door and through the place of the door, to which attackers walk: so an attack
     * from one side never ends beyond it.
     */
    private static boolean crossesTheMiddle(Door door, GeoPoint from, GeoPoint to) {
        // The two ends of the door are the sides that run along the way through it.
        final int end = door.getDepthSide();
        final int otherEnd = end + 2;
        final double endX = (door.getX(end) + door.getX(end + 1)) / 2.0;
        final double endY = (door.getY(end) + door.getY(end + 1)) / 2.0;
        final double alongX = ((door.getX(otherEnd) + door.getX((otherEnd + 1) % CORNERS)) / 2.0) - endX;
        final double alongY = ((door.getY(otherEnd) + door.getY((otherEnd + 1) % CORNERS)) / 2.0) - endY;
        // How far the place of the door lies beside the line between the ends, as a part of the length of that line.
        final double shift = (((door.getX() - endX) * alongY) - ((door.getY() - endY) * alongX))
                / ((alongX * alongX) + (alongY * alongY));
        final double middleX = endX + (shift * alongY);
        final double middleY = endY - (shift * alongX);
        final Line2D middle = new Line2D.Double(middleX, middleY, middleX + alongX, middleY + alongY);
        // From exactly on the line one of the two sides is open, or nobody could leave from there.
        return middle.intersectsLine(from.x(), from.y(), to.x(), to.y())
                && ((middle.relativeCCW(from.x(), from.y()) > 0) != (middle.relativeCCW(to.x(), to.y()) > 0));
    }
}
