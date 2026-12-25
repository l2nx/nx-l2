/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import app.l2nx.highfive.boot.integration.recording.RecordedFight.Characters;
import app.l2nx.highfive.data.SpawnTable;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.hellbound.Hellbound;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.context.ApplicationContext;

/** How long a pass takes while the level of the island changes before a crowd. World loop only. Never committed. */
public final class IslandCrowd {
    private static final int IN_VIEW = 2_000;
    private static final Duration STEP = Duration.ofMillis(50);

    private record Place(int id, int x, int y, int z, int from, int to) {
        boolean livesAt(int level) {
            return level >= from && level <= to;
        }

        boolean isNear(Place other) {
            return Math.hypot(x - other.x, y - other.y) < IN_VIEW && Math.abs(z - other.z) < 500;
        }
    }

    private IslandCrowd() {}

    public static List<String> measure(ApplicationContext context, Characters characters, int before, int after, int players) throws IOException {
        final List<Place> places = read();
        final List<String> out = new ArrayList<>();
        RecordedFight.stageForMeasuring(context, characters, 1, fight -> play(fight, places, before, after, players, out));
        return out;
    }

    private static void play(RecordedFight fight, List<Place> places, int before, int after, int players, List<String> out) {
        final Hellbound hellbound = new Hellbound();
        final List<Place> coming =
                places.stream().filter(place -> place.livesAt(after) && !place.livesAt(before)).toList();
        final Place middle = coming.stream()
                .max(java.util.Comparator.comparingLong(place -> coming.stream().filter(place::isNear).count()))
                .orElseThrow();
        final long near = coming.stream().filter(middle::isNear).count();
        fight.act(() -> {
            for (int i = 0; i < players; i++) {
                final Player player = fight.player("p" + i, PlayerClass.DREADNOUGHT, 85, 0);
                player.setInvul(true);
                player.teleToLocation(
                        new Location(middle.x + (i % 20 - 10) * 30, middle.y + (i / 20 - 5) * 30, middle.z), 0, 0);
                player.onTeleported();
            }
        });
        // The first rounds warm up.
        for (int round = 1; round <= 3; round++) {
            fight.act(() -> hellbound.setLevel(before));
            for (int i = 0; i < 150; i++) {
                fight.play(STEP);
            }
            long idle = 0;
            for (int i = 0; i < 40; i++) {
                idle = Math.max(idle, pass(fight));
            }
            final long began = System.nanoTime();
            fight.act(() -> hellbound.setLevel(after));
            final long change = System.nanoTime() - began;
            final int[] stood = {standing(fight, places)};
            long longest = 0;
            long whole = change;
            long all = change;
            int lastToCome = 0;
            for (int i = 1; i <= 600; i++) {
                final long one = pass(fight);
                longest = Math.max(longest, one);
                all += one;
                final int now = standing(fight, places);
                if (now != stood[0]) {
                    stood[0] = now;
                    lastToCome = i;
                    whole = all;
                }
            }
            System.out.println("CROWD %dto%d players %d round %d: %d stand, %d of the new ones in view; idle pass up to %d us; the change %d us; the last comes in pass %d, %d us of work until then; the longest of 600 passes %d us"
                    .formatted(before, after, players, round, stood[0], near, idle / 1_000, change / 1_000, lastToCome, whole / 1_000, longest / 1_000));
        }
    }

    private static long pass(RecordedFight fight) {
        final long began = System.nanoTime();
        fight.play(STEP);
        return System.nanoTime() - began;
    }

    private static int standing(RecordedFight fight, List<Place> places) {
        final int[] there = new int[1];
        fight.act(() -> there[0] = count(places));
        return there[0];
    }

    private static int count(List<Place> places) {
        int there = 0;
        for (int id : places.stream().mapToInt(Place::id).distinct().toArray()) {
            for (Spawn spawn : SpawnTable.getInstance().getSpawns(id)) {
                final Npc npc = spawn.getLastSpawn();
                if (npc != null && npc.isSpawned()) {
                    there++;
                }
            }
        }
        return there;
    }

    private static List<Place> read() throws IOException {
        final Path old = Path.of("data/scripts/ai/areas/Hellbound/hellboundSpawns.xml");
        final String xml = Files.readString(Files.exists(old) ? old : Path.of("data/HellboundSpawns.xml"));
        final List<Place> places = new ArrayList<>();
        final Matcher npc = Pattern.compile("<npc id=\"(\\d+)\">(.*?)</npc>", Pattern.DOTALL).matcher(xml);
        while (npc.find()) {
            places.add(new Place(
                    Integer.parseInt(npc.group(1)),
                    number(npc.group(2), " x", 0),
                    number(npc.group(2), " y", 0),
                    number(npc.group(2), " z", 0),
                    number(npc.group(2), " min", 1),
                    number(npc.group(2), " max", 100)));
        }
        return places;
    }

    private static int number(String of, String name, int otherwise) {
        final Matcher found = Pattern.compile(name + "=\"(-?\\d+)\"").matcher(of);
        return found.find() ? Integer.parseInt(found.group(1)) : otherwise;
    }
}
