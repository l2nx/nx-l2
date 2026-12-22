/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.RETURNS_DEFAULTS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.quests.Q00132_MatrasCuriosity.Q00132_MatrasCuriosity;
import app.l2nx.highfive.scripts.quests.Q00279_TargetOfOpportunity.Q00279_TargetOfOpportunity;
import app.l2nx.highfive.scripts.quests.Q00416_PathOfTheOrcShaman.Q00416_PathOfTheOrcShaman;
import app.l2nx.highfive.scripts.quests.Q10276_MutatedKaneusGludio.Q10276_MutatedKaneusGludio;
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

    private final Player killer = mock(Player.class);
    private final Player member = mock(Player.class);
    private final QuestState progress = mock(QuestState.class);
    private MockedStatic<Quest> statics;

    @BeforeEach
    void formAParty() {
        statics = mockStatic(
                Quest.class,
                call -> call.getMethod().getName().equals("checkDistanceToTarget")
                        ? call.callRealMethod()
                        : RETURNS_DEFAULTS.answer(call));
        final Party party = mock(Party.class);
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
        when(member.isInsideRadius3D(any(WorldObject.class), anyInt())).thenReturn(true);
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
        when(member.isInsideRadius3D(any(WorldObject.class), anyInt())).thenReturn(false);

        kill(mock(Q00132_MatrasCuriosity.class, CALLS_REAL_METHODS), DEMON_PRINCE);

        statics.verify(() -> Quest.giveItems(any(Player.class), anyInt(), anyLong()), never());
        verify(progress, never()).set(anyString(), anyString());
    }

    @Test
    void onKill_shouldGiveTheSealComponentToTheMember_whoseHuntIsOn() {
        when(progress.get("progress")).thenReturn("1");

        kill(mock(Q00279_TargetOfOpportunity.class, CALLS_REAL_METHODS), COSMIC_SCOUT);

        assertGivenToTheMember(SEAL_COMPONENT);
    }

    @Test
    void onKill_shouldTakeTheParasitesOfTheMember_whenTheSpiritComes() {
        when(progress.isStarted()).thenReturn(true);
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
        when(progress.isStarted()).thenReturn(true);

        kill(mock(Q10276_MutatedKaneusGludio.class, CALLS_REAL_METHODS), TOMLAN_KAMOS);

        assertGivenToTheMember(TISSUE_TK);
    }

    @Test
    void onKill_shouldGiveNoTissue_whenTheMemberIsInAnotherTown() {
        when(progress.isStarted()).thenReturn(true);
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
