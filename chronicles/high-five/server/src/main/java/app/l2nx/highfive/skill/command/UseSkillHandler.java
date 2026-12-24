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
package app.l2nx.highfive.skill.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.actor.transform.Transform;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.mechanics.skill.GroundPoint;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.targets.TargetType;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.skill.CastPoint;
import app.l2nx.highfive.skill.SkillList;
import app.l2nx.highfive.skill.Skills;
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
        org.slf4j.LoggerFactory.getLogger("PROBE").warn("ASKED {} {} known {} teleporting {}", player, command.skillId(), skill, player.isTeleporting());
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
        return known != null ? known : Skills.shownAs(player, skillId);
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
        if (Vehicle.isOnAirship(player)) {
            player.tell(MessageKey.THIS_ACTION_IS_PROHIBITED_WHILE_MOUNTED_OR_ON_AN_AIRSHIP);
            player.tell(ActionCancelled.INSTANCE);
            return false;
        }

        // Do not cast non transform skills when transformed.
        final Transform transform = player.getTransformation();
        if ((transform != null) && !transform.canUseWeaponStats() && !SkillList.isOfTheShape(player, skill.getId())) {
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
