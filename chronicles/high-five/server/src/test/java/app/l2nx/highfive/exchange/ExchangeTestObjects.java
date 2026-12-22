/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.exchange;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.exchange.Exchanges.Exchange;
import app.l2nx.highfive.exchange.Exchanges.Side;
import app.l2nx.highfive.partition.WorldLoopExtension;

/** Lets tests of other slices meet a player with an open exchange. */
public final class ExchangeTestObjects {
    private ExchangeTestObjects() {}

    public static void open(Player player) {
        WorldLoopExtension.runInPass(
                () -> Exchanges.EXCHANGE.attach(player, new Exchange(new Side(player.getObjectId()), new Side(0))));
    }
}
