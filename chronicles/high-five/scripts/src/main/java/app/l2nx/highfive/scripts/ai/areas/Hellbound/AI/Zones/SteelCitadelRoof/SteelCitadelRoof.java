/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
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
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.Zones.SteelCitadelRoof;

import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.enums.npc.RaidBossStatus;
import app.l2nx.highfive.raidboss.RaidBossSpawnManager;
import app.l2nx.highfive.script.Life;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.Arrays;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;

/**
 * The roof of the Steel Citadel: its doors shut around Darion while he lives, and the crystal pillar that holds the soul of Tully can be
 * broken only when he is dead.
 *
 * @author GKR
 */
@RequiredArgsConstructor
public final class SteelCitadelRoof implements Script {
    private static final int DARION = 25603;
    private static final int PILLAR = 18506;
    private static final int OLD_DWARVEN_GHOST = 32370;

    private static final int[] INNER_DOORS = {20250004, 20250005};
    private static final int[] OUTER_DOORS = {20250006, 20250007};
    private static final int[] DOORS_OF_THE_WAY_OUT = {20250008, 20250009};
    private static final int FIRST_BARRIER = 20250777;
    private static final int SECOND_BARRIER = 20250778;

    private static final Duration GHOST_STAYS = Duration.ofMinutes(15);

    private final Timers timers;
    private final Spawns spawns;
    private final Death death;

    private final Life world = Lives.begin();
    /** What they have still to do. Shutting ends an opening, and the other way round. */
    private final ScriptState<TimerScope> doors = ScriptState.of(TimerScope.class, this::noTimers);

    @Override
    public void register(ScriptRegistration on) {
        // No raid boss is in the world yet: Darion shuts the roof when he appears.
        on.whenLoaded(this::openTheRoof);
        on.npc(DARION)
                .spawn(_ -> {
                    withThePillar(death::prevent);
                    shutTheRoof();
                })
                .kill(_ -> {
                    withThePillar(death::allow);
                    openTheRoof();
                });
        on.npc(PILLAR).spawn(this::pillarAppeared).kill(kill -> releaseTheGhost(kill.npc()));
    }

    private TimerScope noTimers() {
        return timers.with(world);
    }

    /** What the other one has still to do ends. */
    private TimerScope moveTheDoors() {
        final TimerScope steps = doors.of(world);
        steps.cancelAll();
        return steps;
    }

    /** It is away for a while once it has been broken. */
    private void withThePillar(Consumer<Npc> change) {
        final Npc pillar = spawns.find(PILLAR);
        if (pillar != null) {
            change.accept(pillar);
        }
    }

    private void pillarAppeared(Npc pillar) {
        if (RaidBossSpawnManager.getInstance().getRaidBossStatusId(DARION) == RaidBossStatus.ALIVE) {
            death.prevent(pillar);
        }
    }

    private void releaseTheGhost(Npc pillar) {
        final Npc ghost =
                spawns.spawn(OLD_DWARVEN_GHOST, new Location(pillar.getX() + 30, pillar.getY() - 30, pillar.getZ()));
        timers.with(ghost).after(GHOST_STAYS, () -> spawns.despawn(ghost));
    }

    private void shutTheRoof() {
        final TimerScope steps = moveTheDoors();
        close(DOORS_OF_THE_WAY_OUT);
        steps.after(Duration.ofSeconds(1), () -> open(FIRST_BARRIER, SECOND_BARRIER));
        steps.after(Duration.ofSeconds(4), () -> {
            close(INNER_DOORS);
            close(OUTER_DOORS);
        });
    }

    private void openTheRoof() {
        final TimerScope steps = moveTheDoors();
        open(INNER_DOORS);
        steps.after(Duration.ofSeconds(2), () -> open(OUTER_DOORS));
        steps.after(Duration.ofSeconds(3), () -> close(SECOND_BARRIER));
        steps.after(Duration.ofSeconds(6), () -> close(FIRST_BARRIER));
        steps.after(Duration.ofSeconds(11), () -> open(DOORS_OF_THE_WAY_OUT));
    }

    private static void open(int... doors) {
        Arrays.stream(doors).forEach(door -> Doors.open(Doors.get(door)));
    }

    private static void close(int... doors) {
        Arrays.stream(doors).forEach(door -> Doors.close(Doors.get(door)));
    }
}
