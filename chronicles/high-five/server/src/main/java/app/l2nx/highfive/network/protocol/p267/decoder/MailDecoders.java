/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

import app.l2nx.engine.mail.ItemCount;
import app.l2nx.engine.mail.command.CancelMail;
import app.l2nx.engine.mail.command.DeleteReceivedMail;
import app.l2nx.engine.mail.command.DeleteSentMail;
import app.l2nx.engine.mail.command.ListMailableItems;
import app.l2nx.engine.mail.command.ListReceivedMail;
import app.l2nx.engine.mail.command.ListSentMail;
import app.l2nx.engine.mail.command.OpenReceivedMail;
import app.l2nx.engine.mail.command.OpenSentMail;
import app.l2nx.engine.mail.command.ReceiveAttachments;
import app.l2nx.engine.mail.command.ReturnMail;
import app.l2nx.engine.mail.command.SendMail;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.network.protocol.p267.P267MailNumbers;
import app.l2nx.logging.RateLimitedLog;
import app.l2nx.protocol.codec.PacketDecodeException;
import app.l2nx.protocol.game.p267.clientpackets.CExCancelSendPost;
import app.l2nx.protocol.game.p267.clientpackets.CExDeleteReceivedPost;
import app.l2nx.protocol.game.p267.clientpackets.CExDeleteSentPost;
import app.l2nx.protocol.game.p267.clientpackets.CExReceivePost;
import app.l2nx.protocol.game.p267.clientpackets.CExRejectPost;
import app.l2nx.protocol.game.p267.clientpackets.CExRequestPostItemList;
import app.l2nx.protocol.game.p267.clientpackets.CExRequestReceivedPost;
import app.l2nx.protocol.game.p267.clientpackets.CExRequestReceivedPostList;
import app.l2nx.protocol.game.p267.clientpackets.CExRequestSentPost;
import app.l2nx.protocol.game.p267.clientpackets.CExRequestSentPostList;
import app.l2nx.protocol.game.p267.clientpackets.CExSendPost;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;

/**
 * The client names a mail by the session-local number the mappers gave it; a number this session never gave is a
 * malformed request and is dropped as a decode error, except in a delete, which skips unknown numbers.
 */
@Slf4j
public final class MailDecoders {
    private static final RateLimitedLog RATE = RateLimitedLog.everyTenSeconds();

    private MailDecoders() {}

    public static Object postItemList(ByteBuf frame, GameConnection connection) {
        CExRequestPostItemList.decode(frame);
        return new ListMailableItems();
    }

    /**
     * Texts are kept as sent for the handler to answer; a blank body is no body. The amount counts only when the client
     * marked the mail cash on delivery, so a payment request of no adena reaches the handler as 0.
     */
    public static Object sendPost(ByteBuf frame, GameConnection connection) {
        final CExSendPost packet = CExSendPost.decode(frame);
        final List<ItemCount> items = new ArrayList<>(packet.attachments().size());
        for (CExSendPost.Attachment attachment : packet.attachments()) {
            items.add(new ItemCount(attachment.objectId(), attachment.count()));
        }
        final String body = packet.body();
        return SendMail.builder()
                .receiverName(packet.receiverName())
                .subject(packet.subject())
                .body(((body == null) || body.isBlank()) ? null : body)
                .items(items)
                .codAdena(packet.cashOnDelivery() ? packet.codAdena() : null)
                .build();
    }

    public static Object receivedPostList(ByteBuf frame, GameConnection connection) {
        CExRequestReceivedPostList.decode(frame);
        return new ListReceivedMail();
    }

    public static Object deleteReceivedPost(ByteBuf frame, GameConnection connection) {
        return new DeleteReceivedMail(
                mails(connection, CExDeleteReceivedPost.decode(frame).mailIds()));
    }

    public static Object receivedPost(ByteBuf frame, GameConnection connection) {
        return new OpenReceivedMail(
                mail(connection, CExRequestReceivedPost.decode(frame).mailId()));
    }

    public static Object postAttachment(ByteBuf frame, GameConnection connection) {
        return new ReceiveAttachments(
                mail(connection, CExReceivePost.decode(frame).mailId()));
    }

    public static Object rejectPostAttachment(ByteBuf frame, GameConnection connection) {
        return new ReturnMail(mail(connection, CExRejectPost.decode(frame).mailId()));
    }

    public static Object sentPostList(ByteBuf frame, GameConnection connection) {
        CExRequestSentPostList.decode(frame);
        return new ListSentMail();
    }

    public static Object deleteSentPost(ByteBuf frame, GameConnection connection) {
        return new DeleteSentMail(
                mails(connection, CExDeleteSentPost.decode(frame).mailIds()));
    }

    public static Object sentPost(ByteBuf frame, GameConnection connection) {
        return new OpenSentMail(
                mail(connection, CExRequestSentPost.decode(frame).mailId()));
    }

    public static Object cancelPostAttachment(ByteBuf frame, GameConnection connection) {
        return new CancelMail(mail(connection, CExCancelSendPost.decode(frame).mailId()));
    }

    private static List<UUID> mails(GameConnection connection, List<Integer> numbers) {
        final P267MailNumbers table = P267MailNumbers.of(connection);
        final List<UUID> mails = new ArrayList<>(numbers.size());
        for (int number : numbers) {
            final UUID mail = table.mail(number);
            if (mail != null) {
                mails.add(mail);
            }
        }
        final int unknown = numbers.size() - mails.size();
        if ((unknown > 0) && RATE.tryAcquire("mail-delete-unknown-number")) {
            log.debug(
                    "Dropped {} unknown mail numbers of {} from a delete by {}",
                    unknown,
                    numbers.size(),
                    connection.client());
        }
        return mails;
    }

    private static UUID mail(GameConnection connection, int number) {
        final UUID mail = P267MailNumbers.of(connection).mail(number);
        if (mail == null) {
            throw new PacketDecodeException("Unknown mail number " + number);
        }
        return mail;
    }
}
