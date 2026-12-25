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
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.NPC.Quarry;

import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.QuestGuard;
import app.l2nx.highfive.hellbound.Hellbound;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.script.ZoneVisit;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.combat.Disposition;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * On the fifth level of Hellbound a slave of the quarry follows whoever offers to rescue it. At the dolmen it is free and leaves a gift; one
 * that is not there in time starves, unless it never got out of the quarry.
 *
 * @author DS, GKR
 */
@RequiredArgsConstructor
public final class Quarry implements Script {
    private static final int SLAVE = 32299;
    private static final int LEVEL_OF_THE_RESCUE = 5;
    private static final int DOLMEN = 40107;
    private static final int QUARRY = 40108;
    private static final int TRUST = 60;
    private static final int PICKAXE = 9136;
    private static final Duration STRENGTH = Duration.ofMinutes(15);
    private static final Duration FAREWELL = Duration.ofSeconds(1);

    /** At most the first that is drawn, each with its chance of {@link #ALWAYS}. */
    private static final List<Gift> GIFTS = List.of(
            new Gift(9628, 261),
            new Gift(9630, 175),
            new Gift(9629, 145),
            new Gift(1876, 6667),
            new Gift(1877, 1333),
            new Gift(1874, 2222));
    private static final int ALWAYS = 10_000;

    private final Death death;
    private final Drops drops;
    private final Hellbound hellbound;
    private final Movements movements;
    private final NpcAi ai;
    private final Scenes scenes;
    private final Spawns spawns;
    private final Speech speech;
    private final Timers timers;

    private final ScriptState<Escape> escapes = ScriptState.of(Escape.class, Escape::new);

    private record Gift(int itemId, int chance) {}

    private static final class Escape {
        private boolean hasBegun;
        private boolean isFree;
        private int rescuerHandle;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(SLAVE)
                .spawn(this::appear)
                .firstTalk(talk ->
                        talk.open(hellbound.level() == LEVEL_OF_THE_RESCUE ? "32299-01.htm" : "32299.htm"))
                .link("FollowMe", this::follow)
                .kill(kill -> ai.takeSide(kill.npc(), Disposition.PEACEFUL));
        List.of("32299.htm", "32299-01.htm", "32299-02.htm").forEach(on::requirePage);
        on.zone(DOLMEN).enter(this::arrive);
    }

    private void appear(Npc slave) {
        ai.takeSide(slave, Disposition.PEACEFUL);
        if (slave instanceof QuestGuard guard) {
            ai.standStill(guard);
        }
    }

    private void follow(Click click) {
        final Npc slave = click.npc();
        final Escape escape = escapes.of(slave);
        escape.rescuerHandle = click.player().getObjectId();
        movements.follow(slave, click.player());
        ai.aimAt(slave, click.player());
        ai.takeSide(slave, Disposition.ESCORT);
        scenes.arm(slave, PICKAXE);
        movements.walk(slave);
        if (!escape.hasBegun) {
            escape.hasBegun = true;
            timers.with(slave).after(STRENGTH, () -> giveUp(slave));
        }
        click.open("32299-02.htm");
    }

    private void giveUp(Npc slave) {
        if (slave.isDead()) {
            return;
        }
        if (ZoneManager.getInstance().getZoneById(QUARRY).isInsideZone(slave)) {
            escapes.of(slave).hasBegun = false;
            ai.aimAt(slave, null);
            movements.stay(slave);
            ai.takeSide(slave, Disposition.PEACEFUL);
            scenes.arm(slave, 0);
            movements.teleport(slave, slave.getSpawn());
        } else {
            speech.say(slave, NpcStringId.HUN_HUNGRY);
            death.kill(slave, slave);
        }
    }

    private void arrive(ZoneVisit visit) {
        if (!(visit.creature() instanceof Npc slave)
                || (slave.getId() != SLAVE)
                || slave.isDead()
                || (ai.intentionOf(slave) != Intention.FOLLOW)
                || (hellbound.level() != LEVEL_OF_THE_RESCUE)
                || escapes.of(slave).isFree) {
            return;
        }
        escapes.of(slave).isFree = true;
        speech.say(slave, NpcStringId.THANK_YOU_FOR_THE_RESCUE_IT_S_A_SMALL_GIFT);
        timers.with(slave).after(FAREWELL, () -> leave(slave));
    }

    private void leave(Npc slave) {
        if (slave.isDead()) {
            return;
        }
        final Player rescuer = World.getPlayer(escapes.of(slave).rescuerHandle);
        if (rescuer != null) {
            for (Gift gift : GIFTS) {
                if (ClockBridge.random().nextInt(ALWAYS) < gift.chance) {
                    drops.drop(slave, rescuer, gift.itemId, 1);
                    break;
                }
            }
        }
        hellbound.addTrust(TRUST);
        spawns.despawn(slave);
    }
}
