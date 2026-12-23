/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.client.GameClient;
import io.netty.buffer.ByteBuf;
import io.netty.channel.EventLoop;

/** Sees which level of the death penalty it has. */
final class VictimClient extends GameClient {
    private static final int SKILL_LIST = 0x5F;
    private static final int STATUS_ICONS = 0xF9;
    private static final int PENALTY_SKILL = 5_076;

    private volatile int penaltyIcon = -1;
    private volatile int penaltySkill = -1;

    VictimClient(EventLoop loop, String name) {
        super(loop, name, name, null, 0);
    }

    /** Whether both the icon and the skill are of this level, 0 for none. */
    boolean isShownPenalty(int level) {
        return penaltyIcon == level && penaltySkill == level;
    }

    @Override
    protected void received(int opcode, ByteBuf body) {
        final ByteBuf own = body.slice();
        super.received(opcode, body);
        switch (opcode) {
            case STATUS_ICONS -> {
                own.skipBytes(7 * Integer.BYTES); // charges, weight, chat, danger, weapon, armor, charm of courage
                penaltyIcon = own.readIntLE();
            }
            case SKILL_LIST -> {
                int listed = 0;
                for (int left = own.readIntLE(); left > 0; left--) {
                    own.skipBytes(Integer.BYTES); // passive
                    final int level = own.readIntLE();
                    if (own.readIntLE() == PENALTY_SKILL) {
                        listed = level;
                    }
                    own.skipBytes(2 * Byte.BYTES); // disabled, may be enchanted
                }
                penaltySkill = listed;
            }
            default -> {}
        }
    }
}
