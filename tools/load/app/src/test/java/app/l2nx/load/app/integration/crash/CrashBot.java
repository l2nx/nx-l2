/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.client.GameClient;
import app.l2nx.load.app.integration.client.GroundItem;
import app.l2nx.load.app.integration.client.HeldItem;
import app.l2nx.load.app.integration.crash.model.Holder;
import app.l2nx.load.app.integration.crash.model.Holder.Place;
import io.netty.buffer.ByteBuf;
import io.netty.channel.EventLoop;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/** All bots of a run share one event loop: {@link Journal} is not thread-safe. */
final class CrashBot extends GameClient {
    private static final int USE_ITEM = 0x19;
    private static final int TRADE_REQUEST = 0x1A;
    private static final int ADD_TRADE_ITEM = 0x1B;
    private static final int TRADE_CONFIRM = 0x1C;
    private static final int GET_ITEM_FROM_PET = 0x2C;
    private static final int ANSWER_TRADE_REQUEST = 0x55;
    private static final int GIVE_ITEM_TO_PET = 0x95;
    private static final int PET_GET_ITEM = 0x98;

    private static final int DROP_ITEM = 0x16;
    private static final int TRADE_REQUESTED = 0x70;
    private static final int TRADE_STARTED = 0x14;
    private static final int TRADE_OTHER_ADDED = 0x1B;
    private static final int TRADE_ENDED = 0x1C;
    private static final int PET_INFO = 0xB2;
    private static final int PET_ITEM_LIST = 0xB3;
    private static final int PET_INVENTORY_UPDATE = 0xB4;

    private static final int MIN_PAUSE_MS = 100;
    private static final int MAX_PAUSE_MS = 300;
    private static final int MAX_PET_ITEMS = 10;
    /** Longer than the save window: the drop is then the only thing its save writes. */
    private static final int STILL_TURNS = 15;
    /** Longer than a lost save takes to be retried: acting sooner would give the retry something to write. */
    private static final int TAKE_BACK_TURNS = STILL_TURNS + 40;

    private final EventLoop loop;
    private final SplittableRandom random;
    private final Set<Integer> wholeTemplates;
    private final Set<Integer> stackableTemplates;
    private final Holder self;
    private final Holder pet;
    private final Map<Integer, HeldItem> petBag = new ConcurrentHashMap<>();
    private List<CrashBot> others = List.of();
    private Journal journal;
    private boolean takesBack;
    private TakeBack takeBack;
    private boolean playing;
    private boolean petSummoned;
    private int tradeRequester;
    private Trade trade;

    CrashBot(EventLoop loop, String name, SplittableRandom random, SeededItems seed) {
        super(loop, name, name, null);
        this.loop = loop;
        this.random = random;
        wholeTemplates = seed.wholeTemplates();
        stackableTemplates = seed.stackableTemplates();
        self = new Holder(Place.BAG, name);
        pet = new Holder(Place.PET, name);
    }

    /** Called on the event loop, once all bots are in the world. */
    void play(List<CrashBot> bots, Journal journal, boolean takesBack) {
        this.takesBack = takesBack;
        others = bots.stream().filter(bot -> bot != this).toList();
        this.journal = journal;
        playing = true;
        turnLater();
    }

    /** Called on the event loop. */
    void stopPlaying() {
        playing = false;
    }

    private void turnLater() {
        loop.schedule(this::turn, random.nextInt(MIN_PAUSE_MS, MAX_PAUSE_MS), TimeUnit.MILLISECONDS);
    }

    private void turn() {
        if (!playing || stopped().isDone()) {
            return;
        }
        if (takeBack != null) {
            takeBack();
        } else if (trade != null) {
            trade();
        } else if (tradeRequester != 0) {
            tradeRequester = 0;
            write(out -> out.writeByte(ANSWER_TRADE_REQUEST).writeIntLE(1));
        } else {
            switch (random.nextInt(10)) {
                case 0, 1, 2, 3 -> requestTrade();
                case 4, 5 -> dropOne();
                case 6, 7 -> pickUpOne();
                default -> usePet();
            }
        }
        turnLater();
    }

    private void requestTrade() {
        final CrashBot partner = others.get(random.nextInt(others.size()));
        write(out -> out.writeByte(TRADE_REQUEST).writeIntLE(partner.objectId()));
    }

    private void trade() {
        trade.turns++;
        if (trade.turns == 1) {
            offer();
        } else if (random.nextInt(20) == 0) {
            write(out -> out.writeByte(TRADE_CONFIRM).writeIntLE(0));
        } else if (!trade.confirmed) {
            trade.confirmed = true;
            trade.offered.forEach(templateId -> journal.requested(templateId, trade.partner.self));
            write(out -> out.writeByte(TRADE_CONFIRM).writeIntLE(1));
        }
    }

    private void offer() {
        for (int left = random.nextInt(1, 4); left > 0; left--) {
            final HeldItem item = whole(bag());
            if (item != null) {
                trade.offered.add(item.templateId());
                addToTrade(item, 1);
            }
        }
        final HeldItem stack = stack(bag());
        if (stack != null) {
            addToTrade(stack, someOf(stack));
        }
    }

    private void addToTrade(HeldItem item, long count) {
        write(out -> out.writeByte(ADD_TRADE_ITEM)
                .writeIntLE(trade.partner.objectId())
                .writeIntLE(item.objectId())
                .writeLongLE(count));
    }

    private void dropOne() {
        final boolean ofStack = random.nextBoolean();
        if (ofStack && takesBack) {
            takeBack = new TakeBack();
        } else {
            drop(ofStack ? stack(bag()) : whole(bag()));
        }
    }

    private void drop(HeldItem item) {
        if (item != null) {
            requested(item.templateId(), Holder.GROUND);
            drop(item.objectId(), someOf(item));
        }
    }

    /**
     * Restores the character to its state before the drop, so a retried save finds nothing to write while the lost one
     * still runs.
     */
    private void takeBack() {
        takeBack.turns++;
        if (trade != null) {
            write(out -> out.writeByte(TRADE_CONFIRM).writeIntLE(0));
        } else if (tradeRequester != 0) {
            tradeRequester = 0;
            write(out -> out.writeByte(ANSWER_TRADE_REQUEST).writeIntLE(0));
        } else if (takeBack.turns > TAKE_BACK_TURNS) {
            takeBack = null;
        } else if (takeBack.turns == STILL_TURNS) {
            drop(stack(bag()));
        } else if (ground().containsKey(takeBack.itemObjectId)) {
            click(takeBack.itemObjectId);
        }
    }

    private void pickUpOne() {
        final GroundItem item = oneOnTheGround();
        if (item != null) {
            requested(item.templateId(), self);
            click(item.objectId());
        }
    }

    private void usePet() {
        if (!petSummoned) {
            bag().values().stream()
                    .filter(item -> item.templateId() == SeededItems.PET_COLLAR)
                    .findFirst()
                    .ifPresent(collar -> write(out -> out.writeByte(USE_ITEM)
                            .writeIntLE(collar.objectId())
                            .writeIntLE(0)));
            return;
        }
        final HeldItem carried = random.nextInt(4) == 0 ? stack(petBag) : whole(petBag);
        if (carried != null && (petBag.size() >= MAX_PET_ITEMS || random.nextBoolean())) {
            requested(carried.templateId(), self);
            write(out -> out.writeByte(GET_ITEM_FROM_PET)
                    .writeIntLE(carried.objectId())
                    .writeLongLE(someOf(carried))
                    .writeIntLE(0));
            return;
        }
        final GroundItem dropped = random.nextBoolean() ? oneOnTheGround() : null;
        if (dropped != null) {
            requested(dropped.templateId(), pet);
            write(out -> out.writeByte(PET_GET_ITEM).writeIntLE(dropped.objectId()));
            return;
        }
        final HeldItem given = random.nextInt(4) == 0 ? stack(bag()) : whole(bag());
        if (given != null) {
            requested(given.templateId(), pet);
            write(out ->
                    out.writeByte(GIVE_ITEM_TO_PET).writeIntLE(given.objectId()).writeLongLE(someOf(given)));
        }
    }

    /** The journal follows only items that do not stack. */
    private void requested(int templateId, Holder holder) {
        if (wholeTemplates.contains(templateId)) {
            journal.requested(templateId, holder);
        }
    }

    private long someOf(HeldItem item) {
        return item.count() == 1 ? 1 : random.nextLong(1, Math.max(2, item.count() / 10));
    }

    private HeldItem whole(Map<Integer, HeldItem> items) {
        return oneOf(items, wholeTemplates);
    }

    private HeldItem stack(Map<Integer, HeldItem> items) {
        return oneOf(items, stackableTemplates);
    }

    private HeldItem oneOf(Map<Integer, HeldItem> items, Set<Integer> templates) {
        final List<HeldItem> found = items.values().stream()
                .filter(item -> templates.contains(item.templateId()))
                .toList();
        return found.isEmpty() ? null : found.get(random.nextInt(found.size()));
    }

    /** Parts of a stack stay for the bot that dropped them when it takes them back. */
    private GroundItem oneOnTheGround() {
        final List<GroundItem> found = ground().values().stream()
                .filter(item -> wholeTemplates.contains(item.templateId())
                        || (!takesBack && stackableTemplates.contains(item.templateId())))
                .toList();
        return found.isEmpty() ? null : found.get(random.nextInt(found.size()));
    }

    @Override
    protected void received(int opcode, ByteBuf body) {
        final ByteBuf own = body.slice();
        final Set<Integer> heldBefore = templates(bag());
        super.received(opcode, body);
        reportNew(heldBefore, bag(), self);
        switch (opcode) {
            case DROP_ITEM -> dropped(own.readIntLE(), own.readIntLE(), own.readIntLE());
            case TRADE_REQUESTED -> tradeRequester = own.readIntLE();
            case TRADE_STARTED -> tradeStarted(own.readIntLE());
            case TRADE_OTHER_ADDED -> otherAdded(own);
            case TRADE_ENDED -> trade = null;
            case PET_INFO -> petSummoned = true;
            case PET_ITEM_LIST -> petBagChanged(() -> replace(petBag, own));
            case PET_INVENTORY_UPDATE -> petBagChanged(() -> update(petBag, own));
            default -> {}
        }
    }

    /**
     * Only the dropper's frame counts: others get theirs on their own connections, maybe after a third bot picked the
     * item up.
     */
    private void dropped(int characterObjectId, int itemObjectId, int templateId) {
        if (characterObjectId != objectId()) {
            return;
        }
        if (wholeTemplates.contains(templateId)) {
            journal.seen(templateId, Holder.GROUND);
        } else if (takeBack != null) {
            takeBack.itemObjectId = itemObjectId;
        }
    }

    private void tradeStarted(int partnerObjectId) {
        others.stream()
                .filter(other -> other.objectId() == partnerObjectId)
                .findFirst()
                .ifPresent(partner -> trade = new Trade(partner));
    }

    private void otherAdded(ByteBuf body) {
        body.skipBytes(2 * Short.BYTES + Integer.BYTES); // number of items, kind of item, object id
        final int templateId = body.readIntLE();
        requested(templateId, self);
    }

    private void petBagChanged(Runnable change) {
        final Set<Integer> before = templates(petBag);
        change.run();
        reportNew(before, petBag, pet);
    }

    private void reportNew(Set<Integer> before, Map<Integer, HeldItem> items, Holder holder) {
        if (journal == null) {
            return;
        }
        templates(items).stream()
                .filter(templateId -> !before.contains(templateId))
                .forEach(templateId -> journal.seen(templateId, holder));
    }

    private Set<Integer> templates(Map<Integer, HeldItem> items) {
        final Set<Integer> templates = new HashSet<>();
        for (HeldItem item : items.values()) {
            if (wholeTemplates.contains(item.templateId())) {
                templates.add(item.templateId());
            }
        }
        return templates;
    }

    private static final class TakeBack {
        private int itemObjectId;
        private int turns;
    }

    private static final class Trade {
        private final CrashBot partner;
        private final List<Integer> offered = new ArrayList<>();
        private int turns;
        private boolean confirmed;

        private Trade(CrashBot partner) {
            this.partner = partner;
        }
    }
}
