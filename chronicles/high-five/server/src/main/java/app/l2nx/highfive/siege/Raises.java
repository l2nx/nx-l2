/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.siege;

import app.l2nx.highfive.combat.RestartPoints;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.world.view.StandingView.SiegeSide;
import org.jspecify.annotations.Nullable;

/** Who can be raised on the battlefield of a siege. */
public final class Raises {
    /** Of the three a castle has. */
    private static final int LEAST_TOWERS = 2;

    private static final int BATTLEGROUND_SCROLL = 2393;

    private Raises() {}

    /** @return why the dead one, or the pet of a player, cannot be raised where it lies; {@code null} when it can */
    public static @Nullable MessageKey refusal(Playable dead, Skill skill) {
        if (!dead.isInsideZone(ZoneId.SIEGE)) {
            return null;
        }
        final Player player = dead.asPlayer();
        final SiegeSide side = SiegeSides.here(player);
        if (side == null) {
            return MessageKey.IT_IS_NOT_POSSIBLE_TO_RESURRECT_IN_BATTLEFIELDS_WHERE_A_SIEGE_WAR_IS_TAKING_PLACE;
        }
        if (skill.getId() == BATTLEGROUND_SCROLL) {
            return null;
        }
        if (side == SiegeSide.DEFENDER) {
            return refusalOfADefender(player);
        }
        return RestartPoints.hasHeadquarters(player)
                ? null
                : MessageKey.IF_A_BASE_CAMP_DOES_NOT_EXIST_RESURRECTION_IS_NOT_POSSIBLE;
    }

    private static @Nullable MessageKey refusalOfADefender(Player player) {
        if (!(SiegeSides.around(player, player) instanceof Siege castle)) {
            return MessageKey.IT_IS_NOT_POSSIBLE_TO_RESURRECT_IN_BATTLEFIELDS_WHERE_A_SIEGE_WAR_IS_TAKING_PLACE;
        }
        return castle.getControlTowerCount() < LEAST_TOWERS
                ? MessageKey.THE_GUARDIAN_TOWER_HAS_BEEN_DESTROYED_AND_RESURRECTION_IS_NOT_POSSIBLE
                : null;
    }
}
