/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor;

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
        player.setSilenceMode(hide);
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
