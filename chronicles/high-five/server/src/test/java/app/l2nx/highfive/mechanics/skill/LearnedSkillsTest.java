/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.skill;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.persistence.aggregate.Snapshot;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.character.model.CharacterSkill;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@ResourceLock(WorldLoopExtension.LOCK)
class LearnedSkillsTest {
    private static final UUID CHARACTER_ID = new UUID(0, 1);

    private final Player player = mock(Player.class);

    private static CharacterSkill row(int classIndex, int skillId, int level) {
        return CharacterSkill.builder()
                .id(CharacterSkill.Key.builder()
                        .characterId(CHARACTER_ID)
                        .classIndex(classIndex)
                        .skillId(skillId)
                        .build())
                .skillLevel(level)
                .build();
    }

    private static Skill skill(int id, int level) {
        final Skill skill = mock(Skill.class);
        when(skill.getId()).thenReturn(id);
        when(skill.getLevel()).thenReturn(level);
        return skill;
    }

    @BeforeEach
    void setUp() {
        when(player.getCharacterId()).thenReturn(CHARACTER_ID);
    }

    @Test
    void change_shouldReplaceTheState_andOnlyTheClassItIsAbout() {
        final Skill stronger = skill(3, 2);
        final Skill other = skill(4, 1);

        WorldLoopExtension.runInPass(() -> {
            LearnedSkills.load(player, Map.of(0, List.of(row(0, 3, 1)), 1, List.of(row(1, 3, 7))));
            final Object loaded = LearnedSkills.state(player);

            LearnedSkills.learn(player, 0, List.of(stronger, other));

            assertThat(LearnedSkills.rows(player)).containsExactlyInAnyOrder(row(0, 3, 2), row(0, 4, 1), row(1, 3, 7));
            assertThat(LearnedSkills.state(player)).isNotSameAs(loaded);

            LearnedSkills.forget(player, 0, 3);
            LearnedSkills.forgetClass(player, 1);

            assertThat(LearnedSkills.rows(player)).containsExactly(row(0, 4, 1));
        });
    }

    /** The save builds the rows off the loop while the game goes on. */
    @Test
    void take_shouldGiveTheRowsOfTheMoment_whenTheSkillsChangeMeanwhile() {
        final Skill stronger = skill(3, 2);

        WorldLoopExtension.runInPass(() -> {
            LearnedSkills.load(player, Map.of(0, List.of(row(0, 3, 1), row(0, 4, 1)), 1, List.of(row(1, 3, 7))));
            final Snapshot<CharacterSkill.Key, CharacterSkill> taken = LearnedSkills.take(player);

            LearnedSkills.learn(player, 0, List.of(stronger));
            LearnedSkills.forget(player, 0, 4);
            LearnedSkills.forgetClass(player, 1);

            assertThat(taken.rows(_ -> null).values())
                    .containsExactlyInAnyOrder(row(0, 3, 1), row(0, 4, 1), row(1, 3, 7));
        });
    }

    @Test
    void levels_shouldStayAsTheyWere_whenASkillIsForgottenMeanwhile() {
        WorldLoopExtension.runInPass(() -> {
            LearnedSkills.load(player, Map.of(0, List.of(row(0, 3, 1), row(0, 4, 1))));
            final Map<Integer, Integer> levels = LearnedSkills.levels(player, 0);

            LearnedSkills.forget(player, 0, 3);

            assertThat(levels).containsOnlyKeys(3, 4);
        });
    }

    @Test
    void change_shouldKeepTheState_whenNothingChanges() {
        final Skill known = skill(3, 1);

        WorldLoopExtension.runInPass(() -> {
            LearnedSkills.load(player, Map.of(0, List.of(row(0, 3, 1))));
            final Object loaded = LearnedSkills.state(player);

            LearnedSkills.learn(player, 0, List.of(known));
            LearnedSkills.forget(player, 0, 99);
            LearnedSkills.forgetClass(player, 2);

            assertThat(LearnedSkills.state(player)).isSameAs(loaded);
        });
    }
}
