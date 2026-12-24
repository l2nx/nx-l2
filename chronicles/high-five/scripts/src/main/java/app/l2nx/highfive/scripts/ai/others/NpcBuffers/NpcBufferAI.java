/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.ai.others.NpcBuffers;

import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.TamedBeast;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.pvp.PvpFlag;
import app.l2nx.highfive.util.LocationUtil;
import app.l2nx.highfive.world.combat.Hostility;
import java.util.concurrent.TimeUnit;

/**
 * @author UnAfraid
 */
public class NpcBufferAI implements Runnable {
    private final Npc npc;
    private final NpcBufferSkillData skillData;

    protected NpcBufferAI(Npc npc, NpcBufferSkillData skill) {
        this.npc = npc;
        skillData = skill;
    }

    @Override
    public void run() {
        if ((npc == null)
                || !npc.isSpawned()
                || npc.isDecayed()
                || npc.isDead()
                || (skillData == null)
                || (skillData.getSkill() == null)) {
            return;
        }

        if ((npc.getSummoner() == null) || !npc.getSummoner().isPlayer()) {
            return;
        }

        final Skill skill = skillData.getSkill();
        final Player player = npc.getSummoner().asPlayer();

        switch (skillData.getAffectScope()) {
            case PARTY: {
                if (player.isInParty()) {
                    try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                        player.getParty().collectMembers(members);
                        for (Player member : members) {
                            if (LocationUtil.checkIfInRange(skill.getAffectRange(), npc, member, true)
                                    && !member.isDead()) {
                                skill.applyEffects(player, member);
                            }
                        }
                    }
                } else {
                    if (LocationUtil.checkIfInRange(skill.getAffectRange(), npc, player, true) && !player.isDead()) {
                        skill.applyEffects(player, player);
                    }
                }
                break;
            }
            case RANGE: {
                World.forEachVisibleObjectInRange(npc, Creature.class, skill.getAffectRange(), target -> {
                    switch (skillData.getAffectObject()) {
                        case FRIEND: {
                            if (isFriendly(player, target) && !target.isDead()) {
                                skill.applyEffects(target, target);
                            }
                            break;
                        }
                        case NOT_FRIEND: {
                            if (isEnemy(player, target) && !target.isDead()) {
                                // Update PvP status
                                if (target.isPlayable()) {
                                    PvpFlag.raiseAgainst(player, target);
                                }

                                skill.applyEffects(target, target);
                            }
                            break;
                        }
                    }
                });
                break;
            }
        }

        WorldPartition.loop().schedule(this, skillData.getDelay(), TimeUnit.MILLISECONDS);
    }

    /**
     * Verifies if the character is an friend and can be affected by positive effect.
     * @param player the player
     * @param target the target
     * @return {@code true} if target can be affected by positive effect, {@code false} otherwise
     */
    private boolean isFriendly(Player player, Creature target) {
        if (target.isPlayable()) {
            final Player targetPlayer = target.asPlayer();
            if (player == targetPlayer) {
                return true;
            }

            if (player.isInPartyWith(targetPlayer)) {
                return true;
            }

            if (player.isInCommandChannelWith(targetPlayer)) {
                return true;
            }

            if (player.isInClanWith(targetPlayer)) {
                return true;
            }

            if (player.isInAllyWith(targetPlayer)) {
                return true;
            }

            if (Hostility.areOnOneSiegeSide(player, targetPlayer)) {
                return true;
            }
        }

        return false;
    }

    /**
     * Verifies if the character is an enemy and can be affected by negative effect.
     * @param player the player
     * @param target the target
     * @return {@code true} if target can be affected by negative effect, {@code false} otherwise
     */
    private boolean isEnemy(Player player, Creature target) {
        if (isFriendly(player, target)) {
            return false;
        }

        if (target instanceof TamedBeast) {
            return isEnemy(player, ((TamedBeast) target).getOwner());
        }

        if (target.isMonster()) {
            return true;
        }

        if (target.isPlayable()) {
            final Player targetPlayer = target.asPlayer();
            if (!isFriendly(player, targetPlayer)) {
                if (PvpFlag.of(targetPlayer) != 0) {
                    return true;
                }

                if (targetPlayer.getKarma() != 0) {
                    return true;
                }

                if (player.isAtWarWith(targetPlayer)) {
                    return true;
                }

                if (targetPlayer.isInsideZone(ZoneId.PVP)) {
                    return true;
                }
            }
        }

        return false;
    }
}
