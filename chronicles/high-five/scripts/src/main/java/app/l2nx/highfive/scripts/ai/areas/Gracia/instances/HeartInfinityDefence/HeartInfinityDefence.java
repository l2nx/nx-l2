/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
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
package app.l2nx.highfive.scripts.ai.areas.Gracia.instances.HeartInfinityDefence;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.gracia.GraciaSettings;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.EntryOutcome;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.scripts.ai.areas.Gracia.instances.Marches;
import app.l2nx.highfive.scripts.ai.areas.Gracia.instances.TumorHalls;
import app.l2nx.highfive.scripts.quests.Q00698_BlockTheLordsEscape.Q00698_BlockTheLordsEscape;
import app.l2nx.highfive.scripts.quests.seeddefence.SeedDefenceCourse;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * A command channel defends the Heart of Infinity for twenty-five minutes: Soul Devourers walk to Ekimus, one after the other and more slowly
 * for each tumor that is destroyed, and when enough of them have reached him the run is lost.
 */
@RequiredArgsConstructor
public final class HeartInfinityDefence implements Script {
    private static final int TEMPLATE_ID = 122;
    private static final Location ENTRANCE = new Location(-179284, 205990, -15520);

    private static final int ABYSS_GAZE = 32539;
    private static final int PRE_AWAKENED_EKIMUS = 29161;
    private static final int SOUL_DEVOURER = 22523;
    private static final int WARD = 18668;
    private static final int SOUL_COFFIN = 18711;
    private static final int COFFIN_OF_A_TUMOR = 18709;
    private static final int[] MONSTERS_OF_A_WARD = {22516, 22520, 22522, 22524};

    /** In the room before the door of Ekimus. */
    private static final List<Location> PLACES_OF_A_DEVOURER = List.of(
            new Location(-180003, 206703, -15520),
            new Location(-180056, 206162, -15511),
            new Location(-179586, 205657, -15499),
            new Location(-179029, 205991, -15518),
            new Location(-178960, 206658, -15526),
            new Location(-179350, 206484, -15524),
            new Location(-179526, 206900, -15520),
            new Location(-179329, 205916, -15532));
    /** Behind the door the hall ends before his room: solid rock lies between them, nobody walks in. */
    private static final Location BEFORE_EKIMUS = new Location(-179553, 207400, -15496);

    private static final int ARRIVAL = 200032;

    private static final int DEFEND = 1;
    private static final double LIFE_OF_A_TUMOR = 0.5;
    private static final double LIFE_OF_A_REVIVED_TUMOR = 0.25;

    private static final Duration UNTIL_THE_DEFENCE = Duration.ofSeconds(20);
    private static final Duration UNTIL_A_DEVOURER = Duration.ofSeconds(1);
    private static final Duration UNTIL_COFFINS_GROW = Duration.ofMinutes(1);
    private static final Duration UNTIL_A_TUMOR_REVIVES = Duration.ofMinutes(3);
    private static final Duration LONGER_FOR_A_COFFIN = Duration.ofSeconds(5);
    private static final Duration STEP_OF_THE_MARCHES = Duration.ofSeconds(1);
    /** From the entry, as the end of the run. */
    private static final Duration UNTIL_THE_BOSSES = Duration.ofMinutes(9).plusSeconds(58);

    private static final Duration LENGTH_OF_A_RUN = Duration.ofMinutes(24).plusSeconds(58);
    private static final Duration TIME_TO_LEAVE = Duration.ofMinutes(5);
    private static final String HALL = NpcStringId.HEART_OF_IMMORTALITY.getText();
    private static final String SIDE = NpcStringId.DEFEND.getText();

    private final Reflections reflections;
    private final TumorHalls halls;
    private final Quests quests;
    private final Spawns spawns;
    private final Speech speech;
    private final Death death;

    private static final class Run {
        private final Marches marches = new Marches();
        private TimerScope timers;
        /** Without those that are destroyed from the beginning: for them the Devourers are not slower. */
        private int tumorsKilled;

        private int arrived;
        private Duration untilATumorRevives = UNTIL_A_TUMOR_REVIVES;
        private boolean over;
    }

    @Override
    public void register(ScriptRegistration on) {
        final ReflectionScope<Run> runs = reflections.of(TEMPLATE_ID, Run.class, Run::new);
        on.npc(ABYSS_GAZE).talk(talk -> enter(talk.player(), runs));
        runs.npc(on, WARD).aggroRange(approach -> springTheWard(approach.npc()));
        runs.npc(on, SOUL_COFFIN).kill(kill -> delayTheTumors(runs.of(kill.npc())));
        runs.npc(on, TumorHalls.TUMOR).kill(kill -> tumorFell(kill, runs));
        on.zone(ARRIVAL).enter(visit -> arrive(visit.creature(), runs));
    }

    private void enter(Player player, ReflectionScope<Run> runs) {
        final GraciaSettings.HeartDefence settings = GameSettings.GRACIA.get().heartDefence();
        final EntryOutcome outcome = halls.enter(
                player,
                runs,
                ENTRANCE,
                settings.minPlayers(),
                settings.maxPlayers(),
                MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);
        if (outcome != EntryOutcome.NEW) {
            return;
        }

        // From the beginning: who leaves before the end has had their run too.
        runs.lockAfter(player, Duration.ZERO);
        final Run run = runs.of(player);
        run.timers = runs.timers(player);
        // Whoever has entered may have left by then.
        final int reflection = player.getInstanceId();
        run.timers.after(UNTIL_THE_DEFENCE, () -> begin(reflection, runs));
    }

    private void begin(int reflection, ReflectionScope<Run> runs) {
        final Npc ekimus = runs.spawnGroup(reflection, "hall").stream()
                .filter(npc -> npc.getId() == PRE_AWAKENED_EKIMUS)
                .findFirst()
                .orElseThrow();
        halls.show(
                ekimus,
                runs,
                NpcStringId.YOU_CAN_HEAR_THE_UNDEAD_OF_EKIMUS_RUSHING_TOWARD_YOU_S1_S2_IT_HAS_NOW_BEGUN,
                HALL,
                SIDE);

        final Run run = runs.of(ekimus);
        final Duration age = runs.age(ekimus);
        run.timers.after(UNTIL_COFFINS_GROW, () -> growCoffins(ekimus, runs));
        run.timers.after(UNTIL_A_TUMOR_REVIVES, () -> reviveAll(ekimus, runs));
        run.timers.after(UNTIL_A_DEVOURER, () -> sendADevourer(ekimus, runs));
        run.timers.every(STEP_OF_THE_MARCHES, run.marches::goOn);
        run.timers.after(UNTIL_THE_BOSSES.minus(age), () -> runs.spawnGroup(ekimus, "bosses"));
        run.timers.after(LENGTH_OF_A_RUN.minus(age), () -> win(ekimus, runs));
    }

    private void growCoffins(Npc ekimus, ReflectionScope<Run> runs) {
        runs.findAll(ekimus, TumorHalls.DESTROYED_TUMOR)
                .forEach(destroyed ->
                        spawns.spawn(COFFIN_OF_A_TUMOR, destroyed.getLocation(), destroyed.getInstanceId()));
    }

    private void reviveAll(Npc ekimus, ReflectionScope<Run> runs) {
        runs.findAll(ekimus, TumorHalls.DESTROYED_TUMOR).forEach(spawns::despawn);
        runs.spawnGroup(ekimus, "tumors").forEach(tumor -> wound(tumor, LIFE_OF_A_TUMOR));
        showTheRevival(ekimus, runs);
    }

    private static void wound(Npc tumor, double leaves) {
        Health.setHp(tumor, tumor.getMaxHp() * leaves);
    }

    private void showTheRevival(Npc inside, ReflectionScope<Run> runs) {
        halls.show(
                inside,
                runs,
                NpcStringId
                        .THE_TUMOR_INSIDE_S1_HAS_COMPLETELY_REVIVED_NEKIMUS_STARTED_TO_REGAIN_HIS_ENERGY_AND_IS_DESPERATELY_LOOKING_FOR_HIS_PREY,
                HALL);
    }

    /** Each one plans the next by the tumors that are destroyed now. */
    private void sendADevourer(Npc ekimus, ReflectionScope<Run> runs) {
        final Location place = PLACES_OF_A_DEVOURER.get(ClockBridge.random().nextInt(PLACES_OF_A_DEVOURER.size()));
        final Run run = runs.of(ekimus);
        run.marches.send(spawns.spawn(SOUL_DEVOURER, place, ekimus.getInstanceId()), BEFORE_EKIMUS);
        final GraciaSettings.HeartDefence settings = GameSettings.GRACIA.get().heartDefence();
        run.timers.after(
                settings.devourerInterval().plus(settings.devourerDelay().multipliedBy(run.tumorsKilled)),
                () -> sendADevourer(ekimus, runs));
    }

    private void arrive(Creature creature, ReflectionScope<Run> runs) {
        if (!(creature instanceof Npc devourer)
                || (devourer.getId() != SOUL_DEVOURER)
                || !runs.isInside(devourer)
                || runs.of(devourer).over) {
            return;
        }

        spawns.despawn(devourer);
        final Run run = runs.of(devourer);
        run.arrived++;
        final Npc ekimus = runs.find(devourer, PRE_AWAKENED_EKIMUS);
        final int left = GameSettings.GRACIA.get().heartDefence().devourerLimit() - run.arrived;
        if (left == 0) {
            end(ekimus, runs, NpcStringId.YOU_HAVE_FAILED_AT_S1_S2_THE_INSTANCE_WILL_SHORTLY_EXPIRE);
            return;
        }
        speech.sayInShoutChat(ekimus, NpcStringId.BRING_MORE_MORE_SOULS);
        halls.show(
                ekimus,
                runs,
                NpcStringId
                        .THE_SOUL_COFFIN_HAS_AWAKENED_EKIMUS_IF_S1_MORE_SOUL_COFFIN_S_ARE_CREATED_THE_DEFENSE_OF_THE_HEART_OF_IMMORTALITY_WILL_FAIL,
                Integer.toString(left));
    }

    private void springTheWard(Npc ward) {
        halls.spring(ward, MONSTERS_OF_A_WARD);
        death.kill(ward, ward);
    }

    private static void delayTheTumors(Run run) {
        run.untilATumorRevives = run.untilATumorRevives.plus(LONGER_FOR_A_COFFIN);
    }

    private void tumorFell(Kill kill, ReflectionScope<Run> runs) {
        final Npc destroyed = halls.destroy(kill);
        halls.show(
                destroyed,
                runs,
                NpcStringId
                        .THE_TUMOR_INSIDE_S1_HAS_BEEN_DESTROYED_NTHE_SPEED_THAT_EKIMUS_CALLS_OUT_HIS_PREY_HAS_SLOWED_DOWN,
                HALL);
        final Run run = runs.of(destroyed);
        if (run.over) {
            return;
        }

        run.tumorsKilled++;
        run.timers.after(run.untilATumorRevives, () -> revive(destroyed, runs));
    }

    private void revive(Npc destroyed, ReflectionScope<Run> runs) {
        final Npc tumor = halls.revive(destroyed);
        wound(tumor, LIFE_OF_A_REVIVED_TUMOR);
        runs.of(tumor).tumorsKilled--;
        showTheRevival(tumor, runs);
    }

    private void win(Npc ekimus, ReflectionScope<Run> runs) {
        halls.membersInside(ekimus, runs).stream()
                .map(this::progressOf)
                .filter(progress -> progress.isAtStep(DEFEND))
                .forEach(progress -> progress.set(SeedDefenceCourse.DEFENCE_DONE, 1));
        end(ekimus, runs, NpcStringId.CONGRATULATIONS_YOU_HAVE_SUCCEEDED_AT_S1_S2_THE_INSTANCE_WILL_SHORTLY_EXPIRE);
    }

    private QuestProgress progressOf(Player player) {
        return quests.of(player, Q00698_BlockTheLordsEscape.class);
    }

    private void end(Npc ekimus, ReflectionScope<Run> runs, NpcStringId line) {
        halls.show(ekimus, runs, line, HALL, SIDE);
        final Run run = runs.of(ekimus);
        run.over = true;
        run.timers.cancelAll();
        run.marches.clear();
        runs.endIn(ekimus, TIME_TO_LEAVE);
        runs.clear(ekimus.getInstanceId());
    }
}
