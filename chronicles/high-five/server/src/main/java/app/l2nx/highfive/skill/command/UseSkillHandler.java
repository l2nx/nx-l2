/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.transform.Transform;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.mechanics.skill.GroundPoint;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.targets.TargetType;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.skill.CastPoint;
import org.springframework.stereotype.Component;

@Component
class UseSkillHandler implements ContextCommandHandler<Player, UseSkill> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, UseSkill command) {
        if (command.point() == null) {
            use(player, command);
        } else {
            useOnTheGround(player, command);
        }
    }

    private static void use(Player player, UseSkill command) {
        final Skill skill = skillOf(player, command.skillId());
        if (skill == null) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        if (!isAllowed(player, skill)) {
            return;
        }

        player.onActionRequest();

        // A buff for oneself stops the walk.
        if (skill.isContinuous() && !skill.isDebuff() && (skill.getTargetType() == TargetType.SELF)) {
            player.getAI().setIntentionMoveTo(player.getLocation());
        }

        player.useMagic(skill, command.ctrlPressed(), command.shiftPressed());
    }

    private static void useOnTheGround(Player player, UseSkill command) {
        final Skill skill = player.getKnownSkill(command.skillId());
        final CastPoint asked = command.point();
        final Location point = GroundPoint.onTheMap(asked.x(), asked.y(), asked.z());
        if ((skill == null) || (skill.getTargetType() != TargetType.GROUND) || (point == null)) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        if (!isAllowed(player, skill)) {
            return;
        }

        player.onActionRequest();
        GroundPoint.cast(player, skill, point, command.ctrlPressed(), command.shiftPressed());
    }

    /** The client may name a skill by the id it is shown under. */
    private static Skill skillOf(Player player, int skillId) {
        final Skill known = player.getKnownSkill(skillId);
        if (known != null) {
            return known;
        }
        final Skill custom = player.getCustomSkill(skillId);
        return custom != null ? custom : player.getTransformSkill(skillId);
    }

    private static boolean isAllowed(Player player, Skill skill) {
        if (player.isDead()) {
            player.tell(ActionCancelled.INSTANCE);
            return false;
        }

        if (player.isAlikeDead()) {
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
        if (player.isInAirShip()) {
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
            player.tell(ActionCancelled.INSTANCE);
            return false;
        }

        // Players mounted on pets cannot use any toggle skills.
        if (skill.isToggle() && player.isMounted()) {
            player.tell(ActionCancelled.INSTANCE);
            return false;
        }

        return true;
    }
}
