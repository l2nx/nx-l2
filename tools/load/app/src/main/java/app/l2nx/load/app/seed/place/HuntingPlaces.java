/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.seed.place;

import app.l2nx.load.bot.model.Position;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;

/**
 * Where the load bots of the fields hunt: alone, in pairs and in parties, each group at a place of its own out of sight of
 * the others. The shares are assumed, not measured (spec 009 §5.3). With more groups than places the later ones share.
 */
public final class HuntingPlaces {
    /** Made by the Gradle task {@code huntingPlaces}: a line per place, its points divided by {@code ;}, the centre first. */
    public static final String RESOURCE = "/hunting-places.txt";

    private static final long SEED = 42;

    /** Shares of the groups that give 40% of the load bots alone, 24% in pairs and 36% in parties of 7 on average. */
    private static final double ALONE = 0.70;

    private static final double PAIR = 0.21;
    private static final int PARTY_MIN = 5;
    private static final int PARTY_MAX = 9;

    private static final List<HuntingPlace> PLACES = read();

    private HuntingPlaces() {}

    public static HuntingPlace of(int index) {
        return member(index).place();
    }

    /**
     * The first of a group stands in the centre, the others at the points around it. With more groups than places, above about 1,100 load
     * bots, a later group begins further along the points, so that no two first ones stand on each other.
     */
    public static Position position(int index) {
        final Member member = member(index);
        final HuntingPlace place = member.place();
        final int point = member.number() + member.round();
        return point == 0
                ? place.center()
                : place.walks().get((point - 1) % place.walks().size());
    }

    static List<HuntingPlace> all() {
        return PLACES;
    }

    static int groupSize(int index) {
        return member(index).groupSize();
    }

    private static Member member(int index) {
        final SplittableRandom sizes = new SplittableRandom(SEED);
        int first = 0;
        for (int group = 0; ; group++) {
            final int size = nextSize(sizes);
            if (index < first + size) {
                return new Member(PLACES.get(group % PLACES.size()), group / PLACES.size(), index - first, size);
            }
            first += size;
        }
    }

    private static int nextSize(SplittableRandom random) {
        final double share = random.nextDouble();
        if (share < ALONE) {
            return 1;
        }
        return share < ALONE + PAIR ? 2 : random.nextInt(PARTY_MIN, PARTY_MAX + 1);
    }

    private static List<HuntingPlace> read() {
        try (BufferedReader lines = new BufferedReader(
                new InputStreamReader(HuntingPlaces.class.getResourceAsStream(RESOURCE), StandardCharsets.UTF_8))) {
            return lines.lines().map(HuntingPlaces::parse).toList();
        } catch (IOException e) {
            throw new UncheckedIOException("Unable to read " + RESOURCE, e);
        }
    }

    private static HuntingPlace parse(String line) {
        final List<Position> points = Arrays.stream(line.split(";"))
                .map(point -> {
                    final String[] xyz = point.split(",");
                    return Position.builder()
                            .x(Integer.parseInt(xyz[0]))
                            .y(Integer.parseInt(xyz[1]))
                            .z(Integer.parseInt(xyz[2]))
                            .build();
                })
                .toList();
        return new HuntingPlace(points.getFirst(), points.subList(1, points.size()));
    }

    /** @param round how many groups the place had before */
    private record Member(HuntingPlace place, int round, int number, int groupSize) {}
}
