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
package app.l2nx.highfive.scripts.ai.areas.HotSprings;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.world.casting.Casting;
import java.util.Map;
import java.util.random.RandomGenerator;
import lombok.RequiredArgsConstructor;

/** The animals of the hot springs infect whoever strikes them, worse each time. */
@RequiredArgsConstructor
public final class HotSprings implements Script {
    private static final int RHEUMATISM = 4551;
    private static final int CHOLERA = 4552;
    private static final int FLU = 4553;
    private static final int MALARIA = 4554;
    private static final int WORST = 10;
    private static final int CHANCE = 10;

    /** Beside malaria, which all of them have. */
    private static final Map<Integer, Integer> OWN_DISEASES = Map.of(
            21314, RHEUMATISM,
            21316, CHOLERA,
            21317, FLU,
            21319, CHOLERA,
            21321, RHEUMATISM,
            21322, FLU);

    private final Casting casting;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(OWN_DISEASES.keySet().stream().mapToInt(Integer::intValue).toArray())
                .attack(attack -> infect(attack.npc(), attack.player()))
                .skillSeen(seen -> {
                    if (seen.targets().contains(seen.npc())) {
                        infect(seen.npc(), seen.caster());
                    }
                });
    }

    private void infect(Npc animal, Player player) {
        final RandomGenerator random = ClockBridge.random();
        if (random.nextInt(100) < CHANCE) {
            infect(animal, player, MALARIA);
        }
        if (random.nextInt(100) < CHANCE) {
            infect(animal, player, OWN_DISEASES.get(animal.getId()));
        }
    }

    private void infect(Npc animal, Player player, int diseaseId) {
        final SkillHolder disease = new SkillHolder(diseaseId, Math.min(casting.levelOn(player, diseaseId) + 1, WORST));
        if (!animal.isCastingNow() && casting.canCast(animal, disease)) {
            casting.cast(animal, player, disease);
        }
    }
}
