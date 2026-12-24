/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.minigame.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.ScratchBuffers.Snapshot;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.undergroundColiseum.UCArena;
import app.l2nx.highfive.mechanics.undergroundColiseum.UCTeam;
import app.l2nx.highfive.minigame.UndergroundColiseum;
import java.util.List;

/**
 * The table of a match in the Underground Coliseum.
 *
 * @param winner 1 for the blue team, 2 for the red one, 0 for none
 */
public record ColiseumRecordShown(MatchPhase phase, int winner, Side blue, Side red) implements ViewEvent {
    public record Side(int kills, List<Fighter> fighters) {
        private static Side of(UCTeam team) {
            try (Snapshot<Player> members = ScratchBuffers.empty()) {
                if (team.getParty() != null) {
                    team.getParty().collectMembers(members);
                }
                return new Side(
                        team.getKillCount(), members.stream().map(Fighter::of).toList());
            }
        }
    }

    public record Fighter(String name, int kills, int deaths) {
        private static Fighter of(Player player) {
            return new Fighter(
                    player.getName(), UndergroundColiseum.killsOf(player), UndergroundColiseum.deathsOf(player));
        }
    }

    public static ColiseumRecordShown of(MatchPhase phase, int winner, UCArena arena) {
        return new ColiseumRecordShown(phase, winner, Side.of(arena.getTeam(0)), Side.of(arena.getTeam(1)));
    }
}
