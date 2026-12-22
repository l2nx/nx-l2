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
package app.l2nx.highfive.entity.actor.tasks.creature;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.Collections;
import java.util.List;

/**
 * Task dedicated to magic use of character
 * @author xban1x
 */
@SingleWriter
public class MagicUseTask implements Runnable {
    private final Creature creature;

    private List<WorldObject> targets;

    private final Skill skill;

    private int count;

    private int skillTime;

    private int phase;

    private final boolean simultaneous;

    public MagicUseTask(Creature creature, List<WorldObject> targets, Skill s, int hit, boolean simultaneous) {
        this.creature = creature;
        this.targets = readOnly(targets);
        skill = s;
        count = 0;
        phase = 1;
        skillTime = hit;
        this.simultaneous = simultaneous;
    }

    // A view, not a copy: nothing changes a target list once the cast has handed it over.
    private static List<WorldObject> readOnly(List<WorldObject> targets) {
        return targets == null ? null : Collections.unmodifiableList(targets);
    }

    /** Read-only, or {@code null} when the cast has no target list. */
    public List<WorldObject> getTargets() {
        WorldPartition.assertOwner();
        return targets;
    }

    public void setTargets(List<WorldObject> targets) {
        WorldPartition.assertOwner();
        this.targets = readOnly(targets);
    }

    /**
     * Drops the targets that left the world or went to another instance.
     *
     * @return whether the cast had targets and none is left
     */
    public boolean dropLostTargets() {
        WorldPartition.assertOwner();
        if ((targets == null) || targets.isEmpty()) {
            return false;
        }

        setTargets(targets.stream().filter(creature::isInWorldWith).toList());
        return targets.isEmpty();
    }

    public Skill getSkill() {
        WorldPartition.assertOwner();
        return skill;
    }

    public int getCount() {
        WorldPartition.assertOwner();
        return count;
    }

    public void setCount(int count) {
        WorldPartition.assertOwner();
        this.count = count;
    }

    public int getSkillTime() {
        WorldPartition.assertOwner();
        return skillTime;
    }

    public void setSkillTime(int skillTime) {
        WorldPartition.assertOwner();
        this.skillTime = skillTime;
    }

    public int getPhase() {
        WorldPartition.assertOwner();
        return phase;
    }

    public void setPhase(int phase) {
        WorldPartition.assertOwner();
        this.phase = phase;
    }

    public boolean isSimultaneous() {
        WorldPartition.assertOwner();
        return simultaneous;
    }

    @Override
    public void run() {
        WorldPartition.assertOwner();
        if (creature == null) {
            return;
        }

        switch (phase) {
            case 1: {
                creature.onMagicLaunchedTimer(this);
                break;
            }
            case 2: {
                creature.onMagicHitTimer(this);
                break;
            }
            case 3: {
                creature.onMagicFinalizer(this);
                break;
            }
        }
    }
}
