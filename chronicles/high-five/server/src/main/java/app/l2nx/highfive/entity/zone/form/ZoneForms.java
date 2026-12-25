/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.zone.form;

import app.l2nx.highfive.entity.zone.ZoneForm;
import java.util.ArrayList;
import java.util.List;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

/** Reads the shape of a zone or a territory: its attributes and a {@code <node>} for each point. */
public final class ZoneForms {
    private ZoneForms() {}

    /** @throws IllegalArgumentException when the points do not make the shape */
    public static ZoneForm read(Node zone) {
        final NamedNodeMap attributes = zone.getAttributes();
        final Node shapeNode = attributes.getNamedItem("shape");
        final String shape = shapeNode == null ? "NPoly" : shapeNode.getNodeValue();
        final int minZ = number(attributes, "minZ");
        final int maxZ = number(attributes, "maxZ");
        final List<int[]> points = pointsOf(zone);
        return switch (shape) {
            case "Cuboid" -> {
                require(points.size() == 2, "a Cuboid has two points, not " + points.size());
                final int[] first = points.getFirst();
                final int[] second = points.getLast();
                yield new ZoneCuboid(first[0], second[0], first[1], second[1], minZ, maxZ);
            }
            case "NPoly" -> {
                require(points.size() > 2, "an NPoly has three points or more, not " + points.size());
                yield new ZoneNPoly(
                        points.stream().mapToInt(point -> point[0]).toArray(),
                        points.stream().mapToInt(point -> point[1]).toArray(),
                        minZ,
                        maxZ);
            }
            case "Cylinder" -> {
                final int radius = number(attributes, "rad");
                require(points.size() == 1, "a Cylinder has one point, not " + points.size());
                require(radius > 0, "the radius of a Cylinder is above 0, not " + radius);
                yield new ZoneCylinder(points.getFirst()[0], points.getFirst()[1], minZ, maxZ, radius);
            }
            default -> throw new IllegalArgumentException("there is no shape " + shape);
        };
    }

    /** The files of zones write the coordinates in capitals, those of spawns do not. */
    private static List<int[]> pointsOf(Node zone) {
        final List<int[]> points = new ArrayList<>();
        for (Node node = zone.getFirstChild(); node != null; node = node.getNextSibling()) {
            if ("node".equals(node.getNodeName())) {
                final NamedNodeMap point = node.getAttributes();
                final boolean capitals = point.getNamedItem("X") != null;
                points.add(new int[] {number(point, capitals ? "X" : "x"), number(point, capitals ? "Y" : "y")});
            }
        }
        return points;
    }

    private static int number(NamedNodeMap attributes, String name) {
        final Node node = attributes.getNamedItem(name);
        require(node != null, name + " is missing");
        return Integer.decode(node.getNodeValue());
    }

    private static void require(boolean holds, String mistake) {
        if (!holds) {
            throw new IllegalArgumentException(mistake);
        }
    }
}
