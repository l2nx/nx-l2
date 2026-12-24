/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
package app.l2nx.highfive.scripts.instances;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.RETURNS_DEFAULTS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.variables.NpcVariables;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.ai.areas.StakatoNest.StakatoNest;
import app.l2nx.highfive.scripts.ai.bosses.SeerUgoros.SeerUgoros;
import app.l2nx.highfive.scripts.instances.DarkCloudMansion.DarkCloudMansion;
import app.l2nx.highfive.scripts.instances.IceQueensCastle.IceQueensCastle;
import app.l2nx.highfive.scripts.instances.IceQueensCastleBattle.IceQueensCastleBattle;
import app.l2nx.highfive.scripts.instances.PailakaInjuredDragon.PailakaInjuredDragon;
import app.l2nx.highfive.taskmanagers.DecayTaskManager;
import app.l2nx.highfive.util.LocationUtil;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class FightsToTheEndTest {
    private static final int LATANA = 18_660;
    private static final int STAKATO_CHIEF = 25_667;

    private final InstanceManager manager = mock(InstanceManager.class);
    private final Player player = mock(Player.class);
    private final Npc npc = mock(Npc.class);
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private final List<Npc> spawned = new ArrayList<>();
    private final List<String> timers = new ArrayList<>();

    @BeforeEach
    void setUp() {
        final MockedStatic<InstanceManager> managers = mockStatic(InstanceManager.class);
        managers.when(InstanceManager::getInstance).thenReturn(manager);
        statics.add(managers);
        final MockedStatic<SkillData> skills = mockStatic(SkillData.class);
        skills.when(SkillData::getInstance).thenReturn(mock(SkillData.class));
        statics.add(skills);
        statics.add(mockStatic(Quest.class, call -> {
            if (!call.getMethod().getName().equals("addSpawn")) {
                return RETURNS_DEFAULTS.answer(call);
            }
            final Attackable monster = mock(Attackable.class);
            final int npcId = call.getArgument(0);
            when(monster.getId()).thenReturn(npcId);
            when(monster.asAttackable()).thenReturn(monster);
            spawned.add(monster);
            return monster;
        }));
        when(npc.getVariables()).thenReturn(new NpcVariables());
    }

    @AfterEach
    void closeStatics() {
        statics.forEach(MockedStatic::close);
    }

    private <T extends Quest> T script(Class<T> type) {
        final T script = mock(type, CALLS_REAL_METHODS);
        doAnswer(call -> timers.add(call.getArgument(0)))
                .when(script)
                .startQuestTimer(anyString(), anyLong(), any(), any());
        doNothing().when(script).cancelQuestTimer(anyString(), any(), any());
        return script;
    }

    @Test
    void darkCloudMansion_shouldOpenTheThirdRoom_whenAllSixAreDead() {
        final DarkCloudMansion mansion = script(DarkCloudMansion.class);
        final Instance instance = mock(Instance.class);
        final InstanceWorld run = new InstanceWorld();
        when(manager.getWorld(any(Npc.class))).thenReturn(run);

        final List<Integer> statusAfterEach = WorldLoopExtension.callInPass(() -> {
            run.setInstance(instance);
            ReflectionTestUtils.invokeMethod(mansion, "runThirdRoom", run);
            final List<Integer> status = new ArrayList<>();
            // From the last to the first.
            for (Npc sample : List.copyOf(spawned).reversed()) {
                mansion.onKill(sample, player, false);
                status.add(run.getStatus());
            }
            return status;
        });

        assertThat(statusAfterEach.subList(0, 5)).containsOnly(6);
        assertThat(statusAfterEach.get(5)).isNotEqualTo(6);
    }

    @Test
    void ugoros_shouldSendAwayEverybodyInHisRoom_afterHisDeath() {
        final SeerUgoros ugoros = script(SeerUgoros.class);
        final Player backAfterALogin = mock(Player.class);
        final MockedStatic<World> world = mockStatic(World.class);
        statics.add(world);
        world.when(() -> World.forEachVisibleObjectInRange(eq(npc), eq(Player.class), anyInt(), any()))
                .thenAnswer(call -> {
                    call.<Consumer<Player>>getArgument(3).accept(backAfterALogin);
                    return null;
                });
        final List<Object> places = new ArrayList<>();
        doAnswer(call -> places.add(call.getArgument(0))).when(backAfterALogin).teleToLocation(any(Location.class));

        WorldLoopExtension.runInPass(() -> ugoros.onEvent("ugoros_expel", npc, null));

        assertThat(places).hasSize(1);
    }

    @Test
    void stakatoChief_shouldRewardThePartyThatIsThere() {
        final StakatoNest nest = script(StakatoNest.class);
        final Player far = mock(Player.class);
        final Party party = mock(Party.class);
        when(npc.getId()).thenReturn(STAKATO_CHIEF);
        when(player.isInParty()).thenReturn(true);
        when(player.getParty()).thenReturn(party);
        when(party.getMembers()).thenReturn(List.of(player, far));
        final MockedStatic<LocationUtil> distance = mockStatic(LocationUtil.class);
        statics.add(distance);
        distance.when(() -> LocationUtil.checkIfInRange(anyInt(), eq(npc), eq(player), anyBoolean()))
                .thenReturn(true);
        final List<Player> rewarded = new ArrayList<>();
        statics.add(mockStatic(Items.class, call -> {
            if (call.getMethod().getName().equals("grant")) {
                rewarded.add(call.getArgument(1));
            }
            return RETURNS_DEFAULTS.answer(call);
        }));

        WorldLoopExtension.runInPass(() -> nest.onKill(npc, player, false));

        assertThat(rewarded).containsExactly(player);
    }

    @Test
    void latana_shouldGoOnWithTheFight_whenThePlayerIsBackFromANewLogin() {
        final PailakaInjuredDragon pailaka = script(PailakaInjuredDragon.class);
        final Player back = mock(Player.class);
        when(npc.getId()).thenReturn(LATANA);
        for (Player one : List.of(player, back)) {
            when(one.isPlayer()).thenReturn(true);
            when(one.asPlayer()).thenReturn(one);
            when(one.getQuestState(anyString())).thenReturn(mock(QuestState.class));
        }

        WorldLoopExtension.runInPass(() -> pailaka.onCreatureSee(npc, player));
        final List<String> first = List.copyOf(timers);
        timers.clear();
        WorldLoopExtension.runInPass(() -> pailaka.onCreatureSee(npc, player));
        final List<String> again = List.copyOf(timers);
        WorldLoopExtension.runInPass(() -> pailaka.onCreatureSee(npc, back));

        assertThat(first).contains("LATANA_500");
        assertThat(again).isEmpty();
        assertThat(timers).containsExactly("LATANA_2000");
    }

    @Test
    void freya_shouldEndTheRun_whoeverHasGivenTheLastHit() {
        final IceQueensCastleBattle battle = script(IceQueensCastleBattle.class);
        final Npc controller = mock(Npc.class);
        final InstanceWorld run = new InstanceWorld();
        when(manager.getWorld(npc)).thenReturn(run);
        final MockedStatic<DecayTaskManager> decay = mockStatic(DecayTaskManager.class);
        decay.when(DecayTaskManager::getInstance).thenReturn(mock(DecayTaskManager.class));
        statics.add(decay);

        WorldLoopExtension.runInPass(() -> {
            run.setInstance(mock(Instance.class));
            run.setParameter("controller", controller);
            run.setParameter("playersInside", List.of());
            ReflectionTestUtils.invokeMethod(battle, "freyaDied", npc);
        });

        assertThat(timers).containsExactly("FINISH_STAGE", "FINISH_WORLD");
    }

    @Test
    void iceQueensCastle_shouldCountOnlyForWhoWasSentThere() {
        final IceQueensCastle castle = script(IceQueensCastle.class);
        final InstanceWorld run = new InstanceWorld();
        when(manager.getWorld(npc)).thenReturn(run);
        final QuestState notYetSent = mock(QuestState.class);
        when(player.getObjectId()).thenReturn(1);
        when(player.getQuestState(anyString())).thenReturn(notYetSent);
        final MockedStatic<World> world = mockStatic(World.class);
        world.when(() -> World.getPlayer(1)).thenReturn(player);
        statics.add(world);

        WorldLoopExtension.runInPass(() -> {
            run.setInstance(mock(Instance.class));
            run.addAllowed(player);
            castle.onEvent("TIMER_SCENE_21", npc, null);
        });

        verify(notYetSent, never()).setMemoState(anyInt());
    }
}
