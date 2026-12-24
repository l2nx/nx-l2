/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.pet;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.enchant.EnchantWindows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.util.PacketLimit;

/** What the orders about the bag of a pet have in common. */
public final class PetBags {
    private PetBags() {}

    /** @return {@code null} when there is no pet, which the player is told */
    public static Pet petOf(Player player) {
        if (player.hasPet()) {
            return player.getSummon().asPet();
        }
        refuse(player, MessageKey.YOU_DO_NOT_HAVE_A_PET);
        return null;
    }

    public static boolean mayMoveItems(Player player, ServerText tooFast) {
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.TRANSACTION)) {
            player.tell(tooFast);
            player.tell(ActionCancelled.INSTANCE);
            return false;
        }
        if (EnchantWindows.isScrollOpen(player)) {
            EnchantWindows.cancelScroll(player);
            return false;
        }
        return true;
    }

    public static void refuse(Player player, MessageKey reason) {
        player.tell(reason);
        player.tell(ActionCancelled.INSTANCE);
    }
}
