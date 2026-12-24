/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement;

import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.templates.PlayerTemplate;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.mechanics.stats.Stat;

public final class Perils {
    private Perils() {}

    /** The mock may come down from any height. */
    public static void neverFall(Player player) {
        final PlayerTemplate template = mock(PlayerTemplate.class);
        when(template.getSafeFallHeight()).thenReturn(Integer.MAX_VALUE);
        when(player.getBaseTemplate()).thenReturn(template);
    }

    /** Inside a pass: the mock is in the water and holds its breath, for a minute. */
    public static void holdBreath(Player player) {
        final PlayerTemplate template = mock(PlayerTemplate.class);
        when(player.getBaseTemplate()).thenReturn(template);
        when(player.calcStat(eq(Stat.BREATH), anyDouble())).thenReturn(100d);
        when(player.isInsideZone(ZoneId.WATER)).thenReturn(true);
        Breath.follow(player);
    }
}
