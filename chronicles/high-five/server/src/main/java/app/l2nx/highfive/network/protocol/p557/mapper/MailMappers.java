/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.perViewer;
import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.engine.mail.AttachmentState;
import app.l2nx.engine.mail.MailType;
import app.l2nx.engine.mail.view.AttachmentSnapshot;
import app.l2nx.engine.mail.view.MailArrived;
import app.l2nx.engine.mail.view.MailBox;
import app.l2nx.engine.mail.view.MailChange;
import app.l2nx.engine.mail.view.MailChangeType;
import app.l2nx.engine.mail.view.MailDone;
import app.l2nx.engine.mail.view.MailRefused;
import app.l2nx.engine.mail.view.MailSent;
import app.l2nx.engine.mail.view.MailStateChanged;
import app.l2nx.engine.mail.view.MailSummary;
import app.l2nx.engine.mail.view.MailView;
import app.l2nx.engine.mail.view.MailableItems;
import app.l2nx.engine.mail.view.ReceivedMailList;
import app.l2nx.engine.mail.view.ReceivedMailOpened;
import app.l2nx.engine.mail.view.SentMailList;
import app.l2nx.engine.mail.view.SentMailOpened;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.ItemViews;
import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.mail.MailMessages;
import app.l2nx.highfive.network.protocol.mail.MailNumbers;
import app.l2nx.highfive.network.protocol.mail.MailSubjects;
import app.l2nx.protocol.codec.Frames;
import app.l2nx.protocol.game.p557.serverpackets.Item;
import app.l2nx.protocol.game.p557.serverpackets.PostState;
import app.l2nx.protocol.game.p557.serverpackets.SExChangePostState;
import app.l2nx.protocol.game.p557.serverpackets.SExReplyReceivedPost;
import app.l2nx.protocol.game.p557.serverpackets.SExReplyWritePost;
import app.l2nx.protocol.game.p557.serverpackets.SExShowSentPostList;
import app.l2nx.protocol.game.p557.serverpackets.SItemlist;
import app.l2nx.protocol.game.p557.wire.SExNoticePostArrived;
import app.l2nx.protocol.game.p557.wire.SExReplyPostItemList;
import app.l2nx.protocol.game.p557.wire.SExReplySentPost;
import app.l2nx.protocol.game.p557.wire.SExShowReceivedPostList;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
final class MailMappers implements P557Table {
    private static final int LIST_SIZE_HINT = 4_096;
    private static final int MAIL_SIZE_HINT = 1_536;
    // The frame opens with its length, the extended opcode, the server time and the mail count; the received list ends
    // with two more numbers.
    private static final int LIST_BUDGET = Frames.MAX_LENGTH - (Frames.HEADER + 3 + (4 * Integer.BYTES));
    private static final int SENT_LIST_MAIL_BYTES = 7 * Integer.BYTES;

    private final MessageShownMapper messages;
    private final P557Items items;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(MailArrived.class, event -> new SExNoticePostArrived(event.fresh())),
                shared(MailSent.class, _ -> new SExReplyWritePost(true)),
                perViewer(MailDone.class, (event, viewer) -> messages.map(MailMessages.of(event), viewer)),
                perViewer(MailRefused.class, (event, viewer) -> messages.map(MailMessages.of(event), viewer)),
                perViewer(MailStateChanged.class, MailMappers::stateChanged),
                perViewer(MailableItems.class, this::mailable).sizeHint(LIST_SIZE_HINT),
                perViewer(ReceivedMailList.class, MailMappers::received).sizeHint(LIST_SIZE_HINT),
                perViewer(SentMailList.class, MailMappers::sent).sizeHint(LIST_SIZE_HINT),
                perViewer(ReceivedMailOpened.class, this::receivedOpened).sizeHint(MAIL_SIZE_HINT),
                perViewer(SentMailOpened.class, this::sentOpened).sizeHint(MAIL_SIZE_HINT));
    }

    /** Tells nothing when the client was shown none of the mails. */
    private static List<Object> stateChanged(MailStateChanged event, GameClient viewer) {
        final MailNumbers numbers = MailNumbers.of(viewer);
        final List<SExChangePostState.Change> changes =
                new ArrayList<>(event.changes().size());
        for (MailChange change : event.changes()) {
            final int number = numbers.known(change.mailId());
            if (number != MailNumbers.NO_NUMBER) {
                changes.add(new SExChangePostState.Change(number, state(change.type())));
            }
        }
        return changes.isEmpty()
                ? List.of()
                : List.of(new SExChangePostState(event.box() == MailBox.RECEIVED, changes));
    }

    private static PostState state(MailChangeType type) {
        return switch (type) {
            case DELETED -> PostState.DELETED;
            case READ -> PostState.READ;
            case ATTACHMENTS_TAKEN -> PostState.ATTACHMENTS_TAKEN;
        };
    }

    /** Tells nothing when the player has left the world meanwhile. */
    private List<Object> mailable(MailableItems event, GameClient viewer) {
        final Player player = viewer.getPlayer();
        if (player == null) {
            return List.of();
        }
        final List<Item> mailable = event.itemHandles().stream()
                .map(player.getInventory()::getItemByObjectId)
                .filter(Objects::nonNull)
                .map(item -> items.item(ItemViews.of(item)))
                .toList();
        return List.of(
                new SExReplyPostItemList.Header(mailable.size()),
                new SExReplyPostItemList.Page(new SItemlist.Page(mailable.size(), mailable)));
    }

    private static SExShowReceivedPostList received(ReceivedMailList event, GameClient viewer) {
        final List<MailSummary> mails = event.mails();
        final int[] numbers = numbers(MailBox.RECEIVED, mails, viewer);
        final int subjectChars = MailSubjects.chars(mails, SExShowReceivedPostList.Mail.BYTES, LIST_BUDGET);
        return new SExShowReceivedPostList(
                now(),
                IntStream.range(0, numbers.length)
                        .mapToObj(i -> received(numbers[i], mails.get(i), subjectChars))
                        .toList());
    }

    private static SExShowReceivedPostList.Mail received(int number, MailSummary mail, int subjectChars) {
        return SExShowReceivedPostList.Mail.builder()
                .senderType(senderType(mail.type()))
                .mailId(number)
                .subject(MailSubjects.cut(mail.subject(), subjectChars))
                .senderName(mail.counterpartName())
                .codPending(mail.codPending())
                .expiresAt((int) mail.expiresAt().getEpochSecond())
                .unread(mail.unread())
                .withItems(mail.attachmentsTakeable())
                .returned(mail.returned())
                .build();
    }

    private static SExShowSentPostList sent(SentMailList event, GameClient viewer) {
        final List<MailSummary> mails = event.mails();
        final int[] numbers = numbers(MailBox.SENT, mails, viewer);
        final int subjectChars = MailSubjects.chars(mails, SENT_LIST_MAIL_BYTES, LIST_BUDGET);
        return new SExShowSentPostList(
                now(),
                IntStream.range(0, numbers.length)
                        .mapToObj(i -> sent(numbers[i], mails.get(i), subjectChars))
                        .toList());
    }

    private static SExShowSentPostList.Mail sent(int number, MailSummary mail, int subjectChars) {
        return SExShowSentPostList.Mail.builder()
                .mailId(number)
                .subject(MailSubjects.cut(mail.subject(), subjectChars))
                .receiverName(mail.counterpartName())
                .codPending(mail.codPending())
                .expiresAt((int) mail.expiresAt().getEpochSecond())
                .unread(mail.unread())
                .withItems(mail.attachmentsTakeable())
                .build();
    }

    private static int[] numbers(MailBox box, List<MailSummary> mails, GameClient viewer) {
        return MailNumbers.of(viewer)
                .show(box, mails.stream().map(MailSummary::mailId).toList());
    }

    private SExReplyReceivedPost receivedOpened(ReceivedMailOpened event, GameClient viewer) {
        final MailView mail = event.mail();
        return SExReplyReceivedPost.builder()
                .senderType(senderType(mail.type()))
                .mailId(MailNumbers.of(viewer).number(MailBox.RECEIVED, mail.mailId()))
                .codPending(mail.codAdenaPending() != null)
                .senderName(mail.senderName())
                .subject(mail.subject())
                .body(mail.body())
                .attachments(attachments(mail))
                .codAdena(codAdena(mail))
                .withItems(mail.attachments() == AttachmentState.ATTACHED)
                .returned(mail.returned())
                .build();
    }

    private SExReplySentPost sentOpened(SentMailOpened event, GameClient viewer) {
        final MailView mail = event.mail();
        return SExReplySentPost.builder()
                .mailId(MailNumbers.of(viewer).number(MailBox.SENT, mail.mailId()))
                .codPending(mail.codAdenaPending() != null)
                .receiverName(mail.receiverName())
                .subject(mail.subject())
                .body(mail.body())
                .attachments(attachments(mail))
                .codAdena(codAdena(mail))
                .withItems(mail.attachments() == AttachmentState.ATTACHED)
                .returned(mail.returned())
                .build();
    }

    private static long codAdena(MailView mail) {
        return (mail.codAdenaPending() == null) ? 0 : mail.codAdenaPending();
    }

    private List<Item> attachments(MailView mail) {
        return mail.snapshots().stream()
                .map(snapshot -> items.item(attachment(snapshot)))
                .toList();
    }

    /** The item may be gone, so its handle is the slot of the attachment, counted from 1. */
    private static ItemView attachment(AttachmentSnapshot snapshot) {
        return ItemView.builder()
                .handle(snapshot.slot() + 1)
                .itemTemplateId(snapshot.itemTemplateId())
                .slot(snapshot.slot())
                .count(snapshot.count())
                .enchantLevel(snapshot.enchantLevel())
                .customType1(snapshot.customType1())
                .customType2(snapshot.customType2())
                .manaLeft(snapshot.manaLeft())
                .expiresAt(snapshot.itemExpiresAt())
                .augmentation(snapshot.augmentation())
                .elements(snapshot.elements())
                .enchantOptions(snapshot.enchantOptions())
                .build();
    }

    private static int senderType(MailType type) {
        return switch (type) {
            case PLAYER -> 0;
            case SYSTEM -> 1;
            case BIRTHDAY -> 3;
        };
    }

    private static int now() {
        return (int) (ClockBridge.wallMillis() / 1_000);
    }
}
