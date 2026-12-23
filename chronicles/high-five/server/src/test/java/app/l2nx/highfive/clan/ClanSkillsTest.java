/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ClanSkillsTest {
    private static final int FIRE_SQUAD = 611;

    private final ClanSubunits subunits = new ClanSubunits();
    private final ClanSkills skills = new ClanSkills(subunits);

    private static Skill skill(int id, int level) {
        final Skill skill = mock(Skill.class);
        when(skill.getId()).thenReturn(id);
        when(skill.getLevel()).thenReturn(level);
        return skill;
    }

    @Test
    void add_shouldKeepTheOrder_andReplaceTheLowerLevel() {
        final Skill second = skill(2, 1);
        final Skill first = skill(1, 1);
        final Skill better = skill(2, 2);

        final List<Skill> actual = WorldLoopExtension.callInPass(() -> {
            List.of(second, first, better).forEach(skill -> skills.add(ClanSkills.CLAN_WIDE, skill));
            return skills.getOfTheClan();
        });

        assertThat(actual).containsExactly(better, first);
    }

    // The unit comes from the client. The guard is there and knows the first level, the main unit knows nothing.
    @ParameterizedTest(name = "unit {0}, level {1}")
    @CsvSource({
        "0, 1, true",
        "0, 2, false",
        "100, 1, false",
        "100, 2, true",
        "100, 3, false",
        "200, 1, false",
        "-1, 1, false",
        "7, 1, false"
    })
    void unit_shouldLearnOnlyTheNextLevel_andOnlyWhenTheClanHasIt(int unit, int level, boolean next) {
        final Skill known = skill(FIRE_SQUAD, 1);

        final boolean actual = WorldLoopExtension.callInPass(() -> {
            subunits.add(new ClanSubunit(Clan.SUBUNIT_ACADEMY, "Academy", 0));
            subunits.add(new ClanSubunit(Clan.SUBUNIT_ROYAL1, "Guard", 0));
            skills.add(Clan.SUBUNIT_ROYAL1, known);
            return skills.isNextForUnit(unit, FIRE_SQUAD, level);
        });

        assertThat(actual).isEqualTo(next);
    }
}
