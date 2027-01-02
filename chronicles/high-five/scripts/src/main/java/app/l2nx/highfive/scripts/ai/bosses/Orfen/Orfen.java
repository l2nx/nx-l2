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
package app.l2nx.highfive.scripts.ai.bosses.Orfen;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.view.SoundPlayedAt;
import app.l2nx.highfive.raidboss.BossStatus;
import app.l2nx.highfive.raidboss.GrandBosses;
import app.l2nx.highfive.raidboss.RaidBossSettings;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.CallForHelp;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.SkillSeen;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Orfen roams three places, flees to her nest when she has lost half of her life, and leaves it when she is healed.
 *
 * @author BazookaRpm
 */
@RequiredArgsConstructor
public final class Orfen implements Script {
    private static final int ORFEN = 29014;
    private static final int RAIKEL_LEOS = 29016;
    private static final int RIBA_IREN = 29018;
    private static final int LAIR = 12013;

    private static final Location NEST = new Location(43728, 17220, -4342);
    private static final Location FIRST_PLACE = new Location(55024, 17368, -5412);
    private static final Location SECOND_PLACE = new Location(53504, 21248, -5486);
    private static final Location THIRD_PLACE = new Location(53248, 24576, -5262);
    private static final List<Location> PLACES = List.of(FIRST_PLACE, SECOND_PLACE, THIRD_PLACE);

    private static final Duration BETWEEN_TWO_LOOKS = Duration.ofSeconds(10);
    private static final int GUARDS_STAY_WITHIN = 3000;
    private static final int SEES_WITHIN = 1000;
    private static final int LETS_BE_WITHIN = 300;
    private static final double FLEES_BELOW = 0.5;
    private static final double LEAVES_THE_NEST_ABOVE = 0.95;

    private static final SkillHolder PARALYSIS = new SkillHolder(4064, 1);
    private static final SkillHolder BLOW = new SkillHolder(4067, 4);
    private static final SkillHolder HEAL = new SkillHolder(4516, 1);

    private static final List<NpcStringId> THREATS = List.of(
            NpcStringId.S1_STOP_KIDDING_YOURSELF_ABOUT_YOUR_OWN_POWERLESSNESS,
            NpcStringId.S1_I_LL_MAKE_YOU_FEEL_WHAT_TRUE_FEAR_IS,
            NpcStringId.YOU_RE_REALLY_STUPID_TO_HAVE_CHALLENGED_ME_S1_GET_READY,
            NpcStringId.S1_DO_YOU_THINK_THAT_S_GOING_TO_WORK);
    /** The last one she says to who casts only. */
    private static final int THREATS_FOR_A_BLOW = 3;

    private final GrandBosses bosses;
    private final Timers timers;
    private final Spawns spawns;
    private final NpcAi ai;
    private final Movements movements;
    private final Casting casting;
    private final Speech speech;

    private final ScriptState<Flight> flights = ScriptState.of(Flight.class, Flight::new);

    private static final class Flight {
        private boolean toTheNest;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(ORFEN).attack(this::struck).skillSeen(this::skillSeen).died(this::died);
        on.npc(RIBA_IREN).attack(this::healWhenWeak).calledForHelp(this::healTheCaller);
        on.npc(RAIKEL_LEOS).calledForHelp(this::strikeBack);
        on.whenLoaded(this::restore);
    }

    private void restore() {
        if (bosses.status(ORFEN) == BossStatus.ALIVE) {
            prepare(bosses.restore(ORFEN, bosses.storedPlace(ORFEN)));
        } else {
            bosses.returnAt(ORFEN, bosses.storedReturn(ORFEN), this::comeBack);
        }
    }

    private void comeBack() {
        final int roll = roll(10);
        final Npc orfen = bosses.spawn(ORFEN, roll < 4 ? FIRST_PLACE : roll < 7 ? SECOND_PLACE : THIRD_PLACE);
        bosses.setStatus(ORFEN, BossStatus.ALIVE);
        prepare(orfen);
    }

    private void prepare(Npc orfen) {
        Replication.emit(orfen, SoundPlayedAt.from(orfen, "BS01_A"));
        timers.with(orfen).every(BETWEEN_TWO_LOOKS, () -> lookAround(orfen));
    }

    private void lookAround(Npc orfen) {
        if (orfen.isDead()) {
            return;
        }
        final Flight flight = flights.of(orfen);
        final boolean inTheNest = ZoneManager.getInstance().getZoneById(LAIR).isInsideZone(orfen);
        if (flight.toTheNest ? orfen.getCurrentHp() > (orfen.getMaxHp() * LEAVES_THE_NEST_ABOVE) : !inTheNest) {
            goTo(orfen, PLACES.get(roll(PLACES.size())));
            flight.toTheNest = false;
        } else if (flight.toTheNest && !inTheNest) {
            goTo(orfen, NEST);
        }
        bringTheGuards(orfen);
    }

    private void goTo(Npc orfen, Location place) {
        ai.forgetHate(orfen);
        movements.stay(orfen);
        spawns.moveSpawnPoint(orfen, place);
        movements.teleport(orfen, place);
    }

    private void bringTheGuards(Npc orfen) {
        for (Npc guard : spawns.minionsOf(orfen)) {
            if (!orfen.isInsideRadius2D(guard, GUARDS_STAY_WITHIN)) {
                movements.teleport(guard, orfen.getLocation());
                ai.forgetHate(guard);
            }
        }
    }

    private void struck(Attack attack) {
        final Npc orfen = attack.npc();
        if (orfen.isDead()) {
            return;
        }
        if (!flights.of(orfen).toTheNest && isBelow(attack, FLEES_BELOW)) {
            flights.of(orfen).toTheNest = true;
            goTo(orfen, NEST);
        } else if (orfen.isInsideRadius2D(attack.player(), SEES_WITHIN)
                && !orfen.isInsideRadius2D(attack.player(), LETS_BE_WITHIN)
                && (roll(10) == 0)) {
            seize(orfen, attack.player(), attack.player(), THREATS_FOR_A_BLOW);
        }
    }

    private static boolean isBelow(Attack attack, double partOfLife) {
        final Npc npc = attack.npc();
        return (npc.getCurrentHp() - attack.damage()) < (npc.getMaxHp() * partOfLife);
    }

    private void skillSeen(SkillSeen seen) {
        final Npc orfen = seen.npc();
        if (!orfen.isDead()
                && (seen.skill().getEffectPoint() > 0)
                && (roll(5) == 0)
                && orfen.isInsideRadius2D(seen.attacker(), SEES_WITHIN)) {
            seize(orfen, seen.attacker(), seen.caster(), THREATS.size());
        }
    }

    /** She pulls the victim to herself and paralyses it. */
    private void seize(Npc orfen, Playable victim, Player challenger, int threats) {
        speech.say(orfen, THREATS.get(roll(threats)), challenger.getName());
        movements.teleport(victim, orfen.getLocation());
        casting.cast(orfen, victim, PARALYSIS);
    }

    private void strikeBack(CallForHelp call) {
        if (!call.npc().isCastingNow() && (roll(20) == 0)) {
            casting.cast(call.npc(), call.player(), BLOW);
        }
    }

    private void healTheCaller(CallForHelp call) {
        final Npc healer = call.npc();
        final Npc caller = call.caller();
        if (healer.isCastingNow()
                || (caller.getId() == RIBA_IREN)
                || (caller.getCurrentHp() >= (caller.getMaxHp() / 2.0))) {
            return;
        }
        if (roll(10) < (caller.getId() == ORFEN ? 9 : 1)) {
            movements.stay(healer);
            casting.cast(healer, caller, HEAL);
        }
    }

    private void healWhenWeak(Attack attack) {
        final Npc healer = attack.npc();
        if (!healer.isDead() && !healer.isCastingNow() && isBelow(attack, FLEES_BELOW)) {
            casting.cast(healer, attack.player(), HEAL);
        }
    }

    /** Whoever killed her. */
    private void died(Npc orfen) {
        // One that a game master has put up ends no fight.
        if (orfen != bosses.find(ORFEN)) {
            return;
        }

        Replication.emit(orfen, SoundPlayedAt.from(orfen, "BS02_D"));
        final RaidBossSettings.Orfen settings = GameSettings.RAID_BOSS.get().orfen();
        final long chance = settings.respawnSpread().toMillis();
        final Instant comesBack = Instant.ofEpochMilli(ClockBridge.wallMillis())
                .plus(settings.respawn())
                .plusMillis(ClockBridge.random().nextLong(-chance, chance + 1));
        bosses.died(ORFEN, comesBack, this::comeBack);
    }

    private static int roll(int bound) {
        return ClockBridge.random().nextInt(bound);
    }
}
