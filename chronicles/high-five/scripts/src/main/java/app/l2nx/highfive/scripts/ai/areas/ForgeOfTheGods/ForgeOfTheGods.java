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

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Life;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Lavasauruses of the Forge of the Gods. The more monsters fall within fifteen seconds, the older the one that may come up
 * beside the last of them; it attacks the killer and lives a minute.
 *
 * @author nonom, malyelfik
 */
@RequiredArgsConstructor
public final class ForgeOfTheGods implements Script {
    private static final int[] MONSTERS = {
        22634, // Scarlet Stakato Worker
        22635, // Scarlet Stakato Soldier
        22636, // Scarlet Stakato Noble
        22637, // Tepra Scorpion
        22638, // Tepra Scarab
        22639, // Assassin Beetle
        22640, // Mercenary of Destruction
        22641, // Knight of Destruction
        22642, // Lavastone Golem
        22643, // Magma Golem
        22644, // Arimanes of Destruction
        22645, // Balor of Destruction
        22646, // Ashuras of Destruction
        22647, // Lavasillisk
        22648, // Blazing Ifrit
        22649, // Magma Drake
    };
    private static final int NEWBORN = 18799;
    private static final int FLEDGLING = 18800;
    private static final int ADULT = 18801;
    private static final int ELDERLY = 18802;
    private static final int ANCIENT = 18803;
    private static final int NOBODY = 0;

    private static final Duration COUNTED_FOR = Duration.ofSeconds(15);
    private static final Duration A_LAVASAURUS_LIVES = Duration.ofMinutes(1);
    private static final int LOWER_LEVEL_BELOW = -5000;
    private static final int CHANCE_OF_THE_FIRST = 20;
    private static final int CHANCE_OF_EITHER = 40;
    private static final int FURIOUS = 9999;

    /** From the highest: the first whose number of kills is reached counts. */
    private static final List<Step> LOWER_LEVEL = List.of(
            new Step(16, ANCIENT, ANCIENT),
            new Step(11, ANCIENT, ELDERLY),
            new Step(6, ELDERLY, ADULT),
            new Step(3, ADULT, FLEDGLING));

    private static final List<Step> UPPER_LEVEL = List.of(
            new Step(36, FLEDGLING, FLEDGLING),
            new Step(21, ANCIENT, ELDERLY),
            new Step(16, ELDERLY, ADULT),
            new Step(11, ADULT, FLEDGLING),
            new Step(6, FLEDGLING, NEWBORN),
            new Step(3, NEWBORN, NOBODY));

    private final NpcAi ai;
    private final Death death;
    private final Spawns spawns;
    private final Timers timers;

    private final Life world = Lives.begin();
    private final ScriptState<Heat> heats = ScriptState.of(Heat.class, Heat::new);

    private record Step(int kills, int first, int second) {}

    /** Of the whole forge, whoever kills. */
    private static final class Heat {
        private int kills;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.whenLoaded(() -> timers.with(world).every(COUNTED_FOR, () -> heats.of(world).kills = 0));
        on.npc(MONSTERS).kill(this::stirUp);
        on.npc(NEWBORN, FLEDGLING, ADULT, ELDERLY, ANCIENT)
                .spawn(lavasaurus ->
                        timers.with(lavasaurus).after(A_LAVASAURUS_LIVES, () -> death.kill(lavasaurus, null)));
    }

    private void stirUp(Kill kill) {
        final Heat heat = heats.of(world);
        heat.kills++;
        final Npc fallen = kill.npc();
        final int roll = ClockBridge.random().nextInt(100);
        final List<Step> level = fallen.getSpawn().getZ() < LOWER_LEVEL_BELOW ? LOWER_LEVEL : UPPER_LEVEL;
        level.stream()
                .filter(step -> heat.kills >= step.kills())
                .findFirst()
                .map(step -> whoComes(step, roll))
                .filter(lavasaurus -> lavasaurus != NOBODY)
                .ifPresent(lavasaurus ->
                        ai.attack(spawns.spawnNear(lavasaurus, fallen.getLocation()), kill.player(), FURIOUS));
    }

    private static int whoComes(Step step, int roll) {
        if (roll <= CHANCE_OF_THE_FIRST) {
            return step.first();
        }
        return roll <= CHANCE_OF_EITHER ? step.second() : NOBODY;
    }
}
