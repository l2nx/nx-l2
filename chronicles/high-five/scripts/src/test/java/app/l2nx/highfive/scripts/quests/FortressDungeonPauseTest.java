/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.managers.GlobalVariablesManager;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q00511_AwlUnderFoot.Q00511_AwlUnderFoot;
import app.l2nx.highfive.scripts.quests.Q00726_LightWithinTheDarkness.Q00726_LightWithinTheDarkness;
import app.l2nx.highfive.util.LocationUtil;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

/** Two quests lead into dungeons under a fortress. A script begins anew with the server, what is stored stays. */
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class FortressDungeonPauseTest {
    private static final int WARDEN = 35666;
    private static final int WARDEN_OF_ANOTHER_FORTRESS = 35698;
    private static final int FORTRESS = 101;
    private static final int INDEPENDENT = 1;

    // A loop per test: a run leaves its timers scheduled.
    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final Map<String, Long> stored = new HashMap<>();
    private final List<Integer> runs = new ArrayList<>();
    private final List<MockedStatic<?>> statics = new ArrayList<>();

    @BeforeEach
    void stubTheWorld() {
        final GlobalVariablesManager variables = mock(GlobalVariablesManager.class);
        doAnswer(call -> stored.put(call.getArgument(0), call.getArgument(1)))
                .when(variables)
                .set(anyString(), anyLong());
        when(variables.getLong(anyString(), anyLong()))
                .thenAnswer(call -> stored.getOrDefault(call.<String>getArgument(0), call.getArgument(1)));
        final MockedStatic<GlobalVariablesManager> managerOfVariables = mockStatic(GlobalVariablesManager.class);
        managerOfVariables.when(GlobalVariablesManager::getInstance).thenReturn(variables);
        statics.add(managerOfVariables);

        final InstanceManager instances = mock(InstanceManager.class);
        when(instances.createDynamicInstance(anyInt())).thenAnswer(call -> {
            runs.add(call.getArgument(0));
            return mock(Instance.class);
        });
        when(instances.timersOf(anyInt())).thenAnswer(_ -> ScriptPlay.timers().with(Lives.begin()));
        final MockedStatic<InstanceManager> managerOfInstances = mockStatic(InstanceManager.class);
        managerOfInstances.when(InstanceManager::getInstance).thenReturn(instances);
        statics.add(managerOfInstances);

        final MockedStatic<LocationUtil> places = mockStatic(LocationUtil.class);
        places.when(() -> LocationUtil.checkIfInRange(anyInt(), any(), any(), anyBoolean()))
                .thenReturn(true);
        statics.add(places);
        statics.add(mockStatic(Quest.class));
    }

    @AfterEach
    void closeStatics() {
        statics.forEach(MockedStatic::close);
    }

    static Stream<Arguments> quests() {
        return Stream.of(
                Arguments.of(Q00511_AwlUnderFoot.class, "FortressWarden-07.htm"),
                Arguments.of(Q00726_LightWithinTheDarkness.class, "FortWarden-09.htm"));
    }

    @ParameterizedTest
    @MethodSource("quests")
    void enter_shouldBeRefusedToEveryParty_untilFourHoursAfterTheLastRunBegan(
            Class<? extends Quest> type, String refusal) {
        enter(type, WARDEN);
        LOOP.passAfter(Duration.ofHours(4).minusMinutes(1));

        final String tooEarly = enter(type, WARDEN);
        final int runsUntilThen = runs.size();
        LOOP.passAfter(Duration.ofMinutes(1));
        enter(type, WARDEN);

        assertThat(tooEarly).isEqualTo(refusal);
        assertThat(runsUntilThen).isEqualTo(1);
        assertThat(runs).hasSize(2);
    }

    @ParameterizedTest
    @MethodSource("quests")
    void enter_shouldNotCloseTheDungeonOfAnotherFortress(Class<? extends Quest> type) {
        enter(type, WARDEN);

        enter(type, WARDEN_OF_ANOTHER_FORTRESS);

        assertThat(runs).hasSize(2).doesNotHaveDuplicates();
    }

    /** Every time a script the server has just loaded, and a party that has never been there. */
    private String enter(Class<? extends Quest> type, int wardenId) {
        final Quest script = mock(type, CALLS_REAL_METHODS);
        doReturn("page").when(script).getHtm(any(), anyString());
        final Fort fort = mock(Fort.class);
        when(fort.getResidenceId()).thenReturn(FORTRESS);
        when(fort.getFortState()).thenReturn(INDEPENDENT);
        final Npc warden = mock(Npc.class);
        when(warden.getId()).thenReturn(wardenId);
        when(warden.getFort()).thenReturn(fort);

        final Clan clan = mock(Clan.class);
        when(clan.getFortId()).thenReturn(FORTRESS);
        when(clan.getName()).thenReturn("Knights");
        final QuestState progress = mock(QuestState.class);
        when(progress.getCond()).thenReturn(1);
        final Party party = mock(Party.class);
        final Player leader = mock(Player.class);
        when(leader.getClan()).thenReturn(clan);
        when(leader.getParty()).thenReturn(party);
        when(leader.getLevel()).thenReturn(80);
        when(leader.isInsideRadius3D(any(Player.class), anyInt())).thenReturn(true);
        when(leader.getQuestState(any())).thenReturn(progress);
        when(party.getLeader()).thenReturn(leader);
        doAnswer(call -> call.<Collection<Player>>getArgument(0).add(leader))
                .when(party)
                .collectMembers(any());
        return WorldLoopExtension.callInPass(() -> script.onEvent("enter", warden, leader));
    }
}
