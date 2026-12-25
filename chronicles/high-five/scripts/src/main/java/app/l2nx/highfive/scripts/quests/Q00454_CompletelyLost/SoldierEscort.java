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
package app.l2nx.highfive.scripts.quests.Q00454_CompletelyLost;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Sight;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The way of an injured soldier to the camp, with those who have agreed to take him there. */
@Component
@RequiredArgsConstructor
public class SoldierEscort {
    static final int INJURED_SOLDIER = 32738;
    static final int ERMIAN = 32736;

    static final int GUARD_THE_SURVIVOR = 1;

    static final int FAILED = 1;
    static final int SAVED = 2;

    /** 0 until the escort is over for the player. */
    static final QuestCounter OUTCOME = QuestCounter.named("outcome");

    /**
     * The handle of the soldier the player has agreed with, so that no other one saves or fails them. After a restart it means nothing,
     * and no soldier knows the player either.
     */
    static final QuestCounter THEIR_SOLDIER = QuestCounter.named("soldier");

    private static final Location INTO_THE_CAMP = new Location(-180219, 186341, -10600);
    private static final int AT_ERMIAN = 300;
    private static final int FAR = 1_000;
    private static final Duration FIRST_LOOK = Duration.ofSeconds(1);
    private static final Duration NEXT_LOOK = Duration.ofSeconds(2);
    private static final Duration LONGEST_ESCORT = Duration.ofSeconds(660);
    private static final Duration A_MOMENT = Duration.ofSeconds(2);
    private static final int HATE_OF_THE_DELIRIOUS = 10;

    private final ScriptState<Escort> states = ScriptState.of(Escort.class, Escort::new);

    /** Who goes with a soldier, and how far they are. */
    private static final class Escort {
        private final Set<Integer> companions = new LinkedHashSet<>();
        /** Whom he follows, or is to follow; 0 for nobody. */
        private int leaderId;
        /** He attacks nobody he sees any more. */
        private boolean isCalm;

        private boolean hasDeparted;
        /** A blow on the way: he does not go on. */
        private boolean isStopped;

        private boolean hasArrived;
        private int warnings;
        private TimerScope timersOfTheWay;
        private TimerScope limits;
        private TimerScope gasp;
    }

    private final Quests quests;
    private final Spawns spawns;
    private final Movements movements;
    private final Speech speech;
    private final NpcAi ai;
    private final Timers timers;

    boolean hasDeparted(Npc soldier) {
        return states.of(soldier).hasDeparted;
    }

    /** @return whether the soldier counts the player in, also one who has given up the quest since */
    boolean knows(Npc soldier, Player player) {
        return states.of(soldier).companions.contains(player.getObjectId());
    }

    boolean isCompanion(Npc soldier, Player player) {
        final QuestProgress progress = quests.of(player, Q00454_CompletelyLost.class);
        return knows(soldier, player)
                && progress.isAtStep(GUARD_THE_SURVIVOR)
                && (progress.get(THEIR_SOLDIER) == soldier.getObjectId());
    }

    /** @return the leader, or another companion who is in the game; {@code null} when the soldier waits for nobody */
    Player leaderOf(Npc soldier) {
        final Escort escort = states.of(soldier);
        final Player leader = World.getPlayer(escort.leaderId);
        if ((leader != null) && isCompanion(soldier, leader)) {
            return leader;
        }
        return escort.companions.stream()
                .map(handle -> World.getPlayer(handle.intValue()))
                .filter(Objects::nonNull)
                .filter(companion -> isCompanion(soldier, companion))
                .findFirst()
                .orElse(null);
    }

    /** @return the leader the player joins; {@code null} when they are the first and lead */
    Player add(Npc soldier, Player player) {
        final Escort escort = states.of(soldier);
        final Player leader = leaderOf(soldier);
        if (leader == null) {
            escort.companions.clear();
            escort.leaderId = player.getObjectId();
        }
        escort.companions.add(player.getObjectId());
        return leader;
    }

    /** Takes all companions along; the clicker leads when the leader is not in the game. */
    void depart(Npc soldier) {
        final Escort escort = states.of(soldier);
        final Player leader = leaderOf(soldier);
        escort.hasDeparted = true;
        escort.isCalm = true;
        escort.isStopped = false;
        follow(soldier, escort, leader);

        escort.limits = timers.with(soldier);
        remind(soldier, escort, 60, NpcStringId.IS_IT_STILL_LONG_OFF);
        remind(
                soldier,
                escort,
                210,
                NpcStringId.IS_ERMIAN_WELL_EVEN_I_CAN_T_BELIEVE_THAT_I_SURVIVED_IN_A_PLACE_LIKE_THIS);
        remind(
                soldier,
                escort,
                360,
                NpcStringId
                        .I_DON_T_KNOW_HOW_LONG_IT_S_BEEN_SINCE_I_PARTED_COMPANY_WITH_YOU_TIME_DOESN_T_SEEM_TO_MOVE_IT_JUST_FEELS_TOO_LONG);
        remind(
                soldier,
                escort,
                510,
                NpcStringId.SORRY_TO_SAY_THIS_BUT_THE_PLACE_YOU_STRUCK_ME_BEFORE_NOW_HURTS_GREATLY);
        escort.limits.after(LONGEST_ESCORT, () -> {
            whisper(
                    soldier,
                    escort,
                    NpcStringId.UGH_I_M_SORRY_IT_LOOKS_LIKE_THIS_IS_IT_FOR_ME_I_WANTED_TO_LIVE_AND_SEE_MY_FAMILY);
            fail(soldier, escort);
        });
    }

    /** A soldier who has lost his leader on the way goes on with the companion who talks to him. */
    void goOnWith(Npc soldier, Player companion) {
        final Escort escort = states.of(soldier);
        if ((escort.leaderId == 0) && !escort.isStopped && !escort.hasArrived) {
            follow(soldier, escort, companion);
        }
    }

    void attackTheStranger(Sight sight) {
        if (!states.of(sight.npc()).isCalm && (sight.seen() instanceof Player player)) {
            ai.attack(sight.npc(), player, HATE_OF_THE_DELIRIOUS);
        }
    }

    void stagger(Npc soldier) {
        final Escort escort = states.of(soldier);
        escort.isCalm = true;
        // Once arrived he walks into the camp whatever hits him.
        if (escort.hasArrived) {
            return;
        }

        escort.isStopped = escort.hasDeparted;
        movements.stay(soldier);
        if ((escort.gasp == null) || !escort.gasp.isRunning()) {
            escort.gasp = timers.with(soldier);
            escort.gasp.after(A_MOMENT, () -> speech.say(soldier, NpcStringId.GASP));
        }
    }

    void arrive(Npc soldier) {
        final Escort escort = states.of(soldier);
        if (!escort.hasDeparted || escort.isStopped || escort.hasArrived || (escort.leaderId == 0)) {
            return;
        }

        World.forFirstVisibleObjectInRange(
                soldier, Npc.class, AT_ERMIAN, npc -> npc.getId() == ERMIAN, _ -> bringHome(soldier, escort));
    }

    private void remind(Npc soldier, Escort escort, int seconds, NpcStringId line) {
        escort.limits.after(Duration.ofSeconds(seconds), () -> whisper(soldier, escort, line));
    }

    private void whisper(Npc soldier, Escort escort, NpcStringId line) {
        final Player leader = World.getPlayer(escort.leaderId);
        if (leader != null) {
            speech.whisper(soldier, leader, line);
        }
    }

    private void follow(Npc soldier, Escort escort, Player leader) {
        escort.leaderId = leader.getObjectId();
        movements.follow(soldier, leader);
        escort.timersOfTheWay = timers.with(soldier);
        escort.timersOfTheWay.every(FIRST_LOOK, NEXT_LOOK, () -> look(soldier, escort, leader));
    }

    private void look(Npc soldier, Escort escort, Player leader) {
        if (World.getPlayer(leader.getObjectId()) != leader) {
            // He waits for one of the companions to talk to him; the time runs on.
            escort.leaderId = 0;
            escort.timersOfTheWay.cancelAll();
            movements.stay(soldier);
            return;
        }

        final double distance = soldier.calculateDistance2D(leader);
        if (distance <= FAR) {
            return;
        }
        // The distances a teleport of the Seed puts between the two.
        if (((distance > 5_000) && (distance < 6_900)) || ((distance > 31_000) && (distance < 32_000))) {
            movements.teleport(soldier, leader.getLocation());
            return;
        }

        switch (escort.warnings++) {
            case 0 -> speech.whisper(soldier, leader, NpcStringId.WHERE_ARE_YOU_I_CAN_T_SEE_ANYTHING);
            case 1 -> speech.whisper(soldier, leader, NpcStringId.WHERE_ARE_YOU_REALLY_I_CAN_T_FOLLOW_YOU_LIKE_THIS);
            default -> {
                speech.whisper(soldier, leader, NpcStringId.I_M_SORRY_THIS_IS_IT_FOR_ME);
                fail(soldier, escort);
            }
        }
    }

    private void bringHome(Npc soldier, Escort escort) {
        escort.hasArrived = true;
        escort.timersOfTheWay.cancelAll();
        escort.limits.cancelAll();
        movements.stay(soldier);
        movements.moveTo(soldier, INTO_THE_CAMP);
        conclude(soldier, escort, SAVED);
        final TimerScope farewell = timers.with(soldier);
        farewell.after(A_MOMENT, () -> {
            speech.say(soldier, NpcStringId.SOB_TO_SEE_ERMIAN_AGAIN_CAN_I_GO_TO_MY_FAMILY_NOW);
            farewell.after(A_MOMENT, () -> spawns.despawn(soldier));
        });
    }

    private void fail(Npc soldier, Escort escort) {
        conclude(soldier, escort, FAILED);
        escort.timersOfTheWay.cancelAll();
        escort.limits.cancelAll();
        spawns.despawn(soldier);
    }

    private void conclude(Npc soldier, Escort escort, int outcome) {
        for (int handle : escort.companions) {
            final Player companion = World.getPlayer(handle);
            if ((companion != null) && isCompanion(soldier, companion)) {
                final QuestProgress progress = quests.of(companion, Q00454_CompletelyLost.class);
                if (progress.get(OUTCOME) == 0) {
                    progress.set(OUTCOME, outcome);
                }
            }
        }
    }
}
