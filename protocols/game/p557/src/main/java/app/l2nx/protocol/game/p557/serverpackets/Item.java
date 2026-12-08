/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.serverpackets;

import app.l2nx.codec.Bodies;
import app.l2nx.codec.PacketDecodeException;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import lombok.Builder;

/**
 * One item as {@link ItemList} and {@link InventoryUpdate} carry it. The mask in front of it is not a field: it is
 * derived from which optional parts are present, so a read item writes back the same bytes.
 *
 * @param slot the inventory window position, 0xFF for an equipped item
 * @param type2 the client's item group: 0 weapon, 1 armour or shield, 2 jewellery, 4 adena, 5 other
 * @param equipped 1 when the item is worn
 * @param bodyPart the paperdoll slot mask of the item, 0 when it is not wearable
 * @param reserved a byte whose meaning is unknown; servers send 0 or 1
 * @param mana remaining mana of a shadow item, -1 when the item has none
 * @param timeSec remaining time of a limited item, -9999 when it has no limit
 * @param augmentation null when the item is not augmented
 * @param attribute null when the item carries no element block
 * @param visualId null when the item has no appearance change
 * @param ensoul null when the item carries no soul crystal block
 * @param reuseDelaySec remaining reuse of the item in seconds, null when the server sends no reuse part
 * @param petEvolve null when the item is not a pet control item with evolve data
 */
@Builder(toBuilder = true)
public record Item(
        int objectId,
        int itemId,
        int slot,
        long count,
        int type2,
        int customType1,
        int equipped,
        long bodyPart,
        int enchantLevel,
        int reserved,
        int mana,
        int timeSec,
        boolean available,
        int locked,
        Augmentation augmentation,
        Attribute attribute,
        Integer visualId,
        Ensoul ensoul,
        Integer reuseDelaySec,
        PetEvolve petEvolve,
        boolean blessed) {
    private static final int AUGMENTATION = 0x01;
    private static final int ATTRIBUTE = 0x02;
    private static final int VISUAL_ID = 0x04;
    private static final int ENSOUL = 0x08;
    private static final int REUSE_DELAY = 0x10;
    private static final int PET_EVOLVE = 0x40;
    private static final int BLESSED = 0x80;
    private static final int KNOWN = AUGMENTATION | ATTRIBUTE | VISUAL_ID | ENSOUL | REUSE_DELAY | PET_EVOLVE | BLESSED;

    static final int MIN_BYTES = 45;

    static Item read(ByteBuf in) {
        final int mask = in.readUnsignedShortLE();
        if ((mask & ~KNOWN) != 0) {
            // The optional parts follow one another without lengths: an unknown bit makes the rest unreadable.
            throw new PacketDecodeException("Item mask 0x" + Integer.toHexString(mask) + " has an unknown part");
        }
        final ItemBuilder item = builder()
                .objectId(in.readIntLE())
                .itemId(in.readIntLE())
                .slot(in.readUnsignedByte())
                .count(in.readLongLE())
                .type2(in.readUnsignedByte())
                .customType1(in.readUnsignedByte())
                .equipped(in.readUnsignedShortLE())
                .bodyPart(in.readLongLE())
                .enchantLevel(in.readUnsignedShortLE())
                .reserved(in.readUnsignedByte())
                .mana(in.readIntLE())
                .timeSec(in.readIntLE())
                .available(in.readBoolean())
                .locked(in.readUnsignedShortLE());
        if ((mask & AUGMENTATION) != 0) {
            item.augmentation(new Augmentation(in.readIntLE(), in.readIntLE(), in.readIntLE()));
        }
        if ((mask & ATTRIBUTE) != 0) {
            item.attribute(Attribute.read(in));
        }
        if ((mask & VISUAL_ID) != 0) {
            item.visualId(in.readIntLE());
        }
        if ((mask & ENSOUL) != 0) {
            item.ensoul(new Ensoul(options(in), options(in)));
        }
        if ((mask & REUSE_DELAY) != 0) {
            item.reuseDelaySec(in.readIntLE());
        }
        if ((mask & PET_EVOLVE) != 0) {
            item.petEvolve(new PetEvolve(
                    in.readIntLE(), in.readIntLE(), in.readIntLE(), in.readIntLE(), in.readIntLE(), in.readLongLE()));
        }
        return item.blessed(((mask & BLESSED) != 0) && (in.readUnsignedByte() != 0))
                .build();
    }

    private static List<Integer> options(ByteBuf in) {
        final int count = Bodies.count(in.readUnsignedByte(), in, Integer.BYTES);
        final List<Integer> options = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            options.add(in.readIntLE());
        }
        return options;
    }

    void write(ByteBuf out) {
        out.writeShortLE(mask());
        out.writeIntLE(objectId);
        out.writeIntLE(itemId);
        out.writeByte(slot);
        out.writeLongLE(count);
        out.writeByte(type2);
        out.writeByte(customType1);
        out.writeShortLE(equipped);
        out.writeLongLE(bodyPart);
        out.writeShortLE(enchantLevel);
        out.writeByte(reserved);
        out.writeIntLE(mana);
        out.writeIntLE(timeSec);
        out.writeBoolean(available);
        out.writeShortLE(locked);
        if (augmentation != null) {
            out.writeIntLE(augmentation.option1Id());
            out.writeIntLE(augmentation.option2Id());
            out.writeIntLE(augmentation.option3Id());
        }
        if (attribute != null) {
            attribute.write(out);
        }
        if (visualId != null) {
            out.writeIntLE(visualId);
        }
        if (ensoul != null) {
            writeOptions(out, ensoul.regular());
            writeOptions(out, ensoul.special());
        }
        if (reuseDelaySec != null) {
            out.writeIntLE(reuseDelaySec);
        }
        if (petEvolve != null) {
            out.writeIntLE(petEvolve.evolve());
            out.writeIntLE(petEvolve.nameId());
            out.writeIntLE(petEvolve.skillId());
            out.writeIntLE(petEvolve.skillLevel());
            out.writeIntLE(petEvolve.petId());
            out.writeLongLE(petEvolve.exp());
        }
        if (blessed) {
            out.writeByte(1);
        }
    }

    private int mask() {
        return ((augmentation != null) ? AUGMENTATION : 0)
                | ((attribute != null) ? ATTRIBUTE : 0)
                | ((visualId != null) ? VISUAL_ID : 0)
                | ((ensoul != null) ? ENSOUL : 0)
                | ((reuseDelaySec != null) ? REUSE_DELAY : 0)
                | ((petEvolve != null) ? PET_EVOLVE : 0)
                | (blessed ? BLESSED : 0);
    }

    private static void writeOptions(ByteBuf out, List<Integer> options) {
        out.writeByte(options.size());
        options.forEach(out::writeIntLE);
    }

    /** @param option2Id 0 when the item has one option */
    public record Augmentation(int option1Id, int option2Id, int option3Id) {}

    /**
     * @param attackType the attack element, -2 when the item has none
     * @param defences fire, water, wind, earth, holy, dark
     */
    @Builder(toBuilder = true)
    public record Attribute(int attackType, int attackPower, List<Integer> defences) {
        private static final int DEFENCES = 6;

        public Attribute {
            defences = List.copyOf(Objects.requireNonNull(defences, "defences"));
            if (defences.size() != DEFENCES) {
                throw new IllegalArgumentException(DEFENCES + " defences, not " + defences.size());
            }
        }

        static Attribute read(ByteBuf in) {
            final int attackType = in.readShortLE();
            final int attackPower = in.readShortLE();
            final List<Integer> defences = new ArrayList<>(DEFENCES);
            for (int i = 0; i < DEFENCES; i++) {
                defences.add((int) in.readShortLE());
            }
            return new Attribute(attackType, attackPower, defences);
        }

        void write(ByteBuf out) {
            out.writeShortLE(attackType);
            out.writeShortLE(attackPower);
            defences.forEach(out::writeShortLE);
        }
    }

    public record Ensoul(List<Integer> regular, List<Integer> special) {
        public Ensoul {
            regular = List.copyOf(Objects.requireNonNull(regular, "regular"));
            special = List.copyOf(Objects.requireNonNull(special, "special"));
            if ((regular.size() > 0xFF) || (special.size() > 0xFF)) {
                throw new IllegalArgumentException("Soul crystal options overflow their count byte");
            }
        }
    }

    public record PetEvolve(int evolve, int nameId, int skillId, int skillLevel, int petId, long exp) {}
}
