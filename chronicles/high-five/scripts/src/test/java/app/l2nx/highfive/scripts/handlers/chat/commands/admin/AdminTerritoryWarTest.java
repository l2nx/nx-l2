/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.managers.TerritoryWarManager;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith(ClockBridgeExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
class AdminTerritoryWarTest {
    private static final Duration LENGTH = Duration.ofHours(2);

    private final TerritoryWarManager war = mock(TerritoryWarManager.class);
    private final Player master = mock(Player.class);
    private MockedStatic<TerritoryWarManager> wars;

    @BeforeEach
    void bindTheWar() {
        wars = mockStatic(TerritoryWarManager.class);
        wars.when(TerritoryWarManager::getInstance).thenReturn(war);
        when(war.getWarLength()).thenReturn(LENGTH);
    }

    @AfterEach
    void tearDown() {
        wars.close();
    }

    @Nested
    class TerritoryWarTime {
        private static final Instant PLANNED = Instant.parse("2026-01-10T20:00:00Z");

        @BeforeEach
        void planTheNextWarWhileOneRuns() {
            when(war.isTWInProgress()).thenReturn(true);
            when(war.getTWStartTimeInMillis())
                    .thenReturn(ClockBridgeExtension.WALL_START
                            .minus(Duration.ofHours(1))
                            .toEpochMilli());
            when(war.getPlannedStart()).thenReturn(PLANNED);
            doAnswer(call -> when(war.getPlannedStart()).thenReturn(Instant.ofEpochMilli(call.getArgument(0))))
                    .when(war)
                    .planWar(anyLong());
        }

        private String lastPageAfter(String... steps) {
            final HtmCache pages = mock(HtmCache.class);
            when(pages.getHtm(any(Player.class), anyString())).thenReturn("%time%");
            try (MockedStatic<HtmCache> cache = mockStatic(HtmCache.class)) {
                cache.when(HtmCache::getInstance).thenReturn(pages);
                for (String step : steps) {
                    new AdminTerritoryWar().onCommand("admin_territory_war_time " + step, master);
                }
            }
            final ArgumentCaptor<HtmlDialog> page = ArgumentCaptor.forClass(HtmlDialog.class);
            verify(master, times(steps.length)).showHtml(page.capture());
            return page.getValue().getHtml();
        }

        @Test
        void territoryWarTime_shouldChangeTheDateOfTheNextWarStepByStep_whenAWarRuns() {
            final Instant expected = Instant.parse("2026-01-14T18:00:00Z");

            final String page = lastPageAfter("day 14", "hour 18");

            verify(war).planWar(expected.toEpochMilli());
            assertThat(page).contains(Date.from(expected).toString());
        }

        @Test
        void territoryWarTime_shouldPlanNothing_whenTheDateIsThePlannedOne() {
            lastPageAfter("day 10");

            verify(war, never()).planWar(anyLong());
        }

        @ParameterizedTest(name = "{0}, month {1}: {2}")
        @CsvSource({
            "2026-12-10T20:00:00Z, 1, 2027-01-10T20:00:00Z",
            "2027-01-10T20:00:00Z, -1, 2026-12-10T20:00:00Z",
            "2026-01-31T20:00:00Z, 1, 2026-02-28T20:00:00Z"
        })
        void territoryWarTime_shouldMoveTheDateByTheMonths(Instant planned, int months, Instant expected) {
            when(war.getPlannedStart()).thenReturn(planned);

            final String page = lastPageAfter("month " + months);

            verify(war).planWar(expected.toEpochMilli());
            assertThat(page).contains(Date.from(expected).toString());
        }

        @ParameterizedTest(name = "month {0}")
        @ValueSource(ints = {-12, 12})
        void territoryWarTime_shouldPlanNothingAndNameTheLimits_whenTheMonthsAreAYearOrMore(int months) {
            new AdminTerritoryWar().onCommand("admin_territory_war_time month " + months, master);

            verify(war, never()).planWar(anyLong());
            verify(master)
                    .sendSysMessage("Unable to change Siege Date - Incorrect month value only -11 to 11 is accepted!");
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {"month", "day", "hour", "min", "month next", "day next", "hour next", "min next"})
        void territoryWarTime_shouldPlanNothingAndNameItsUsage_whenTheNumberIsMissingOrAWord(String step) {
            new AdminTerritoryWar().onCommand("admin_territory_war_time " + step, master);

            verify(war, never()).planWar(anyLong());
            verify(master).sendSysMessage("Usage: //territory_war_time [month|day|hour|min <number>]");
        }

        @Test
        void page_shouldHaveAButtonForEachDayOfAMonthAndNoOther() throws IOException {
            final String page = Files.readString(Path.of("../datapack/data/html/admin/territorywartime.htm"));

            final List<Integer> actual = Pattern.compile("admin_territory_war_time day (\\d+)\"")
                    .matcher(page)
                    .results()
                    .map(button -> Integer.valueOf(button.group(1)))
                    .toList();

            assertThat(actual)
                    .containsExactlyElementsOf(
                            IntStream.rangeClosed(1, 31).boxed().toList());
        }

        @Test
        void territoryWarTime_shouldPlanNothingAndSaySo_whenTheMonthsLeadIntoThePast() {
            when(war.isTWInProgress()).thenReturn(false);

            lastPageAfter("month -1");

            verify(war, never()).planWar(anyLong());
            verify(master).sendSysMessage("Unable to change TW Date!");
        }

        @ParameterizedTest(name = "the war that is on ends {0} after the date")
        @ValueSource(strings = {"PT0S", "PT1M"})
        void territoryWarTime_shouldPlanNothingAndNameTheEnd_whenTheWarThatIsOnGoesOnUntilTheDate(Duration later) {
            final Instant end = Instant.parse("2026-01-10T18:00:00Z").plus(later);
            when(war.getTWStartTimeInMillis()).thenReturn(end.minus(LENGTH).toEpochMilli());

            lastPageAfter("hour 18");

            verify(war, never()).planWar(anyLong());
            verify(master)
                    .sendSysMessage("Unable to change TW Date! The war that is on ends at " + Date.from(end) + ".");
        }

        @Test
        void territoryWarTime_shouldPlanTheDate_whenTheWarThatIsOnEndsBeforeIt() {
            final Instant date = Instant.parse("2026-01-10T18:00:00Z");
            when(war.getTWStartTimeInMillis())
                    .thenReturn(date.minus(LENGTH).minus(Duration.ofMinutes(1)).toEpochMilli());

            lastPageAfter("hour 18");

            verify(war).planWar(date.toEpochMilli());
            verify(master, never()).sendSysMessage(anyString());
        }
    }

    @Nested
    class TerritoryWarStart {
        private void giveOwnersToCastles(int castles) {
            when(war.getAllTerritories())
                    .thenReturn(Collections.nCopies(castles, mock(TerritoryWarManager.Territory.class)));
        }

        @Test
        void territoryWarStart_shouldKeepTheBeginningAndSaySo_whenAWarRuns() {
            when(war.isTWInProgress()).thenReturn(true);

            new AdminTerritoryWar().onCommand("admin_territory_war_start", master);

            verify(war, never()).setTWStartTimeInMillis(anyLong());
            verify(master).sendSysMessage("A territory war is in progress already.");
        }

        @ParameterizedTest(name = "castles with an owner: {0}")
        @ValueSource(ints = {0, 1})
        void territoryWarStart_shouldKeepTheBeginningAndSaySo_whenFewerThanTwoCastlesHaveAnOwner(int castles) {
            giveOwnersToCastles(castles);

            new AdminTerritoryWar().onCommand("admin_territory_war_start", master);

            verify(war, never()).setTWStartTimeInMillis(anyLong());
            verify(master).sendSysMessage("A territory war needs two castles that have an owner.");
        }

        @Test
        void territoryWarStart_shouldSetTheBeginningToNow_whenTwoCastlesHaveAnOwner() {
            giveOwnersToCastles(2);

            new AdminTerritoryWar().onCommand("admin_territory_war_start", master);

            verify(war).setTWStartTimeInMillis(ClockBridgeExtension.WALL_START.toEpochMilli());
            verify(master, never()).sendSysMessage(anyString());
        }
    }

    @Nested
    class TerritoryWarEnd {
        @Test
        void territoryWarEnd_shouldKeepTheDateAndSaySo_whenNoWarRuns() {
            new AdminTerritoryWar().onCommand("admin_territory_war_end", master);

            verify(war, never()).setTWStartTimeInMillis(anyLong());
            verify(master).sendSysMessage("No territory war is in progress.");
        }

        @Test
        void territoryWarEnd_shouldSetTheStartToTheLengthAgo_whenAWarRuns() {
            when(war.isTWInProgress()).thenReturn(true);

            new AdminTerritoryWar().onCommand("admin_territory_war_end", master);

            verify(war)
                    .setTWStartTimeInMillis(
                            ClockBridgeExtension.WALL_START.minus(LENGTH).toEpochMilli());
            verify(master, never()).sendSysMessage(anyString());
        }
    }
}
