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
package app.l2nx.highfive.scripts.ai.areas.Gracia.instances.HallOfErosionAttack;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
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
import app.l2nx.highfive.scripts.ai.areas.Gracia.instances.TumorHalls;
import app.l2nx.highfive.scripts.quests.Q00696_ConquerTheHallOfErosion.Q00696_ConquerTheHallOfErosion;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * A command channel attacks the Hall of Erosion: four tumors come back to life again and again. Only when all of them are destroyed does
 * Cohemenes show himself, and he has to be dead before all of them live again.
 */
@RequiredArgsConstructor
public final class HallOfErosionAttack implements Script {
    private static final int TEMPLATE_ID = 119;
    private static final Location ENTRANCE = new Location(-179659, 211061, -12784);

    private static final int MOUTH_OF_EKIMUS = 32537;
    private static final int COHEMENES = 25634;
    private static final int SYMBOL_OF_COHEMENES = 18780;
    private static final int WARD = 18668;
    private static final int COFFIN = 18710;
    private static final int[] MONSTERS_OF_A_WARD = {22516, 22520, 22522, 22524};
    private static final List<Location> PLACES_OF_COHEMENES = List.of(
            new Location(-178472, 211823, -12025),
            new Location(-180926, 211887, -12029),
            new Location(-180906, 206635, -12032),
            new Location(-178492, 206426, -12023));

    private static final int DEFEAT_COHEMENES = 1;
    private static final int TUMORS = 4;
    private static final int COFFINS_OF_A_TUMOR = 4;
    /** To one of which the way leads. */
    private static final int DESTROYED_FOR_A_WAY = 2;

    private static final Duration UNTIL_COFFINS_GROW = Duration.ofSeconds(20);
    private static final Duration UNTIL_A_TUMOR_REVIVES = Duration.ofMinutes(3);
    private static final Duration TIME_TO_LEAVE = Duration.ofMinutes(5);
    private static final String HALL = NpcStringId.HALL_OF_EROSION.getText();
    private static final String SIDE = NpcStringId.ATTACK.getText();

    private final Reflections reflections;
    private final TumorHalls halls;
    private final Quests quests;
    private final SeedOfInfinity seedOfInfinity;
    private final Spawns spawns;
    private final Speech speech;
    private final Death death;

    private static final class Run {
        /** Of the destroyed tumors. */
        private TimerScope timers;

        private boolean cohemenesCame;
        private boolean cohemenesWasStruck;
        private boolean over;
    }

    @Override
    public void register(ScriptRegistration on) {
        final ReflectionScope<Run> runs = reflections.of(TEMPLATE_ID, Run.class, Run::new);
        on.npc(MOUTH_OF_EKIMUS).talk(talk -> enter(talk.player(), runs));
        runs.npc(on, WARD).aggroRange(approach -> springTheWard(approach.npc()));
        runs.npc(on, TumorHalls.TUMOR).kill(kill -> tumorFell(kill, runs));
        runs.npc(on, TumorHalls.DESTROYED_TUMOR)
                .link("warp", click -> halls.lead(click.player(), runs, DESTROYED_FOR_A_WAY));
        runs.npc(on, COHEMENES)
                .attack(blow -> strikeCohemenes(blow.npc(), runs))
                .kill(kill -> win(kill.npc(), runs));
    }

    private void enter(Player player, ReflectionScope<Run> runs) {
        final GraciaSettings.ErosionAttack settings = GameSettings.GRACIA.get().erosionAttack();
        final EntryOutcome outcome = halls.enter(
                player,
                runs,
                ENTRANCE,
                settings.minPlayers(),
                settings.maxPlayers(),
                EntryRule.meeting(
                        member -> progressOf(member).isAtStep(DEFEAT_COHEMENES),
                        MessageKey.C1_S_QUEST_REQUIREMENT_IS_NOT_SUFFICIENT_AND_CANNOT_BE_ENTERED));
        if (outcome != EntryOutcome.NEW) {
            return;
        }

        runs.of(player).timers = runs.timers(player);
        runs.spawnGroup(player, "hall");
        halls.showToMembers(
                player,
                runs,
                NpcStringId.YOU_CAN_HEAR_THE_UNDEAD_OF_EKIMUS_RUSHING_TOWARD_YOU_S1_S2_IT_HAS_NOW_BEGUN,
                HALL,
                SIDE);
    }

    private QuestProgress progressOf(Player player) {
        return quests.of(player, Q00696_ConquerTheHallOfErosion.class);
    }

    private void springTheWard(Npc ward) {
        halls.spring(ward, MONSTERS_OF_A_WARD);
        death.kill(ward, ward);
    }

    private void tumorFell(Kill kill, ReflectionScope<Run> runs) {
        final Npc destroyed = halls.destroy(kill);
        final Run run = runs.of(destroyed);
        if (run.over) {
            return;
        }

        run.timers.after(UNTIL_COFFINS_GROW, () -> growCoffins(destroyed));
        run.timers.after(UNTIL_A_TUMOR_REVIVES, () -> revive(destroyed, runs));
        if (runs.findAll(destroyed, TumorHalls.DESTROYED_TUMOR).size() < TUMORS) {
            halls.show(
                    destroyed,
                    runs,
                    NpcStringId
                            .THE_TUMOR_INSIDE_S1_HAS_BEEN_DESTROYED_NIN_ORDER_TO_DRAW_OUT_THE_COWARDLY_COHEMENES_YOU_MUST_DESTROY_ALL_THE_TUMORS,
                    HALL);
        } else if (!run.cohemenesCame) {
            run.cohemenesCame = true;
            bringCohemenes(destroyed, runs);
        }
    }

    private void growCoffins(Npc destroyed) {
        for (int coffin = 0; coffin < COFFINS_OF_A_TUMOR; coffin++) {
            spawns.spawn(COFFIN, destroyed.getLocation(), destroyed.getInstanceId());
        }
    }

    private void bringCohemenes(Npc inside, ReflectionScope<Run> runs) {
        final Location place = PLACES_OF_COHEMENES.get(ClockBridge.random().nextInt(PLACES_OF_COHEMENES.size()));
        final Npc cohemenes = spawns.spawn(COHEMENES, place, inside.getInstanceId());
        speech.sayInShoutChat(
                cohemenes,
                NpcStringId
                        .C_MON_C_MON_SHOW_YOUR_FACE_YOU_LITTLE_RATS_LET_ME_SEE_WHAT_THE_DOOMED_WEAKLINGS_ARE_SCHEMING);
        halls.show(
                inside,
                runs,
                NpcStringId
                        .ALL_THE_TUMORS_INSIDE_S1_HAVE_BEEN_DESTROYED_DRIVEN_INTO_A_CORNER_COHEMENES_APPEARS_CLOSE_BY,
                HALL);
    }

    private void revive(Npc destroyed, ReflectionScope<Run> runs) {
        final Npc tumor = halls.revive(destroyed);
        final boolean allLive = runs.findAll(tumor, TumorHalls.DESTROYED_TUMOR).isEmpty();
        if (allLive && runs.of(tumor).cohemenesCame) {
            lose(tumor, runs);
        }
    }

    private void lose(Npc tumor, ReflectionScope<Run> runs) {
        final Npc cohemenes = runs.find(tumor, COHEMENES);
        if (cohemenes != null) {
            if (cohemenes.isDead()) {
                // The news of his death is on its way, and with it the victory.
                return;
            }
            spawns.despawn(cohemenes);
        }
        halls.show(tumor, runs, NpcStringId.YOU_HAVE_FAILED_AT_S1_S2_THE_INSTANCE_WILL_SHORTLY_EXPIRE, HALL, SIDE);
        end(tumor, runs);
    }

    private void strikeCohemenes(Npc cohemenes, ReflectionScope<Run> runs) {
        final Run run = runs.of(cohemenes);
        if (!run.cohemenesWasStruck) {
            run.cohemenesWasStruck = true;
            Reentries.lockRunOf(cohemenes);
        }
    }

    private void win(Npc cohemenes, ReflectionScope<Run> runs) {
        if (runs.of(cohemenes).over) {
            return;
        }

        speech.sayInShoutChat(
                cohemenes,
                NpcStringId.KEU_I_WILL_LEAVE_FOR_NOW_BUT_DON_T_THINK_THIS_IS_OVER_THE_SEED_OF_INFINITY_CAN_NEVER_DIE);
        halls.membersInside(cohemenes, runs).stream()
                .map(this::progressOf)
                .filter(progress -> progress.isAtStep(DEFEAT_COHEMENES))
                .forEach(progress -> progress.set(Q00696_ConquerTheHallOfErosion.COHEMENES, 1));
        halls.show(
                cohemenes,
                runs,
                NpcStringId.CONGRATULATIONS_YOU_HAVE_SUCCEEDED_AT_S1_S2_THE_INSTANCE_WILL_SHORTLY_EXPIRE,
                HALL,
                SIDE);
        end(cohemenes, runs);
        seedOfInfinity.countCohemenes();
    }

    /** The undead and the destroyed tumors stay. */
    private void end(Npc inside, ReflectionScope<Run> runs) {
        final Run run = runs.of(inside);
        run.over = true;
        run.timers.cancelAll();
        Reentries.lockRunOf(inside);
        runs.endIn(inside, TIME_TO_LEAVE);
        runs.closeOnceEmpty(inside);
        runs.findAll(inside, TumorHalls.TUMOR, WARD, SYMBOL_OF_COHEMENES, COFFIN)
                .forEach(spawns::despawn);
    }
}
