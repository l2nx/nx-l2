/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
package app.l2nx.highfive.scripts.quests.Q00727_HopeWithinTheDarkness;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.RatesSettings;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.QuestProgress;
import app.l2nx.highfive.util.LocationUtil;
import java.time.Duration;
import java.util.Collection;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

/** The recorder opens no dungeon of a castle. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.RATES")
class Q00727_HopeWithinTheDarknessTest {
    private static final int WARDEN = 36403;
    private static final int CASTLE = 1;
    private static final int BOSS = 25655;
    private static final int MONSTER = 25658;
    private static final int DUNGEON = 7;
    private static final int KNIGHTS_EPAULETTE = 9912;

    private final ChangedSetting<RatesSettings> rateSettings = ChangedSetting.of(GameSettings.RATES, new String[0]);
    private final HeldItems items = new HeldItems();
    private final MockedStatic<HtmCache> pages = mockStatic(HtmCache.class);
    private final MockedStatic<InstanceManager> managers = mockStatic(InstanceManager.class);
    private final InstanceManager manager = mock(InstanceManager.class);
    private final Instance dungeon = mock(Instance.class);
    private final Q00727_HopeWithinTheDarkness quest = mock(Q00727_HopeWithinTheDarkness.class, CALLS_REAL_METHODS);
    private final Player killer = items.player(80, 80, 1_000);
    private final Player member = items.player(80, 80, 1_000);
    private final QuestProgress ofTheKiller = QuestProgress.of(killer);
    private final QuestProgress ofTheMember = QuestProgress.of(member);
    private final Npc boss = mock(Npc.class);
    private final Npc monster = mock(Npc.class);
    private Q00727_HopeWithinTheDarkness.CAUWorld world;

    @BeforeEach
    void comeToTheLastWave() {
        pages.when(HtmCache::getInstance).thenReturn(mock(HtmCache.class));
        when(manager.timersOf(anyInt())).thenAnswer(_ -> ScriptPlay.timers().with(Lives.begin()));
        managers.when(InstanceManager::getInstance).thenReturn(manager);
        items.template(KNIGHTS_EPAULETTE, "is_stackable", true);
        when(boss.getId()).thenReturn(BOSS);
        when(monster.getId()).thenReturn(MONSTER);
        when(dungeon.getId()).thenReturn(DUNGEON);
        when(dungeon.getNpcs()).thenReturn(List.of(boss, monster));
        when(manager.getInstance(anyInt())).thenReturn(dungeon);
        WorldLoopExtension.runInPass(() -> {
            world = quest.new CAUWorld();
            world.setInstance(dungeon);
            world.setStatus(3);
        });
        when(manager.getWorld(any(Npc.class))).thenReturn(world);
        final Party party = mock(Party.class);
        when(party.getLeader()).thenReturn(killer);
        doAnswer(call -> call.<Collection<Player>>getArgument(0).addAll(List.of(killer, member)))
                .when(party)
                .collectMembers(any());
        final Clan clan = mock(Clan.class);
        when(clan.getCastleId()).thenReturn(CASTLE);
        for (Player player : List.of(killer, member)) {
            when(player.getParty()).thenReturn(party);
            when(player.getClan()).thenReturn(clan);
            when(player.getInstanceId()).thenReturn(DUNGEON);
        }
        ofTheKiller.set("cond", 2);
        ofTheMember.set("cond", 2);
    }

    @AfterEach
    void close() {
        rateSettings.close();
        items.close();
        managers.close();
        pages.close();
    }

    private void kill(Npc npc) {
        when(npc.isDead()).thenReturn(true);
        WorldLoopExtension.runInPass(() -> quest.onKill(npc, killer, false));
        WorldLoopExtension.passAfter(Duration.ofSeconds(2));
    }

    @ParameterizedTest(name = "the member is inside: {0}")
    @CsvSource({"true", "false"})
    void lastWave_shouldLeadOnThoseInside_whenAllOfItIsDead(boolean inside) {
        when(member.getInstanceId()).thenReturn(inside ? DUNGEON : 0);

        kill(boss);
        assertThat(List.of(ofTheKiller.step(), ofTheMember.step())).containsExactly(2, 2);
        kill(monster);

        assertThat(List.of(ofTheKiller.step(), ofTheMember.step())).containsExactly(3, inside ? 3 : 2);
    }

    @ParameterizedTest(name = "step {0}, of the castle {1}: {2} epaulettes, {3}")
    @CsvSource({
        "3, true, 159, CastleWarden-16.html",
        "2, true, 0, null",
        "1, true, 0, CastleWarden-15.htm",
        "3, false, 0, CastleWarden-03.html"
    })
    void warden_shouldGiveTheEpaulettes_onlyForAWonRun(int step, boolean ofTheCastle, int epaulettes, String page) {
        ofTheKiller.set("cond", step);
        final Castle castle = mock(Castle.class);
        when(castle.getResidenceId()).thenReturn(ofTheCastle ? CASTLE : CASTLE + 1);
        final Npc warden = mock(Npc.class);
        when(warden.getId()).thenReturn(WARDEN);
        when(warden.getCastle()).thenReturn(castle);

        final String shown = WorldLoopExtension.callInPass(() -> quest.onTalk(warden, killer));

        if (!page.equals("null")) {
            assertThat(shown).isEqualTo(page);
        }
        assertThat(WorldLoopExtension.<Long>callInPass(
                        () -> killer.getInventory().getInventoryItemCount(KNIGHTS_EPAULETTE, -1)))
                .isEqualTo(epaulettes);
        assertThat(ofTheKiller.hasEnded()).isEqualTo(epaulettes > 0);
    }

    @ParameterizedTest(name = "the clan of the member: {0}")
    @CsvSource({"none", "of another castle"})
    void warden_shouldAskTheClanOfEachMember(String clan) {
        final Clan strangers = mock(Clan.class);
        when(strangers.getCastleId()).thenReturn(CASTLE + 1);
        when(member.getClan()).thenReturn(clan.equals("none") ? null : strangers);
        when(member.getName()).thenReturn("Stranger");
        doReturn("%player% is not of the clan").when(quest).getHtm(any(), eq("CastleWarden-11.html"));
        final Castle castle = mock(Castle.class);
        when(castle.getResidenceId()).thenReturn(CASTLE);
        final Npc warden = mock(Npc.class);
        when(warden.getId()).thenReturn(WARDEN);
        when(warden.getCastle()).thenReturn(castle);
        final Fort fortress = mock(Fort.class);
        when(fortress.getContractedCastleId()).thenReturn(CASTLE);
        final FortManager fortresses = mock(FortManager.class);
        when(fortresses.getForts()).thenReturn(List.of(fortress));

        final String page;
        try (MockedStatic<FortManager> forts = mockStatic(FortManager.class);
                MockedStatic<LocationUtil> places = mockStatic(LocationUtil.class)) {
            forts.when(FortManager::getInstance).thenReturn(fortresses);
            places.when(() -> LocationUtil.checkIfInRange(anyInt(), any(), any(), anyBoolean()))
                    .thenReturn(true);
            page = WorldLoopExtension.callInPass(() -> quest.onEvent("enter", warden, killer));
        }

        assertThat(page).isEqualTo("Stranger is not of the clan");
        verify(manager, never()).createDynamicInstance(anyInt());
    }

    @ParameterizedTest(name = "{1}")
    @CsvSource({"36562, knight", "36563, ranger", "36564, mage", "36565, warrior"})
    void onKill_shouldEndTheDefence_whoeverOfTheFourDies(int npcId, String name) {
        doNothing().when(quest).startQuestTimer(anyString(), anyLong(), any(), any());
        doNothing().when(quest).cancelQuestTimer(anyString(), any(), any());
        final Npc defended = mock(Npc.class);
        when(defended.getId()).thenReturn(npcId);

        WorldLoopExtension.runInPass(() -> quest.onKill(defended, null, false));

        verify(quest).startQuestTimer(eq("suicide"), anyLong(), eq(defended), any());
    }
}
