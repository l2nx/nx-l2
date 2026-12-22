/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.ints.IntArrayList;

/** Small numbers of the players with a client, given out again, so that a set of viewers can be a row of bits. */
@SingleWriter
final class ViewerNumbers {
    private final IntArrayList returned = new IntArrayList();
    private int next;

    int take() {
        WorldPartition.assertOwner();
        return returned.isEmpty() ? next++ : returned.popInt();
    }

    void giveBack(int number) {
        WorldPartition.assertOwner();
        returned.push(number);
    }
}
