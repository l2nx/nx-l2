/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.data.SpawnTable;
import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.hellbound.Hellbound;
import app.l2nx.highfive.partition.WorldPartition;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Who lives on Hellbound and which of its doors are open, whoever sees to it. Never committed. */
public final class IslandRecorder {
    private static final int[] DOORS = {19_250_001, 19_250_002, 20_250_001, 20_250_002};

    private final Runnable start;
    private final TreeSet<Integer> ids = new TreeSet<>();
    private final TreeSet<String> places = new TreeSet<>();
    private final List<String> out = new ArrayList<>();
    private final Hellbound hellbound = new Hellbound();

    /** @param start what the server does with the island once everything is loaded */
    public IslandRecorder(Runnable start) throws IOException {
        this.start = start;
        final Path old = Path.of("data/scripts/ai/areas/Hellbound/hellboundSpawns.xml");
        final String xml = Files.readString(Files.exists(old) ? old : Path.of("data/HellboundSpawns.xml"));
        Pattern.compile("<npc id=\"(\\d+)\">\\s*<location x=\"(-?\\d+)\" y=\"(-?\\d+)\"")
                .matcher(xml)
                .results()
                .forEach(found -> {
                    ids.add(Integer.parseInt(found.group(1)));
                    places.add(found.group(1) + " " + found.group(2) + "," + found.group(3));
                });
    }

    public List<String> record() {
        for (int level = 0; level <= Hellbound.HIGHEST_LEVEL; level++) {
            final int now = level;
            fresh(now);
            write("fresh" + level, true);
        }
        for (int[] steps : new int[][] {{0, 1}, {1, 2}, {3, 4}, {4, 5}, {5, 4}, {5, 6}, {8, 9}, {9, 10}, {10, 11}, {11, 0}}) {
            fresh(steps[0]);
            change(steps[0] + "to" + steps[1], steps[1]);
        }
        fresh(4);
        change("4to5to4", 5, 4);
        fresh(5);
        change("5to4to5", 4, 5);
        restartHalfway();
        theDead();
        fresh(Hellbound.HIGHEST_LEVEL);
        return out;
    }

    /** As after a start at this level. */
    private void fresh(int level) {
        onLoop(() -> {
            hellbound.setLevel(level);
            return null;
        });
        settle();
        onLoop(() -> {
            for (Spawn spawn : spawns()) {
                spawn.stopRespawn();
                if (spawn.getLastSpawn() != null && spawn.getLastSpawn().isSpawned()) {
                    spawn.getLastSpawn().deleteMe();
                }
            }
            start.run();
            return null;
        });
        settle();
    }

    private void change(String what, int... levels) {
        final long asked = onLoop(() -> {
            // Who stays is wounded, to see whether the change heals it.
            island().forEach(npc -> Health.setHp(npc, npc.getMaxHp() / 2.0));
            final long began = System.nanoTime();
            for (int level : levels) {
                hellbound.setLevel(level);
            }
            return System.nanoTime() - began;
        });
        write(what + "AtOnce", false);
        final long longest = settle();
        write(what, true);
        System.out.println("ISLAND " + what + ": the change itself " + asked / 1_000 + " us, the longest pass after it " + longest / 1_000 + " us");
    }

    private void restartHalfway() {
        fresh(4);
        final int came = onLoop(() -> {
            hellbound.setLevel(5);
            return island().size();
        });
        out.add("halfway: level " + onLoop(hellbound::level) + (came < 340 ? " not all are there" : ""));
        onLoop(() -> {
            for (Spawn spawn : spawns()) {
                spawn.stopRespawn();
                if (spawn.getLastSpawn() != null && spawn.getLastSpawn().isSpawned()) {
                    spawn.getLastSpawn().deleteMe();
                }
            }
            start.run();
            return null;
        });
        settle();
        write("restartHalfway", true);
    }

    /** One that lives at both levels, one that only lives at the old one, one that waits for its return. */
    private void theDead() {
        fresh(4);
        onLoop(() -> {
            island().stream().filter(npc -> npc.isMonster()).sorted(java.util.Comparator.comparing(IslandRecorder::nameOf)).limit(40).forEach(npc -> npc.doDie(null));
            hellbound.setLevel(5);
            return null;
        });
        settle();
        write("bodies", true);
    }

    private List<Spawn> spawns() {
        return ids.stream()
                .flatMap(id -> SpawnTable.getInstance().getSpawns(id).stream())
                .filter(spawn -> places.contains(spawn.getId() + " " + spawn.getX() + "," + spawn.getY()))
                .toList();
    }

    private List<Npc> island() {
        return spawns().stream()
                .map(Spawn::getLastSpawn)
                .filter(npc -> (npc != null) && npc.isSpawned())
                .toList();
    }

    private static String nameOf(Npc npc) {
        return npc.getId() + " " + npc.getSpawn().getX() + "," + npc.getSpawn().getY();
    }

    private void write(String what, boolean each) {
        out.addAll(onLoop(() -> {
            final List<String> lines = new ArrayList<>();
            final List<Npc> all = island();
            final StringBuilder doors = new StringBuilder();
            for (int door : DOORS) {
                doors.append(DoorData.getInstance().getDoor(door).isOpen() ? " open" : " shut");
            }
            lines.add(what + ": " + all.size() + " there, "
                    + all.stream().filter(Npc::isDead).count() + " dead, "
                    + spawns().stream().filter(Spawn::isRespawnEnabled).count() + " come back,"
                    + " wounded " + all.stream().filter(npc -> !npc.isDead() && npc.getCurrentHp() < npc.getMaxHp() * 0.9).count()
                    + ", doors" + doors + ", in the world "
                    + World.getVisibleObjects().stream()
                            .filter(object -> object instanceof Npc npc && ids.contains(npc.getId()))
                            .count());
            if (each) {
                lines.addAll(all.stream()
                        .collect(Collectors.groupingBy(Npc::getId, TreeMap::new, Collectors.toList()))
                        .entrySet()
                        .stream()
                        .map(kind -> what + "/" + kind.getKey() + " "
                                + kind.getValue().stream()
                                        .map(npc -> npc.getSpawn().getX() + "," + npc.getSpawn().getY() + (npc.isDead() ? " dead" : ""))
                                        .sorted()
                                        .toList())
                        .toList());
            }
            return lines;
        }));
    }

    /** Until nobody comes or goes for a second. @return the longest time between two looks of the loop, nanoseconds */
    private long settle() {
        long longest = 0;
        int before = -1;
        int still = 0;
        while (still < 20) {
            final long asked = System.nanoTime();
            final int now = onLoop(() -> island().size());
            longest = Math.max(longest, System.nanoTime() - asked);
            still = now == before ? still + 1 : 0;
            before = now;
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
        }
        return longest;
    }

    private static <T> T onLoop(Supplier<T> work) {
        final CompletableFuture<T> done = new CompletableFuture<>();
        WorldPartition.offer(() -> {
            try {
                done.complete(work.get());
            } catch (RuntimeException | Error e) {
                done.completeExceptionally(e);
            }
        });
        return done.orTimeout(1, TimeUnit.MINUTES).join();
    }
}
