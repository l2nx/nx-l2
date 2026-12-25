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
package app.l2nx.highfive.scripts.ai.areas.SilentValley;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptEvent;
import app.l2nx.highfive.script.ScriptEvents;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Sight;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/**
 * Where a monster of the valley falls, guards with a chest of the ancient giants may appear. The chest curses whoever touches it, breaks
 * open after a while, and all the valley hates the cursed one.
 *
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class SilentValley implements Script {
    private static final int CHEST = 18693;
    private static final int GUARD = 18694;
    private static final int GUARD_OF_THE_CHEST = 18695;
    private static final int[] MONSTERS = {20965, 20966, 20967, 20968, 20969, 20970, 20971, 20972, 20973};
    private static final int SACK = 13799;

    private static final SkillHolder BETRAYAL = new SkillHolder(6033, 1);
    private static final SkillHolder BLAZE = new SkillHolder(4157, 10);

    /** Of a thousand. */
    private static final int CHANCE_OF_GUARDS = 2;

    private static final int CHANCE_TO_BREAK = 5;
    private static final int EARSHOT = 2_000;
    private static final Duration UNTIL_THE_CHEST = Duration.ofSeconds(10);
    private static final Duration LIFE_OF_THE_CHEST = Duration.ofMinutes(5);
    private static final Duration GUARDS_AFTER_THE_CHEST = Duration.ofMinutes(1);

    private final Casting casting;
    private final Death death;
    private final Drops drops;
    private final NpcAi ai;
    private final ScriptEvents events;
    private final Spawns spawns;
    private final Speech speech;
    private final Timers timers;

    private final ScriptState<Seal> seals = ScriptState.of(Seal.class, Seal::new);

    private static final class Seal {
        private boolean isTouched;
    }

    private record ChestBroke() implements ScriptEvent {}

    private record ChestVanished() implements ScriptEvent {}

    @Override
    public void register(ScriptRegistration on) {
        on.npc(MONSTERS).attack(this::answerASummon).sees(this::hateTheCursed).kill(this::mayBringGuards);
        on.npc(CHEST).spawn(this::awaitAThief).attack(this::touch);
        on.npc(GUARD, GUARD_OF_THE_CHEST)
                .attack(attack -> burn(attack.npc(), attack.player()))
                .sees(this::burnWhoComes)
                .hears(
                        ChestBroke.class,
                        heard -> timers.with(heard.npc()).after(GUARDS_AFTER_THE_CHEST, () -> vanish(heard.npc())))
                .hears(ChestVanished.class, heard -> vanish(heard.npc()));
        on.npc(GUARD_OF_THE_CHEST).spawn(this::bringTheChest);
    }

    private void answerASummon(Attack attack) {
        if (attack.bySummon()) {
            ai.attack(attack.npc(), attack.player());
        }
    }

    private void hateTheCursed(Sight sight) {
        if (sight.seen().isPlayable() && sight.seen().isAffectedBySkill(BETRAYAL.getSkillId())) {
            ai.attack(sight.npc(), sight.player());
        }
    }

    private void mayBringGuards(Kill kill) {
        if (ClockBridge.random().nextInt(1_000) >= CHANCE_OF_GUARDS) {
            return;
        }
        final Npc fallen = kill.npc();
        spawns.spawn(GUARD_OF_THE_CHEST, beside(fallen, 100, 0, 100));
        spawns.spawn(GUARD, beside(fallen, -100, 0, 100));
        spawns.spawn(GUARD, beside(fallen, 0, 100, 100));
        spawns.spawn(GUARD, beside(fallen, 0, -100, 100));
    }

    private void bringTheChest(Npc guard) {
        timers.with(guard).after(UNTIL_THE_CHEST, () -> {
            if (!guard.isDead()) {
                spawns.spawn(CHEST, beside(guard, -100, 0, -100));
            }
        });
    }

    private static Location beside(Npc npc, int x, int y, int z) {
        return new Location(npc.getX() + x, npc.getY() + y, npc.getZ() + z);
    }

    private void awaitAThief(Npc chest) {
        death.prevent(chest);
        timers.with(chest).after(LIFE_OF_THE_CHEST, () -> {
            if (!chest.isDead()) {
                events.send(chest, EARSHOT, new ChestVanished());
                death.kill(chest, null);
            }
        });
    }

    private void touch(Attack attack) {
        final Npc chest = attack.npc();
        if (chest.isDead()) {
            return;
        }
        final Seal seal = seals.of(chest);
        if (!attack.bySummon() && !seal.isTouched) {
            seal.isTouched = true;
            speech.say(chest, NpcStringId.YOU_WILL_BE_CURSED_FOR_SEEKING_THE_TREASURE);
            casting.cast(chest, attack.player(), BETRAYAL);
        } else if (attack.bySummon() || (ClockBridge.random().nextInt(100) < CHANCE_TO_BREAK)) {
            drops.drop(chest, attack.player(), SACK, 1);
            events.send(chest, EARSHOT, new ChestBroke());
            death.kill(chest, null);
        }
    }

    private void burnWhoComes(Sight sight) {
        if (sight.seen().isPlayable()) {
            burn(sight.npc(), sight.player());
        }
    }

    private void burn(Npc guard, Player player) {
        casting.cast(guard, player, BLAZE);
        ai.attack(guard, player);
    }

    private void vanish(Npc guard) {
        if (!guard.isDead()) {
            death.kill(guard, null);
        }
    }
}
