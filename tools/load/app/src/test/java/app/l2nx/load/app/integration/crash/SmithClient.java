/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.client.HeldItem;
import app.l2nx.load.app.integration.crash.model.SmithBench;
import app.l2nx.load.app.integration.crash.model.Told;
import io.netty.buffer.ByteBuf;
import io.netty.channel.EventLoop;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.concurrent.TimeUnit;

/**
 * Augments weapons beside a blacksmith, takes the augmentations off, and enchants one skill to its first step and back.
 * After each deed the list of its items and that of its skills have to show the same.
 */
final class SmithClient extends TownClient {
    static final String NAME = "crashsmith";
    /** In Giran, within reach of the blacksmith Pushkin. */
    static final String PLACE = "x = 77508, y = 148169, z = -3595";

    private static final int EXTENDED = 0xD0;
    private static final int ENCHANT_SKILL = 0x0F;
    private static final int UNTRAIN_SKILL = 0x33;
    private static final int AUGMENT = 0x41;
    private static final int REMOVE_AUGMENTATION = 0x43;
    /** The skill without its enchant: the route, and no step. */
    private static final int ROUTE = 100;

    private static final int SKILL_LIST = 0x5F;
    private static final int EXTENDED_ANSWER = 0xFE;
    private static final int AUGMENTED = 0x56;
    private static final int AUGMENTATION_REMOVED = 0x58;
    private static final int SKILL_ENCHANTED = 0xA7;

    private static final int PAUSE_MS = 200;
    private static final long PATIENCE_NANOS = TimeUnit.SECONDS.toNanos(10);

    private final SplittableRandom random;
    /** What it began with and what it had after each deed. */
    private final List<Told<SmithBench>> told = new ArrayList<>();

    private SmithBench has;
    /** {@code null} while it looks whether it has what it was told. */
    private Deed asked;

    private Boolean succeeded;
    private int skillLevel;
    private long askedAt;

    SmithClient(EventLoop loop, SplittableRandom random) {
        super(loop, NAME, null, 0);
        this.random = random;
    }

    /** Called on the event loop. */
    void play(SmithBench stored) {
        tell(stored);
        turnLater(this::turn, PAUSE_MS);
    }

    /** Called on the event loop. */
    List<Told<SmithBench>> told() {
        return List.copyOf(told);
    }

    /** Called on the event loop: what may be stored already although the server did not say so any more. */
    List<SmithBench> asked() {
        if (asked == null) {
            return List.of();
        }
        return asked == Deed.ENCHANT ? List.of(after(true), after(false)) : List.of(after(true));
    }

    private void turn() {
        if (stopped().isDone()) {
            return;
        }
        if (asked != null) {
            if (succeeded == null) {
                assertPatience("the end of " + asked);
            } else if (!succeeded && asked != Deed.ENCHANT) {
                throw new IllegalStateException(NAME + " was refused " + asked + " with " + has);
            } else {
                tell(after(succeeded));
            }
        } else if (isShown()) {
            act();
        } else {
            assertPatience("its things as they are in " + has);
        }
        turnLater(this::turn, PAUSE_MS);
    }

    private void act() {
        final List<HeldItem> weapons = bag().values().stream()
                .filter(item -> item.templateId() == SmithLaws.WEAPON)
                .toList();
        final HeldItem weapon = weapons.get(random.nextInt(weapons.size()));
        succeeded = null;
        askedAt = System.nanoTime();
        if (random.nextInt(3) == 0) {
            asked = has.skillLevel() == SmithLaws.PLAIN_LEVEL ? Deed.ENCHANT : Deed.UNTRAIN;
            write(out -> out.writeByte(EXTENDED)
                    .writeShortLE(asked == Deed.ENCHANT ? ENCHANT_SKILL : UNTRAIN_SKILL)
                    .writeIntLE(SmithLaws.SKILL)
                    .writeIntLE(asked == Deed.ENCHANT ? SmithLaws.ENCHANTED_LEVEL : ROUTE));
        } else if (weapon.augmented()) {
            asked = Deed.REMOVE;
            write(out ->
                    out.writeByte(EXTENDED).writeShortLE(REMOVE_AUGMENTATION).writeIntLE(weapon.objectId()));
        } else {
            asked = Deed.AUGMENT;
            write(out -> out.writeByte(EXTENDED)
                    .writeShortLE(AUGMENT)
                    .writeIntLE(weapon.objectId())
                    .writeIntLE(objectId(SmithLaws.LIFE_STONE))
                    .writeIntLE(objectId(SmithLaws.GEMSTONE))
                    .writeLongLE(SmithLaws.GEMSTONES));
        }
    }

    private SmithBench after(boolean success) {
        final SmithBench.SmithBenchBuilder next = has.toBuilder();
        switch (asked) {
            case AUGMENT ->
                next.augmented(has.augmented() + 1)
                        .lifeStones(has.lifeStones() - 1)
                        .gemstones(has.gemstones() - SmithLaws.GEMSTONES);
            case REMOVE -> next.augmented(has.augmented() - 1).adena(has.adena() - SmithLaws.REMOVAL_FEE);
            case ENCHANT ->
                next.skillLevel(success ? SmithLaws.ENCHANTED_LEVEL : SmithLaws.PLAIN_LEVEL)
                        .books(has.books() - 1)
                        .sp(has.sp() - SmithLaws.STEP_SP)
                        .adena(has.adena() - SmithLaws.STEP_FEE);
            case UNTRAIN ->
                next.skillLevel(SmithLaws.PLAIN_LEVEL)
                        .untrainBooks(has.untrainBooks() - 1)
                        .sp(has.sp() + SmithLaws.SP_GIVEN_BACK)
                        .adena(has.adena() - SmithLaws.STEP_FEE);
        }
        return next.build();
    }

    private void tell(SmithBench state) {
        has = state;
        asked = null;
        askedAt = System.nanoTime();
        told.add(new Told<>(state, System.nanoTime()));
    }

    /** All but the SP, which are in none of the lists. */
    private boolean isShown() {
        return SmithBench.builder()
                .augmented((int)
                        bag().values().stream().filter(HeldItem::augmented).count())
                .lifeStones(count(SmithLaws.LIFE_STONE))
                .gemstones(count(SmithLaws.GEMSTONE))
                .skillLevel(skillLevel)
                .books(count(SmithLaws.BOOK))
                .untrainBooks(count(SmithLaws.UNTRAIN_BOOK))
                .sp(has.sp())
                .adena(count(SeededItems.ADENA))
                .build()
                .equals(has);
    }

    private long count(int templateId) {
        return bag().values().stream()
                .filter(item -> item.templateId() == templateId)
                .mapToLong(HeldItem::count)
                .sum();
    }

    private int objectId(int templateId) {
        return bag().values().stream()
                .filter(item -> item.templateId() == templateId)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(NAME + " has none left of " + templateId))
                .objectId();
    }

    private void assertPatience(String awaited) {
        if (System.nanoTime() - askedAt > PATIENCE_NANOS) {
            throw new IllegalStateException(NAME + " did not get " + awaited + " after " + told.size()
                    + " states; the skill has the level " + skillLevel + ", the bag is " + bag().values());
        }
    }

    @Override
    protected void received(int opcode, ByteBuf body) {
        final ByteBuf own = body.slice();
        super.received(opcode, body);
        switch (opcode) {
            case SKILL_LIST -> {
                for (int left = own.readIntLE(); left > 0; left--) {
                    own.skipBytes(Integer.BYTES); // passive
                    final int level = own.readIntLE();
                    if (own.readIntLE() == SmithLaws.SKILL) {
                        skillLevel = level;
                    }
                    own.skipBytes(2 * Byte.BYTES); // disabled, may be enchanted
                }
            }
            case EXTENDED_ANSWER -> {
                switch (own.readUnsignedShortLE()) {
                    case AUGMENTED -> {
                        own.skipBytes(2 * Integer.BYTES); // the options
                        succeeded = own.readIntLE() != 0;
                    }
                    case AUGMENTATION_REMOVED, SKILL_ENCHANTED -> succeeded = own.readIntLE() != 0;
                    default -> {}
                }
            }
            default -> {}
        }
    }

    private enum Deed {
        AUGMENT,
        REMOVE,
        ENCHANT,
        UNTRAIN
    }
}
