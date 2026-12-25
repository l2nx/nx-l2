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

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptEvent;
import app.l2nx.highfive.script.ScriptEvents;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/**
 * Below half of his life Etis van Etina has two phantoms of himself around him, as long as he lives.
 *
 * @author Altur
 */
@RequiredArgsConstructor
public final class EtisVanEtina implements Script {
    static final int ETIS = 18949;
    static final int EARSHOT = 5_000;
    private static final int REAL_PHANTOM = 18950;
    private static final int FALSE_PHANTOM = 18951;
    private static final Duration BETWEEN_THOUGHTS = Duration.ofSeconds(5);
    private static final double CHANGES_BELOW = 0.3;

    private final ScriptEvents events;
    private final Spawns spawns;
    private final Timers timers;

    private final ScriptState<Fight> fights = ScriptState.of(Fight.class, Fight::new);

    /** Etis is dead. */
    record EtisFell() implements ScriptEvent {}

    private static final class Fight {
        private boolean isBelowHalf;
        private boolean hasPhantoms;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(ETIS)
                .spawn(etis -> timers.with(etis).every(BETWEEN_THOUGHTS, () -> think(etis)))
                .hears(EtisVanEtinaPhantom.PhantomFell.class, heard -> fights.of(heard.npc()).hasPhantoms = false)
                .kill(kill -> events.send(kill.npc(), EARSHOT, new EtisFell()));
    }

    private void think(Npc etis) {
        if (etis.isDead()) {
            return;
        }
        final Fight fight = fights.of(etis);
        fight.isBelowHalf |= etis.getCurrentHp() < (etis.getMaxRecoverableHp() * CHANGES_BELOW);
        if (fight.isBelowHalf && !fight.hasPhantoms) {
            fight.hasPhantoms = true;
            spawns.spawnNear(REAL_PHANTOM, etis.getLocation());
            spawns.spawnNear(FALSE_PHANTOM, etis.getLocation());
        }
    }
}
