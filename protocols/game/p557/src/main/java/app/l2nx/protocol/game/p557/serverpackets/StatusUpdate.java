/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.serverpackets;

import app.l2nx.codec.Bodies;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import lombok.Builder;

/**
 * Changed attributes of a creature. HP and max HP travel as longs, the rest as ints; some servers send HP as an int
 * too, which read tells by every entry being five bytes long. Write sends the long form.
 *
 * @param casterId the creature that caused the change, 0 for none
 */
@Builder(toBuilder = true)
public record StatusUpdate(int objectId, int casterId, boolean visible, List<Attribute> attributes)
        implements GameServerPacket {
    public static final int LEVEL = 0x01;
    public static final int EXP = 0x02;
    public static final int CUR_HP = 0x09;
    public static final int MAX_HP = 0x0A;
    public static final int CUR_MP = 0x0B;
    public static final int MAX_MP = 0x0C;
    public static final int CUR_CP = 0x20;
    public static final int MAX_CP = 0x21;

    private static final int NARROW_ENTRY_BYTES = 1 + 4;
    private static final int MAX_ATTRIBUTES = 0xFF;

    public StatusUpdate {
        attributes = List.copyOf(Objects.requireNonNull(attributes, "attributes"));
        if (attributes.size() > MAX_ATTRIBUTES) {
            throw new IllegalArgumentException(attributes.size() + " attributes overflow the count byte");
        }
    }

    public static StatusUpdate read(ByteBuf body) {
        return Bodies.parse("StatusUpdate", body, in -> {
            final StatusUpdateBuilder packet = StatusUpdate.builder()
                    .objectId(in.readIntLE())
                    .casterId(in.readIntLE())
                    .visible(in.readByte() != 0);
            final int count = Bodies.count(in.readUnsignedByte(), in, NARROW_ENTRY_BYTES);
            final boolean narrow = in.readableBytes() == (count * NARROW_ENTRY_BYTES);
            final List<Attribute> attributes = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                final int id = in.readUnsignedByte();
                final long value = (!narrow && isLong(id)) ? in.readLongLE() : in.readIntLE();
                attributes.add(new Attribute(id, value));
            }
            return packet.attributes(attributes).build();
        });
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(GameServerOpcode.STATUS_UPDATE.opcode());
        out.writeIntLE(objectId);
        out.writeIntLE(casterId);
        out.writeByte(visible ? 1 : 0);
        out.writeByte(attributes.size());
        for (Attribute attribute : attributes) {
            out.writeByte(attribute.id());
            if (isLong(attribute.id())) {
                out.writeLongLE(attribute.value());
            } else {
                out.writeIntLE((int) attribute.value());
            }
        }
    }

    private static boolean isLong(int id) {
        return (id == CUR_HP) || (id == MAX_HP);
    }

    @Builder(toBuilder = true)
    public record Attribute(int id, long value) {
        public Attribute {
            if ((id < 0) || (id > 0xFF)) {
                throw new IllegalArgumentException("Attribute id " + id + " overflows its byte");
            }
            if (!isLong(id) && (value != (int) value)) {
                throw new IllegalArgumentException("Attribute " + id + " value " + value + " overflows its int field");
            }
        }
    }
}
