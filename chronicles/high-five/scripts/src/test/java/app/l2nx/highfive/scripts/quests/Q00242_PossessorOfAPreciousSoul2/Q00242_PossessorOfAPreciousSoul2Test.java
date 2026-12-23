/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00242_PossessorOfAPreciousSoul2;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.config.RatesConfig;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.State;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.playerclass.PlayerClasses;
import java.util.Collection;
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

/** Only a subclass may do this quest, so the record of the quests never comes as far as its items. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00242_PossessorOfAPreciousSoul2Test {
    private static final int RESTRAINER_OF_GLORY = 27317;
    private static final int MATILD = 30738;
    private static final int VIRGIL = 31742;
    private static final int CORNERSTONE = 31748;
    private static final int ORB_OF_BINDING = 7595;
    private static final int SORCERY_INGREDIENT = 7596;
    private static final int CARADINE_LETTER = 7678;
    private static final int FAR_AWAY = 50_000;

    private final float rate = RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER;
    private final int partyRange = PlayerConfig.ALT_PARTY_RANGE;
    private final HeldItems items = new HeldItems();
    private final MockedStatic<HtmCache> pages = mockStatic(HtmCache.class);
    private final Q00242_PossessorOfAPreciousSoul2 quest =
            mock(Q00242_PossessorOfAPreciousSoul2.class, CALLS_REAL_METHODS);
    private final Player player = items.player(80, 80, 1_000);
    private final Player friend = items.player(80, 80, 1_000);
    private final Map<String, String> notes = new HashMap<>();
    private final QuestState progress = mock(QuestState.class);
    private int step;

    @BeforeEach
    void startTheQuest() {
        pages.when(HtmCache::getInstance).thenReturn(mock(HtmCache.class));
        // Nothing has loaded the rates, and 0 would let a test of nothing pass.
        RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER = 1;
        PlayerConfig.ALT_PARTY_RANGE = 1_600;
        items.template(ORB_OF_BINDING, "is_stackable", true, "is_questitem", true);
        items.template(SORCERY_INGREDIENT, "is_questitem", true);
        items.template(CARADINE_LETTER);
        when(progress.isStarted()).thenReturn(true);
        when(progress.getState()).thenReturn(State.STARTED);
        when(progress.getPlayer()).thenReturn(player);
        when(progress.getCond()).thenAnswer(_ -> step);
        when(progress.isCond(anyInt())).thenAnswer(call -> call.<Integer>getArgument(0) == step);
        doAnswer(call -> step = call.getArgument(0)).when(progress).setCond(anyInt());
        when(progress.get(anyString())).thenAnswer(call -> notes.get(call.<String>getArgument(0)));
        when(progress.getInt(anyString()))
                .thenAnswer(call -> Integer.parseInt(notes.getOrDefault(call.<String>getArgument(0), "0")));
        doAnswer(call -> notes.put(call.getArgument(0), call.getArgument(1)))
                .when(progress)
                .set(anyString(), anyString());
        doAnswer(call -> notes.remove(call.<String>getArgument(0)))
                .when(progress)
                .unset(anyString());
        when(player.getQuestState(anyString())).thenReturn(progress);
        WorldLoopExtension.runInPass(() -> PlayerClasses.setIndex(player, 1));
    }

    @AfterEach
    void close() {
        RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER = rate;
        PlayerConfig.ALT_PARTY_RANGE = partyRange;
        items.close();
        pages.close();
    }

    private void awaitTheOrbs() {
        step = 9;
        notes.put("awaitsDrops", "1");
    }

    /** With three at a time the fourth orb comes with two more. */
    @ParameterizedTest(name = "rate {0}: {2} orbs after {1} kills")
    @CsvSource({"1, 3, 3", "1, 4, 4", "1, 9, 4", "3, 1, 3", "3, 2, 6", "3, 9, 6"})
    void onKill_shouldGiveOrbs_untilThereAreFour(int multiplier, int kills, int orbs) {
        RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER = multiplier;
        awaitTheOrbs();

        for (int i = 0; i < kills; i++) {
            kill(player);
        }

        assertThat(count(player, ORB_OF_BINDING)).isEqualTo(orbs);
        assertThat(notes.containsKey("awaitsDrops")).as("still hunts").isEqualTo(orbs < 4);
    }

    @ParameterizedTest(name = "rate {0}")
    @ValueSource(ints = {1, 3})
    void onKill_shouldGiveTheOrbToTheMemberOnTheHunt_whenAFriendKills(int multiplier) {
        RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER = multiplier;
        formAParty();
        awaitTheOrbs();

        kill(friend);

        assertThat(count(player, ORB_OF_BINDING)).isEqualTo(multiplier);
        assertThat(count(friend, ORB_OF_BINDING)).isZero();
    }

    @Test
    void onKill_shouldGiveNothing_whenTheMemberOnTheHuntIsTooFarAway() {
        formAParty();
        awaitTheOrbs();
        when(player.getX()).thenReturn(FAR_AWAY);

        kill(friend);

        assertThat(count(player, ORB_OF_BINDING)).isZero();
    }

    @Test
    void onKill_shouldGiveNothing_whenNobodyAwaitsOrbs() {
        formAParty();
        step = 8;

        kill(friend);
        kill(player);

        assertThat(count(player, ORB_OF_BINDING)).isZero();
        assertThat(count(friend, ORB_OF_BINDING)).isZero();
    }

    @ParameterizedTest(name = "rate {0}")
    @ValueSource(ints = {1, 3})
    void matild_shouldGiveOneIngredient(int multiplier) {
        RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER = multiplier;
        step = 7;

        final String page = say("30738-02.html", MATILD);

        assertThat(page).isEqualTo("30738-02.html");
        assertThat(count(player, SORCERY_INGREDIENT)).isEqualTo(1);
    }

    @Test
    void cornerstones_shouldTakeAnOrbEach_andTheFourthShouldLeadOn() {
        awaitTheOrbs();
        for (int i = 0; i < 4; i++) {
            kill(player);
        }

        try (MockedStatic<SkillData> skills = mockStatic(SkillData.class)) {
            skills.when(SkillData::getInstance).thenReturn(mock(SkillData.class));
            for (int i = 1; i <= 4; i++) {
                assertThat(step).isEqualTo(9);
                talk(CORNERSTONE);
                assertThat(count(player, ORB_OF_BINDING)).isEqualTo(4 - i);
            }
        }

        assertThat(step).isEqualTo(10);
    }

    @Test
    void virgil_shouldGiveTheLetter_andEndTheQuest() {
        step = 11;

        assertThat(talk(VIRGIL)).isEqualTo("31742-04.html");

        assertThat(count(player, CARADINE_LETTER)).isEqualTo(1);
        verify(progress).exitQuest(false, true);
    }

    @Test
    void baseClass_shouldGetNothing() {
        WorldLoopExtension.runInPass(() -> PlayerClasses.setIndex(player, 0));
        step = 11;

        assertThat(talk(VIRGIL)).isEqualTo("no_sub.html");
        step = 7;
        assertThat(say("30738-02.html", MATILD)).isEqualTo("no_sub.html");

        assertThat(count(player, CARADINE_LETTER) + count(player, SORCERY_INGREDIENT))
                .isZero();
        verify(progress, never()).exitQuest(false, true);
    }

    private void formAParty() {
        final Party party = mock(Party.class);
        doAnswer(call -> call.<Collection<Player>>getArgument(0).addAll(List.of(friend, player)))
                .when(party)
                .collectMembers(any());
        when(friend.getParty()).thenReturn(party);
        when(player.getParty()).thenReturn(party);
    }

    private void kill(Player killer) {
        WorldLoopExtension.runInPass(() -> quest.onKill(npc(RESTRAINER_OF_GLORY), killer, false));
    }

    private String talk(int npcId) {
        return WorldLoopExtension.callInPass(() -> quest.onTalk(npc(npcId), player));
    }

    private String say(String event, int npcId) {
        return WorldLoopExtension.callInPass(() -> quest.onEvent(event, npc(npcId), player));
    }

    private static Npc npc(int npcId) {
        final Npc npc = mock(Npc.class);
        when(npc.getId()).thenReturn(npcId);
        return npc;
    }

    private static long count(Player player, int itemId) {
        return WorldLoopExtension.<Long>callInPass(() -> player.getInventory().getInventoryItemCount(itemId, -1));
    }
}
