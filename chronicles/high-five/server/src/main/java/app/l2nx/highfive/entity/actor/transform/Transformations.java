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
package app.l2nx.highfive.entity.actor.transform;

import app.l2nx.highfive.config.FeatureConfig;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.stat.StatChanges;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.mechanics.skill.AbnormalType;
import app.l2nx.highfive.mechanics.skill.enums.SkillFinishType;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.mount.Mounts;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.skill.SkillList;
import app.l2nx.highfive.skill.view.CooldownsShown;
import app.l2nx.highfive.world.casting.PressedSkills;

/** Turns a player into another shape or a stance, and back. */
public final class Transformations {
    private Transformations() {}

    public static void begin(Player player, Transform transform) {
        if (transform.isFlying() && (player.getX() > World.GRACIA_MAX_X)) {
            return;
        }

        if (!FeatureConfig.ALLOW_MOUNTS_DURING_SIEGE && transform.isRiding() && player.isInsideZone(ZoneId.SIEGE)) {
            return;
        }

        if (Shapes.of(player) != null) {
            player.tell(MessageKey.YOU_ALREADY_POLYMORPHED_AND_CANNOT_POLYMORPH_AGAIN);
            return;
        }

        PressedSkills.forgetNext(player);
        if (player.isMounted()) {
            Mounts.dismount(player);
        }

        Shapes.set(player, transform);
        player.getInventory().settle();
        StatChanges.maximumsChanged(player);
        player.getEffectList().stopAllToggles();
        transform.onTransform(player);
        SkillList.showSoon(player);
        player.tell(CooldownsShown.of(player));
        player.broadcastUserInfo();
    }

    /** Of a stance as well. */
    public static void end(Player player) {
        final Transform transform = Shapes.of(player);
        if (transform == null) {
            return;
        }

        PressedSkills.forgetNext(player);
        transform.onUntransform(player);
        Shapes.clear(player);
        player.getInventory().settle();
        StatChanges.maximumsChanged(player);
        player.getEffectList().stopSkillEffects(SkillFinishType.NORMAL, AbnormalType.TRANSFORM);
        SkillList.showSoon(player);
        player.tell(CooldownsShown.of(player));
        player.broadcastUserInfo();
    }
}
