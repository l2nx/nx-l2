/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.enums.SkillFinishType;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SkillsTest {
    private static final int SKILL = 28;

    private final Creature creature = mock(Creature.class);

    @Nested
    class Levels {
        /** Whatever comes and goes, and in whatever order: what counts follows from what is given now. */
        @Test
        void known_shouldFollowFromWhatIsGivenNow_afterAnyChanges() {
            final Random random = new Random(1);
            final Map<SkillSource, Map<Integer, Skill>> model = new HashMap<>();
            final SkillSource[] sources = SkillSource.values();

            for (int i = 0; i < 5_000; i++) {
                final SkillSource source = sources[random.nextInt(sources.length)];
                final Skill skill = skill(1 + random.nextInt(4), 1 + random.nextInt(3));
                final Map<Integer, Skill> ofSource = model.computeIfAbsent(source, _ -> new HashMap<>());
                WorldLoopExtension.runInPass(() -> {
                    switch (random.nextInt(4)) {
                        case 0 -> {
                            ofSource.clear();
                            ofSource.put(skill.getId(), skill);
                            Skills.grant(creature, source, List.of(skill));
                        }
                        case 1 -> {
                            ofSource.clear();
                            Skills.revoke(creature, source);
                        }
                        case 2 -> {
                            ofSource.put(skill.getId(), skill);
                            Skills.add(creature, source, skill);
                        }
                        default -> {
                            ofSource.remove(skill.getId());
                            Skills.remove(creature, source, skill.getId());
                        }
                    }
                });

                assertThat(levels(WorldLoopExtension.callInPass(() -> Skills.all(creature))
                                .values()))
                        .isEqualTo(expected(model));
            }
        }

        private static Map<Integer, Integer> expected(Map<SkillSource, Map<Integer, Skill>> model) {
            final Map<Integer, Integer> levels = new HashMap<>();
            model.values()
                    .forEach(skills ->
                            skills.values().forEach(skill -> levels.merge(skill.getId(), skill.getLevel(), Math::max)));
            return levels;
        }

        private static Map<Integer, Integer> levels(Collection<Skill> skills) {
            return skills.stream().collect(Collectors.toMap(Skill::getId, Skill::getLevel));
        }
    }

    @Nested
    class Passives {
        @Test
        void grant_shouldApplyAPassiveOnce_whenTwoSourcesGiveTheSame() {
            final Skill passive = passive(1);

            grant(SkillSource.LEARNED, passive);
            when(creature.isAffectedBySkill(SKILL)).thenReturn(true);
            grant(SkillSource.CLAN, passive);
            grant(SkillSource.CLAN);

            verify(passive, times(1)).applyEffects(creature, creature, false, true, false, 0);
            verify(creature, never()).stopSkillEffects(any(), anyInt());
        }

        @Test
        void grant_shouldReplaceTheEffects_whenTheLevelRises() {
            final Skill higher = passive(2);
            grant(SkillSource.LEARNED, passive(1));

            grant(SkillSource.CLAN, higher);

            verify(creature).stopSkillEffects(SkillFinishType.NORMAL, SKILL);
            verify(higher).applyEffects(creature, creature, false, true, false, 0);
        }

        @Test
        void grant_shouldTryAgain_whenAKnownPassiveIsNotInEffect() {
            final Skill passive = passive(1);
            grant(SkillSource.LEARNED, passive);

            grant(SkillSource.LEARNED, passive);

            verify(passive, times(2)).applyEffects(creature, creature, false, true, false, 0);
        }

        @Test
        void revoke_shouldEndTheEffects_whenNobodyElseGivesThePassive() {
            grant(SkillSource.LEARNED, passive(1));

            grant(SkillSource.LEARNED);

            verify(creature).stopSkillEffects(SkillFinishType.REMOVED, SKILL);
            assertThat(known()).isNull();
        }
    }

    @Test
    void remove_shouldLeaveTheEffectsOfAnActiveSkill_ofAnItem() {
        grant(SkillSource.ITEM, skill(SKILL, 1));

        WorldLoopExtension.runInPass(() -> Skills.remove(creature, SkillSource.ITEM, SKILL));

        verify(creature, never()).stopSkillEffects(any(), anyInt());
        assertThat(known()).isNull();
    }

    @Test
    void revoke_shouldEndAToggle_whenOnlyALowerLevelIsLeft() {
        final Skill high = skill(SKILL, 2);
        when(high.isToggle()).thenReturn(true);
        grant(SkillSource.LEARNED, skill(SKILL, 1));
        grant(SkillSource.TRANSFORMATION, high);

        grant(SkillSource.TRANSFORMATION);

        verify(creature).stopSkillEffects(SkillFinishType.NORMAL, SKILL);
    }

    @Test
    void levelFrom_shouldBeTheLevelOfTheSource_whereAHigherOneCounts() {
        grant(SkillSource.LEARNED, skill(SKILL, 1));
        grant(SkillSource.TRANSFORMATION, skill(SKILL, 2));

        final int actual = WorldLoopExtension.callInPass(() -> Skills.levelFrom(creature, SkillSource.LEARNED, SKILL));

        assertThat(actual).isEqualTo(1);
    }

    @Test
    void shownAs_shouldFindASkillByTheIdTheClientShows() {
        final Skill skill = skill(SKILL, 1);
        when(skill.getDisplayId()).thenReturn(7);
        grant(SkillSource.LEARNED, skill);

        assertThat(WorldLoopExtension.callInPass(() -> Skills.shownAs(creature, 7)))
                .isSameAs(skill);
    }

    private void grant(SkillSource source, Skill... skills) {
        WorldLoopExtension.runInPass(() -> Skills.grant(creature, source, List.of(skills)));
    }

    private Skill known() {
        return WorldLoopExtension.callInPass(() -> Skills.known(creature, SKILL));
    }

    private static Skill passive(int level) {
        final Skill skill = skill(SKILL, level);
        when(skill.isPassive()).thenReturn(true);
        return skill;
    }

    private static Skill skill(int id, int level) {
        final Skill skill = mock(Skill.class);
        when(skill.getId()).thenReturn(id);
        when(skill.getLevel()).thenReturn(level);
        return skill;
    }
}
