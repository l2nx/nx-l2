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
package app.l2nx.highfive.scripts.ai.bosses.Anais;

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Anais lights the next of his four furnaces with each quarter of his health, the first one with the first blow. A ward of the
 * grail comes out of the fire, hunts whom he fights, and goes with the fire.
 *
 * @author nonom
 */
@RequiredArgsConstructor
public final class Anais implements Script {
    private static final int ANAIS = 25701;
    private static final int FURNACE = 18915;
    private static final int WARD = 18929;
    private static final SkillHolder BLAST = new SkillHolder(6326, 1);

    private static final int HALL = 3_000;
    private static final int BURNING = 1;
    private static final int BURNT_OUT = 2;

    private static final Duration UNTIL_THE_WARD = Duration.ofSeconds(3);
    private static final Duration FIRE_LASTS = Duration.ofSeconds(20);
    private static final Duration LOOKS_FOR_THE_VICTIM = Duration.ofSeconds(1);
    private static final int BLAST_REACH = 100;
    private static final int GIVES_UP_BEYOND = 2_000;

    private final Timers timers;
    private final Spawns spawns;
    private final NpcAi ai;
    private final Casting casting;
    private final Death death;
    private final Scenes scenes;
    private final Neighbours neighbours;

    private final ScriptState<Fight> fights = ScriptState.of(Fight.class, Fight::new);
    private final ScriptState<Fire> fires = ScriptState.of(Fire.class, Fire::new);

    private static final class Fight {
        private int lit;
        private TimerScope lighting;
    }

    /** What a ward has come out of, and for whom. */
    private static final class Fire {
        private int furnace;
        /** 0 when Anais fought no player. */
        private int victim;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(ANAIS).attack(this::struck);
        on.npc(WARD).died(this::burnOut);
    }

    private void struck(Attack attack) {
        final Npc anais = attack.npc();
        final Fight fight = fights.of(anais);
        if ((fight.lighting != null) && fight.lighting.isRunning()) {
            return;
        }
        final List<Npc> furnaces = furnacesAround(anais);
        if ((fight.lit < furnaces.size())
                && (anais.getCurrentHp()
                        <= (anais.getMaxRecoverableHp() * (1 - ((double) fight.lit / furnaces.size()))))) {
            final Npc furnace = furnaces.get(fight.lit);
            scenes.changeLook(furnace, BURNING);
            fight.lighting = timers.with(anais);
            fight.lighting.after(UNTIL_THE_WARD, () -> {
                fight.lit++;
                comeOutOf(furnace, anais.getTarget());
            });
        }
    }

    /** In the order in which they have come into the world, so that every fight goes round the hall. */
    private List<Npc> furnacesAround(Npc anais) {
        return neighbours.of(anais, HALL, FURNACE).stream()
                .sorted(Comparator.comparingInt(Npc::getObjectId))
                .toList();
    }

    private void comeOutOf(Npc furnace, WorldObject target) {
        final Npc ward = spawns.spawnNear(WARD, furnace.getLocation());
        final Fire fire = fires.of(ward);
        fire.furnace = furnace.getObjectId();
        final TimerScope time = timers.with(ward);
        time.after(FIRE_LASTS, () -> goOut(ward));
        if (target instanceof Player victim) {
            fire.victim = victim.getObjectId();
            ai.attack(ward, victim);
            time.every(LOOKS_FOR_THE_VICTIM, () -> hunt(ward));
        }
    }

    private void hunt(Npc ward) {
        final Player victim = World.getPlayer(fires.of(ward).victim);
        if ((victim == null) || ward.isDead()) {
            return;
        }
        final double distance = ward.calculateDistance2D(victim);
        if (distance < BLAST_REACH) {
            casting.cast(ward, BLAST);
        } else if (distance > GIVES_UP_BEYOND) {
            death.kill(ward, null);
        }
    }

    private void goOut(Npc ward) {
        if (!ward.isDead()) {
            casting.cast(ward, BLAST);
            death.kill(ward, null);
        }
    }

    private void burnOut(Npc ward) {
        if (World.findObject(fires.of(ward).furnace) instanceof Npc furnace) {
            scenes.changeLook(furnace, BURNT_OUT);
        }
    }
}
