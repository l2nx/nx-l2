/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
package app.l2nx.highfive.scripts.quests.Q00726_LightWithinTheDarkness;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Named.named;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doAnswer;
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
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.managers.GlobalVariablesManager;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.quests.QuestProgress;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

/** The recorder opens no dungeon of a fortress. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.RATES")
class Q00726_LightWithinTheDarknessTest {
    private static final int WARDEN = 35666;
    private static final int FORTRESS = 101;
    private static final int LAST_GUIDE = 25661;
    private static final int KNIGHTS_EPAULETTE = 9912;

    private final ChangedSetting<RatesSettings> rateSettings = ChangedSetting.of(GameSettings.RATES, new String[0]);
    private final HeldItems items = new HeldItems();
    private final MockedStatic<HtmCache> pages = mockStatic(HtmCache.class);
    private final MockedStatic<InstanceManager> managers = mockStatic(InstanceManager.class);
    private final InstanceManager manager = mock(InstanceManager.class);
    private final Instance dungeon = mock(Instance.class);
    private final Q00726_LightWithinTheDarkness quest = mock(Q00726_LightWithinTheDarkness.class, CALLS_REAL_METHODS);
    private final Player killer = items.player(80, 80, 1_000);
    private final Player member = items.player(80, 80, 1_000);
    private final QuestProgress ofTheKiller = QuestProgress.of(killer);
    private final QuestProgress ofTheMember = QuestProgress.of(member);
    private final Npc guide = mock(Npc.class);
    private final Npc warden = mock(Npc.class);
    private final Party party = mock(Party.class);

    @BeforeEach
    void enterTheDungeon() {
        pages.when(HtmCache::getInstance).thenReturn(mock(HtmCache.class));
        managers.when(InstanceManager::getInstance).thenReturn(manager);
        items.template(KNIGHTS_EPAULETTE, "is_stackable", true);
        when(guide.getId()).thenReturn(LAST_GUIDE);
        when(manager.getInstance(anyInt())).thenReturn(dungeon);
        WorldLoopExtension.runInPass(() -> {
            final Q00726_LightWithinTheDarkness.PAWORLD world = quest.new PAWORLD();
            world.setInstance(dungeon);
            when(manager.getWorld(guide)).thenReturn(world);
        });
        final Fort fortress = mock(Fort.class);
        when(fortress.getResidenceId()).thenReturn(FORTRESS);
        when(fortress.getFortState()).thenReturn(1);
        when(warden.getId()).thenReturn(WARDEN);
        when(warden.getFort()).thenReturn(fortress);
        final Clan clan = mock(Clan.class);
        when(clan.getFortId()).thenReturn(FORTRESS);
        doAnswer(call -> call.<Collection<Player>>getArgument(0).addAll(List.of(killer, member)))
                .when(party)
                .collectMembers(any());
        final PlayerAppearance appearance = mock(PlayerAppearance.class);
        when(appearance.getVisibleName()).thenReturn("Knight");
        for (Player player : List.of(killer, member)) {
            when(player.getParty()).thenReturn(party);
            when(player.getClan()).thenReturn(clan);
            when(player.isInsideRadius3D(guide, 1_000)).thenReturn(true);
            when(player.isInsideRadius3D(killer, 1_000)).thenReturn(true);
            when(player.getLevel()).thenReturn(70);
            when(player.getAppearance()).thenReturn(appearance);
        }
        when(party.getLeader()).thenReturn(killer);
        when(manager.createDynamicInstance(anyInt())).thenReturn(dungeon);
    }

    @AfterEach
    void close() {
        rateSettings.close();
        items.close();
        managers.close();
        pages.close();
    }

    private void killAGuide() {
        WorldLoopExtension.runInPass(() -> quest.onKill(guide, killer, false));
    }

    private long epaulettes(Player player) {
        return WorldLoopExtension.<Long>callInPass(
                () -> player.getInventory().getInventoryItemCount(KNIGHTS_EPAULETTE, -1));
    }

    @Test
    void guides_shouldEndTheRun_whenBothAreDead() {
        killAGuide();
        assertThat(List.of(ofTheKiller.step(), ofTheMember.step())).containsExactly(1, 1);

        killAGuide();

        assertThat(List.of(ofTheKiller.step(), ofTheMember.step())).containsExactly(2, 2);
        verify(dungeon, atLeastOnce()).setDuration(360_000);
        verify(dungeon, atLeastOnce()).removeNpcs();
    }

    @ParameterizedTest(name = "dead {0}, near {1}")
    @CsvSource({"true, true", "false, false"})
    void guides_shouldNotCount_forTheDeadAndTheFar(boolean dead, boolean near) {
        when(member.isDead()).thenReturn(dead);
        when(member.isInsideRadius3D(guide, 1_000)).thenReturn(near);

        killAGuide();
        killAGuide();

        assertThat(List.of(ofTheKiller.step(), ofTheMember.step())).containsExactly(2, 1);
    }

    @Test
    void warden_shouldGiveTheEpaulettesOnce() {
        killAGuide();
        killAGuide();

        WorldLoopExtension.runInPass(() -> {
            quest.onEvent("reward", warden, killer);
            quest.onEvent("reward", warden, killer);
        });

        assertThat(epaulettes(killer)).isEqualTo(152);
        assertThat(ofTheKiller.hasEnded()).isTrue();
    }

    @Test
    void warden_shouldGiveNothing_beforeTheRunIsWon() {
        killAGuide();

        WorldLoopExtension.runInPass(() -> quest.onEvent("reward", warden, killer));

        assertThat(epaulettes(killer)).isZero();
        assertThat(ofTheKiller.hasEnded()).isFalse();
    }

    static Stream<Arguments> refusals() {
        return Stream.of(
                refusal(
                        "another member leads the party",
                        test -> when(test.party.getLeader()).thenReturn(test.member)),
                refusal(
                        "a member is far away",
                        test -> when(test.member.isInsideRadius3D(test.killer, 1_000))
                                .thenReturn(false)),
                refusal(
                        "a member is below level 70",
                        test -> when(test.member.getLevel()).thenReturn(69)));
    }

    private static Arguments refusal(String name, Consumer<Q00726_LightWithinTheDarknessTest> given) {
        return arguments(named(name, given));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("refusals")
    void warden_shouldLetNobodyIn_whenThePartyMayNotEnter(Consumer<Q00726_LightWithinTheDarknessTest> given) {
        given.accept(this);

        try (MockedStatic<GlobalVariablesManager> variables = mockStatic(GlobalVariablesManager.class)) {
            variables.when(GlobalVariablesManager::getInstance).thenReturn(mock(GlobalVariablesManager.class));
            WorldLoopExtension.runInPass(() -> quest.onEvent("enter", warden, killer));
        }

        verify(manager, never()).createDynamicInstance(anyInt());
        for (Player player : List.of(killer, member)) {
            verify(player, never()).setInstanceId(anyInt());
            verify(player, never()).teleToLocation(anyInt(), anyInt(), anyInt());
        }
    }
}
