/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.raidboss.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.RaidBossPointsManager;
import java.util.List;
import java.util.stream.Stream;

/** The points a player has for raid bosses, and its place among all. */
public record RaidPointsShown(int rank, int total, List<Boss> bosses) implements ViewEvent {
    public record Boss(int npcId, int points) {}

    public static RaidPointsShown of(Player player) {
        final RaidBossPointsManager manager = RaidBossPointsManager.getInstance();
        final int handle = player.getObjectId();
        return new RaidPointsShown(
                manager.calculateRanking(handle),
                manager.getPointsByOwnerId(handle),
                Stream.ofNullable(manager.getList(player))
                        .flatMap(points -> points.entrySet().stream())
                        .map(entry -> new Boss(entry.getKey(), entry.getValue()))
                        .toList());
    }
}
