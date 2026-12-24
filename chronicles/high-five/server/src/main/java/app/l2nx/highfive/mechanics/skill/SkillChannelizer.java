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
package app.l2nx.highfive.mechanics.skill;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ShotType;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.pvp.PvpFlag;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.skill.view.CastLaunched;
import app.l2nx.highfive.util.LocationUtil;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;

/**
 * Skill Channelizer implementation.
 * @author UnAfraid
 */
@Slf4j
@SingleWriter
public class SkillChannelizer implements Runnable {
    private final Creature channelizer;

    private List<Creature> channelized;

    private Skill skill;

    private ScheduledFuture<?> task = null;

    public SkillChannelizer(Creature channelizer) {
        this.channelizer = channelizer;
    }

    public boolean hasChannelized() {
        WorldPartition.assertOwner();
        return channelized != null;
    }

    public void startChanneling(Skill skill) {
        WorldPartition.assertOwner();
        // Verify for same status.
        if (isChanneling()) {
            log.warn("Character: {} is attempting to channel skill but he already does!", channelizer);
            return;
        }

        // Start channeling.
        this.skill = skill;
        final long tickInterval = skill.getChannelingTickInterval();
        if (tickInterval > 0) {
            task = WorldPartition.loop()
                    .scheduleAtFixedRate(
                            this, skill.getChannelingTickInitialDelay(), tickInterval, TimeUnit.MILLISECONDS);
        } else {
            // A skill without a tick interval channels once, the world loop rejects a period of zero.
            task = WorldPartition.loop().schedule(this, skill.getChannelingTickInitialDelay(), TimeUnit.MILLISECONDS);
        }
    }

    public void stopChanneling() {
        WorldPartition.assertOwner();
        // Verify for same status.
        if (!isChanneling()) {
            log.warn("Character: {} is attempting to stop channel skill but he does not!", channelizer);
            return;
        }

        // Cancel the task and unset it.
        task.cancel(true);
        task = null;

        // Cancel target channelization and unset it.
        if (channelized != null) {
            for (Creature creature : channelized) {
                creature.getSkillChannelized().removeChannelizer(skill.getChannelingSkillId(), channelizer);
            }

            channelized = null;
        }

        // unset skill.
        skill = null;
    }

    // A target that left the area must lose this channelizer, or its death would abort a later cast of the caster.
    void retarget(int channelingSkillId, List<Creature> targets) {
        if (channelized != null) {
            for (Creature creature : channelized) {
                if (!targets.contains(creature)) {
                    creature.getSkillChannelized().removeChannelizer(channelingSkillId, channelizer);
                }
            }
        }

        for (Creature creature : targets) {
            creature.getSkillChannelized().addChannelizer(channelingSkillId, channelizer);
        }

        channelized = targets;
    }

    public boolean isChanneling() {
        WorldPartition.assertOwner();
        return task != null;
    }

    @Override
    public void run() {
        WorldPartition.assertOwner();
        if (!isChanneling()) {
            return;
        }

        final Skill skill = this.skill;
        if (skill == null) {
            return;
        }

        try {
            if (skill.getMpPerChanneling() > 0) {
                // Validate mana per tick.
                if (channelizer.getCurrentMp() < skill.getMpPerChanneling()) {
                    if (channelizer.isPlayer()) {
                        channelizer.tell(MessageKey.YOUR_SKILL_WAS_DEACTIVATED_DUE_TO_LACK_OF_MP);
                    }

                    channelizer.abortCast();
                    return;
                }

                // Reduce mana per tick.
                channelizer.reduceCurrentMp(skill.getMpPerChanneling());
            }

            // Apply channeling skills on the targets.
            if (skill.getChannelingSkillId() > 0) {
                final Skill baseSkill = SkillData.getInstance().getSkill(skill.getChannelingSkillId(), 1);
                if (baseSkill == null) {
                    log.warn("Skill {} couldn't find effect id skill: {} !", skill, skill.getChannelingSkillId());
                    channelizer.abortCast();
                    return;
                }

                final List<Creature> targetList = new ArrayList<>();
                for (WorldObject chars : skill.getTargetList(channelizer)) {
                    if (chars.isCreature()) {
                        targetList.add(chars.asCreature());
                    }
                }

                retarget(skill.getChannelingSkillId(), targetList);
                if (targetList.isEmpty()) {
                    return;
                }

                for (Creature creature : channelized) {
                    if (!LocationUtil.checkIfInRange(skill.getEffectRange(), channelizer, creature, true)) {
                        continue;
                    } else if (!Geo.canSee(channelizer, creature)) {
                        continue;
                    } else {
                        final int maxSkillLevel = SkillData.getInstance().getMaxLevel(skill.getChannelingSkillId());
                        final int skillLevel = Math.min(
                                creature.getSkillChannelized().getChannerlizersSize(skill.getChannelingSkillId()),
                                maxSkillLevel);
                        if (skillLevel == 0) {
                            continue;
                        }

                        final BuffInfo info =
                                creature.getEffectList().getBuffInfoBySkillId(skill.getChannelingSkillId());
                        if ((info == null) || (info.getSkill().getLevel() < skillLevel)) {
                            final Skill channelingSkill =
                                    SkillData.getInstance().getSkill(skill.getChannelingSkillId(), skillLevel);
                            if (channelingSkill == null) {
                                log.warn("Non existent channeling skill requested: {}", skill);
                                channelizer.abortCast();
                                return;
                            }

                            // Update PvP status
                            if (creature.isPlayable()
                                    && (channelizer instanceof Player player)
                                    && channelingSkill.hasNegativeEffect()) {
                                PvpFlag.raiseAgainst(player, creature);
                            }

                            channelingSkill.applyEffects(channelizer, creature);

                            // Reduce shots.
                            if (skill.useSpiritShot()) {
                                channelizer.setChargedShot(
                                        channelizer.isChargedShot(ShotType.BLESSED_SPIRITSHOTS)
                                                ? ShotType.BLESSED_SPIRITSHOTS
                                                : ShotType.SPIRITSHOTS,
                                        false);
                            } else {
                                channelizer.setChargedShot(ShotType.SOULSHOTS, false);
                            }

                            // Shots are re-charged every cast.
                            channelizer.rechargeShots(skill.useSoulShot(), skill.useSpiritShot());
                        }

                        if (skill.hasNegativeEffect()) {
                            Replication.attacked(channelizer, creature);
                        }
                        final List<Creature> target = List.of(creature);
                        Replication.emit(
                                channelizer,
                                CastLaunched.of(channelizer, skill.getId(), skill.getLevel(), target),
                                target);
                    }
                }
            }
        } catch (Exception e) {
            log.warn(
                    "Error while channelizing skill: {} channelizer: {} channelized: {}; ",
                    skill,
                    channelizer,
                    channelized,
                    e);
        }
    }
}
