/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.ai.areas.SelMahumTrainingGrounds.SelMahumDrill;

import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.combat.Hostility;
import app.l2nx.highfive.world.movement.Movements;
import java.time.Duration;
import java.util.List;
import java.util.function.Consumer;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

/**
 * On the training grounds of the Sel Mahum the chiefs drill their recruits, who are lost when their chief is dead.
 *
 * @author GKR
 */
@RequiredArgsConstructor
public final class SelMahumDrill implements Script {
    private static final int[] CHIEFS = {22775, 22776, 22778};
    private static final int[] SOLDIERS = {22780, 22782, 22783, 22784, 22785};
    private static final String DRILL_GROUND = "smtg_drill_group";

    private static final int HEARD_WITHIN = 1500;
    private static final int CRY_HEARD_WITHIN = 1000;
    private static final int RUNS_WITHIN = 800;
    private static final Duration BETWEEN_TWO_ORDERS = Duration.ofSeconds(15);
    private static final Duration LOST_FOR = Duration.ofSeconds(5);
    private static final Duration BACK_IN_THE_RANKS = Duration.ofMinutes(2);

    private static final List<NpcStringId> CHIEF_IS_ANGRY =
            List.of(NpcStringId.HOW_DARE_YOU_ATTACK_MY_RECRUITS, NpcStringId.WHO_IS_DISRUPTING_THE_ORDER);
    private static final List<NpcStringId> CHIEF_IS_DEAD =
            List.of(NpcStringId.THE_DRILLMASTER_IS_DEAD, NpcStringId.LINE_UP_THE_RANKS);

    private final Speech speech;
    private final Timers timers;
    private final NpcAi ai;
    private final Movements movements;
    private final Neighbours neighbours;

    private final ScriptState<Soldier> soldiers = ScriptState.of(Soldier.class, Soldier::new);

    /** What the chief shows, and what his soldiers do then. */
    @RequiredArgsConstructor(access = AccessLevel.PRIVATE)
    private enum Exercise {
        A(1, 4, 0, 2, Duration.ofMillis(2_333)),
        B(4, 1, 0, 2, Duration.ofMillis(4_333)),
        C(5, 6, 5, 4, Duration.ofSeconds(1)),
        D(7, 7, 0, 2, Duration.ofSeconds(1));

        private final int shown;
        private final int gesture;
        /** Of the clumsy ones, 0 when they only watch. */
        private final int clumsyGesture;

        private final int repeats;
        private final Duration pause;
    }

    private static final class Soldier {
        private boolean clumsy;
        private boolean lost;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(CHIEFS).spawn(this::beginTheDrill).kill(this::chiefDied);
        on.npc(SOLDIERS).spawn(this::joinTheRanks).attack(this::cryOut);
    }

    private void beginTheDrill(Npc chief) {
        timers.with(chief).every(BETWEEN_TWO_ORDERS, () -> giveAnOrder(chief));
        ai.resume(chief);
    }

    private void joinTheRanks(Npc soldier) {
        soldiers.of(soldier).clumsy = roll(18) == 0;
        ai.resume(soldier);
        if (isOfADrillGround(soldier)) {
            timers.with(soldier).every(BACK_IN_THE_RANKS, () -> goBack(soldier));
        }
    }

    private static boolean isOfADrillGround(Npc soldier) {
        final String group =
                soldier.getSpawn() == null ? null : soldier.getSpawn().getName();
        return (group != null) && group.startsWith(DRILL_GROUND);
    }

    private void giveAnOrder(Npc chief) {
        // In two of six cases he only stands there.
        final int choice = isDrilling(chief) ? roll(6) : Exercise.values().length;
        if (choice < Exercise.values().length) {
            final Exercise exercise = Exercise.values()[choice];
            Replication.emit(chief, GestureShown.of(chief, exercise.shown));
            toTheGroupOf(chief, HEARD_WITHIN, SOLDIERS, soldier -> exercise(soldier, exercise, exercise.repeats));
        }
    }

    private boolean isDrilling(Npc npc) {
        return !npc.isDead() && (ai.intentionOf(npc) == Intention.ACTIVE) && isAtItsPost(npc);
    }

    private static boolean isAtItsPost(Npc npc) {
        return (npc.getSpawn() != null)
                && (npc.getSpawn().getX() == npc.getX())
                && (npc.getSpawn().getY() == npc.getY());
    }

    private void toTheGroupOf(Npc npc, int radius, int[] kinds, Consumer<Npc> what) {
        neighbours.of(npc, radius, kinds).stream()
                .filter(other -> other.isInMySpawnGroup(npc))
                .forEach(what);
    }

    private void exercise(Npc soldier, Exercise exercise, int repeats) {
        final int gesture = soldiers.of(soldier).clumsy ? exercise.clumsyGesture : exercise.gesture;
        if (soldiers.of(soldier).lost || !isDrilling(soldier) || (gesture == 0)) {
            return;
        }
        Replication.emit(soldier, GestureShown.of(soldier, gesture));
        if (repeats > 0) {
            timers.with(soldier).after(exercise.pause, () -> exercise(soldier, exercise, repeats - 1));
        }
    }

    private void cryOut(Attack attack) {
        if (roll(10) == 0) {
            toTheGroupOf(
                    attack.npc(), CRY_HEARD_WITHIN, CHIEFS, chief -> speech.say(chief, CHIEF_IS_ANGRY.get(roll(2))));
        }
    }

    private void chiefDied(Kill kill) {
        toTheGroupOf(kill.npc(), HEARD_WITHIN, SOLDIERS, this::loseItsHead);
    }

    private void loseItsHead(Npc soldier) {
        if (roll(4) == 0) {
            speech.say(soldier, CHIEF_IS_DEAD.get(roll(2)));
        }
        if (Hostility.mayAttack(soldier)) {
            ai.forgetHate(soldier);
        }
        soldiers.of(soldier).lost = true;
        ai.pause(soldier);
        movements.runTo(
                soldier,
                new Location(soldier.getX() + aside(), soldier.getY() + aside(), soldier.getZ(), soldier.getHeading()));
        timers.with(soldier).after(LOST_FOR, () -> {
            soldiers.of(soldier).lost = false;
            ai.resume(soldier);
        });
    }

    private void goBack(Npc soldier) {
        final Intention intention = ai.intentionOf(soldier);
        if (!soldier.isDead()
                && !isAtItsPost(soldier)
                && ((intention == Intention.ACTIVE) || (intention == Intention.IDLE))) {
            final Spawn post = soldier.getSpawn();
            ai.giveUp(soldier);
            movements.teleport(soldier, new Location(post.getX(), post.getY(), post.getZ(), post.getHeading()));
        }
    }

    private static int aside() {
        return roll((2 * RUNS_WITHIN) + 1) - RUNS_WITHIN;
    }

    private static int roll(int bound) {
        return ClockBridge.random().nextInt(bound);
    }
}
