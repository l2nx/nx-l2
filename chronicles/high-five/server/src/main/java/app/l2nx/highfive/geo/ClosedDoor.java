/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.geo;

import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.highfive.entity.actor.instance.Door;
import java.awt.geom.Line2D;

/**
 * Whether one door bars the way from here to there. Seen from above a door is a box of four corners, up to 800 deep where
 * it is a castle wall. An open or broken one bars nothing.
 */
public final class ClosedDoor {
    private static final int CORNERS = 4;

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
