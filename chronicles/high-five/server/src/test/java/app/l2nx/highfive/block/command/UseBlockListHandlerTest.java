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
package app.l2nx.highfive.block.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.block.BlockAction;
import app.l2nx.highfive.block.BlockLists;
import app.l2nx.highfive.block.Blocks;
import app.l2nx.highfive.block.view.BlockedShown;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.request.RequestingPlayers;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class UseBlockListHandlerTest {
    private static final int FRIEND = 7;
    private static final int GAME_MASTER = 8;

    private final RequestingPlayers players = new RequestingPlayers();
    private final Player ann = players.enter("Ann");
    private final Player bob = players.enter("Bob");
    private final CharInfoTable names = mock(CharInfoTable.class);
    private final UseBlockListHandler handler =
            new UseBlockListHandler(new Blocks(List.of((player, handle) -> handle == FRIEND)));
    private MockedStatic<CharInfoTable> namesInstance;

    @BeforeEach
    void nameEverybody() {
        final int annHandle = ann.getObjectId();
        final int bobHandle = bob.getObjectId();
        when(names.getNameById(anyInt())).thenAnswer(call -> "Player" + call.getArgument(0));
        when(names.getNameById(bobHandle)).thenReturn("Bob");
        when(names.getIdByName("Nobody")).thenReturn(-1);
        when(names.getIdByName("Ann")).thenReturn(annHandle);
        when(names.getIdByName("Bob")).thenReturn(bobHandle);
        when(names.getIdByName("Friend")).thenReturn(FRIEND);
        when(names.getIdByName("Master")).thenReturn(GAME_MASTER);
        when(names.getAccessLevelById(GAME_MASTER)).thenReturn(1);
        namesInstance = mockStatic(CharInfoTable.class);
        namesInstance.when(CharInfoTable::getInstance).thenReturn(names);
    }

    @AfterEach
    void leaveTheWorld() {
        namesInstance.close();
        players.close();
    }

    private void ann(BlockAction action, String name) {
        WorldLoopExtension.runInPass(() -> handler.handle(ann, new UseBlockList(action, name)));
    }

    private void haveBlocked(Integer... handles) {
        WorldLoopExtension.runInPass(() -> BlockLists.restore(ann, List.of(handles)));
    }

    private List<Integer> blocked() {
        return WorldLoopExtension.callInPass(() -> List.copyOf(BlockLists.of(ann)));
    }

    @Test
    void block_shouldTellBoth() {
        haveBlocked(30, 10);

        ann(BlockAction.BLOCK, "Bob");

        assertThat(blocked()).containsExactly(30, 10, bob.getObjectId());
        verify(ann)
                .tell(MessageShown.builder(MessageKey.S1_HAS_BEEN_ADDED_TO_YOUR_IGNORE_LIST)
                        .text("Bob")
                        .build());
        verify(bob).tell(blockedByAnn());
        verify(ann).tell(new BlockedShown(List.of("Player30", "Player10", "Bob")));
    }

    @Test
    void block_shouldTellTheBlockedOneOnce_whenTheyAreBlockedAndUnblockedInTurn() {
        for (int i = 0; i < 3; i++) {
            ann(BlockAction.BLOCK, "Bob");
            ann(BlockAction.UNBLOCK, "Bob");
        }

        verify(bob, times(1)).tell(blockedByAnn());
    }

    @ParameterizedTest(name = "refuses everybody: {0}")
    @ValueSource(booleans = {true, false})
    void block_shouldNotTellTheBlockedOne_whileTheyWantToHearNothing(boolean refusesEverybody) {
        WorldLoopExtension.runInPass(() -> {
            if (refusesEverybody) {
                BlockLists.refuseAll(bob, true);
            } else {
                BlockLists.restore(bob, List.of(ann.getObjectId()));
            }
        });
        ann(BlockAction.BLOCK, "Bob");
        verify(bob, never()).tell(any(MessageShown.class));

        WorldLoopExtension.runInPass(() -> {
            BlockLists.refuseAll(bob, false);
            BlockLists.remove(bob, ann.getObjectId());
        });
        ann(BlockAction.UNBLOCK, "Bob");
        ann(BlockAction.BLOCK, "Bob");
        verify(bob).tell(blockedByAnn());
    }

    private static MessageShown blockedByAnn() {
        return MessageShown.builder(MessageKey.S1_HAS_PLACED_YOU_ON_HIS_HER_IGNORE_LIST)
                .text("Ann")
                .build();
    }

    @Test
    void block_shouldRefuseAFriend() {
        ann(BlockAction.BLOCK, "Friend");

        assertThat(blocked()).isEmpty();
        verify(ann).tell(MessageKey.THIS_PLAYER_IS_ALREADY_REGISTERED_ON_YOUR_FRIENDS_LIST);
    }

    @Test
    void block_shouldRefuse_whenTheListIsFull() {
        haveBlocked(IntStream.rangeClosed(1_001, 1_128).boxed().toArray(Integer[]::new));

        ann(BlockAction.BLOCK, "Bob");

        assertThat(blocked()).hasSize(128).doesNotContain(bob.getObjectId());
        verify(ann).tell(MessageKey.YOU_CAN_ONLY_ENTER_UP_TO_128_NAMES_IN_YOUR_BLOCK_LIST);
    }

    @ParameterizedTest
    @EnumSource(names = {"BLOCK", "UNBLOCK"})
    void name_shouldBeRefused_whenItIsNobodys_andPassedOver_whenItIsTheirOwn(BlockAction action) {
        haveBlocked(30);

        ann(action, "Nobody");
        verify(ann).tell(MessageKey.YOU_HAVE_FAILED_TO_REGISTER_THE_USER_TO_YOUR_IGNORE_LIST);
        ann(action, "Ann");

        assertThat(blocked()).containsExactly(30);
        verify(ann, never()).tell(any(MessageShown.class));
    }

    @Test
    void unblock_shouldTakeThePlayerOffTheList_once() {
        haveBlocked(bob.getObjectId());

        ann(BlockAction.UNBLOCK, "Bob");
        assertThat(blocked()).isEmpty();
        verify(ann)
                .tell(MessageShown.builder(MessageKey.S1_HAS_BEEN_REMOVED_FROM_YOUR_IGNORE_LIST)
                        .text("Bob")
                        .build());
        verify(ann).tell(new BlockedShown(List.of()));

        ann(BlockAction.UNBLOCK, "Bob");
        verify(ann).tell(MessageKey.THAT_IS_AN_INCORRECT_TARGET);
    }

    // Somebody blocked may become one later.
    @Test
    void gameMaster_shouldNotBeBlocked_butUnblocked() {
        ann(BlockAction.BLOCK, "Master");
        verify(ann).tell(MessageKey.YOU_MAY_NOT_IMPOSE_A_BLOCK_ON_A_GM);
        assertThat(blocked()).isEmpty();

        haveBlocked(GAME_MASTER);
        ann(BlockAction.UNBLOCK, "Master");
        assertThat(blocked()).isEmpty();
    }

    @Test
    void list_shouldBeALineForEach_inTheOrderTheyWereBlocked() {
        haveBlocked(30, 10);

        ann(BlockAction.LIST, null);

        final InOrder order = inOrder(ann);
        order.verify(ann).tell(MessageKey.IGNORE_LIST);
        order.verify(ann).tell(line(1, "Player30"));
        order.verify(ann).tell(line(2, "Player10"));
        order.verify(ann).tell(MessageKey.EMPTY_3);
    }

    private static ServerTextShown line(int number, String name) {
        return ServerTextShown.builder(ServerText.BLOCK_LIST_ENTRY)
                .number(number)
                .text(name)
                .build();
    }

    @Test
    void show_shouldNameEverybodyInTheWindow() {
        haveBlocked(30, 10);

        ann(BlockAction.SHOW, null);

        verify(ann).tell(new BlockedShown(List.of("Player30", "Player10")));
    }

    @Test
    void refusal_shouldBlockEverybody_untilItIsTakenBack() {
        ann(BlockAction.REFUSE_ALL, null);
        assertThat(isBobBlocked()).isTrue();
        verify(ann).refreshStatusIcons();

        ann(BlockAction.ACCEPT_ALL, null);
        assertThat(isBobBlocked()).isFalse();
    }

    private boolean isBobBlocked() {
        return WorldLoopExtension.callInPass(() -> BlockLists.isBlocked(ann, bob));
    }
}
