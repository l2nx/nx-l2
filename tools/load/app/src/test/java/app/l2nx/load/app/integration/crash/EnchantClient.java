/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.client.HeldItem;
import app.l2nx.load.app.integration.crash.model.Workbench;
import io.netty.buffer.ByteBuf;
import io.netty.channel.EventLoop;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.SplittableRandom;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Enchants necklaces, again and again, and does nothing else: only enchanting uses its scrolls, changes the level of a
 * necklace or turns one into crystals. It tells the end of each from the result, and its bag has to show the same.
 */
final class EnchantClient extends TownClient {
    static final String NAME = "crashenchant";

    private static final int USE_ITEM = 0x19;
    private static final int EXTENDED = 0xD0;
    private static final int PUT_ITEM = 0x4C;
    private static final int ENCHANT = 0x5F;

    private static final int CHOOSE_ITEM = 0x7C;
    private static final int RESULT = 0x87;
    private static final int EXTENDED_ANSWER = 0xFE;
    private static final int ITEM_PLACED = 0x81;

    private static final int SUCCEEDED = 0;
    private static final int DESTROYED = 1;
    private static final int RESET = 3;

    private static final int PAUSE_MS = 200;
    /** The server refuses an enchant within 2 seconds after the item is in. */
    private static final int BAR_MS = 2_100;

    private static final long PATIENCE_NANOS = TimeUnit.SECONDS.toNanos(10);

    private final EventLoop loop;
    private final SplittableRandom random;
    /** What it began with and what it had after each enchant. */
    private final List<Told> told = new ArrayList<>();

    private Workbench has;
    private Step step = Step.LOOK;
    private HeldItem necklace;
    private boolean blessed;
    private boolean answered;
    private Result result;
    private long askedAt;

    EnchantClient(EventLoop loop, SplittableRandom random) {
        super(loop, NAME, null, 0);
        this.loop = loop;
        this.random = random;
    }

    /** Called on the event loop. */
    void play(Workbench stored) {
        tell(stored);
        turnLater(PAUSE_MS);
    }

    /** Called on the event loop. */
    List<Told> told() {
        return List.copyOf(told);
    }

    /** Called on the event loop: what may be stored already although the server did not say so any more. */
    List<Workbench> asked() {
        if (step != Step.END || result != null) {
            return List.of();
        }
        final int level = necklace.enchantLevel();
        return List.of(
                after(new Result(SUCCEEDED, 0)),
                after(blessed ? new Result(RESET, 0) : new Result(DESTROYED, EnchantLaws.crystalsOf(level))));
    }

    private void turnLater(int pauseMs) {
        // A scheduled task keeps its exception to itself.
        loop.schedule(this::turn, pauseMs, TimeUnit.MILLISECONDS).addListener(turn -> {
            if (!turn.isSuccess()) {
                failed(turn.cause());
            }
        });
    }

    private void turn() {
        if (stopped().isDone()) {
            return;
        }
        int pauseMs = PAUSE_MS;
        switch (step) {
            case LOOK -> {
                if (bench().equals(has)) {
                    use();
                } else {
                    assertPatience("the bag " + has + ", but " + bench());
                }
            }
            case PUT -> {
                if (isAnswered("the window of the scroll")) {
                    ask(
                            Step.ENCHANT,
                            out -> out.writeByte(EXTENDED)
                                    .writeShortLE(PUT_ITEM)
                                    .writeIntLE(necklace.objectId()));
                }
            }
            case ENCHANT -> {
                if (isAnswered("the necklace in the window")) {
                    step = Step.BAR;
                    pauseMs = BAR_MS;
                }
            }
            case BAR -> {
                result = null;
                ask(Step.END, out -> out.writeByte(ENCHANT).writeIntLE(necklace.objectId()));
            }
            case END -> {
                if (result == null) {
                    assertPatience("the end of an enchant");
                } else {
                    tell(after(result));
                    askedAt = System.nanoTime();
                    step = Step.LOOK;
                }
            }
        }
        turnLater(pauseMs);
    }

    private void use() {
        necklace = bag().values().stream()
                .filter(item -> item.templateId() == EnchantLaws.NECKLACE)
                .max(Comparator.comparingInt(HeldItem::enchantLevel).thenComparingInt(HeldItem::objectId))
                .orElseThrow(() -> new IllegalStateException(NAME + " has no necklace left"));
        blessed = necklace.enchantLevel() >= EnchantLaws.SAFE_LEVEL && random.nextBoolean();
        final int scroll = held(blessed ? EnchantLaws.BLESSED_SCROLL : EnchantLaws.SCROLL)
                .orElseThrow(() -> new IllegalStateException(NAME + " has no scroll left"))
                .objectId();
        ask(Step.PUT, out -> out.writeByte(USE_ITEM).writeIntLE(scroll).writeIntLE(0));
    }

    private void ask(Step next, Consumer<ByteBuf> packet) {
        answered = false;
        askedAt = System.nanoTime();
        step = next;
        write(packet);
    }

    private boolean isAnswered(String awaited) {
        if (!answered) {
            assertPatience(awaited);
        }
        return answered;
    }

    private void tell(Workbench state) {
        has = state;
        told.add(new Told(state, System.nanoTime()));
    }

    /** What it has once the enchant has ended like this. */
    private Workbench after(Result end) {
        final int before = necklace.enchantLevel();
        final List<Integer> levels = new ArrayList<>(has.levels());
        levels.remove(Integer.valueOf(before));
        switch (end.number()) {
            case SUCCEEDED -> levels.add(before + 1);
            case RESET -> levels.add(0);
            case DESTROYED -> {}
            default -> throw new IllegalStateException(NAME + " was told the end " + end + " at the level " + before);
        }
        return has.toBuilder()
                .scrolls(has.scrolls() - (blessed ? 0 : 1))
                .blessedScrolls(has.blessedScrolls() - (blessed ? 1 : 0))
                .levels(levels)
                .crystals(has.crystals() + end.crystals())
                .build();
    }

    private Workbench bench() {
        return Workbench.builder()
                .scrolls(count(EnchantLaws.SCROLL))
                .blessedScrolls(count(EnchantLaws.BLESSED_SCROLL))
                .levels(bag().values().stream()
                        .filter(item -> item.templateId() == EnchantLaws.NECKLACE)
                        .map(HeldItem::enchantLevel)
                        .toList())
                .crystals(count(EnchantLaws.CRYSTAL))
                .build();
    }

    private long count(int templateId) {
        return held(templateId).map(HeldItem::count).orElse(0L);
    }

    private Optional<HeldItem> held(int templateId) {
        return bag().values().stream()
                .filter(item -> item.templateId() == templateId)
                .findFirst();
    }

    private void assertPatience(String awaited) {
        if (System.nanoTime() - askedAt > PATIENCE_NANOS) {
            throw new IllegalStateException(NAME + " did not get " + awaited + " after " + told.size() + " states");
        }
    }

    @Override
    protected void received(int opcode, ByteBuf body) {
        final ByteBuf own = body.slice();
        super.received(opcode, body);
        switch (opcode) {
            case CHOOSE_ITEM -> answered = true;
            case EXTENDED_ANSWER -> {
                if (own.readUnsignedShortLE() == ITEM_PLACED) {
                    answered |= own.readIntLE() != 0;
                }
            }
            case RESULT -> {
                final int number = own.readIntLE();
                own.skipBytes(Integer.BYTES); // the crystal
                result = new Result(number, own.readLongLE());
            }
            default -> {}
        }
    }

    /** @param at nanoseconds of {@link System#nanoTime()} */
    record Told(Workbench has, long at) {}

    private record Result(int number, long crystals) {}

    private enum Step {
        LOOK,
        PUT,
        ENCHANT,
        BAR,
        END
    }
}
