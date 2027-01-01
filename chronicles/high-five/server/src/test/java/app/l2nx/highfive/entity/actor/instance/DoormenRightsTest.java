/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.instance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.sql.ClanHallTable;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.entity.residences.AuctionableHall;
import app.l2nx.highfive.entity.zone.type.SiegeZone;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Clock;
import java.time.Duration;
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
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class DoormenRightsTest {
    private static final int CLAN_ID = 7;
    private static final int OTHER_CLAN_ID = 8;
    private static final int HALL_WITH_EVOLUTION = 36;
    private static final int DOOR = 19_210_001;
    private static final String OPEN = "open_doors 1, " + DOOR;
    private static final String CLOSE = "close_doors 1, " + DOOR;

    private final Player member = mock(Player.class);
    private final Clan clan = mock(Clan.class);
    private final AuctionableHall hall = mock(AuctionableHall.class);
    private final SiegableHall wonHall = mock(SiegableHall.class);
    private final Castle castle = mock(Castle.class);
    private final Fort fortress = mock(Fort.class);
    private final MockedStatic<HtmCache> pages = mockStatic(HtmCache.class);
    private final MockedStatic<ClanHallTable> hallTable = mockStatic(ClanHallTable.class);
    private final MockedStatic<ClanTable> clanTable = mockStatic(ClanTable.class);

    @BeforeEach
    void theClanOwnsEveryPlace() {
        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
        when(member.getClan()).thenReturn(clan);
        when(member.getClanId()).thenReturn(CLAN_ID);
        when(clan.getId()).thenReturn(CLAN_ID);
        when(clan.getName()).thenReturn("Owners");

        when(hall.getId()).thenReturn(HALL_WITH_EVOLUTION);
        when(hall.getOwnerId()).thenReturn(CLAN_ID);
        when(wonHall.getOwnerId()).thenReturn(CLAN_ID);
        when(castle.getOwnerId()).thenReturn(CLAN_ID);
        when(fortress.getOwnerClan()).thenReturn(clan);
        final SiegeZone peace = mock(SiegeZone.class);
        when(castle.getZone()).thenReturn(peace);
        when(fortress.getZone()).thenReturn(peace);

        final ClanHallTable halls = mock(ClanHallTable.class);
        when(halls.getNearbyClanHall(anyInt(), anyInt(), anyInt())).thenReturn(hall);
        hallTable.when(ClanHallTable::getInstance).thenReturn(halls);
        final ClanTable clans = mock(ClanTable.class);
        when(clans.getClan(CLAN_ID)).thenReturn(clan);
        clanTable.when(ClanTable::getInstance).thenReturn(clans);
        // The text of a page is its path, so a test sees which page was shown.
        final HtmCache cache = mock(HtmCache.class);
        when(cache.getHtm(any(), anyString())).thenAnswer(call -> call.getArgument(1));
        pages.when(HtmCache::getInstance).thenReturn(cache);
    }

    @AfterEach
    void tearDown() {
        pages.close();
        hallTable.close();
        clanTable.close();
    }

    @Nested
    class OnBypassFeedback {
        @ParameterizedTest
        @CsvSource({
            "CLAN_HALL, HALL_OPEN_DOOR",
            "WON_HALL, HALL_OPEN_DOOR",
            "FORTRESS, CASTLE_OPEN_DOOR",
            "CASTLE, CASTLE_OPEN_DOOR"
        })
        void onBypassFeedback_shouldMoveTheDoors_whenTheRankHasTheRightOfThePlace(Place place, ClanAccess right) {
            when(member.hasAccess(right)).thenReturn(true);
            final Doorman doorman = doormanOf(place);

            say(doorman, OPEN);
            verifyOpened(place);

            say(doorman, CLOSE);
            verifyClosed(place);
        }

        @ParameterizedTest
        @CsvSource({
            "CLAN_HALL, CASTLE_OPEN_DOOR",
            "WON_HALL, CASTLE_OPEN_DOOR",
            "FORTRESS, HALL_OPEN_DOOR",
            "CASTLE, HALL_OPEN_DOOR"
        })
        void onBypassFeedback_shouldMoveNoDoor_whenTheRankHasOnlyTheRightOfAnotherPlace(Place place, ClanAccess right) {
            when(member.hasAccess(right)).thenReturn(true);

            verifyNoDoorMoves(place);
        }

        @ParameterizedTest
        @EnumSource(Place.class)
        void onBypassFeedback_shouldMoveNoDoor_whenThePlayerIsOfAnotherClan(Place place) {
            when(member.getClanId()).thenReturn(OTHER_CLAN_ID);
            when(member.hasAccess(any())).thenReturn(true);

            verifyNoDoorMoves(place);
        }

        @ParameterizedTest
        @ValueSource(strings = {"open_doors", "close_doors"})
        void onBypassFeedback_shouldShowNotAuthorized_whenTheRankLacksTheRightAtAClanHall(String command) {
            say(doormanOf(Place.CLAN_HALL), command);

            assertThat(lastPage()).contains("clanHallManager/not_authorized.htm");
        }

        @Test
        void evolve_shouldEvolveThePet_whenTheRankLacksTheRightToTheDoors() {
            final Doorman doorman = doormanOf(Place.CLAN_HALL);
            // The doorman learns from its hall whether pets evolve there when its window is opened.
            openTalk(doorman);

            try (MockedStatic<PetManager> pets = mockStatic(PetManager.class)) {
                pets.when(() -> PetManager.doEvolve(member, doorman, 9882, 10307, 55))
                        .thenReturn(true);

                say(doorman, "evolve 1");
            }

            assertThat(lastPage()).contains("evolve-ok.htm");
        }
    }

    @Nested
    class OpenTalk {
        @ParameterizedTest
        @CsvSource({
            "WON_HALL, HALL_OPEN_DOOR, CASTLE_OPEN_DOOR",
            "FORTRESS, CASTLE_OPEN_DOOR, HALL_OPEN_DOOR",
            "CASTLE, CASTLE_OPEN_DOOR, HALL_OPEN_DOOR"
        })
        void openTalk_shouldServeOnlyARankWithTheRightOfThePlace(Place place, ClanAccess right, ClanAccess other) {
            final Doorman doorman = doormanOf(place);

            when(member.hasAccess(other)).thenReturn(true);
            openTalk(doorman);
            assertThat(lastPage()).contains(TestNpcs.NPC_ID + "-no.htm");

            when(member.hasAccess(right)).thenReturn(true);
            openTalk(doorman);
            assertThat(lastPage()).contains(TestNpcs.NPC_ID + ".htm");
        }
    }

    private enum Place {
        CLAN_HALL,
        WON_HALL,
        FORTRESS,
        CASTLE
    }

    private Doorman doormanOf(Place place) {
        final Doorman doorman = spy(TestNpcs.builtOnTheLoop(() -> switch (place) {
            case CLAN_HALL -> new ClanHallDoorman(TestNpcs.template());
            case FORTRESS -> new FortDoorman(TestNpcs.template());
            case WON_HALL, CASTLE -> new CastleDoorman(TestNpcs.template());
        }));
        doReturn(place == Place.WON_HALL ? wonHall : null).when(doorman).getConquerableHall();
        doReturn(castle).when(doorman).getCastle();
        doReturn(fortress).when(doorman).getFort();
        return doorman;
    }

    private void say(Doorman doorman, String command) {
        WorldLoopExtension.runInPass(() -> doorman.onBypassFeedback(member, command));
    }

    private void openTalk(Doorman doorman) {
        WorldLoopExtension.runInPass(() -> doorman.openTalk(member, 0));
    }

    private void verifyOpened(Place place) {
        switch (place) {
            case CLAN_HALL -> verify(hall).openCloseDoors(true);
            case WON_HALL -> verify(wonHall).openCloseDoor(DOOR, true);
            case FORTRESS -> verify(fortress).openDoor(member, DOOR);
            case CASTLE -> verify(castle).openDoor(member, DOOR);
        }
    }

    private void verifyClosed(Place place) {
        switch (place) {
            case CLAN_HALL -> verify(hall).openCloseDoors(false);
            case WON_HALL -> verify(wonHall).openCloseDoor(DOOR, false);
            case FORTRESS -> verify(fortress).closeDoor(member, DOOR);
            case CASTLE -> verify(castle).closeDoor(member, DOOR);
        }
    }

    private void verifyNoDoorMoves(Place place) {
        final Doorman doorman = doormanOf(place);

        say(doorman, OPEN);
        say(doorman, CLOSE);

        verify(hall, never()).openCloseDoors(anyBoolean());
        verify(wonHall, never()).openCloseDoor(anyInt(), anyBoolean());
        verify(fortress, never()).openDoor(any(), anyInt());
        verify(fortress, never()).closeDoor(any(), anyInt());
        verify(castle, never()).openDoor(any(), anyInt());
        verify(castle, never()).closeDoor(any(), anyInt());
    }

    private String lastPage() {
        final ArgumentCaptor<HtmlDialog> page = ArgumentCaptor.forClass(HtmlDialog.class);
        verify(member, atLeastOnce()).showHtml(page.capture());
        return page.getValue().getHtml();
    }
}
