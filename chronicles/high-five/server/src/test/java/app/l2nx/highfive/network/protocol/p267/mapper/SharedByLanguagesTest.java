/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.NpcLine;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.view.NpcSpoke;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SystemMessage;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** What the client says in its own words is one frame for a crowd, whatever languages its players read. */
class SharedByLanguagesTest {
    private final GameClient russian = client("ru");
    private final GameClient spanish = client("es");

    static Stream<ViewEvent> events() {
        return Stream.of(
                MessageShown.of(MessageKey.WELCOME_TO_THE_WORLD_OF_LINEAGE_II),
                NpcSpoke.builder()
                        .type(ChatType.NPC_GENERAL)
                        .line(NpcLine.localized(NpcStringId.HELLO_I_AM_S1_YOU_ARE_S2_RIGHT_HEHEHE, "A", "B"))
                        .build(),
                ScreenLineShown.of("A", Duration.ofSeconds(1)));
    }

    @ParameterizedTest
    @MethodSource("events")
    void frameVariant_shouldBeTheSame_forEveryLanguage(ViewEvent event) {
        final P267Mappers mappers = new P267Mappers(
                List.of(
                        new MessageShownMapper(mock(NpcData.class), mock(SkillData.class), mock(ItemData.class)),
                        new NpcSpokeMapper()),
                List.of(new ChatMappers(null)));

        assertThat(mappers.frameVariant(event, russian)).isNotNull().isEqualTo(mappers.frameVariant(event, spanish));
    }

    @Test
    void sendToAll_shouldGiveOneFrame_forEveryLanguage() {
        final List<ByteBuf> frames = new ArrayList<>();
        new SystemMessage(SystemMessageId.S1_2)
                .sendToAll(List.of(receiver(russian, frames), receiver(spanish, frames)));

        assertThat(frames).hasSize(2);
        assertThat(frames.getFirst().memoryAddress()).isEqualTo(frames.getLast().memoryAddress());
        frames.forEach(ByteBuf::release);
    }

    private static WorldObject receiver(GameClient client, List<ByteBuf> into) {
        final WorldObject receiver = mock(WorldObject.class);
        doAnswer(call ->
                        into.add(call.<ServerPacket>getArgument(0).serialize(client, UnpooledByteBufAllocator.DEFAULT)))
                .when(receiver)
                .sendPacket(any(ServerPacket.class));
        return receiver;
    }

    private static GameClient client(String language) {
        final GameClient client = mock(GameClient.class);
        when(client.language()).thenReturn(language);
        return client;
    }
}
