/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.siege;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.instance.StaticObject;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.entity.zone.ZoneTestObjects;
import app.l2nx.highfive.entity.zone.type.SiegeZone;
import app.l2nx.highfive.fame.Fame;
import app.l2nx.highfive.fame.FameSettings;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.siege.model.FortSiegeCourse;
import app.l2nx.highfive.siege.FortSiegeManager;
import app.l2nx.highfive.siege.SiegeSides;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

/** A territory war and the siege of a fort take the zone from each other. */
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.FAME")
class FortSiegeEndTest {
    private static final int FORT_ID = 101;
    private static final int OWNER_ID = 268_435_457;
    private static final int ATTACKER_ID = 268_435_458;
    private static final int FAME_OF_THE_FORT = 31;
    private static final int FAME_OF_THE_WAR = 125;
    private static final Duration INTERVAL = Duration.ofMinutes(5);

    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private final Fort fort = mock(Fort.class);
    private final FortSiegeManager fortSieges = mock(FortSiegeManager.class);
    private final TerritoryWarManager war = mock(TerritoryWarManager.class);
    private final Player member = WorldTestObjects.player(268_439_401);
    private final List<MockedStatic<?>> bridges = new ArrayList<>();
    private final ChangedSetting<FameSettings> fame = ChangedSetting.of(
            GameSettings.FAME, "fortress.amount=" + FAME_OF_THE_FORT, "fortress.interval=" + INTERVAL);
    private SiegeZone zone;
    private FortSiege siege;

    @BeforeEach
    void ownTheFort() {
        bind(FortSiegeManager.class, FortSiegeManager::getInstance, fortSieges);
        bind(TerritoryWarManager.class, TerritoryWarManager::getInstance, war);
        final ClanTable clans = mock(ClanTable.class);
        final Clan attacker = mock(Clan.class);
        when(clans.getClan(anyInt())).thenReturn(attacker);
        bind(ClanTable.class, ClanTable::getInstance, clans);
        when(war.giveFame()).thenReturn(true);
        when(war.getFameInterval()).thenReturn(INTERVAL);
        when(war.getFameAmount()).thenReturn(FAME_OF_THE_WAR);

        final Clan owner = mock(Clan.class);
        when(owner.getId()).thenReturn(OWNER_ID);
        when(member.getClan()).thenReturn(owner);
        when(member.getClanId()).thenReturn(OWNER_ID);
        when(member.getLevel()).thenReturn(40);
        when(member.getPlayerClass()).thenReturn(PlayerClass.GLADIATOR);
        when(member.getClient()).thenReturn(mock(GameClient.class));
        when(member.isGM()).thenReturn(true);
        keepTheStateOfASiege(member);

        zone = WorldLoopExtension.callInPass(() -> {
            final SiegeZone built = new SiegeZone(70_502);
            built.setZone(ZoneTestObjects.boxAroundOrigin());
            built.setParameter("fortId", String.valueOf(FORT_ID));
            return built;
        });
        when(fort.getResidenceId()).thenReturn(FORT_ID);
        when(fort.getZone()).thenReturn(zone);
        when(fort.getOwnerClan()).thenReturn(owner);
        when(fort.getFlagPole()).thenReturn(mock(StaticObject.class));
        when(fort.getSiegeDate()).thenReturn(Calendar.getInstance());
    }

    @AfterEach
    void release() {
        WorldLoopExtension.runInPass(() -> {
            SiegeSides.ended(FORT_ID);
            SiegeSides.territoryWarEnded();
        });
        bridges.forEach(MockedStatic::close);
        fame.close();
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
        final MockedStatic<T> bridge = mockStatic(type);
        bridge.when(getInstance).thenReturn(instance);
        bridges.add(bridge);
    }

    private static void keepTheStateOfASiege(Player player) {
        final boolean[] state = new boolean[1];
        doAnswer(call -> state[0] = call.getArgument(1)).when(player).setInsideZone(eq(ZoneId.SIEGE), anyBoolean());
        when(player.isInsideZone(ZoneId.SIEGE)).thenAnswer(_ -> state[0]);
    }

    @Test
    void endSiege_shouldLeaveTheZoneToTheWar_whichTookItWhileTheCrowdWentHome() {
        beginTheSiege();

        endTheSiegeIntoTheWar();

        assertTheWarHasTheZone();
    }

    /** The scripts take the war up before the forts are loaded. */
    @Test
    void endSiege_shouldLeaveTheZoneToTheWar_whenTheEndWasMissed() {
        when(fortSieges.getSiegeLength()).thenReturn(Duration.ofHours(1));
        when(fortSieges.getInterrupted(FORT_ID)).thenReturn(interruptedTwoHoursAgo());
        WorldLoopExtension.runInPass(() -> {
            beginTheWar();
            siege = new FortSiege(fort);
        });

        WorldLoopExtension.passAfter(Duration.ofSeconds(1));
        WorldLoopExtension.passAfter(Duration.ofMillis(20));

        verify(fortSieges).deleteSiegeClans(FORT_ID);
        assertTheWarHasTheZone();
    }

    @ParameterizedTest(name = "territory {0}: {1} more")
    @CsvSource({"0, 0", "81, " + FAME_OF_THE_WAR})
    void endSiege_shouldLeaveWhoStaysInsideTheFameOfTheWar_orNone(int territory, int more) {
        when(war.getRegisteredTerritoryId(member)).thenReturn(territory);
        beginTheSiege();
        assertThat(fameAfterTheInterval()).isEqualTo(FAME_OF_THE_FORT);

        endTheSiegeIntoTheWar();

        assertThat(fameAfterTheInterval()).isEqualTo(FAME_OF_THE_FORT + more);
    }

    @Test
    void endSiege_shouldSwitchTheZoneOff_withoutAWar() {
        beginTheSiege();

        WorldLoopExtension.runInPass(siege::endSiege);

        assertThat(zone).extracting("activeSiege", "siege").containsExactly(false, null);
        assertThat(fameAfterTheInterval()).isZero();
    }

    @Test
    void startSiege_shouldGiveWhoStaysInsideTheFameOfTheSiege_whenTheWarHadTheZone() {
        when(war.getRegisteredTerritoryId(member)).thenReturn(81);
        when(fortSieges.findSiegeClanIds(FORT_ID)).thenReturn(List.of(ATTACKER_ID));
        when(fortSieges.getSiegeLength()).thenReturn(Duration.ofHours(1));
        WorldLoopExtension.runInPass(() -> {
            siege = new FortSiege(fort);
            beginTheWar();
            zone.revalidateInZone(member);
        });
        assertThat(fameAfterTheInterval()).isEqualTo(FAME_OF_THE_WAR);

        WorldLoopExtension.runInPass(siege::startSiege);
        WorldLoopExtension.passAfter(Duration.ofMillis(20));

        assertThat(zone).extracting("activeSiege", "siege").containsExactly(true, siege);
        assertThat(fameAfterTheInterval()).isEqualTo(FAME_OF_THE_WAR + FAME_OF_THE_FORT);
    }

    /** A member of the owner is inside from the beginning. */
    private void beginTheSiege() {
        WorldLoopExtension.runInPass(() -> {
            siege = new FortSiege(fort);
            siege.inProgress = true;
            SiegeSides.begun(FORT_ID, siege);
            give(siege);
            zone.revalidateInZone(member);
        });
    }

    private void beginTheWar() {
        SiegeSides.territoryWarBegun(war);
        give(war);
        zone.updateZoneStatusForCharactersInside();
    }

    private void give(Siegable taker) {
        zone.setSiegeInstance(taker);
        zone.setActive(true);
    }

    private void endTheSiegeIntoTheWar() {
        try (BusyMassWork others = new BusyMassWork()) {
            WorldLoopExtension.runInPass(() -> {
                siege.endSiege();
                beginTheWar();
            });
            others.end();
        }
    }

    private static InterruptedFortSiege interruptedTwoHoursAgo() {
        return InterruptedFortSiege.builder()
                .course(FortSiegeCourse.builder()
                        .fortId(FORT_ID)
                        .beganAt(Instant.ofEpochMilli(WorldLoopExtension.callInPass(ClockBridge::wallMillis))
                                .minus(Duration.ofHours(2)))
                        .build())
                .ruins(List.of())
                .headquarters(List.of())
                .build();
    }

    private int fameAfterTheInterval() {
        WorldLoopExtension.passAfter(INTERVAL);
        return WorldLoopExtension.callInPass(() -> Fame.of(member));
    }

    private void assertTheWarHasTheZone() {
        assertThat(zone).extracting("activeSiege", "siege").containsExactly(true, war);
    }
}
