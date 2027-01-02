/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others.TerritoryManagers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.character.Nobility;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.RankChanges;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.rank.Ranks;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q00235_MimirsElixir.Q00235_MimirsElixir;
import app.l2nx.highfive.scripts.quests.Q00236_SeedsOfChaos.Q00236_SeedsOfChaos;
import app.l2nx.highfive.scripts.quests.Q00241_PossessorOfAPreciousSoul1.Q00241_PossessorOfAPreciousSoul1;
import app.l2nx.highfive.scripts.quests.Q00242_PossessorOfAPreciousSoul2.Q00242_PossessorOfAPreciousSoul2;
import app.l2nx.highfive.scripts.quests.Q00246_PossessorOfAPreciousSoul3.Q00246_PossessorOfAPreciousSoul3;
import app.l2nx.highfive.scripts.quests.Q00247_PossessorOfAPreciousSoul4.Q00247_PossessorOfAPreciousSoul4;
import app.l2nx.highfive.shop.Multisells;
import app.l2nx.highfive.territory.TerritoryWarSettings;
import app.l2nx.highfive.territory.TerritoryWars;
import app.l2nx.highfive.territory.WarReward;
import app.l2nx.highfive.territory.model.WarPoints;
import java.time.Instant;
import java.util.Map;
import java.util.stream.IntStream;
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
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class TerritoryManagersTest {
    private static final int MANAGER_OF_GIRAN = 36492;
    private static final int GIRAN = 3;
    private static final int BADGE_OF_GIRAN = 13759;
    private static final int BADGE_OF_DION = 13758;
    private static final int ADENA = 57;
    private static final int TIARA = 7694;

    private final TerritoryWarSettings settings = mock(TerritoryWarSettings.class);
    private final TerritoryWars wars = mock(TerritoryWars.class);
    private final Bag bag = new Bag();
    private final Multisells multisells = mock(Multisells.class);
    private final Quests quests = mock(Quests.class);
    private final Nobility nobility = mock(Nobility.class);
    private ScriptPlay play;
    private Player player;
    private Npc manager;

    @BeforeEach
    void setUp() {
        when(settings.badges()).thenReturn(new TerritoryWarSettings.Badges(100, 50, 80));
        final QuestProgress notDone = mock(QuestProgress.class);
        when(quests.of(any(), any())).thenReturn(notDone);
        play = new ScriptPlay(new TerritoryManagers(settings, wars, bag, multisells, quests, nobility));
        player = play.player();
        when(player.getLevel()).thenReturn(75);
        when(player.getPlayerClass()).thenReturn(PlayerClass.GLADIATOR);
        when(player.getRace()).thenReturn(Race.HUMAN);
        manager = play.npc(MANAGER_OF_GIRAN);
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    @ParameterizedTest(name = "level {0}, {1}: {2}")
    @CsvSource({"39, GLADIATOR, 36490-08.html", "40, WARRIOR, 36490-08.html", "40, GLADIATOR, 36492.html"})
    void firstTalk_shouldOpenThePage(int level, PlayerClass of, String page) {
        when(player.getLevel()).thenReturn(level);
        when(player.getPlayerClass()).thenReturn(of);

        play.firstTalk(player, manager);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest(name = "{0}: {2} with {1}")
    @CsvSource({"36490, 13757, 364900001", "36492, 13759, 364920001", "36498, 13765, 364980001"})
    void goods_shouldOpenWithABadgeOfTheTerritory(int npcId, int badge, int list) {
        final Npc npc = play.npc(npcId);
        bag.with(badge == BADGE_OF_DION ? BADGE_OF_GIRAN : BADGE_OF_DION, 5);
        play.click(player, npc, "BuyProducts");
        assertThat(play.pagesOf(player)).containsExactly("36490-02.html");

        bag.with(badge, 1);
        play.click(player, npc, "BuyProducts");

        verify(multisells).open(npc, player, list);
    }

    @Nested
    class TheNoble {
        @Test
        void price_shouldStandOnThePage() {
            play.write("36490-04.html", "%badge% badges");

            play.click(player, manager, "36490-04.html");

            assertThat(play.pagesOf(player)).containsExactly("100 badges");
        }

        @ParameterizedTest(name = "noble {0}, level {1}, {2} badges: {3}")
        @CsvSource({
            "true, 74, 0, 36490-05.html",
            "false, 74, 0, 36490-06.html",
            "false, 75, 99, 36490-02.html",
        })
        void manager_shouldRefuse_withTheFirstReason(boolean noble, int level, int badges, String page) {
            WorldLoopExtension.runInPass(() -> Ranks.keep(player, noble, false));
            when(player.getLevel()).thenReturn(level);
            bag.with(BADGE_OF_DION, 500);
            if (badges > 0) {
                bag.with(BADGE_OF_GIRAN, badges);
            }
            final Map<Integer, Long> before = bag.content();

            play.click(player, manager, "MakeMeNoble");

            assertThat(play.pagesOf(player)).containsExactly(page);
            assertThat(bag.content()).isEqualTo(before);
            verifyNoInteractions(nobility);
            verify(quests, never()).complete(any(), any());
        }

        @ParameterizedTest(name = "{0}: {1}")
        @CsvSource({"HUMAN, false", "KAMAEL, true"})
        void noble_shouldBeMade_andHaveTheQuestsBehindThem(Race race, boolean seedsOfChaos) {
            when(player.getRace()).thenReturn(race);
            bag.with(BADGE_OF_GIRAN, 101);
            fillWithTheItemsOfTheQuests();

            play.click(player, manager, "MakeMeNoble");

            assertThat(bag.content()).isEqualTo(Map.of(BADGE_OF_GIRAN, 1L, TIARA, 1L));
            verify(quests).complete(player, Q00241_PossessorOfAPreciousSoul1.class);
            verify(quests).complete(player, Q00242_PossessorOfAPreciousSoul2.class);
            verify(quests).complete(player, Q00246_PossessorOfAPreciousSoul3.class);
            verify(quests).complete(player, Q00247_PossessorOfAPreciousSoul4.class);
            verify(quests).complete(player, seedsOfChaos ? Q00236_SeedsOfChaos.class : Q00235_MimirsElixir.class);
            verify(quests, never())
                    .complete(player, seedsOfChaos ? Q00235_MimirsElixir.class : Q00236_SeedsOfChaos.class);
            verify(nobility).grant(player);
            assertThat(play.pagesOf(player)).containsExactly("36490-07.html");
        }

        @Test
        void itemsOfAQuest_shouldStay_whenItWasDone() {
            final QuestProgress done = mock(QuestProgress.class);
            when(done.isCompleted()).thenReturn(true);
            when(quests.of(player, Q00241_PossessorOfAPreciousSoul1.class)).thenReturn(done);
            when(quests.of(player, Q00246_PossessorOfAPreciousSoul3.class)).thenReturn(done);
            bag.with(BADGE_OF_GIRAN, 100);
            fillWithTheItemsOfTheQuests();

            play.click(player, manager, "MakeMeNoble");

            assertThat(bag.content()).containsOnlyKeys(TIARA, 7587, 7588, 7589, 7597, 7598, 7599, 7591, 7592, 7593);
        }

        @Test
        void noble_shouldCostNothing_whenThePriceIsZero() {
            when(settings.badges()).thenReturn(new TerritoryWarSettings.Badges(0, 50, 80));

            play.click(player, manager, "MakeMeNoble");

            assertThat(bag.content()).isEqualTo(Map.of(TIARA, 1L));
            verify(nobility).grant(player);
        }

        @Test
        void nobility_shouldShowThePlayerTheNewRank() {
            try (MockedStatic<RankChanges> changes = mockStatic(RankChanges.class)) {
                new Nobility().grant(player);

                changes.verify(() -> RankChanges.setNoble(player, true));
            }
            verify(player).updateUserInfo();
        }

        private void fillWithTheItemsOfTheQuests() {
            IntStream.of(7587, 7588, 7589, 7597, 7598, 7599, 7595, 7678, 7591, 7592, 7593, 7679, 1239, 1246, 5011)
                    .forEach(itemId -> bag.with(itemId, 2));
        }
    }

    @Nested
    class TheReward {
        @ParameterizedTest(name = "{0}, war {1}, castle {2}, {3} badges: {4}")
        @CsvSource({
            "CalcRewards, true, 3, 12, reward-0a.html",
            "CalcRewards, false, 0, 0, reward-0a.html",
            "CalcRewards, false, 2, 12, reward-0b.html of Dion",
            "CalcRewards, false, 2, 0, reward-0b.html of Dion",
            "CalcRewards, false, 3, 0, reward-0a.html",
            "CalcRewards, false, 3, 12, Giran gives 12 and 60000",
            "ReceiveRewards, true, 3, 12, reward-0a.html",
            "ReceiveRewards, false, 0, 0, reward-0a.html",
            "ReceiveRewards, false, 2, 12, reward-0b.html of Dion",
            "ReceiveRewards, false, 3, 0, reward-0a.html"
        })
        void manager_shouldAnswer_withoutGivingAnything(
                String link, boolean atWar, int castle, int badges, String page) {
            when(wars.isOn()).thenReturn(atWar);
            when(wars.rewardOf(player))
                    .thenReturn(castle == 0 ? null : new WarReward(castle, castle == GIRAN ? "Giran" : "Dion", badges));
            play.write("reward-0b.html", "reward-0b.html of %castle%");
            play.write("reward-1.html", "%castle% gives %badge% and %adena%");

            play.click(player, manager, link);

            assertThat(play.pagesOf(player)).containsExactly(page);
            assertThat(bag.content()).isEmpty();
        }

        @Test
        void reward_shouldBePaidOnce() {
            WorldLoopExtension.runInPass(() -> WarPoints.KEY.attach(
                    player,
                    WarPoints.builder()
                            .warStartedAt(Instant.EPOCH)
                            .territoryId(83)
                            .build()));
            when(wars.rewardOf(player))
                    .thenAnswer(_ ->
                            WarPoints.KEY.get(player) == WarPoints.NONE ? null : new WarReward(GIRAN, "Giran", 12));

            play.click(player, manager, "ReceiveRewards");
            play.click(player, manager, "ReceiveRewards");

            assertThat(bag.content()).isEqualTo(Map.of(BADGE_OF_GIRAN, 12L, ADENA, 60_000L));
            assertThat(play.pagesOf(player)).containsExactly("reward-2.html", "reward-0a.html");
        }
    }
}
