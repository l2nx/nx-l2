/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
/*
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
package app.l2nx.highfive.entity.actor.holders.player;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.friend.FriendLists;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntLinkedOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.ints.IntLists;
import java.util.Collection;

@SingleWriter
public class BlockList {
    private static final int MAX_BLOCKED = 128;

    private final Player owner;

    // Insertion order is the order the ignore list is shown in.
    private IntLinkedOpenHashSet blockList;

    public BlockList(Player owner) {
        this.owner = owner;
        blockList = new IntLinkedOpenHashSet();
    }

    public void restore(Collection<Integer> blockedHandles) {
        WorldPartition.assertOwner();
        final int ownerId = owner.getObjectId();
        blockList = new IntLinkedOpenHashSet();
        for (int blocked : blockedHandles) {
            if (blocked != ownerId) {
                blockList.add(blocked);
            }
        }
    }

    private void addToBlockList(int target) {
        blockList.add(target);
    }

    private void removeFromBlockList(int target) {
        blockList.remove(target);
    }

    /** Without a message: the character was deleted. */
    public void forget(int target) {
        WorldPartition.assertOwner();
        blockList.remove(target);
    }

    public IntList handles() {
        WorldPartition.assertOwner();
        return IntLists.unmodifiable(new IntArrayList(blockList));
    }

    public boolean isInBlockList(Player target) {
        WorldPartition.assertOwner();
        return blockList.contains(target.getObjectId());
    }

    public boolean isInBlockList(int targetId) {
        WorldPartition.assertOwner();
        return blockList.contains(targetId);
    }

    private boolean isBlockAll() {
        return owner.getMessageRefusal();
    }

    public static boolean isBlocked(Player listOwner, Player target) {
        WorldPartition.assertOwner();
        final BlockList blockList = listOwner.getBlockList();
        return blockList.isBlockAll() || blockList.isInBlockList(target);
    }

    public static boolean isBlocked(Player listOwner, int targetId) {
        WorldPartition.assertOwner();
        final BlockList blockList = listOwner.getBlockList();
        return blockList.isBlockAll() || blockList.isInBlockList(targetId);
    }

    private void setBlockAll(boolean value) {
        owner.setMessageRefusal(value);
    }

    /** Blocks the character by name, refusing an unknown name, a GM and the owner. */
    public static void addToBlockList(Player listOwner, String targetName) {
        WorldPartition.assertOwner();
        final int targetId = targetOf(listOwner, targetName);
        if (targetId > 0) {
            addToBlockList(listOwner, targetId);
        }
    }

    /** Unblocks the character by name, refusing an unknown name, a GM and the owner. */
    public static void removeFromBlockList(Player listOwner, String targetName) {
        WorldPartition.assertOwner();
        final int targetId = targetOf(listOwner, targetName);
        if (targetId > 0) {
            removeFromBlockList(listOwner, targetId);
        }
    }

    /** The id of the named character, or 0 when the name cannot be blocked or unblocked. */
    private static int targetOf(Player listOwner, String targetName) {
        final CharInfoTable names = CharInfoTable.getInstance();
        final int targetId = names.getIdByName(targetName);
        // can't use block/unblock for locating invisible characters
        if (targetId <= 0) {
            listOwner.tell(MessageKey.YOU_HAVE_FAILED_TO_REGISTER_THE_USER_TO_YOUR_IGNORE_LIST);
            return 0;
        }

        if (names.getAccessLevelById(targetId) > 0) {
            listOwner.tell(MessageKey.YOU_MAY_NOT_IMPOSE_A_BLOCK_ON_A_GM);
            return 0;
        }

        return listOwner.getObjectId() == targetId ? 0 : targetId;
    }

    public static void addToBlockList(Player listOwner, int targetId) {
        WorldPartition.assertOwner();
        if (listOwner == null) {
            return;
        }

        if (FriendLists.isFriend(listOwner, targetId)) {
            listOwner.tell(MessageKey.THIS_PLAYER_IS_ALREADY_REGISTERED_ON_YOUR_FRIENDS_LIST);
            return;
        }

        if (listOwner.getBlockList().blockList.contains(targetId)) {
            listOwner.tell(ServerText.ALREADY_IN_BLOCK_LIST);
            return;
        }

        if (listOwner.getBlockList().blockList.size() >= MAX_BLOCKED) {
            listOwner.tell(MessageKey.YOU_CAN_ONLY_ENTER_UP_TO_128_NAMES_IN_YOUR_BLOCK_LIST);
            return;
        }

        listOwner.getBlockList().addToBlockList(targetId);

        final String charName = CharInfoTable.getInstance().getNameById(targetId);
        MessageShownBuilder sm = MessageShown.builder(MessageKey.S1_HAS_BEEN_ADDED_TO_YOUR_IGNORE_LIST);
        sm.text(charName);
        listOwner.tell(sm.build());

        final Player player = World.getPlayer(targetId);
        if (player != null) {
            sm = MessageShown.builder(MessageKey.S1_HAS_PLACED_YOU_ON_HIS_HER_IGNORE_LIST);
            sm.text(listOwner.getName());
            player.tell(sm.build());
        }
    }

    public static void removeFromBlockList(Player listOwner, int targetId) {
        WorldPartition.assertOwner();
        if (listOwner == null) {
            return;
        }

        MessageShownBuilder sm;
        if (!listOwner.getBlockList().blockList.contains(targetId)) {
            sm = MessageShown.builder(MessageKey.THAT_IS_AN_INCORRECT_TARGET);
            listOwner.tell(sm.build());
            return;
        }

        listOwner.getBlockList().removeFromBlockList(targetId);

        final String charName = CharInfoTable.getInstance().getNameById(targetId);
        sm = MessageShown.builder(MessageKey.S1_HAS_BEEN_REMOVED_FROM_YOUR_IGNORE_LIST);
        sm.text(charName);
        listOwner.tell(sm.build());
    }

    public static boolean isInBlockList(Player listOwner, Player target) {
        WorldPartition.assertOwner();
        return listOwner.getBlockList().isInBlockList(target);
    }

    public boolean isBlockAll(Player listOwner) {
        WorldPartition.assertOwner();
        return listOwner.getBlockList().isBlockAll();
    }

    public static void setBlockAll(Player listOwner, boolean newValue) {
        WorldPartition.assertOwner();
        listOwner.getBlockList().setBlockAll(newValue);
    }

    public static void sendListToOwner(Player listOwner) {
        WorldPartition.assertOwner();
        int i = 1;
        listOwner.tell(MessageKey.IGNORE_LIST);
        for (int playerId : listOwner.getBlockList().blockList.toIntArray()) {
            listOwner.tell(ServerTextShown.builder(ServerText.BLOCK_LIST_ENTRY)
                    .number(i++)
                    .text(CharInfoTable.getInstance().getNameById(playerId))
                    .build());
        }

        listOwner.tell(MessageKey.EMPTY_3);
    }
}
