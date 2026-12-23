/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.Duty;
import app.l2nx.load.app.integration.crash.model.Letter;
import app.l2nx.load.bot.intent.CreateCharacter;
import app.l2nx.protocol.game.p267.clientpackets.CExCancelSendPost;
import app.l2nx.protocol.game.p267.clientpackets.CExReceivePost;
import app.l2nx.protocol.game.p267.clientpackets.CExRejectPost;
import app.l2nx.protocol.game.p267.clientpackets.CExRequestReceivedPostList;
import app.l2nx.protocol.game.p267.clientpackets.CExRequestSentPostList;
import app.l2nx.protocol.game.p267.clientpackets.CExSendPost;
import app.l2nx.protocol.game.p267.serverpackets.GameServerExOpcode;
import app.l2nx.protocol.game.p267.serverpackets.SExShowReceivedPostList;
import app.l2nx.protocol.game.p267.serverpackets.SExShowSentPostList;
import io.netty.buffer.ByteBuf;
import io.netty.channel.EventLoop;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** A client that uses the mailbox. */
class MailClient extends TownClient {
    private static final int EXTENDED = 0xFE;
    private static final int SYSTEM_MESSAGE = 0x62;

    /** The sender trades, keeps a store, or is being saved. */
    static final int SENDER_BUSY = 2971;

    private static final int RECEIVER_BUSY = 2977;

    /** System error, exchange in progress, item not to be mailed, not enough adena for the fee. */
    private static final Set<Integer> REFUSALS = Set.of(399, SENDER_BUSY, 2974, 2975);

    /**
     * What a request to receive, return or cancel may be answered with instead: a failure, the limits of adena and weight,
     * busy, no right to trade, no adena, a full bag, settled before, outside a peace zone, a sender who cannot be paid,
     * items that are gone.
     */
    private static final Set<Integer> LETTER_REFUSALS =
            Set.of(399, 403, 422, 483, 794, RECEIVER_BUSY, 2980, 2981, 2983, 2988, 3030, 3066, 3081, 3381, 3382);

    static final int MAIL_RECEIVED = 3012;

    private static final Map<Integer, Duty> SETTLED = Map.of(3010, Duty.RETURN_MAIL, 3011, Duty.CANCEL_MAIL);

    private volatile List<Letter> received;
    private volatile List<Letter> sent;

    MailClient(EventLoop loop, String account, CreateCharacter newCharacter, int slot) {
        super(loop, account, newCharacter, slot);
    }

    void askForReceived() {
        received = null;
        write(CExRequestReceivedPostList.INSTANCE::encode);
    }

    void askForSent() {
        sent = null;
        write(CExRequestSentPostList.INSTANCE::encode);
    }

    /** The received mails with items; {@code null} until the server has answered. */
    List<Letter> received() {
        return received;
    }

    /** The sent mails nobody has taken the items of; {@code null} until the server has answered. */
    List<Letter> sent() {
        return sent;
    }

    void sendMail(CExSendPost mail) {
        write(mail::encode);
    }

    void takeItems(Letter letter) {
        write(new CExReceivePost(letter.number())::encode);
    }

    void sendBack(Letter letter) {
        write(new CExRejectPost(letter.number())::encode);
    }

    void takeBack(Letter letter) {
        write(new CExCancelSendPost(letter.number())::encode);
    }

    /** Called on the event loop when the server says that the mail is sent. */
    protected void mailSent() {}

    /** Called on the event loop when the server says that a mail was returned or cancelled. */
    protected void mailSettled(Duty duty) {}

    /** Called on the event loop when the server refuses the items of a mail to one who trades or is being saved. */
    protected void receiverBusy() {}

    /** Called on the event loop when the server refuses to hand over, return or cancel a mail, for whatever reason. */
    protected void letterRefused() {}

    /** Called on the event loop when the server says that the mail is not sent. */
    protected void mailRefused(int message) {}

    @Override
    protected void received(int opcode, ByteBuf body) {
        final ByteBuf own = body.slice();
        super.received(opcode, body);
        if (opcode == SYSTEM_MESSAGE) {
            final int message = own.readIntLE();
            if (REFUSALS.contains(message)) {
                mailRefused(message);
            } else if (message == RECEIVER_BUSY) {
                receiverBusy();
            } else if (SETTLED.containsKey(message)) {
                mailSettled(SETTLED.get(message));
            }
            if (LETTER_REFUSALS.contains(message)) {
                letterRefused();
            }
            if (message == MAIL_RECEIVED) {
                // A new list follows a paid mail, and the server knows no number that is not in it.
                received = null;
            }
        }
        if (opcode != EXTENDED) {
            return;
        }
        final int extended = own.readUnsignedShortLE();
        if (extended == GameServerExOpcode.EX_REPLY_WRITE_POST.opcode()) {
            mailSent();
        } else if (extended == GameServerExOpcode.EX_SHOW_RECEIVED_POST_LIST.opcode()) {
            received = SExShowReceivedPostList.read(own).mails().stream()
                    .filter(SExShowReceivedPostList.Mail::withItems)
                    .map(mail -> Letter.builder()
                            .number(mail.mailId())
                            .templateId(Integer.parseInt(mail.subject()))
                            .returnable(mail.returnable())
                            .build())
                    .toList();
        } else if (extended == GameServerExOpcode.EX_SHOW_SENT_POST_LIST.opcode()) {
            sent = SExShowSentPostList.read(own).mails().stream()
                    .filter(SExShowSentPostList.Mail::withItems)
                    .map(mail -> Letter.builder()
                            .number(mail.mailId())
                            .templateId(Integer.parseInt(mail.subject()))
                            .build())
                    .toList();
        }
    }
}
