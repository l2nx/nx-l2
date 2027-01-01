/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.custom.events;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.character.PlayersPerAddressSettings;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.cursedweapon.CursedHolders;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.fishing.Angling;
import app.l2nx.highfive.managers.HandysBlockCheckerManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.olympiad.OlympiadManager;
import app.l2nx.highfive.mechanics.script.Event;
import app.l2nx.highfive.message.TextKey;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.scripts.custom.events.CaptureTheFlag.CtF;
import app.l2nx.highfive.scripts.custom.events.Deathmatch.Deathmatch;
import app.l2nx.highfive.scripts.custom.events.TeamVsTeam.TvT;
import app.l2nx.highfive.shape.Shapes;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.PLAYERS_PER_ADDRESS")
class EventEntryTest {
    private static final int HIGHEST_LEVEL = 200;
    private static final int MOST_PLAYERS = 24;

    private final Player player = mock(Player.class);
    private final Map<Class<?>, MockedStatic<?>> statics = new HashMap<>();
    private OpenEvent open;

    private enum Reason {
        REGISTERED(test -> test.open.registered().add(test.player), ScriptText.EVENT_REGISTERED),
        LEVEL_BELOW(
                test -> when(test.player.getLevel()).thenReturn(test.open.lowestLevel() - 1),
                ScriptText.EVENT_LEVEL_TOO_LOW),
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
                test -> IntStream.range(0, MOST_PLAYERS)
                        .forEach(_ -> test.open.registered().add(mock(Player.class))),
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
        open.close();
        statics.values().forEach(MockedStatic::close);
    }

    @SuppressWarnings("unchecked")
    private <T> MockedStatic<T> mocked(Class<T> type) {
        return (MockedStatic<T>) statics.get(type);
    }

    static Stream<Class<? extends Event>> events() {
        return Stream.of(Deathmatch.class, TvT.class, CtF.class);
    }

    static Stream<Arguments> refusals() {
        return events().flatMap(type -> Stream.of(Reason.values()).map(reason -> arguments(type, reason)));
    }

    @ParameterizedTest(name = "{0}: {1}")
    @MethodSource("refusals")
    void participate_shouldRefuseThePlayer_andSayWhy(Class<? extends Event> type, Reason reason) {
        open = new OpenEvent(type);
        when(player.getLevel()).thenReturn(open.lowestLevel());
        reason.arrange.accept(this);

        assertThat(open.receive("Participate", null, player)).isEqualTo("registration-failed.html");

        assertThat(told()).containsExactly(reason.told);
    }

    static Stream<Arguments> levels() {
        return events().flatMap(type ->
                Stream.of(OpenEvent.lowestLevelOf(type), HIGHEST_LEVEL).map(level -> arguments(type, level)));
    }

    @ParameterizedTest(name = "{0}: level {1}")
    @MethodSource("levels")
    void participate_shouldRegisterThePlayer_whenNothingSpeaksAgainstIt(Class<? extends Event> type, int level) {
        open = new OpenEvent(type);
        when(player.getLevel()).thenReturn(level);

        assertThat(open.receive("Participate", null, player)).isEqualTo("registration-success.html");

        assertThat(open.registered()).containsExactly(player);
        assertThat(told()).isEmpty();
    }

    private List<TextKey> told() {
        final ArgumentCaptor<TextKey> told = ArgumentCaptor.forClass(TextKey.class);
        verify(player, atLeast(0)).tell(told.capture());
        return told.getAllValues();
    }

    /** One of the three events while players may sign up. The constructor of a script registers it with the engine, a mock does without. */
    static final class OpenEvent implements AutoCloseable {
        private final Class<? extends Event> type;
        private final Event event;
        private final ChangedSetting<PlayersPerAddressSettings> perAddress = ChangedSetting.of(
                GameSettings.PLAYERS_PER_ADDRESS, new PlayersPerAddressSettings(0, 0, 0, 0, 0, false, List.of()));
        private final MockedStatic<ZoneManager> zones = mockStatic(ZoneManager.class);

        OpenEvent(Class<? extends Event> type) {
            this.type = type;
            final ZoneManager everyZone = mock(ZoneManager.class, RETURNS_DEEP_STUBS);
            zones.when(ZoneManager::getInstance).thenReturn(everyZone);
            event = mock(type, CALLS_REAL_METHODS);
            doNothing().when(event).startQuestTimer(anyString(), anyLong(), any(), any());
            open(true);
        }

        Event event() {
            return event;
        }

        int lowestLevel() {
            return lowestLevelOf(type);
        }

        static int lowestLevelOf(Class<? extends Event> type) {
            return type == Deathmatch.class ? 85 : 76;
        }

        Set<Player> registered() {
            return field("PLAYER_LIST");
        }

        String receive(String command, Npc npc, Player player) {
            return WorldLoopExtension.callInPass(() -> event.onEvent(command, npc, player));
        }

        @Override
        public void close() {
            open(false);
            registered().clear();
            this.<Map<Player, Integer>>field("PLAYER_SCORES").clear();
            ReflectionTestUtils.setField(type, "PVP_WORLD", null);
            if (type != Deathmatch.class) {
                this.<Collection<Player>>field("BLUE_TEAM").clear();
                this.<Collection<Player>>field("RED_TEAM").clear();
            }
            zones.close();
            perAddress.close();
        }

        private void open(boolean open) {
            if (type == Deathmatch.class) {
                ReflectionTestUtils.setField(type, "EVENT_ACTIVE", open);
            } else {
                final Object[] states = field("state").getClass().getEnumConstants();
                ReflectionTestUtils.setField(type, "state", states[open ? 1 : 0]);
            }
        }

        @SuppressWarnings("unchecked")
        private <T> T field(String name) {
            return (T) ReflectionTestUtils.getField(type, name);
        }
    }
}
