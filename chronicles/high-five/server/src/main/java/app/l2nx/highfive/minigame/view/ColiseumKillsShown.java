/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.minigame.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.mechanics.undergroundColiseum.UCArena;

/** The kills of both teams while the match goes on. */
public record ColiseumKillsShown(int blue, int red) implements ViewEvent {
    public static ColiseumKillsShown of(UCArena arena) {
        return new ColiseumKillsShown(
                arena.getTeam(0).getKillCount(), arena.getTeam(1).getKillCount());
    }
}
