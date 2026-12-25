/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.engine.mail.AttachmentState;
import app.l2nx.engine.mail.MailAction;
import app.l2nx.engine.mail.MailRefusal;
import app.l2nx.engine.mail.MailType;
import app.l2nx.engine.mail.view.AttachmentSnapshot;
import app.l2nx.engine.mail.view.MailArrived;
import app.l2nx.engine.mail.view.MailBox;
import app.l2nx.engine.mail.view.MailChangeType;
import app.l2nx.engine.mail.view.MailDone;
import app.l2nx.engine.mail.view.MailNotice;
import app.l2nx.engine.mail.view.MailRefused;
import app.l2nx.engine.mail.view.MailStateChanged;
import app.l2nx.engine.mail.view.MailSummary;
import app.l2nx.engine.mail.view.MailView;
import app.l2nx.engine.mail.view.MailableItems;
import app.l2nx.engine.mail.view.ReceivedMailList;
import app.l2nx.engine.mail.view.ReceivedMailOpened;
import app.l2nx.engine.mail.view.SentMailList;
import app.l2nx.engine.mail.view.SentMailOpened;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.EmptyDatapackExtension;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.network.protocol.Rows;
import app.l2nx.highfive.network.protocol.mail.MailNumbers;
import app.l2nx.highfive.network.protocol.text.ServerTexts;
import app.l2nx.protocol.codec.Frames;
import app.l2nx.protocol.game.p557.serverpackets.PostState;
import app.l2nx.protocol.game.p557.serverpackets.SExChangePostState;
import app.l2nx.protocol.game.p557.serverpackets.SExReplyReceivedPost;
import app.l2nx.protocol.game.p557.serverpackets.SExShowSentPostList;
import app.l2nx.protocol.game.p557.serverpackets.SSystemMsg;
import app.l2nx.protocol.game.p557.serverpackets.SystemMessageParam;
import app.l2nx.protocol.game.p557.wire.SExNoticePostArrived;
import app.l2nx.protocol.game.p557.wire.SExReplyPostItemList;
import app.l2nx.protocol.game.p557.wire.SExReplySentPost;
import app.l2nx.protocol.game.p557.wire.SExShowReceivedPostList;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith({ClockBridgeExtension.class, EmptyDatapackExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
class MailMappersTest {
    private static final UUID FIRST = UUID.fromString("018f0000-0000-7000-8000-000000000001");
    private static final UUID SECOND = UUID.fromString("018f0000-0000-7000-8000-000000000002");
    private static final MailSummary SUMMARY = MailSummary.builder()
            .mailId(FIRST)
            .type(MailType.PLAYER)
            .counterpartName("Bob")
            .subject("Hi")
            .expiresAt(Instant.ofEpochSecond(1_700_000_000))
            .unread(true)
            .attachmentsTakeable(true)
            .build();
    private static final MailView VIEW = MailView.builder()
            .mailId(FIRST)
            .type(MailType.PLAYER)
            .senderName("Bob")
            .receiverName("Alice")
            .subject("Hi")
            .codAdenaPending(500L)
            .attachments(AttachmentState.ATTACHED)
            .snapshots(List.of(AttachmentSnapshot.builder()
                    .slot(2)
                    .itemTemplateId(57)
                    .count(3)
                    .enchantOptions(List.of())
                    .build()))
            .build();

    private final EmbeddedChannel channel = new EmbeddedChannel();
    private final GameClient viewer = mock(GameClient.class);
    private final ServerTexts texts = mock(ServerTexts.class);
    private final MailMappers mappers =
            new MailMappers(new MessageShownMapper(mock(SkillData.class), texts), new P557Items(mock(ItemData.class)));

    @BeforeEach
    void bindViewer() {
        final GameConnection connection = mock(GameConnection.class);
        when(connection.channel()).thenReturn(channel);
        when(viewer.connection()).thenReturn(connection);
    }

    @AfterEach
    void close() {
        channel.finishAndReleaseAll();
    }

    @Test
    void arrived_shouldAnimateOnlyAFreshArrival() {
        assertThat(packet(new MailArrived(false))).isEqualTo(new SExNoticePostArrived(false));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"PLAYER, 0", "SYSTEM, 1", "BIRTHDAY, 3"})
    void receivedList_shouldTellWhoSentTheMail(MailType type, int expected) {
        final var list = (SExShowReceivedPostList) packet(
                new ReceivedMailList(List.of(SUMMARY.toBuilder().type(type).build())));

        assertThat(list.mails())
                .containsExactly(SExShowReceivedPostList.Mail.builder()
                        .senderType(expected)
                        .mailId(1)
                        .subject("Hi")
                        .senderName("Bob")
                        .expiresAt(1_700_000_000)
                        .unread(true)
                        .withItems(true)
                        .build());
    }

    @Test
    void sentList_shouldNameTheReceiver() {
        final var list = (SExShowSentPostList) packet(new SentMailList(List.of(SUMMARY)));

        assertThat(list.mails())
                .containsExactly(SExShowSentPostList.Mail.builder()
                        .mailId(1)
                        .subject("Hi")
                        .receiverName("Bob")
                        .expiresAt(1_700_000_000)
                        .unread(true)
                        .withItems(true)
                        .build());
    }

    @Test
    void lists_shouldFitOneFrame_whenAFullBoxHasTheLongestSubjects() {
        final List<MailSummary> full = IntStream.range(0, 240)
                .mapToObj(i -> SUMMARY.toBuilder()
                        .mailId(new UUID(1, i))
                        .subject("x".repeat(128))
                        .build())
                .toList();
        final ByteBuf received = Unpooled.buffer();
        final ByteBuf sent = Unpooled.buffer();

        ((SExShowReceivedPostList) packet(new ReceivedMailList(full))).write(received);
        ((SExShowSentPostList) packet(new SentMailList(full))).write(sent);

        assertThat(received.readableBytes()).isLessThanOrEqualTo(Frames.MAX_LENGTH - Frames.HEADER);
        assertThat(sent.readableBytes()).isLessThanOrEqualTo(Frames.MAX_LENGTH - Frames.HEADER);
    }

    @Test
    void receivedMail_shouldShowTheAttachmentsBySlot_andThePaymentToMake() {
        final var mail = (SExReplyReceivedPost) packet(new ReceivedMailOpened(VIEW));

        assertThat(mail.mailId()).isEqualTo(1);
        assertThat(mail.senderName()).isEqualTo("Bob");
        assertThat(mail.codPending()).isTrue();
        assertThat(mail.codAdena()).isEqualTo(500);
        assertThat(mail.withItems()).isTrue();
        assertThat(mail.attachments()).singleElement().satisfies(item -> {
            assertThat(item.objectId()).isEqualTo(3);
            assertThat(item.itemId()).isEqualTo(57);
            assertThat(item.slot()).isEqualTo(2);
            assertThat(item.count()).isEqualTo(3);
        });
    }

    @Test
    void sentMail_shouldStillShowWhatWasSent_whenTheReceiverTookIt() {
        final MailView settled = VIEW.toBuilder()
                .codAdenaPending(null)
                .attachments(AttachmentState.RECEIVED)
                .build();

        final var mail = (SExReplySentPost) packet(new SentMailOpened(settled));

        assertThat(mail.receiverName()).isEqualTo("Alice");
        assertThat(mail.codPending()).isFalse();
        assertThat(mail.codAdena()).isZero();
        assertThat(mail.withItems()).isFalse();
        assertThat(mail.attachments()).hasSize(1);
    }

    @Test
    void stateChanged_shouldNameTheMailsTheClientWasShown() {
        MailNumbers.of(viewer).show(MailBox.RECEIVED, List.of(FIRST));

        assertThat(packet(MailStateChanged.of(MailBox.RECEIVED, FIRST, MailChangeType.READ)))
                .isEqualTo(List.of(
                        new SExChangePostState(true, List.of(new SExChangePostState.Change(1, PostState.READ)))));
        assertThat(packet(MailStateChanged.of(MailBox.RECEIVED, SECOND, MailChangeType.READ)))
                .isEqualTo(List.of());
    }

    @Test
    void mailable_shouldSendNothing_whenThePlayerHasLeft() {
        assertThat(packet(new MailableItems(List.of(7)))).isEqualTo(List.of());
    }

    @Test
    void mailable_shouldListTheItemsStillInTheInventory() {
        final Item item = mock(Item.class);
        when(item.getObjectId()).thenReturn(7);
        when(item.getId()).thenReturn(57);
        when(item.getCount()).thenReturn(3L);
        when(item.getTemplate()).thenReturn(mock(ItemTemplate.class));
        final PlayerInventory inventory = mock(PlayerInventory.class);
        when(inventory.getItemByObjectId(7)).thenReturn(item);
        final Player player = mock(Player.class);
        when(player.getInventory()).thenReturn(inventory);
        when(viewer.getPlayer()).thenReturn(player);

        final List<?> packets = (List<?>) packet(new MailableItems(List.of(7, 8)));

        assertThat(packets).hasSize(2);
        assertThat(packets.getFirst()).isEqualTo(new SExReplyPostItemList.Header(1));
        assertThat(((SExReplyPostItemList.Page) packets.getLast()).page().items())
                .singleElement()
                .satisfies(shown -> {
                    assertThat(shown.objectId()).isEqualTo(7);
                    assertThat(shown.itemId()).isEqualTo(57);
                    assertThat(shown.count()).isEqualTo(3);
                });
    }

    @Test
    void done_shouldNameTheAmountBeforeThePayer() {
        assertThat(packet(new MailDone(MailNotice.COD_PAID, "Bob", 700)))
                .isEqualTo(new SSystemMsg(
                        3025, List.of(new SystemMessageParam.LongNumber(700), new SystemMessageParam.Text("Bob"))));
    }

    @Test
    void refused_shouldNotSpeakOfAPremiumCard_whenThePlayerIsOutsideAPeaceZone() {
        when(texts.text(eq("p557"), startsWith("YOU_CANNOT_RECEIVE_OR_SEND_MAIL"), any(), any()))
                .thenReturn("Only in a peace zone.");

        assertThat(packet(MailRefused.of(MailAction.SEND, MailRefusal.NOT_IN_PEACE_ZONE)))
                .isEqualTo(new SSystemMsg(1983, List.of(new SystemMessageParam.Text("Only in a peace zone."))));
    }

    private Object packet(ViewEvent event) {
        return Rows.packet(mappers.rows(), event, viewer);
    }
}
