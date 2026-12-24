/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.teleport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.data.sql.ClanHallTable;
import app.l2nx.highfive.data.xml.MapRegionData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.TeleportWhereType;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstancePlaces;
import app.l2nx.highfive.entity.residences.ClanHall;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.entity.zone.type.BossZone;
import app.l2nx.highfive.entity.zone.type.CastleZone;
import app.l2nx.highfive.entity.zone.type.ClanHallZone;
import app.l2nx.highfive.entity.zone.type.FortZone;
import app.l2nx.highfive.entity.zone.type.JailZone;
import app.l2nx.highfive.entity.zone.type.NoRestartZone;
import app.l2nx.highfive.entity.zone.type.ResidenceZone;
import app.l2nx.highfive.entity.zone.type.SiegeZone;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.DimensionalRiftManager;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.ChangedState;
import app.l2nx.highfive.siege.SiegeSides;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GeneralConfig")
class EntryPlaceTest {
    private static final int OWNERS = 5;
    private static final int OTHERS = 6;
    private static final Location TOWN = new Location(80_000, 148_000, -3_400);
    private static final Location PLACE_BEFORE = new Location(1_000, 2_000, -300);

    private final List<MockedStatic<?>> bound = new ArrayList<>();
    private final List<ZoneType> zones = new ArrayList<>();
    private final Castle castle = mock(Castle.class);
    private final Fort fort = mock(Fort.class);
    private final ClanHall hall = mock(ClanHall.class);
    private final InstanceManager instances = mock(InstanceManager.class);
    private final Instance instance = mock(Instance.class);
    private final SevenSigns signs = mock(SevenSigns.class);
    private final DimensionalRiftManager rift = mock(DimensionalRiftManager.class);
    private final Siege siege = mock(Siege.class);
    private final Clan clan = mock(Clan.class);
    private final Player player = mock(Player.class);
    private MockedStatic<InstancePlaces> places;
    private boolean restoresInstances;

    enum Residence {
        CASTLE(3),
        FORT(101),
        CLAN_HALL(34);

        private final int id;

        Residence(int id) {
            this.id = id;
        }
    }

    @BeforeEach
    void setUp() {
        final ZoneManager zoneManager = mock(ZoneManager.class);
        when(zoneManager.getZones(anyInt(), anyInt(), anyInt())).thenReturn(zones);
        final CastleManager castles = mock(CastleManager.class);
        when(castles.getCastleById(Residence.CASTLE.id)).thenReturn(castle);
        final FortManager forts = mock(FortManager.class);
        when(forts.getFortById(Residence.FORT.id)).thenReturn(fort);
        final ClanHallTable halls = mock(ClanHallTable.class);
        when(halls.getClanHallById(Residence.CLAN_HALL.id)).thenReturn(hall);
        final MapRegionData regions = mock(MapRegionData.class);
        when(regions.getTeleToLocation(player, TeleportWhereType.TOWN)).thenReturn(TOWN);
        bind(ZoneManager.class, zoneManager);
        bind(CastleManager.class, castles);
        bind(FortManager.class, forts);
        bind(ClanHallTable.class, halls);
        bind(MapRegionData.class, regions);
        bind(InstanceManager.class, instances);
        bind(SevenSigns.class, signs);
        bind(DimensionalRiftManager.class, rift);
        places = mockStatic(InstancePlaces.class);
        bound.add(places);
        when(player.getClan()).thenReturn(clan);
        when(player.getClanId()).thenReturn(OTHERS);
        when(player.changedState(any())).thenReturn(new ChangedState());
        restoresInstances = GeneralConfig.RESTORE_PLAYER_INSTANCE;
        // As the server is shipped: who is in no instance is in the number 0, the open world.
        GeneralConfig.RESTORE_PLAYER_INSTANCE = true;
        when(instances.getInstance(0)).thenReturn(mock(Instance.class));
    }

    @AfterEach
    void tearDown() {
        bound.forEach(MockedStatic::close);
        GeneralConfig.RESTORE_PLAYER_INSTANCE = restoresInstances;
        WorldLoopExtension.runInPass(() -> {
            SiegeSides.ended(Residence.CASTLE.id);
            SiegeSides.territoryWarEnded();
        });
    }

    @ParameterizedTest
    @EnumSource(Residence.class)
    void settle_shouldPutAStrangerIntoTheTown(Residence residence) {
        inside(residence, OWNERS);

        settle();

        assertThatItIsInTheTown();
    }

    @ParameterizedTest
    @EnumSource(Residence.class)
    void settle_shouldLeaveTheClanThatOwnsIt(Residence residence) {
        inside(residence, OWNERS);
        when(player.getClanId()).thenReturn(OWNERS);

        settle();

        assertThatItStays();
    }

    @ParameterizedTest
    @EnumSource(Residence.class)
    void settle_shouldLeaveEverybody_whenNobodyOwnsIt(Residence residence) {
        inside(residence, 0);

        settle();

        assertThatItStays();
    }

    @ParameterizedTest
    @EnumSource(Residence.class)
    void settle_shouldLeaveAGameMaster(Residence residence) {
        inside(residence, OWNERS);
        when(player.isGM()).thenReturn(true);

        settle();

        assertThatItStays();
    }

    /** No residence lets the alliance of its owner stay when strangers are sent out, so neither does the entry. */
    @Test
    void settle_shouldPutAnAllyOfTheOwnerIntoTheTown() {
        inside(Residence.CASTLE, OWNERS);
        when(player.getAllyId()).thenReturn(OWNERS);

        settle();

        assertThatItIsInTheTown();
    }

    @Test
    void settle_shouldPutTheFormerOwnerIntoTheTown_whenTheCastleChangedHandsWhileItWasAway() {
        inside(Residence.CASTLE, OWNERS);
        when(player.getClanId()).thenReturn(OWNERS);
        when(castle.getOwnerId()).thenReturn(OTHERS);

        settle();

        assertThatItIsInTheTown();
    }

    @Test
    void settle_shouldPutAStrangerIntoTheTown_whenTheSiegeBeganWhileItWasAway() {
        when(castle.getOwnerId()).thenReturn(OWNERS);
        siegeRuns();

        settle();

        assertThatItIsInTheTown();
    }

    @Test
    void settle_shouldLeaveADefender_whileTheSiegeRuns() {
        inside(Residence.CASTLE, OWNERS);
        when(siege.checkIsDefender(clan)).thenReturn(true);
        siegeRuns();

        settle();

        assertThatItStays();
    }

    @Test
    void settle_shouldPutAnAttackerIntoTheTown_whileTheSiegeRuns() {
        inside(Residence.CASTLE, OWNERS);
        when(siege.checkIsAttacker(clan)).thenReturn(true);
        siegeRuns();

        settle();

        assertThatItIsInTheTown();
    }

    /** Its keep may reach beyond the ground of the siege, and that ground is put out for a moment in some sieges. */
    @Test
    void settle_shouldPutAnAttackerIntoTheTown_whereTheGroundOfTheSiegeIsNotActive() {
        inside(Residence.CASTLE, OWNERS);
        when(siege.checkIsAttacker(clan)).thenReturn(true);
        WorldLoopExtension.runInPass(() -> SiegeSides.begun(Residence.CASTLE.id, siege));

        settle();

        assertThatItIsInTheTown();
    }

    @Test
    void settle_shouldPutAFighterOfTheTerritoryWarIntoTheTown_whenItIsInTheHallOfAnotherClan() {
        inside(Residence.CLAN_HALL, OWNERS);
        final TerritoryWarManager war = mock(TerritoryWarManager.class);
        when(war.getRegisteredTerritoryId(player)).thenReturn(81);
        WorldLoopExtension.runInPass(() -> SiegeSides.territoryWarBegun(war));

        settle();

        assertThatItIsInTheTown();
    }

    @Test
    void settle_shouldPutWhoTookPartIntoTheTown_whenTheSiegeEndedWhileItWasAway() {
        inside(Residence.CASTLE, OWNERS);
        when(siege.checkIsDefender(clan)).thenReturn(true);
        siegeRuns();
        zones.removeIf(SiegeZone.class::isInstance);
        zones.add(battlefield(false));
        WorldLoopExtension.runInPass(() -> SiegeSides.ended(Residence.CASTLE.id));

        settle();

        assertThatItIsInTheTown();
    }

    @Test
    void settle_shouldLeaveWhoStandsBeforeTheWalls_whenNoSiegeRuns() {
        when(castle.getOwnerId()).thenReturn(OWNERS);
        zones.add(battlefield(false));

        settle();

        assertThatItStays();
    }

    @Test
    void settle_shouldLeaveWhoComesBackToItsInstance() {
        inside(Residence.CASTLE, OWNERS);
        comesBackToItsInstance();

        settle();

        assertThatItStays();
    }

    @Test
    void settle_shouldPutThePlayerWhereItsZoneSays() {
        zones.add(closed(mock(BossZone.class)));

        settle();

        verify(player).setXYZ(PLACE_BEFORE.getX(), PLACE_BEFORE.getY(), PLACE_BEFORE.getZ());
    }

    @Test
    void settle_shouldNotAskAZone_thatIsOff() {
        final ZoneType off = closed(mock(BossZone.class));
        when(off.isEnabled()).thenReturn(false);
        zones.add(off);

        settle();

        assertThatItStays();
    }

    /** The instance lies where the lair of a boss is in the open world. */
    @Test
    void settle_shouldNotAskABoss_ofWhoComesBackToItsInstance() {
        zones.add(closed(mock(BossZone.class)));
        comesBackToItsInstance();

        settle();

        assertThatItStays();
    }

    @Test
    void settle_shouldPutThePlayerAtTheExitOfItsInstance_whenItWasAwayForTooLong() {
        zones.add(closed(mock(NoRestartZone.class)));
        comesBackToItsInstance();
        when(instance.getExitLoc()).thenReturn(TOWN);

        settle();

        assertThatItIsInTheTown();
        verify(instance).removePlayer(player.getObjectId());
    }

    @Test
    void settle_shouldPutThePlayerIntoTheWaitingRoom_whenItWasInTheRift() {
        when(rift.checkIfInRiftZone(anyInt(), anyInt(), anyInt(), eq(false))).thenReturn(true);
        when(rift.waitingRoom()).thenReturn(PLACE_BEFORE);

        settle();

        verify(player).setXYZ(PLACE_BEFORE.getX(), PLACE_BEFORE.getY(), PLACE_BEFORE.getZ());
    }

    @Test
    void settle_shouldPutThePlayerIntoTheTown_andTellWhyInTheWorld_whenTheDungeonHasClosed() {
        when(signs.refusalOfTheDungeon(player))
                .thenReturn(ServerText.SENT_TO_TOWN_WITHOUT_CABAL)
                .thenReturn(null);

        settle();
        verify(player, never()).tell(any(ServerText.class));
        WorldLoopExtension.runInPass(() -> EntryPlace.leaveWhatHasClosedSince(player));

        assertThatItIsInTheTown();
        verify(player).tell(ServerText.SENT_TO_TOWN_WITHOUT_CABAL);
        verify(player, never()).teleToLocation(any(ILocational.class));
    }

    @Test
    void settle_shouldPutAPrisonerIntoTheJail_alsoAGameMaster() {
        when(player.isJailed()).thenReturn(true);
        when(player.isGM()).thenReturn(true);

        settle();

        final Location jail = WorldLoopExtension.callInPass(JailZone::getLocationIn);
        verify(player).setXYZ(jail.getX(), jail.getY(), jail.getZ());
        assertThat(reason()).isEqualTo(EntryPlace.Reason.JAILED);
    }

    @Test
    void settle_shouldLeaveAPrisonerInTheJail() {
        when(player.isJailed()).thenReturn(true);
        zones.add(mock(JailZone.class));

        settle();

        assertThatItStays();
        assertThat(reason()).isNull();
    }

    @Test
    void settle_shouldLetThePlayerOutOfTheJail_whenItsTimeIsOver() {
        zones.add(mock(JailZone.class));

        settle();

        final Location outside = WorldLoopExtension.callInPass(JailZone::getLocationOut);
        verify(player).setXYZ(outside.getX(), outside.getY(), outside.getZ());
        assertThat(reason()).isEqualTo(EntryPlace.Reason.RELEASED);
    }

    /** Its client may hold back the entry until the siege it waits for begins. */
    @Test
    void leaveWhatHasClosedSince_shouldTeleportAStranger_whenTheSiegeBeganWhileItsClientLoaded() {
        when(castle.getOwnerId()).thenReturn(OWNERS);
        settle();
        assertThatItStays();
        siegeRuns();

        WorldLoopExtension.runInPass(() -> EntryPlace.leaveWhatHasClosedSince(player));

        verify(player).teleToLocation(TOWN);
    }

    @Test
    void leaveWhatHasClosedSince_shouldTeleportThePlayerOut_whenItsInstanceClosedWhileItsClientLoaded() {
        places.when(() -> InstancePlaces.closedSince(player)).thenReturn(PLACE_BEFORE);

        WorldLoopExtension.runInPass(() -> EntryPlace.leaveWhatHasClosedSince(player));

        verify(player).teleToLocation(PLACE_BEFORE);
    }

    private EntryPlace.Reason reason() {
        return WorldLoopExtension.callInPass(() -> EntryPlace.reasonOf(player));
    }

    private void comesBackToItsInstance() {
        when(instances.getPlayer(anyInt())).thenReturn(300_001);
        when(instances.getInstance(300_001)).thenReturn(instance);
        places.when(() -> InstancePlaces.comeBack(player, instance)).thenReturn(true);
    }

    private ZoneType closed(ZoneType zone) {
        when(zone.isEnabled()).thenReturn(true);
        when(zone.wayOutAtEntry(player)).thenReturn(PLACE_BEFORE);
        return zone;
    }

    private void inside(Residence residence, int owner) {
        final Clan owners = mock(Clan.class);
        when(owners.getId()).thenReturn(owner);
        when(castle.getOwnerId()).thenReturn(owner);
        when(fort.getOwnerClan()).thenReturn(owner == 0 ? null : owners);
        when(hall.getOwnerId()).thenReturn(owner);
        zones.add(WorldLoopExtension.callInPass(() -> {
            final ResidenceZone zone = switch (residence) {
                case CASTLE -> new CastleZone(1);
                case FORT -> new FortZone(1);
                case CLAN_HALL -> new ClanHallZone(1);
            };
            zone.setParameter(
                    switch (residence) {
                        case CASTLE -> "castleId";
                        case FORT -> "fortId";
                        case CLAN_HALL -> "clanHallId";
                    },
                    String.valueOf(residence.id));
            return zone;
        }));
    }

    private void siegeRuns() {
        WorldLoopExtension.runInPass(() -> SiegeSides.begun(Residence.CASTLE.id, siege));
        zones.add(battlefield(true));
    }

    private static SiegeZone battlefield(boolean active) {
        return WorldLoopExtension.callInPass(() -> {
            final SiegeZone zone = new SiegeZone(2);
            zone.setParameter("castleId", String.valueOf(Residence.CASTLE.id));
            zone.setActive(active);
            return zone;
        });
    }

    private void settle() {
        WorldLoopExtension.runInPass(() -> EntryPlace.settle(player));
    }

    private void assertThatItIsInTheTown() {
        verify(player).setXYZ(TOWN.getX(), TOWN.getY(), TOWN.getZ());
    }

    private void assertThatItStays() {
        verify(player, never()).setXYZ(anyInt(), anyInt(), anyInt());
    }

    private <T> void bind(Class<T> type, T instance) {
        final MockedStatic<T> mocked = mockStatic(type);
        mocked.when(() -> type.getMethod("getInstance").invoke(null)).thenReturn(instance);
        bound.add(mocked);
    }
}
