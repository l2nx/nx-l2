/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.RETURNS_DEFAULTS;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.managers.GlobalVariablesManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.quests.Q00132_MatrasCuriosity.Q00132_MatrasCuriosity;
import app.l2nx.highfive.scripts.quests.Q00279_TargetOfOpportunity.Q00279_TargetOfOpportunity;
import app.l2nx.highfive.scripts.quests.Q00307_ControlDeviceOfTheGiants.Q00307_ControlDeviceOfTheGiants;
import app.l2nx.highfive.scripts.quests.Q00416_PathOfTheOrcShaman.Q00416_PathOfTheOrcShaman;
import app.l2nx.highfive.scripts.quests.Q00512_BladeUnderFoot.Q00512_BladeUnderFoot;
import app.l2nx.highfive.scripts.quests.Q10276_MutatedKaneusGludio.Q10276_MutatedKaneusGludio;
import app.l2nx.highfive.scripts.quests.Q10289_FadeToBlack.Q10289_FadeToBlack;
import app.l2nx.highfive.scripts.quests.Q10290_LandDragonConqueror.Q10290_LandDragonConqueror;
import app.l2nx.highfive.scripts.quests.Q10291_FireDragonDestroyer.Q10291_FireDragonDestroyer;
import java.util.List;
import java.util.function.Function;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentMatchers;
import org.mockito.MockedStatic;

/**
 * Somebody without the quest kills the monster of a member of the party. The record of the quests shows it for the others;
 * these need more than a step to come that far.
 */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ChosenPartyMemberTest {
    private static final int DEMON_PRINCE = 25540;
    private static final int BLUEPRINT_PRINCE = 9801;
    private static final int COSMIC_SCOUT = 22373;
    private static final int SEAL_COMPONENT = 15517;
    private static final int POISON_SPIDER = 20038;
    private static final int SPIRIT_NET = 1627;
    private static final int DURKA_PARASITE = 1629;
    private static final int TOMLAN_KAMOS = 18554;
    private static final int TISSUE_TK = 13830;
    private static final int ANTHARAS = 29068;
    private static final int SHABBY_NECKLACE = 15522;
    private static final int MIRACLE_NECKLACE = 15523;
    private static final int VALAKAS = 29028;
    private static final int POOR_NECKLACE = 15524;
    private static final int VALOR_NECKLACE = 15525;
    private static final int HEKATON_PRIME = 25687;
    private static final int ANAYS = 25701;
    private static final int RAID_OF_A_CASTLE = 25563;
    private static final int FRAGMENT = 9798;
    private static final int MARK_OF_SPLENDOR = 15527;
    private static final int MARK_OF_DARKNESS = 15528;

    private final Player killer = mock(Player.class);
    private final Player member = mock(Player.class);
    private final QuestState progress = mock(QuestState.class);
    private final Party party = mock(Party.class);
    private MockedStatic<Quest> statics;

    @BeforeEach
    void formAParty() {
        statics = mockStatic(
                Quest.class,
                call -> call.getMethod().getName().equals("checkDistanceToTarget")
                        ? call.callRealMethod()
                        : RETURNS_DEFAULTS.answer(call));
        when(party.getMemberCount()).thenReturn(2);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(killer, member)))
                .when(party)
                .collectMembers(any());
        when(party.forEachMember(any())).thenAnswer(call -> {
            final Function<Player, Boolean> action = call.getArgument(0);
            return action.apply(killer) && action.apply(member);
        });
        when(killer.getParty()).thenReturn(party);
        when(killer.isInParty()).thenReturn(true);
        when(member.getQuestState(anyString())).thenReturn(progress);
        when(progress.getPlayer()).thenReturn(member);
        when(progress.isStarted()).thenReturn(true);
    }

    @AfterEach
    void closeStatics() {
        statics.close();
    }

    @Test
    void onKill_shouldGiveTheBlueprintToTheMember_whoAwaitsIt() {
        when(progress.get("rewarded_prince")).thenReturn("1");

        kill(mock(Q00132_MatrasCuriosity.class, CALLS_REAL_METHODS), DEMON_PRINCE);

        assertGivenToTheMember(BLUEPRINT_PRINCE);
        verify(progress).set("rewarded_prince", "2");
    }

    @Test
    void onKill_shouldGiveNothing_whenTheMemberIsTooFarAway() {
        when(progress.get("rewarded_prince")).thenReturn("1");
        when(member.getX()).thenReturn(50_000);

        kill(mock(Q00132_MatrasCuriosity.class, CALLS_REAL_METHODS), DEMON_PRINCE);

        statics.verify(() -> Quest.giveItems(any(Player.class), anyInt(), anyLong()), never());
        verify(progress, never()).set(anyString(), anyString());
    }

    @Test
    void onKill_shouldGiveTheSealComponentToTheMember_whoseHuntIsOn() {
        kill(mock(Q00279_TargetOfOpportunity.class, CALLS_REAL_METHODS), COSMIC_SCOUT);

        assertGivenToTheMember(SEAL_COMPONENT);
    }

    @Test
    void onKill_shouldTakeTheParasitesOfTheMember_whenTheSpiritComes() {
        when(progress.isCond(9)).thenReturn(true);
        when(progress.getCond()).thenReturn(9);
        statics.when(() -> Quest.hasQuestItems(member, SPIRIT_NET)).thenReturn(true);
        statics.when(() -> Quest.getQuestItemsCount(member, DURKA_PARASITE)).thenReturn(8L);

        kill(mock(Q00416_PathOfTheOrcShaman.class, CALLS_REAL_METHODS), POISON_SPIDER);

        statics.verify(() -> Quest.takeItems(member, DURKA_PARASITE, -1));
        statics.verify(() -> Quest.takeItems(eq(killer), anyInt(), anyLong()), never());
    }

    @Test
    void onKill_shouldGiveTheTissueToTheMember_whoHasNone() {
        kill(mock(Q10276_MutatedKaneusGludio.class, CALLS_REAL_METHODS), TOMLAN_KAMOS);

        assertGivenToTheMember(TISSUE_TK);
    }

    @Test
    void onKill_shouldGiveNoTissue_whenTheMemberIsInAnotherTown() {
        when(member.getX()).thenReturn(50_000);

        kill(mock(Q10276_MutatedKaneusGludio.class, CALLS_REAL_METHODS), TOMLAN_KAMOS);

        statics.verify(() -> Quest.giveItems(any(Player.class), anyInt(), anyLong()), never());
    }

    @Test
    void onKill_shouldExchangeTheNecklaceOfTheMember_whenAntharasFalls() {
        when(progress.isCond(1)).thenReturn(true);
        statics.when(() -> Quest.hasQuestItems(member, SHABBY_NECKLACE)).thenReturn(true);

        kill(mock(Q10290_LandDragonConqueror.class, CALLS_REAL_METHODS), ANTHARAS);

        statics.verify(() -> Quest.takeItems(member, SHABBY_NECKLACE, -1));
        assertGivenToTheMember(MIRACLE_NECKLACE);
        verify(progress).setCond(2, true);
    }

    @Test
    void onKill_shouldExchangeTheNecklaceOfTheMember_whenValakasFalls() {
        when(progress.isCond(1)).thenReturn(true);
        statics.when(() -> Quest.hasQuestItems(member, POOR_NECKLACE)).thenReturn(true);

        kill(mock(Q10291_FireDragonDestroyer.class, CALLS_REAL_METHODS), VALAKAS);

        statics.verify(() -> Quest.takeItems(member, POOR_NECKLACE, -1));
        assertGivenToTheMember(VALOR_NECKLACE);
        verify(progress).setCond(2, true);
    }

    /** Everybody gets it here, so nothing is drawn: whoever is far away takes nothing from the one who fights. */
    @ParameterizedTest(name = "the member at {0}, in instance {1}: {2}")
    @CsvSource({"0, 0, true", "50000, 0, false", "0, 7, false"})
    void onKill_shouldLeadOnTheMemberWhoIsThere_whenHekatonFalls(int x, int instanceId, boolean isThere) {
        when(progress.isCond(1)).thenReturn(true);
        final QuestState ofTheKiller = progressOfTheKiller();
        when(member.getX()).thenReturn(x);
        when(member.getInstanceId()).thenReturn(instanceId);

        try (MockedStatic<GlobalVariablesManager> variables = mockStatic(GlobalVariablesManager.class)) {
            final GlobalVariablesManager stored = mock(GlobalVariablesManager.class);
            variables.when(GlobalVariablesManager::getInstance).thenReturn(stored);
            kill(mock(Q00307_ControlDeviceOfTheGiants.class, CALLS_REAL_METHODS), HEKATON_PRIME);
            verify(stored).set(eq("GiantsControlDeviceRespawn"), anyString());
        }

        verify(ofTheKiller).setCond(2, true);
        verify(progress, times(isThere ? 1 : 0)).setCond(2, true);
    }

    @ParameterizedTest(name = "the member at {0}, in instance {1}: {2}")
    @CsvSource({"0, 0, true", "50000, 0, false", "0, 7, false"})
    void onKill_shouldGiveAMarkToTheMemberWhoIsThere_whenAnaysFalls(int x, int instanceId, boolean isThere) {
        when(progress.isCond(1)).thenReturn(true);
        progressOfTheKiller();
        when(member.getX()).thenReturn(x);
        when(member.getInstanceId()).thenReturn(instanceId);

        statics.when(() -> Quest.getRandomEntry(ArgumentMatchers.<List<?>>any()))
                .thenAnswer(call -> call.<List<?>>getArgument(0).getFirst());

        kill(mock(Q10289_FadeToBlack.class, CALLS_REAL_METHODS), ANAYS);

        statics.verify(() -> Quest.giveItems(killer, MARK_OF_SPLENDOR, 1));
        statics.verify(() -> Quest.giveItems(member, MARK_OF_DARKNESS, 1), times(isThere ? 1 : 0));
    }

    /** As often as it is drawn: never the one far away, who would take the good mark along. */
    @Test
    void onKill_shouldGiveTheGoodMarkToOneOfThoseWhoAreThere_whenAnaysFalls() {
        when(progress.isCond(1)).thenReturn(true);
        progressOfTheKiller();
        final Player farAway = mock(Player.class);
        final QuestState ofTheFarAway = mock(QuestState.class);
        when(ofTheFarAway.isCond(1)).thenReturn(true);
        when(farAway.getQuestState(anyString())).thenReturn(ofTheFarAway);
        when(farAway.getX()).thenReturn(50_000);
        when(party.getMemberCount()).thenReturn(3);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(farAway, killer, member)))
                .when(party)
                .collectMembers(any());
        statics.when(() -> Quest.getRandomEntry(ArgumentMatchers.<List<?>>any()))
                .thenCallRealMethod();
        final int kills = 50;

        for (int i = 0; i < kills; i++) {
            kill(mock(Q10289_FadeToBlack.class, CALLS_REAL_METHODS), ANAYS);
        }

        statics.verify(() -> Quest.giveItems(any(Player.class), eq(MARK_OF_SPLENDOR), eq(1L)), times(kills));
        statics.verify(() -> Quest.giveItems(killer, MARK_OF_SPLENDOR, 1), atLeastOnce());
        statics.verify(() -> Quest.giveItems(member, MARK_OF_SPLENDOR, 1), atLeastOnce());
        verify(ofTheFarAway, never()).setCond(anyInt(), anyBoolean());
    }

    @ParameterizedTest(name = "in a party {0}, on the quest {1}")
    @CsvSource({"true, true", "true, false", "false, true", "false, false"})
    void onKill_shouldGiveTheFragments_onlyToWhoIsOnTheQuest(boolean inAParty, boolean onTheQuest) {
        final QuestState state = progressOfTheKiller();
        when(state.isStarted()).thenReturn(onTheQuest);
        when(member.getQuestState(anyString())).thenReturn(null);
        if (!inAParty) {
            when(killer.getParty()).thenReturn(null);
            when(killer.isInParty()).thenReturn(false);
        }

        kill(mock(Q00512_BladeUnderFoot.class, CALLS_REAL_METHODS), RAID_OF_A_CASTLE);

        statics.verify(() -> Quest.collectItems(eq(killer), eq(FRAGMENT), anyLong()), times(onTheQuest ? 1 : 0));
    }

    private QuestState progressOfTheKiller() {
        final QuestState state = mock(QuestState.class);
        when(state.isCond(1)).thenReturn(true);
        when(state.isStarted()).thenReturn(true);
        when(state.getPlayer()).thenReturn(killer);
        when(killer.getQuestState(anyString())).thenReturn(state);
        return state;
    }

    private void kill(Quest quest, int npcId) {
        final Npc npc = mock(Npc.class);
        when(npc.getId()).thenReturn(npcId);
        WorldLoopExtension.runInPass(() -> quest.onKill(npc, killer, false));
    }

    private void assertGivenToTheMember(int itemId) {
        statics.verify(() -> Quest.giveItems(member, itemId, 1));
        statics.verify(() -> Quest.giveItems(eq(killer), anyInt(), anyLong()), never());
    }
}
