/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00456_DontKnowDontCare;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.npc.AggroInfo;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.interfaces.IPositionable;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.LocationUtil;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

// The constructor registers the quest with the script engine; the mock runs the real handlers without it.
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00456_DontKnowDontCareTest {
    private static final int DRAKE_LORD = 25725;
    private static final int DRAKE_LORD_CORPSE = 32884;
    private static final int DRAKE_LORD_ESSENCE = 17251;
    private static final int RAIDERS = 18;

    private final Q00456_DontKnowDontCare quest = mock(Q00456_DontKnowDontCare.class, CALLS_REAL_METHODS);
    private final Player raider = mock(Player.class);
    private final Attackable boss = mock(Attackable.class);
    private final Npc corpse = mock(Npc.class);
    private MockedStatic<Quest> questStatics;
    private MockedStatic<LocationUtil> distances;

    @BeforeEach
    void killTheBoss() throws ReflectiveOperationException {
        final Field allowed = Q00456_DontKnowDontCare.class.getDeclaredField("allowedPlayerMap");
        allowed.setAccessible(true);
        allowed.set(quest, new HashMap<>());
        doNothing().when(quest).startQuestTimer(anyString(), anyLong(), any(), any());

        final CommandChannel channel = mock(CommandChannel.class);
        when(channel.getMemberCount()).thenReturn(RAIDERS);
        final Party party = mock(Party.class);
        when(party.isInCommandChannel()).thenReturn(true);
        when(party.getCommandChannel()).thenReturn(channel);
        final QuestState state = mock(QuestState.class);
        when(state.isCond(1)).thenReturn(true);
        when(raider.isInParty()).thenReturn(true);
        when(raider.getParty()).thenReturn(party);
        when(raider.isPlayer()).thenReturn(true);
        when(raider.asPlayer()).thenReturn(raider);
        when(raider.getObjectId()).thenReturn(268_400_001);
        when(raider.getQuestState(any())).thenReturn(state);

        when(boss.getId()).thenReturn(DRAKE_LORD);
        when(boss.asAttackable()).thenReturn(boss);
        when(boss.getAggroList()).thenReturn(Map.of(raider, new AggroInfo(raider)));
        when(corpse.getId()).thenReturn(DRAKE_LORD_CORPSE);
        when(corpse.getObjectId()).thenReturn(268_500_001);

        questStatics = mockStatic(Quest.class);
        questStatics
                .when(() -> Quest.addSpawn(eq(DRAKE_LORD_CORPSE), any(IPositionable.class), anyBoolean(), anyLong()))
                .thenReturn(corpse);
        distances = mockStatic(LocationUtil.class);
        distances
                .when(() -> LocationUtil.checkIfInRange(anyInt(), any(), any(), anyBoolean()))
                .thenReturn(true);
        WorldLoopExtension.runInPass(() -> quest.onKill(boss, raider, false));
    }

    @AfterEach
    void closeStatics() {
        distances.close();
        questStatics.close();
    }

    @Test
    void onKill_shouldLetTheCorpseGoByItsOwnTimer() {
        verify(quest).startQuestTimer("unspawnRaidCorpse", 300_000, corpse, null);
    }

    @Test
    void onFirstTalk_shouldGiveTheEssenceOncePerRaid_whateverBecameOfIt() {
        // The bag is empty again at the second talk, as after the quest was finished and taken anew.
        final List<String> pages = WorldLoopExtension.callInPass(
                () -> List.of(quest.onFirstTalk(corpse, raider), quest.onFirstTalk(corpse, raider)));

        assertThat(pages).containsExactly(DRAKE_LORD_CORPSE + "-01.html", DRAKE_LORD_CORPSE + "-02.html");
        questStatics.verify(() -> Quest.giveItems(raider, DRAKE_LORD_ESSENCE, 1));
    }
}
