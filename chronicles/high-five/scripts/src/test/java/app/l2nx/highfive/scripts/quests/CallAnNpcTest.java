/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.RETURNS_DEFAULTS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.ai.AttackableAI;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.State;
import app.l2nx.highfive.mechanics.variables.NpcVariables;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.quests.Q00114_ResurrectionOfAnOldManager.Q00114_ResurrectionOfAnOldManager;
import app.l2nx.highfive.scripts.quests.Q10283_RequestOfIceMerchant.Q10283_RequestOfIceMerchant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import lombok.Builder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;
import org.mockito.invocation.InvocationOnMock;

/** The quests in which one player at a time calls an NPC: whatever becomes of that player, the next one may call. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class CallAnNpcTest {
    private static final Call GOLEM = Call.builder()
            .quest(Q00114_ResurrectionOfAnOldManager.class)
            .at(32047)
            .event("32047-15b.html")
            .cond(10)
            .build();

    private final List<Spawned> spawned = new ArrayList<>();
    private final List<Timer> timers = new ArrayList<>();
    private MockedStatic<Quest> statics;

    static Stream<Call> calls() {
        return Stream.of(
                GOLEM,
                Call.builder()
                        .quest(Q10283_RequestOfIceMerchant.class)
                        .at(32022)
                        .event("32022-02.html")
                        .cond(2)
                        .memoState(2)
                        .build());
    }

    @BeforeEach
    void stubTheWorld() {
        statics = mockStatic(Quest.class, this::answerOfTheWorld);
    }

    @AfterEach
    void closeStatics() {
        statics.close();
    }

    @ParameterizedTest
    @MethodSource("calls")
    void onEvent_shouldCallForTheNextPlayer_whenTheFirstLeftTheWorld(Call call) {
        final Quest quest = questOf(call);
        final Npc at = npc(call.at());

        call(quest, call, at, 1);
        call(quest, call, at, 2);
        final int whileItIsThere = spawned.size();
        endTheTimeWithoutThePlayers(quest);
        call(quest, call, at, 2);

        assertThat(whileItIsThere).isEqualTo(1);
        assertThat(spawned).hasSize(2);
    }

    @Test
    void onTalk_shouldOfferTheCallToTheNextPlayer_whenAStrangerKilledTheMonster() {
        final Quest quest = questOf(GOLEM);
        final Npc at = npc(GOLEM.at());
        final String offer = talk(quest, GOLEM, at, 2);

        call(quest, GOLEM, at, 1);
        final Npc monster = spawned.getFirst().npc();
        when(monster.isDead()).thenReturn(true);
        WorldLoopExtension.runInPass(() -> quest.onKill(monster, mock(Player.class), false));
        endTheTimeWithoutThePlayers(quest);
        final String offerAfterTheKill = talk(quest, GOLEM, at, 2);
        call(quest, GOLEM, at, 2);

        assertThat(offerAfterTheKill).isEqualTo(offer);
        assertThat(spawned).hasSize(2);
    }

    @Test
    void onEvent_shouldLeaveTheNextGolemAlone_whenTheTimeOfTheFirstIsOver() {
        final Quest quest = questOf(GOLEM);
        final Npc at = npc(GOLEM.at());

        call(quest, GOLEM, at, 1);
        final Npc first = spawned.getFirst().npc();
        when(first.isDead()).thenReturn(true);
        final List<Timer> ofTheFirst = List.copyOf(timers);
        call(quest, GOLEM, at, 2);
        WorldLoopExtension.runInPass(
                () -> ofTheFirst.forEach(timer -> quest.onEvent(timer.name(), timer.npc(), timer.player())));

        verify(spawned.getLast().npc(), never()).deleteMe();
    }

    private Quest questOf(Call call) {
        final Quest quest = mock(call.quest(), CALLS_REAL_METHODS);
        QuestFields.fill(quest, call.quest());
        doAnswer(start -> timers.add(new Timer(start.getArgument(0), start.getArgument(2), start.getArgument(3))))
                .when(quest)
                .startQuestTimer(anyString(), anyLong(), any(), any());
        doAnswer(_ -> null).when(quest).cancelQuestTimers(anyString());
        return quest;
    }

    private void call(Quest quest, Call call, Npc at, int playerId) {
        final Player player = player(call, playerId);
        WorldLoopExtension.runInPass(() -> quest.onEvent(call.event(), at, player));
    }

    private String talk(Quest quest, Call call, Npc at, int playerId) {
        final Player player = player(call, playerId);
        return WorldLoopExtension.callInPass(() -> quest.onTalk(at, player));
    }

    /** As in the world: the timers of a player end when the player leaves, those of an NPC when it is gone. */
    private void endTheTimeWithoutThePlayers(Quest quest) {
        final List<Timer> due = List.copyOf(timers);
        timers.clear();
        WorldLoopExtension.runInPass(() -> {
            due.stream()
                    .filter(timer -> (timer.player() == null) && !timer.npc().isDecayed())
                    .forEach(timer -> quest.onEvent(timer.name(), timer.npc(), null));
            spawned.stream()
                    .filter(Spawned::goesByItself)
                    .forEach(gone -> gone.npc().deleteMe());
        });
    }

    private Object answerOfTheWorld(InvocationOnMock call) throws Throwable {
        return switch (call.getMethod().getName()) {
            case "addSpawn" -> {
                final Npc npc = npc(call.getArgument(0));
                spawned.add(new Spawned(
                        npc,
                        Stream.of(call.getArguments()).anyMatch(value -> value instanceof Long delay && (delay > 0))));
                yield npc;
            }
            case "hasQuestItems" -> false;
            case "getNoQuestMsg" -> "no quest";
            default -> RETURNS_DEFAULTS.answer(call);
        };
    }

    private static Player player(Call call, int objectId) {
        final QuestState state = mock(QuestState.class);
        when(state.getState()).thenReturn(State.STARTED);
        when(state.isStarted()).thenReturn(true);
        when(state.getCond()).thenReturn(call.cond());
        when(state.isCond(anyInt())).thenAnswer(asked -> asked.<Integer>getArgument(0) == call.cond());
        when(state.isMemoState(anyInt())).thenAnswer(asked -> asked.<Integer>getArgument(0) == call.memoState());
        final Player player = mock(Player.class);
        when(player.getName()).thenReturn("Player" + objectId);
        when(player.getObjectId()).thenReturn(objectId);
        when(player.getQuestState(any())).thenReturn(state);
        return player;
    }

    private static Npc npc(int npcId) {
        final Monster npc = mock(Monster.class);
        final NpcVariables variables = new NpcVariables();
        final int[] scriptValue = new int[1];
        when(npc.getId()).thenReturn(npcId);
        when(npc.asMonster()).thenReturn(npc);
        when(npc.asAttackable()).thenReturn(npc);
        when(npc.getAI()).thenReturn(mock(AttackableAI.class));
        when(npc.getVariables()).thenReturn(variables);
        when(npc.getScriptValue()).thenAnswer(_ -> scriptValue[0]);
        doAnswer(set -> scriptValue[0] = set.getArgument(0)).when(npc).setScriptValue(anyInt());
        when(npc.deleteMe()).thenAnswer(_ -> {
            when(npc.isDecayed()).thenReturn(true);
            return true;
        });
        return npc;
    }

    @Builder(toBuilder = true)
    private record Call(Class<? extends Quest> quest, int at, String event, int cond, int memoState) {
        @Override
        public String toString() {
            return quest.getSimpleName() + ", " + event;
        }
    }

    private record Timer(String name, Npc npc, Player player) {}

    private record Spawned(Npc npc, boolean goesByItself) {}
}
