/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.entity.actor.enums.player.ShortcutType;
import app.l2nx.highfive.entity.actor.holders.player.Macro;
import app.l2nx.highfive.entity.actor.holders.player.MacroList;
import app.l2nx.highfive.entity.actor.holders.player.Shortcut;
import app.l2nx.highfive.entity.actor.holders.player.Shortcuts;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.character.model.CharacterMacro;
import app.l2nx.highfive.repository.character.model.CharacterShortcut;
import app.l2nx.highfive.trade.PrivateStores;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Values the client's own windows never send, and the database would refuse with every save that follows. */
@ExtendWith(WorldLoopExtension.class)
@ResourceLock(WorldLoopExtension.LOCK)
class BadClientValuesTest {
    private static final UUID CHARACTER_ID = new UUID(0, 1);

    private final Player player = mock(Player.class);
    private final GameClient client = mock(GameClient.class);

    @BeforeEach
    void setUp() {
        when(client.getPlayer()).thenReturn(player);
    }

    @Test
    void macro_shouldBeRefused_withoutAName() {
        final ByteBuf frame = Unpooled.buffer().writeIntLE(0);
        List.of("", "heals", "HL").forEach(text -> write(frame, text));

        send(new RequestMakeMacro(), frame.writeByte(1).writeByte(0));

        verify(player, never()).registerMacro(any());
    }

    @Test
    void macro_shouldStoreNoEmptyText() {
        final MacroList macros = new MacroList(player);

        final List<CharacterMacro> actual = WorldLoopExtension.callInPass(() -> {
            macros.registerMacro(new Macro(0, 1, "Buff", "", "", List.of()));
            return macros.rows(CHARACTER_ID);
        });

        assertThat(actual).singleElement().satisfies(row -> {
            assertThat(row.description()).isNull();
            assertThat(row.acronym()).isNull();
            assertThat(row.commands()).isNull();
        });
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, -12, 132, Integer.MIN_VALUE, Integer.MAX_VALUE})
    void shortcut_shouldBeRefused_outsideThePages(int slot) {
        send(
                new RequestShortcutReg(),
                Unpooled.buffer()
                        .writeIntLE(ShortcutType.ACTION.ordinal())
                        .writeIntLE(slot)
                        .writeIntLE(7)
                        .writeIntLE(0)
                        .writeIntLE(1));

        verify(player, never()).registerShortcut(any());
    }

    @Test
    void shortcut_shouldStoreALevel_onlyOfASkillThatHasOne() {
        final Shortcuts shortcuts = new Shortcuts(player);

        final List<CharacterShortcut> actual = WorldLoopExtension.callInPass(() -> {
            shortcuts.registerShortcut(new Shortcut(1, 0, ShortcutType.SKILL, 3, -5, 1));
            shortcuts.registerShortcut(new Shortcut(2, 0, ShortcutType.ACTION, 7, 5, 1));
            return shortcuts.rows(CHARACTER_ID, 0);
        });

        assertThat(actual).hasSize(2).allMatch(row -> row.skillLevel() == null);
    }

    @Test
    void workshop_shouldNotOpen_withANegativePrice() {
        final int maxItemsInPacket = PlayerConfig.MAX_ITEM_IN_PACKET;
        PlayerConfig.MAX_ITEM_IN_PACKET = 10;
        WorldLoopExtension.runInPass(() -> PrivateStores.open(player, PrivateStoreType.BUY_MANAGE));
        try {
            send(
                    new RequestRecipeShopListSet(),
                    Unpooled.buffer().writeIntLE(1).writeIntLE(1).writeLongLE(-1));
        } finally {
            PlayerConfig.MAX_ITEM_IN_PACKET = maxItemsInPacket;
        }

        assertThat(WorldLoopExtension.callInPass(() -> PrivateStores.kindOf(player)))
                .isEqualTo(PrivateStoreType.NONE);
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 1_000})
    void titleColour_shouldBeRefused_whenTheListHasNoSuchOne(int number) {
        final ByteBuf frame = Unpooled.buffer().writeIntLE(number);
        write(frame, "Title");

        send(new RequestChangeNicknameColor(), frame.writeIntLE(1));

        verify(player, never()).getInventory();
    }

    private void send(ClientPacket packet, ByteBuf frame) {
        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }
        WorldLoopExtension.runInPass(packet::run);
    }

    private static void write(ByteBuf frame, String text) {
        frame.writeCharSequence(text, StandardCharsets.UTF_16LE);
        frame.writeShortLE(0);
    }
}
