/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.client.HeldItem;
import app.l2nx.load.app.integration.crash.model.HeldSupplies;
import io.netty.channel.EventLoop;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.concurrent.TimeUnit;

/** A character that uses its things up: stones on its armour, weapons for their crystals, boxes and potions. */
final class SupplyClient extends DialogClient<HeldSupplies> {
    static final String NAME = "crashsupplies";

    private static final int USE_ITEM = 0x19;
    private static final int CRYSTALLIZE = 0x2F;
    private static final int EXTENDED_REQUEST = 0xD0;
    private static final int ENCHANT_ATTRIBUTE = 0x35;
    /** The server takes one crystallizing a second, and a potion waits for the one before. */
    private static final long PAUSE_NANOS = TimeUnit.SECONDS.toNanos(1);

    private final SplittableRandom random;
    private Deed deed;
    private long doneAt = System.nanoTime() - PAUSE_NANOS;

    private record Deed(Runnable packets, HeldSupplies after) {}

    SupplyClient(EventLoop loop, SplittableRandom random) {
        super(loop, NAME);
        this.random = random;
    }

    @Override
    protected boolean hasMoreToDo() {
        return false;
    }

    @Override
    protected void beginTheNext() {
        if (System.nanoTime() - doneAt < PAUSE_NANOS) {
            return;
        }
        final HeldSupplies has = has();
        final List<Deed> choice = new ArrayList<>();
        if (has.stones() > 0) {
            choice.add(new Deed(
                    this::enchant, has.toBuilder().stones(has.stones() - 1).build()));
        }
        if (has.weapons() > 0) {
            choice.add(new Deed(
                    () -> crystallize(objectId(SupplyLaws.WEAPON)),
                    has.toBuilder()
                            .weapons(has.weapons() - 1)
                            .crystals(has.crystals() + SupplyLaws.CRYSTALS_OF_A_WEAPON)
                            .build()));
        }
        if (has.boxes() > 0) {
            choice.add(new Deed(
                    () -> use(objectId(SupplyLaws.BOX)),
                    has.toBuilder()
                            .boxes(has.boxes() - 1)
                            .contents(has.contents() + SupplyLaws.CONTENTS_OF_A_BOX)
                            .build()));
        }
        if (has.potions() > 0) {
            choice.add(new Deed(
                    () -> use(objectId(SupplyLaws.POTION)),
                    has.toBuilder().potions(has.potions() - 1).build()));
        }
        if (!choice.isEmpty()) {
            deed = choice.get(random.nextInt(choice.size()));
            askAtOnce(deed.packets(), deed.after());
        }
    }

    /** One armour after the other, each up to its limit. */
    private void enchant() {
        final int used = (int) (SupplyLaws.STONES - has().stones());
        final int armour = SupplyLaws.ARMOURS.get(used / SupplyLaws.STONES_OF_AN_ARMOUR);
        use(objectId(SupplyLaws.STONE));
        write(out ->
                out.writeByte(EXTENDED_REQUEST).writeShortLE(ENCHANT_ATTRIBUTE).writeIntLE(objectId(armour)));
    }

    private void use(int objectId) {
        write(out -> out.writeByte(USE_ITEM).writeIntLE(objectId).writeIntLE(0));
    }

    private void crystallize(int objectId) {
        write(out -> out.writeByte(CRYSTALLIZE).writeIntLE(objectId).writeLongLE(1));
    }

    private int objectId(int templateId) {
        return bag().values().stream()
                .filter(item -> item.templateId() == templateId)
                .mapToInt(HeldItem::objectId)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(NAME + " has no item " + templateId));
    }

    @Override
    protected void atTheLastPage() {}

    /** No message tells of the deed as such, but each changes something in the bag. */
    @Override
    protected void waitsForAnAnswer() {
        if (deed.after().equals(inTheBag())) {
            agreed();
            doneAt = System.nanoTime();
        }
    }

    private HeldSupplies inTheBag() {
        return HeldSupplies.builder()
                .stones(count(SupplyLaws.STONE))
                .weapons(count(SupplyLaws.WEAPON))
                .crystals(count(SupplyLaws.CRYSTAL))
                .boxes(count(SupplyLaws.BOX))
                .contents(count(SupplyLaws.CONTENT))
                .potions(count(SupplyLaws.POTION))
                .build();
    }

    @Override
    protected String deed() {
        return deed == null ? "nothing" : "the way to " + deed.after();
    }
}
