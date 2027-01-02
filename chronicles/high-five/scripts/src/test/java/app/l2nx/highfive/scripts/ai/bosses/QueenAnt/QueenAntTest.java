/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.bosses.QueenAnt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.atMost;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.type.BossZone;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.raidboss.BossStatus;
import app.l2nx.highfive.raidboss.RaidBossSettings;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.ai.bosses.StagedBosses;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.function.Supplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.RAID_BOSS")
class QueenAntTest {
    private static final int QUEEN = 29_001;
    private static final int LARVA = 29_002;
    private static final int NURSE = 29_003;
    private static final int COURT_GUARD = 29_005;
    private static final Location IN_THE_NEST = new Location(-21_000, 181_000, -5_734);
    private static final Location OUTSIDE = new Location(1, 2, 3);
    private static final Location QUEEN_PLACE = new Location(-21_610, 181_594, -5_734);

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final StagedBosses bosses = new StagedBosses(() -> this.play);
    private final Spawns spawns = mock(Spawns.class);
    private final Movements movements = mock(Movements.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Casting casting = mock(Casting.class);
    private final Death death = mock(Death.class);
    private final BossZone nest = mock(BossZone.class);
    private final Npc nurse = mock(Npc.class);
    private final Npc courtGuard = mock(Npc.class);
    private final ChangedSetting<RaidBossSettings> settings =
            ChangedSetting.of(GameSettings.RAID_BOSS, "queen-ant.respawn=24h", "queen-ant.respawn-spread=2h");
    private MockedStatic<ZoneManager> zones;
    private MockedStatic<World> world;
    private MockedStatic<SkillData> skills;
    private Attackable larva;
    private ScriptPlay play;

    @BeforeEach
    void setUp() {
        final ZoneManager manager = mock(ZoneManager.class);
        when(manager.getZoneById(anyInt(), eq(BossZone.class))).thenReturn(nest);
        zones = mockStatic(ZoneManager.class);
        zones.when(ZoneManager::getInstance).thenReturn(manager);
        when(nest.isInsideZone(IN_THE_NEST)).thenReturn(true);
        when(nest.isInsideZone(any(Creature.class))).thenReturn(true);
        when(bosses.service.storedPlace(QUEEN)).thenReturn(IN_THE_NEST);
        when(nurse.getId()).thenReturn(NURSE);
        when(courtGuard.getId()).thenReturn(COURT_GUARD);
        when(spawns.spawn(eq(LARVA), any())).thenAnswer(_ -> {
            larva = play.npc(LARVA);
            Lives.begin(larva);
            whole(larva);
            return larva;
        });
        doAnswer(call -> {
                    Lives.end(call.<Npc>getArgument(0));
                    return null;
                })
                .when(spawns)
                .despawn(any());
        play = new ScriptPlay(new QueenAnt(bosses.service, ScriptPlay.timers(), spawns, movements, ai, casting, death));
        bosses.whenOneComes = queen -> {
            doReturn(List.of(courtGuard, nurse)).when(spawns).minionsOf(queen);
            whole(queen);
        };
        final SkillData data = mock(SkillData.class);
        when(data.getSkill(anyInt(), anyInt())).thenReturn(mock(Skill.class));
        skills = mockStatic(SkillData.class);
        skills.when(SkillData::getInstance).thenReturn(data);
        world = mockStatic(World.class);
        world.when(() -> World.findObject(LARVA)).thenAnswer(_ -> larva);
    }

    @AfterEach
    void close() {
        settings.close();
        play.close();
        world.close();
        skills.close();
        zones.close();
    }

    private static void whole(Attackable ant) {
        when(ant.getMaxHp()).thenReturn(1_000);
        when(ant.getCurrentHp()).thenReturn(1_000.0);
    }

    private Attackable queen() {
        play.start();
        return bosses.came.getFirst();
    }

    @Test
    void nurses_shouldHealTheWoundedLarva_beforeTheQueen() {
        final Attackable queen = queen();
        when(queen.getCurrentHp()).thenReturn(1.0);
        play.pass(Duration.ofSeconds(1));
        verify(ai).help(eq(nurse), eq(queen), any());

        when(larva.getCurrentHp()).thenReturn(999.0);
        clearInvocations(ai);
        play.pass(Duration.ofSeconds(1));

        verify(ai).help(eq(nurse), eq(larva), any());
        verify(ai, never()).help(any(), eq(queen), any());
        verify(ai, never()).help(eq(courtGuard), any(), any());
    }

    @Test
    void nurse_shouldFollowTheQueen_whenNobodyIsWounded() {
        final Attackable queen = queen();
        final Location beside = new Location(4_900, 100, 0);
        when(movements.reachable(eq(nurse), anyInt(), anyInt())).thenReturn(beside);
        when(ai.intentionOf(nurse)).thenReturn(Intention.ACTIVE);
        when(queen.getX()).thenReturn(500);
        play.pass(Duration.ofSeconds(1));
        verify(movements, never()).runTo(any(), any());

        when(queen.getX()).thenReturn(5_000);
        when(ai.intentionOf(nurse)).thenReturn(Intention.MOVE_TO);
        play.pass(Duration.ofSeconds(1));
        verify(movements, never()).runTo(any(), any());

        when(ai.intentionOf(nurse)).thenReturn(Intention.ACTIVE);
        play.pass(Duration.ofSeconds(1));

        verify(movements).runTo(nurse, beside);
        verify(movements, never()).runTo(eq(courtGuard), any());
    }

    /** Neither fights nor walks home: she heals by the word of the script alone. */
    @Test
    void nurse_shouldDoNothingByHerself() {
        play.start();
        final Attackable born = play.npc(NURSE);

        play.spawn(born);

        verify(ai).pause(born);
    }

    @Test
    void nurse_shouldNotBeginAgain_whileSheIsOnHerWayToTheSame() {
        final Attackable queen = queen();
        when(queen.getCurrentHp()).thenReturn(1.0);
        when(nurse.getTarget()).thenReturn(queen);
        when(ai.intentionOf(nurse)).thenReturn(Intention.CAST);

        play.pass(Duration.ofSeconds(1));

        verify(ai, never()).help(any(), any(), any());
    }

    /** It is wounded, or it would keep no nurse busy, and it does not die. */
    @Test
    void larva_shouldLieStill_andOutliveEveryBlow_butNotTheQueen() {
        final Attackable queen = queen();

        verify(movements).immobilize(larva);
        verify(death).survive(larva);
        verify(death, never()).prevent(any());
        verify(spawns).joinRaid(larva);
        play.die(queen);
        verify(spawns).despawn(larva);
        clearInvocations(ai);
        when(queen.getCurrentHp()).thenReturn(1.0);
        play.pass(Duration.ofMinutes(1));
        verify(ai, never()).help(any(), any(), any());
    }

    @Test
    void nurse_shouldHealWhoCallsForHelp_onlyWhenSheIsFreeAndTheCallerIsWounded() {
        queen();
        final Attackable called = play.npc(NURSE);
        final Attackable caller = play.npc(COURT_GUARD);
        whole(caller);
        play.callForHelp(called, caller, play.player());
        when(caller.getCurrentHp()).thenReturn(500.0);
        when(called.isCastingNow()).thenReturn(true);
        play.callForHelp(called, caller, play.player());
        verify(ai, never()).help(any(), any(), any());

        when(called.isCastingNow()).thenReturn(false);
        play.callForHelp(called, caller, play.player());

        verify(ai).help(eq(called), eq(caller), any());
    }

    @Test
    void queen_shouldGoBackToHerPlace_whenSheIsLuredOutOfTheNest() {
        final Attackable queen = queen();
        play.pass(Duration.ofSeconds(5));
        verify(movements, never()).moveTo(any(), any());

        when(nest.isInsideZone(queen)).thenReturn(false);
        play.pass(Duration.ofSeconds(5));

        verify(ai).forgetHate(queen);
        verify(movements).moveTo(queen, QUEEN_PLACE);
    }

    @Test
    void courtGuards_shouldComeBackAfterTheTimeOfTheScript() {
        final Attackable queen = queen();

        @SuppressWarnings("unchecked")
        final ArgumentCaptor<Supplier<Duration>> time = ArgumentCaptor.forClass(Supplier.class);
        verify(spawns).bringBackAfter(eq(queen), eq(COURT_GUARD), time.capture());
        for (int death = 0; death < 200; death++) {
            assertThat(WorldLoopExtension.callInPass(time.getValue()))
                    .isBetween(Duration.ofSeconds(280), Duration.ofSeconds(319));
        }
    }

    @Test
    void curse_shouldFallOnTheStrongOneTimeInFour_andNobodyHatesThem() {
        queen();
        final Attackable guard = play.npc(COURT_GUARD);
        when(guard.getLevel()).thenReturn(39);
        final Player strong = play.player();
        when(strong.getLevel()).thenReturn(48);
        for (int approach = 0; approach < 400; approach++) {
            play.approach(strong, guard, false);
        }
        verify(ai, times(400)).forgive(guard, strong);
        verify(casting, atLeast(60)).strike(eq(guard), eq(strong), any());
        verify(casting, atMost(140)).strike(eq(guard), eq(strong), any());

        clearInvocations(ai, casting);
        when(strong.getLevel()).thenReturn(47);
        play.approach(strong, guard, false);
        when(strong.getLevel()).thenReturn(80);
        when(strong.isGM()).thenReturn(true);
        when(strong.isInvisible()).thenReturn(true);
        play.approach(strong, guard, false);
        verify(ai, never()).forgive(any(), any());
    }

    @Test
    void queen_shouldStandWhereSheWasSaved_butNotOutsideTheNest() {
        play.start();
        when(bosses.service.storedPlace(QUEEN)).thenReturn(OUTSIDE);
        play.start();

        assertThat(bosses.places).containsExactly(IN_THE_NEST, QUEEN_PLACE);
    }

    @Test
    void death_shouldKeepHerAwayForTheTimeOfTheSettings_andWhoeverWaitsIsSentAway() {
        final Attackable queen = queen();
        clearInvocations(movements);
        Duration least = Duration.ofDays(365);
        Duration most = Duration.ZERO;
        for (int death = 0; death < 300; death++) {
            play.die(queen);
            final Duration away = bosses.away();
            least = away.compareTo(least) < 0 ? away : least;
            most = away.compareTo(most) > 0 ? away : most;
        }

        assertThat(least).isBetween(Duration.ofHours(22), Duration.ofHours(22).plusMinutes(10));
        assertThat(most).isBetween(Duration.ofHours(26).minusMinutes(10), Duration.ofHours(26));
        assertThat(bosses.status).isEqualTo(BossStatus.DEAD);
        bosses.comeBack();
        assertThat(bosses.status).isEqualTo(BossStatus.ALIVE);
        assertThat(bosses.places.getLast()).isEqualTo(QUEEN_PLACE);
        verify(movements).sendAway(eq(nest), any());
    }

    @Test
    void queen_shouldStayAwayUntilTheStoredDate_afterARestart() {
        bosses.status = BossStatus.DEAD;
        bosses.comesBack = Instant.parse("2027-01-01T00:00:00Z");

        play.start();

        assertThat(bosses.came).isEmpty();
        assertThat(bosses.comesBack).isEqualTo("2027-01-01T00:00:00Z");
        bosses.comeBack();
        assertThat(bosses.came).hasSize(1);
    }

    /** A game master has put it up. */
    @Test
    void deathOfASecondOne_shouldLeaveTheQueenAlone() {
        play.start();

        play.die(play.npc(QUEEN));

        assertThat(bosses.status).isEqualTo(BossStatus.ALIVE);
        verify(spawns, never()).despawn(any());
    }
}
