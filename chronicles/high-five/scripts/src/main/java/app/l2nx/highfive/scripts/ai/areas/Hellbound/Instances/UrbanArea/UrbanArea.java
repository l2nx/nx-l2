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
package app.l2nx.highfive.scripts.ai.areas.Hellbound.Instances.UrbanArea;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.QuestGuard;
import app.l2nx.highfive.hellbound.Hellbound;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.reflection.EntryOutcome;
import app.l2nx.highfive.reflection.EntryRule;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.util.LocationUtil;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Disposition;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;

/**
 * The town before the Steel Citadel: a party frees the natives who stand there in stone, and whatever makes noise may call Amaskari. The
 * tombstone opens the way into the citadel for the key of the keymaster.
 *
 * @author GKR
 */
public final class UrbanArea implements Script {
    private static final int TEMPLATE_ID = 2;
    private static final int TOMBSTONE = 32343;
    private static final int KANAF = 32346;
    private static final int KEYMASTER = 22361;
    private static final int AMASKARI = 22449;
    private static final int PRISONER = 32358;
    private static final int TOWN_GUARD = 22359;
    private static final int KEY = 9714;
    private static final SkillHolder STONE = new SkillHolder(4616, 1);

    private static final Location ENTRANCE = new Location(14117, 255434, -2016);
    private static final Location BEFORE_THE_CITADEL = new Location(16262, 283651, -9700);

    private static final int LEAST_LEVEL_OF_THE_ISLAND = 10;
    private static final int LEAST_LEVEL = 78;
    private static final int NEAR_THE_LEADER = 1000;
    private static final int NEAR_THE_TOMBSTONE = 300;

    /** Three seconds before the last stone would fall off. */
    private static final Duration BETWEEN_TWO_STONES = Duration.ofSeconds(357);

    private static final int TRUST_FOR_A_PRISONER = 10;
    private static final Duration UNTIL_A_PRISONER_HAS_ESCAPED = Duration.ofSeconds(3);

    /** In a thousand. */
    private static final int CHANCE_OF_AMASKARI = 25;

    private static final int AROUND_A_GUARD = 1000;
    private static final int THE_WHOLE_TOWN = 5000;
    private static final Duration UNTIL_AMASKARI_COMES = Duration.ofSeconds(25);

    private static final Duration TIME_TO_LEAVE = Duration.ofMinutes(5);
    private static final Duration UNTIL_THE_WAY_OPENS = Duration.ofSeconds(285);

    private final Hellbound hellbound;
    private final Parties parties;
    private final Items items;
    private final Timers timers;
    private final Spawns spawns;
    private final Movements movements;
    private final NpcAi ai;
    private final Casting casting;
    private final Speech speech;
    private final ReflectionScope<Run> town;
    private final ScriptState<Prisoner> prisoners = ScriptState.of(Prisoner.class, Prisoner::new);
    private final ScriptState<Alarm> alarms = ScriptState.of(Alarm.class, Alarm::new);

    private static final class Run {
        private boolean isAmaskariDead;
        private boolean isTheKeyUsed;
        private TimerScope call;
    }

    private static final class Prisoner {
        private TimerScope stones;
    }

    private static final class Alarm {
        private boolean raised;
    }

    UrbanArea(
            Reflections reflections,
            Hellbound hellbound,
            Parties parties,
            Items items,
            Timers timers,
            Spawns spawns,
            Movements movements,
            NpcAi ai,
            Casting casting,
            Speech speech) {
        town = reflections.of(TEMPLATE_ID, Run.class, Run::new);
        this.hellbound = hellbound;
        this.parties = parties;
        this.items = items;
        this.timers = timers;
        this.spawns = spawns;
        this.movements = movements;
        this.ai = ai;
        this.casting = casting;
        this.speech = speech;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(KANAF).talk(this::leadIn);
        town.npc(on, PRISONER)
                .spawn(this::turnToStone)
                .firstTalk(talk -> talk.open(isStone(talk.npc()) ? "32358-01.htm" : "32358-02.htm"))
                .link("break_chains", this::free);
        town.npc(on, TOWN_GUARD)
                .aggroRange(approach -> notice(approach.npc()))
                .attack(blow -> cryOut(blow.npc(), NpcStringId.INVADER, AROUND_A_GUARD));
        town.npc(on, KEYMASTER)
                .attack(blow -> cryOut(
                        blow.npc(),
                        NpcStringId.YOU_HAVE_DONE_WELL_IN_FINDING_ME_BUT_I_CANNOT_JUST_HAND_YOU_THE_KEY,
                        THE_WHOLE_TOWN));
        town.npc(on, AMASKARI).kill(kill -> town.of(kill.npc()).isAmaskariDead = true);
        town.npc(on, TOMBSTONE).talk(this::useTheKey);
    }

    /** The first two are asked of who comes back, too. */
    private void leadIn(Talk talk) {
        final Player player = talk.player();
        if (!player.isGM()) {
            if (player.getParty() == null) {
                talk.open("32346-party.htm");
                return;
            }
            if (hellbound.level() < LEAST_LEVEL_OF_THE_ISLAND) {
                talk.open("32346-lvl.htm");
                return;
            }
        }

        final EntryOutcome outcome = town.enterTogether(
                player,
                parties.partyOf(player),
                ENTRANCE,
                _ -> mayBegin(talk),
                EntryRule.fromLevel(LEAST_LEVEL),
                EntryRule.near(NEAR_THE_LEADER));
        if (outcome == EntryOutcome.NEW) {
            town.spawnGroupInTurn(player.getInstanceId(), "garrison", _ -> {});
        }
    }

    private boolean mayBegin(Talk talk) {
        final Player player = talk.player();
        if (player.isGM() || parties.leadsParty(player)) {
            return true;
        }
        talk.open("32346-leader.htm");
        return false;
    }

    private void turnToStone(Npc prisoner) {
        if (prisoner instanceof QuestGuard guard) {
            ai.standStill(guard);
        }
        ai.takeSide(prisoner, Disposition.PEACEFUL);
        casting.strike(prisoner, prisoner, STONE);
        final TimerScope stones = timers.with(prisoner);
        prisoners.of(prisoner).stones = stones;
        stones.every(BETWEEN_TWO_STONES, () -> {
            if (!town.of(prisoner).isAmaskariDead) {
                casting.strike(prisoner, prisoner, STONE);
            }
        });
    }

    private boolean isStone(Npc prisoner) {
        return casting.levelOn(prisoner, STONE.getSkillId()) > 0;
    }

    private void free(Click click) {
        final Npc prisoner = click.npc();
        final boolean needsHelp = isStone(prisoner) && !town.of(prisoner).isAmaskariDead;
        prisoners.of(prisoner).stones.cancelAll();
        casting.end(prisoner, STONE);
        timers.with(prisoner).after(UNTIL_A_PRISONER_HAS_ESCAPED, () -> spawns.despawn(prisoner));
        speech.say(prisoner, NpcStringId.THANK_YOU_FOR_SAVING_ME);
        if (!needsHelp) {
            speech.say(prisoner, NpcStringId.NOW_I_CAN_ESCAPE_ON_MY_OWN);
            return;
        }

        speech.say(prisoner, NpcStringId.GUARDS_ARE_COMING_RUN);
        hellbound.addTrust(TRUST_FOR_A_PRISONER);
        mayCallAmaskari(prisoner, THE_WHOLE_TOWN);
    }

    private void notice(Npc guard) {
        final Alarm alarm = alarms.of(guard);
        if (!alarm.raised) {
            alarm.raised = true;
            speech.say(guard, NpcStringId.INVADER);
            mayCallAmaskari(guard, AROUND_A_GUARD);
        }
    }

    private void cryOut(Npc npc, NpcStringId line, int range) {
        final Alarm alarm = alarms.of(npc);
        if (!alarm.raised && !town.of(npc).isAmaskariDead) {
            alarm.raised = true;
            speech.sayWithin(npc, range, line);
            mayCallAmaskari(npc, range);
        }
    }

    private void mayCallAmaskari(Npc caller, int range) {
        final Npc amaskari = town.find(caller, AMASKARI);
        if ((amaskari == null)
                || amaskari.isDead()
                || (ClockBridge.random().nextInt(1000) >= CHANCE_OF_AMASKARI)
                || !LocationUtil.checkIfInRange(range, caller, amaskari, false)) {
            return;
        }

        final Run run = town.of(caller);
        if (run.call != null) {
            run.call.cancelAll();
        }
        run.call = town.timers(caller);
        run.call.after(UNTIL_AMASKARI_COMES, () -> bringAmaskari(amaskari, caller));
    }

    /** To the place of a freed prisoner, too, who has vanished by then. */
    private void bringAmaskari(Npc amaskari, Npc caller) {
        if (!caller.isDead() && !amaskari.isDead()) {
            movements.teleport(amaskari, caller.getLocation());
            speech.say(amaskari, NpcStringId.I_LL_MAKE_YOU_FEEL_SUFFERING_LIKE_A_FLAME_THAT_IS_NEVER_EXTINGUISHED);
        }
    }

    private void useTheKey(Talk talk) {
        final Player player = talk.player();
        final Npc tombstone = talk.npc();
        final Run run = town.of(tombstone);
        if (player.getParty() == null) {
            talk.open("32343-02.htm");
        } else if (run.isTheKeyUsed) {
            talk.open("32343-02c.htm");
        } else if (!items.has(player, KEY)) {
            talk.open("32343-02a.htm");
        } else if (!areNear(tombstone, player)) {
            talk.open("32343-02b.htm");
        } else {
            run.isTheKeyUsed = true;
            items.take(player, KEY, 1);
            town.endIn(tombstone, TIME_TO_LEAVE);
            town.closeOnceEmpty(tombstone);
            town.timers(tombstone).after(UNTIL_THE_WAY_OPENS, () -> leadOn(tombstone));
            talk.open("32343-02d.htm");
        }
    }

    private boolean areNear(Npc tombstone, Player player) {
        return parties.partyOf(player).stream()
                .allMatch(member -> LocationUtil.checkIfInRange(NEAR_THE_TOMBSTONE, tombstone, member, true));
    }

    /** The dead stay until the instance ends, which puts everybody out who is left. */
    private void leadOn(Npc inside) {
        for (Player member : town.members(inside)) {
            if ((member.getInstanceId() == inside.getInstanceId()) && !member.isDead()) {
                town.release(inside, member);
                movements.teleportNear(member, BEFORE_THE_CITADEL);
            }
        }
    }
}
