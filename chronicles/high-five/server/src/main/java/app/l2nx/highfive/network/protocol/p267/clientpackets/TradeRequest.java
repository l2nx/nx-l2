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
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.BotReportTable;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.RequestKind;
import app.l2nx.highfive.entity.actor.holders.player.BlockList;
import app.l2nx.highfive.mechanics.effects.AbstractEffect;
import app.l2nx.highfive.mechanics.skill.AbnormalType;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ActionFailed;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SendTradeRequest;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SystemMessage;
import app.l2nx.highfive.trade.PrivateStores;

/**
 * This packet manages the trade request.
 */
public class TradeRequest extends ClientPacket {
    private int objectId;

    @Override
    protected void readImpl() {
        objectId = readInt();
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        if (!player.getAccessLevel().allowTransaction()) {
            player.sendMessage("Transactions are disabled for your current Access Level.");
            player.sendPacket(ActionFailed.STATIC_PACKET);
            return;
        }

        BuffInfo info = player.getEffectList().getBuffInfoByAbnormalType(AbnormalType.BOT_PENALTY);
        if (info != null) {
            for (AbstractEffect effect : info.getEffects()) {
                if (!effect.checkCondition(BotReportTable.TRADE_ACTION_BLOCK_ID)) {
                    player.sendPacket(
                            SystemMessageId
                                    .YOU_HAVE_BEEN_REPORTED_AS_AN_ILLEGAL_PROGRAM_USER_SO_YOUR_ACTIONS_HAVE_BEEN_RESTRICTED);
                    player.sendPacket(ActionFailed.STATIC_PACKET);
                    return;
                }
            }
        }

        final WorldObject target = World.findObject(objectId);

        // If there is no target, target is far away or
        // they are in different instances (except multiverse)
        // trade request is ignored and there is no system message.
        if ((target == null)
                || !player.isInSurroundingRegion(target)
                || ((target.getInstanceId() != player.getInstanceId()) && (player.getInstanceId() != -1))) {
            return;
        }

        // If target and acting player are the same, trade request is ignored.
        // and the following system message is sent to acting player.
        if (target.getObjectId() == player.getObjectId()) {
            player.sendPacket(SystemMessageId.THAT_IS_AN_INCORRECT_TARGET);
            return;
        }

        if (!(target instanceof Player partner)) {
            player.sendPacket(SystemMessageId.INVALID_TARGET);
            return;
        }
        if (partner.isInOlympiadMode() || player.isInOlympiadMode()) {
            player.sendMessage("A user currently participating in the Olympiad cannot accept or request a trade.");
            return;
        }

        info = partner.getEffectList().getBuffInfoByAbnormalType(AbnormalType.BOT_PENALTY);
        if (info != null) {
            for (AbstractEffect effect : info.getEffects()) {
                if (!effect.checkCondition(BotReportTable.TRADE_ACTION_BLOCK_ID)) {
                    final SystemMessage sm = new SystemMessage(
                            SystemMessageId
                                    .C1_HAS_BEEN_REPORTED_AS_AN_ILLEGAL_PROGRAM_USER_AND_IS_CURRENTLY_BEING_INVESTIGATED);
                    sm.addString(partner.getName());
                    player.sendPacket(sm);
                    player.sendPacket(ActionFailed.STATIC_PACKET);
                    return;
                }
            }
        }

        // L2J Customs: Karma punishment.
        if (!PlayerConfig.ALT_GAME_KARMA_PLAYER_CAN_TRADE && (player.getKarma() > 0)) {
            player.sendMessage("You cannot trade while you are in a chaotic state.");
            return;
        }

        if (!PlayerConfig.ALT_GAME_KARMA_PLAYER_CAN_TRADE && (partner.getKarma() > 0)) {
            player.sendMessage("You cannot request a trade while your target is in a chaotic state.");
            return;
        }

        if (GeneralConfig.JAIL_DISABLE_TRANSACTION && (player.isJailed() || partner.isJailed())) {
            player.sendMessage("You cannot trade while you are in in Jail.");
            return;
        }

        if (PrivateStores.isOpen(player) || PrivateStores.isOpen(partner)) {
            player.sendPacket(
                    SystemMessageId
                            .WHILE_OPERATING_A_PRIVATE_STORE_OR_WORKSHOP_YOU_CANNOT_DISCARD_DESTROY_OR_TRADE_AN_ITEM);
            return;
        }

        if (player.isProcessingTransaction()) {
            player.sendPacket(SystemMessageId.YOU_ARE_ALREADY_TRADING_WITH_SOMEONE);
            return;
        }

        SystemMessage sm;
        if (partner.isProcessingRequest() || partner.isProcessingTransaction()) {
            sm = new SystemMessage(SystemMessageId.C1_IS_ALREADY_TRADING_WITH_ANOTHER_PERSON_PLEASE_TRY_AGAIN_LATER);
            sm.addString(partner.getName());
            player.sendPacket(sm);
            return;
        }

        if (partner.getTradeRefusal()) {
            player.sendMessage("That person is in trade refusal mode.");
            return;
        }

        if (BlockList.isBlocked(partner, player)) {
            sm = new SystemMessage(SystemMessageId.S1_HAS_PLACED_YOU_ON_HIS_HER_IGNORE_LIST);
            sm.addString(partner.getName());
            player.sendPacket(sm);
            return;
        }

        if (player.calculateDistance3D(partner) > 150) {
            player.sendPacket(SystemMessageId.YOUR_TARGET_IS_OUT_OF_RANGE);
            return;
        }

        player.onTransactionRequest(partner, RequestKind.EXCHANGE);
        partner.sendPacket(new SendTradeRequest(player.getObjectId()));
        sm = new SystemMessage(SystemMessageId.YOU_HAVE_REQUESTED_A_TRADE_WITH_C1);
        sm.addString(partner.getName());
        player.sendPacket(sm);
    }
}
