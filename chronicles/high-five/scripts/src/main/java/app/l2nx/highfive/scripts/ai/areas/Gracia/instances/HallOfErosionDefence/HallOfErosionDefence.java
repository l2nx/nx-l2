/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.scripts.ai.areas.Gracia.instances.HallOfErosionDefence;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.QuestGuard;
import app.l2nx.highfive.gracia.GraciaSettings;
import app.l2nx.highfive.gracia.SeedOfInfinity;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.EntryOutcome;
import app.l2nx.highfive.reflection.EntryRule;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.scripts.ai.areas.Gracia.instances.Marches;
import app.l2nx.highfive.scripts.ai.areas.Gracia.instances.TumorHalls;
import app.l2nx.highfive.scripts.quests.Q00697_DefendTheHallOfErosion.Q00697_DefendTheHallOfErosion;
import app.l2nx.highfive.scripts.quests.seeddefence.SeedDefenceCourse;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.spawn.Spawns;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.ArrayUtils;

/**
 * A command channel defends the Hall of Erosion for twenty minutes: the tumors that live again and again send the undead around them to the
 * Seeds of Life, and the first dead seed loses the run.
 */
@RequiredArgsConstructor
public final class HallOfErosionDefence implements Script {
    private static final int TEMPLATE_ID = 120;
    private static final Location ENTRANCE = new Location(-179659, 211061, -12784);

    private static final int MOUTH_OF_EKIMUS = 32537;
    private static final int SEED_OF_LIFE = 32541;
    private static final int RAVENOUS_SOUL_DEVOURER = 25636;
    private static final int WARD = 18668;
    private static final int COFFIN = 18711;
    private static final int COFFIN_OF_A_TUMOR = 18709;
    private static final int[] UNDEAD = {22516, 22520, 22522, 22524, 22526, 22532};

    private static final int DEFEND = 1;
    private static final int COFFINS_OF_A_TUMOR = 4;
    private static final int KILLS_UNTIL_THE_DEVOURER = 4;
    private static final int DESTROYED_FOR_A_WAY = 1;
    private static final int ROOM_OF_A_TUMOR = 1000;
    /** In {@code Routes.xml}, with the number of the seed in the instance template, from 1. */
    private static final String ROUTE_TO_SEED = "hall_of_erosion_defence_";

    private static final Duration LENGTH_OF_A_RUN = Duration.ofMinutes(20);
    private static final Duration UNTIL_COFFINS_GROW = Duration.ofSeconds(1);
    private static final Duration UNTIL_A_TUMOR_REVIVES = Duration.ofMinutes(3);
    private static final Duration LONGER_FOR_A_COFFIN = Duration.ofSeconds(5);
    private static final Duration STEP_OF_THE_MARCHES = Duration.ofSeconds(1);
    private static final Duration TIME_TO_LEAVE = Duration.ofMinutes(5);
    private static final String HALL = NpcStringId.HALL_OF_EROSION.getText();
    private static final String SIDE = NpcStringId.DEFEND.getText();

    private final Reflections reflections;
    private final TumorHalls halls;
    private final Quests quests;
    private final SeedOfInfinity seedOfInfinity;
    private final Spawns spawns;
    private final Speech speech;
    private final NpcAi ai;

    private static final class Run {
        /** Handles of those that were there from the beginning, which come back to life. */
        private final IntOpenHashSet undead = new IntOpenHashSet();

        private final Marches marches = new Marches();
        private TimerScope timers;
        private int tumorsKilled;
        private Duration untilATumorRevives = UNTIL_A_TUMOR_REVIVES;
        private boolean over;
    }

    @Override
    public void register(ScriptRegistration on) {
        final ReflectionScope<Run> runs = reflections.of(TEMPLATE_ID, Run.class, Run::new);
        on.npc(MOUTH_OF_EKIMUS).talk(talk -> enter(talk.player(), runs));
        runs.npc(on, WARD).aggroRange(approach -> springTheWard(approach.npc()));
        runs.npc(on, COFFIN).kill(kill -> delayTheTumors(runs.of(kill.npc())));
        runs.npc(on, TumorHalls.TUMOR).kill(kill -> tumorFell(kill, runs));
        runs.npc(on, TumorHalls.DESTROYED_TUMOR)
                .link("warp", click -> halls.lead(click.player(), runs, DESTROYED_FOR_A_WAY));
        runs.npc(on, SEED_OF_LIFE).kill(kill -> lose(kill.npc(), runs));
    }

    private void enter(Player player, ReflectionScope<Run> runs) {
        final GraciaSettings.ErosionDefence settings = GameSettings.GRACIA.get().erosionDefence();
        final EntryOutcome outcome = halls.enter(
                player,
                runs,
                ENTRANCE,
                settings.minPlayers(),
                settings.maxPlayers(),
                EntryRule.meeting(
                        member -> progressOf(member).isAtStep(DEFEND),
                        MessageKey.C1_S_QUEST_REQUIREMENT_IS_NOT_SUFFICIENT_AND_CANNOT_BE_ENTERED));
        if (outcome == EntryOutcome.NEW) {
            begin(player, runs);
        }
    }

    private QuestProgress progressOf(Player player) {
        return quests.of(player, Q00697_DefendTheHallOfErosion.class);
    }

    private void begin(Player leader, ReflectionScope<Run> runs) {
        final List<Npc> hall = runs.spawnGroup(leader, "hall");
        final Npc seed = runs.find(leader, SEED_OF_LIFE);
        // From the beginning: who leaves before the end has had their run too.
        Reentries.lockRunOf(seed);
        hall.stream()
                .filter(QuestGuard.class::isInstance)
                .map(QuestGuard.class::cast)
                .forEach(ai::standStill);

        final Run run = runs.of(leader);
        hall.stream()
                .filter(npc -> ArrayUtils.contains(UNDEAD, npc.getId()))
                .forEach(npc -> run.undead.add(npc.getObjectId()));
        run.timers = runs.timers(leader);
        run.timers.after(UNTIL_COFFINS_GROW, () -> growCoffins(seed, runs));
        run.timers.every(STEP_OF_THE_MARCHES, run.marches::goOn);
        run.timers.after(UNTIL_A_TUMOR_REVIVES, () -> reviveAll(seed, runs));
        run.timers.after(LENGTH_OF_A_RUN, () -> win(seed, runs));
        halls.showToMembers(
                leader,
                runs,
                NpcStringId.YOU_CAN_HEAR_THE_UNDEAD_OF_EKIMUS_RUSHING_TOWARD_YOU_S1_S2_IT_HAS_NOW_BEGUN,
                HALL,
                SIDE);
    }

    private void growCoffins(Npc seed, ReflectionScope<Run> runs) {
        for (Npc destroyed : runs.findAll(seed, TumorHalls.DESTROYED_TUMOR)) {
            for (int coffin = 0; coffin < COFFINS_OF_A_TUMOR; coffin++) {
                spawns.spawn(COFFIN_OF_A_TUMOR, destroyed.getLocation(), destroyed.getInstanceId());
            }
        }
    }

    private void reviveAll(Npc seed, ReflectionScope<Run> runs) {
        runs.findAll(seed, TumorHalls.DESTROYED_TUMOR, COFFIN_OF_A_TUMOR).forEach(spawns::despawn);
        runs.spawnGroup(seed.getInstanceId(), "tumors").forEach(tumor -> callUndead(tumor, runs));
        showTheRevival(seed, runs);
    }

    private void showTheRevival(Npc inside, ReflectionScope<Run> runs) {
        halls.show(
                inside,
                runs,
                NpcStringId
                        .THE_TUMOR_INSIDE_S1_HAS_COMPLETELY_REVIVED_NRECOVERED_NEARBY_UNDEAD_ARE_SWARMING_TOWARD_SEED_OF_LIFE,
                HALL);
    }

    /** While the tumor lives it calls again and again. */
    private void callUndead(Npc tumor, ReflectionScope<Run> runs) {
        if (tumor.isDead()) {
            return;
        }

        final Run run = runs.of(tumor);
        final List<Npc> seeds = runs.findAll(tumor, SEED_OF_LIFE);
        final Npc nearest = seeds.stream()
                .min(Comparator.comparingDouble(tumor::calculateDistance2D))
                .orElseThrow();
        final String route = ROUTE_TO_SEED + (seeds.indexOf(nearest) + 1);
        final GraciaSettings.ErosionDefence settings = GameSettings.GRACIA.get().erosionDefence();
        runs.findAll(tumor, UNDEAD).stream()
                .filter(npc -> run.undead.contains(npc.getObjectId()) && !npc.isDead())
                .filter(npc -> npc.isInsideRadius2D(tumor, ROOM_OF_A_TUMOR))
                .filter(Attackable.class::isInstance)
                .map(Attackable.class::cast)
                .filter(npc -> !run.marches.includes(npc))
                .sorted(Comparator.comparingDouble(tumor::calculateDistance2D))
                .limit(settings.undead())
                .forEach(npc -> run.marches.send(npc, nearest, tumor, route));
        run.timers.after(settings.undeadInterval(), () -> callUndead(tumor, runs));
    }

    private void springTheWard(Npc ward) {
        halls.spring(ward, UNDEAD);
        spawns.despawn(ward);
    }

    private static void delayTheTumors(Run run) {
        run.untilATumorRevives = run.untilATumorRevives.plus(LONGER_FOR_A_COFFIN);
    }

    private void tumorFell(Kill kill, ReflectionScope<Run> runs) {
        final Npc destroyed = halls.destroy(kill);
        final Run run = runs.of(destroyed);
        if (run.over) {
            return;
        }

        run.marches.callBack(kill.npc());
        run.tumorsKilled++;
        if (run.tumorsKilled == KILLS_UNTIL_THE_DEVOURER) {
            speech.sayInShoutChat(
                    spawns.spawn(RAVENOUS_SOUL_DEVOURER, destroyed.getLocation(), destroyed.getInstanceId()),
                    NpcStringId.HA_HA_HA);
        }
        halls.show(
                destroyed,
                runs,
                NpcStringId
                        .THE_TUMOR_INSIDE_S1_HAS_BEEN_DESTROYED_NTHE_NEARBY_UNDEAD_THAT_WERE_ATTACKING_SEED_OF_LIFE_START_LOSING_THEIR_ENERGY_AND_RUN_AWAY,
                HALL);
        run.timers.after(run.untilATumorRevives, () -> revive(destroyed, runs));
    }

    private void revive(Npc destroyed, ReflectionScope<Run> runs) {
        final Npc tumor = halls.revive(destroyed);
        callUndead(tumor, runs);
        showTheRevival(tumor, runs);
    }

    private void lose(Npc seed, ReflectionScope<Run> runs) {
        if (!runs.of(seed).over) {
            end(seed, runs, NpcStringId.YOU_HAVE_FAILED_AT_S1_S2_THE_INSTANCE_WILL_SHORTLY_EXPIRE);
        }
    }

    private void win(Npc seed, ReflectionScope<Run> runs) {
        final List<Player> inside = runs.playersInside(seed);
        // One that everybody has left was not defended.
        if (!inside.isEmpty()) {
            seedOfInfinity.countDefenceOfErosion();
        }
        runs.members(seed).stream()
                .filter(inside::contains)
                .map(this::progressOf)
                .filter(progress -> progress.isAtStep(DEFEND))
                .forEach(progress -> progress.set(SeedDefenceCourse.DEFENCE_DONE, 1));
        end(seed, runs, NpcStringId.CONGRATULATIONS_YOU_HAVE_SUCCEEDED_AT_S1_S2_THE_INSTANCE_WILL_SHORTLY_EXPIRE);
    }

    private void end(Npc seed, ReflectionScope<Run> runs, NpcStringId line) {
        halls.show(seed, runs, line, HALL, SIDE);
        final Run run = runs.of(seed);
        run.over = true;
        run.timers.cancelAll();
        run.marches.clear();
        runs.endIn(seed, TIME_TO_LEAVE);
        runs.clear(seed.getInstanceId());
    }
}
