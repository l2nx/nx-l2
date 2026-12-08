/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import io.netty.buffer.ByteBuf;

/** Encodes its opcode and body; the frame header in front of it is the caller's. */
public sealed interface GameClientPacket
        permits Appearing,
                AuthLogin,
                CharacterSelect,
                EnterWorld,
                ExAutoPlaySetting,
                ExBrVipProductListReq,
                ExRequestClassChangeVerifying,
                ExSendSelectedQuestZoneID,
                ExUnnamed2F5,
                ExUnnamed312,
                ExUnnamed319,
                ExUnnamed329,
                ExUnnamed32D,
                ExUnnamed32F,
                ExUnnamed331,
                ExUnnamed333,
                ExUnnamed335,
                ExUnnamed337,
                ExUnnamed348,
                GameGuardReply,
                Logout,
                NetPing,
                ProtocolVersion,
                RequestAdenLabBossInfo,
                RequestAdenLabTranscendentProbability,
                RequestAutoSoulShot,
                RequestBRVersion,
                RequestCreateSlotProbList,
                RequestExTeleportUI,
                RequestHardWareInfo,
                RequestKeyMapping,
                RequestManorList,
                RequestPledgeCrest,
                RequestPledgeInfo,
                RequestPostItemFee,
                RequestRestartPoint,
                RequestSkillCoolTime,
                RequestTargetCanceld,
                RequestUserBanInfo,
                ExUserBookmark,
                RequestVipLuckGameInfo,
                ValidatePosition {
    void encode(ByteBuf out);
}
