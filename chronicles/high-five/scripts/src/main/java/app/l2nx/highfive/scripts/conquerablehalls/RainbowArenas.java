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
package app.l2nx.highfive.scripts.conquerablehalls;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.TeleportWhereType;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Timers;
import java.time.Duration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;

/** The four arenas of Rainbow Springs, and who has gone into them to play. */
@RequiredArgsConstructor
public final class RainbowArenas {
    static final List<Location> PLACES = List.of(
            new Location(151562, -127080, -2214),
            new Location(153141, -125335, -2214),
            new Location(153892, -127530, -2214),
            new Location(155657, -125752, -2214));

    private static final Duration TO_PICK_UP_WHAT_LIES_THERE = Duration.ofMinutes(2);

    private final SiegableHall hall;
    private final Timers timers;
    private Set<Integer> players = new LinkedHashSet<>();

    public static boolean isOfOneClan(Party party, Clan clan) {
        try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
            party.collectMembers(members);
            return members.stream().allMatch(member -> member.getClan() == clan);
        }
    }

    public void enter(Party party, int arena) {
        try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
            party.collectMembers(members);
            for (Player member : members) {
                member.stopAllEffects();
                if (member.hasSummon()) {
                    member.getSummon().unSummon(member);
                }
                players.add(member.getObjectId());
                member.teleToLocation(PLACES.get(arena), true);
            }
        }
    }

    /** Who was in an arena when the server went down enters the games there, past the coordinator. */
    void admitThoseInside(Predicate<Clan> plays) {
        for (Player player : hall.getSiegeZone().getPlayersInside()) {
            if (plays.test(player.getClan())) {
                players.add(player.getObjectId());
            }
        }
    }

    Stream<Player> players() {
        return playersOf(players);
    }

    private static Stream<Player> playersOf(Set<Integer> handles) {
        return handles.stream().map(World::getPlayer).filter(Objects::nonNull);
    }

    void sendEverybodyHome() {
        final Set<Integer> left = players;
        players = new LinkedHashSet<>();
        timers.with(Lives.begin())
                .after(
                        TO_PICK_UP_WHAT_LIES_THERE,
                        () -> playersOf(left)
                                .forEach(player -> MassWork.run(Kind.CROWD, player, () -> sendHome(player))));
    }

    /** Not one who has left the arenas since. Asked by its place, which one who is still loading has already. */
    private void sendHome(Player player) {
        if (hall.getSiegeZone().isInsideZone(player)) {
            player.teleToLocation(TeleportWhereType.TOWN);
        }
    }
}
