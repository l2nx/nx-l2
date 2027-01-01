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
package app.l2nx.highfive.scripts.ai.areas.Gracia.instances.HeartInfinityAttack;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.Parting;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.stat.StatChanges;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.gracia.GraciaSettings;
import app.l2nx.highfive.gracia.SeedOfInfinity;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.stats.Modifier;
import app.l2nx.highfive.mechanics.stats.Modifier.Op;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.Movie;
import app.l2nx.highfive.reflection.EntryOutcome;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.scripts.ai.areas.Gracia.instances.TumorHalls;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;

/**
 * A command channel challenges Ekimus in the Heart of Infinity: six tumors give him his strength and come back to life, and without them his
 * hounds stand helpless. He has to fall before the time is over, and may not be left alone for three minutes.
 */
@RequiredArgsConstructor
public final class HeartInfinityAttack implements Script {
    private static final int TEMPLATE_ID = 121;
    private static final Location ENTRANCE = new Location(-179284, 205990, -15520);
    private static final int ROOM_OF_EKIMUS = 200033;
    private static final Location IN_THE_ROOM = new Location(-179548, 209584, -15504);
    private static final Location BEFORE_THE_ROOM = new Location(-179537, 211233, -15472);

    private static final int ABYSS_GAZE = 32539;
    private static final int PASSAGE = 32536;
    private static final int EKIMUS = 29150;
    private static final int HOUND = 29151;
    private static final int WARD = 18668;
    private static final int SOUL_COFFIN = 18711;
    private static final int COFFIN_OF_A_TUMOR = 18710;
    private static final int[] MONSTERS_OF_A_WARD = {22516, 22520, 22522, 22524};

    /** What the living tumors make of Ekimus; the place in the list is their number. L2-scripts and L2Jts, retail publishes none. */
    private static final List<Strength> STRENGTHS = List.of(
            new Strength(0.06, 0.12, 0.25),
            new Strength(0.15, 0.3, 1.0),
            new Strength(0.3, 0.7, 2.0),
            new Strength(0.4, 1.0, 2.5),
            new Strength(0.6, 1.5, 3.0),
            new Strength(0.9, 1.9, 3.5),
            new Strength(1, 2, 4));

    private static final int TUMORS = 6;
    private static final int COFFINS_OF_A_TUMOR = 4;
    private static final int DESTROYED_FOR_A_WAY = 1;
    private static final int TEARS_TO_EKIMUS = 3;
    private static final int COMES_TO_THE_CHALLENGE = 800;
    private static final int COMES_THROUGH_A_TUMOR = 400;
    private static final int HATE_OF_A_HOUND = 500;
    private static final double LIFE_OF_A_TUMOR = 0.5;
    private static final double LIFE_OF_A_REVIVED_TUMOR = 0.25;

    private static final Duration UNTIL_THE_FILM = Duration.ofSeconds(20);
    private static final Duration UNTIL_THE_FIGHT = UNTIL_THE_FILM.plusMillis(62_500);
    private static final Duration LENGTH_OF_THE_FIGHT = Duration.ofMinutes(24).plusSeconds(58);
    private static final Duration FIRST_BOSSES = Duration.ofMinutes(4).plusSeconds(58);
    private static final Duration BETWEEN_BOSSES = Duration.ofMinutes(5);
    /** So that its line does not take the one of the beginning from the screen. */
    private static final Duration UNTIL_THE_IDLE_LIMIT = Duration.ofSeconds(8);

    /** Of the L2-scripts emulator line. */
    private static final Duration IDLE_LIMIT = Duration.ofSeconds(180);

    private static final Duration UNTIL_COFFINS_GROW = Duration.ofSeconds(20);
    private static final Duration UNTIL_A_TUMOR_REVIVES = Duration.ofMinutes(3);
    private static final Duration LONGER_FOR_A_COFFIN = Duration.ofSeconds(8);
    private static final Duration UNTIL_EKIMUS_SPEAKS_OF_THE_EXPELLED = Duration.ofSeconds(10);
    private static final Duration TIME_TO_LEAVE = Duration.ofMinutes(5);
    private static final String HALL = NpcStringId.HEART_OF_IMMORTALITY.getText();
    private static final String SIDE = NpcStringId.ATTACK.getText();

    private final Reflections reflections;
    private final TumorHalls halls;
    private final SeedOfInfinity seedOfInfinity;
    private final Spawns spawns;
    private final Speech speech;
    private final Scenes scenes;
    private final Movements movements;
    private final NpcAi ai;
    private final Death death;

    private record Strength(double pDef, double mDef, double regeneration) {}

    private static final class Run {
        /** Of the way to the fight, and then of the fight. */
        private TimerScope timers;

        private TimerScope idleLimit;
        private boolean challenged;
        private boolean ekimusWasStruck;
        private Duration untilATumorRevives = UNTIL_A_TUMOR_REVIVES;
        private boolean over;
    }

    @Override
    public void register(ScriptRegistration on) {
        final ReflectionScope<Run> runs = reflections.of(TEMPLATE_ID, Run.class, Run::new);
        on.npc(ABYSS_GAZE).talk(talk -> enter(talk.player(), runs));
        runs.npc(on, PASSAGE).link("warpechmus", click -> challenge(click, runs));
        runs.npc(on, WARD).aggroRange(approach -> springTheWard(approach.npc()));
        runs.npc(on, SOUL_COFFIN).kill(kill -> delayTheTumors(runs.of(kill.npc())));
        runs.npc(on, TumorHalls.TUMOR).kill(kill -> tumorFell(kill, runs));
        runs.npc(on, TumorHalls.DESTROYED_TUMOR)
                .link("warp", click -> halls.lead(click.player(), runs, DESTROYED_FOR_A_WAY))
                .link("reenterechmus", click -> comeToEkimus(click, runs));
        runs.npc(on, EKIMUS).attack(blow -> strikeEkimus(blow, runs)).kill(kill -> win(kill.npc(), runs));
    }

    private void enter(Player player, ReflectionScope<Run> runs) {
        final GraciaSettings.HeartAttack settings = GameSettings.GRACIA.get().heartAttack();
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

        runs.of(player).timers = runs.timers(player);
        runs.spawnGroup(player, "passage");
        halls.showToMembers(
                player, runs, NpcStringId.YOU_WILL_PARTICIPATE_IN_S1_S2_SHORTLY_BE_PREPARED_FOR_ANYTHING, HALL, SIDE);
    }

    /** Until the fight begins other parties may follow the first one. */
    private void challenge(Click click, ReflectionScope<Run> runs) {
        final Player leader = click.player();
        if (!halls.leadsAParty(leader)) {
            return;
        }

        halls.show(
                leader,
                runs,
                NpcStringId.S1_S_PARTY_HAS_MOVED_TO_A_DIFFERENT_LOCATION_THROUGH_THE_CRACK_IN_THE_TUMOR,
                leader.getName());
        halls.bring(leader, IN_THE_ROOM, COMES_TO_THE_CHALLENGE);

        final Run run = runs.of(leader);
        if (run.challenged) {
            return;
        }
        run.challenged = true;
        final Npc passage = click.npc();
        final String challenger = leader.getName();
        run.timers.after(UNTIL_THE_FILM, () -> show(Movie.SC_ECHMUS_OPENING, passage, runs));
        run.timers.after(UNTIL_THE_FIGHT, () -> beginTheFight(passage, challenger, runs));
    }

    private void show(Movie film, Npc inside, ReflectionScope<Run> runs) {
        scenes.forPlayers(runs.playersInside(inside)).movie(film);
    }

    private void beginTheFight(Npc passage, String challenger, ReflectionScope<Run> runs) {
        spawns.despawn(passage);
        runs.spawnGroup(passage, "tumors").forEach(tumor -> wound(tumor, LIFE_OF_A_TUMOR));
        runs.spawnGroup(passage, "hall");
        runs.spawnGroup(passage, "ekimus");
        final Npc ekimus = runs.find(passage, EKIMUS);
        strengthen(ekimus, runs);
        halls.show(
                ekimus,
                runs,
                NpcStringId.YOU_CAN_HEAR_THE_UNDEAD_OF_EKIMUS_RUSHING_TOWARD_YOU_S1_S2_IT_HAS_NOW_BEGUN,
                HALL,
                SIDE);
        speech.sayInShoutChat(
                ekimus,
                NpcStringId.I_SHALL_ACCEPT_YOUR_CHALLENGE_S1_COME_AND_DIE_IN_THE_ARMS_OF_IMMORTALITY,
                challenger);

        final Run run = runs.of(ekimus);
        Stream.iterate(FIRST_BOSSES, time -> time.compareTo(LENGTH_OF_THE_FIGHT) < 0, time -> time.plus(BETWEEN_BOSSES))
                .forEach(time -> run.timers.after(time, () -> runs.spawnGroup(ekimus, "bosses")));
        run.timers.after(LENGTH_OF_THE_FIGHT, () -> lose(ekimus, runs));
        run.idleLimit = runs.timers(ekimus);
        run.idleLimit.after(UNTIL_THE_IDLE_LIMIT, () -> announceTheIdleLimit(ekimus, runs));
    }

    private static void wound(Npc tumor, double leaves) {
        Health.setHp(tumor, tumor.getMaxHp() * leaves);
    }

    /** By the number of tumors that live now. */
    private void strengthen(Npc ekimus, ReflectionScope<Run> runs) {
        final Strength strength = STRENGTHS.get(TUMORS - destroyedTumors(ekimus, runs));
        StatChanges.put(
                ekimus,
                this,
                List.of(
                        Modifier.always(Stat.POWER_DEFENCE, Op.MUL, strength.pDef()),
                        Modifier.always(Stat.MAGIC_DEFENCE, Op.MUL, strength.mDef()),
                        Modifier.always(Stat.REGENERATE_HP_RATE, Op.MUL, strength.regeneration())));
    }

    private static int destroyedTumors(Npc inside, ReflectionScope<Run> runs) {
        return runs.findAll(inside, TumorHalls.DESTROYED_TUMOR).size();
    }

    private void announceTheIdleLimit(Npc ekimus, ReflectionScope<Run> runs) {
        restartTheIdleLimit(ekimus, runs);
        halls.show(
                ekimus,
                runs,
                NpcStringId
                        .THERE_IS_NO_PARTY_CURRENTLY_CHALLENGING_EKIMUS_N_IF_NO_PARTY_ENTERS_WITHIN_S1_SECONDS_THE_ATTACK_ON_THE_HEART_OF_IMMORTALITY_WILL_FAIL,
                Long.toString(IDLE_LIMIT.toSeconds()));
    }

    private void restartTheIdleLimit(Npc ekimus, ReflectionScope<Run> runs) {
        final TimerScope idleLimit = runs.of(ekimus).idleLimit;
        idleLimit.cancelAll();
        idleLimit.after(IDLE_LIMIT, () -> lose(ekimus, runs));
    }

    private void strikeEkimus(Attack blow, ReflectionScope<Run> runs) {
        final Npc ekimus = blow.npc();
        final Run run = runs.of(ekimus);
        if (!run.ekimusWasStruck) {
            run.ekimusWasStruck = true;
            Reentries.lockRunOf(ekimus);
        }
        if (run.over) {
            return;
        }

        restartTheIdleLimit(ekimus, runs);
        livingHounds(ekimus, runs).forEach(hound -> ai.attack(hound, blow.player(), HATE_OF_A_HOUND));
    }

    private static List<Npc> livingHounds(Npc inside, ReflectionScope<Run> runs) {
        return runs.findAll(inside, HOUND).stream()
                .filter(hound -> !hound.isDead())
                .toList();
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
        final Run run = runs.of(destroyed);
        if (!run.over) {
            run.timers.after(UNTIL_COFFINS_GROW, () -> growCoffins(destroyed));
            run.timers.after(run.untilATumorRevives, () -> revive(destroyed, runs));
            strengthen(runs.find(destroyed, EKIMUS), runs);
        }

        if (destroyedTumors(destroyed, runs) < TUMORS) {
            halls.show(
                    destroyed,
                    runs,
                    NpcStringId.THE_TUMOR_INSIDE_S1_THAT_HAS_PROVIDED_ENERGY_N_TO_EKIMUS_IS_DESTROYED,
                    HALL);
            return;
        }
        livingHounds(destroyed, runs).forEach(this::makeHelpless);
        halls.show(
                destroyed,
                runs,
                NpcStringId
                        .WITH_ALL_CONNECTIONS_TO_THE_TUMOR_SEVERED_EKIMUS_HAS_LOST_ITS_POWER_TO_CONTROL_THE_FERAL_HOUND);
    }

    private void growCoffins(Npc destroyed) {
        for (int coffin = 0; coffin < COFFINS_OF_A_TUMOR; coffin++) {
            spawns.spawn(COFFIN_OF_A_TUMOR, destroyed.getLocation(), destroyed.getInstanceId());
        }
    }

    /** It can be hurt, and remembers whom it hates. */
    private void makeHelpless(Npc hound) {
        ai.breakOff(hound);
        movements.halt(hound);
        ai.pause(hound);
        movements.immobilize(hound);
    }

    private void setFree(Npc hound) {
        ai.resume(hound);
        movements.letGo(hound);
    }

    private void revive(Npc destroyed, ReflectionScope<Run> runs) {
        final boolean allWereDestroyed = destroyedTumors(destroyed, runs) == TUMORS;
        final Npc tumor = halls.revive(destroyed);
        wound(tumor, LIFE_OF_A_REVIVED_TUMOR);
        strengthen(runs.find(tumor, EKIMUS), runs);
        if (!allWereDestroyed) {
            halls.show(
                    tumor,
                    runs,
                    NpcStringId
                            .THE_TUMOR_INSIDE_S1_HAS_BEEN_COMPLETELY_RESURRECTED_N_AND_STARTED_TO_ENERGIZE_EKIMUS_AGAIN,
                    HALL);
            return;
        }
        livingHounds(tumor, runs).forEach(this::setFree);
        halls.show(
                tumor,
                runs,
                NpcStringId.WITH_THE_CONNECTION_TO_THE_TUMOR_RESTORED_EKIMUS_HAS_REGAINED_CONTROL_OVER_THE_FERAL_HOUND);
    }

    /** Whoever is with Ekimus is put out, and the party of the leader comes in their place. */
    private void comeToEkimus(Click click, ReflectionScope<Run> runs) {
        final Player leader = click.player();
        if (!halls.leadsAParty(leader)
                || !Items.charge(
                        ItemProcessType.FEE, leader, TumorHalls.TEAR_OF_A_FREED_SOUL, TEARS_TO_EKIMUS, leader)) {
            return;
        }

        final Npc tumor = click.npc();
        final int reflection = tumor.getInstanceId();
        final Location outside =
                new Location(BEFORE_THE_ROOM.getX(), BEFORE_THE_ROOM.getY(), BEFORE_THE_ROOM.getZ(), 0, reflection);
        // Settled now: whoever comes with the leader is not among them.
        final List<Player> expelled = ZoneManager.getInstance().getZoneById(ROOM_OF_EKIMUS).getPlayersInside().stream()
                .filter(player -> player.getInstanceId() == reflection)
                .toList();
        Parting.sendAway(expelled, runs::isInside, player -> movements.teleportNear(player, outside));
        halls.bring(leader, IN_THE_ROOM, COMES_THROUGH_A_TUMOR);
        // Not one of the run, which may be over by then.
        runs.timers(tumor)
                .after(
                        UNTIL_EKIMUS_SPEAKS_OF_THE_EXPELLED,
                        () -> halls.show(
                                tumor,
                                runs,
                                NpcStringId
                                        .EKIMUS_HAS_SENSED_ABNORMAL_ACTIVITY_NTHE_ADVANCING_PARTY_IS_FORCEFULLY_EXPELLED));
    }

    private void lose(Npc ekimus, ReflectionScope<Run> runs) {
        end(ekimus, runs, NpcStringId.YOU_HAVE_FAILED_AT_S1_S2_THE_INSTANCE_WILL_SHORTLY_EXPIRE);
    }

    /** Also when the time has run out before the news of his death. */
    private void win(Npc ekimus, ReflectionScope<Run> runs) {
        end(ekimus, runs, NpcStringId.CONGRATULATIONS_YOU_HAVE_SUCCEEDED_AT_S1_S2_THE_INSTANCE_WILL_SHORTLY_EXPIRE);
        seedOfInfinity.countEkimus();
        show(Movie.SC_ECHMUS_SUCCESS, ekimus, runs);
    }

    private void end(Npc ekimus, ReflectionScope<Run> runs, NpcStringId line) {
        halls.show(ekimus, runs, line, HALL, SIDE);
        final Run run = runs.of(ekimus);
        run.over = true;
        run.timers.cancelAll();
        run.idleLimit.cancelAll();
        runs.endIn(ekimus, TIME_TO_LEAVE);
        runs.clear(ekimus.getInstanceId());
    }
}
