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
package app.l2nx.highfive.scripts.ai.others.TeleportToRaceTrack;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.script.CharacterValue;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.ai.others.GatekeeperPlaces;
import app.l2nx.highfive.world.movement.Movements;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;

/**
 * The gatekeepers lead to the Monster Race Track, its manager leads back.
 *
 * @author Mobius
 */
@RequiredArgsConstructor
public final class TeleportToRaceTrack implements Script {
    private static final int RACE_MANAGER = 30995;
    private static final int RACE_TRACK_GATEKEEPER = 31210;
    private static final int TRISHA = 30059;

    private static final Location RACE_TRACK = new Location(12661, 181687, -3540);
    private static final Map<Integer, Location> RETURN_TO = Stream.concat(
                    GatekeeperPlaces.BY_NPC_ID.entrySet().stream(),
                    Stream.of(Map.entry(RACE_TRACK_GATEKEEPER, new Location(12882, 181053, -3560))))
            .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));

    private static final CharacterValue CAME_FROM = CharacterValue.named("TeleportToRaceTrack", "gatekeeper");

    private final Movements movements;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(RETURN_TO.keySet().stream().mapToInt(Integer::intValue).toArray())
                .link("TELEPORT", this::leadToTheTrack);
        on.npc(RACE_MANAGER).link("TELEPORT", this::leadBack);
    }

    private void leadToTheTrack(Click click) {
        movements.teleport(click.player(), RACE_TRACK, 0);
        CAME_FROM.set(click.player(), click.npc().getId());
    }

    private void leadBack(Click click) {
        final Player player = click.player();
        final int returnId = (int) CAME_FROM.of(player);
        if (returnId > 30000) {
            movements.teleport(player, RETURN_TO.get(returnId), 0);
            CAME_FROM.set(player, 0);
        } else {
            movements.teleport(player, RETURN_TO.get(TRISHA), 0);
        }
    }
}
