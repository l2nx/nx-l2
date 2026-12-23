/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.client.HeldItem;
import app.l2nx.load.app.integration.crash.model.Told;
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
 * Enchants necklaces and has hennas drawn and erased, again and again, and does nothing else: only that changes its
 * scrolls, necklaces, crystals, hennas, dyes and adena. It tells the end of each deed from the answer, and its bag has to
 * show the same.
 */
final class EnchantClient extends TownClient {
    static final String NAME = "crashenchant";
    /** In Giran, within reach of {@link #SYMBOL_MAKER}. */
    static final String PLACE = "x = 83290, y = 150150, z = -3520";

    private static final int SYMBOL_MAKER = 31049;
    /** Of a warrior. */
    private static final int HENNA_SLOTS = 2;

    private static final int USE_ITEM = 0x19;
    private static final int EXTENDED = 0xD0;
    private static final int PUT_ITEM = 0x4C;
    private static final int ENCHANT = 0x5F;

    private static final int DRAW = 0x6F;
    private static final int ERASE = 0x72;

    private static final int PAGE = 0x19;
    private static final int HENNAS = 0xE5;
    private static final int DRAWN_HENNAS = 0xE6;
    private static final int HENNA_OFFERS = 0xEE;
    private static final int SYSTEM_MESSAGE = 0x62;
    private static final int HENNA_DRAWN = 877;
    private static final int HENNA_ERASED = 878;

    private static final int CHOOSE_ITEM = 0x7C;
    private static final int RESULT = 0x87;
    private static final int EXTENDED_ANSWER = 0xFE;
    private static final int ITEM_PLACED = 0x81;

    private static final int SUCCEEDED = 0;
    private static final int DESTROYED = 1;
    private static final int RESET = 3;

    /**
     * Not to be raised: for a while the database of the test refuses the next level. The server then saves the scroll
     * without the level, which is right, but {@link EnchantLaws} take it for a scroll that did nothing.
     */
    private static final int HIGHEST_LEVEL = SeededItems.REFUSED_ENCHANT_LEVEL - 1;

    /**
     * After these it is hennas alone. Its necklaces break or come to the highest level, and it enters three times in a run:
     * with bad luck all 60 of them are gone after some 180 enchants.
     */
    private static final int MOST_ENCHANTS = 60;

    private static final int PAUSE_MS = 200;
    /** The server refuses an enchant within 2 seconds after the item is in. */
    private static final int BAR_MS = 2_100;

    private static final long PATIENCE_NANOS = TimeUnit.SECONDS.toNanos(10);

    private final SplittableRandom random;
    /** What it began with and what it had after each enchant. */
    private final List<Told<Workbench>> told = new ArrayList<>();

    private Workbench has;
    private boolean plays = true;
    private Step step;
    private HeldItem necklace;
    private boolean blessed;
    private boolean answered;
    /** The opcodes since it asked, with the messages. */
    private final List<String> got = new ArrayList<>();

    private boolean draws;
    private int hennas;
    private Result result;
    private long askedAt;

    EnchantClient(EventLoop loop, SplittableRandom random) {
        super(loop, NAME, null, 0);
        this.random = random;
    }

    /** Called on the event loop. */
    void play(Workbench stored) {
        tell(stored);
        turnLater(this::turn, PAUSE_MS);
    }

    /** Called on the event loop: it ends what it has begun, since the server lets nobody go who enchants. */
    void stopPlaying() {
        plays = false;
    }

    /** Called on the event loop. */
    boolean isAtRest() {
        return !plays && step == Step.LOOK;
    }

    /** Called on the event loop. */
    List<Told<Workbench>> told() {
        return List.copyOf(told);
    }

    /** Called on the event loop: how many of its deeds were enchants, each of which takes a scroll. */
    long enchants() {
        final Workbench first = told.getFirst().has();
        return first.scrolls() + first.blessedScrolls() - has.scrolls() - has.blessedScrolls();
    }

    /** Called on the event loop: what may be stored already although the server did not say so any more. */
    List<Workbench> asked() {
        if (step == Step.HENNA_END) {
            return List.of(afterTheHenna());
        }
        if (step != Step.END) {
            return List.of();
        }
        if (result != null) {
            return List.of(after(result));
        }
        final int level = necklace.enchantLevel();
        return List.of(
                after(new Result(SUCCEEDED, 0)),
                after(blessed ? new Result(RESET, 0) : new Result(DESTROYED, EnchantLaws.crystalsOf(level))));
    }

    private void turn() {
        if (stopped().isDone() || isAtRest()) {
            return;
        }
        int pauseMs = PAUSE_MS;
        switch (step) {
            case LOOK -> {
                if (bench().equals(has)) {
                    if ((random.nextInt(3) == 0) || (enchants() >= MOST_ENCHANTS)) {
                        openSymbolMaker();
                    } else {
                        use();
                    }
                } else {
                    assertPatience("the bag " + has + ", but " + bench());
                }
            }
            case SYMBOL_MAKER -> {
                // The server refuses a link of a page it has not shown yet.
                if (isAnswered("the page of the symbol maker")) {
                    await(Step.HENNA);
                    followScript("Script SymbolMaker " + (draws ? "Draw" : "Remove"));
                }
            }
            case HENNA -> {
                if (isAnswered("the hennas of the symbol maker")) {
                    ask(
                            Step.HENNA_END,
                            out -> out.writeByte(draws ? DRAW : ERASE).writeIntLE(HennaLaws.HENNA));
                }
            }
            case HENNA_END -> {
                if (isAnswered(draws ? "a henna" : "the end of a henna")) {
                    tell(afterTheHenna());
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
                }
            }
        }
        turnLater(this::turn, pauseMs);
    }

    private void openSymbolMaker() {
        draws = has.hennas() == 0 || (has.hennas() < HENNA_SLOTS && random.nextBoolean());
        await(Step.SYMBOL_MAKER);
        // The first click selects the NPC, the second one talks to it.
        clickNpc(SYMBOL_MAKER);
        clickNpc(SYMBOL_MAKER);
    }

    private Workbench afterTheHenna() {
        return draws
                ? has.toBuilder()
                        .hennas(has.hennas() + 1)
                        .dyes(has.dyes() - HennaLaws.DYES_TO_DRAW)
                        .adena(has.adena() - HennaLaws.DRAW_FEE)
                        .build()
                : has.toBuilder()
                        .hennas(has.hennas() - 1)
                        .dyes(has.dyes() + HennaLaws.DYES_GIVEN_BACK)
                        .adena(has.adena() - HennaLaws.ERASE_FEE)
                        .build();
    }

    private void use() {
        necklace = bag().values().stream()
                .filter(item -> item.templateId() == EnchantLaws.NECKLACE)
                .filter(item -> item.enchantLevel() < HIGHEST_LEVEL)
                .max(Comparator.comparingInt(HeldItem::enchantLevel).thenComparingInt(HeldItem::objectId))
                .orElseThrow(() -> new IllegalStateException(NAME + " has no necklace left to enchant"));
        blessed = necklace.enchantLevel() >= EnchantLaws.SAFE_LEVEL && random.nextBoolean();
        final int scroll = held(blessed ? EnchantLaws.BLESSED_SCROLL : EnchantLaws.SCROLL)
                .orElseThrow(() -> new IllegalStateException(NAME + " has no scroll left"))
                .objectId();
        ask(Step.PUT, out -> out.writeByte(USE_ITEM).writeIntLE(scroll).writeIntLE(0));
    }

    private void ask(Step next, Consumer<ByteBuf> packet) {
        await(next);
        write(packet);
    }

    private void await(Step next) {
        answered = false;
        got.clear();
        askedAt = System.nanoTime();
        step = next;
    }

    private boolean isAnswered(String awaited) {
        if (!answered) {
            assertPatience(awaited);
        }
        return answered;
    }

    private void tell(Workbench state) {
        has = state;
        askedAt = System.nanoTime();
        step = Step.LOOK;
        told.add(new Told<>(state, System.nanoTime()));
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
                .hennas(hennas)
                .dyes(count(HennaLaws.DYE))
                .adena(count(SeededItems.ADENA))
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
            throw new IllegalStateException(
                    NAME + " did not get " + awaited + " after " + told.size() + " states, got since it asked: " + got);
        }
    }

    @Override
    protected void received(int opcode, ByteBuf body) {
        final ByteBuf own = body.slice();
        super.received(opcode, body);
        got.add(Integer.toHexString(opcode) + (opcode == SYSTEM_MESSAGE ? ":" + own.getIntLE(own.readerIndex()) : ""));
        switch (opcode) {
            case PAGE, CHOOSE_ITEM, HENNA_OFFERS, DRAWN_HENNAS -> answered = true;
            case HENNAS -> {
                own.skipBytes(6 * Byte.BYTES + Integer.BYTES); // the stats, the slots
                hennas = own.readIntLE();
            }
            case SYSTEM_MESSAGE -> {
                final int message = own.readIntLE();
                answered |= message == HENNA_DRAWN || message == HENNA_ERASED;
            }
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

    private record Result(int number, long crystals) {}

    private enum Step {
        LOOK,
        SYMBOL_MAKER,
        HENNA,
        HENNA_END,
        PUT,
        ENCHANT,
        BAR,
        END
    }
}
