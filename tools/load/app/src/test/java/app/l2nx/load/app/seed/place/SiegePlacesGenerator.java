/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.seed.place;

import app.l2nx.engine.geo.GeoEngine;
import app.l2nx.engine.geo.PathSearch;
import app.l2nx.load.bot.model.Position;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import lombok.Builder;

/**
 * Makes {@link SiegePlaces#RESOURCE} from the geodata; run it by the Gradle task {@code siegePlaces}. Every point can be
 * walked to from the others of its list, and the front from the camp.
 */
final class SiegePlacesGenerator {
    /** Points of one block come one after the other, so a clan stands together. */
    private static final int BLOCK = 400;

    private static final List<Castle> CASTLES = List.of(Castle.builder()
            .name("giran")
            // No further from the entrance than one leg of a march, which would lead into a wall if it were cut in two.
            .inside(new Area(113_700, 143_700, 116_700, 146_700, -2_632, 200, 60))
            // West of the ground of the siege, which begins at 109,026.
            .camp(new Area(104_600, 143_400, 108_600, 147_000, -3_300, 400, 60))
            // Inside the zone giran_castle_headquarter_territory1, where a clan may put up its headquarters.
            .front(new Area(110_200, 143_400, 111_890, 147_000, -2_824, 150, 60))
            .way(List.of(at(107_500, 145_000, -3_450), at(109_500, 145_000, -2_900), at(111_500, 145_000, -2_824)))
            // Behind the outer gate, past the stairs that stand right in the way.
            .entrance(at(114_000, 144_200, -2_784))
            // The gate stands at 112,857.
            .beforeGate(new Area(112_200, 144_500, 112_800, 145_260, -2_850, 60, 40))
            .outerGate(List.of(23_220_001, 23_220_002))
            .gates(List.of(23_220_001, 23_220_002, 23_220_005, 23_220_006))
            .build());

    private final GeoEngine geo;
    private final PathSearch search;

    private SiegePlacesGenerator(GeoEngine geo) {
        this.geo = geo;
        search = geo.pathSearch();
    }

    /** @param args the geodata directory, the file to write */
    public static void main(String[] args) throws Exception {
        final SiegePlacesGenerator generator = new SiegePlacesGenerator(GroundWithoutDoors.load(Path.of(args[0])));
        final List<String> lines = new ArrayList<>();
        for (Castle castle : CASTLES) {
            generator.requireWay(castle.way());
            generator.requireWay(List.of(castle.way().getLast(), castle.entrance()));
            final Position camp = castle.way().getFirst();
            final Position front = castle.way().getLast();
            lines.add(castle.name() + " inside "
                    + generator.points(castle.inside(), castle.entrance(), castle.entrance()));
            lines.add(castle.name() + " entrance " + text(castle.entrance()));
            lines.add(castle.name() + " camp " + generator.points(castle.camp(), camp, front));
            lines.add(castle.name() + " front " + generator.points(castle.front(), front, front));
            lines.add(castle.name() + " before-gate "
                    + generator.points(castle.beforeGate(), castle.entrance(), castle.entrance()));
            lines.add(castle.name() + " outer-gate " + text(castle.outerGate()));
            lines.add(castle.name() + " gates " + text(castle.gates()));
        }
        Files.writeString(Path.of(args[1]), String.join("\n", lines) + "\n");
        lines.forEach(line -> System.out.println(
                line.substring(0, line.lastIndexOf(' ')) + ": " + line.split(";").length + " points"));
    }

    private void requireWay(List<Position> way) {
        for (int i = 1; i < way.size(); i++) {
            if (!reaches(way.get(i - 1), way.get(i))) {
                throw new IllegalStateException("No way from " + way.get(i - 1) + " to " + way.get(i));
            }
        }
    }

    /** The blocks nearest to the wall come first, so a small crowd does not stand at the far end. */
    private String points(Area area, Position from, Position wall) {
        final List<Position> corners = new ArrayList<>();
        for (int x = area.minX(); x < area.maxX(); x += BLOCK) {
            for (int y = area.minY(); y < area.maxY(); y += BLOCK) {
                corners.add(at(x, y, area.z()));
            }
        }
        corners.sort(Comparator.comparingDouble(corner -> Math.hypot(corner.x() - wall.x(), corner.y() - wall.y())));
        final List<Position> points = new ArrayList<>();
        for (Position corner : corners) {
            for (int x = corner.x(); x < Math.min(corner.x() + BLOCK, area.maxX()); x += area.step()) {
                for (int y = corner.y(); y < Math.min(corner.y() + BLOCK, area.maxY()); y += area.step()) {
                    final Position point = at(x, y, geo.height(x, y, area.z()));
                    if (Math.abs(point.z() - area.z()) <= area.slope()
                            && geo.standable(x, y, point.z())
                            && reaches(from, point)) {
                        points.add(point);
                    }
                }
            }
        }
        return points.stream().map(SiegePlacesGenerator::text).collect(Collectors.joining(";"));
    }

    private static String text(List<Integer> doors) {
        return doors.stream().map(String::valueOf).collect(Collectors.joining(";"));
    }

    private static String text(Position point) {
        return point.x() + "," + point.y() + "," + point.z();
    }

    private boolean reaches(Position from, Position to) {
        return search.findPath(from.x(), from.y(), from.z(), to.x(), to.y(), to.z())
                .complete();
    }

    private static Position at(int x, int y, int z) {
        return Position.builder().x(x).y(y).z(z).build();
    }

    /** @param way from the camp to the front, in pieces a path search can span */
    @Builder
    private record Castle(
            String name,
            Area inside,
            Position entrance,
            Area camp,
            Area front,
            List<Position> way,
            Area beforeGate,
            List<Integer> outerGate,
            List<Integer> gates) {}

    /** @param slope how far the ground may lie from {@code z}, up or down */
    private record Area(int minX, int minY, int maxX, int maxY, int z, int slope, int step) {}
}
