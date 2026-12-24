/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.residence.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.data.sql.ClanHallTable;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.residences.AuctionableHall;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.gracia.GraciaSeedsFixture;
import app.l2nx.highfive.gracia.SeedOfInfinity;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.FortSiegeManager;
import app.l2nx.highfive.managers.SeedOfDestructionManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.siege.FortSiege;
import app.l2nx.highfive.mechanics.siege.FortSpawnHolder;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.view.PartyPositionsShown;
import app.l2nx.highfive.residence.view.CastlesShown;
import app.l2nx.highfive.residence.view.ClanHallsShown;
import app.l2nx.highfive.residence.view.FortressMapShown;
import app.l2nx.highfive.residence.view.FortressesShown;
import app.l2nx.highfive.residence.view.SeedsShown;
import app.l2nx.highfive.session.GameContexts;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
class MapOfResidencesTest {
    private static final int CLAN_ID = 268_439_090;
    private static final Instant SIEGE_AT = Instant.parse("2026-12-27T16:00:00Z");

    private final Player player = mock(Player.class);
    private final ClanTable clans = mock(ClanTable.class);
    private final List<MockedStatic<?>> statics = new ArrayList<>();

    @BeforeEach
    void aClanWithALeader() {
        final Clan clan = mock(Clan.class);
        when(clan.getName()).thenReturn("Owners");
        when(clan.getLeaderName()).thenReturn("Lord");
        when(clans.getClan(CLAN_ID)).thenReturn(clan);
        bind(ClanTable.class, ClanTable::getInstance, clans);
    }

    @AfterEach
    void closeStatics() {
        statics.forEach(MockedStatic::close);
    }

    @Test
    void castles_shouldBeShownWithAndWithoutAnOwner() {
        final CastleManager castles = mock(CastleManager.class);
        final List<Castle> all = List.of(castle(1, CLAN_ID, true), castle(2, 0, false));
        when(castles.getCastles()).thenReturn(all);
        bind(CastleManager.class, CastleManager::getInstance, castles);

        new ShowCastlesHandler().handle(player, ShowCastles.INSTANCE);

        verify(player)
                .tell(new CastlesShown(List.of(
                        new CastlesShown.Row(1, "Owners", 15, SIEGE_AT, true),
                        new CastlesShown.Row(2, null, 15, SIEGE_AT, false))));
        verify(player, never()).tell(isA(PartyPositionsShown.class));
    }

    @Test
    void castles_shouldBringThePlacesOfTheParty() {
        final CastleManager castles = mock(CastleManager.class);
        when(castles.getCastles()).thenReturn(List.of());
        bind(CastleManager.class, CastleManager::getInstance, castles);
        when(player.getLocation()).thenReturn(new Location(1, 2, 3));
        final Party party = mock(Party.class);
        when(party.getMembers()).thenReturn(List.of(player));
        when(player.isInParty()).thenReturn(true);
        when(player.getParty()).thenReturn(party);

        new ShowCastlesHandler().handle(player, ShowCastles.INSTANCE);

        verify(player).tell(isA(PartyPositionsShown.class));
    }

    @Test
    void clanHalls_shouldBeShownWithTheirOwnerAndLeader() {
        final List<AuctionableHall> all = List.of(hall(21, CLAN_ID, 0), hall(22, 0, 3));
        final ClanHallTable halls = mock(ClanHallTable.class);
        when(halls.getAllAuctionableClanHalls()).thenReturn(all);
        bind(ClanHallTable.class, ClanHallTable::getInstance, halls);

        new ShowClanHallsHandler().handle(player, ShowClanHalls.INSTANCE);

        verify(player)
                .tell(new ClanHallsShown(List.of(
                        new ClanHallsShown.Row(21, "Owners", "Lord", 0), new ClanHallsShown.Row(22, null, null, 3))));
    }

    @Test
    void fortresses_shouldBeShownWithTheTimeOfPossession() {
        final Fort fortress = fortress(101, 3, true, List.of(), List.of());
        final Clan owner = clans.getClan(CLAN_ID);
        when(fortress.getOwnerClan()).thenReturn(owner);
        when(fortress.getOwnedTime()).thenReturn(3_600);

        new ShowFortressesHandler().handle(player, ShowFortresses.INSTANCE);

        verify(player)
                .tell(new FortressesShown(List.of(new FortressesShown.Row(101, "Owners", true, Duration.ofHours(1)))));
    }

    /** A client asks for them while it still loads the world. */
    @Test
    void fortresses_shouldBeShownBeforeTheCharacterIsInTheWorld() {
        assertThat(new ShowFortressesHandler().context()).isSameAs(GameContexts.CHARACTER);
        assertThat(new ShowCastlesHandler().context()).isSameAs(GameContexts.WORLD);
    }

    /** The commanders 1, 2, ... of the fortress; the control room stands before the last of four. */
    @ParameterizedTest(name = "{0} barracks, {1} commanders, siege {2}, commander {3} dead")
    @CsvSource({
        "3, 3, true, 2, 'false,true,false'",
        "5, 4, true, 4, 'false,false,false,true,true'",
        "5, 4, true, 0, 'false,false,false,true,false'",
        "5, 4, false, 1, 'false,false,false,false,false'",
        "3, 0, true, 0, 'false,false,false'",
        "5, 2, true, 1, 'true,false,false,false,false'"
    })
    void fortressMap_shouldShowTheBarracksThatAreTaken(
            int barracks, int commanders, boolean siege, int dead, String expected) {
        final List<Integer> all = IntStream.rangeClosed(1, commanders).boxed().toList();
        fortress(
                101, barracks, siege, all, all.stream().filter(id -> id != dead).toList());

        new ShowFortressMapHandler().handle(player, new ShowFortressMap(101));

        verify(player)
                .tell(new FortressMapShown(
                        101,
                        siege,
                        barracks,
                        List.of(expected.split(",")).stream()
                                .map(Boolean::valueOf)
                                .toList()));
    }

    @Test
    void fortressMap_shouldRefuseAFortressThatIsNotThere() {
        fortress(101, 3, false, List.of(), List.of());

        new ShowFortressMapHandler().handle(player, new ShowFortressMap(102));

        verify(player).tell(ActionCancelled.INSTANCE);
    }

    @Test
    void seeds_shouldBeShownAtTheirStage() {
        final SeedOfDestructionManager destruction = mock(SeedOfDestructionManager.class);
        when(destruction.getSoDState()).thenReturn(2);
        bind(SeedOfDestructionManager.class, SeedOfDestructionManager::getInstance, destruction);
        GraciaSeedsFixture.infinityIsAt(5);

        WorldLoopExtension.runInPass(
                () -> new ShowSeedsHandler(new SeedOfInfinity()).handle(player, ShowSeeds.INSTANCE));

        verify(player)
                .tell(new SeedsShown(List.of(
                        new SeedsShown.Entrance(SeedsShown.Seed.DESTRUCTION, -246_857, 251_960, 4_331, 2),
                        new SeedsShown.Entrance(SeedsShown.Seed.INFINITY, -213_770, 210_760, 4_400, 5))));
    }

    private Fort fortress(int id, int barracks, boolean underSiege, List<Integer> commanders, List<Integer> alive) {
        final List<Spawn> living =
                alive.stream().map(MapOfResidencesTest::spawn).toList();
        final FortSiege siege = mock(FortSiege.class);
        when(siege.isInProgress()).thenReturn(underSiege);
        when(siege.getCommanders()).thenReturn(living);
        final Fort fortress = mock(Fort.class);
        when(fortress.getResidenceId()).thenReturn(id);
        when(fortress.getFortSize()).thenReturn(barracks);
        when(fortress.getSiege()).thenReturn(siege);
        final FortManager fortresses = mock(FortManager.class);
        when(fortresses.getForts()).thenReturn(List.of(fortress));
        when(fortresses.getFortById(id)).thenReturn(fortress);
        bind(FortManager.class, FortManager::getInstance, fortresses);
        final FortSiegeManager sieges = mock(FortSiegeManager.class);
        when(sieges.getCommanderSpawnList(anyInt()))
                .thenReturn(commanders.stream()
                        .map(commander -> new FortSpawnHolder(id, 0, 0, 0, 0, commander, 0))
                        .toList());
        bind(FortSiegeManager.class, FortSiegeManager::getInstance, sieges);
        return fortress;
    }

    private static Spawn spawn(int npcId) {
        final Spawn spawn = mock(Spawn.class);
        when(spawn.getId()).thenReturn(npcId);
        return spawn;
    }

    private static Castle castle(int id, int owner, boolean underSiege) {
        final Calendar date = Calendar.getInstance();
        date.setTimeInMillis(SIEGE_AT.toEpochMilli());
        final Siege siege = mock(Siege.class);
        when(siege.getSiegeDate()).thenReturn(date);
        when(siege.isInProgress()).thenReturn(underSiege);
        final Castle castle = mock(Castle.class);
        when(castle.getResidenceId()).thenReturn(id);
        when(castle.getOwnerId()).thenReturn(owner);
        when(castle.getTaxPercent()).thenReturn(15);
        when(castle.getSiege()).thenReturn(siege);
        return castle;
    }

    private static AuctionableHall hall(int id, int owner, int grade) {
        final AuctionableHall hall = mock(AuctionableHall.class);
        when(hall.getId()).thenReturn(id);
        when(hall.getOwnerId()).thenReturn(owner);
        when(hall.getGrade()).thenReturn(grade);
        return hall;
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification instance, T value) {
        final MockedStatic<T> mocked = mockStatic(type);
        statics.add(mocked);
        mocked.when(instance).thenReturn(value);
    }
}
