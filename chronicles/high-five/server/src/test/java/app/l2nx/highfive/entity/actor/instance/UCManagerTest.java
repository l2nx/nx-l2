/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.instance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.cursedweapon.CursedHolders;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.managers.HandysBlockCheckerManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.games.UndergroundColiseumManager;
import app.l2nx.highfive.mechanics.olympiad.OlympiadManager;
import app.l2nx.highfive.mechanics.undergroundColiseum.UCArena;
import app.l2nx.highfive.mechanics.undergroundColiseum.UCTeam;
import app.l2nx.highfive.mechanics.undergroundColiseum.UCWaiting;
import app.l2nx.highfive.mechanics.undergroundColiseum.UndergroundColiseumSettings;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.playerevent.EventPlayers;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.UNDERGROUND_COLISEUM")
class UCManagerTest {
    private static final int ARENA = 2;

    private final Player leader = player();
    private final Player member = player();
    private final Party party = mock(Party.class);
    private final UCArena arena = mock(UCArena.class);
    private final ChangedSetting<UndergroundColiseumSettings> settings =
            ChangedSetting.of(GameSettings.UNDERGROUND_COLISEUM, "party-size=2");
    private MockedStatic<HtmCache> pages;
    private MockedStatic<UndergroundColiseumManager> coliseum;
    private MockedStatic<OlympiadManager> olympiads;
    private UCManager manager;

    @RequiredArgsConstructor
    private enum Engaged {
        REGISTERED_FOR_THE_OLYMPIAD(
                player ->
                        when(OlympiadManager.getInstance().isRegistered(player)).thenReturn(true),
                MessageKey
                        .YOU_CANNOT_BE_SIMULTANEOUSLY_REGISTERED_FOR_PVP_MATCHES_SUCH_AS_THE_OLYMPIAD_UNDERGROUND_COLISEUM_AERIAL_CLEFT_KRATEI_S_CUBE_AND_HANDY_S_BLOCK_CHECKERS),
        IN_AN_OLYMPIAD_GAME(
                player -> OlympiadMatches.enterArena(player, 1, 1, 0), REGISTERED_FOR_THE_OLYMPIAD.expected),
        ON_AN_EVENT(EventPlayers::enter, REGISTERED_FOR_THE_OLYMPIAD.expected),
        REGISTERED_FOR_AN_EVENT(EventPlayers::register, REGISTERED_FOR_THE_OLYMPIAD.expected),
        WAITS_FOR_THE_BLOCK_CHECKER(
                player -> HandysBlockCheckerManager.getInstance().getHolder(0).addPlayer(player, 0),
                REGISTERED_FOR_THE_OLYMPIAD.expected),
        HOLDS_A_CURSED_WEAPON(
                player -> CursedHolders.take(player, 8_190),
                MessageKey.YOU_CANNOT_REGISTER_WHILE_IN_POSSESSION_OF_A_CURSED_WEAPON);

        private final Consumer<Player> engage;
        private final MessageKey expected;
    }

    @BeforeEach
    void partyFacesTheManager() {
        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
        manager = TestNpcs.builtOnTheLoop(() -> new UCManager(TestNpcs.template()));

        when(leader.isInParty()).thenReturn(true);
        when(leader.getParty()).thenReturn(party);
        when(party.isLeader(leader)).thenReturn(true);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(leader, member)))
                .when(party)
                .collectMembers(any());
        when(arena.getMinLevel()).thenReturn(70);
        when(arena.getMaxLevel()).thenReturn(75);

        // The text of a page is its path, so a test sees which page was shown.
        final HtmCache cache = mock(HtmCache.class);
        when(cache.getHtm(any(), anyString())).thenAnswer(call -> call.getArgument(1));
        pages = mockStatic(HtmCache.class);
        pages.when(HtmCache::getInstance).thenReturn(cache);
        final UndergroundColiseumManager arenas = mock(UndergroundColiseumManager.class);
        when(arenas.isStarted()).thenReturn(true);
        when(arenas.getArena(ARENA)).thenReturn(arena);
        coliseum = mockStatic(UndergroundColiseumManager.class);
        coliseum.when(UndergroundColiseumManager::getInstance).thenReturn(arenas);
        final OlympiadManager olympiad = mock(OlympiadManager.class);
        olympiads = mockStatic(OlympiadManager.class);
        olympiads.when(OlympiadManager::getInstance).thenReturn(olympiad);
        emptyTheListsOfTheBlockChecker();
    }

    @AfterEach
    void tearDown() {
        pages.close();
        coliseum.close();
        olympiads.close();
        settings.close();
        emptyTheListsOfTheBlockChecker();
    }

    /** The manager outlives the class. */
    private static void emptyTheListsOfTheBlockChecker() {
        WorldLoopExtension.runInPass(
                () -> HandysBlockCheckerManager.getInstance().startUpParticipantsQueue());
    }

    @Nested
    class Register {
        @Test
        void register_shouldPutThePartyOnTheList_whenEverybodyIsFree() {
            register();

            verify(arena).addWaiting(any());
            verify(party).setUCState(any(UCWaiting.class));
            assertThat(shownPage()).contains("/registered.htm");
        }

        @ParameterizedTest
        @EnumSource
        void register_shouldTellTheLeaderAndTheMember_whenTheMemberIsNotFree(Engaged engaged) {
            WorldLoopExtension.runInPass(() -> engaged.engage.accept(member));

            register();

            verify(leader).tell(engaged.expected);
            verify(member).tell(engaged.expected);
            verifyNotRegistered();
        }

        @ParameterizedTest
        @EnumSource
        void register_shouldTellTheLeader_whenTheLeaderIsNotFree(Engaged engaged) {
            WorldLoopExtension.runInPass(() -> engaged.engage.accept(leader));

            register();

            verify(leader).tell(engaged.expected);
            verify(member, never()).tell(any(MessageKey.class));
            verifyNotRegistered();
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(classes = {UCWaiting.class, UCTeam.class})
        void register_shouldShowThatThePartyIsRegistered_whetherItWaitsOrHasAMatch(Class<?> state) {
            final Object before = mock(state);
            when(party.getUCState()).thenReturn(before);

            register();

            assertThat(shownPage()).contains("/alreadyRegistered.htm");
            verifyNotRegistered();
        }

        private void register() {
            WorldLoopExtension.runInPass(() -> manager.onBypassFeedback(leader, "register " + ARENA));
        }

        private void verifyNotRegistered() {
            verify(arena, never()).addWaiting(any());
            verify(party, never()).setUCState(any());
        }
    }

    private static Player player() {
        final Player player = mock(Player.class);
        when(player.getPlayerClass()).thenReturn(PlayerClass.GLADIATOR);
        when(player.getLevel()).thenReturn(72);
        return player;
    }

    private String shownPage() {
        final ArgumentCaptor<HtmlDialog> page = ArgumentCaptor.forClass(HtmlDialog.class);
        verify(leader).showHtml(page.capture());
        return page.getValue().getHtml();
    }
}
