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
package app.l2nx.highfive.scripts.ai.bosses.DrChaos;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.message.view.CameraMoved;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.message.view.MusicPlayed;
import app.l2nx.highfive.raidboss.BossStatus;
import app.l2nx.highfive.raidboss.GrandBosses;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Doctor Chaos stands in Pavel's Ruins and trusts nobody. Whoever stays near him or talks to him uses up his patience, and
 * he climbs into his golem. Left alone, or destroyed and rebuilt, the golem gives him back.
 *
 * @author BazookaRpm
 */
@RequiredArgsConstructor
public final class DrChaos implements Script {
    private static final int DOCTOR = 32033;
    /** The boss whose status is stored: alive while the doctor is himself, in fight from the moment he loses his patience. */
    private static final int GOLEM = 25512;

    private static final Location PLACE = new Location(96320, -110912, -3328, 8191);
    private static final Location AT_THE_CONTROLS = new Location(96323, -110914, -3328);
    private static final Location BEHIND_THE_GOLEM = new Location(95928, -110671, -3340);
    private static final Location GOLEM_PLACE = new Location(96080, -110822, -3343);

    private static final int PATIENCE = 30;
    private static final int WARNS_AT = 15;
    private static final int SUSPICIOUS_ABOVE = 20;
    private static final int THREATENS_ABOVE = 10;
    private static final int NEAR_HIM = 500;

    private static final Duration GOLEM_WAITS = Duration.ofMinutes(30);
    private static final Duration GOLEM_IS_LOOKED_AFTER = Duration.ofMinutes(1);
    private static final Duration LOOKS_WHERE_IT_IS = Duration.ofSeconds(10);
    private static final int GOLEM_LEASH = 10000;

    private static final int HOURS_AWAY = 36;
    private static final int HOURS_BY_CHANCE = 24;

    private static final List<NpcStringId> TAUNTS = List.of(
            NpcStringId.BWAH_HA_HA_YOUR_DOOM_IS_AT_HAND_BEHOLD_THE_ULTRA_SECRET_SUPER_WEAPON,
            NpcStringId.FOOLISH_INSIGNIFICANT_CREATURES_HOW_DARE_YOU_CHALLENGE_ME,
            NpcStringId.I_SEE_THAT_NONE_WILL_CHALLENGE_ME_NOW);
    private static final int BLOWS_FOR_THE_TAUNTS = 300;

    private final GrandBosses bosses;
    private final Timers timers;
    private final Spawns spawns;
    private final Movements movements;
    private final NpcAi ai;
    private final Speech speech;
    private final Neighbours neighbours;

    private final ScriptState<Mood> moods = ScriptState.of(Mood.class, Mood::new);
    private final ScriptState<Fight> fights = ScriptState.of(Fight.class, Fight::new);

    private static final class Mood {
        private int patience = PATIENCE;
        private TimerScope watch;
    }

    private static final class Fight {
        private long lastBlow = ClockBridge.gameMillis();
    }

    @Override
    public void register(ScriptRegistration on) {
        on.requirePage("32033.html");
        on.requirePage("32033-1.html");
        on.requirePage("32033-2.html");
        on.npc(DOCTOR).firstTalk(this::talkTo).spawn(this::beginToWatch);
        on.npc(GOLEM).attack(this::struck).died(this::died);
        on.whenLoaded(this::restore);
    }

    private void restore() {
        switch (bosses.status(GOLEM)) {
            case ALIVE -> spawns.spawn(DOCTOR, PLACE);
            case IN_FIGHT -> {
                final Npc golem = bosses.restore(GOLEM, bosses.storedPlace(GOLEM));
                movements.run(golem);
                lookAfter(golem);
            }
            case WAITING, DEAD -> bosses.returnAt(GOLEM, bosses.storedReturn(GOLEM), this::comeBack);
        }
    }

    private void comeBack() {
        bosses.setStatus(GOLEM, BossStatus.ALIVE);
        spawns.spawn(DOCTOR, PLACE);
    }

    private void beginToWatch(Npc doctor) {
        final TimerScope watch = timers.with(doctor);
        moods.of(doctor).watch = watch;
        watch.every(
                Duration.ofSeconds(1),
                () -> neighbours.forEach(doctor, NEAR_HIM, Player.class, player -> {
                    if (!player.isDead()) {
                        bear(doctor);
                    }
                }));
    }

    /** One more second of a guest. */
    private void bear(Npc doctor) {
        final Mood mood = moods.of(doctor);
        mood.patience--;
        if (mood.patience == WARNS_AT) {
            speech.say(doctor, NpcStringId.HOW_DARE_YOU_TRESPASS_INTO_MY_TERRITORY_HAVE_YOU_NO_FEAR);
        }
        if (mood.patience <= 0) {
            loseHisPatience(doctor);
        }
    }

    private void talkTo(Talk talk) {
        final Npc doctor = talk.npc();
        if (bosses.status(GOLEM) != BossStatus.ALIVE) {
            return;
        }
        final Mood mood = moods.of(doctor);
        mood.patience -= 1 + ClockBridge.random().nextInt(5);
        if (mood.patience > SUSPICIOUS_ABOVE) {
            talk.open("32033.html");
        } else if (mood.patience > THREATENS_ABOVE) {
            talk.open("32033-1.html");
        } else if (mood.patience > 0) {
            talk.open("32033-2.html");
        } else {
            loseHisPatience(doctor);
        }
    }

    private void loseHisPatience(Npc doctor) {
        if (bosses.status(GOLEM) != BossStatus.ALIVE) {
            return;
        }
        bosses.setStatus(GOLEM, BossStatus.IN_FIGHT);
        moods.of(doctor).watch.cancelAll();

        movements.moveTo(doctor, AT_THE_CONTROLS);
        speech.say(doctor, NpcStringId.FOOLS_WHY_HAVEN_T_YOU_FLED_YET_PREPARE_TO_LEARN_A_LESSON);
        final TimerScope film = timers.with(doctor);
        film.after(Duration.ofSeconds(2), () -> {
            Replication.emit(doctor, GestureShown.of(doctor, 2));
            Replication.emit(doctor, CameraMoved.of(doctor, 1, -200, 15, 5500, 13500));
        });
        film.after(Duration.ofSeconds(4), () -> Replication.emit(doctor, GestureShown.of(doctor, 3)));
        film.after(Duration.ofMillis(6_500), () -> Replication.emit(doctor, GestureShown.of(doctor, 1)));
        film.after(Duration.ofMillis(12_500), () -> {
            Replication.emit(doctor, CameraMoved.of(doctor, 1, -150, 10, 3500, 5000));
            movements.moveTo(doctor, BEHIND_THE_GOLEM);
        });
        film.after(Duration.ofSeconds(17), () -> climbIntoTheGolem(doctor));
    }

    private void climbIntoTheGolem(Npc doctor) {
        final Npc golem = bosses.spawn(GOLEM, GOLEM_PLACE);
        lookAfter(golem);
        Replication.emit(golem, CameraMoved.of(doctor, 30, 200, 20, 6000, 8000));
        Replication.emit(golem, GestureShown.of(doctor, 1));
        Replication.emit(golem, new MusicPlayed("Rm03_A"));
        spawns.despawn(doctor);
    }

    private void lookAfter(Npc golem) {
        fights.of(golem);
        final TimerScope care = timers.with(golem);
        care.every(GOLEM_IS_LOOKED_AFTER, () -> leaveWhenNobodyFights(golem));
        care.every(LOOKS_WHERE_IT_IS, () -> fetchWhenFarAway(golem));
    }

    private void leaveWhenNobodyFights(Npc golem) {
        if (!golem.isDead() && ((fights.of(golem).lastBlow + GOLEM_WAITS.toMillis()) < ClockBridge.gameMillis())) {
            spawns.despawn(golem);
            comeBack();
        }
    }

    private void fetchWhenFarAway(Npc golem) {
        final Spawn home = golem.getSpawn();
        if (!golem.isDead() && (golem.calculateDistance2D(home) > GOLEM_LEASH)) {
            ai.forgetHate(golem);
            movements.teleport(golem, new Location(home.getX(), home.getY(), home.getZ()));
        }
    }

    private void struck(Attack attack) {
        fights.of(attack.npc()).lastBlow = ClockBridge.gameMillis();
        final int taunt = ClockBridge.random().nextInt(BLOWS_FOR_THE_TAUNTS);
        if (taunt < TAUNTS.size()) {
            speech.say(attack.npc(), TAUNTS.get(taunt));
        }
    }

    /** Whoever killed it. */
    private void died(Npc golem) {
        speech.say(golem, NpcStringId.URGGH_YOU_WILL_PAY_DEARLY_FOR_THIS_INSULT);
        final int hours = HOURS_AWAY + ClockBridge.random().nextInt(-HOURS_BY_CHANCE, HOURS_BY_CHANCE + 1);
        bosses.died(
                GOLEM, Instant.ofEpochMilli(ClockBridge.wallMillis()).plus(Duration.ofHours(hours)), this::comeBack);
    }
}
