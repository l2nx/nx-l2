/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.combat.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.block.BlockLists;
import app.l2nx.highfive.combat.DeathPenalty;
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
                .chatBlocked(BlockLists.refusesAll(player) || player.isChatBanned() || player.isSilenceMode())
                .dangerArea(player.isInsideZone(ZoneId.DANGER_AREA))
                .charmOfCourage(player.hasCharmOfCourage())
                .build();
    }
}
