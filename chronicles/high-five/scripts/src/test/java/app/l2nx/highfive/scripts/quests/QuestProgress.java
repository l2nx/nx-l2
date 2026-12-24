/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
package app.l2nx.highfive.scripts.quests;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.QuestType;
import app.l2nx.highfive.mechanics.script.State;
import java.util.HashMap;
import java.util.Map;

/** The state of a quest that a player has begun: a real one needs the script manager of a whole server. */
public final class QuestProgress {
    private static final String STEP = "cond";
    private static final String MEMO_STATE = "memoState";

    private final Map<String, String> notes = new HashMap<>(Map.of(STEP, "1"));
    private boolean ended;

    private QuestProgress() {}

    /** The player has begun the quest a test asks for, whichever it is, and no other. */
    public static QuestProgress of(Player player) {
        final QuestProgress progress = new QuestProgress();
        final QuestState state = progress.state(player);
        when(player.getQuestState(any())).thenReturn(state);
        return progress;
    }

    private QuestState state(Player player) {
        final QuestState state = mock(QuestState.class);
        when(state.getPlayer()).thenReturn(player);
        when(state.isStarted()).thenAnswer(_ -> !ended);
        when(state.getState()).thenAnswer(_ -> ended ? State.COMPLETED : State.STARTED);
        when(state.getCond()).thenAnswer(_ -> get(STEP));
        when(state.isCond(anyInt())).thenAnswer(call -> get(STEP) == call.<Integer>getArgument(0));
        when(state.getMemoState()).thenAnswer(_ -> get(MEMO_STATE));
        when(state.isMemoState(anyInt())).thenAnswer(call -> get(MEMO_STATE) == call.<Integer>getArgument(0));
        when(state.getInt(anyString())).thenAnswer(call -> get(call.getArgument(0)));
        doAnswer(call -> set(STEP, call.getArgument(0))).when(state).setCond(anyInt());
        doAnswer(call -> set(STEP, call.getArgument(0))).when(state).setCond(anyInt(), anyBoolean());
        doAnswer(call -> set(MEMO_STATE, call.getArgument(0))).when(state).setMemoState(anyInt());
        doAnswer(call -> set(call.getArgument(0), call.getArgument(1)))
                .when(state)
                .set(anyString(), anyInt());
        doAnswer(call -> notes.put(call.getArgument(0), call.getArgument(1)))
                .when(state)
                .set(anyString(), anyString());
        when(state.remembers(anyString(), any())).thenAnswer(call -> {
            final String id = call.getArgument(1).toString();
            return id.equals(notes.computeIfAbsent(call.getArgument(0), _ -> id));
        });
        doAnswer(call -> notes.remove(call.<String>getArgument(0))).when(state).unset(anyString());
        doAnswer(_ -> ended = true).when(state).exitQuest(anyBoolean());
        doAnswer(_ -> ended = true).when(state).exitQuest(anyBoolean(), anyBoolean());
        doAnswer(_ -> ended = true).when(state).exitQuest(any(QuestType.class));
        doAnswer(_ -> ended = true).when(state).exitQuest(any(QuestType.class), anyBoolean());
        return state;
    }

    public int get(String name) {
        return Integer.parseInt(notes.getOrDefault(name, "0"));
    }

    public String set(String name, int value) {
        return notes.put(name, Integer.toString(value));
    }

    public String write(String name, String value) {
        return notes.put(name, value);
    }

    public int step() {
        return get(STEP);
    }

    public int memoState() {
        return get(MEMO_STATE);
    }

    public boolean hasEnded() {
        return ended;
    }
}
