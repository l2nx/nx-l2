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
package app.l2nx.highfive.scripts.ai.areas.DragonValley.DragonVortex;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * A dragon vortex brings one of seven raid bosses for a large dragon bone, once a minute.
 *
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class DragonVortex implements Script {
    private static final int VORTEX = 32871;
    private static final int LARGE_DRAGON_BONE = 17248;
    private static final Duration BETWEEN_RAIDS = Duration.ofMinutes(1);

    /** The chances of 100, with those of the bosses before it. */
    private static final List<Raid> RAIDS = List.of(
            new Raid(25724, 3),
            new Raid(25722, 8),
            new Raid(25723, 15),
            new Raid(25721, 25),
            new Raid(25720, 45),
            new Raid(25719, 95),
            new Raid(25718, 100));

    /** One before each vortex. */
    private static final List<Location> PLACES = List.of(
            new Location(92744, 114045, -3072),
            new Location(110112, 124976, -3624),
            new Location(121637, 113657, -3792),
            new Location(109346, 111849, -3040));

    private final Items items;
    private final Spawns spawns;
    private final Timers timers;

    private final ScriptState<Rest> rests = ScriptState.of(Rest.class, Rest::new);

    private record Raid(int bossId, int below) {}

    private static final class Rest {
        private boolean isResting;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(VORTEX).firstTalk("32871.html").link("RAIDBOSS", this::bringABoss);
        on.requirePage("32871-01.html");
        on.requirePage("32871-02.html");
    }

    private void bringABoss(Click click) {
        final Npc vortex = click.npc();
        final Rest rest = rests.of(vortex);
        if (!items.has(click.player(), LARGE_DRAGON_BONE)) {
            click.open("32871-01.html");
        } else if (rest.isResting) {
            click.open("32871-02.html");
        } else if (items.take(click.player(), LARGE_DRAGON_BONE, 1)) {
            rest.isResting = true;
            timers.with(vortex).after(BETWEEN_RAIDS, () -> rest.isResting = false);
            spawns.spawn(draw(), placeBefore(vortex), 0, false, true);
        }
    }

    private static int draw() {
        final int drawn = ClockBridge.random().nextInt(100);
        return RAIDS.stream()
                .filter(raid -> drawn < raid.below)
                .findFirst()
                .orElseThrow()
                .bossId;
    }

    private static Location placeBefore(Npc vortex) {
        return PLACES.stream()
                .min(Comparator.comparingDouble(vortex::calculateDistance2D))
                .orElseThrow();
    }
}
