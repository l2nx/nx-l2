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
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.Builder;

/**
 * Where the sides of a siege stand. Points that follow each other in a list lie together, so a clan does too.
 *
 * @param inside between the walls
 * @param camp outside the ground of the siege: an attacker who enters the game on it is sent to a town
 * @param front before the wall, reached from the camp
 * @param entrance behind the outer gate, reached from the front; every place inside is reached from it
 * @param gates the doors on the way from the front to the inside, by their ids
 */
@Builder
public record SiegePlaces(
        String castle,
        List<Position> inside,
        List<Position> camp,
        List<Position> front,
        Position entrance,
        List<Position> beforeGate,
        List<Integer> outerGate,
        List<Integer> gates) {
    /** Made by the Gradle task {@code siegePlaces}: a line per list, the castle and the name of the list first. */
    public static final String RESOURCE = "/siege-places.txt";

    private static final Map<String, SiegePlaces> CASTLES = read();

    /** @param castle as the server's admin commands name it */
    public static SiegePlaces of(String castle) {
        final SiegePlaces places = CASTLES.get(castle);
        if (places == null) {
            throw new IllegalArgumentException("No places for the siege of " + castle + ", known: " + CASTLES.keySet());
        }
        return places;
    }

    private static Map<String, SiegePlaces> read() {
        try (BufferedReader lines = new BufferedReader(
                new InputStreamReader(SiegePlaces.class.getResourceAsStream(RESOURCE), StandardCharsets.UTF_8))) {
            return lines
                    .lines()
                    .map(line -> line.split(" "))
                    .collect(Collectors.groupingBy(line -> line[0], Collectors.toMap(line -> line[1], line -> line[2])))
                    .entrySet()
                    .stream()
                    .map(castle -> SiegePlaces.builder()
                            .castle(castle.getKey())
                            .inside(Points.parse(castle.getValue().get("inside")))
                            .camp(Points.parse(castle.getValue().get("camp")))
                            .front(Points.parse(castle.getValue().get("front")))
                            .entrance(Points.parse(castle.getValue().get("entrance"))
                                    .getFirst())
                            .beforeGate(Points.parse(castle.getValue().get("before-gate")))
                            .outerGate(doors(castle.getValue().get("outer-gate")))
                            .gates(doors(castle.getValue().get("gates")))
                            .build())
                    .collect(Collectors.toUnmodifiableMap(SiegePlaces::castle, Function.identity()));
        } catch (IOException e) {
            throw new UncheckedIOException("Unable to read " + RESOURCE, e);
        }
    }

    private static List<Integer> doors(String ids) {
        return Arrays.stream(ids.split(";")).map(Integer::valueOf).toList();
    }
}
