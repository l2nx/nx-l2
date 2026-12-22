/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.transform.Transform;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;

/** What every packet that uses a skill of the player must ask first; a refusal is answered here. */
final class SkillRequest {
    private SkillRequest() {}

    static boolean isAllowed(Player player, Skill skill) {
        if (player.isDead()) {
            player.tell(ActionCancelled.INSTANCE);
            return false;
        }

        if (player.isFakeDeath()) {
            if (skill.getId() != CommonSkill.FAKE_DEATH.getId()) {
                player.tell(MessageKey.YOU_CANNOT_MOVE_WHILE_SITTING);
                player.tell(ActionCancelled.INSTANCE);
                return false;
            } else if (player.isSkillDisabled(CommonSkill.FAKE_DEATH.getSkill())) {
                player.tell(ActionCancelled.INSTANCE);
                return false;
            }
        }

        // Avoid Use of Skills in AirShip.
        if (player.isPlayable() && player.isInAirShip()) {
            player.tell(MessageKey.THIS_ACTION_IS_PROHIBITED_WHILE_MOUNTED_OR_ON_AN_AIRSHIP);
            player.tell(ActionCancelled.INSTANCE);
            return false;
        }

        // Do not cast non transform skills when transformed.
        final Transform transform = player.getTransformation();
        if ((transform != null) && !transform.canUseWeaponStats() && !player.hasTransformSkill(skill.getId())) {
            player.tell(ActionCancelled.INSTANCE);
            return false;
        }

        // If alternate rule Karma punishment is set to true, forbid teleport to player with Karma.
        if (!PlayerConfig.ALT_GAME_KARMA_PLAYER_CAN_TELEPORT
                && (player.getKarma() > 0)
                && skill.hasEffectType(EffectType.TELEPORT)) {
            return false;
        }

        // Players mounted on pets cannot use any toggle skills.
        if (skill.isToggle() && player.isMounted()) {
            return false;
        }

        return true;
    }
}
