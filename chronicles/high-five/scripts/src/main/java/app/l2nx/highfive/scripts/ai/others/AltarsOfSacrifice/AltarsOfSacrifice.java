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
package app.l2nx.highfive.scripts.ai.others.AltarsOfSacrifice;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.script.Life;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import java.util.random.RandomGenerator;
import lombok.RequiredArgsConstructor;

/**
 * By turns of four hours a raid boss stands at each altar and none does. One that is fought when its turn is over stays until the fight
 * is.
 *
 * @author HorridoJoho, Janiko, FinalDestination, lion
 */
@RequiredArgsConstructor
public final class AltarsOfSacrifice implements Script {
    private static final Duration TURN = Duration.ofHours(4);
    private static final Duration BETWEEN_LOOKS_AT_THE_FIGHT = Duration.ofSeconds(5);
    private static final int NEAREST = 250;
    private static final int FARTHEST = 500;
    private static final int FULL_CIRCLE = 65_536;

    private static final List<Altar> ALTARS = List.of(
            new Altar(new Location(1851, 21697, -3305), 25750), // Dark Elven
            new Altar(new Location(130133, -180968, -3271), 25800, 25782), // Dwarven
            new Altar(new Location(-45329, -118327, -166), 25779), // Orc
            new Altar(new Location(80188, 47037, -3109), 25767, 25770), // Oren
            new Altar(new Location(-86620, 151536, -3018), 25735, 25738, 25741), // Gludin
            new Altar(new Location(-14152, 120674, -2935), 25744, 25747), // Gludio
            new Altar(new Location(16715, 148320, -3210), 25753, 25754, 25757), // Dion
            new Altar(new Location(120123, 219164, -3319), 25773, 25776), // Heine
            new Altar(new Location(80712, 142538, -3487), 25760, 25763, 25766), // Giran
            new Altar(new Location(152720, 24714, -2083), 25793, 25794, 25797), // Aden
            new Altar(new Location(152274, -57706, -3383), 25787, 25790), // Goddard
            new Altar(new Location(82066, -139418, -2220), 25784)); // Schuttgart

    private final Spawns spawns;
    private final Timers timers;

    private final Life world = Lives.begin();

    private record Altar(Location middle, int... bosses) {}

    @Override
    public void register(ScriptRegistration on) {
        on.whenLoaded(() -> ALTARS.forEach(this::waitForABoss));
    }

    private void waitForABoss(Altar altar) {
        timers.with(world).after(TURN, () -> bringABoss(altar));
    }

    private void bringABoss(Altar altar) {
        final RandomGenerator random = ClockBridge.random();
        final int bossId = altar.bosses[random.nextInt(altar.bosses.length)];
        final int away = random.nextInt(NEAREST, FARTHEST + 1);
        final double direction = random.nextDouble(2 * Math.PI);
        final Npc boss = spawns.spawnOnTheGround(
                bossId,
                new Location(
                        altar.middle.getX() + (int) (away * Math.cos(direction)),
                        altar.middle.getY() + (int) (away * Math.sin(direction)),
                        altar.middle.getZ(),
                        random.nextInt(FULL_CIRCLE)));
        timers.with(world).after(TURN, () -> takeAway(altar, boss));
    }

    /** Also of a slain one: its altar stays empty for the rest of the turn and the next one. */
    private void takeAway(Altar altar, Npc boss) {
        if (boss.isInCombat()) {
            timers.with(world).after(BETWEEN_LOOKS_AT_THE_FIGHT, () -> takeAway(altar, boss));
            return;
        }
        spawns.despawn(boss);
        waitForABoss(altar);
    }
}
