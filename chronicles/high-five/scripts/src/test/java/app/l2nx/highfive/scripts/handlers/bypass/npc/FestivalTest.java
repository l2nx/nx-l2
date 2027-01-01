/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.bypass.npc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.FestivalGuide;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.mechanics.sevensigns.SevenSignsFestival;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.StatSet;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.SEVEN_SIGNS")
@ResourceLock("SevenSignsFestival")
class FestivalTest {
    private static final String PARTICIPATE = "festival 1";
    private static final String PAY_IN_BLUE = "festival 2 " + SevenSigns.SEAL_STONE_BLUE_ID;
    private static final int ROOM = SevenSignsFestival.FESTIVAL_LEVEL_MAX_42;
    private static final int PRICE = 1_500;
    private static final int HELD = 5_000;
    private static final int STRANGER = 1;

    private final HeldItems items = new HeldItems();
    private final FestivalGuide guide = mock(FestivalGuide.class);
    private final SevenSignsFestival festival = mock(SevenSignsFestival.class);
    private final Party party = mock(Party.class);
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private final List<Player> members =
            Stream.generate(() -> items.player(80, 80, 1_000_000)).limit(5).toList();
    private final Player leader = members.getFirst();

    @BeforeEach
    void comeToTheGuide() {
        final MockedStatic<SevenSigns> sevenSigns = mockStatic(SevenSigns.class);
        statics.add(sevenSigns);
        sevenSigns.when(SevenSigns::getInstance).thenReturn(mock(SevenSigns.class));
        final MockedStatic<SevenSignsFestival> festivals = mockStatic(SevenSignsFestival.class);
        statics.add(festivals);
        festivals.when(SevenSignsFestival::getInstance).thenReturn(festival);
        festivals.when(() -> SevenSignsFestival.getMaxLevelForFestival(ROOM)).thenReturn(42);

        when(guide.getFestivalOracle()).thenReturn(SevenSigns.CABAL_DUSK);
        when(guide.getFestivalType()).thenReturn(ROOM);
        when(guide.getStoneCount(SevenSigns.SEAL_STONE_BLUE_ID)).thenReturn(PRICE);
        when(festival.nextFestivalFits()).thenReturn(true);
        when(festival.getParticipants(SevenSigns.CABAL_DUSK, ROOM)).thenReturn(null);
        when(party.isLeader(leader)).thenReturn(true);
        when(party.getMemberCount()).thenReturn(members.size());
        when(party.getMembers()).thenReturn(members);
        when(leader.isInParty()).thenReturn(true);
        when(leader.getParty()).thenReturn(party);
        WorldLoopExtension.runInPass(() -> items.hold(
                leader.getInventory(), items.template(SevenSigns.SEAL_STONE_BLUE_ID, "is_stackable", true), HELD));
    }

    @AfterEach
    void close() {
        statics.forEach(MockedStatic::close);
        items.close();
    }

    @Nested
    class SignUp {
        @Test
        void onCommand_shouldShowTheStones_whenThePlaceIsFree() {
            press(PARTICIPATE);

            verify(guide).showChatWindow(leader, 1, null, false);
            verifyNothingSignedUp();
        }

        @Test
        void onCommand_shouldTakeTheStonesAndSignUp_whenThePlaceIsFree() {
            press(PAY_IN_BLUE);

            verify(guide).showChatWindow(leader, 2, "e", false);
            verify(festival).setParticipants(SevenSigns.CABAL_DUSK, ROOM, party);
            verify(festival).addAccumulatedBonus(ROOM, SevenSigns.SEAL_STONE_BLUE_ID, PRICE);
            assertThat(stones()).isEqualTo(HELD - PRICE);
        }

        @ParameterizedTest
        @ValueSource(strings = {PARTICIPATE, PAY_IN_BLUE})
        void onCommand_shouldPutTheMembersOfNowOnTheList_whenThePartyHoldsThePlace(String command) {
            final Player signedUp = members.getLast();
            when(signedUp.isFestivalParticipant()).thenReturn(true);
            thePlaceIsOf(signedUp.getObjectId());

            press(command);

            verify(guide).showChatWindow(leader, 2, "f", false);
            verify(festival).setParticipants(SevenSigns.CABAL_DUSK, ROOM, party);
            verify(festival, never()).addAccumulatedBonus(anyInt(), anyInt(), anyInt());
            assertThat(stones()).isEqualTo(HELD);
        }

        @ParameterizedTest
        @ValueSource(strings = {PARTICIPATE, PAY_IN_BLUE})
        void onCommand_shouldShowPage2h_whenAMemberIsSignedUpForAnotherFestival(String command) {
            when(members.getLast().isFestivalParticipant()).thenReturn(true);

            press(command);

            verify(guide).showChatWindow(leader, 2, "h", false);
            verifyNothingSignedUp();
        }

        @ParameterizedTest
        @ValueSource(strings = {PARTICIPATE, PAY_IN_BLUE})
        void onCommand_shouldShowPage2g_whenAnotherPartyHoldsThePlace(String command) {
            thePlaceIsOf(STRANGER);

            press(command);

            verify(guide).showChatWindow(leader, 2, "g", false);
            verifyNothingSignedUp();
        }

        @ParameterizedTest
        @ValueSource(strings = {PARTICIPATE, PAY_IN_BLUE})
        void onCommand_shouldShowPage2a_whenNoFestivalFitsIntoTheCompetition(String command) {
            when(festival.nextFestivalFits()).thenReturn(false);

            press(command);

            verify(guide).showChatWindow(leader, 2, "a", false);
            verifyNothingSignedUp();
        }

        @ParameterizedTest
        @ValueSource(strings = {"festival_2g.htm", "festival_2h.htm"})
        void page_shouldLeadBackToTheGuide(String page) {
            assertThat(Path.of("data/html/seven_signs/festival", page))
                    .content()
                    .contains("<a action=\"bypass npc_%objectId%_Chat 0\">Go back</a>");
        }

        /** It is shown during the seal validation, and before it when the competition is about to end. */
        @Test
        void page2a_shouldNameNeitherTheSealNorTheNextWeek() {
            assertThat(Path.of("data/html/seven_signs/festival/festival_2a.htm"))
                    .content()
                    .contains("when the next <font color=\"LEVEL\">period of competition</font> begins")
                    .doesNotContain("seal is in effect", "next week");
        }

        private void thePlaceIsOf(int handle) {
            when(festival.getParticipants(SevenSigns.CABAL_DUSK, ROOM)).thenReturn(List.of(handle));
        }

        private void verifyNothingSignedUp() {
            verify(festival, never()).setParticipants(anyInt(), anyInt(), any());
            verify(festival, never()).addAccumulatedBonus(anyInt(), anyInt(), anyInt());
            assertThat(stones()).isEqualTo(HELD);
        }

        private long stones() {
            return WorldLoopExtension.<Long>callInPass(
                    () -> leader.getInventory().getInventoryItemCount(SevenSigns.SEAL_STONE_BLUE_ID, -1));
        }
    }

    @Nested
    class HighScores {
        @Test
        void onCommand_shouldShowTheDateOfARecord() {
            when(festival.getHighestScoreData(SevenSigns.CABAL_DAWN, ROOM)).thenReturn(record(0));
            when(festival.getHighestScoreData(SevenSigns.CABAL_DUSK, ROOM)).thenReturn(record(120));

            press("festival 4");

            final ArgumentCaptor<HtmlDialog> page = ArgumentCaptor.forClass(HtmlDialog.class);
            verify(leader).showHtml(page.capture());
            assertThat(page.getValue().getHtml()).contains("Dusk: 2026/12/26. Score 120");
        }

        private static StatSet record(int score) {
            final StatSet record = new StatSet();
            record.set("score", score);
            record.set(
                    "date", String.valueOf(Instant.parse("2026-12-26T12:00:00Z").toEpochMilli()));
            record.set("members", "Ann");
            return record;
        }
    }

    private void press(String command) {
        WorldLoopExtension.runInPass(() -> new Festival().onCommand(command, leader, guide));
    }
}
