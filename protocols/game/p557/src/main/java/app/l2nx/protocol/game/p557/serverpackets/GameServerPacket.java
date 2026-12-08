/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.serverpackets;

import io.netty.buffer.ByteBuf;

/** Writes its opcode and body; the frame header in front of it is the caller's. */
public sealed interface GameServerPacket
        permits AbnormalStatusUpdate,
                ActionFail,
                CharSelected,
                CharSelectionInfo,
                Die,
                ExCharInfo,
                ExGetBookMarkInfo,
                ExItemScore,
                ExUserInfoInvenWeight,
                InventoryUpdate,
                ItemList,
                KeyPacket,
                LogOutOk,
                MagicSkillCanceled,
                MagicSkillUse,
                MoveToLocation,
                NetPing,
                PledgeInfo,
                Revive,
                ServerClose,
                ServerCloseSocket,
                StatusUpdate,
                StopMove,
                SystemMessage,
                TeleportToLocation,
                UserInfo,
                ValidateLocation {
    void write(ByteBuf out);
}
