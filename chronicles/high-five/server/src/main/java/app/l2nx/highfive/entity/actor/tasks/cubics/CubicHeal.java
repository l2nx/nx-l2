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
package app.l2nx.highfive.entity.actor.tasks.cubics;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.instance.Cubic;
import app.l2nx.highfive.entity.cubic.CubicSkill;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import java.util.Collections;
import lombok.extern.slf4j.Slf4j;

/**
 * Executes heal cubic actions.<br>
 * Tracks successful heal usage so consumable heal cubics respect template limits.
 * @author UnAfraid, BazookaRpm
 */
@Slf4j
@SingleWriter
public class CubicHeal implements Runnable {

    private final Cubic cubic;
    private int currentCount;

    public CubicHeal(Cubic cubic) {
        this.cubic = cubic;
    }

    @Override
    public void run() {
        WorldPartition.assertOwner();
        if (cubic == null) {
            return;
        }

        if (cubic.getOwner().isDead() || !cubic.getOwner().isOnline()) {
            cubic.getOwner().removeCubic(cubic.getId());
            cubic.getOwner().broadcastUserInfo();
            return;
        }

        try {
            if ((cubic.getCubicMaxCount() > -1) && (currentCount >= cubic.getCubicMaxCount())) {
                cubic.stopAction();
                if ((cubic.getTemplate() != null) && (cubic.getTemplate().getUseUp() > 0)) {
                    cubic.getOwner().removeCubic(cubic.getId());
                    cubic.getOwner().broadcastUserInfo();
                }
                return;
            }

            cubic.cubicTargetForHeal();
            final Creature target = cubic.getTarget();
            if ((target == null) || target.isDead()) {
                return;
            }

            final CubicSkill cubicSkill = getHealSkill(target);
            if (cubicSkill == null) {
                return;
            }

            final Skill skill = cubicSkill.getSkill();
            if ((skill == null) || ((target.getMaxHp() - target.getCurrentHp()) <= skill.getPower())) {
                return;
            }

            skill.activateSkill(cubic, Collections.singletonList(target));
            Replication.emit(
                    cubic.getOwner(),
                    SkillAnimationPlayed.of(cubic.getOwner(), target, skill.getId(), skill.getLevel(), 0));
            currentCount++;
        } catch (Exception e) {
            log.error(
                    "Cubic heal failed. cubicId: {} ownerId: {}",
                    cubic.getId(),
                    cubic.getOwner().getObjectId(),
                    e);
        }
    }

    private CubicSkill getHealSkill(Creature target) {
        if ((cubic.getTemplate() != null) && !cubic.getTemplate().validateConditions(cubic, cubic.getOwner(), target)) {
            return null;
        }

        for (CubicSkill cubicSkill : cubic.getCubicSkills()) {
            final Skill skill = cubicSkill.getSkill();
            if ((skill != null)
                    && (skill.getId() == Cubic.SKILL_CUBIC_HEAL)
                    && cubicSkill.validateConditions(cubic, cubic.getOwner(), target)) {
                return cubicSkill;
            }
        }

        return null;
    }
}
