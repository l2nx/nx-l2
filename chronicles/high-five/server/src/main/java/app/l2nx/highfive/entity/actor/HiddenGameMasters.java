/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.entity.actor;

import app.l2nx.highfive.block.Silence;
import app.l2nx.highfive.clan.ClanWindows;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.PlayerLifecycles;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.partition.WorldPartition;

/** Game masters who are invisible: whoever would be told that they are in the game takes them for being away. */
public final class HiddenGameMasters {
    private static final ComponentKey<Hidden> HIDDEN = ComponentKey.of(Hidden.class);

    private HiddenGameMasters() {}

    /** A player who is invisible by a skill or as an observer is not. */
    public static boolean isHidden(Player player) {
        return HIDDEN.get(player) != null;
    }

    /** Game masters see each other. */
    public static boolean isHiddenFrom(Player player, Player viewer) {
        return isHidden(player) && !player.isVisibleFor(viewer);
    }

    /**
     * Hiding means invisible, invulnerable and silenced; applies to game masters only.
     *
     * @return {@code false} when nothing has changed
     */
    public static boolean setHiding(Player player, boolean hide) {
        WorldPartition.assertOwner();
        if (!player.isGM() || (player.hasEnteredWorld() && (player.isInvisible() == hide))) {
            return false;
        }
        Silence.keep(player, hide);
        player.setInvul(hide);
        player.setInvisible(hide);
        if (hide && player.hasEnteredWorld()) {
            World.forEachVisibleObject(player, Player.class, other -> {
                if (other.getTarget() == player) {
                    other.setTarget(null);
                }
            });
        }
        player.broadcastUserInfo();
        return true;
    }

    /** The player became visible or invisible, or their rights have changed. */
    public static void refresh(Player player) {
        WorldPartition.assertOwner();
        final boolean hides = player.isGM() && player.isInvisible();
        if (hides == isHidden(player)) {
            return;
        }
        if (hides) {
            HIDDEN.attach(player, new Hidden());
        } else {
            HIDDEN.detach(player);
        }
        if (player.hasEnteredWorld()) {
            PlayerLifecycles.current().hidingChanged(player);
            ClanWindows.tellMemberChanged(player);
        }
    }

    private record Hidden() {}
}
