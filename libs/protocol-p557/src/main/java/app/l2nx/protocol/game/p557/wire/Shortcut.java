/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.Objects;
import lombok.Builder;

/**
 * One shortcut as both shortcut packets carry it.
 *
 * @param position counted over all pages of 12
 * @param id the object id of an item, otherwise the id of the skill, action or macro
 * @param reuseGroup of an item or a skill, {@link #NO_REUSE_GROUP} for none
 */
@Builder(toBuilder = true)
public record Shortcut(Kind kind, int position, int id, int level, int subLevel, int reuseGroup, boolean ofSummon) {
    public static final int NO_REUSE_GROUP = -1;

    public Shortcut {
        Objects.requireNonNull(kind, "kind");
    }

    /** In the order of the client. */
    public enum Kind {
        NONE,
        ITEM,
        SKILL,
        ACTION,
        MACRO,
        RECIPE,
        BOOKMARK
    }

    void write(ByteBuf out) {
        out.writeIntLE(kind.ordinal());
        out.writeIntLE(position);
        // It is not used by itself.
        out.writeZero(1);
        switch (kind) {
            case NONE -> {}
            case ITEM -> {
                out.writeIntLE(id);
                writeUser(out);
                out.writeIntLE(reuseGroup);
                // The cooldown that runs, the augmentation and what the item looks like.
                out.writeZero(6 * 4);
            }
            case SKILL -> {
                out.writeIntLE(id);
                out.writeShortLE(level);
                out.writeShortLE(subLevel);
                out.writeIntLE(reuseGroup);
                out.writeZero(1);
                writeUser(out);
            }
            case ACTION, MACRO, RECIPE, BOOKMARK -> {
                out.writeIntLE(id);
                writeUser(out);
            }
        }
    }

    private void writeUser(ByteBuf out) {
        out.writeIntLE(ofSummon ? 2 : 1);
    }
}
