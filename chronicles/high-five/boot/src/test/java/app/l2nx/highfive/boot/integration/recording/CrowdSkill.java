/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.skill.Hits;
import app.l2nx.highfive.network.CrowdConnections;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/** What one skill of an epic at a whole crowd takes of the loop. */
public final class CrowdSkill {
    private CrowdSkill() {}

    public static void measure(
            RecordedFight fight,
            int crowd,
            List<Integer> skills,
            int eventLoops,
            java.util.function.Consumer<app.l2nx.engine.core.loop.Loop> crowdRules) {
        fight.act(() -> crowdRules.accept(app.l2nx.highfive.partition.WorldPartition.loop()));
        final CrowdConnections connections = new CrowdConnections(fight.adapter(), 267, eventLoops);
        final List<Creature> players = new ArrayList<>();
        final long begin = System.nanoTime();
        for (int i = 0; i < crowd; i++) {
            final int n = i;
            fight.act(
                    () -> players.add(fight.player("p" + n, PlayerClass.WARRIOR, 40 + n % 50, connections.connect())));
            if (n % 50 == 0) {
                connections.drain();
            }
        }
        fight.act(() -> {
            final Monster epic = fight.monster("epic", 0);
            epic.disableCoreAI(true);
            players.forEach(player -> player.setMortal(false));
        });
        final int[] seenBy = new int[1];
        int seconds = 0;
        // Until then every showing builds the groups of its viewers anew.
        while (seenBy[0] < crowd - 1 && seconds < 900) {
            play(fight, connections, 5);
            seconds += 5;
            fight.act(() -> seenBy[0] = players.stream().mapToInt(Creature::viewerCount).min().orElseThrow());
        }
        System.out.printf("CROWD everybody is seen by at least %d after %d s of the game%n", seenBy[0], seconds);
        fight.act(() -> System.out.printf(
                "CROWD the first is seen by %d%n", players.getFirst().viewerCount()));
        System.out.printf("CROWD %d players stand after %d ms%n", crowd, (System.nanoTime() - begin) / 1_000_000);
        final MassWork workBefore = MassWork.swap(new MassWork(() -> read(System.nanoTime())));
        for (int number = 0; number < skills.size() * 8; number++) {
            final int round = number % 8;
            final int skillId = skills.get(number / 8);
            final Skill skill = SkillData.getInstance().getSkill(skillId, 1);
            // The dragon, and a player against players as in a siege.
            final boolean ofPlayer = skillId < 4_000;
            final List<WorldObject> targets = new ArrayList<>(ofPlayer ? players.subList(1, crowd) : players);
            fight.act(() -> players.forEach(player -> {
                if (player.isDead()) {
                    player.doRevive();
                }
                player.stopAllEffects();
                player.setCurrentHp(player.getMaxHp());
                player.setCurrentCp(player.getMaxCp());
            }));
            play(fight, connections, 5);
            long idle = 0;
            for (int i = 0; i < 50; i++) {
                connections.drain();
                final long pass = System.nanoTime();
                fight.skipShort(Duration.ofMillis(10));
                idle += System.nanoTime() - pass;
            }
            idle /= 50;
            spent = 0;
            pieces = 0;
            final long[] beforeTheHit = counters();
            final long start = System.nanoTime();
            fight.act(() -> {
                final Creature caster = ofPlayer ? players.getFirst() : fight.creature("epic");
                Hits.hit(caster, skill, new ArrayList<>(targets));
            });
            final long first = System.nanoTime() - start;
            tell(first, beforeTheHit);
            long longest = 0;
            long whole = first;
            int passes = 0;
            final long[] hit = new long[1];
            while (hit[0] < targets.size() && passes < 1_000) {
                connections.drain();
                final long[] before = counters();
                final long pass = System.nanoTime();
                fight.skipShort(Duration.ofMillis(10));
                final long took = System.nanoTime() - pass;
                tell(took, before);
                longest = Math.max(longest, took);
                whole += took;
                passes++;
                hit[0] = pieces - 1;
            }
            System.out.printf(
                    "CROWD skill " + skillId + ", %d loops round %d: hit %d of %d, first pass %.1f ms, longest after it %.1f ms, all hit after %d ms of the game, " + "dead "
                            + players.stream().filter(Creature::isDead).count() + ", " + pieces + " pieces, "
                            + (pieces == 0 ? 0 : spent / pieces / 100 / 10.0) + " us each, with the showing "
                            + (pieces == 0 ? 0 : (whole - (passes + 1) * idle) / pieces / 100 / 10.0) + " us, a pass without it "
                            + idle / 100_000 / 10.0 + " ms%n",
                    eventLoops, round, hit[0], crowd, first / 1e6, longest / 1e6, passes * 10);
        }
        MassWork.swap(workBefore);
    }

    /** CPU of the thread, its wait for a core, collections, voluntary switches, major faults, steal of the machine. */
    private static long[] counters() {
        final long cpu = java.lang.management.ManagementFactory.getThreadMXBean().getCurrentThreadCpuTime();
        final long gc = java.lang.management.ManagementFactory.getGarbageCollectorMXBeans().stream()
                .mapToLong(java.lang.management.GarbageCollectorMXBean::getCollectionTime)
                .sum();
        final java.nio.file.Path link = java.nio.file.Path.of("/proc/thread-self");
        if (!java.nio.file.Files.exists(link)) {
            return new long[] {cpu, 0, gc, 0, 0, 0};
        }
        try {
            final java.nio.file.Path self = java.nio.file.Path.of("/proc").resolve(java.nio.file.Files.readSymbolicLink(link));
            final long slept = java.nio.file.Files.readAllLines(self.resolve("status")).stream()
                    .filter(line -> line.startsWith("voluntary_ctxt_switches"))
                    .mapToLong(line -> Long.parseLong(line.split(":")[1].trim()))
                    .findFirst()
                    .orElseThrow();
            final String stat = java.nio.file.Files.readString(self.resolve("stat"));
            final long faults = Long.parseLong(stat.substring(stat.lastIndexOf(')') + 2).split(" ")[9]);
            final long steal = Long.parseLong(java.nio.file.Files.readAllLines(java.nio.file.Path.of("/proc/stat")).getFirst().trim().split("\\s+")[8]);
            final long waited = Long.parseLong(java.nio.file.Files.readString(self.resolve("schedstat")).trim().split(" ")[1]);
            return new long[] {cpu, waited, gc, slept, faults, steal};
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private static void tell(long took, long[] before) {
        if (took < 25_000_000) {
            return;
        }
        final long[] after = counters();
        System.out.printf(
                "CROWD SLOW %.1f ms: cpu %.1f, waited for a core %.1f, gc %d ms, slept %d times, major faults %d, steal %d; ended %s%n",
                took / 1e6, (after[0] - before[0]) / 1e6, (after[1] - before[1]) / 1e6, after[2] - before[2],
                after[3] - before[3], after[4] - before[4], after[5] - before[5], java.time.Instant.now());
    }

    private static long spent;
    private static int pieces;
    private static long began;
    private static boolean inside;

    // It is asked at the begin and at the end of each piece, and nowhere else.
    private static long read(long now) {
        if (inside) {
            spent += now - began;
            pieces++;
        } else {
            began = now;
        }
        inside = !inside;
        return now;
    }

    private static void play(RecordedFight fight, CrowdConnections connections, int seconds) {
        for (int i = 0; i < seconds * 20; i++) {
            fight.play(Duration.ofMillis(50));
            connections.drain();
        }
    }
}
