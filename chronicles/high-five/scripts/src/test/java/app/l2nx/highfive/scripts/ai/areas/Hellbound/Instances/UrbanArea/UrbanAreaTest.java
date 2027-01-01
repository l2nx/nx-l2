/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Hellbound.Instances.UrbanArea;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.QuestGuard;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.hellbound.Hellbound;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.QuestTimers;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ServerValuesFixture;
import app.l2nx.highfive.util.LocationUtil;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceAccessMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock(value = "GameSettings.RATES", mode = ResourceAccessMode.READ)
class UrbanAreaTest {
    // A loop per test: a prisoner leaves its timer scheduled.
    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private static final int KANAF = 32_346;
    private static final int PRISONER = 32_358;
    private static final int AMASKARI = 22_449;
    private static final int PETRIFICATION = 4_616;
    private static final Duration LENGTH_OF_THE_PETRIFICATION = Duration.ofSeconds(360);
    private static final Duration UNTIL_THE_NEXT = Duration.ofSeconds(357);
    /** One for all tests: the script keeps the first it was given. */
    private static final Skill STONE = mock(Skill.class);

    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private final InstanceManager instances = mock(InstanceManager.class);
    private final InstanceWorld run = new InstanceWorld();
    private final QuestGuard prisoner = mock(QuestGuard.class);
    private final Player player = mock(Player.class, RETURNS_DEEP_STUBS);
    private UrbanArea script;
    private long petrifiedUntil;

    @BeforeEach
    void setUp() {
        ServerValuesFixture.startEmpty();
        bind(InstanceManager.class, InstanceManager::getInstance, instances);
        bind(ScriptManager.class, ScriptManager::getInstance, mock(ScriptManager.class));
        final NpcData npcs = mock(NpcData.class);
        when(npcs.getTemplate(anyInt())).thenReturn(mock(NpcTemplate.class));
        bind(NpcData.class, NpcData::getInstance, npcs);
        final SkillData skills = mock(SkillData.class);
        when(skills.getSkill(anyInt(), anyInt())).thenReturn(STONE);
        bind(SkillData.class, SkillData::getInstance, skills);

        when(instances.getWorld(any(Npc.class))).thenReturn(run);
        when(prisoner.getId()).thenReturn(PRISONER);
        when(prisoner.isAffectedBySkill(PETRIFICATION)).thenAnswer(_ -> ClockBridge.gameMillis() < petrifiedUntil);
        doAnswer(_ -> petrifiedUntil = ClockBridge.gameMillis() + LENGTH_OF_THE_PETRIFICATION.toMillis())
                .when(STONE)
                .applyEffects(prisoner, prisoner);
        doAnswer(_ -> petrifiedUntil = 0).when(prisoner).stopSkillEffects(any(), eq(PETRIFICATION));
        WorldLoopExtension.runInPass(() -> {
            run.setInstance(mock(Instance.class));
            new Hellbound().setLevel(10);
            script = new UrbanArea();
            ((QuestTimers) ReflectionTestUtils.getField(script, "questTimers")).register();
        });
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
        final MockedStatic<T> bridge = mockStatic(type);
        bridge.when(getInstance).thenReturn(instance);
        statics.add(bridge);
    }

    @AfterEach
    void closeStatics() {
        statics.forEach(MockedStatic::close);
    }

    @Test
    void prisoner_shouldStayPetrified_forAsLongAsTheRunLasts() {
        appear();

        pass(4);
        WorldLoopExtension.passAfter(Duration.ofSeconds(72));

        isPetrifiedTimes(5);
        assertThat(WorldLoopExtension.<String>callInPass(() -> script.onFirstTalk(prisoner, player)))
                .isEqualTo("32358-01.htm");
    }

    @Test
    void prisoner_shouldNotBePetrifiedAgain_onceAmaskariIsDead() {
        final Npc amaskari = mock(Npc.class);
        when(amaskari.getId()).thenReturn(AMASKARI);
        appear();
        pass(1);

        WorldLoopExtension.runInPass(() -> script.onKill(amaskari, player, false));
        pass(2);

        isPetrifiedTimes(2);
    }

    @Test
    void prisoner_shouldBringTrust_andNotBePetrifiedAgain_whenItIsFreed() {
        appear();
        pass(1);
        final long before = trust();

        WorldLoopExtension.runInPass(() -> script.onEvent("break_chains", prisoner, player));
        assertThat(trust()).isEqualTo(before + 10);
        pass(2);

        isPetrifiedTimes(2);
    }

    @Test
    void entry_shouldBeRefusedWithoutAName_whenAMemberBelongsToAnotherRun() {
        final MockedStatic<LocationUtil> places = mockStatic(LocationUtil.class);
        statics.add(places);
        places.when(() -> LocationUtil.checkIfInRange(anyInt(), any(), any(), anyBoolean()))
                .thenReturn(true);
        final Player member = mock(Player.class, RETURNS_DEEP_STUBS);
        when(member.getAppearance().getVisibleName()).thenReturn("Kain");
        final Party party = mock(Party.class);
        when(party.isLeader(player)).thenReturn(true);
        doAnswer(call -> call.<Collection<Player>>getArgument(0).addAll(List.of(player, member)))
                .when(party)
                .collectMembers(any());
        when(player.getParty()).thenReturn(party);
        when(player.getLevel()).thenReturn(80);
        when(member.getLevel()).thenReturn(80);
        when(player.getClient().getFloodProtectors().admits(any())).thenReturn(true);
        when(instances.getPlayerWorld(member)).thenReturn(mock(InstanceWorld.class));
        final Npc kanaf = mock(Npc.class);
        when(kanaf.getId()).thenReturn(KANAF);

        WorldLoopExtension.runInPass(() -> script.onTalk(kanaf, player));

        verify(party).tell(MessageShown.of(MessageKey.IN_ANOTHER_INSTANCE_ZONE));
    }

    private void appear() {
        WorldLoopExtension.runInPass(() -> script.onSpawn(prisoner));
    }

    private static void pass(int periods) {
        for (int i = 0; i < periods; i++) {
            WorldLoopExtension.passAfter(UNTIL_THE_NEXT);
        }
    }

    private void isPetrifiedTimes(int times) {
        verify(STONE, times(times)).applyEffects(prisoner, prisoner);
    }

    private static long trust() {
        return WorldLoopExtension.<Long>callInPass(() -> new Hellbound().trust());
    }
}
