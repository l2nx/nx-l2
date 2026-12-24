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
package app.l2nx.highfive.combat.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.block.BlockLists;
import app.l2nx.highfive.block.Silence;
import app.l2nx.highfive.combat.DeathPenalty;
import app.l2nx.highfive.combat.Resurrections;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.skill.Charges;
import app.l2nx.highfive.skill.Souls;
import lombok.Builder;

/**
 * The icons of a player's own state that is no effect: what it has gathered and what hinders it. Every level is 0
 * without an icon.
 *
 * @param charges gathered force
 * @param weightPenalty 1 to 4
 * @param weaponPenalty 1 to 4, a weapon above the character's grade
 * @param armorPenalty 1 to 4, armour above the character's grade
 * @param deathPenalty 1 to 15
 * @param chatBlocked by a ban or by the player itself
 * @param charmOfCourage rises where it fell in a siege
 */
@Builder(toBuilder = true)
public record StatusIconsShown(
        int charges,
        int souls,
        int weightPenalty,
        int weaponPenalty,
        int armorPenalty,
        int deathPenalty,
        boolean chatBlocked,
        boolean dangerArea,
        boolean charmOfCourage)
        implements ViewEvent {
    public static StatusIconsShown of(Player player) {
        return builder()
                .charges(Charges.of(player))
                .souls(Souls.of(player))
                .weightPenalty(player.getWeightPenalty())
                .weaponPenalty(player.getSkillLevel(CommonSkill.WEAPON_GRADE_PENALTY.getId()))
                .armorPenalty(player.getSkillLevel(CommonSkill.ARMOR_GRADE_PENALTY.getId()))
                .deathPenalty(DeathPenalty.levelOf(player))
                .chatBlocked(BlockLists.refusesAll(player) || player.isChatBanned() || Silence.isKeptBy(player))
                .dangerArea(player.isInsideZone(ZoneId.DANGER_AREA))
                .charmOfCourage(Resurrections.hasCharm(player))
                .build();
    }
}
