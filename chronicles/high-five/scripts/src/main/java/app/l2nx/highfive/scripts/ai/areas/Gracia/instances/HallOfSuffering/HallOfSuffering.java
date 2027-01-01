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
package app.l2nx.highfive.scripts.ai.areas.Gracia.instances.HallOfSuffering;

import app.l2nx.highfive.chat.view.TimerShown;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.EntryOutcome;
import app.l2nx.highfive.reflection.EntryRule;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Pack;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.SkillSeen;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.scripts.quests.Q00694_BreakThroughTheHallOfSuffering.Q00694_BreakThroughTheHallOfSuffering;
import app.l2nx.highfive.scripts.quests.Q00695_DefendTheHallOfSuffering.Q00695_DefendTheHallOfSuffering;
import app.l2nx.highfive.scripts.quests.suffering.SufferingCourse;
import app.l2nx.highfive.util.LocationUtil;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * The Hall of Suffering, attacked or defended by a party: five rooms with a tumor each, and behind them the twins Klodekus and Klanikus,
 * who have to be dead at once. How long the run took decides the chest Tepios has for the party.
 */
@RequiredArgsConstructor
public final class HallOfSuffering implements Script {
    private static final int TEMPLATE_ID_ATTACK = 115;
    private static final int TEMPLATE_ID_DEFENCE = 116;

    private static final int MOUTH_OF_EKIMUS = 32537;
    private static final int TUMOR = 18704;
    private static final int DESTROYED_TUMOR = 32531;
    private static final int[] MONSTERS = {22509, 22510, 22511, 22512, 22513, 22514, 22515};
    private static final int KLODEKUS = 25665;
    private static final int KLANIKUS = 25666;
    private static final List<Integer> GUARDS = List.of(22509, 22510, 22511, 22512, 22513);
    private static final Location PLACE_OF_KLODEKUS = new Location(-173727, 218169, -9536);
    private static final Location PLACE_OF_KLANIKUS = new Location(-173727, 218049, -9536);

    private static final int LEAST_LEVEL = 75;
    private static final int MOST_LEVEL = 82;
    private static final int NEAR_THE_LEADER = 1000;
    private static final int DEFEAT_THE_TWINS = 1;
    private static final int ROOMS = 5;

    private static final int HATE_FOR_A_POINT = 4;
    private static final int HATE_WITHOUT_POINTS = 2000;

    /** With less it is at its end: no blow kills a twin. */
    private static final double LEAST_HP = 0.5;

    private static final SkillHolder ARISE = new SkillHolder(5824, 1);
    private static final int HATE_OF_ONE_WHO_GETS_UP = 1000;
    private static final int TOGETHER = 500;
    private static final Duration BETWEEN_TWO_LOOKS = Duration.ofSeconds(10);
    private static final Duration UNTIL_IT_GETS_UP = Duration.ofSeconds(20);
    private static final Duration SPARED = Duration.ofSeconds(30);
    private static final Duration UNTIL_THE_GUARDS_COME = Duration.ofMinutes(1);
    private static final int CHANCE_OF_A_SECOND_GUARD = 33;
    private static final Duration TIME_TO_LEAVE = Duration.ofMinutes(5);

    private final Reflections reflections;
    private final Parties parties;
    private final Quests quests;
    private final SufferingCourse course;
    private final Spawns spawns;
    private final Death death;
    private final NpcAi ai;
    private final Casting casting;

    /** @param link of the Mouth of Ekimus */
    @Builder(toBuilder = true)
    private record Hall(String link, ReflectionScope<Run> runs, Location entrance, Class<?> quest) {
        private List<Npc> twins(Npc inside) {
            return List.of(runs.find(inside, KLANIKUS), runs.find(inside, KLODEKUS));
        }

        private Npc otherThan(Npc twin) {
            return runs.find(twin, twin.getId() == KLODEKUS ? KLANIKUS : KLODEKUS);
        }
    }

    private static final class Run {
        private final Pack room = new Pack();
        private int rooms;
        /** {@code null} until the first blow at a twin. */
        private TimerScope fight;

        private boolean fighting;
        private boolean twinsAreDead;
        private boolean won;
    }

    @Override
    public void register(ScriptRegistration on) {
        register(
                on,
                Hall.builder()
                        .link("attack")
                        .runs(reflections.of(TEMPLATE_ID_ATTACK, Run.class, Run::new))
                        .entrance(new Location(-187567, 205570, -9538))
                        .quest(Q00694_BreakThroughTheHallOfSuffering.class)
                        .build());
        register(
                on,
                Hall.builder()
                        .link("defence")
                        .runs(reflections.of(TEMPLATE_ID_DEFENCE, Run.class, Run::new))
                        .entrance(new Location(-174701, 218109, -9592))
                        .quest(Q00695_DefendTheHallOfSuffering.class)
                        .build());
    }

    private void register(ScriptRegistration on, Hall hall) {
        on.npc(MOUTH_OF_EKIMUS).link(hall.link(), click -> enter(click.player(), hall));
        hall.runs().npc(on, TUMOR).kill(kill -> tumorFell(kill.npc(), hall));
        hall.runs().npc(on, MONSTERS).kill(kill -> fell(kill.npc(), hall)).skillSeen(this::drawHate);
        hall.runs()
                .npc(on, KLODEKUS, KLANIKUS)
                .attack(blow -> strike(blow, hall))
                .kill(kill -> win(kill.npc(), hall));
    }

    private void enter(Player player, Hall hall) {
        final EntryOutcome outcome = hall.runs()
                .enterTogether(
                        player,
                        parties.partyOf(player),
                        hall.entrance(),
                        this::mayBegin,
                        EntryRule.fromLevel(LEAST_LEVEL),
                        EntryRule.upToLevel(MOST_LEVEL),
                        EntryRule.near(NEAR_THE_LEADER),
                        EntryRule.meeting(
                                member -> quests.of(member, hall.quest()).isAtStep(DEFEAT_THE_TWINS),
                                MessageKey.C1_S_QUEST_REQUIREMENT_IS_NOT_SUFFICIENT_AND_CANNOT_BE_ENTERED));
        if (outcome == EntryOutcome.NEW) {
            openTheNextRoom(player, hall);
        }
    }

    private boolean mayBegin(Player player) {
        if (player.isGM()) {
            return true;
        }
        if (player.getParty() == null) {
            player.tell(MessageKey.YOU_ARE_NOT_CURRENTLY_IN_A_PARTY_SO_YOU_CANNOT_ENTER);
            return false;
        }
        if (!parties.leadsParty(player)) {
            player.tell(MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);
            return false;
        }
        return true;
    }

    private void openTheNextRoom(WorldObject inside, Hall hall) {
        final Run run = hall.runs().of(inside);
        run.rooms++;
        if (run.rooms > ROOMS) {
            hall.runs().spawnGroup(inside, "twins").forEach(death::survive);
            return;
        }

        final List<Npc> room = hall.runs().spawnGroup(inside, "room" + run.rooms);
        run.room.add(room);
        room.stream().filter(npc -> npc.getId() == TUMOR).forEach(tumor -> {
            ai.pause(tumor);
            Health.setHp(tumor, tumor.getMaxHp() / 2.0);
        });
    }

    private void tumorFell(Npc tumor, Hall hall) {
        final Location place = tumor.getLocation();
        spawns.despawn(tumor);
        spawns.spawn(DESTROYED_TUMOR, place, tumor.getInstanceId());
        fell(tumor, hall);
    }

    private void fell(Npc npc, Hall hall) {
        if (hall.runs().of(npc).room.fell(npc)) {
            openTheNextRoom(npc, hall);
        }
    }

    private void drawHate(SkillSeen seen) {
        if (seen.skill().hasEffectType(EffectType.REBALANCE_HP, EffectType.HEAL)) {
            final int points = seen.skill().getEffectPoint();
            ai.hate(seen.npc(), seen.caster(), points > 0 ? HATE_FOR_A_POINT * points : HATE_WITHOUT_POINTS);
        }
    }

    private void strike(Attack blow, Hall hall) {
        final Npc twin = blow.npc();
        final Run run = hall.runs().of(twin);
        if (run.twinsAreDead || twin.isDead()) {
            return;
        }

        if (!run.fighting) {
            beginTheFight(twin, run, hall);
        } else if (twin.getCurrentHp() < LEAST_HP) {
            bringDown(twin, blow.player(), run, hall);
        }
    }

    private void beginTheFight(Npc twin, Run run, Hall hall) {
        run.fighting = true;
        Reentries.lockRunOf(twin);
        if (run.fight == null) {
            run.fight = hall.runs().timers(twin);
            run.fight.every(BETWEEN_TWO_LOOKS, () -> lookAtTheDistance(twin, hall));
        }
        run.fight.after(UNTIL_THE_GUARDS_COME, () -> callGuards(twin, run, hall));
    }

    private void bringDown(Npc twin, Player killer, Run run, Hall hall) {
        final Npc other = hall.otherThan(twin);
        if (!other.isDead()) {
            death.fall(twin);
            run.fight.after(UNTIL_IT_GETS_UP, () -> getUp(twin, run, hall));
            return;
        }

        run.twinsAreDead = true;
        run.fight.cancelAll();
        death.killFallen(other, killer);
        death.kill(twin, killer);
    }

    private void getUp(Npc twin, Run run, Hall hall) {
        final Npc other = hall.otherThan(twin);
        death.getUp(twin, other.getCurrentHp());
        casting.cast(twin, twin, ARISE);
        final Creature enemy = ai.enemyOf(other);
        if (enemy != null) {
            ai.attack(twin, enemy, HATE_OF_ONE_WHO_GETS_UP);
        }
        death.prevent(other);
        run.fight.after(SPARED, () -> death.allow(other));
    }

    private void lookAtTheDistance(Npc twin, Hall hall) {
        final boolean together = LocationUtil.checkIfInRange(TOGETHER, twin, hall.otherThan(twin), false);
        hall.twins(twin).forEach(together ? death::allow : death::prevent);
    }

    /** @param struck the twin that was struck first in this fight */
    private void callGuards(Npc struck, Run run, Hall hall) {
        if (hall.twins(struck).stream().noneMatch(Npc::isInCombat)) {
            run.fighting = false;
            return;
        }

        callGuard(struck, PLACE_OF_KLODEKUS);
        if (ClockBridge.random().nextInt(100) < CHANCE_OF_A_SECOND_GUARD) {
            callGuard(struck, PLACE_OF_KLANIKUS);
        }
        run.fight.after(UNTIL_THE_GUARDS_COME, () -> callGuards(struck, run, hall));
    }

    private void callGuard(Npc struck, Location place) {
        final int kind = GUARDS.get(ClockBridge.random().nextInt(GUARDS.size()));
        ai.hate(spawns.spawn(kind, place, struck.getInstanceId()), ai.enemyOf(struck), 1);
    }

    private void win(Npc twin, Hall hall) {
        final Run run = hall.runs().of(twin);
        if (!run.twinsAreDead || run.won) {
            return;
        }

        run.won = true;
        hall.runs()
                .spawnGroup(twin, "tepios")
                .forEach(tepios -> course.setPrize(tepios, hall.runs().age(twin)));
        for (Player member : hall.runs().members(twin)) {
            member.tell(TimerShown.builder()
                    .handle(member.getObjectId())
                    .gone(true)
                    .countsUp(true)
                    .build());
        }
        hall.runs().endIn(twin, TIME_TO_LEAVE);
        hall.runs().closeOnceEmpty(twin);
    }
}
