/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.mechanics.skill.Skill;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Which skills and items of a creature are not ready. A cooldown is shown to the client and saved; a skill that is held
 * back is neither.
 */
public final class Cooldowns {
    private static final ComponentKey<RunningCooldowns> RUNNING_COOLDOWNS = ComponentKey.of(RunningCooldowns.class);

    private Cooldowns() {}

    public static void start(Creature creature, Skill skill, long millis) {
        put(creature, skill, Cooldown.startingNow(millis));
    }

    /** One that was saved. */
    public static void resume(Creature creature, Skill skill, long wholeMillis, Instant endsAt) {
        put(creature, skill, Cooldown.endingAt(wholeMillis, endsAt));
    }

    private static void put(Creature creature, Skill skill, Cooldown time) {
        final int hash = skill.getReuseHashCode();
        attached(creature).skills.put(hash, new SkillCooldown(hash, skill.getId(), skill.getLevel(), time));
    }

    public static void start(Creature creature, Item item, long millis) {
        put(creature, item, Cooldown.startingNow(millis));
    }

    /** One that was saved. */
    public static void resume(Creature creature, Item item, long wholeMillis, Instant endsAt) {
        put(creature, item, Cooldown.endingAt(wholeMillis, endsAt));
    }

    private static void put(Creature creature, Item item, Cooldown time) {
        final Map<UUID, ItemCooldown> items = attached(creature).items;
        final long now = ClockBridge.gameMillis();
        // An item that is used up or given away never starts its next one.
        items.values().removeIf(cooldown -> !cooldown.time().isRunningAt(now));
        items.put(
                item.getPersistentId(),
                ItemCooldown.builder()
                        .itemId(item.getPersistentId())
                        .itemHandle(item.getObjectId())
                        .itemTemplateId(item.getId())
                        .group(item.getSharedReuseGroup())
                        .time(time)
                        .build());
    }

    /** Not told to the client: too short to show, or a skill set off by a blow. */
    public static void holdBack(Creature creature, Skill skill, long millis) {
        attached(creature).heldBack.put(skill.getReuseHashCode(), ClockBridge.gameMillis() + millis);
    }

    /** Until {@link #end}. */
    public static void holdBack(Creature creature, Skill skill) {
        attached(creature).heldBack.put(skill.getReuseHashCode(), Long.MAX_VALUE);
    }

    /** The skill is ready, whatever kept it from being so. */
    public static void end(Creature creature, Skill skill) {
        final RunningCooldowns running = RUNNING_COOLDOWNS.get(creature);
        if (running != null) {
            running.skills.remove(skill.getReuseHashCode());
            running.heldBack.remove(skill.getReuseHashCode());
        }
    }

    /** Every skill is ready; the items keep their cooldowns. */
    public static void endOfSkills(Creature creature) {
        final RunningCooldowns running = RUNNING_COOLDOWNS.get(creature);
        if (running != null) {
            running.skills.clear();
            running.heldBack.clear();
        }
    }

    /** Neither on cooldown nor held back, and the skills are not turned off. */
    public static boolean isReady(Creature creature, Skill skill) {
        final RunningCooldowns running = RUNNING_COOLDOWNS.get(creature);
        if (running == null) {
            return true;
        }
        if (running.allOff) {
            return false;
        }
        final int hash = skill.getReuseHashCode();
        final long now = ClockBridge.gameMillis();
        final SkillCooldown cooldown = running.skills.get(hash);
        return (cooldown == null || !cooldown.time().isRunningAt(now))
                && running.heldBack.getOrDefault(hash, Long.MIN_VALUE) < now;
    }

    /** The last one of the skill, over or not; {@code null} for none. */
    public static Cooldown of(Creature creature, Skill skill) {
        final RunningCooldowns running = RUNNING_COOLDOWNS.get(creature);
        final SkillCooldown cooldown = running == null ? null : running.skills.get(skill.getReuseHashCode());
        return cooldown == null ? null : cooldown.time();
    }

    /** Zero for a skill without a cooldown, one that is held back included. */
    public static long leftMillis(Creature creature, Skill skill) {
        final Cooldown cooldown = of(creature, skill);
        return cooldown == null ? 0 : cooldown.leftMillis();
    }

    /** Of the item itself, zero for none. */
    public static long leftMillis(Creature creature, Item item) {
        final RunningCooldowns running = RUNNING_COOLDOWNS.get(creature);
        final ItemCooldown cooldown = running == null ? null : running.items.get(item.getPersistentId());
        return cooldown == null ? 0 : cooldown.time().leftMillis();
    }

    /** Of an item of the same group, zero for none. */
    public static long leftMillisOfGroup(Creature creature, int group) {
        final RunningCooldowns running = RUNNING_COOLDOWNS.get(creature);
        if (running == null || group <= 0) {
            return 0;
        }
        for (ItemCooldown cooldown : running.items.values()) {
            final long left = cooldown.group() == group ? cooldown.time().leftMillis() : 0;
            if (left > 0) {
                return left;
            }
        }
        return 0;
    }

    /** Those that run at that moment of game time. */
    public static List<SkillCooldown> ofSkills(Creature creature, long gameMillis) {
        final RunningCooldowns running = RUNNING_COOLDOWNS.get(creature);
        return running == null
                ? List.of()
                : running.skills.values().stream()
                        .filter(cooldown -> cooldown.time().isRunningAt(gameMillis))
                        .toList();
    }

    /** Those that run at that moment of game time. */
    public static List<ItemCooldown> ofItems(Creature creature, long gameMillis) {
        final RunningCooldowns running = RUNNING_COOLDOWNS.get(creature);
        return running == null
                ? List.of()
                : running.items.values().stream()
                        .filter(cooldown -> cooldown.time().isRunningAt(gameMillis))
                        .toList();
    }

    /** No skill may be used until {@link #turnSkillsOn}, whether it is ready or not. */
    public static void turnSkillsOff(Creature creature) {
        attached(creature).allOff = true;
    }

    public static void turnSkillsOn(Creature creature) {
        final RunningCooldowns running = RUNNING_COOLDOWNS.get(creature);
        if (running != null) {
            running.allOff = false;
        }
    }

    public static boolean areSkillsOff(Creature creature) {
        final RunningCooldowns running = RUNNING_COOLDOWNS.get(creature);
        return running != null && running.allOff;
    }

    private static RunningCooldowns attached(Creature creature) {
        final RunningCooldowns running = RUNNING_COOLDOWNS.get(creature);
        if (running != null) {
            return running;
        }
        final RunningCooldowns first = new RunningCooldowns();
        RUNNING_COOLDOWNS.attach(creature, first);
        return first;
    }
}
