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
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.Zones.AnomicFoundry;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.hellbound.Hellbound;
import app.l2nx.highfive.script.Approach;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Life;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import java.util.random.RandomGenerator;
import lombok.RequiredArgsConstructor;

/**
 * Evils come to the foundry through its entrances and go down, from hall to hall, to its heart. Laborers who are struck call them for
 * help and make them come faster; laborers who die slow them down.
 *
 * @author GKR
 */
@RequiredArgsConstructor
public final class AnomicFoundry implements Script {
    private static final int LABORER = 22396;
    private static final int FOREMAN = 22397;
    private static final int LESSER_EVIL = 22398;
    private static final int GREATER_EVIL = 22399;
    private static final int[] HELPERS = {FOREMAN, LESSER_EVIL, GREATER_EVIL};

    private static final List<Post> ENTRANCES = List.of(
            new Post(0, LESSER_EVIL, new Location(27883, 248613, -3209, -13248), 5),
            new Post(1, LESSER_EVIL, new Location(26142, 246442, -3216, 7064), 5),
            new Post(2, LESSER_EVIL, new Location(27335, 246217, -3668, -7992), 5));
    private static final Post HALL = new Post(3, LESSER_EVIL, new Location(28486, 245913, -3698, 0), 10);
    private static final Post HEART = new Post(4, GREATER_EVIL, new Location(28684, 244118, -3700, -22560), 10);
    private static final int POSTS = 5;

    private static final int LEVEL_OF_THE_FOUNDRY = 10;
    private static final Duration USUAL_PACE = Duration.ofMinutes(1);
    private static final Duration FASTEST = Duration.ofSeconds(20);
    private static final Duration SLOWEST = Duration.ofMinutes(5);
    private static final Duration FASTER = Duration.ofSeconds(5);
    private static final Duration SLOWER = Duration.ofSeconds(10);
    private static final Duration UNTIL_THE_USUAL_PACE = Duration.ofMinutes(10);
    private static final Duration FRIGHT = Duration.ofMinutes(1);
    private static final Duration ON_THE_WAY = Duration.ofMillis(100);

    /** Of ten. */
    private static final int CHANCE_TO_RUN = 1;

    /** Of ten thousand. */
    private static final int CHANCE_TO_CALL = 2_000;

    private static final int CHANCE_TO_SLOW = 8_000;
    private static final int EARSHOT = 1_000;
    private static final int SIGHT = 500;
    private static final int RUNS_AWAY = 800;

    private final Hellbound hellbound;
    private final Movements movements;
    private final NpcAi ai;
    private final Spawns spawns;
    private final Speech speech;
    private final Timers timers;

    private final Life world = Lives.begin();
    private final ScriptState<Works> works = ScriptState.of(Works.class, Works::new);
    private final ScriptState<Labor> labors = ScriptState.of(Labor.class, Labor::new);
    private final ScriptState<Duty> duties = ScriptState.of(Duty.class, Duty::new);

    /** @param most of them at a time */
    private record Post(int number, int npcId, Location place, int most) {}

    private static final class Works {
        private Duration pace = USUAL_PACE;
        private TimerScope untilTheUsualPace;
        private TimerScope wayToTheHeart;
        private final int[] evils = new int[POSTS];
    }

    private static final class Labor {
        private int calls;
        private TimerScope fright;
    }

    private static final class Duty {
        /** {@code null} for one that this script has not brought, or that has left it. */
        private Post post;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.whenLoaded(this::awaitTheNextEvil);
        on.npc(LABORER)
                .spawn(laborer -> ai.letWander(laborer, false))
                .aggroRange(this::notice)
                .attack(this::struck)
                .kill(this::slain);
        on.npc(LESSER_EVIL, GREATER_EVIL).died(this::leaveThePost).teleported(this::goDown);
    }

    private void awaitTheNextEvil() {
        timers.with(world).after(works().pace, () -> {
            // Also below that level: Hellbound may still grow.
            if (hellbound.level() >= LEVEL_OF_THE_FOUNDRY) {
                final Post entrance = ENTRANCES.get(ClockBridge.random().nextInt(ENTRANCES.size()));
                if (bringTo(entrance)) {
                    works().pace = works().pace.plus(SLOWER);
                }
            }
            awaitTheNextEvil();
        });
    }

    private Works works() {
        return works.of(world);
    }

    private boolean bringTo(Post post) {
        if (works().evils[post.number] >= post.most) {
            return false;
        }
        works().evils[post.number]++;
        duties.of(spawns.spawn(post.npcId, post.place)).post = post;
        return true;
    }

    private void leaveThePost(Npc evil) {
        final Duty duty = duties.of(evil);
        if (duty.post != null) {
            works().evils[duty.post.number]--;
            duty.post = null;
        }
    }

    /** Its route ends in a gate to the next hall, where another one goes on in its place. In the heart it only begins its round anew. */
    private void goDown(Npc evil) {
        final Post left = duties.of(evil).post;
        if ((left == null) || (left == HEART)) {
            return;
        }
        leaveThePost(evil);
        timers.with(evil).after(ON_THE_WAY, () -> spawns.despawn(evil));
        if (left == HALL) {
            sendToTheHeart();
        } else {
            bringTo(HALL);
        }
    }

    /** One at a time: whoever leaves the hall while another is on the way brings nobody more. */
    private void sendToTheHeart() {
        final Works now = works();
        if ((now.wayToTheHeart == null) || !now.wayToTheHeart.isRunning()) {
            now.wayToTheHeart = timers.with(world);
            now.wayToTheHeart.after(now.pace.multipliedBy(2), () -> bringTo(HEART));
        }
    }

    private void notice(Approach approach) {
        if (ClockBridge.random().nextInt(10_000) < CHANCE_TO_CALL) {
            callForHelp(approach.npc(), approach.player(), SIGHT);
        }
    }

    private void struck(Attack attack) {
        final Npc laborer = attack.npc();
        final Labor labor = labors.of(laborer);
        if (labor.calls == 0) {
            speech.say(laborer, NpcStringId.ENEMY_INVASION_HURRY_UP);
            goBackLater(laborer, labor);
            changePace(FASTER.negated());
        }

        final RandomGenerator random = ClockBridge.random();
        if (laborer.isDead() || (random.nextInt(10_000) >= CHANCE_TO_CALL)) {
            return;
        }
        labor.calls++;
        callForHelp(laborer, attack.player(), EARSHOT * labor.calls);
        if (random.nextInt(10) < CHANCE_TO_RUN) {
            movements.moveTo(
                    laborer,
                    new Location(
                            laborer.getX() + random.nextInt(-RUNS_AWAY, RUNS_AWAY + 1),
                            laborer.getY() + random.nextInt(-RUNS_AWAY, RUNS_AWAY + 1),
                            laborer.getZ(),
                            laborer.getHeading()));
        }
    }

    private void goBackLater(Npc laborer, Labor labor) {
        if (labor.fright != null) {
            labor.fright.cancelAll();
        }
        labor.fright = timers.with(laborer);
        labor.fright.after(FRIGHT, () -> {
            if (!laborer.isDead()) {
                movements.goHome(laborer);
            }
        });
    }

    private void slain(Kill kill) {
        if (ClockBridge.random().nextInt(10_000) < CHANCE_TO_SLOW) {
            speech.say(kill.npc(), NpcStringId.PROCESS_SHOULDN_T_BE_DELAYED_BECAUSE_OF_ME);
            changePace(SLOWER);
        }
    }

    /** At either end of the scale it stays for a while and then is the usual one again. */
    private void changePace(Duration by) {
        final Works now = works();
        final boolean mayChange = by.isNegative() ? now.pace.compareTo(FASTEST) > 0 : now.pace.compareTo(SLOWEST) < 0;
        if (mayChange) {
            now.pace = now.pace.plus(by);
        } else if ((now.untilTheUsualPace == null) || !now.untilTheUsualPace.isRunning()) {
            now.untilTheUsualPace = timers.with(world);
            now.untilTheUsualPace.after(UNTIL_THE_USUAL_PACE, () -> now.pace = USUAL_PACE);
        }
    }

    private void callForHelp(Npc laborer, Player enemy, int radius) {
        if (enemy.isDead()) {
            return;
        }
        for (int helperId : HELPERS) {
            for (Npc helper : spawns.findAll(helperId)) {
                if (!helper.isDead() && helper.isInsideRadius3D(laborer, radius)) {
                    ai.hate(helper, enemy);
                }
            }
        }
    }
}
