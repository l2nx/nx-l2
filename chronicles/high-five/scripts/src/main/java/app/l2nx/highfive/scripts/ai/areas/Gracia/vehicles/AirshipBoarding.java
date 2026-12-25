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
package app.l2nx.highfive.scripts.ai.areas.Gracia.vehicles;

import app.l2nx.highfive.cursedweapon.CursedHolders;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.fishing.Angling;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.movement.Seats;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.siege.CombatFlags;
import java.util.Optional;

/** Who may go on board of an airship. */
public final class AirshipBoarding {
    private AirshipBoarding() {}

    /** @return why not, empty for whoever may */
    public static Optional<MessageKey> refusal(Player player) {
        if (Shapes.isTransformed(player)) {
            return Optional.of(MessageKey.YOU_CANNOT_BOARD_AN_AIRSHIP_WHILE_TRANSFORMED);
        } else if (player.isParalyzed()) {
            return Optional.of(MessageKey.YOU_CANNOT_BOARD_AN_AIRSHIP_WHILE_PETRIFIED);
        } else if (player.isAlikeDead()) {
            return Optional.of(MessageKey.YOU_CANNOT_BOARD_AN_AIRSHIP_WHILE_DEAD);
        } else if (Angling.isFishing(player)) {
            return Optional.of(MessageKey.YOU_CANNOT_BOARD_AN_AIRSHIP_WHILE_FISHING);
        } else if (player.isInCombat()) {
            return Optional.of(MessageKey.YOU_CANNOT_BOARD_AN_AIRSHIP_WHILE_IN_BATTLE);
        } else if (Duels.isInDuel(player)) {
            return Optional.of(MessageKey.YOU_CANNOT_BOARD_AN_AIRSHIP_WHILE_IN_A_DUEL);
        } else if (Seats.isSitting(player)) {
            return Optional.of(MessageKey.YOU_CANNOT_BOARD_AN_AIRSHIP_WHILE_SITTING);
        } else if (player.isCastingNow()) {
            return Optional.of(MessageKey.YOU_CANNOT_BOARD_AN_AIRSHIP_WHILE_CASTING);
        } else if (CursedHolders.isHolder(player)) {
            return Optional.of(MessageKey.YOU_CANNOT_BOARD_AN_AIRSHIP_WHEN_A_CURSED_WEAPON_IS_EQUIPPED);
        } else if (CombatFlags.isHeldBy(player)) {
            return Optional.of(MessageKey.YOU_CANNOT_BOARD_AN_AIRSHIP_WHILE_HOLDING_A_FLAG);
        } else if (player.hasSummon() || player.isMounted()) {
            return Optional.of(MessageKey.YOU_CANNOT_BOARD_AN_AIRSHIP_WHILE_A_PET_OR_A_SERVITOR_IS_SUMMONED);
        }
        return Optional.empty();
    }
}
