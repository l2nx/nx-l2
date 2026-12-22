/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.BlockList;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SystemMessage;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.FloodProtectors;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import it.unimi.dsi.fastutil.ints.IntLinkedOpenHashSet;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

// A real Player needs the static data and the database; the mock runs the real friend and ignore lists on the
// collections installed here.
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class RequestBlockTest {
    private static final int BLOCK = 0;
    private static final int UNBLOCK = 1;
    private static final int OWNER = 268_400_000;
    private static final int BOB = 268_400_001;

    private final Player player = mock(Player.class, CALLS_REAL_METHODS);
    private final GameClient client = mock(GameClient.class);
    private final CharInfoTable names = mock(CharInfoTable.class);
    private MockedStatic<CharInfoTable> namesInstance;

    @BeforeEach
    void setUp() {
        install("friendList", new IntLinkedOpenHashSet());
        install("blockList", new BlockList(player));
        doReturn(OWNER).when(player).getObjectId();
        doReturn(null).when(player).getName();
        when(client.getPlayer()).thenReturn(player);
        final FloodProtectors floodProtectors = mock(FloodProtectors.class);
        when(floodProtectors.admits(any())).thenReturn(true);
        when(client.getFloodProtectors()).thenReturn(floodProtectors);

        namesInstance = mockStatic(CharInfoTable.class);
        namesInstance.when(CharInfoTable::getInstance).thenReturn(names);
        when(names.getNameById(anyInt())).thenAnswer(invocation -> "Player" + invocation.getArgument(0));
    }

    @AfterEach
    void tearDown() {
        namesInstance.close();
    }

    @Test
    void run_shouldBlockTheNamedCharacter() {
        named(BOB, 0);

        WorldLoopExtension.runInPass(() -> send(BLOCK, "Player" + BOB));

        assertThat(blocked()).containsExactly(BOB);
        assertThat(systemMessages()).containsExactly(SystemMessageId.S1_HAS_BEEN_ADDED_TO_YOUR_IGNORE_LIST);
    }

    @ParameterizedTest(name = "{0} refuses {1}")
    @CsvSource({
        BLOCK + ", an unknown name, Nobody, 0, 0, YOU_HAVE_FAILED_TO_REGISTER_THE_USER_TO_YOUR_IGNORE_LIST",
        BLOCK + ", a GM, Player" + BOB + ", " + BOB + ", 1, YOU_MAY_NOT_IMPOSE_A_BLOCK_ON_A_GM",
        BLOCK + ", the owner, Player" + OWNER + ", " + OWNER + ", 0,",
        UNBLOCK + ", an unknown name, Nobody, 0, 0, YOU_HAVE_FAILED_TO_REGISTER_THE_USER_TO_YOUR_IGNORE_LIST",
        UNBLOCK + ", a GM, Player" + BOB + ", " + BOB + ", 1, YOU_MAY_NOT_IMPOSE_A_BLOCK_ON_A_GM",
        UNBLOCK + ", the owner, Player" + OWNER + ", " + OWNER + ", 0,"
    })
    void run_shouldRefuseTheTarget(
            int type, String target, String name, int targetId, int accessLevel, SystemMessageId expected) {
        named(targetId, accessLevel);
        WorldLoopExtension.runInPass(() -> player.getBlockList().restore(List.of(BOB, OWNER)));

        WorldLoopExtension.runInPass(() -> send(type, name));

        assertThat(blocked()).containsExactly(BOB);
        assertThat(systemMessages()).containsExactlyElementsOf(expected == null ? List.of() : List.of(expected));
    }

    @Test
    void run_shouldUnblockTheNamedCharacter() {
        named(BOB, 0);
        WorldLoopExtension.runInPass(() -> player.getBlockList().restore(List.of(BOB)));

        WorldLoopExtension.runInPass(() -> send(UNBLOCK, "Player" + BOB));

        assertThat(blocked()).isEmpty();
        assertThat(systemMessages()).containsExactly(SystemMessageId.S1_HAS_BEEN_REMOVED_FROM_YOUR_IGNORE_LIST);
    }

    private void named(int characterId, int accessLevel) {
        when(names.getIdByName("Player" + characterId)).thenReturn(characterId);
        when(names.getAccessLevelById(characterId)).thenReturn(accessLevel);
    }

    private void send(int type, String name) {
        final ByteBuf frame = Unpooled.buffer();
        frame.writeIntLE(type);
        frame.writeCharSequence(name, StandardCharsets.UTF_16LE);
        frame.writeShortLE(0);
        final RequestBlock packet = new RequestBlock();
        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }
        packet.run();
    }

    private List<Integer> blocked() {
        return WorldLoopExtension.callInPass(
                () -> List.copyOf(player.getBlockList().handles()));
    }

    private List<Object> systemMessages() {
        final ArgumentCaptor<ServerPacket> sent = ArgumentCaptor.forClass(ServerPacket.class);
        verify(player, atLeast(0)).sendPacket(sent.capture());
        return sent.getAllValues().stream()
                .filter(SystemMessage.class::isInstance)
                .map(packet -> read(packet, "systemMessageId"))
                .toList();
    }

    private static Object read(Object target, String fieldName) {
        try {
            final Field field = target.getClass().getDeclaredField(fieldName);
            field.setAccessible(true);
            return field.get(target);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private void install(String name, Object value) {
        try {
            final Field field = Player.class.getDeclaredField(name);
            field.setAccessible(true);
            field.set(player, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
