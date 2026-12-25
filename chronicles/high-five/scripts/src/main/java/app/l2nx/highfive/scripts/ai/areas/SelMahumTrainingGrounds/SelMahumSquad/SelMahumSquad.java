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
package app.l2nx.highfive.scripts.ai.areas.SelMahumTrainingGrounds.SelMahumSquad;

import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.GameTime;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Heard;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptEvent;
import app.l2nx.highfive.script.ScriptEvents;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.SkillSeen;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.random.RandomGenerator;
import lombok.RequiredArgsConstructor;

/**
 * The squads of the Sel Mahum gather at a fire that burns and sleep there; where a chef passes one, they come to eat. A chef who is
 * struck soon lets nobody hurt him for a while.
 *
 * @author GKR
 */
@RequiredArgsConstructor
public final class SelMahumSquad implements Script {
    private static final int CHEF = 18908;
    private static final int FIRE = 18927;
    private static final int STOVE = 18933;
    private static final int[] LEADERS = {22786, 22787, 22788};

    private static final int ONE_HAND = 15280;
    private static final int TWO_HANDS = 15281;
    private static final int PORRIDGE = 15492;

    private static final int FIRE_BURNS = 1;
    private static final int FIRE_IS_OUT = 2;
    private static final int LEADER_EATS = 1;
    private static final int LEADER_SLEEPS = 2;
    private static final int LEADER_IS_AWAKE = 3;

    private static final SkillHolder PORRIDGE_ATTACK = new SkillHolder(6330, 1);
    private static final SkillHolder SLEEP = new SkillHolder(6331, 1);
    private static final SkillHolder MEAL = new SkillHolder(6332, 1);
    private static final SkillHolder SOUP_OF_FAILURE = new SkillHolder(6688, 1);
    private static final int AWFUL_SOUP = 9075;

    private static final Duration FIRST_LOOK_AT_THE_FIRE = Duration.ofSeconds(1);
    private static final int NIGHTS_WITH_A_FIRE = 2;
    private static final int DAYS_WITH_A_FIRE = 4;
    private static final int LIGHT_OF_A_FIRE = 600;
    private static final int SMELL_OF_THE_SOUP = 300;
    private static final int VOICE_OF_THE_CHEF = 1_250;
    private static final int NEAREST_SEAT = 100;
    private static final int FARTHEST_SEAT = 200;

    private static final Duration COOKING = Duration.ofSeconds(2);
    private static final Duration SITTING_DOWN = Duration.ofSeconds(3);
    private static final Duration REST = Duration.ofMinutes(5);
    private static final Duration BEFORE_THE_WAY_HOME = Duration.ofSeconds(3);

    private static final Duration FIRST_ANSWER = Duration.ofSeconds(1);
    private static final Duration UNTIL_HE_IS_UNHURT = Duration.ofMinutes(1);
    private static final Duration TIME_TO_WIN_THE_PORRIDGE = Duration.ofMinutes(1);
    private static final Duration UNTIL_HE_FORGETS = Duration.ofMinutes(3);

    private final Casting casting;
    private final Death death;
    private final Drops drops;
    private final Movements movements;
    private final NpcAi ai;
    private final Scenes scenes;
    private final ScriptEvents events;
    private final Spawns spawns;
    private final Speech speech;
    private final Timers timers;

    private final ScriptState<Anger> angers = ScriptState.of(Anger.class, Anger::new);
    private final ScriptState<Break> breaks = ScriptState.of(Break.class, Break::new);
    private final ScriptState<Kettle> kettles = ScriptState.of(Kettle.class, Kettle::new);

    private record SoupComes() implements ScriptEvent {}

    private record SoupIsReady() implements ScriptEvent {}

    private record FireBurns() implements ScriptEvent {}

    private record FireIsOut() implements ScriptEvent {}

    /** Of a chef. */
    private static final class Anger {
        private boolean isAnswering;
        private boolean hasBegun;
        private boolean isPorridgeLost;
        private int enemyHandle;
        private TimerScope untilUnhurt;
        private TimerScope untilForgotten;
        private TimerScope untilThePorridgeIsLost;
    }

    /** Of a leader. */
    private static final class Break {
        private boolean eats;
        private int seatX;
        private int seatY;
        private TimerScope rest;
    }

    private static final class Kettle {
        private int fireHandle;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(FIRE)
                .spawn(fire -> timers.with(fire).after(FIRST_LOOK_AT_THE_FIRE, () -> tend(fire)))
                .hears(SoupComes.class, this::cook);
        on.npc(STOVE).skillSeen(this::spill).hears(FireIsOut.class, this::cool);
        on.npc(CHEF)
                .spawn(death::allow)
                .nodeReached(chef -> events.send(chef, SMELL_OF_THE_SOUP, new SoupComes()))
                .attack(this::angerTheChef)
                .castFinished(cast -> {
                    if (cast.skill().getId() == PORRIDGE_ATTACK.getSkillId()) {
                        answer(cast.npc(), cast.target());
                    }
                })
                .kill(this::winThePorridge);
        on.npc(LEADERS)
                .spawn(this::begin)
                .attack(attack -> endTheBreak(attack.npc()))
                .calledForHelp(call -> endTheBreak(call.npc()))
                .hears(FireBurns.class, this::goToSleep)
                .hears(SoupIsReady.class, this::goToEat)
                .hears(FireIsOut.class, this::goBack)
                .moveFinished(this::sitDown);
    }

    // The fire and the stove

    private void tend(Npc fire) {
        final RandomGenerator random = ClockBridge.random();
        timers.with(fire).after(Duration.ofMillis(30_000 + random.nextInt(5_000)), () -> tend(fire));
        if (random.nextInt(GameTime.isNight() ? NIGHTS_WITH_A_FIRE : DAYS_WITH_A_FIRE) == 0) {
            scenes.changeLook(fire, FIRE_BURNS);
            events.send(fire, LIGHT_OF_A_FIRE, new FireBurns());
        } else {
            scenes.changeLook(fire, FIRE_IS_OUT);
            events.send(fire, LIGHT_OF_A_FIRE, new FireIsOut());
        }
    }

    private void cook(Heard<SoupComes> heard) {
        final Npc fire = heard.npc();
        scenes.changeLook(fire, FIRE_BURNS);
        final Npc stove = spawns.spawn(STOVE, new Location(fire.getX(), fire.getY(), fire.getZ() + 100));
        kettles.of(stove).fireHandle = fire.getObjectId();
        timers.with(fire).after(COOKING, () -> events.send(fire, LIGHT_OF_A_FIRE, new SoupIsReady()));
        heard.sender()
                .ifPresent(chef -> speech.sayWithin(
                        chef,
                        VOICE_OF_THE_CHEF,
                        ClockBridge.random().nextInt(2) == 0
                                ? NpcStringId.I_BROUGHT_THE_FOOD
                                : NpcStringId.COME_AND_EAT));
    }

    private void cool(Heard<FireIsOut> heard) {
        if (kettles.of(heard.npc()).fireHandle == heard.senderHandle()) {
            spawns.despawn(heard.npc());
        }
    }

    private void spill(SkillSeen seen) {
        if ((seen.skill().getId() == AWFUL_SOUP) && seen.targets().contains(seen.npc())) {
            casting.cast(seen.npc(), SOUP_OF_FAILURE);
        }
    }

    // The leaders

    private void begin(Npc leader) {
        scenes.changeLook(leader, LEADER_IS_AWAKE);
        ai.letWander(leader, true);
    }

    private void goToSleep(Heard<FireBurns> heard) {
        final Npc leader = heard.npc();
        if (leader.isRandomWalkingEnabled() && !isFighting(leader)) {
            movements.run(leader);
            goToTheFire(leader, heard);
        }
    }

    private void goToEat(Heard<SoupIsReady> heard) {
        final Npc leader = heard.npc();
        final Break pause = breaks.of(leader);
        if (isFighting(leader) || pause.eats) {
            return;
        }
        pause.eats = true;
        if (!leader.isRandomWalkingEnabled()) {
            scenes.arm(leader, TWO_HANDS);
        }
        movements.run(leader);
        speech.say(
                leader,
                ClockBridge.random().nextInt(3) == 0 ? NpcStringId.LOOKS_DELICIOUS : NpcStringId.LET_S_GO_EAT);
        goToTheFire(leader, heard);
    }

    private void goToTheFire(Npc leader, Heard<?> heard) {
        ai.letWander(leader, false);
        heard.sender().ifPresent(fire -> {
            final Location seat = fire.getPointInRange(NEAREST_SEAT, FARTHEST_SEAT);
            final Break pause = breaks.of(leader);
            pause.seatX = seat.getX();
            pause.seatY = seat.getY();
            movements.halt(leader);
            movements.moveTo(
                    leader, new Location(seat.getX(), seat.getY(), seat.getZ(), leader.getHeading()));
        });
    }

    private void sitDown(Npc leader) {
        final Break pause = breaks.of(leader);
        if (leader.isRandomWalkingEnabled() || (leader.getX() != pause.seatX) || (leader.getY() != pause.seatY)) {
            return;
        }
        scenes.arm(leader, ONE_HAND);
        timers.with(leader).after(SITTING_DOWN, () -> rest(leader));
    }

    private void rest(Npc leader) {
        final Break pause = breaks.of(leader);
        movements.walk(leader);
        ai.aimAt(leader, leader);
        if (!leader.isRandomWalkingEnabled()) {
            casting.cast(leader, SLEEP);
            scenes.changeLook(leader, LEADER_SLEEPS);
        }
        if (pause.eats) {
            casting.cast(leader, MEAL);
            scenes.changeLook(leader, LEADER_EATS);
        }
        pause.rest = unlessRunning(pause.rest, leader, REST, () -> {
            movements.run(leader);
            scenes.changeLook(leader, LEADER_IS_AWAKE);
        });
    }

    private void goBack(Heard<FireIsOut> heard) {
        final Npc leader = heard.npc();
        if (isFighting(leader)) {
            return;
        }
        ai.letWander(leader, true);
        breaks.of(leader).eats = false;
        scenes.arm(leader, TWO_HANDS);
        timers.with(leader).after(BEFORE_THE_WAY_HOME, () -> {
            if (!leader.isDead()) {
                movements.goHome(leader);
            }
        });
    }

    private void endTheBreak(Npc leader) {
        final Break pause = breaks.of(leader);
        if (pause.rest != null) {
            pause.rest.cancelAll();
        }
        pause.eats = false;
        begin(leader);
        if (leader.getRightHandItem() == ONE_HAND) {
            scenes.arm(leader, TWO_HANDS);
        }
    }

    private boolean isFighting(Npc leader) {
        return ai.intentionOf(leader) == Intention.ATTACK;
    }

    // The chef

    private void angerTheChef(Attack attack) {
        final Npc chef = attack.npc();
        final Anger anger = angers.of(chef);
        if (anger.isAnswering) {
            return;
        }
        anger.isAnswering = true;
        if (!anger.hasBegun) {
            anger.hasBegun = true;
            anger.enemyHandle = attack.player().getObjectId();
            // Without the enemy, whose logout would leave him unhurt for good.
            anger.untilForgotten =
                    unlessRunning(anger.untilForgotten, chef, UNTIL_HE_FORGETS, () -> forget(chef, anger));
            anger.untilThePorridgeIsLost = unlessRunning(
                    anger.untilThePorridgeIsLost, chef, TIME_TO_WIN_THE_PORRIDGE, () -> anger.isPorridgeLost = true);
        }
        timers.with(chef, attack.player()).after(FIRST_ANSWER, () -> answer(chef, attack.player()));
        anger.untilUnhurt = unlessRunning(anger.untilUnhurt, chef, UNTIL_HE_IS_UNHURT, () -> {
            if (!chef.isDead()) {
                death.prevent(chef);
            }
        });
    }

    /** One that runs is neither replaced nor begun anew. */
    private TimerScope unlessRunning(TimerScope last, Npc npc, Duration time, Runnable code) {
        if ((last != null) && last.isRunning()) {
            return last;
        }
        final TimerScope timer = timers.with(npc);
        timer.after(time, code);
        return timer;
    }

    private void forget(Npc chef, Anger anger) {
        if (chef.isDead()) {
            return;
        }
        death.allow(chef);
        anger.hasBegun = false;
        anger.isPorridgeLost = false;
        final Player enemy = World.getPlayer(anger.enemyHandle);
        if ((enemy != null) && !enemy.isDead() && chef.isInSurroundingRegion(enemy)) {
            ai.attack(chef, enemy);
        }
    }

    private void answer(Npc chef, Player enemy) {
        if (chef.isDead()) {
            return;
        }
        final Anger anger = angers.of(chef);
        final Intention intention = ai.intentionOf(chef);
        if ((enemy != null)
                && !enemy.isDead()
                && !anger.hasBegun
                && ((intention == Intention.ATTACK) || (intention == Intention.CAST))) {
            casting.cast(chef, enemy, PORRIDGE_ATTACK);
            return;
        }
        if (anger.untilUnhurt != null) {
            anger.untilUnhurt.cancelAll();
        }
        anger.isAnswering = false;
        anger.hasBegun = false;
        movements.walk(chef);
    }

    private void winThePorridge(Kill kill) {
        if (!angers.of(kill.npc()).isPorridgeLost) {
            drops.drop(kill.npc(), kill.player(), PORRIDGE, 1);
        }
    }
}
