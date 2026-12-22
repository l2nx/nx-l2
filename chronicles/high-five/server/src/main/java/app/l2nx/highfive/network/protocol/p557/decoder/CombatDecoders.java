/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.decoder;

import app.l2nx.highfive.combat.RestartPoint;
import app.l2nx.highfive.combat.command.AttackTarget;
import app.l2nx.highfive.combat.command.ReturnToRestartPoint;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.protocol.game.p557.clientpackets.CRestartPoint;
import app.l2nx.protocol.game.p557.wire.CAttack;
import io.netty.buffer.ByteBuf;

public final class CombatDecoders {
    private CombatDecoders() {}

    public static Object attack(ByteBuf frame, GameConnection connection) {
        return new AttackTarget(CAttack.decode(frame).objectId());
    }

    public static Object restartPoint(ByteBuf frame, GameConnection connection) {
        return new ReturnToRestartPoint(
                switch (CRestartPoint.decode(frame).pointType()) {
                    case CRestartPoint.CLAN_HALL -> RestartPoint.CLAN_HALL;
                    case CRestartPoint.CASTLE -> RestartPoint.CASTLE;
                    case CRestartPoint.FORTRESS -> RestartPoint.FORTRESS;
                    case CRestartPoint.SIEGE_HQ -> RestartPoint.SIEGE_HQ;
                    case CRestartPoint.IN_PLACE -> RestartPoint.IN_PLACE;
                    default -> RestartPoint.TOWN;
                });
    }
}
