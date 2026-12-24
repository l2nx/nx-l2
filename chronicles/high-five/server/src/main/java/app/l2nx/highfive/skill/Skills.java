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
package app.l2nx.highfive.skill;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.enums.SkillFinishType;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectLists;
import it.unimi.dsi.fastutil.objects.Reference2ObjectArrayMap;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * The skills a creature knows, by who gives them. Of several levels the highest counts; a level that goes brings back the
 * next one.
 */
public final class Skills {
    private static final ComponentKey<KnownSkills> KNOWN_SKILLS = ComponentKey.of(KnownSkills.class);

    private Skills() {}

    /** By skill id. */
    private static final class KnownSkills {
        /** The one of each skill that counts. The window of the client shows them in the order of this map. */
        final Int2ObjectOpenHashMap<Skill> counting = new Int2ObjectOpenHashMap<>();

        final Map<SkillSource, Int2ObjectMap<Skill>> given = new Reference2ObjectArrayMap<>(1);

        Int2ObjectMap<Skill> of(SkillSource source) {
            return given.getOrDefault(source, Int2ObjectMaps.emptyMap());
        }

        /** @return the highest level of all sources, {@code null} when nobody gives the skill */
        Skill choose(int skillId) {
            Skill highest = null;
            for (Int2ObjectMap<Skill> skills : given.values()) {
                final Skill skill = skills.get(skillId);
                if ((skill != null) && ((highest == null) || (skill.getLevel() > highest.getLevel()))) {
                    highest = skill;
                }
            }
            return highest;
        }
    }

    /**
     * Replaces all that the source gave before. Of one skill given twice the higher level is taken.
     *
     * @return whether the source gives something else than before
     */
    public static boolean grant(Creature creature, SkillSource source, Collection<Skill> skills) {
        WorldPartition.assertOwner();
        final KnownSkills known = attached(creature);
        final Int2ObjectMap<Skill> before = known.of(source);
        final Int2ObjectOpenHashMap<Skill> now = new Int2ObjectOpenHashMap<>(skills.size());
        for (Skill skill : skills) {
            now.merge(skill.getId(), skill, (one, other) -> one.getLevel() >= other.getLevel() ? one : other);
        }
        if (now.isEmpty()) {
            known.given.remove(source);
        } else {
            known.given.put(source, now);
        }

        before.keySet()
                .intStream()
                .filter(id -> !now.containsKey(id))
                .forEach(id -> settle(creature, known, id, source.endsEffects()));
        // In the order given: a passive may ask for one before it.
        skills.forEach(skill -> settle(creature, known, skill.getId(), source.endsEffects()));
        return !now.equals(before);
    }

    /** To a new NPC. All of a template share its read-only map: there are tens of thousands of them. */
    public static void grantTemplate(Creature npc, Int2ObjectMap<Skill> skills) {
        WorldPartition.assertOwner();
        if (skills.isEmpty()) {
            return;
        }
        final KnownSkills known = attached(npc);
        known.given.put(SkillSource.TEMPLATE, skills);
        skills.values().forEach(skill -> settle(npc, known, skill.getId(), true));
    }

    public static boolean revoke(Creature creature, SkillSource source) {
        return grant(creature, source, List.of());
    }

    /** One more skill of the source, or another level of one that it gives already. */
    public static void add(Creature creature, SkillSource source, Skill skill) {
        WorldPartition.assertOwner();
        final KnownSkills known = attached(creature);
        known.given.computeIfAbsent(source, _ -> new Int2ObjectOpenHashMap<>()).put(skill.getId(), skill);
        settle(creature, known, skill.getId(), source.endsEffects());
    }

    /** One skill less of the source. */
    public static void remove(Creature creature, SkillSource source, int skillId) {
        WorldPartition.assertOwner();
        final KnownSkills known = attached(creature);
        final Int2ObjectMap<Skill> given = known.of(source);
        if (!given.containsKey(skillId)) {
            return;
        }
        given.remove(skillId);
        if (given.isEmpty()) {
            known.given.remove(source);
        }
        settle(creature, known, skillId, source.endsEffects());
    }

    /** Puts a known passive into effect whose condition is met by now. */
    public static void renew(Creature creature, int skillId) {
        WorldPartition.assertOwner();
        settle(creature, attached(creature), skillId, true);
    }

    /** @return {@code null} when the creature does not know the skill */
    public static Skill known(Creature creature, int skillId) {
        final KnownSkills known = KNOWN_SKILLS.get(creature);
        return known == null ? null : known.counting.get(skillId);
    }

    /** What the source gives, also where another level counts. A copy, by skill id. */
    public static Map<Integer, Skill> from(Creature creature, SkillSource source) {
        final KnownSkills known = KNOWN_SKILLS.get(creature);
        return known == null ? Map.of() : new Int2ObjectOpenHashMap<>(known.of(source));
    }

    /**
     * The level the source gives, also where another one counts. What a player may learn or enchant follows from the level
     * learned, never from the one that counts.
     *
     * @return 0 when the source does not give the skill
     */
    public static int levelFrom(Creature creature, SkillSource source, int skillId) {
        final KnownSkills known = KNOWN_SKILLS.get(creature);
        final Skill skill = known == null ? null : known.of(source).get(skillId);
        return skill == null ? 0 : skill.getLevel();
    }

    /** @return a known skill the client shows under another id than its own, {@code null} when there is none */
    public static Skill shownAs(Creature creature, int displayId) {
        final KnownSkills known = KNOWN_SKILLS.get(creature);
        if (known == null) {
            return null;
        }
        return known.counting.values().stream()
                .filter(skill -> skill.getDisplayId() == displayId)
                .findFirst()
                .orElse(null);
    }

    /** A copy, by skill id. */
    public static Map<Integer, Skill> all(Creature creature) {
        final KnownSkills known = KNOWN_SKILLS.get(creature);
        return known == null ? new Int2ObjectOpenHashMap<>() : new Int2ObjectOpenHashMap<>(known.counting);
    }

    /** A copy, for a walk that may change what is known. */
    public static List<Skill> list(Creature creature) {
        final KnownSkills known = KNOWN_SKILLS.get(creature);
        return known == null ? List.of() : ObjectLists.unmodifiable(new ObjectArrayList<>(known.counting.values()));
    }

    // The one place where a skill comes, changes its level or goes.
    private static void settle(Creature creature, KnownSkills known, int skillId, boolean endsEffects) {
        final Skill before = known.counting.get(skillId);
        final Skill now = known.choose(skillId);
        if (now == null) {
            if (before != null) {
                known.counting.remove(skillId);
                Casts.breakOff(creature, skillId);
                if (endsEffects || before.isToggle() || before.isPassive()) {
                    creature.stopSkillEffects(SkillFinishType.REMOVED, skillId);
                }
            }
            return;
        }

        if (now != before) {
            known.counting.put(skillId, now);
            // A toggle that runs on would keep a level that nobody gives any more.
            if ((before != null)
                    && (before.isPassive() || (before.isToggle() && (now.getLevel() < before.getLevel())))) {
                creature.stopSkillEffects(SkillFinishType.NORMAL, skillId);
            }
        } else if (creature.isAffectedBySkill(skillId)) {
            return;
        }
        // Also one known before whose condition was not met then.
        if (now.isPassive()) {
            now.applyEffects(creature, creature, false, true, false, 0);
        }
    }

    private static KnownSkills attached(Creature creature) {
        KnownSkills known = KNOWN_SKILLS.get(creature);
        if (known == null) {
            known = new KnownSkills();
            KNOWN_SKILLS.attach(creature, known);
        }
        return known;
    }
}
