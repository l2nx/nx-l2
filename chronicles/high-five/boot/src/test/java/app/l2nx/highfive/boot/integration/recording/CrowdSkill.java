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
            int skillId,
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
        final Skill skill = SkillData.getInstance().getSkill(skillId, 1);
        for (int round = 0; round < 8; round++) {
            final long[] at = new long[4];
            final int[] targets = new int[1];
            fight.act(() -> {
                players.forEach(player -> {
                    if (player.isDead()) {
                        player.doRevive();
                    }
                    player.stopAllEffects();
                    player.setCurrentHp(player.getMaxHp());
                });
            });
            play(fight, connections, 5);
            final long start = System.nanoTime();
            fight.act(() -> {
                final Monster epic = fight.creature("epic");
                epic.setHeading(0);
                epic.setTarget(players.getFirst());
                final long t0 = System.nanoTime();
                final List<WorldObject> found = new ArrayList<>(skill.getTargetList(epic));
                at[0] = System.nanoTime() - t0;
                targets[0] = found.size();
                final long t1 = System.nanoTime();
                epic.callSkill(skill, found);
                at[1] = System.nanoTime() - t1;
                at[2] = System.nanoTime();
            });
            final long end = System.nanoTime();
            final int reached = connections.drain();
            final int[] groups = new int[1];
            fight.act(() -> players.getFirst().forEachViewerPort(_ -> groups[0]++));
            System.out.printf(
                    "CROWD %d event loops: %d groups see the first, %d connections were written to%n",
                    eventLoops, groups[0], reached);
            System.out.printf(
                    "CROWD skill %d at %d of %d, dead "
                            + players.stream().filter(p -> p.isDead()).count()
                            + ": targets %.1f ms, hit %.1f ms, rest of the pass %.1f ms%n",
                    skillId,
                    targets[0],
                    crowd,
                    at[0] / 1e6,
                    at[1] / 1e6,
                    (end - at[2]) / 1e6);
        }
    }

    private static void play(RecordedFight fight, CrowdConnections connections, int seconds) {
        for (int i = 0; i < seconds * 20; i++) {
            fight.play(Duration.ofMillis(50));
            connections.drain();
        }
    }
}
