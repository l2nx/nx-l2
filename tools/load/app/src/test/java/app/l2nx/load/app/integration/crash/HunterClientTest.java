/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import static org.assertj.core.api.Assertions.assertThat;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.DefaultEventLoop;
import org.junit.jupiter.api.Test;

class HunterClientTest {
    private static final int NPC_INFO = 0x0C;
    private static final int SINGER_OF_THE_SHOW = 32_432;

    @Test
    void monsters_shouldBeThoseOfTheHunt_whoeverElseComesIntoSight() {
        final HunterClient hunter = new HunterClient(new DefaultEventLoop(), LootScenes.HUNTER);

        hunter.received(NPC_INFO, npc(1, SINGER_OF_THE_SHOW));
        hunter.received(NPC_INFO, npc(2, LootScenes.MONSTER));

        assertThat(hunter.monsters()).containsExactly(2);
    }

    private static ByteBuf npc(int objectId, int template) {
        return Unpooled.buffer()
                .writeIntLE(objectId)
                .writeIntLE(1_000_000 + template)
                .writeIntLE(0)
                .writeIntLE(-56_700)
                .writeIntLE(-56_889)
                .writeIntLE(-2_032)
                .writeZero(64);
    }
}
