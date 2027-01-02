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
package app.l2nx.highfive.scripts.instances.IceQueensCastleBattle;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.instances.IceQueensCastleBattle.Run.Seconds;
import app.l2nx.highfive.scripts.instances.IceQueensCastleBattle.Run.Stage;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.random.RandomGenerator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The monsters that fight beside Freya: knights out of the statues, glaciers, and the Breaths that come out of them. */
@Component
@RequiredArgsConstructor
class IceHall {
    private static final int GLACIER = 18853;
    private static final int BREATH = 18854;
    private static final int[] KNIGHTS = {Run.Mode.EASY.knight, Run.Mode.HARD.knight};
    private static final int[] MONSTERS = {BREATH, GLACIER, Run.Mode.EASY.knight, Run.Mode.HARD.knight};

    private static final SkillHolder COLD_MANAS_FRAGMENT = new SkillHolder(6301, 1);
    private static final SkillHolder ICE_STORM = new SkillHolder(6299, 1);
    private static final SkillHolder SELF_DESTRUCTION = new SkillHolder(6300, 1);

    /** How the client shows them. */
    private static final int IN_ICE = 1;

    private static final int OUT_OF_THE_ICE = 2;
    private static final int BURST = 3;

    private static final Location MIDDLE = new Location(114730, -114805, -11200);
    private static final int REACH = 1_000;
    private static final List<Location> STATUES = List.of(
            new Location(113845, -116091, -11168, 8264),
            new Location(113381, -115622, -11168, 8264),
            new Location(113380, -113978, -11168, -8224),
            new Location(113845, -113518, -11168, -8224),
            new Location(115591, -113516, -11168, -24504),
            new Location(116053, -113981, -11168, -24504),
            new Location(116061, -115611, -11168, 24804),
            new Location(115597, -116080, -11168, 24804));
    private static final List<Location> STATUES_ABOVE = List.of(
            new Location(112942, -115480, -10960, 52),
            new Location(112940, -115146, -10960, 52),
            new Location(112945, -114453, -10960, 52),
            new Location(112945, -114123, -10960, 52),
            new Location(116497, -114117, -10960, 32724),
            new Location(116499, -114454, -10960, 32724),
            new Location(116501, -115145, -10960, 32724),
            new Location(116502, -115473, -10960, 32724));
    private static final List<Location> IN_THE_MIDDLE = List.of(
            new Location(114502, -115315, -11205, 15451),
            new Location(114937, -115323, -11205, 18106),
            new Location(114722, -115185, -11205, 16437));

    private static final Seconds SLEEP_IN_THE_MIDDLE = new Seconds(2, 5);
    private static final Seconds UNTIL_THE_NEXT_GLACIER = new Seconds(30, 60);
    private static final int CHANCE_OF_A_BREATH = 75;
    private static final Duration UNTIL_THE_STATUES_ABOVE = Duration.ofSeconds(5);
    private static final Duration UNTIL_A_GLACIER_STANDS = Duration.ofMillis(1_400);
    private static final Duration BETWEEN_TWO_LOOKS = Duration.ofSeconds(10);
    private static final Duration A_SPELL_TAKES = Duration.ofSeconds(20);
    private static final Duration LAST_MOMENT = Duration.ofSeconds(1);

    private final CastleRuns runs;
    private final Timers timers;
    private final Spawns spawns;
    private final Movements movements;
    private final NpcAi ai;
    private final Casting casting;
    private final Death death;
    private final Scenes scenes;
    private final ScriptState<Monster> monsters = ScriptState.of(Monster.class, Monster::new);

    private static final class Monster {
        /** Where the next one comes from when this one is slain; {@code null} for one that nobody follows. */
        private Location statue;
        /** The Breath is about to destroy itself. */
        private boolean done;
        /** {@code null} while it has always found somebody. */
        private TimerScope search;
    }

    void register(ScriptRegistration on) {
        runs.npc(on, KNIGHTS).attack(blow -> wake(blow.npc())).kill(this::sendTheNextKnight);
        runs.npc(on, GLACIER).attack(this::crack).kill(kill -> sendTheNextGlacier(kill.npc()));
        runs.npc(on, BREATH).attack(this::wound);
    }

    /** The monsters of the act that has just begun, one by one. */
    void begin(Npc inside) {
        final Run run = runs.of(inside);
        final int reflection = inside.getInstanceId();
        final TimerScope act = run.act();
        bringKnights(STATUES, run, reflection);
        if (run.stage == Stage.HERSELF) {
            bringKnights(STATUES_ABOVE, run, reflection);
        }
        IN_THE_MIDDLE.forEach(place ->
                act.inTurn(() -> freeze(spawns.spawn(run.mode.knight, place, reflection), SLEEP_IN_THE_MIDDLE.draw())));
        for (int i = 0; i < glaciersAt(run.stage); i++) {
            act.inTurn(() -> bringAGlacier(reflection));
        }
    }

    private static int glaciersAt(Stage stage) {
        return switch (stage) {
            case ENTRANCE, GLAKIAS -> 0;
            case THRONE -> 1;
            case KNIGHTS -> 2;
            case HERSELF -> 4;
        };
    }

    /** They join when Glakias comes. */
    void wakeTheStatuesAbove(Npc inside) {
        final Run run = runs.of(inside);
        final int reflection = inside.getInstanceId();
        run.act().after(UNTIL_THE_STATUES_ABOVE, () -> bringKnights(STATUES_ABOVE, run, reflection));
    }

    private void bringKnights(List<Location> statues, Run run, int reflection) {
        statues.forEach(statue -> run.act().inTurn(() -> bringAKnight(statue, run, reflection)));
    }

    private void bringAKnight(Location statue, Run run, int reflection) {
        final Npc knight = spawns.spawn(run.mode.knight, statue, reflection);
        monsters.of(knight).statue = statue;
        movements.immobilize(knight);
        spawns.moveSpawnPoint(knight, somewhereInTheHall());
        freeze(knight, run.mode.sleepOfAKnight.draw());
    }

    private void freeze(Npc knight, Duration sleep) {
        ai.pause(knight);
        scenes.changeLook(knight, IN_ICE);
        timers.with(knight).after(sleep, () -> wake(knight));
    }

    private void wake(Npc knight) {
        if (!knight.isCoreAIDisabled()) {
            return;
        }
        ai.resume(knight);
        movements.letGo(knight);
        scenes.changeLook(knight, OUT_OF_THE_ICE);
        attackSomebody(knight);
    }

    private void sendTheNextKnight(Kill kill) {
        final Run run = runs.of(kill.npc());
        final Location statue = monsters.of(kill.npc()).statue;
        if ((statue != null) && run.isInAnAct()) {
            final int reflection = kill.npc().getInstanceId();
            run.act().after(run.mode.untilAKnightReturns.draw(), () -> bringAKnight(statue, run, reflection));
        }
    }

    private void bringAGlacier(int reflection) {
        final Npc glacier = spawns.spawn(GLACIER, somewhereInTheHall(), reflection);
        scenes.changeLook(glacier, IN_ICE);
        ai.pause(glacier);
        movements.immobilize(glacier);
        final TimerScope time = timers.with(glacier);
        time.after(UNTIL_A_GLACIER_STANDS, () -> {
            scenes.changeLook(glacier, OUT_OF_THE_ICE);
            time.after(A_SPELL_TAKES, () -> burst(glacier, glacier));
        });
    }

    private void crack(Attack blow) {
        if (isBelow(blow.npc(), 0.5)) {
            burst(blow.npc(), blow.player());
        }
    }

    /** With its cast, whether that reaches anybody or not. Nothing for one that is dead. */
    private void burst(Npc glacier, Creature target) {
        if (glacier.isDead()) {
            return;
        }
        casting.cast(glacier, target, COLD_MANAS_FRAGMENT);
        if (runs.of(glacier).isInAnAct() && (random().nextInt(100) < CHANCE_OF_A_BREATH)) {
            final Npc breath = spawns.spawn(BREATH, glacier.getLocation(), glacier.getInstanceId());
            enemiesOf(glacier).stream()
                    .min(Comparator.comparingDouble(glacier::calculateDistance2D))
                    .ifPresentOrElse(nearest -> ai.attack(breath, nearest), () -> lookAgainLater(breath));
            liveAsABreath(breath);
        }
        scenes.changeLook(glacier, BURST);
        death.kill(glacier, null);
        // A kill by nobody is not told.
        sendTheNextGlacier(glacier);
    }

    private void sendTheNextGlacier(Npc glacier) {
        final Run run = runs.of(glacier);
        if (!run.isInAnAct() || run.awaitsAGlacier) {
            return;
        }
        final int reflection = glacier.getInstanceId();
        run.awaitsAGlacier = true;
        run.act().after(UNTIL_THE_NEXT_GLACIER.draw(), () -> {
            run.awaitsAGlacier = false;
            bringAGlacier(reflection);
        });
    }

    /**
     * Beside the caller, and it attacks at once.
     *
     * @param enemy {@code null} for nobody
     */
    void callABreath(Npc caller, Creature enemy) {
        final Npc breath = spawns.spawn(BREATH, caller.getLocation(), caller.getInstanceId(), true, false);
        if (enemy != null) {
            ai.attack(breath, enemy);
        }
        liveAsABreath(breath);
    }

    private void liveAsABreath(Npc breath) {
        final TimerScope time = timers.with(breath);
        final Monster state = monsters.of(breath);
        time.after(A_SPELL_TAKES, () -> {
            if (!state.done && casting.canCast(breath, ICE_STORM) && !breath.isCastingNow()) {
                casting.cast(breath, breath, ICE_STORM);
            }
        });
        time.after(A_SPELL_TAKES.multipliedBy(2), () -> {
            if (!state.done) {
                time.after(A_SPELL_TAKES, () -> casting.cast(breath, breath, SELF_DESTRUCTION));
            }
        });
    }

    private void wound(Attack blow) {
        final Npc breath = blow.npc();
        final Monster state = monsters.of(breath);
        if (!state.done && isBelow(breath, 0.05)) {
            state.done = true;
            timers.with(breath).after(LAST_MOMENT, () -> casting.cast(breath, breath, SELF_DESTRUCTION));
        }
    }

    private static boolean isBelow(Npc npc, double part) {
        return npc.getCurrentHp() < (npc.getMaxHp() * part);
    }

    /** Who of them is not fighting. */
    void rouse(Npc inside) {
        runs.findAll(inside, MONSTERS).stream()
                .filter(monster -> !monster.isDead() && !monster.isInCombat())
                .forEach(this::attackSomebody);
    }

    private void attackSomebody(Npc monster) {
        final List<Player> enemies = enemiesOf(monster);
        if (enemies.isEmpty()) {
            lookAgainLater(monster);
        } else {
            ai.attack(monster, enemies.get(random().nextInt(enemies.size())));
        }
    }

    private List<Player> enemiesOf(Npc monster) {
        return runs.playersInside(monster).stream()
                .filter(player -> !player.isDead() && !player.isInvisible())
                .toList();
    }

    private void lookAgainLater(Npc monster) {
        final Monster state = monsters.of(monster);
        if (state.search == null) {
            state.search = timers.with(monster);
        }
        if (!state.search.isRunning()) {
            state.search.after(BETWEEN_TWO_LOOKS, () -> {
                if (!monster.isDead()) {
                    attackSomebody(monster);
                }
            });
        }
    }

    /** The act is over. */
    void clear(Npc inside) {
        death.killEach(runs.findAll(inside, MONSTERS));
    }

    private static Location somewhereInTheHall() {
        return new Location(MIDDLE.getX() + upToTheReach(), MIDDLE.getY() + upToTheReach(), MIDDLE.getZ());
    }

    private static int upToTheReach() {
        return random().nextInt(-REACH, REACH + 1);
    }

    private static RandomGenerator random() {
        return ClockBridge.random();
    }
}
