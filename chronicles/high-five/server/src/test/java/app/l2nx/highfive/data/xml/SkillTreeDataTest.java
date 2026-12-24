/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.xml;

import static java.util.stream.Collectors.toSet;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clan.ClanSkills;
import app.l2nx.highfive.clan.ClanSubunits;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.skill.SkillSource;
import app.l2nx.highfive.skill.SkillTreeKind;
import app.l2nx.highfive.skill.Skills;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** On the skill trees of the datapack. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SkillTreeDataTest {
    private static final int METEOR = 1467;
    private static final int PROMINENCE = 1230;
    private static final int RESIDENCE_BODY = 590;
    private static final int CLAN_BODY = 370;

    private final Player player = mock(Player.class);
    private final Clan clan = mock(Clan.class);

    @ParameterizedTest(name = "skill {0} of level {1}, knows level {2}: {3}")
    @CsvSource({
        METEOR + ", 1, 0, false",
        PROMINENCE + ", 1, 0, true",
        PROMINENCE + ", 2, 0, false",
        PROMINENCE + ", 2, 1, true",
        PROMINENCE + ", 3, 1, false"
    })
    void findOffered_shouldHoldTheNextLevelOfAClassSkill_andNoSkillOfAScroll(
            int id, int level, int known, boolean offered) {
        when(player.getLevel()).thenReturn(85);
        when(player.getLearningClass()).thenReturn(PlayerClass.ARCHMAGE);
        if (known > 0) {
            final Skill skill = mock(Skill.class);
            when(skill.getLevel()).thenReturn(known);
            when(skill.getId()).thenReturn(id);
            WorldLoopExtension.runInPass(() -> Skills.add(player, SkillSource.LEARNED, skill));
        }

        assertThat(isOffered(SkillTreeKind.CLASS, id, level)).isEqualTo(offered);
    }

    @ParameterizedTest(name = "skill {0} of level {1}, clan level {2}: {3}")
    @CsvSource({
        RESIDENCE_BODY + ", 1, 11, false",
        CLAN_BODY + ", 1, 11, true",
        CLAN_BODY + ", 1, 0, false",
        CLAN_BODY + ", 3, 11, false"
    })
    void findOffered_shouldHoldAClanSkill_onlyForTheLevelOfTheClan(int id, int level, int clanLevel, boolean offered) {
        when(player.getClan()).thenReturn(clan);
        when(clan.getLevel()).thenReturn(clanLevel);
        when(clan.getSkills()).thenReturn(new ClanSkills(new ClanSubunits()));

        assertThat(isOffered(SkillTreeKind.PLEDGE, id, level)).isEqualTo(offered);
    }

    @Test
    void classSkillItemIds_shouldHoldTheItemsOfAllClasses_builtOnce() {
        final SkillTreeData trees = SkillTreeData.getInstance();

        final Set<Integer> expected = Stream.of(PlayerClass.values())
                .flatMap(playerClass -> trees.getCompleteClassSkillTree(playerClass).values().stream())
                .flatMap(skill -> skill.getRequiredItems().stream())
                .map(ItemHolder::getId)
                .collect(toSet());

        assertThat(expected).isNotEmpty();
        assertThat(trees.getClassSkillItemIds())
                .containsExactlyInAnyOrderElementsOf(expected)
                .isSameAs(trees.getClassSkillItemIds());
    }

    private boolean isOffered(SkillTreeKind type, int id, int level) {
        return WorldLoopExtension.callInPass(
                () -> SkillTreeData.getInstance().findOffered(type, id, level, player) != null);
    }
}
