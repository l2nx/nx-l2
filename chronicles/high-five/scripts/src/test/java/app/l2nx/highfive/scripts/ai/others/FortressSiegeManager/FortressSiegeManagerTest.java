/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.l2nx.highfive.scripts.ai.others.FortressSiegeManager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.siege.FortSiege;
import app.l2nx.highfive.mechanics.siege.SiegeClan;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.siege.FortSiegeManager;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import lombok.Builder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class FortressSiegeManagerTest {
    private static final int MERCHANT = 35659;
    private static final int FORTRESS = 101;
    private static final int CASTLE = 1;
    private static final int OTHER_CASTLE = 2;
    private static final int MIN_LEVEL = 4;
    private static final int INDEPENDENT = 1;
    private static final int BOUND_BY_CONTRACT = 2;
    private static final int SIGNED_UP = 4;

    private static final Line NO_CLAN = Line.builder()
            .name("no clan")
            .page("FortressSiegeManager-02.html")
            .holds(test -> when(test.visitor.getClan()).thenReturn(null))
            .build();
    private static final Line OWNS_THE_FORTRESS = Line.builder()
            .name("owns the fortress")
            .page("Praise to Knights")
            .holds(test -> {
                when(test.clan.getFortId()).thenReturn(FORTRESS);
                when(test.fortress.getOwnerClan()).thenReturn(test.clan);
            })
            .build();
    private static final Line NO_RIGHT = Line.builder()
            .name("no right")
            .page("FortressSiegeManager-10.html")
            .holds(test -> when(test.visitor.hasAccess(ClanAccess.CASTLE_SIEGE)).thenReturn(false))
            .build();

    private static final List<Line> AGAINST_REGISTERING = List.of(
            NO_CLAN,
            OWNS_THE_FORTRESS,
            NO_RIGHT,
            Line.builder()
                    .name("level too low")
                    .page("FortressSiegeManager-04.html")
                    .holds(test -> when(test.clan.getLevel()).thenReturn(MIN_LEVEL - 1))
                    .build(),
            Line.builder()
                    .name("the castle the fortress is bound to")
                    .page("FortressSiegeManager-18.html")
                    .holds(test -> {
                        when(test.clan.getCastleId()).thenReturn(CASTLE);
                        when(test.fortress.getFortState()).thenReturn(BOUND_BY_CONTRACT);
                    })
                    .build(),
            Line.builder()
                    .name("a castle of another territory")
                    .page("FortressSiegeManager-17.html")
                    .holds(test -> {
                        when(test.clan.getCastleId()).thenReturn(OTHER_CASTLE);
                        when(test.sieges.canRegisterJustTerritory()).thenReturn(true);
                    })
                    .build(),
            Line.builder()
                    .name("rebels are near")
                    .page("FortressSiegeManager-19.html")
                    .holds(test -> when(test.fortress.getTimeTillRebelArmy()).thenReturn(7_200))
                    .build());

    private static final List<Line> AGAINST_CANCELLING = List.of(
            NO_CLAN,
            OWNS_THE_FORTRESS,
            NO_RIGHT,
            Line.builder()
                    .name("not signed up")
                    .page("FortressSiegeManager-09.html")
                    .holds(test -> when(test.sieges.checkIsRegistered(test.clan, FORTRESS))
                            .thenReturn(false))
                    .build());

    private final FortSiegeManager sieges = mock(FortSiegeManager.class);
    private final Fort fortress = mock(Fort.class);
    private final FortSiege siege = mock(FortSiege.class);
    private final Castle castle = mock(Castle.class);
    private final Clan clan = mock(Clan.class);
    private ScriptPlay play;
    private Player visitor;
    private Npc merchant;

    @Builder(toBuilder = true)
    private record Line(String name, String page, Consumer<FortressSiegeManagerTest> holds) {}

    @BeforeEach
    void visitTheMerchant() {
        play = new ScriptPlay(new FortressSiegeManager(sieges));
        play.write("FortressSiegeManager-12.html", "Praise to %clanName%");
        merchant = play.npc(MERCHANT);
        when(merchant.getFort()).thenReturn(fortress);
        when(merchant.getCastle()).thenReturn(castle);
        when(castle.getResidenceId()).thenReturn(CASTLE);
        when(fortress.getResidenceId()).thenReturn(FORTRESS);
        when(fortress.getName()).thenReturn("Shanty");
        when(fortress.getSiege()).thenReturn(siege);
        when(fortress.getFortState()).thenReturn(INDEPENDENT);

        visitor = play.player();
        when(visitor.getClan()).thenReturn(clan);
        when(visitor.hasAccess(ClanAccess.CASTLE_SIEGE)).thenReturn(true);
        when(clan.getName()).thenReturn("Knights");
        when(clan.getLevel()).thenReturn(MIN_LEVEL);
        when(sieges.getSiegeClanMinLevel()).thenReturn(MIN_LEVEL);
        when(sieges.checkIsRegistered(clan, FORTRESS)).thenReturn(true);
        when(siege.addAttacker(visitor, true)).thenReturn(SIGNED_UP);
    }

    @AfterEach
    void close() {
        play.close();
    }

    @Nested
    class FirstTalk {
        @Test
        void firstTalk_shouldNameNobody_whenTheFortressHasNoOwner() {
            play.firstTalk(visitor, merchant);

            assertThat(play.pagesOf(visitor)).containsExactly("FortressSiegeManager.html");
        }

        @Test
        void firstTalk_shouldNameTheOwner() {
            final Clan owner = mock(Clan.class);
            when(owner.getName()).thenReturn("Owners");
            when(fortress.getOwnerClan()).thenReturn(owner);
            play.write("FortressSiegeManager-01.html", "Fortress of %clanName%");

            play.firstTalk(visitor, merchant);

            assertThat(play.pagesOf(visitor)).containsExactly("Fortress of Owners");
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {11, 13, 14, 15, 16})
    void page_shouldOpen(int number) {
        final String page = "FortressSiegeManager-" + number + ".html";

        play.click(visitor, merchant, page);

        assertThat(play.pagesOf(visitor)).containsExactly(page);
    }

    @Nested
    class WarInfo {
        @Test
        void warInfo_shouldLookForAClient_whileNoClanHasSignedUp() {
            when(siege.getAttackerClans()).thenReturn(List.of());

            assertThat(answerTo("warInfo")).containsExactly("FortressSiegeManager-20.html");
        }

        @Test
        void warInfo_shouldTellOfAClient_whenAClanHasSignedUp() {
            when(siege.getAttackerClans()).thenReturn(List.of(mock(SiegeClan.class)));

            assertThat(answerTo("warInfo")).containsExactly("FortressSiegeManager-21.html");
        }
    }

    static Stream<Arguments> againstRegistering() {
        return aloneAndWithAllBelow(AGAINST_REGISTERING);
    }

    static Stream<Arguments> againstCancelling() {
        return aloneAndWithAllBelow(AGAINST_CANCELLING);
    }

    private static Stream<Arguments> aloneAndWithAllBelow(List<Line> lines) {
        return IntStream.range(0, lines.size())
                .boxed()
                .flatMap(i -> Stream.of(
                        refusal(lines.get(i).name(), List.of(lines.get(i))),
                        refusal(lines.get(i).name() + ", and all below it", lines.subList(i, lines.size()))));
    }

    private static Arguments refusal(String name, List<Line> holding) {
        return Arguments.of(Named.of(name, holding), holding.getFirst().page());
    }

    @Nested
    class Register {
        @ParameterizedTest(name = "{0}")
        @MethodSource(
                "app.l2nx.highfive.scripts.ai.others.FortressSiegeManager.FortressSiegeManagerTest#againstRegistering")
        void register_shouldBeRefused_byTheFirstLineThatHolds(List<Line> holding, String page) {
            make(holding);

            assertThat(answerTo("register")).containsExactly(page);
            verify(siege, never()).addAttacker(any(), anyBoolean());
        }

        @ParameterizedTest(name = "castle {0}, fortress in state {1}, own territory only: {2}")
        @CsvSource({"0, 2, true", "1, 1, true", "2, 2, false"})
        void register_shouldSignUpALord_whomNoRuleOfTheCastlesRefuses(
                int castleOfTheClan, int state, boolean ownTerritoryOnly) {
            when(clan.getCastleId()).thenReturn(castleOfTheClan);
            when(fortress.getFortState()).thenReturn(state);
            when(sieges.canRegisterJustTerritory()).thenReturn(ownTerritoryOnly);

            assertThat(answerTo("register")).containsExactly("FortressSiegeManager-05.html");
        }

        @ParameterizedTest(name = "{0} seconds")
        @CsvSource({
            "-1, FortressSiegeManager-05.html",
            "0, FortressSiegeManager-05.html",
            "1, FortressSiegeManager-19.html",
            "7200, FortressSiegeManager-19.html",
            "7201, FortressSiegeManager-05.html"
        })
        void register_shouldBeRefused_whileTheRebelsAreNear(int untilTheRebels, String page) {
            when(fortress.getTimeTillRebelArmy()).thenReturn(untilTheRebels);

            assertThat(answerTo("register")).containsExactly(page);
        }

        @ParameterizedTest(name = "answer {0}")
        @CsvSource({
            "1, FortressSiegeManager-03.html",
            "2, FortressSiegeManager-07.html",
            "3, FortressSiegeManager-06.html"
        })
        void register_shouldTellWhyTheSiegeRefusesTheClan(int answer, String page) {
            when(siege.addAttacker(visitor, true)).thenReturn(answer);

            assertThat(answerTo("register")).containsExactly(page);
            verify(visitor, never()).tell(any(MessageShown.class));
        }

        @Test
        void register_shouldConfirmWithTheNameOfTheFortress() {
            assertThat(answerTo("register")).containsExactly("FortressSiegeManager-05.html");
            verify(visitor)
                    .tell(MessageShown.builder(MessageKey.YOUR_CLAN_HAS_BEEN_REGISTERED_TO_S1_S_FORTRESS_BATTLE)
                            .text("Shanty")
                            .build());
        }
    }

    @Nested
    class Cancel {
        @ParameterizedTest(name = "{0}")
        @MethodSource(
                "app.l2nx.highfive.scripts.ai.others.FortressSiegeManager.FortressSiegeManagerTest#againstCancelling")
        void cancel_shouldBeRefused_byTheFirstLineThatHolds(List<Line> holding, String page) {
            make(holding);

            assertThat(answerTo("cancel")).containsExactly(page);
            verify(siege, never()).removeAttacker(any());
        }

        @Test
        void cancel_shouldTakeTheClanOffTheList() {
            assertThat(answerTo("cancel")).containsExactly("FortressSiegeManager-08.html");
            verify(siege).removeAttacker(clan);
        }
    }

    /** From the last to the first: where two exclude each other, the upper one holds. */
    private void make(List<Line> holding) {
        holding.reversed().forEach(line -> line.holds().accept(this));
    }

    private List<String> answerTo(String link) {
        play.click(visitor, merchant, link);
        return play.pagesOf(visitor);
    }
}
