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
package app.l2nx.highfive.block;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.block.view.BlockedShown;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Component;

/** Changes the block list of a player and shows it. */
@Component
@SingleWriter
public class Blocks {
    /** The most names the list of the client holds. */
    private static final int MOST_BLOCKED = 128;

    private static final int NOBODY = 0;

    private static Blocks instance;

    private final List<BlockObstacle> obstacles;

    public Blocks(List<BlockObstacle> obstacles) {
        this.obstacles = List.copyOf(obstacles);
        instance = this;
    }

    // TODO: remove getInstance when callers receive the bean through their constructor (#41).
    public static Blocks getInstance() {
        WorldPartition.assertOwner();
        return instance;
    }

    public void block(Player player, String name) {
        WorldPartition.assertOwner();
        final int handle = handleOf(player, name);
        if (handle == NOBODY) {
            return;
        }
        if (CharInfoTable.getInstance().getAccessLevelById(handle) > 0) {
            player.tell(MessageKey.YOU_MAY_NOT_IMPOSE_A_BLOCK_ON_A_GM);
            return;
        }
        if (obstacles.stream().anyMatch(obstacle -> obstacle.isFriend(player, handle))) {
            player.tell(MessageKey.THIS_PLAYER_IS_ALREADY_REGISTERED_ON_YOUR_FRIENDS_LIST);
            return;
        }
        if (BlockLists.isListed(player, handle)) {
            player.tell(ServerText.ALREADY_IN_BLOCK_LIST);
            return;
        }
        if (BlockLists.of(player).size() >= MOST_BLOCKED) {
            player.tell(MessageKey.YOU_CAN_ONLY_ENTER_UP_TO_128_NAMES_IN_YOUR_BLOCK_LIST);
            return;
        }
        BlockLists.add(player, handle);
        player.tell(MessageShown.builder(MessageKey.S1_HAS_BEEN_ADDED_TO_YOUR_IGNORE_LIST)
                .text(nameOf(handle))
                .build());
        final Player blocked = World.getPlayer(handle);
        if ((blocked != null) && BlockLists.hearsOfBlock(blocked, player.getObjectId())) {
            blocked.tell(MessageShown.builder(MessageKey.S1_HAS_PLACED_YOU_ON_HIS_HER_IGNORE_LIST)
                    .text(player.getName())
                    .build());
        }
        show(player);
    }

    public void unblock(Player player, String name) {
        WorldPartition.assertOwner();
        final int handle = handleOf(player, name);
        if (handle != NOBODY) {
            unblock(player, handle);
            show(player);
        }
    }

    public void unblock(Player player, int handle) {
        WorldPartition.assertOwner();
        if (!BlockLists.isListed(player, handle)) {
            player.tell(MessageKey.THAT_IS_AN_INCORRECT_TARGET);
            return;
        }
        BlockLists.remove(player, handle);
        player.tell(MessageShown.builder(MessageKey.S1_HAS_BEEN_REMOVED_FROM_YOUR_IGNORE_LIST)
                .text(nameOf(handle))
                .build());
    }

    public void list(Player player) {
        WorldPartition.assertOwner();
        player.tell(MessageKey.IGNORE_LIST);
        int number = 1;
        for (int handle : BlockLists.of(player)) {
            player.tell(ServerTextShown.builder(ServerText.BLOCK_LIST_ENTRY)
                    .number(number++)
                    .text(nameOf(handle))
                    .build());
        }
        player.tell(MessageKey.EMPTY_3);
    }

    /** The client draws the window from the last list it got, so it gets one after every change. */
    public void show(Player player) {
        WorldPartition.assertOwner();
        player.tell(new BlockedShown(BlockLists.of(player)
                .intStream()
                .mapToObj(Blocks::nameOf)
                .filter(Objects::nonNull)
                .toList()));
    }

    /** Tells the player when the name is nobody's; {@link #NOBODY} for their own as well. */
    private static int handleOf(Player player, String name) {
        final int handle = CharInfoTable.getInstance().getIdByName(name);
        if (handle <= 0) {
            player.tell(MessageKey.YOU_HAVE_FAILED_TO_REGISTER_THE_USER_TO_YOUR_IGNORE_LIST);
            return NOBODY;
        }
        return handle == player.getObjectId() ? NOBODY : handle;
    }

    private static String nameOf(int handle) {
        return CharInfoTable.getInstance().getNameById(handle);
    }
}
