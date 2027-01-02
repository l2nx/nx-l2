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
package app.l2nx.highfive.scripts.ai.bosses.QueenAnt;

import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.type.BossZone;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.message.view.SoundPlayedAt;
import app.l2nx.highfive.raidboss.BossStatus;
import app.l2nx.highfive.raidboss.GrandBosses;
import app.l2nx.highfive.raidboss.RaidBossSettings;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Approach;
import app.l2nx.highfive.script.CallForHelp;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import app.l2nx.highfive.util.LocationUtil;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.time.Instant;
import java.util.random.RandomGenerator;
import lombok.RequiredArgsConstructor;

/**
 * Queen Ant lies in her nest among nurses and court guards. The nurses heal her larva before they heal her: whoever wounds
 * the larva, which nothing kills, keeps them busy.
 *
 * @author BazookaRpm
 */
@RequiredArgsConstructor
public final class QueenAnt implements Script {
    private static final int QUEEN = 29001;
    private static final int LARVA = 29002;
    private static final int NURSE = 29003;
    private static final int GUARD = 29004;
    private static final int COURT_GUARD = 29005;
    private static final int[] COLONY = {QUEEN, LARVA, NURSE, GUARD, COURT_GUARD};

    private static final int NEST = 12012;
    private static final Location QUEEN_PLACE = new Location(-21610, 181594, -5734);
    private static final Location LARVA_PLACE = new Location(-21600, 179482, -5846);
    /** Where whoever waited in the nest is taken when she comes. */
    private static final Location FIRST_WAY_OUT = new Location(-19480, 187344, -5600);

    private static final Location SECOND_WAY_OUT = new Location(-17928, 180912, -5520);
    private static final Location THIRD_WAY_OUT = new Location(-23808, 182368, -5600);

    private static final Duration NURSES_LOOK = Duration.ofSeconds(1);
    private static final Duration LOOKS_WHERE_SHE_IS = Duration.ofSeconds(5);
    private static final Duration MOVES = Duration.ofSeconds(10);
    private static final int COURT_GUARD_SECONDS = 280;
    private static final int COURT_GUARD_SECONDS_BY_CHANCE = 40;

    private static final SkillHolder HEAL = new SkillHolder(4020, 1);
    private static final SkillHolder HEAL_OF_THE_LARVA = new SkillHolder(4024, 1);
    private static final int FARTHEST_FROM_THE_QUEEN = 500;
    private static final int BESIDE_THE_QUEEN = 300;
    private static final int CURSED_ABOVE_HER_LEVEL = 8;
    private static final int LOOK_OF_THE_CURSE_MILLIS = 300;

    private final GrandBosses bosses;
    private final Timers timers;
    private final Spawns spawns;
    private final Movements movements;
    private final NpcAi ai;
    private final Casting casting;
    private final Death death;

    private final ScriptState<Reign> reigns = ScriptState.of(Reign.class, Reign::new);

    private static final class Reign {
        private int larvaHandle;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(COLONY).aggroRange(this::curseTheStrong);
        on.npc(NURSE).spawn(ai::pause).calledForHelp(this::healTheCaller);
        on.npc(QUEEN).died(this::died);
        on.whenLoaded(this::restore);
    }

    private void restore() {
        if (bosses.status(QUEEN) == BossStatus.ALIVE) {
            final Location stored = bosses.storedPlace(QUEEN);
            begin(bosses.restore(QUEEN, nest().isInsideZone(stored) ? stored : QUEEN_PLACE));
        } else {
            bosses.returnAt(QUEEN, bosses.storedReturn(QUEEN), this::comeBack);
        }
    }

    private void comeBack() {
        final Npc queen = bosses.spawn(QUEEN, QUEEN_PLACE);
        bosses.setStatus(QUEEN, BossStatus.ALIVE);
        begin(queen);
    }

    private void begin(Npc queen) {
        final RandomGenerator random = ClockBridge.random();
        movements.sendAway(
                nest(),
                random.nextInt(100) < 33 ? FIRST_WAY_OUT : random.nextBoolean() ? SECOND_WAY_OUT : THIRD_WAY_OUT);
        spawns.bringBackAfter(
                queen,
                COURT_GUARD,
                () -> Duration.ofSeconds(
                        COURT_GUARD_SECONDS + ClockBridge.random().nextInt(COURT_GUARD_SECONDS_BY_CHANCE)));

        final Npc larva = spawns.spawn(
                LARVA, new Location(LARVA_PLACE.getX(), LARVA_PLACE.getY(), LARVA_PLACE.getZ(), random.nextInt(360)));
        movements.immobilize(larva);
        death.survive(larva);
        spawns.joinRaid(larva);
        reigns.of(queen).larvaHandle = larva.getObjectId();

        final TimerScope reign = timers.with(queen, larva);
        reign.every(MOVES, () -> move(queen));
        reign.every(NURSES_LOOK, () -> nurse(queen, larva));
        reign.every(LOOKS_WHERE_SHE_IS, () -> stayInTheNest(queen));
        Replication.emit(queen, SoundPlayedAt.from(queen, "BS01_A"));
    }

    private static void move(Npc queen) {
        final RandomGenerator random = ClockBridge.random();
        if (random.nextInt(3) == 0) {
            Replication.emit(queen, GestureShown.of(queen, random.nextBoolean() ? 3 : 4));
        }
    }

    private void nurse(Npc queen, Npc larva) {
        final boolean larvaIsWounded = isWounded(larva);
        final boolean queenIsWounded = isWounded(queen);
        for (Npc nurse : spawns.minionsOf(queen)) {
            if ((nurse.getId() != NURSE) || nurse.isDead() || nurse.isCastingNow()) {
                continue;
            }
            if (larvaIsWounded) {
                healUnlessOnTheWay(nurse, larva, ClockBridge.random().nextBoolean() ? HEAL : HEAL_OF_THE_LARVA);
            } else if (queenIsWounded) {
                healUnlessOnTheWay(nurse, queen, HEAL);
            } else {
                stayBeside(queen, nurse);
            }
        }
    }

    private void stayBeside(Npc queen, Npc nurse) {
        final Intention intention = ai.intentionOf(nurse);
        if (((intention == Intention.ACTIVE) || (intention == Intention.IDLE))
                && !LocationUtil.checkIfInRange(FARTHEST_FROM_THE_QUEEN, nurse, queen, false)) {
            movements.runTo(nurse, movements.reachable(nurse, queen.getX() + aside(), queen.getY() + aside()));
        }
    }

    private static int aside() {
        return ClockBridge.random().nextInt(-BESIDE_THE_QUEEN, BESIDE_THE_QUEEN + 1);
    }

    private void healUnlessOnTheWay(Npc nurse, Npc wounded, SkillHolder heal) {
        if ((nurse.getTarget() != wounded) || (ai.intentionOf(nurse) != Intention.CAST)) {
            ai.help(nurse, wounded, heal);
        }
    }

    private static boolean isWounded(Npc npc) {
        return npc.getCurrentHp() < npc.getMaxHp();
    }

    private void stayInTheNest(Npc queen) {
        if (!queen.isDead() && !nest().isInsideZone(queen)) {
            ai.forgetHate(queen);
            movements.moveTo(queen, QUEEN_PLACE);
        }
    }

    private void healTheCaller(CallForHelp call) {
        final Npc nurse = call.npc();
        if (!nurse.isCastingNow() && (ai.intentionOf(nurse) != Intention.CAST) && isWounded(call.caller())) {
            ai.help(nurse, call.caller(), HEAL);
        }
    }

    /** Whoever is too strong for this fight is silenced or paralysed one time in four, and nobody attacks them. */
    private void curseTheStrong(Approach approach) {
        final Npc ant = approach.npc();
        final Player player = approach.player();
        final Playable strong = approach.comer();
        if ((player.isGM() && player.isInvisible())
                || (strong == null)
                || GameSettings.RAID_BOSS_SUPPORT.get().withoutCurse()
                || ((strong.getLevel() - ant.getLevel()) <= CURSED_ABOVE_HER_LEVEL)) {
            return;
        }

        final boolean casts = !approach.bySummon() && player.isMageClass();
        if (!(casts ? strong.isMuted() : strong.isParalyzed())
                && (ClockBridge.random().nextInt(4) == 0)) {
            curse(ant, strong, casts ? CommonSkill.RAID_CURSE : CommonSkill.RAID_CURSE2);
        }
        ai.forgive(ant, strong);
    }

    private void curse(Npc ant, Playable strong, CommonSkill curse) {
        Replication.emit(
                ant,
                SkillAnimationPlayed.of(
                        ant, strong, curse.getSkill().getId(), curse.getSkill().getLevel(), LOOK_OF_THE_CURSE_MILLIS));
        casting.strike(ant, strong, new SkillHolder(curse.getSkill()));
    }

    /** Whoever killed her. */
    private void died(Npc queen) {
        // One that a game master has put up ends no fight.
        if (queen != bosses.find(QUEEN)) {
            return;
        }

        Replication.emit(queen, SoundPlayedAt.from(queen, "BS02_D"));
        if (World.findObject(reigns.of(queen).larvaHandle) instanceof Npc larva) {
            spawns.despawn(larva);
        }

        final RaidBossSettings.QueenAnt settings = GameSettings.RAID_BOSS.get().queenAnt();
        final long chance = settings.respawnSpread().toMillis();
        final Instant comesBack = Instant.ofEpochMilli(ClockBridge.wallMillis())
                .plus(settings.respawn())
                .plusMillis(ClockBridge.random().nextLong(-chance, chance + 1));
        bosses.died(QUEEN, comesBack, this::comeBack);
    }

    private static BossZone nest() {
        return ZoneManager.getInstance().getZoneById(NEST, BossZone.class);
    }
}
