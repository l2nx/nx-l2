/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.residence.view;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.residences.AuctionableHall;
import app.l2nx.highfive.entity.residences.ClanHall;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ClanHallDecorationShownTest {
    private final AuctionableHall hall = mock(AuctionableHall.class);

    private void pays(int function, int level) {
        final ClanHall.ClanHallFunction paid = mock(ClanHall.ClanHallFunction.class);
        when(paid.getLevel()).thenReturn(level);
        when(hall.getFunction(function)).thenReturn(paid);
    }

    /** One level below the rich look, and the first level of it. */
    @ParameterizedTest(name = "grade {0}")
    @CsvSource({"0, 220, 25, 25, 2", "1, 160, 25, 30, 4", "2, 260, 30, 40, 5", "3, 300, 40, 50, 8"})
    void of_shouldBeRichFromALevelThatDependsOnTheGrade(int grade, int hp, int mp, int exp, int support) {
        when(hall.getGrade()).thenReturn(grade);
        pays(ClanHall.FUNC_RESTORE_HP, hp - 1);
        pays(ClanHall.FUNC_RESTORE_MP, mp - 1);
        pays(ClanHall.FUNC_RESTORE_EXP, exp - 1);
        pays(ClanHall.FUNC_SUPPORT, support - 1);
        final ClanHallDecorationShown plain = ClanHallDecorationShown.of(hall);
        pays(ClanHall.FUNC_RESTORE_HP, hp);
        pays(ClanHall.FUNC_RESTORE_MP, mp);
        pays(ClanHall.FUNC_RESTORE_EXP, exp);
        pays(ClanHall.FUNC_SUPPORT, support);
        final ClanHallDecorationShown rich = ClanHallDecorationShown.of(hall);

        assertThat(plain).isEqualTo(looks(1, 0));
        assertThat(rich).isEqualTo(looks(2, 0));
    }

    @Test
    void of_shouldBeRichFromTheSameLevelInEveryClanHall() {
        when(hall.getGrade()).thenReturn(3);
        pays(ClanHall.FUNC_TELEPORT, 1);
        pays(ClanHall.FUNC_DECO_CURTAINS, 1);
        pays(ClanHall.FUNC_DECO_FRONTPLATEFORM, 1);
        pays(ClanHall.FUNC_ITEM_CREATE, 2);
        final ClanHallDecorationShown plain = ClanHallDecorationShown.of(hall);
        pays(ClanHall.FUNC_TELEPORT, 2);
        pays(ClanHall.FUNC_DECO_CURTAINS, 2);
        pays(ClanHall.FUNC_DECO_FRONTPLATEFORM, 2);
        pays(ClanHall.FUNC_ITEM_CREATE, 3);
        final ClanHallDecorationShown rich = ClanHallDecorationShown.of(hall);

        assertThat(plain).isEqualTo(looks(0, 1));
        assertThat(rich).isEqualTo(looks(0, 2));
    }

    private static ClanHallDecorationShown looks(int byGrade, int others) {
        return ClanHallDecorationShown.builder()
                .hp(byGrade)
                .mp(byGrade)
                .exp(byGrade)
                .support(byGrade)
                .teleport(others)
                .curtains(others)
                .platform(others)
                .items(others)
                .build();
    }
}
