/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.TerritoryWarScripts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyByte;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.State;
import app.l2nx.highfive.mechanics.siege.TerritoryWard;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestLog;
import app.l2nx.highfive.scripts.quests.QuestProgress;
import java.time.Duration;
import java.util.Collection;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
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
    private final TerritoryWarManager manager = mock(TerritoryWarManager.class);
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
        wars.when(TerritoryWarManager::getInstance).thenReturn(manager);
        when(manager.getRegisteredTerritoryId(fighter)).thenReturn(TERRITORY);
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
            // The blow has taken its HP by the time the script hears of it.
            when(catapult.getMaxHp()).thenReturn(100);
            when(catapult.getCurrentHp()).thenReturn(99.0);
            when(catapult.isScriptValue(0)).thenReturn(true, false);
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

        @Test
        void onAttack_shouldNotCallTheDefendersAgain_whenItHasBeenHealedInBetween() {
            WorldLoopExtension.runInPass(() -> {
                war.onAttack(catapult, mock(Player.class), 1, false);
                when(catapult.getCurrentHp()).thenReturn(100.0);
                war.onAttack(catapult, mock(Player.class), 1, false);
            });

            verify(protect).setState(State.STARTED, false);
        }
    }

    @Nested
    class OnSkillSee {
        private static final int WARD_TRANSPORT = 847;

        @Test
        void onSkillSee_shouldTellThatTheOutpostIsNoTarget_whenTheCarrierOfAWardHasNoTerritory() {
            final Npc outpost = mock(Npc.class);
            final Skill transport = mock(Skill.class);
            when(transport.getId()).thenReturn(WARD_TRANSPORT);
            final TerritoryWard ward = mock(TerritoryWard.class);
            when(manager.getTerritoryWard(fighter)).thenReturn(ward);
            when(manager.getRegisteredTerritoryId(fighter)).thenReturn(0);
            when(manager.getHQForTerritory(0)).thenThrow(new NullPointerException("no territory 0"));

            WorldLoopExtension.runInPass(() -> war.onSkillSee(outpost, fighter, transport, List.of(outpost), false));

            verify(fighter).tell(MessageKey.INVALID_TARGET);
            verifyNoInteractions(ward);
            verify(manager, never()).addTerritoryWard(anyInt(), anyInt(), anyInt(), anyBoolean());
        }
    }

    /** The recorder kills no players. */
    @Nested
    class OnDeath {
        private static final int ENEMY_TERRITORY = 82;
        private static final int KILL_QUEST = 734;
        private static final int KILLS = 3;

        private final Player killer = mock(Player.class);
        private final Player victim = mock(Player.class);
        private final QuestState ofTheVictim = mock(QuestState.class);
        private MockedStatic<Quest> gifts;
        private QuestProgress progress;

        @BeforeEach
        void meetInTheWar() {
            gifts = mockStatic(Quest.class);
            when(war.getId()).thenReturn(KILL_QUEST);
            war.npcString = new NpcStringId[] {
                NpcStringId.YOU_HAVE_DEFEATED_S2_OF_S1_KNIGHTS, NpcStringId.YOU_WEAKENED_THE_ENEMY_S_DEFENSE
            };
            progress = QuestProgress.of(killer);
            progress.set("kill", 0);
            progress.set("max", KILLS);
            when(killer.asPlayer()).thenReturn(killer);
            when(manager.getRegisteredTerritoryId(killer)).thenReturn(TERRITORY);
            when(victim.isPlayer()).thenReturn(true);
            when(victim.getLevel()).thenReturn(61);
            when(manager.getRegisteredTerritoryId(victim)).thenReturn(ENEMY_TERRITORY);
            when(ofTheVictim.getPlayer()).thenReturn(victim);
        }

        @AfterEach
        void close() {
            gifts.close();
        }

        private void kill(int times) {
            WorldLoopExtension.runInPass(() -> {
                for (int i = 0; i < times; i++) {
                    war.onDeath(killer, victim, ofTheVictim);
                }
            });
        }

        private void isRewarded(boolean rewarded) {
            gifts.verify(() -> Quest.addExpAndSp(killer, 534_000, 51_000), times(rewarded ? 1 : 0));
            verify(manager, times(rewarded ? 1 : 0)).giveTWQuestPoint(killer);
            assertThat(progress.hasEnded()).isEqualTo(rewarded);
        }

        @ParameterizedTest(name = "{0} kills: rewarded {1}")
        @CsvSource({"2, false", "3, true"})
        void onDeath_shouldRewardTheKiller_afterTheKillsAskedFor(int kills, boolean rewarded) {
            kill(kills);

            isRewarded(rewarded);
            verify(manager, times(kills)).giveTWPoint(killer, ENEMY_TERRITORY, 1);
        }

        @Test
        void onDeath_shouldRewardOnceADay(ManualGameClock clock) {
            kill(KILLS);
            isRewarded(true);
            progress = QuestProgress.of(killer);
            progress.set("max", KILLS);

            kill(2 * KILLS);
            isRewarded(1);
            assertThat(progress.hasEnded()).isFalse();
            verify(manager, times(3 * KILLS)).giveTWPoint(killer, ENEMY_TERRITORY, 1);

            clock.advance(Duration.ofDays(1));
            kill(KILLS);
            isRewarded(2);
        }

        private void isRewarded(int times) {
            gifts.verify(() -> Quest.addExpAndSp(killer, 534_000, 51_000), times(times));
            verify(manager, times(times)).giveTWQuestPoint(killer);
        }

        @ParameterizedTest(name = "the killer of territory {0}, the victim of level {1}")
        @CsvSource({ENEMY_TERRITORY + ", 61", "0, 61", TERRITORY + ", 60"})
        void onDeath_shouldNotCount_theOwnSideAndTheWeak(int side, int level) {
            when(manager.getRegisteredTerritoryId(killer)).thenReturn(side);
            when(victim.getLevel()).thenReturn(level);

            kill(KILLS);

            isRewarded(false);
        }

        @ParameterizedTest(name = "the member near: {0}")
        @ValueSource(booleans = {true, false})
        void onDeath_shouldCountForTheMembersNearby(boolean near) {
            final Player member = mock(Player.class);
            final Party party = mock(Party.class);
            doAnswer(call -> call.<Collection<Player>>getArgument(0).addAll(List.of(killer, member)))
                    .when(party)
                    .collectMembers(any());
            when(killer.getParty()).thenReturn(party);
            when(manager.getRegisteredTerritoryId(member)).thenReturn(TERRITORY);
            when(member.getX()).thenReturn(near ? 0 : 50_000);
            final QuestProgress ofTheMember = QuestProgress.of(member);
            ofTheMember.set("max", KILLS);

            kill(KILLS);

            isRewarded(true);
            assertThat(ofTheMember.hasEnded()).isEqualTo(near);
        }
    }
}
