/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.teleport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.movement.Perils;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.sevensigns.SevenSignsDungeon;
import app.l2nx.highfive.siege.SiegeSides;
import app.l2nx.highfive.teleport.repository.BookmarkTable;
import app.l2nx.highfive.teleport.repository.CharacterTeleportBookmark;
import app.l2nx.highfive.teleport.repository.CharacterTeleportBookmarkRepository;
import app.l2nx.highfive.teleport.view.Bookmark;
import app.l2nx.highfive.teleport.view.BookmarksShown;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.TELEPORT")
class BookmarksTest {
    private static final UUID CHARACTER_ID = UUID.fromString("00000000-0000-7000-8000-000000000001");
    private static final int SCROLL = 13016;
    private static final int FLAG = 20033;
    private static final int CASTLE = 3;

    private final CharacterTeleportBookmarkRepository stored = mock(CharacterTeleportBookmarkRepository.class);
    private final BookmarkTable table = new BookmarkTable(stored);
    private final Player player = WorldTestObjects.player(1);
    private final PlayerInventory inventory = mock(PlayerInventory.class);
    private final ClientPort port = mock(ClientPort.class);
    private final ChangedSetting<TeleportSettings> consumed =
            ChangedSetting.of(GameSettings.TELEPORT, "bookmark-item=0");

    @BeforeEach
    void standAtTheGate() {
        when(player.getPort()).thenReturn(port);
        when(player.getInventory()).thenReturn(inventory);
        when(player.getCharacterId()).thenReturn(CHARACTER_ID);
        when(player.getX()).thenReturn(10);
        when(player.getY()).thenReturn(20);
        when(player.getZ()).thenReturn(30);
    }

    @AfterEach
    void restore() {
        WorldLoopExtension.runInPass(() -> SiegeSides.ended(CASTLE));
        consumed.close();
    }

    private static CharacterTeleportBookmark row(int id, String name) {
        return CharacterTeleportBookmark.builder()
                .id(new CharacterTeleportBookmark.Key(CHARACTER_ID, id))
                .x(10)
                .y(20)
                .z(30)
                .icon(5)
                .tag("G")
                .name(name)
                .build();
    }

    private static Bookmark bookmark(int id, String name) {
        return new Bookmark(id, 10, 20, 30, 5, "G", name);
    }

    /** Loads the rows with this many slots and does the rest in the same pass. */
    private void with(int slots, List<CharacterTeleportBookmark> rows, Runnable rest) {
        when(stored.findAllByCharacterIds(List.of(CHARACTER_ID))).thenReturn(rows);
        WorldLoopExtension.runInPass(() -> {
            Bookmarks.startWith(player, slots);
            new Bookmarks(table).loaded(player, SavedRows.read(List.of(table), CHARACTER_ID));
            rest.run();
        });
    }

    private List<CharacterTeleportBookmark> rowsNow() {
        return WorldLoopExtension.callInPass(() -> table.rows(player));
    }

    private List<ViewEvent> shown() {
        final ArgumentCaptor<ViewEvent> events = ArgumentCaptor.forClass(ViewEvent.class);
        verify(port, atLeast(0)).emit(events.capture());
        return events.getAllValues();
    }

    private Item carried(int itemId) {
        final Item item = mock(Item.class);
        when(item.getId()).thenReturn(itemId);
        when(item.getCount()).thenReturn(1L);
        when(inventory.getItemByItemId(itemId)).thenReturn(item);
        when(inventory.getItemByObjectId(item.getObjectId())).thenReturn(item);
        when(inventory.destroyItem(any(), eq(item), anyLong(), any(), any())).thenReturn(item);
        return item;
    }

    @Nested
    class Loaded {
        @Test
        void loaded_shouldGiveNoSlots_whenTheCharacterIsNew() {
            final int actual = WorldLoopExtension.callInPass(() -> {
                new Bookmarks(table).loaded(player, SavedRows.NONE);
                return Bookmarks.slotsOf(player);
            });

            assertThat(actual).isZero();
        }
    }

    @Nested
    class Save {
        @Test
        void save_shouldTakeTheFirstFreeId() {
            with(3, List.of(row(1, "Gate"), row(3, "Town")), () -> Bookmarks.save(player, 5, "G", "Field"));

            assertThat(rowsNow()).containsExactly(row(1, "Gate"), row(2, "Field"), row(3, "Town"));
            assertThat(shown())
                    .containsExactly(new BookmarksShown(
                            3, List.of(bookmark(1, "Gate"), bookmark(2, "Field"), bookmark(3, "Town"))));
        }

        @ParameterizedTest
        @MethodSource("app.l2nx.highfive.teleport.BookmarksTest#refusedTexts")
        void save_shouldSaveNothing_whenATextIsBlankOrTooLong(String tag, String name) {
            with(3, List.of(), () -> Bookmarks.save(player, 5, tag, name));

            assertThat(rowsNow()).isEmpty();
        }

        @Test
        void save_shouldTakeTextsOfTheFullLength() {
            with(3, List.of(), () -> Bookmarks.save(player, 5, "t".repeat(50), "n".repeat(50)));

            assertThat(rowsNow()).hasSize(1);
        }

        @Test
        void save_shouldRefuse_whenAllSlotsAreTaken() {
            with(1, List.of(row(1, "Gate")), () -> Bookmarks.save(player, 5, "G", "Field"));

            assertThat(rowsNow()).containsExactly(row(1, "Gate"));
            assertThat(shown()).containsExactly(MessageShown.of(MessageKey.BOOKMARKS_FULL));
        }

        @Test
        void save_shouldRefuse_whenTheFlagIsMissing() {
            consumed.to("bookmark-item=" + FLAG);

            with(3, List.of(), () -> Bookmarks.save(player, 5, "G", "Field"));

            assertThat(rowsNow()).isEmpty();
            assertThat(shown()).containsExactly(MessageShown.of(MessageKey.BOOKMARK_FLAG_MISSING));
        }

        @Test
        void save_shouldTakeOneFlag_whenTheServerAsksForIt() {
            consumed.to("bookmark-item=" + FLAG);
            final Item flag = carried(FLAG);

            with(3, List.of(), () -> Bookmarks.save(player, 5, "G", "Field"));

            verify(inventory).destroyItem(ItemProcessType.NONE, flag, 1, player, null);
            assertThat(rowsNow()).containsExactly(row(1, "Field"));
        }

        @ParameterizedTest(name = "{1}")
        @MethodSource("obstacles")
        void save_shouldRefuse_whenSomethingForbidsIt(Consumer<Player> obstacle, MessageKey expected) {
            obstacle.accept(player);

            with(3, List.of(), () -> Bookmarks.save(player, 5, "G", "Field"));

            assertThat(rowsNow()).isEmpty();
            assertThat(shown()).containsExactly(MessageShown.of(expected));
        }

        static Stream<Arguments> obstacles() {
            return Stream.concat(
                    states(),
                    Stream.of(
                            obstacle(
                                    player -> WorldLoopExtension.runInPass(
                                            () -> SevenSignsDungeon.setInside(player, true)),
                                    MessageKey.BOOKMARK_NO_SAVING_HERE),
                            obstacle(
                                    player -> when(player.isInInstance()).thenReturn(true),
                                    MessageKey.BOOKMARK_IN_AN_INSTANT_ZONE),
                            zone(ZoneId.JAIL, MessageKey.BOOKMARK_NO_SAVING_HERE),
                            zone(ZoneId.NO_BOOKMARK, MessageKey.BOOKMARK_NO_SAVING_HERE)));
        }
    }

    private static Stream<Arguments> refusedTexts() {
        return Stream.of(
                Arguments.of("G", " "), Arguments.of("G", "n".repeat(51)), Arguments.of("t".repeat(51), "Field"));
    }

    @Nested
    class Change {
        @ParameterizedTest
        @MethodSource("app.l2nx.highfive.teleport.BookmarksTest#refusedTexts")
        void change_shouldChangeNothing_whenATextIsBlankOrTooLong(String tag, String name) {
            with(3, List.of(row(1, "Gate")), () -> Bookmarks.change(player, 1, 2, tag, name));

            assertThat(rowsNow()).containsExactly(row(1, "Gate"));
        }

        @Test
        void change_shouldKeepThePlace_andReplaceTheRest() {
            with(3, List.of(row(1, "Gate")), () -> Bookmarks.change(player, 1, 2, "", "Field"));

            assertThat(rowsNow())
                    .containsExactly(
                            row(1, "Field").toBuilder().icon(2).tag(null).build());
        }
    }

    @Nested
    class Delete {
        @Test
        void delete_shouldForgetTheBookmark() {
            with(3, List.of(row(1, "Gate"), row(2, "Town")), () -> Bookmarks.delete(player, 1));

            assertThat(rowsNow()).containsExactly(row(2, "Town"));
        }
    }

    @Nested
    class Teleport {
        @Test
        void teleport_shouldTakeAScroll_andThePlayerToThePlace() {
            final Item scroll = carried(SCROLL);

            with(3, List.of(row(1, "Gate")), () -> Bookmarks.teleport(player, 1));

            verify(inventory).destroyItem(ItemProcessType.NONE, scroll, 1, player, null);
            verify(player).teleToLocation(new Location(10, 20, 30), false);
        }

        @Test
        void teleport_shouldTakeNothing_andOnlyShowTheList_whenTheBookmarkIsMissing() {
            carried(SCROLL);

            with(3, List.of(row(1, "Gate")), () -> Bookmarks.teleport(player, 2));

            verify(inventory, never()).destroyItem(any(), any(Item.class), anyLong(), any(), any());
            assertThat(shown()).containsExactly(new BookmarksShown(3, List.of(bookmark(1, "Gate"))));
        }

        @Test
        void teleport_shouldTakeNothing_whileThePlayerIsOnTheWay() {
            carried(SCROLL);
            when(player.isTeleporting()).thenReturn(true);

            with(3, List.of(row(1, "Gate")), () -> Bookmarks.teleport(player, 1));

            verify(inventory, never()).destroyItem(any(), any(Item.class), anyLong(), any(), any());
            verify(player, never()).teleToLocation(any(Location.class), anyBoolean());
        }

        @Test
        void teleport_shouldRefuse_whenThePlayerHasNoScroll() {
            with(3, List.of(row(1, "Gate")), () -> Bookmarks.teleport(player, 1));

            verify(player, never()).teleToLocation(any(Location.class), anyBoolean());
            assertThat(shown()).containsExactly(MessageShown.of(MessageKey.BOOKMARK_TELEPORT_ITEM_MISSING));
        }

        @ParameterizedTest(name = "{1}")
        @MethodSource("obstacles")
        void teleport_shouldRefuse_whenSomethingForbidsIt(Consumer<Player> obstacle, MessageKey expected) {
            carried(SCROLL);
            obstacle.accept(player);

            with(3, List.of(row(1, "Gate")), () -> Bookmarks.teleport(player, 1));

            verify(inventory, never()).destroyItem(any(), any(Item.class), anyLong(), any(), any());
            assertThat(shown()).containsExactly(MessageShown.of(expected));
        }

        static Stream<Arguments> obstacles() {
            return Stream.concat(
                    states(), Stream.of(zone(ZoneId.NO_BOOKMARK, MessageKey.BOOKMARK_NO_TELEPORT_FROM_HERE)));
        }
    }

    private static Stream<Arguments> states() {
        return Stream.of(
                obstacle(player -> when(player.isInCombat()).thenReturn(true), MessageKey.BOOKMARK_IN_BATTLE),
                obstacle(BookmarksTest::takePartInASiege, MessageKey.BOOKMARK_IN_SIEGE),
                obstacle(
                        player -> WorldLoopExtension.runInPass(() -> Duels.agree(player)), MessageKey.BOOKMARK_IN_DUEL),
                obstacle(player -> when(player.isFlying()).thenReturn(true), MessageKey.BOOKMARK_WHILE_FLYING),
                obstacle(
                        player -> WorldLoopExtension.runInPass(() -> OlympiadMatches.enterArena(player, 1, 1, 0)),
                        MessageKey.BOOKMARK_IN_THE_OLYMPIAD),
                obstacle(player -> when(player.isParalyzed()).thenReturn(true), MessageKey.BOOKMARK_WHILE_PARALYZED),
                obstacle(player -> when(player.isDead()).thenReturn(true), MessageKey.BOOKMARK_WHILE_DEAD),
                obstacle(
                        player -> WorldLoopExtension.runInPass(() -> Perils.holdBreath(player)),
                        MessageKey.BOOKMARK_UNDER_WATER));
    }

    private static void takePartInASiege(Player player) {
        final Clan clan = mock(Clan.class);
        when(player.getClan()).thenReturn(clan);
        final Siege siege = mock(Siege.class);
        when(siege.checkIsAttacker(clan)).thenReturn(true);
        WorldLoopExtension.runInPass(() -> SiegeSides.begun(CASTLE, siege));
    }

    private static Arguments zone(ZoneId zone, MessageKey refusal) {
        return obstacle(player -> when(player.isInsideZone(zone)).thenReturn(true), refusal);
    }

    private static Arguments obstacle(Consumer<Player> obstacle, MessageKey refusal) {
        return Arguments.of(obstacle, refusal);
    }
}
