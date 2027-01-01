/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Hellbound.Instances.BossFloors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.clock.SystemGameClock;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.reflection.ReflectionSettings;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.warden.DungeonStage;
import app.l2nx.highfive.world.movement.Movements;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.Random;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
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
class BossFloorsTest {
    private static final long NOW = WorldLoopExtension.WALL_START.toEpochMilli();

    private final Items items = mock(Items.class);
    private final Movements movements = mock(Movements.class);
    private FixedClockBinding clock;
    private ChangedSetting<ReflectionSettings> settings;
    private DungeonStage stage;
    private ScriptPlay play;
    private Player leader;
    private Player member;

    @RequiredArgsConstructor
    private enum Floor {
        DEMON_PRINCE(
                142,
                32_748,
                25_540,
                15_515,
                new Location(-22_208, 277_056, -8_239),
                new Location(-19_024, 277_122, -8_256),
                32_375,
                new Location(-22_144, 278_744, -8_239)),
        RANKU(
                143,
                32_752,
                25_542,
                15_516,
                new Location(-19_008, 277_024, -15_000),
                new Location(-19_008, 277_122, -13_376),
                32_374,
                new Location(-19_056, 278_732, -15_000));

        private final int template;
        private final int device;
        private final int boss;
        private final int sealBreaker;
        private final Location entry;
        private final Location exit;
        private final int cubic;
        private final Location placeOfTheCubic;
    }

    @BeforeEach
    void setUp() {
        clock = FixedClockBinding.bind(
                new SystemGameClock(Clock.fixed(WorldLoopExtension.WALL_START, ZoneOffset.UTC)), Random::new);
        settings = ChangedSetting.of(GameSettings.REFLECTION, "closes-after=7m");
        when(items.has(any(), anyInt())).thenReturn(true);
        stage = new DungeonStage();
        play = stage.play(new BossFloors(new Reflections(), new Parties(), items, movements, stage.spawns()));
        leader = stage.player("Leona");
        member = stage.player("Marcus");
    }

    @AfterEach
    void tearDown() {
        stage.close();
        settings.close();
        clock.close();
    }

    private void enter(Floor floor) {
        stage.party(leader, member);
        play.talk(leader, floor.device);
        assertThat(leader.getInstanceId()).isEqualTo(run());
        assertThat(member.getInstanceId()).isEqualTo(run());
    }

    private int run() {
        return stage.dungeon().getId();
    }

    private void assertRefused(Floor floor, MessageKey reason) {
        play.talk(leader, floor.device);

        verify(leader).tell(MessageShown.builder(reason).player("Marcus").build());
        assertThat(stage.templatesOfTheRuns()).isEmpty();
        verify(items, never()).take(any(), anyInt(), any(Long.class));
    }

    @ParameterizedTest
    @EnumSource
    void device_shouldAnswerOnlyTheLeaderOfAParty(Floor floor) {
        play.talk(leader, floor.device);
        stage.party(member, leader);
        play.talk(leader, floor.device);

        assertThat(play.pagesOf(leader)).containsExactly("gk-noparty.htm", "gk-noleader.htm");
        assertThat(stage.templatesOfTheRuns()).isEmpty();
    }

    @ParameterizedTest
    @EnumSource
    void device_shouldAnswerOnlyTheLeaderOfAParty_alsoWhenTheyComeBack(Floor floor) {
        enter(floor);
        stage.put(member, 0);

        play.talk(member, floor.device);
        when(member.getParty()).thenReturn(null);
        play.talk(member, floor.device);

        assertThat(play.pagesOf(member)).containsExactly("gk-noleader.htm", "gk-noparty.htm");
        assertThat(member.getInstanceId()).isZero();
    }

    @ParameterizedTest
    @EnumSource
    void party_shouldEnterARunOfItsOwn_forASealBreakerEach(Floor floor) {
        enter(floor);

        assertThat(stage.templatesOfTheRuns()).containsExactly(floor.template);
        verify(leader).teleToLocation(floor.entry, run(), 0);
        verify(member).teleToLocation(floor.entry, run(), 0);
        verify(items).take(leader, floor.sealBreaker, 1);
        verify(items).take(member, floor.sealBreaker, 1);
    }

    @ParameterizedTest
    @EnumSource
    void leader_shouldComeBackForNothing(Floor floor) {
        enter(floor);
        stage.put(leader, 0);

        play.talk(leader, floor.device);

        assertThat(leader.getInstanceId()).isEqualTo(run());
        assertThat(stage.templatesOfTheRuns()).hasSize(1);
        verify(items).take(leader, floor.sealBreaker, 1);
    }

    @ParameterizedTest
    @EnumSource
    void gameMaster_shouldEnterAlone(Floor floor) {
        when(leader.isGM()).thenReturn(true);
        when(items.has(any(), anyInt())).thenReturn(false);

        play.talk(leader, floor.device);

        assertThat(leader.getInstanceId()).isEqualTo(run());
        assertThat(play.pagesOf(leader)).isEmpty();
    }

    @ParameterizedTest
    @EnumSource
    void party_shouldBeRefused_whenAMemberIsBelowLevel78(Floor floor) {
        stage.party(leader, member);
        when(member.getLevel()).thenReturn(77);
        assertRefused(floor, MessageKey.C1_S_LEVEL_DOES_NOT_CORRESPOND_TO_THE_REQUIREMENTS_FOR_ENTRY);

        when(member.getLevel()).thenReturn(78);
        play.talk(leader, floor.device);

        assertThat(stage.templatesOfTheRuns()).hasSize(1);
    }

    @ParameterizedTest
    @EnumSource
    void party_shouldBeRefused_whenAMemberIsFartherThan500(Floor floor) {
        stage.party(leader, member);
        when(member.getZ()).thenReturn(501);
        assertRefused(floor, MessageKey.C1_IS_IN_A_LOCATION_WHICH_CANNOT_BE_ENTERED_THEREFORE_IT_CANNOT_BE_PROCESSED);

        when(member.getZ()).thenReturn(500);
        play.talk(leader, floor.device);

        assertThat(stage.templatesOfTheRuns()).hasSize(1);
    }

    @ParameterizedTest
    @EnumSource
    void party_shouldBeRefused_whenAMemberHasNoSealBreakerOfThisFloor(Floor floor) {
        stage.party(leader, member);
        when(items.has(member, floor.sealBreaker)).thenReturn(false);

        assertRefused(floor, MessageKey.C1_S_QUEST_REQUIREMENT_IS_NOT_SUFFICIENT_AND_CANNOT_BE_ENTERED);
    }

    @ParameterizedTest
    @EnumSource
    void party_shouldBeRefused_whileAMemberIsLockedForThisFloor(Floor floor) {
        stage.party(leader, member);
        WorldLoopExtension.runInPass(() -> Reentries.lock(member, floor.template, NOW + 1));

        assertRefused(floor, MessageKey.C1_MAY_NOT_RE_ENTER_YET);
    }

    @ParameterizedTest
    @EnumSource
    void death_shouldTakeTheRunOfTheDay_whoeverStruckLast(Floor floor) {
        enter(floor);
        final Attackable boss = stage.bring(floor.boss, run());

        try (MockedStatic<Reentries> locks = mockStatic(Reentries.class)) {
            stage.dieUntold(boss);

            locks.verify(() -> Reentries.lockRunOf(boss));
        }
    }

    @ParameterizedTest
    @EnumSource
    void kill_shouldCloseTheRun_andBringTheCubic(Floor floor) {
        enter(floor);
        final Instance dungeon = stage.dungeon();

        play.kill(member, stage.bring(floor.boss, run()));

        verify(dungeon).setExitLoc(floor.exit);
        verify(dungeon).setDuration(7 * 60_000);
        verify(dungeon).setEmptyDestroyTime(0);
        verify(stage.spawns()).spawn(floor.cubic, floor.placeOfTheCubic, run());
    }

    @ParameterizedTest
    @EnumSource
    void boss_shouldChangeNothing_whenItDiesElsewhere(Floor floor) {
        enter(floor);
        final Attackable elsewhere = stage.bring(floor.boss, 0);

        try (MockedStatic<Reentries> locks = mockStatic(Reentries.class)) {
            stage.kill(member, elsewhere);

            locks.verifyNoInteractions();
        }
        verify(stage.dungeon(), never()).setDuration(anyInt());
        verifyNoInteractions(stage.spawns());
    }

    @ParameterizedTest
    @EnumSource
    void cubic_shouldLeadOut(Floor floor) {
        enter(floor);

        play.talk(member, stage.bring(floor.cubic, run()));

        verify(movements).teleportNear(member, floor.exit);
        verifyNoMoreInteractions(movements);
        assertThat(isMember(member)).isFalse();
        assertThat(isMember(leader)).isTrue();
    }

    private static boolean isMember(Player player) {
        return WorldLoopExtension.callInPass(() -> InstanceManager.getInstance().getPlayerWorld(player) != null);
    }

    @ParameterizedTest
    @EnumSource
    void cubic_shouldNotAnswer_inTheOpenWorld(Floor floor) {
        enter(floor);
        final Attackable outside = stage.bring(floor.cubic, 0);

        assertThatThrownBy(() -> play.talk(member, outside)).isInstanceOf(AssertionError.class);

        verifyNoInteractions(movements);
    }
}
