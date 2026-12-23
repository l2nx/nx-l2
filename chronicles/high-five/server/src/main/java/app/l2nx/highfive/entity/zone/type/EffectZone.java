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
package app.l2nx.highfive.entity.zone.type;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.view.StatusIconsShown;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.ScratchBuffers.IntSnapshot;
import app.l2nx.highfive.entity.ScratchBuffers.Snapshot;
import app.l2nx.highfive.entity.WorldRegion;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.InstanceType;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.enums.SkillFinishType;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.ints.Int2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.List;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;

/**
 * Another type of damage zone with skills: for players, or for NPCs when {@code targetClass} says so.
 * @author Kerberos
 */
@Slf4j
@SingleWriter
public class EffectZone extends ZoneType {
    /** So many get their effects in the tick itself. */
    private static final int AT_ONCE = 200;

    /** Few, since the time is looked at only between portions, and code that runs for the first time is many times slower. */
    private static final int PORTION = 10;

    private int chance;

    private int initialDelay;
    private int reuse;
    private boolean bypassConditions;
    private boolean showDangerIcon;
    private boolean removeEffectsOnExit;
    private Int2IntLinkedOpenHashMap skills;
    private ScheduledFuture<?> task;

    /** The tick that has not reached the whole crowd yet, {@code null} when there is none. */
    private Walk walk;

    public EffectZone(int id) {
        super(id, InstanceType.Playable);
        chance = 100;
        initialDelay = 0;
        reuse = 30000;
        bypassConditions = false;
        showDangerIcon = true;
        removeEffectsOnExit = false;
    }

    public int getChance() {
        WorldPartition.assertOwner();
        return chance;
    }

    @Override
    public void setParameter(String name, String value) {
        WorldPartition.assertOwner();
        switch (name) {
            case "chance": {
                chance = Integer.parseInt(value);
                break;
            }
            case "initialDelay": {
                initialDelay = Integer.parseInt(value);
                break;
            }
            case "reuse": {
                reuse = parsePositiveParameter(name, value, reuse);
                break;
            }
            case "bypassSkillConditions": {
                bypassConditions = Boolean.parseBoolean(value);
                break;
            }
            case "maxDynamicSkillCount": {
                skills = new Int2IntLinkedOpenHashMap(Integer.parseInt(value));
                break;
            }
            case "showDangerIcon": {
                showDangerIcon = Boolean.parseBoolean(value);
                break;
            }
            case "skillIdLvl": {
                final String[] propertySplit = value.split(";");
                skills = new Int2IntLinkedOpenHashMap(propertySplit.length);
                for (String skill : propertySplit) {
                    final String[] skillSplit = skill.split("-");
                    if (skillSplit.length != 2) {
                        log.warn("Invalid config property -> skillsIdLvl \"{}\"", skill);
                    } else {
                        try {
                            skills.put(Integer.parseInt(skillSplit[0]), Integer.parseInt(skillSplit[1]));
                        } catch (NumberFormatException nfe) {
                            if (!skill.isEmpty()) {
                                log.warn(
                                        "Invalid config property -> skillsIdLvl \"{}\"{}",
                                        skillSplit[0],
                                        skillSplit[1]);
                            }
                        }
                    }
                }
                break;
            }
            case "removeEffectsOnExit": {
                removeEffectsOnExit = Boolean.parseBoolean(value);
                break;
            }
            default: {
                super.setParameter(name, value);
            }
        }
    }

    @Override
    protected boolean knowsWhoIsInsideWhileOff() {
        return true;
    }

    @Override
    public void setEnabled(boolean enabled) {
        WorldPartition.assertOwner();
        if (enabled == isEnabled()) {
            return;
        }

        super.setEnabled(enabled);
        walk = null;
        try (Snapshot<Creature> inside = ScratchBuffers.empty()) {
            collectCharactersInside(inside);
            for (Creature creature : inside) {
                if (enabled) {
                    begin(creature);
                } else {
                    end(creature);
                    if (isForNpcs()) {
                        stopEffects(creature);
                    }
                }
            }
        }
    }

    @Override
    protected void onEnter(Creature creature) {
        if (isEnabled()) {
            begin(creature);
        }
    }

    @Override
    protected void onExit(Creature creature) {
        if (isEnabled()) {
            end(creature);
        }

        if (removeEffectsOnExit && creature.isPlayer()) {
            stopEffects(creature);
        }

        if (!hasCharactersInside() && (task != null)) {
            task.cancel(true);
            task = null;
        }
    }

    private void begin(Creature creature) {
        if ((skills != null) && (task == null)) {
            task = WorldPartition.loop()
                    .scheduleAtFixedRate(new ApplySkill(), initialDelay, reuse, TimeUnit.MILLISECONDS);
        }

        if (creature instanceof Player player) {
            creature.setInsideZone(ZoneId.ALTERED, true);
            if (showDangerIcon) {
                creature.setInsideZone(ZoneId.DANGER_AREA, true);
                player.getPort().emit(StatusIconsShown.of(player));
            }
        }
    }

    private void end(Creature creature) {
        if (creature instanceof Player player) {
            creature.setInsideZone(ZoneId.ALTERED, false);
            if (showDangerIcon) {
                creature.setInsideZone(ZoneId.DANGER_AREA, false);
                if (!creature.isInsideZone(ZoneId.DANGER_AREA)) {
                    player.getPort().emit(StatusIconsShown.of(player));
                }
            }
        }
    }

    private void stopEffects(Creature creature) {
        if (skills == null) {
            return;
        }

        // Stopping an effect calls out, so the walk runs over a copy of the skill ids.
        try (IntSnapshot skillIds = ScratchBuffers.intSnapshot(skills.keySet())) {
            for (int i = 0; i < skillIds.size(); i++) {
                final int skillId = skillIds.getInt(i);
                if (!skills.containsKey(skillId)) {
                    continue;
                }

                final Skill skill = SkillData.getInstance().getSkill(skillId, skills.get(skillId));
                if ((skill != null) && creature.isAffectedBySkill(skill.getId())) {
                    creature.stopSkillEffects(SkillFinishType.REMOVED, skill.getId());
                }
            }
        }
    }

    private boolean isForNpcs() {
        return getTargetType() == InstanceType.Npc;
    }

    /** Nobody notices what an NPC gets where no player is near. */
    private boolean actsOn(Creature creature) {
        if (creature.isDead()) {
            return false;
        }

        if (!isForNpcs()) {
            return creature.isPlayer();
        }

        final WorldRegion region = creature.getWorldRegion();
        return (region != null) && region.isActive();
    }

    private void give(Creature creature, Skill skill) {
        if (!creature.isAffectedBySkill(skill.getId())) {
            skill.applyEffects(creature, creature);
        } else if (mayEndBetweenTicks(skill)) {
            final BuffInfo running = creature.getEffectList().getBuffInfoBySkillId(skill.getId());
            if (running.getSkill().getLevel() != skill.getLevel()) {
                skill.applyEffects(creature, creature);
            } else if ((running.getTime() * 1000L) < reuse) {
                running.renew();
            }
        }
    }

    /** As eleven seconds do with a tick of nine: passed over at the second tick, the effect would be gone until the third. */
    private boolean mayEndBetweenTicks(Skill skill) {
        final long lasts = skill.getAbnormalTime() * 1000L;
        return (lasts > reuse) && ((lasts % reuse) != 0);
    }

    public void addSkill(int skillId, int skillLevel) {
        WorldPartition.assertOwner();
        if (skillLevel < 1) {
            removeSkill(skillId);
            return;
        }

        if (skills == null) {
            skills = new Int2IntLinkedOpenHashMap(3);
        }

        skills.put(skillId, skillLevel);
    }

    public void removeSkill(int skillId) {
        WorldPartition.assertOwner();
        if (skills != null) {
            skills.remove(skillId);
        }
    }

    public void clearSkills() {
        WorldPartition.assertOwner();
        if (skills != null) {
            skills.clear();
        }
    }

    /** The level of the skill the zone applies, or 0 when it applies no such skill. */
    public int getSkillLevel(int skillId) {
        WorldPartition.assertOwner();
        return skills == null ? 0 : skills.get(skillId);
    }

    private class ApplySkill implements Runnable {
        protected ApplySkill() {
            if (skills == null) {
                throw new IllegalStateException("No skills defined.");
            }
        }

        @Override
        public void run() {
            if (!hasCharactersInside()) {
                if (task != null) {
                    task.cancel(false);
                    task = null;
                }
                return;
            }

            if (!isEnabled()) {
                return;
            }

            // The next tick comes for whoever this one has not reached: ticks that pile up would never end.
            if (walk != null) {
                return;
            }

            if (getCharacterCount() > AT_ONCE) {
                walk = new Walk();
                MassWork.run(MassWork.Kind.HIT, walk::next);
                return;
            }

            // Applying a skill may change the creatures inside or the skills, so both walks run over copies.
            try (Snapshot<Creature> inside = ScratchBuffers.empty();
                    IntSnapshot skillIds = ScratchBuffers.intSnapshot(skills.keySet())) {
                collectCharactersInside(inside);
                for (Creature creature : inside) {
                    giveAll(creature, skillIds);
                }
            }
        }
    }

    /** One tick over a crowd. Whoever enters meanwhile waits for the next tick. */
    private final class Walk {
        private final List<Creature> crowd = new ObjectArrayList<>();
        private int reached;

        private Walk() {
            collectCharactersInside(crowd);
        }

        private void next() {
            // The zone was switched off.
            if (walk != this) {
                return;
            }

            try (IntSnapshot skillIds = ScratchBuffers.intSnapshot(skills.keySet())) {
                final int end = Math.min(reached + PORTION, crowd.size());
                while (reached < end) {
                    final Creature creature = crowd.get(reached++);
                    if (isCharacterInZone(creature)) {
                        giveAll(creature, skillIds);
                    }
                }
            } finally {
                // Also after a failure, or the zone would never act again.
                if (walk == this) {
                    if (reached < crowd.size()) {
                        MassWork.run(MassWork.Kind.HIT, this::next);
                    } else {
                        walk = null;
                    }
                }
            }
        }
    }

    private void giveAll(Creature creature, IntSnapshot skillIds) {
        if (!actsOn(creature) || (ClockBridge.random().nextInt(100) >= chance)) {
            return;
        }

        for (int i = 0; i < skillIds.size(); i++) {
            final int skillId = skillIds.getInt(i);
            if (!skills.containsKey(skillId)) {
                continue;
            }

            final Skill skill = SkillData.getInstance().getSkill(skillId, skills.get(skillId));
            if ((skill != null) && (bypassConditions || skill.checkCondition(creature, creature, false))) {
                give(creature, skill);
            }
        }
    }
}
