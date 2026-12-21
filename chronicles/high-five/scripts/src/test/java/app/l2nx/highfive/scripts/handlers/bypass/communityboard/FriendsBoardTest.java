/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.bypass.communityboard;

import static app.l2nx.highfive.scripts.handlers.bypass.communityboard.BoardPackets.page;
import static app.l2nx.highfive.scripts.handlers.bypass.communityboard.BoardPackets.read;
import static app.l2nx.highfive.scripts.handlers.bypass.communityboard.BoardPackets.sent;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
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

import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.BlockList;
import app.l2nx.highfive.handler.CommunityBoardHandler;
import app.l2nx.highfive.managers.CharacterRelationsManager;
import app.l2nx.highfive.managers.PlayerPersistenceManager;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.enums.HtmlActionScope;
import app.l2nx.highfive.network.protocol.p267.serverpackets.FriendPacket;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ShowBoard;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SystemMessage;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.social.CharacterRelationRepository;
import it.unimi.dsi.fastutil.ints.IntLinkedOpenHashSet;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;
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

// A real Player needs the static data and the database; the mock runs the real friend list, ignore list and html
// action cache on the collections installed here, so a page admits exactly the bypasses it rendered.
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class FriendsBoardTest {
    // The client's seventh board button.
    private static final int FRIENDS_SLOT = 6;
    private static final int OWNER = 268_300_000;
    private static final int ALICE = 268_300_001;
    private static final int BOB = 268_300_002;
    private static final int CAROL = 268_300_003;

    private final Player player = mock(Player.class, CALLS_REAL_METHODS);
    private final PlayerPersistenceManager persistence = mock(PlayerPersistenceManager.class);
    private final CharInfoTable names = mock(CharInfoTable.class);
    private final FriendsBoard board = new FriendsBoard();
    private MockedStatic<CharInfoTable> namesInstance;
    private MockedStatic<PlayerPersistenceManager> persistenceInstance;
    private File datapackRoot;
    private boolean boardEnabled;

    @BeforeEach
    void setUp() throws IOException {
        datapackRoot = ServerConfig.DATAPACK_ROOT;
        // The tests run in the datapack folder, the way the server reads its html.
        ServerConfig.DATAPACK_ROOT = new File(".").getCanonicalFile();

        final List<?>[] caches = new List<?>[HtmlActionScope.values().length];
        for (int i = 0; i < caches.length; i++) {
            caches[i] = new ArrayList<String>();
        }
        install("htmlActionCaches", caches);
        install("htmlActionOriginObjectIds", new int[HtmlActionScope.values().length]);
        install("friendList", new IntLinkedOpenHashSet());
        install("blockList", new BlockList(player));
        doReturn(OWNER).when(player).getObjectId();
        doReturn(false).when(player).isGM();

        new CharacterRelationsManager(
                mock(CharacterRelationRepository.class),
                mock(CharacterRepository.class),
                mock(BackgroundQueries.class));
        persistenceInstance = mockStatic(PlayerPersistenceManager.class);
        persistenceInstance.when(PlayerPersistenceManager::getInstance).thenReturn(persistence);
        namesInstance = mockStatic(CharInfoTable.class);
        namesInstance.when(CharInfoTable::getInstance).thenReturn(names);
        when(names.getNameById(anyInt())).thenAnswer(invocation -> "Player" + invocation.getArgument(0));
    }

    @AfterEach
    void tearDown() {
        namesInstance.close();
        persistenceInstance.close();
        ServerConfig.DATAPACK_ROOT = datapackRoot;
    }

    @Nested
    class FriendsTab {
        @BeforeEach
        void registerTheBoard() {
            registerBoard();
        }

        @AfterEach
        void removeTheBoard() {
            removeBoard();
        }

        @Test
        void handleParseCommand_shouldShowTheFriendsList_whenTheClientSendsItsFriendsTab() {
            addFriends(ALICE);

            WorldLoopExtension.runInPass(() ->
                    CommunityBoardHandler.getInstance().handleParseCommand(ShowBoard.TABS.get(FRIENDS_SLOT), player));

            assertThat(page(player)).contains("Friends List", link(ALICE, "_friendlist_" + ALICE));
        }
    }

    @Nested
    class FriendList {
        @Test
        void onCommand_shouldLinkEveryFriendByName() {
            addFriends(ALICE, BOB);

            final String actual = command("_friendlist");

            assertThat(actual).contains(link(ALICE, "_friendlist_" + ALICE), link(BOB, "_friendlist_" + BOB));
        }

        @ParameterizedTest(name = "{0} admits {1}")
        @CsvSource({
            "_friendlist, _friendlist",
            "_friendlist, _friendblocklist",
            "_friendlist, _friendlist_" + ALICE,
            "_friendlist, _frienddelete_",
            "_friendlist, _frienddeleteallconfirm_",
            "_friendblocklist, _friendlist",
            "_friendblocklist, _friendblockdeleteallconfirm_"
        })
        void onCommand_shouldAdmitTheLinksOfThePage(String page, String link) {
            addFriends(ALICE);
            command(page);

            final int actual = WorldLoopExtension.callInPass(() -> player.validateHtmlAction(link));

            assertThat(actual).as("origin of %s", link).isZero();
        }
    }

    @Nested
    class Selection {
        @Test
        void onCommand_shouldMoveThePickedFriendIntoTheSelection() {
            addFriends(ALICE, BOB);

            final String actual = command("_friendlist_" + ALICE);

            assertThat(actual)
                    .containsSubsequence(
                            link(BOB, "_friendlist_" + ALICE + "," + BOB), "Selection list", link(ALICE, "_friendlist"))
                    .contains("bypass _frienddelete_" + ALICE + "\"");
        }

        @Test
        void onCommand_shouldLeaveAStrangerOutOfTheSelection() {
            addFriends(ALICE);

            final String actual = command("_friendlist_" + CAROL);

            assertThat(actual).doesNotContain("Player" + CAROL).contains("bypass _frienddelete_\"");
        }

        @Test
        void onCommand_shouldKeepTheFirstTwentyPicks_whenTheSelectionPassesTheCap() {
            final int[] friends =
                    IntStream.rangeClosed(1, 21).map(i -> OWNER + i).toArray();
            addFriends(friends);
            final String picked = joined(IntStream.of(friends));

            final String actual = command("_friendlist_" + picked);

            assertThat(actual)
                    .contains("You can pick up to 20 friends at once.")
                    .contains("bypass _frienddelete_"
                            + joined(IntStream.of(friends).limit(20)) + "\"");
        }
    }

    @Nested
    class Delete {
        @Test
        void onCommand_shouldEndThePickedFriendshipOnBothSides() {
            addFriends(ALICE, BOB);
            final Player alice = inWorld(ALICE);

            final String actual = command("_frienddelete_" + ALICE);

            assertThat(friends()).containsExactly(BOB);
            assertThat(sent(player))
                    .filteredOn(FriendPacket.class::isInstance)
                    .extracting("action", "objid")
                    .containsExactly(tuple(false, ALICE));
            verify(alice).removeFriend(OWNER);
            assertThat(sent(alice))
                    .filteredOn(FriendPacket.class::isInstance)
                    .extracting("action", "objid")
                    .containsExactly(tuple(false, OWNER));
            assertThat(actual).contains(link(BOB, "_friendlist_" + BOB)).doesNotContain("Player" + ALICE);
        }

        @Test
        void onCommand_shouldKeepTheFriendList_whenTheSelectionNamesAStranger() {
            addFriends(ALICE);

            command("_frienddelete_" + CAROL);

            assertThat(friends()).containsExactly(ALICE);
            verify(persistence, never()).applyToCharacter(anyInt(), any(), any());
        }
    }

    @Nested
    class DeleteAll {
        @Test
        void onCommand_shouldAskBeforeDeletingEveryFriend() {
            addFriends(ALICE, BOB);

            final String actual = command("_frienddeleteallconfirm_");

            assertThat(actual).contains("Delete every friend from the friends list?", "bypass _frienddeleteall_\"");
            assertThat(WorldLoopExtension.callInPass(() -> player.validateHtmlAction("_frienddeleteall_")))
                    .isZero();
            assertThat(friends()).containsExactly(ALICE, BOB);
        }

        @Test
        void onCommand_shouldDeleteEveryFriend_whenConfirmed() {
            addFriends(ALICE, BOB);

            final String actual = command("_frienddeleteall_");

            assertThat(friends()).isEmpty();
            assertThat(sent(player))
                    .filteredOn(FriendPacket.class::isInstance)
                    .extracting("action", "objid")
                    .containsExactly(tuple(false, ALICE), tuple(false, BOB));
            assertThat(actual).doesNotContain("Player" + ALICE, "Player" + BOB);
        }
    }

    @Nested
    class IgnoreList {
        @Test
        void onCommand_shouldListTheIgnoredCharactersByName() {
            block(BOB, CAROL);

            final String actual = command("_friendblocklist");

            assertThat(actual).contains("Player" + BOB + "&nbsp;&nbsp;Player" + CAROL);
        }

        @Test
        void onCommand_shouldAskBeforeClearingTheIgnoreList() {
            block(BOB);

            final String actual = command("_friendblockdeleteallconfirm_");

            assertThat(actual)
                    .contains("Delete every character from the ignore list?", "bypass _friendblockdeleteall_\"");
            assertThat(WorldLoopExtension.callInPass(() -> player.validateHtmlAction("_friendblockdeleteall_")))
                    .isZero();
            assertThat(blocked()).containsExactly(BOB);
        }

        @Test
        void onCommand_shouldClearTheIgnoreList_whenConfirmed() {
            block(BOB, CAROL);

            final String actual = command("_friendblockdeleteall_");

            assertThat(blocked()).isEmpty();
            assertThat(sent(player))
                    .filteredOn(SystemMessage.class::isInstance)
                    .extracting(packet -> read(packet, "systemMessageId"))
                    .containsExactly(
                            SystemMessageId.S1_HAS_BEEN_REMOVED_FROM_YOUR_IGNORE_LIST,
                            SystemMessageId.S1_HAS_BEEN_REMOVED_FROM_YOUR_IGNORE_LIST);
            assertThat(actual).doesNotContain("Player" + BOB, "Player" + CAROL);
        }
    }

    @Nested
    class BlockForm {
        @BeforeEach
        void registerTheBoard() {
            registerBoard();
        }

        @AfterEach
        void removeTheBoard() {
            removeBoard();
        }

        @Test
        void onCommand_shouldIssueTheBlockForm_whenTheIgnoreListIsShown() {
            command("_friendblocklist");

            final boolean actual = WorldLoopExtension.callInPass(
                    () -> player.validateBoardWrite("Block", "Player" + BOB, "_", "_", "_", "_"));

            assertThat(actual).isTrue();
        }

        @Test
        void handleWriteCommand_shouldBlockTheNamedCharacter() {
            named(BOB, 0);

            final String actual = write("Player" + BOB);

            assertThat(blocked()).containsExactly(BOB);
            assertThat(systemMessages()).containsExactly(SystemMessageId.S1_HAS_BEEN_ADDED_TO_YOUR_IGNORE_LIST);
            assertThat(actual).contains("Player" + BOB + "&nbsp;&nbsp;");
        }

        @ParameterizedTest(name = "{0}")
        @CsvSource({
            "an unknown name, Nobody, 0, 0, YOU_HAVE_FAILED_TO_REGISTER_THE_USER_TO_YOUR_IGNORE_LIST",
            "a GM, Player" + BOB + ", " + BOB + ", 1, YOU_MAY_NOT_IMPOSE_A_BLOCK_ON_A_GM",
            "the owner, Player" + OWNER + ", " + OWNER + ", 0,"
        })
        void handleWriteCommand_shouldRefuseTheTarget(
                String target, String name, int targetId, int accessLevel, SystemMessageId expected) {
            named(targetId, accessLevel);

            write(name);

            assertThat(blocked()).isEmpty();
            assertThat(systemMessages()).containsExactlyElementsOf(expected == null ? List.of() : List.of(expected));
        }

        @Test
        void handleWriteCommand_shouldRefuseAFriend() {
            named(ALICE, 0);
            addFriends(ALICE);

            write("Player" + ALICE);

            assertThat(blocked()).isEmpty();
            assertThat(systemMessages())
                    .containsExactly(SystemMessageId.THIS_PLAYER_IS_ALREADY_REGISTERED_ON_YOUR_FRIENDS_LIST);
        }

        @Test
        void handleWriteCommand_shouldRefuseACharacterAlreadyIgnored() {
            named(BOB, 0);
            block(BOB);
            doNothing().when(player).sendMessage(anyString());

            write("Player" + BOB);

            assertThat(blocked()).containsExactly(BOB);
            verify(player).sendMessage("Already in ignore list.");
        }

        private String write(String name) {
            WorldLoopExtension.runInPass(() ->
                    CommunityBoardHandler.getInstance().handleWriteCommand(player, "Block", name, "_", "_", "_", "_"));
            return page(player);
        }

        private void named(int characterId, int accessLevel) {
            when(names.getIdByName("Player" + characterId)).thenReturn(characterId);
            when(names.getAccessLevelById(characterId)).thenReturn(accessLevel);
        }

        private List<Object> systemMessages() {
            return sent(player).stream()
                    .filter(SystemMessage.class::isInstance)
                    .map(packet -> read(packet, "systemMessageId"))
                    .toList();
        }
    }

    private void registerBoard() {
        boardEnabled = GeneralConfig.ENABLE_COMMUNITY_BOARD;
        GeneralConfig.ENABLE_COMMUNITY_BOARD = true;
        WorldLoopExtension.runInPass(() -> CommunityBoardHandler.getInstance().registerHandler(board));
    }

    private void removeBoard() {
        WorldLoopExtension.runInPass(() -> CommunityBoardHandler.getInstance().removeHandler(board));
        GeneralConfig.ENABLE_COMMUNITY_BOARD = boardEnabled;
    }

    private String command(String command) {
        WorldLoopExtension.runInPass(() -> board.onCommand(command, player));
        return page(player);
    }

    private void addFriends(int... friends) {
        WorldLoopExtension.runInPass(() -> IntStream.of(friends).forEach(player::addFriend));
    }

    private void block(Integer... targets) {
        WorldLoopExtension.runInPass(() -> player.getBlockList().restore(List.of(targets)));
    }

    private List<Integer> friends() {
        return WorldLoopExtension.callInPass(() -> List.copyOf(player.getFriendList()));
    }

    private List<Integer> blocked() {
        return WorldLoopExtension.callInPass(
                () -> List.copyOf(player.getBlockList().handles()));
    }

    private Player inWorld(int friendId) {
        final Player friend = mock(Player.class);
        doAnswer(invocation -> {
                    invocation.<Consumer<Player>>getArgument(1).accept(friend);
                    return null;
                })
                .when(persistence)
                .applyToCharacter(eq(friendId), any(), any());
        return friend;
    }

    private static String link(int characterId, String bypass) {
        return "<a action=\"bypass " + bypass + "\">Player" + characterId + "</a>";
    }

    private static String joined(IntStream ids) {
        return ids.mapToObj(String::valueOf).collect(Collectors.joining(","));
    }

    private void install(String name, Object value) {
        try {
            final Field field = Player.class.getDeclaredField(name);
            field.setAccessible(true);
            field.set(player, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
