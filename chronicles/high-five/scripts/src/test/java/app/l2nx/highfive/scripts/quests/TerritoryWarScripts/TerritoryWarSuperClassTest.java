/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.TerritoryWarScripts;

import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyByte;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.State;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestLog;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class TerritoryWarSuperClassTest {
    private static final int TERRITORY = 81;
    private static final int GLADIATOR = 2;

    // The listener of a login needs the containers of a whole server.
    private final TerritoryWarSuperClass war = mock(
            TerritoryWarSuperClass.class,
            call -> List.of("setPlayerLoginId", "getListeners")
                            .contains(call.getMethod().getName())
                    ? List.of()
                    : call.callRealMethod());
    private final Player fighter = mock(Player.class);
    private final QuestState territory = mock(QuestState.class);
    private final QuestState kill = mock(QuestState.class);
    private MockedStatic<QuestLog> questLog;
    private MockedStatic<TerritoryWarManager> wars;

    @BeforeEach
    void putTheFighterIntoTheWorld() {
        TerritoryWarSuperClassLoader.getForTheSakeScripts().put(TERRITORY, quest("territory"));
        TerritoryWarSuperClassLoader.getKillTheScripts().put(GLADIATOR, quest("kill"));
        when(kill.getQuestName()).thenReturn("kill");
        when(fighter.getPlayerClass()).thenReturn(PlayerClass.GLADIATOR);
        when(fighter.getLevel()).thenReturn(80);
        when(fighter.getObjectId()).thenReturn(0x10000001);
        when(fighter.isPlayer()).thenReturn(true);
        wars = mockStatic(TerritoryWarManager.class);
        final TerritoryWarManager registration = mock(TerritoryWarManager.class);
        wars.when(TerritoryWarManager::getInstance).thenReturn(registration);
        when(registration.getRegisteredTerritoryId(fighter)).thenReturn(TERRITORY);
        when(fighter.getQuestState("territory")).thenReturn(territory);
        when(fighter.getQuestState("kill")).thenReturn(kill);
        questLog = mockStatic(QuestLog.class);
        WorldLoopExtension.runInPass(() -> World.addObject(fighter));
    }

    @AfterEach
    void forget() {
        WorldLoopExtension.runInPass(() -> World.removeObject(fighter));
        questLog.close();
        wars.close();
        TerritoryWarSuperClassLoader.getForTheSakeScripts().clear();
        TerritoryWarSuperClassLoader.getKillTheScripts().clear();
    }

    private static TerritoryWarSuperClass quest(String name) {
        final TerritoryWarSuperClass quest = mock(TerritoryWarSuperClass.class);
        when(quest.getName()).thenReturn(name);
        return quest;
    }

    @Nested
    class SetOnEnterWorld {
        @Test
        void setOnEnterWorld_shouldBeginTheQuestsOfAFighterInItsTurn() {
            try (BusyMassWork others = new BusyMassWork()) {
                WorldLoopExtension.runInPass(() -> war.setOnEnterWorld(true));
                verify(territory, never()).setState(anyByte(), anyBoolean());

                others.end();
            }

            verify(territory).setState(State.STARTED, false);
            verify(territory).setCond(1);
            questLog.verify(() -> QuestLog.askOfDeath(fighter, "kill"));
        }

        @Test
        void setOnEnterWorld_shouldEndTheQuestsOfWhoLeavesBeforeItsTurn() {
            try (BusyMassWork others = new BusyMassWork()) {
                WorldLoopExtension.runInPass(() -> {
                    war.setOnEnterWorld(false);
                    MassWork.finish(fighter);
                });

                verify(territory).exitQuest(false);
                others.end();
            }

            verify(territory).exitQuest(false);
        }

        @Test
        void setOnEnterWorld_shouldNoLongerAskOfTheDeathOfAFighter_whenTheWarEnds() {
            WorldLoopExtension.runInPass(() -> war.setOnEnterWorld(false));

            questLog.verify(() -> QuestLog.forgetDeathOf(fighter, "kill"));
        }
    }

    @Nested
    class OnAttack {
        private static final int CATAPULT = 36499;

        private final Npc catapult = mock(Npc.class);
        private final QuestState protect = mock(QuestState.class);

        @BeforeEach
        void guardTheCatapult() {
            war.NPC_IDS = new int[] {CATAPULT};
            when(war.getTerritoryIdForThisNPCId(CATAPULT)).thenReturn(TERRITORY);
            when(war.getName()).thenReturn("protect");
            when(catapult.getId()).thenReturn(CATAPULT);
            when(fighter.getQuestState("protect")).thenReturn(protect);
        }

        @Test
        void onAttack_shouldCallEachDefenderInItsTurn() {
            try (BusyMassWork others = new BusyMassWork()) {
                WorldLoopExtension.runInPass(() -> war.onAttack(catapult, mock(Player.class), 1, false));
                verify(protect, never()).setState(anyByte(), anyBoolean());

                others.end();
            }

            verify(protect).setState(State.STARTED, false);
            verify(protect).setCond(1);
        }
    }
}
