/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.residence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.residences.function.AbstractResidenceFunction;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.StringTokenizer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class RentDialogTest {
    private static final int MANAGER = 77;

    private final Player player = mock(Player.class);
    private final Npc manager = mock(Npc.class);
    private final RentDialog.Residence hall = mock(RentDialog.Residence.class);
    private final List<String> shown = new ArrayList<>();
    private MockedStatic<HtmCache> pages;

    @BeforeEach
    void openTheHall() {
        final HtmCache cache = mock(HtmCache.class);
        when(cache.getHtm(any(), anyString()))
                .thenAnswer(call -> "<html>" + call.getArgument(1)
                        + " %cost% %val% %apply% [%hp_recovery%] [%hp_period%] %change_hp%");
        pages = mockStatic(HtmCache.class);
        pages.when(HtmCache::getInstance).thenReturn(cache);
        doAnswer(call -> shown.add(call.<HtmlDialog>getArgument(0).getHtml()))
                .when(player)
                .showHtml(any());
        when(manager.getObjectId()).thenReturn(MANAGER);
        when(hall.hasOwner()).thenReturn(true);
        when(hall.rent(any(), any(), anyInt(), anyInt(), anyLong(), anyBoolean()))
                .thenReturn(true);
    }

    @AfterEach
    void closePages() {
        pages.close();
    }

    @Test
    void menu_shouldOfferTheLevelsOfTheGrade() {
        when(hall.grade()).thenReturn(1);

        follow("");

        assertThat(theOnlyPage())
                .contains("clanHallManager/edit_recovery.htm", "[none] [none]")
                .contains("\"bypass -h npc_77_manage recovery edit_hp 40\">40%<", "edit_hp 100\"", "edit_hp 160\"")
                .doesNotContain("edit_hp 20\"", "hp_cancel");
    }

    @Test
    void menu_shouldTellWhatIsRented_andOfferToEndIt() {
        rented(40, 555);

        follow("");

        assertThat(theOnlyPage())
                .contains("[40%</font> (<font color=\"FFAABB\">555</font>Adena /1 Day)]")
                .contains("Withdraw the fee for the next time at 05/01/2026 12:00")
                .contains("\"bypass -h npc_77_manage recovery hp_cancel\">Deactivate<");
    }

    @Test
    void offer_shouldNameThePrice_andTakeNothing() {
        follow("edit_hp 40");

        assertThat(theOnlyPage()).contains("functions-apply.htm", "800</font>Adena /1 Day", "recovery hp 40");
        verify(hall, never()).rent(any(), any(), anyInt(), anyInt(), anyLong(), anyBoolean());
    }

    @ParameterizedTest(name = "rented already: {0}")
    @CsvSource({"false, true", "true, false"})
    void rent_shouldAskForTheFeeOfTheLevel(boolean rentedAlready, boolean added) {
        if (rentedAlready) {
            rented(20, 700);
        }

        follow("hp 40");

        verify(hall).rent(player, Rental.HP, 40, 800, Duration.ofDays(1).toMillis(), added);
        assertThat(theOnlyPage()).contains("functions-apply_confirmed.htm");
    }

    @Test
    void rent_shouldSaySo_whenThePlayerCannotPay() {
        when(hall.rent(any(), any(), anyInt(), anyInt(), anyLong(), anyBoolean()))
                .thenReturn(false);

        follow("hp 40");

        assertThat(theOnlyPage()).contains("low_adena.htm");
    }

    @Test
    void rent_shouldChangeNothing_whenTheLevelIsTheSame() {
        rented(40, 800);

        follow("hp 40");

        assertThat(theOnlyPage()).contains("functions-used.htm", "40%");
        verify(hall, never()).rent(any(), any(), anyInt(), anyInt(), anyLong(), anyBoolean());
    }

    @Test
    void rent_shouldEndForNothing_atLevelZero() {
        rented(40, 800);

        follow("hp 0");

        verify(hall).rent(player, Rental.HP, 0, 0, Duration.ofDays(1).toMillis(), false);
        assertThat(theOnlyPage()).contains("functions-cancel_confirmed.htm");
    }

    @Test
    void rent_shouldBeRefused_whenNobodyOwnsTheHall() {
        when(hall.hasOwner()).thenReturn(false);

        follow("hp 40");

        assertThat(shown).isEmpty();
        verify(player).tell(ServerText.CLAN_HALL_WITHOUT_OWNER);
        verify(hall, never()).rent(any(), any(), anyInt(), anyInt(), anyLong(), anyBoolean());
    }

    private void rented(int level, int lease) {
        final AbstractResidenceFunction function = mock(AbstractResidenceFunction.class);
        when(function.getLevel()).thenReturn(level);
        when(function.getLease()).thenReturn(lease);
        when(function.getEndTime()).thenReturn(WorldLoopExtension.WALL_START.toEpochMilli());
        when(hall.rented(Rental.HP)).thenReturn(function);
    }

    private void follow(String link) {
        WorldLoopExtension.runInPass(() -> RentDialog.OF_A_CLAN_HALL.open(
                player, manager, hall, RentDialog.Menu.RECOVERY, new StringTokenizer(link)));
    }

    private String theOnlyPage() {
        assertThat(shown).hasSize(1);
        return shown.getFirst();
    }
}
