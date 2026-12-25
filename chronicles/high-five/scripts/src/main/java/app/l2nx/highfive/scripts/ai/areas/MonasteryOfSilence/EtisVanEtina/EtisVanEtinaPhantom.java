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
package app.l2nx.highfive.scripts.ai.areas.MonasteryOfSilence.EtisVanEtina;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.script.Cast;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptEvent;
import app.l2nx.highfive.script.ScriptEvents;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * A phantom of Etis van Etina turns whom he fights to stone and attacks. The false one blows itself up beside its enemy, and goes with the
 * real one.
 *
 * @author Altur
 */
@RequiredArgsConstructor
public final class EtisVanEtinaPhantom implements Script {
    private static final int REAL = 18950;
    private static final int FALSE = 18951;
    private static final SkillHolder PETRIFY = new SkillHolder(6735, 1);
    private static final SkillHolder SELF_DESTRUCTION = new SkillHolder(6708, 1);
    private static final int SELF_DESTRUCTION_OF_THE_REAL_ONE = 6707;

    private static final Duration UNTIL_IT_PETRIFIES = Duration.ofSeconds(1);
    private static final Duration UNTIL_IT_ATTACKS = Duration.ofMillis(6_500);
    private static final Duration BETWEEN_THOUGHTS = Duration.ofMillis(500);
    private static final int SIGHT = 1_500;
    private static final int BLAST = 100;

    private final Casting casting;
    private final Death death;
    private final Neighbours neighbours;
    private final NpcAi ai;
    private final ScriptEvents events;
    private final Spawns spawns;
    private final Timers timers;

    /** The real phantom is dead. */
    record PhantomFell() implements ScriptEvent {}

    @Override
    public void register(ScriptRegistration on) {
        on.npc(REAL, FALSE)
                .spawn(this::appear)
                .castFinished(this::die)
                .hears(EtisVanEtina.EtisFell.class, heard -> spawns.despawn(heard.npc()));
        on.npc(REAL).kill(kill -> events.send(kill.npc(), EtisVanEtina.EARSHOT, new PhantomFell()));
        on.npc(FALSE).hears(PhantomFell.class, heard -> spawns.despawn(heard.npc()));
    }

    private void appear(Npc phantom) {
        final Player enemy = enemyFor(phantom);
        if (enemy != null) {
            ai.hate(phantom, enemy);
            ai.aimAt(phantom, enemy);
        }
        final TimerScope life = timers.with(phantom);
        life.after(UNTIL_IT_PETRIFIES, () -> {
            if (!phantom.isDead() && !phantom.isCastingNow()) {
                casting.cast(phantom, PETRIFY);
            }
        });
        life.after(UNTIL_IT_ATTACKS, () -> attack(phantom));
        if (phantom.getId() == FALSE) {
            life.every(UNTIL_IT_ATTACKS.plus(BETWEEN_THOUGHTS), BETWEEN_THOUGHTS, () -> blowUp(phantom));
        }
    }

    /** Whom Etis fights, else somebody near. */
    private Player enemyFor(Npc phantom) {
        for (Npc etis : neighbours.of(phantom, SIGHT, EtisVanEtina.ETIS)) {
            if ((etis.getTarget() instanceof Player player) && !player.isDead()) {
                return player;
            }
        }
        return somebodyNear(phantom, SIGHT);
    }

    /** @return {@code null} when nobody is there */
    private Player somebodyNear(Npc phantom, int radius) {
        final List<Player> seen = new ArrayList<>();
        neighbours.forEach(phantom, radius, Player.class, player -> {
            if (!player.isDead() && !player.isInvisible()) {
                seen.add(player);
            }
        });
        return seen.isEmpty() ? null : seen.getFirst();
    }

    private void attack(Npc phantom) {
        final Creature enemy = phantom.isDead() ? null : ai.enemyOf(phantom);
        if ((enemy != null) && !enemy.isDead()) {
            ai.attack(phantom, enemy, 0);
        }
    }

    private void blowUp(Npc phantom) {
        if (phantom.isDead()) {
            return;
        }
        Player enemy = (phantom.getTarget() instanceof Player player) && !player.isDead() ? player : null;
        if (enemy == null) {
            enemy = somebodyNear(phantom, BLAST);
            if (enemy == null) {
                return;
            }
            ai.aimAt(phantom, enemy);
        }
        if ((phantom.calculateDistance3D(enemy) <= BLAST) && !phantom.isCastingNow()) {
            casting.cast(phantom, SELF_DESTRUCTION);
        }
    }

    private void die(Cast cast) {
        final int skillId = cast.skill().getId();
        if (!cast.npc().isDead()
                && ((skillId == SELF_DESTRUCTION.getSkillId()) || (skillId == SELF_DESTRUCTION_OF_THE_REAL_ONE))) {
            death.kill(cast.npc(), null);
        }
    }
}
