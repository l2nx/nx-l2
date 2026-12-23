/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.seed.place;

import app.l2nx.engine.geo.GeoEngine;
import app.l2nx.engine.geo.Obstacles;
import app.l2nx.engine.geo.classic.ClassicGeoEngine;
import app.l2nx.engine.geo.classic.ClassicGeoSettings;
import app.l2nx.engine.geo.classic.geodata.Geodata;
import app.l2nx.load.bot.model.Position;
import java.awt.Polygon;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * Makes {@link HuntingPlaces#RESOURCE} from the spawn territories of a datapack and the geodata; run it by the Gradle task
 * {@code huntingPlaces}. Tests only check what it made: the repository has no geodata.
 */
final class HuntingPlacesGenerator {
    /** A character sees up to two regions of 2,048 units away. */
    static final int GAP = 4_100;

    static final int MIN_WALKS = 4;

    private static final int DIRECTIONS = 12;
    private static final int[] DISTANCES = {200, 350, 500};

    /** Not the open world, or a place of its own rules. */
    private static final Set<String> SKIPPED =
            Set.of("Catacombs", "Castles", "Others", "Hellbound", "Kamael", "Gracia");

    private static final Obstacles NO_DOORS = new Obstacles() {
        @Override
        public boolean blockSight(int x, int y, int z, int targetX, int targetY, int targetZ, int instanceId) {
            return false;
        }

        @Override
        public boolean blockMovement(int x, int y, int z, int targetX, int targetY, int targetZ, int instanceId) {
            return false;
        }
    };

    private final GeoEngine geo;

    private HuntingPlacesGenerator(GeoEngine geo) {
        this.geo = geo;
    }

    /** @param args the data directory of the datapack, the geodata directory, the file to write */
    public static void main(String[] args) throws Exception {
        final Path data = Path.of(args[0]);
        // The defaults of GeoEngine.ini; only straight walks are asked for, so the path search never runs.
        final ClassicGeoSettings settings = ClassicGeoSettings.builder()
                .pathfinding(true)
                .pathBufferSizes(List.of(100, 128, 192, 256, 320, 384, 500))
                .lowWeight(0.5f)
                .mediumWeight(2)
                .highWeight(3)
                .diagonalWeight(0.707f)
                .advancedDiagonalStrategy(true)
                .maxPostfilterPasses(3)
                .build();
        final GeoEngine geo = new ClassicGeoEngine(Geodata.load(Path.of(args[1])), NO_DOORS, settings);
        final List<HuntingPlace> places = new HuntingPlacesGenerator(geo).places(data);
        Files.writeString(
                Path.of(args[2]),
                places.stream().map(HuntingPlacesGenerator::line).collect(Collectors.joining("\n", "", "\n")));
        System.out.println(places.size() + " hunting places written to " + args[2]);
    }

    private List<HuntingPlace> places(Path data) throws Exception {
        final List<HuntingPlace> candidates = new ArrayList<>();
        final Set<String> monsters = monsters(data.resolve("stats/npcs"));
        for (Path file : xmlFiles(data.resolve("spawns"))) {
            if (SKIPPED.contains(
                    data.resolve("spawns").relativize(file).getName(0).toString())) {
                continue;
            }
            for (Element spawn : elements(parse(file).getDocumentElement(), "spawn")) {
                final HuntingPlace place = place(spawn, monsters);
                if (place != null) {
                    candidates.add(place);
                }
            }
        }
        // Shuffled, or the places would cluster in the first files.
        Collections.shuffle(candidates, new Random(42));
        final List<HuntingPlace> places = new ArrayList<>();
        for (HuntingPlace candidate : candidates) {
            if (places.stream().allMatch(place -> distance(place.center(), candidate.center()) >= GAP)) {
                places.add(candidate);
            }
        }
        return places;
    }

    /** @return {@code null} when the middle of the territory is no place for a character */
    private HuntingPlace place(Element spawn, Set<String> monsters) {
        final List<Element> territories = elements(spawn, "territory");
        final boolean hunted =
                elements(spawn, "npc").stream().anyMatch(npc -> monsters.contains(npc.getAttribute("id")));
        if (territories.size() != 1 || !hunted) {
            return null;
        }
        final Element territory = territories.getFirst();
        final int minZ = Integer.parseInt(territory.getAttribute("minZ"));
        final int maxZ = Integer.parseInt(territory.getAttribute("maxZ"));
        final Polygon area = new Polygon();
        for (Element node : elements(territory, "node")) {
            area.addPoint(Integer.parseInt(node.getAttribute("x")), Integer.parseInt(node.getAttribute("y")));
        }
        if (area.npoints < 3) {
            return null;
        }
        int x = 0;
        int y = 0;
        for (int i = 0; i < area.npoints; i++) {
            x += area.xpoints[i];
            y += area.ypoints[i];
        }
        x /= area.npoints;
        y /= area.npoints;
        final int z = geo.height(x, y, (minZ + maxZ) / 2);
        if (!area.contains(x, y) || !geo.covers(x, y) || z < minZ || z > maxZ || !geo.standable(x, y, z)) {
            return null;
        }
        final Position center = Position.builder().x(x).y(y).z(z).build();
        final List<Position> walks = walks(center);
        return walks.size() < MIN_WALKS ? null : new HuntingPlace(center, walks);
    }

    private List<Position> walks(Position from) {
        final List<Position> walks = new ArrayList<>();
        for (int i = 0; i < DIRECTIONS; i++) {
            final double angle = 2 * Math.PI * i / DIRECTIONS;
            final int distance = DISTANCES[i % DISTANCES.length];
            final int x = from.x() + (int) Math.round(distance * Math.cos(angle));
            final int y = from.y() + (int) Math.round(distance * Math.sin(angle));
            if (!geo.covers(x, y)) {
                continue;
            }
            final int z = geo.height(x, y, from.z());
            if (geo.standable(x, y, z)
                    && geo.canMove(from.x(), from.y(), from.z(), x, y, z, 0)
                    && geo.canMove(x, y, z, from.x(), from.y(), from.z(), 0)) {
                walks.add(Position.builder().x(x).y(y).z(z).build());
            }
        }
        return walks;
    }

    private static Set<String> monsters(Path npcs) throws Exception {
        final Set<String> monsters = new HashSet<>();
        for (Path file : xmlFiles(npcs)) {
            for (Element npc : elements(parse(file).getDocumentElement(), "npc")) {
                if (npc.getAttribute("type").equals("Monster")) {
                    monsters.add(npc.getAttribute("id"));
                }
            }
        }
        return monsters;
    }

    private static List<Path> xmlFiles(Path directory) throws IOException {
        try (Stream<Path> files = Files.walk(directory)) {
            // Sorted: the order of a file system would change the places from machine to machine.
            return files.filter(file -> file.toString().endsWith(".xml"))
                    .sorted()
                    .toList();
        }
    }

    private static Document parse(Path file) throws Exception {
        return DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file.toFile());
    }

    private static List<Element> elements(Element parent, String name) {
        final NodeList found = parent.getElementsByTagName(name);
        final List<Element> elements = new ArrayList<>();
        for (int i = 0; i < found.getLength(); i++) {
            elements.add((Element) found.item(i));
        }
        return elements;
    }

    private static double distance(Position from, Position to) {
        return Math.hypot(to.x() - from.x(), to.y() - from.y());
    }

    private static String line(HuntingPlace place) {
        return Stream.concat(Stream.of(place.center()), place.walks().stream())
                .map(point -> point.x() + "," + point.y() + "," + point.z())
                .collect(Collectors.joining(";"));
    }
}
