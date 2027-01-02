/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.custom.events;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.cursedweapon.CursedHolders;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.fishing.Angling;
import app.l2nx.highfive.managers.HandysBlockCheckerManager;
import app.l2nx.highfive.mechanics.olympiad.OlympiadManager;
import app.l2nx.highfive.message.TextKey;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.shape.Shapes;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class EventEntryTest {
    private static final int LOWEST_LEVEL = 76;
    private static final int HIGHEST_LEVEL = 200;
    private static final int MOST_PLAYERS = 24;

    private final Player player = mock(Player.class);
    private final Map<Class<?>, MockedStatic<?>> statics = new HashMap<>();
    private final Set<Player> registered = new LinkedHashSet<>();

    private enum Reason {
        REGISTERED(test -> test.registered.add(test.player), ScriptText.EVENT_REGISTERED),
        LEVEL_BELOW(test -> when(test.player.getLevel()).thenReturn(LOWEST_LEVEL - 1), ScriptText.EVENT_LEVEL_TOO_LOW),
        LEVEL_ABOVE(
                test -> when(test.player.getLevel()).thenReturn(HIGHEST_LEVEL + 1), ScriptText.EVENT_LEVEL_TOO_HIGH),
        ANOTHER_EVENT(
                test -> WorldLoopExtension.runInPass(() -> EventPlayers.register(test.player)),
                ScriptText.EVENT_OTHER_REGISTERED),
        BLOCK_CHECKER(
                test -> when(HandysBlockCheckerManager.getInstance().isRegistered(test.player))
                        .thenReturn(true),
                ScriptText.EVENT_OTHER_REGISTERED),
        COLISEUM(
                test -> {
                    final Party party = mock(Party.class);
                    when(party.getUCState()).thenReturn(new Object());
                    when(test.player.getParty()).thenReturn(party);
                },
                ScriptText.EVENT_OTHER_REGISTERED),
        FULL(
                test -> IntStream.range(0, MOST_PLAYERS).forEach(_ -> test.registered.add(mock(Player.class))),
                ScriptText.EVENT_FULL),
        ON_A_WYVERN(test -> when(test.player.isFlyingMounted()).thenReturn(true), ScriptText.EVENT_FLYING),
        TRANSFORMED(
                test -> test.mocked(Shapes.class)
                        .when(() -> Shapes.isTransformed(test.player))
                        .thenReturn(true),
                ScriptText.EVENT_TRANSFORMED),
        SLOTS(
                test -> when(test.player.isInventoryUnder80(false)).thenReturn(false),
                ScriptText.EVENT_INVENTORY_SLOTS,
                ScriptText.EVENT_REMOVE_ITEMS),
        WEIGHT(
                test -> when(test.player.getWeightPenalty()).thenReturn(1),
                ScriptText.EVENT_INVENTORY_WEIGHT,
                ScriptText.EVENT_REMOVE_ITEMS),
        CURSED_WEAPON(
                test -> test.mocked(CursedHolders.class)
                        .when(() -> CursedHolders.isHolder(test.player))
                        .thenReturn(true),
                ScriptText.EVENT_CHAOTIC),
        CHAOTIC(
                test -> test.mocked(Karma.class)
                        .when(() -> Karma.of(test.player))
                        .thenReturn(1),
                ScriptText.EVENT_CHAOTIC),
        DUEL(
                test -> test.mocked(Duels.class)
                        .when(() -> Duels.isInDuel(test.player))
                        .thenReturn(true),
                ScriptText.EVENT_IN_DUEL),
        OLYMPIAD_MATCH(
                test -> test.mocked(OlympiadMatches.class)
                        .when(() -> OlympiadMatches.isInArena(test.player))
                        .thenReturn(true),
                ScriptText.EVENT_IN_OLYMPIAD),
        OLYMPIAD_QUEUE(
                test -> when(OlympiadManager.getInstance().isRegistered(test.player))
                        .thenReturn(true),
                ScriptText.EVENT_IN_OLYMPIAD),
        REFLECTION(test -> when(test.player.isInInstance()).thenReturn(true), ScriptText.EVENT_IN_REFLECTION),
        SIEGE(test -> when(test.player.isInsideZone(ZoneId.SIEGE)).thenReturn(true), ScriptText.EVENT_IN_SIEGE),
        FISHING(
                test -> test.mocked(Angling.class)
                        .when(() -> Angling.isFishing(test.player))
                        .thenReturn(true),
                ScriptText.EVENT_FISHING);

        private final Consumer<EventEntryTest> arrange;
        private final TextKey[] told;

        Reason(Consumer<EventEntryTest> arrange, TextKey... told) {
            this.arrange = arrange;
            this.told = told;
        }
    }

    @BeforeEach
    void setUp() {
        for (Class<?> type : List.of(
                HandysBlockCheckerManager.class,
                Shapes.class,
                CursedHolders.class,
                Karma.class,
                Duels.class,
                OlympiadMatches.class,
                OlympiadManager.class,
                Angling.class)) {
            statics.put(type, mockStatic(type));
        }
        final OlympiadManager olympiad = mock(OlympiadManager.class);
        mocked(OlympiadManager.class).when(OlympiadManager::getInstance).thenReturn(olympiad);
        final HandysBlockCheckerManager blockChecker = mock(HandysBlockCheckerManager.class);
        mocked(HandysBlockCheckerManager.class)
                .when(HandysBlockCheckerManager::getInstance)
                .thenReturn(blockChecker);
        when(player.isInventoryUnder80(false)).thenReturn(true);
    }

    @AfterEach
    void close() {
        statics.values().forEach(MockedStatic::close);
    }

    @SuppressWarnings("unchecked")
    private <T> MockedStatic<T> mocked(Class<T> type) {
        return (MockedStatic<T>) statics.get(type);
    }

    @ParameterizedTest
    @EnumSource(Reason.class)
    void canRegister_shouldRefuseThePlayer_andSayWhy(Reason reason) {
        when(player.getLevel()).thenReturn(LOWEST_LEVEL);
        reason.arrange.accept(this);

        assertThat(canRegister()).isFalse();

        assertThat(told()).containsExactly(reason.told);
    }

    @ParameterizedTest(name = "level {0}")
    @ValueSource(ints = {LOWEST_LEVEL, HIGHEST_LEVEL})
    void canRegister_shouldLetThePlayerIn_whenNothingSpeaksAgainstIt(int level) {
        when(player.getLevel()).thenReturn(level);
        IntStream.range(1, MOST_PLAYERS).forEach(_ -> registered.add(mock(Player.class)));

        assertThat(canRegister()).isTrue();

        assertThat(told()).isEmpty();
    }

    private boolean canRegister() {
        return WorldLoopExtension.callInPass(() -> EventEntry.canRegister(player, registered, LOWEST_LEVEL));
    }

    private List<TextKey> told() {
        final ArgumentCaptor<TextKey> told = ArgumentCaptor.forClass(TextKey.class);
        verify(player, atLeast(0)).tell(told.capture());
        return told.getAllValues();
    }
}
