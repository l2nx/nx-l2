/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.network.protocol.mail;

import app.l2nx.engine.mail.MailAction;
import app.l2nx.engine.mail.MailRefusal;
import app.l2nx.engine.mail.view.MailDone;
import app.l2nx.engine.mail.view.MailRefused;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/** What a player is told of a mail, the same for every client. */
public final class MailMessages {
    private static final Map<MailRefusal, MessageKey> BY_REFUSAL = byRefusal();
    private static final Map<MailAction, Map<MailRefusal, MessageKey>> BY_ACTION = byAction();
    private static final Set<MailRefusal> NAMING_THE_RECEIVER =
            Collections.unmodifiableSet(EnumSet.of(MailRefusal.RECEIVER_BLOCKED, MailRefusal.RECEIVER_GM_ONLY));

    private MailMessages() {}

    public static MessageShown of(MailDone event) {
        return switch (event.notice()) {
            case SENT -> MessageShown.of(MessageKey.MAIL_SUCCESSFULLY_SENT);
            case RECEIVED -> MessageShown.of(MessageKey.MAIL_SUCCESSFULLY_RECEIVED);
            case RETURNED -> MessageShown.of(MessageKey.MAIL_SUCCESSFULLY_RETURNED);
            case CANCELLED -> MessageShown.of(MessageKey.MAIL_SUCCESSFULLY_CANCELLED);
            // "$s2 has made a payment of $s1 Adena": the amount comes first.
            case COD_PAID ->
                MessageShown.builder(MessageKey.S2_HAS_MADE_A_PAYMENT_OF_S1_ADENA_PER_YOUR_PAYMENT_REQUEST_MAIL)
                        .number(event.adena())
                        .text(name(event))
                        .build();
            case ATTACHMENTS_TAKEN -> naming(MessageKey.S1_ACQUIRED_THE_ATTACHED_ITEM_TO_YOUR_MAIL, event);
            case RETURNED_TO_YOU -> naming(MessageKey.S1_RETURNED_THE_MAIL, event);
            case CANCELLED_BY_SENDER -> naming(MessageKey.S1_CANCELED_THE_SENT_MAIL, event);
            case EXPIRED_RETURNED -> MessageShown.of(MessageKey.THE_MAIL_WAS_RETURNED_DUE_TO_THE_EXCEEDED_WAITING_TIME);
            // The client has no text for attachments that no longer exist; this one claims no receipt.
            case ATTACHMENTS_DESTROYED ->
                MessageShown.of(MessageKey.THE_OFFER_ON_THE_PRODUCT_HAS_ALREADY_BEEN_RETRACTED);
        };
    }

    private static MessageShown naming(MessageKey key, MailDone event) {
        return MessageShown.builder(key).text(name(event)).build();
    }

    private static String name(MailDone event) {
        if (event.name() == null) {
            throw new IllegalArgumentException(event.notice() + " names a character: " + event);
        }
        return event.name();
    }

    public static MessageShown of(MailRefused event) {
        final MessageKey key = key(event.action(), event.reason());
        return ((event.param() != null) && NAMING_THE_RECEIVER.contains(event.reason()))
                ? MessageShown.builder(key).player(event.param()).build()
                : MessageShown.of(key);
    }

    static MessageKey key(MailAction action, MailRefusal refusal) {
        final MessageKey specific = BY_ACTION.get(action).get(refusal);
        return (specific == null) ? BY_REFUSAL.get(refusal) : specific;
    }

    private static Map<MailRefusal, MessageKey> byRefusal() {
        final Map<MailRefusal, MessageKey> table = new EnumMap<>(MailRefusal.class);
        table.put(MailRefusal.DISABLED, MessageKey.THIS_FUNCTION_IS_INACCESSIBLE_RIGHT_NOW_PLEASE_TRY_AGAIN_LATER);
        table.put(
                MailRefusal.ATTACHMENTS_DISABLED,
                MessageKey.THIS_FUNCTION_IS_INACCESSIBLE_RIGHT_NOW_PLEASE_TRY_AGAIN_LATER);
        table.put(MailRefusal.IN_COMBAT, MessageKey.THIS_FUNCTION_IS_INACCESSIBLE_RIGHT_NOW_PLEASE_TRY_AGAIN_LATER);
        table.put(MailRefusal.DEAD, MessageKey.THIS_FUNCTION_IS_INACCESSIBLE_RIGHT_NOW_PLEASE_TRY_AGAIN_LATER);
        table.put(
                MailRefusal.HAS_ATTACHMENTS, MessageKey.THIS_FUNCTION_IS_INACCESSIBLE_RIGHT_NOW_PLEASE_TRY_AGAIN_LATER);
        table.put(MailRefusal.BUSY, MessageKey.THIS_FUNCTION_IS_INACCESSIBLE_RIGHT_NOW_PLEASE_TRY_AGAIN_LATER);
        table.put(
                MailRefusal.NOT_IN_PEACE_ZONE,
                MessageKey.YOU_CANNOT_RECEIVE_OR_SEND_MAIL_WITH_ATTACHED_ITEMS_IN_NON_PEACE_ZONE_REGIONS);
        table.put(MailRefusal.ACCESS_DENIED, MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT);
        table.put(
                MailRefusal.SEND_INTERVAL,
                MessageKey.THE_PREVIOUS_MAIL_WAS_FORWARDED_LESS_THAN_1_MINUTE_AGO_AND_THIS_CANNOT_BE_FORWARDED);
        table.put(MailRefusal.NOT_ENOUGH_ADENA, MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA);
        table.put(MailRefusal.TOO_MANY_ATTACHMENTS, MessageKey.ITEM_SELECTION_IS_POSSIBLE_UP_TO_8);
        table.put(
                MailRefusal.ITEM_NOT_MAILABLE,
                MessageKey.THE_ITEM_THAT_YOU_RE_TRYING_TO_SEND_CANNOT_BE_FORWARDED_BECAUSE_IT_ISN_T_PROPER);
        table.put(
                MailRefusal.COD_WITHOUT_ATTACHMENTS,
                MessageKey.IT_S_A_PAYMENT_REQUEST_TRANSACTION_PLEASE_ATTACH_THE_ITEM);
        table.put(
                MailRefusal.COD_AMOUNT_INVALID,
                MessageKey.WHEN_NOT_ENTERING_THE_AMOUNT_FOR_THE_PAYMENT_REQUEST_YOU_CANNOT_SEND_ANY_MAIL);
        table.put(MailRefusal.INVALID_TEXT, MessageKey.THE_ALLOWED_LENGTH_FOR_A_TITLE_EXCEEDED);
        table.put(
                MailRefusal.RECEIVER_NOT_FOUND,
                MessageKey
                        .WHEN_THE_RECIPIENT_DOESN_T_EXIST_OR_THE_CHARACTER_HAS_BEEN_DELETED_SENDING_MAIL_IS_NOT_POSSIBLE);
        table.put(MailRefusal.RECEIVER_SELF, MessageKey.YOU_CANNOT_SEND_A_MAIL_TO_YOURSELF);
        table.put(MailRefusal.RECEIVER_BLOCKED, MessageKey.C1_HAS_BLOCKED_YOU_YOU_CANNOT_SEND_MAIL_TO_C1);
        table.put(
                MailRefusal.RECEIVER_GM_ONLY,
                MessageKey.YOUR_MESSAGE_TO_C1_DID_NOT_REACH_ITS_RECIPIENT_YOU_CANNOT_SEND_MAIL_TO_THE_GM_STAFF);
        table.put(MailRefusal.JAILED, MessageKey.YOU_CANNOT_FORWARD_IN_A_NON_PEACE_ZONE_LOCATION);
        table.put(
                MailRefusal.RECEIVER_MAILBOX_FULL,
                MessageKey.THE_MAIL_LIMIT_240_HAS_BEEN_EXCEEDED_AND_THIS_CANNOT_BE_FORWARDED);
        table.put(
                MailRefusal.SENDER_MAILBOX_FULL,
                MessageKey.THE_MAIL_LIMIT_240_HAS_BEEN_EXCEEDED_AND_THIS_CANNOT_BE_FORWARDED);
        table.put(MailRefusal.INVENTORY_FULL, MessageKey.YOUR_INVENTORY_IS_FULL);
        table.put(MailRefusal.WEIGHT_LIMIT, MessageKey.YOU_HAVE_EXCEEDED_THE_WEIGHT_LIMIT);
        table.put(MailRefusal.ADENA_LIMIT, MessageKey.YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT);
        table.put(
                MailRefusal.SENDER_ADENA_LIMIT,
                MessageKey
                        .YOU_CANNOT_RECEIVE_IT_BECAUSE_YOU_ARE_UNDER_THE_CONDITION_THAT_THE_OPPONENT_CANNOT_ACQUIRE_ANY_ADENA_FOR_PAYMENT);
        // Protocol 267 has no "attachments taken" flag, so a settled mail still offers Receive (Cancel when sent).
        table.put(MailRefusal.ALREADY_RECEIVED, MessageKey.THE_PRODUCT_HAS_ALREADY_BEEN_RECEIVED);
        // The client hides Return unless the list said returnable: a refusal here means the mail settled meanwhile.
        table.put(MailRefusal.NOT_RETURNABLE, MessageKey.THE_PRODUCT_HAS_ALREADY_BEEN_RECEIVED);
        table.put(MailRefusal.FAILED, MessageKey.SYSTEM_ERROR);
        for (MailRefusal refusal : MailRefusal.values()) {
            if (table.get(refusal) == null) {
                throw new IllegalStateException("No message for " + refusal);
            }
        }
        return Collections.unmodifiableMap(table);
    }

    private static Map<MailAction, Map<MailRefusal, MessageKey>> byAction() {
        final Map<MailAction, Map<MailRefusal, MessageKey>> table = new EnumMap<>(MailAction.class);
        for (MailAction action : MailAction.values()) {
            table.put(action, new EnumMap<>(MailRefusal.class));
        }
        final Map<MailRefusal, MessageKey> send = table.get(MailAction.SEND);
        send.put(MailRefusal.BUSY, MessageKey.YOU_CANNOT_FORWARD_DURING_AN_EXCHANGE);
        send.put(MailRefusal.NOT_ENOUGH_ADENA, MessageKey.YOU_CANNOT_FORWARD_BECAUSE_YOU_DON_T_HAVE_ENOUGH_ADENA);
        final Map<MailRefusal, MessageKey> receive = table.get(MailAction.RECEIVE);
        receive.put(MailRefusal.BUSY, MessageKey.YOU_CANNOT_RECEIVE_DURING_AN_EXCHANGE);
        receive.put(MailRefusal.NOT_ENOUGH_ADENA, MessageKey.YOU_CANNOT_RECEIVE_BECAUSE_YOU_DON_T_HAVE_ENOUGH_ADENA);
        receive.put(MailRefusal.INVENTORY_FULL, MessageKey.YOU_COULD_NOT_RECEIVE_BECAUSE_YOUR_INVENTORY_IS_FULL);
        final Map<MailRefusal, MessageKey> cancel = table.get(MailAction.CANCEL);
        cancel.put(MailRefusal.BUSY, MessageKey.YOU_CANNOT_CANCEL_DURING_AN_EXCHANGE);
        cancel.put(MailRefusal.INVENTORY_FULL, MessageKey.YOU_COULD_NOT_CANCEL_RECEIPT_BECAUSE_YOUR_INVENTORY_IS_FULL);
        cancel.put(
                MailRefusal.ALREADY_RECEIVED, MessageKey.YOU_CANNOT_CANCEL_SENT_MAIL_SINCE_THE_RECIPIENT_RECEIVED_IT);
        table.replaceAll((action, refusals) -> Collections.unmodifiableMap(refusals));
        return Collections.unmodifiableMap(table);
    }
}
