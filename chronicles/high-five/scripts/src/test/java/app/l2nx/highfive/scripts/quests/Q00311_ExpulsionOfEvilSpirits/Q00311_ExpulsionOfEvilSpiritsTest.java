/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00311_ExpulsionOfEvilSpirits;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.managers.GlobalVariablesManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.ArrayList;
import java.util.List;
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
class Q00311_ExpulsionOfEvilSpiritsTest {
    private static final int VARANGKA = 18808;
    private static final int MINION = 18809;
    private static final int PROTECTION_SOULS_PENDANT = 14848;
    private static final String ALTAR_SPAWN = "altarSpawn";
    // One hit in five calls Varangka.
    private static final int HITS_THAT_SURELY_CALL = 500;

    private final Q00311_ExpulsionOfEvilSpirits quest = mock(Q00311_ExpulsionOfEvilSpirits.class, CALLS_REAL_METHODS);
    private final Player player = mock(Player.class);
    private final Player stranger = mock(Player.class);
    private final Npc altar = mock(Npc.class);
    private final List<Creature> inTheZone = new ArrayList<>();
    private final List<Npc> varangkas = new ArrayList<>();
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private MockedStatic<Quest> questStatics;

    @BeforeEach
    void stubTheWorld() {
        doNothing().when(quest).startQuestTimer(anyString(), anyLong(), any(), any());
        doNothing().when(quest).startTimerAfterDeath(anyString(), anyLong(), any(), any());
        doNothing().when(quest).cancelQuestTimers(anyString());
        final QuestState state = mock(QuestState.class);
        when(state.getPlayer()).thenReturn(player);
        when(state.isCond(1)).thenReturn(true);
        when(player.getQuestState(anyString())).thenReturn(state);
        doReturn(state).when(quest).getRandomPartyMemberState(eq(player), anyInt(), anyInt(), any());
        doReturn(null).when(quest).getRandomPartyMemberState(eq(stranger), anyInt(), anyInt(), any());

        questStatics = mockStatic(Quest.class);
        statics.add(questStatics);
        questStatics
                .when(() -> Quest.hasQuestItems(player, PROTECTION_SOULS_PENDANT))
                .thenReturn(true);
        questStatics
                .when(() -> Quest.addSpawn(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyBoolean(), anyLong()))
                .thenAnswer(call -> spawn(call.getArgument(0)));

        final ZoneType zone = mock(ZoneType.class);
        when(zone.getCharactersInside()).thenAnswer(call -> List.copyOf(inTheZone));
        final ZoneManager zones = mock(ZoneManager.class);
        when(zones.getZoneById(anyInt())).thenReturn(zone);
        final MockedStatic<ZoneManager> zoneManager = mockStatic(ZoneManager.class);
        zoneManager.when(ZoneManager::getInstance).thenReturn(zones);
        statics.add(zoneManager);

        final MockedStatic<GlobalVariablesManager> variables = mockStatic(GlobalVariablesManager.class);
        variables.when(GlobalVariablesManager::getInstance).thenReturn(mock(GlobalVariablesManager.class));
        statics.add(variables);
    }

    @AfterEach
    void closeStatics() {
        statics.forEach(MockedStatic::close);
    }

    @Test
    void onAttack_shouldCallVarangkaAgain_whenAPlayerWithoutTheQuestKilledTheFirst() {
        WorldLoopExtension.runInPass(() -> {
            callVarangka();
            killVarangka(stranger);
            callVarangka();
            // The fields are static: the next test needs them empty.
            killVarangka(player);
        });

        assertThat(varangkas).hasSize(2);
    }

    @Test
    void onKill_shouldTakeThePendantOfThePlayerOnTheQuest() {
        WorldLoopExtension.runInPass(() -> {
            callVarangka();
            killVarangka(player);
        });

        questStatics.verify(() -> Quest.takeItems(player, PROTECTION_SOULS_PENDANT, 1));
    }

    @Test
    void onKill_shouldBringTheAltarBack_whenTheBodyOfAMinionStillLiesThere() {
        WorldLoopExtension.runInPass(() -> {
            callVarangka();
            quest.onKill(spawnedInTheZone(MINION), player, false);
            killVarangka(player);
        });

        verify(quest).startQuestTimer(eq(ALTAR_SPAWN), anyLong(), any(), any());
    }

    @Test
    void onKill_shouldBringTheAltar_whenAGameMasterSpawnedVarangkaWithoutIt() {
        WorldLoopExtension.runInPass(() -> quest.onKill(spawn(VARANGKA), player, false));

        verify(quest).startQuestTimer(eq(ALTAR_SPAWN), anyLong(), any(), any());
    }

    private void callVarangka() {
        quest.onEvent(ALTAR_SPAWN, null, null);
        for (int hit = 0; hit < HITS_THAT_SURELY_CALL; hit++) {
            quest.onAttack(altar, player, 1, false);
        }
    }

    /** The dead leave the zone before the altar comes back, hours later. */
    private void killVarangka(Player killer) {
        quest.onKill(varangkas.getLast(), killer, false);
        inTheZone.clear();
    }

    private Npc spawnedInTheZone(int npcId) {
        return inTheZone.stream()
                .filter(creature -> creature.getId() == npcId)
                .map(Npc.class::cast)
                .findFirst()
                .orElseThrow();
    }

    private Npc spawn(int npcId) {
        final Npc npc = mock(Npc.class);
        when(npc.getId()).thenReturn(npcId);
        inTheZone.add(npc);
        if (npcId == VARANGKA) {
            varangkas.add(npc);
        }
        return npc;
    }
}
