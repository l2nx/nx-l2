/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

import app.l2nx.highfive.combat.RestartPoint;
import app.l2nx.highfive.combat.command.AttackTarget;
import app.l2nx.highfive.combat.command.ReturnToRestartPoint;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.protocol.game.p267.clientpackets.CAttackRequest;
import app.l2nx.protocol.game.p267.clientpackets.CRestartPoint;
import io.netty.buffer.ByteBuf;

public final class CombatDecoders {
    private CombatDecoders() {}

    public static Object attack(ByteBuf frame, GameConnection connection) {
        return new AttackTarget(CAttackRequest.decode(frame).objectId());
    }

    public static Object restartPoint(ByteBuf frame, GameConnection connection) {
        return new ReturnToRestartPoint(
                switch (CRestartPoint.decode(frame).pointType()) {
                    case 1 -> RestartPoint.CLAN_HALL;
                    case 2 -> RestartPoint.CASTLE;
                    case 3 -> RestartPoint.FORTRESS;
                    case 4 -> RestartPoint.SIEGE_HQ;
                    case 5 -> RestartPoint.IN_PLACE;
                    default -> RestartPoint.TOWN;
                });
    }
}
