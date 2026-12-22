/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.decoder;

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
import app.l2nx.highfive.network.protocol.mail.MailInput;
import app.l2nx.protocol.game.p557.clientpackets.CExCancelSendPost;
import app.l2nx.protocol.game.p557.clientpackets.CExDeleteReceivedPost;
import app.l2nx.protocol.game.p557.clientpackets.CExDeleteSentPost;
import app.l2nx.protocol.game.p557.clientpackets.CExReceivePost;
import app.l2nx.protocol.game.p557.clientpackets.CExRejectPost;
import app.l2nx.protocol.game.p557.clientpackets.CExRequestReceivedPost;
import app.l2nx.protocol.game.p557.clientpackets.CExSendPost;
import app.l2nx.protocol.game.p557.wire.CExRequestSentPost;
import io.netty.buffer.ByteBuf;

public final class MailDecoders {
    private MailDecoders() {}

    public static Object requestPostItemList(ByteBuf frame, GameConnection connection) {
        return new ListMailableItems();
    }

    /**
     * Texts are kept as sent for the handler to answer. The amount counts only when the client marked the mail cash on
     * delivery, so a payment request of no adena reaches the handler as 0.
     */
    public static Object sendPost(ByteBuf frame, GameConnection connection) {
        final CExSendPost packet = CExSendPost.decode(frame);
        return SendMail.builder()
                .receiverName(packet.receiverName())
                .subject(packet.subject())
                .body(packet.body())
                .items(packet.attachments().stream()
                        .map(attachment -> new ItemCount(attachment.objectId(), attachment.count()))
                        .toList())
                .codAdena(packet.cashOnDelivery() ? packet.codAdena() : null)
                .build();
    }

    public static Object requestReceivedPostList(ByteBuf frame, GameConnection connection) {
        return new ListReceivedMail();
    }

    public static Object deleteReceivedPost(ByteBuf frame, GameConnection connection) {
        return new DeleteReceivedMail(
                MailInput.mails(connection, CExDeleteReceivedPost.decode(frame).mailIds()));
    }

    public static Object requestReceivedPost(ByteBuf frame, GameConnection connection) {
        return new OpenReceivedMail(
                MailInput.mail(connection, CExRequestReceivedPost.decode(frame).mailId()));
    }

    public static Object receivePost(ByteBuf frame, GameConnection connection) {
        return new ReceiveAttachments(
                MailInput.mail(connection, CExReceivePost.decode(frame).mailId()));
    }

    public static Object rejectPost(ByteBuf frame, GameConnection connection) {
        return new ReturnMail(
                MailInput.mail(connection, CExRejectPost.decode(frame).mailId()));
    }

    public static Object requestSentPostList(ByteBuf frame, GameConnection connection) {
        return new ListSentMail();
    }

    public static Object deleteSentPost(ByteBuf frame, GameConnection connection) {
        return new DeleteSentMail(
                MailInput.mails(connection, CExDeleteSentPost.decode(frame).mailIds()));
    }

    public static Object requestSentPost(ByteBuf frame, GameConnection connection) {
        return new OpenSentMail(
                MailInput.mail(connection, CExRequestSentPost.decode(frame).mailId()));
    }

    public static Object cancelSendPost(ByteBuf frame, GameConnection connection) {
        return new CancelMail(
                MailInput.mail(connection, CExCancelSendPost.decode(frame).mailId()));
    }
}
