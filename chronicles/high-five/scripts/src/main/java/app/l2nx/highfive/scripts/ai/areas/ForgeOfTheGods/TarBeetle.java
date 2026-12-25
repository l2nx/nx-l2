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
package app.l2nx.highfive.scripts.ai.areas.ForgeOfTheGods;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.script.Approach;
import app.l2nx.highfive.script.Cast;
import app.l2nx.highfive.script.Life;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Beetles that lie hidden in the tar of the Forge of the Gods and spit at whoever comes near, five times each.
 *
 * @author nonom, malyelfik
 */
@RequiredArgsConstructor
public final class TarBeetle implements Script {
    private static final int TAR_BEETLE = 18804;
    private static final int TAR = 6142;
    private static final int THICKEST_TAR = 3;
    private static final int SPITS = 5;
    private static final Duration BETWEEN_ARRIVALS = Duration.ofMinutes(1);
    private static final Duration FIRST_ARRIVAL = Duration.ofSeconds(1);
    private static final Duration UNTIL_IT_HAS_TAR_AGAIN = Duration.ofMinutes(5);

    private final NpcAi ai;
    private final Movements movements;
    private final Casting casting;
    private final Death death;
    private final Spawns spawns;
    private final Timers timers;

    private final List<TarBeetleZone> zones = TarBeetleZones.readAll();
    private final Life world = Lives.begin();
    private final ScriptState<Tar> tars = ScriptState.of(Tar.class, Tar::new);
    private final ScriptState<Beetles> beetles = ScriptState.of(Beetles.class, Beetles::new);

    private static final class Beetles {
        /** By the number of the zone in the datapack: these zones have no life of their own. */
        private final Map<Integer, Integer> beetlesByZone = new HashMap<>();
    }

    private static final class Tar {
        private int spitsLeft = SPITS;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.whenLoaded(() -> timers.with(world).every(FIRST_ARRIVAL, BETWEEN_ARRIVALS, this::fillTheZones));
        on.npc(TAR_BEETLE).aggroRange(this::spit).castFinished(this::countSpits);
    }

    private void fillTheZones() {
        final Map<Integer, Integer> beetlesByZone = beetles.of(world).beetlesByZone;
        for (int zone = 0; zone < zones.size(); zone++) {
            for (int here = beetlesByZone.getOrDefault(zone, 0);
                    here < zones.get(zone).mostBeetles();
                    here++) {
                hideOne(zone, beetlesByZone);
            }
        }
    }

    private void hideOne(int zone, Map<Integer, Integer> beetlesByZone) {
        final Npc beetle = spawns.spawnOnTheGround(TAR_BEETLE, zones.get(zone).anyPlace());
        ai.letWander(beetle, false);
        ai.pause(beetle);
        movements.immobilize(beetle);
        death.prevent(beetle);
        beetlesByZone.merge(zone, 1, Integer::sum);
        Lives.whenOver(beetle, () -> beetlesByZone.merge(zone, -1, Integer::sum));
        timers.with(beetle).every(UNTIL_IT_HAS_TAR_AGAIN, () -> rest(beetle));
    }

    /** One that nobody has come near for so long goes, and another one lies somewhere else. */
    private void rest(Npc beetle) {
        final Tar tar = tars.of(beetle);
        if (tar.spitsLeft == SPITS) {
            spawns.despawn(beetle);
        } else {
            tar.spitsLeft++;
        }
    }

    private void spit(Approach approach) {
        final int covered = casting.levelOn(approach.player(), TAR);
        if (covered < THICKEST_TAR) {
            final SkillHolder tar = new SkillHolder(TAR, covered + 1);
            if (casting.canCast(approach.npc(), tar)) {
                casting.cast(approach.npc(), approach.player(), tar);
            }
        }
    }

    private void countSpits(Cast cast) {
        if (cast.skill().getId() != TAR) {
            return;
        }
        final Npc beetle = cast.npc();
        final Tar tar = tars.of(beetle);
        tar.spitsLeft--;
        if ((tar.spitsLeft <= 0) || (cast.skill().getMpConsume() > beetle.getCurrentMp())) {
            spawns.despawn(beetle);
        }
    }
}
