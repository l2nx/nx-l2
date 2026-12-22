/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.client.GroundItem;
import app.l2nx.load.app.integration.client.HeldItem;
import app.l2nx.load.app.integration.crash.model.Holder;
import app.l2nx.load.app.integration.crash.model.Holder.Place;
import app.l2nx.load.app.integration.crash.model.Letter;
import app.l2nx.load.app.integration.crash.model.Round;
import app.l2nx.load.app.integration.crash.model.StoreLine;
import app.l2nx.load.app.integration.crash.model.StoreList;
import app.l2nx.protocol.game.p267.clientpackets.CExSendPost;
import io.netty.buffer.ByteBuf;
import io.netty.channel.EventLoop;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/** All bots of a run share one event loop: {@link Journal} is not thread-safe. */
final class CrashBot extends StoreClient {
    private static final int USE_ITEM = 0x19;
    private static final int TRADE_REQUEST = 0x1A;
    private static final int ADD_TRADE_ITEM = 0x1B;
    private static final int TRADE_CONFIRM = 0x1C;
    private static final int GET_ITEM_FROM_PET = 0x2C;
    private static final int ANSWER_TRADE_REQUEST = 0x55;
    private static final int GIVE_ITEM_TO_PET = 0x95;
    private static final int PET_GET_ITEM = 0x98;
    private static final int DEPOSIT = 0x3B;
    private static final int WITHDRAW = 0x3C;
    private static final int SEND_FREIGHT = 0xA8;

    private static final int DROP_ITEM = 0x16;
    private static final int TRADE_REQUESTED = 0x70;
    private static final int TRADE_STARTED = 0x14;
    private static final int TRADE_OTHER_ADDED = 0x1B;
    private static final int TRADE_ENDED = 0x1C;
    private static final int FREIGHT_RECEIVERS = 0xC8;
    private static final int PET_INFO = 0xB2;
    private static final int PET_ITEM_LIST = 0xB3;
    private static final int PET_INVENTORY_UPDATE = 0xB4;

    private static final int MIN_PAUSE_MS = 100;
    private static final int MAX_PAUSE_MS = 300;
    private static final int MAX_PET_ITEMS = 10;
    /** The bot does nothing until its deposit or mail is answered: an item that leaves the bag meanwhile went there. */
    private static final int ANSWER_TURNS = 50;
    /** Longer than a mail whose answer was lost takes to be looked up. */
    private static final int LATE_ANSWER_TURNS = 200;

    private static final int MAX_PAYMENT = 1_000;

    private static final int MAX_PRICE = 1_000;
    private static final int MAX_PRICE_OF_PIECE = 10;
    /** Pieces in one line of a store: at the price of goods a buyer can pay for many. */
    private static final long MAX_OF_STACK = 20;
    /** More than the others buy in a round. */
    private static final long LARGE_STOCK = 1_000;

    private static final int MIN_STORE_TURNS = 30;
    private static final int MAX_STORE_TURNS = 80;
    /** Until the server has opened the store. */
    private static final int OPENING_TURNS = 10;
    /** Longer than the save window: the drop is then the only thing its save writes. */
    private static final int STILL_TURNS = 15;
    /** Longer than a lost save takes to be retried: acting sooner would give the retry something to write. */
    private static final int TAKE_BACK_TURNS = STILL_TURNS + 40;

    private final EventLoop loop;
    private final SplittableRandom random;
    private final Set<Integer> wholeTemplates;
    private final Set<Integer> allStackableTemplates;
    /** What the bot hands over in every way there is. */
    private Set<Integer> stackableTemplates;

    private final Holder self;
    private final Holder pet;
    private final Holder warehouse;
    private final Holder clanWarehouse;
    private final Map<Integer, HeldItem> petBag = new ConcurrentHashMap<>();
    private List<CrashBot> others = List.of();
    private Journal journal;
    private boolean takesBack;
    private boolean goodsOnlySold;
    private TakeBack takeBack;
    private boolean playing;
    private boolean petSummoned;
    private int tradeRequester;
    private Trade trade;
    // What is left of a visit to the warehouse keeper or the freight merchant.
    private final Deque<Runnable> errand = new ArrayDeque<>();
    /** Until the store closes, 0 without one. */
    private int storeTurns;

    private boolean leavesAsTrader;
    private boolean wellStocked;
    private boolean tradersStore;
    private boolean leftAsTrader;
    private Deposit deposit;
    /** The template of the item in the last mail. */
    private int mailed;

    private boolean mailUnanswered;

    private int unansweredTurns;
    private int mailsWithoutAnswer;
    private int freightReceiver;
    private long freightAsked;
    private long freightTold;

    CrashBot(EventLoop loop, String name, String clan, SplittableRandom random, SeededItems seed) {
        super(loop, name, null, 0);
        this.loop = loop;
        this.random = random;
        wholeTemplates = seed.wholeTemplates();
        allStackableTemplates = seed.stackableTemplates();
        stackableTemplates = allStackableTemplates;
        self = new Holder(Place.BAG, name);
        pet = new Holder(Place.PET, name);
        warehouse = new Holder(Place.WAREHOUSE, name);
        clanWarehouse = new Holder(Place.CLAN_WAREHOUSE, clan);
    }

    /** Called on the event loop, once all bots are in the world. */
    void play(List<CrashBot> bots, Journal journal, Round round) {
        takesBack = round.lateCommits();
        goodsOnlySold = round.goodsOnlySold();
        if (goodsOnlySold) {
            stackableTemplates = allStackableTemplates.stream()
                    .filter(templateId ->
                            templateId != SeededItems.ADENA && !SeededItems.PRICES.containsKey(templateId))
                    .collect(Collectors.toSet());
        }
        meet(bots);
        this.journal = journal;
        playing = true;
        turnLater();
    }

    /** Called on the event loop when somebody has come in. */
    void meet(List<CrashBot> bots) {
        others = bots.stream().filter(bot -> bot != this).toList();
    }

    /**
     * Called on the event loop. The bot opens a store and logs out: its character goes on selling.
     *
     * @param wellStocked more than the others buy, or it may sell out and leave the world
     */
    void leaveAsTrader(boolean wellStocked) {
        leavesAsTrader = true;
        this.wellStocked = wellStocked;
        // A store it keeps already closes first.
        storeTurns = Math.min(storeTurns, 1);
    }

    /** Called on the event loop. */
    boolean hasLeftAsTrader() {
        return leftAsTrader;
    }

    /** Called on the event loop. */
    void stopPlaying() {
        playing = false;
    }

    private void turnLater() {
        loop.schedule(this::turn, random.nextInt(MIN_PAUSE_MS, MAX_PAUSE_MS), TimeUnit.MILLISECONDS);
    }

    private void turn() {
        if (!playing || leftAsTrader || stopped().isDone()) {
            return;
        }
        if (deposit != null || mailUnanswered) {
            unansweredTurns++;
            if (unansweredTurns > (takesBack ? LATE_ANSWER_TURNS : ANSWER_TURNS)) {
                mailsWithoutAnswer += mailUnanswered ? 1 : 0;
                deposit = null;
                mailUnanswered = false;
            }
        } else if (takeBack != null) {
            takeBack();
        } else if (trade != null) {
            trade();
        } else if (tradeRequester != 0) {
            // Unanswered, a request makes the server refuse every click.
            tradeRequester = 0;
            final int answer = errand.isEmpty() && storeTurns == 0 ? 1 : 0;
            write(out -> out.writeByte(ANSWER_TRADE_REQUEST).writeIntLE(answer));
        } else if (storeTurns > 0) {
            keepStore();
        } else if (isSeated()) {
            standUp();
        } else if (!errand.isEmpty()) {
            errand.poll().run();
        } else if (leavesAsTrader) {
            openToSell();
            tradersStore = true;
            storeTurns = OPENING_TURNS;
        } else {
            switch (random.nextInt(takesBack ? 14 : 18)) {
                case 0, 1, 2, 3 -> requestTrade();
                case 4, 5 -> dropOne();
                case 6, 7 -> pickUpOne();
                case 10, 11 -> useMail();
                case 12, 13 -> visitStore();
                case 14 -> openStore();
                case 15 -> visit(Window.DEPOSIT, Window.WITHDRAW, warehouse);
                case 16 -> visit(Window.CLAN_DEPOSIT, Window.CLAN_WITHDRAW, clanWarehouse);
                case 17 -> visitFreightMerchant();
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

    private void visit(Window in, Window out, Holder shelfHolder) {
        if (random.nextBoolean()) {
            errand.addAll(open(in));
            errand.add(() -> {
                if (isOpenForDeposit(in)) {
                    deposit(shelfHolder);
                }
            });
        } else {
            errand.addAll(open(out));
            errand.add(this::withdraw);
        }
    }

    /** One item that does not stack, whose leaving the bag shows that all was taken, and maybe a part of a stack. */
    private void deposit(Holder to) {
        final HeldItem item = whole(bag());
        if (item == null) {
            return;
        }
        final HeldItem stack = random.nextBoolean() ? stack(bag()) : null;
        requested(item.templateId(), to);
        deposit = new Deposit(item.templateId(), to);
        unansweredTurns = 0;
        write(out -> {
            out.writeByte(DEPOSIT).writeIntLE(stack == null ? 1 : 2);
            out.writeIntLE(item.objectId()).writeLongLE(1);
            if (stack != null) {
                out.writeIntLE(stack.objectId()).writeLongLE(someOf(stack));
            }
        });
    }

    private void withdraw() {
        final HeldItem item = random.nextInt(3) == 0 ? stack(shelf()) : whole(shelf());
        if (item != null) {
            requested(item.templateId(), self);
            write(out -> out.writeByte(WITHDRAW)
                    .writeIntLE(1)
                    .writeIntLE(item.objectId())
                    .writeLongLE(someOf(item)));
        }
    }

    private void openStore() {
        if (random.nextInt(3) == 0) {
            openToBuy();
        } else {
            openToSell();
        }
        storeTurns = random.nextInt(MIN_STORE_TURNS, MAX_STORE_TURNS);
    }

    private void openToSell() {
        final Map<Integer, StoreLine> lines = new LinkedHashMap<>();
        for (int left = random.nextInt(1, 3); left > 0; left--) {
            final HeldItem item = goodsOnlySold ? oneOf(bag(), goodsOfStores()) : whole(bag());
            if (item != null) {
                lines.put(item.objectId(), line(item));
            }
        }
        final HeldItem stack = oneOf(bag(), goodsOfStores());
        if (stack != null) {
            final StoreLine line = line(stack);
            lines.put(
                    stack.objectId(),
                    leavesAsTrader && wellStocked
                            ? line.toBuilder()
                                    .count(Math.min(stack.count(), LARGE_STOCK))
                                    .build()
                            : line);
        }
        openToSell(List.copyOf(lines.values()), !leavesAsTrader && random.nextInt(4) == 0);
    }

    /** What somebody else has, or it would wait in vain. */
    private void openToBuy() {
        final Map<Integer, HeldItem> theirs =
                others.get(random.nextInt(others.size())).bag();
        final HeldItem item = !goodsOnlySold && random.nextBoolean() ? whole(theirs) : oneOf(theirs, goodsOfStores());
        if (item != null) {
            openToBuy(List.of(line(item)));
        }
    }

    private StoreLine line(HeldItem item) {
        final boolean single = wholeTemplates.contains(item.templateId());
        final long price = goodsOnlySold
                ? SeededItems.PRICES.get(item.templateId())
                : random.nextInt(1, single ? MAX_PRICE : MAX_PRICE_OF_PIECE);
        return StoreLine.builder()
                .objectId(item.objectId())
                .templateId(item.templateId())
                .count(single ? 1 : random.nextLong(1, Math.min(item.count(), MAX_OF_STACK) + 1))
                .price(price)
                .build();
    }

    private Set<Integer> goodsOfStores() {
        return goodsOnlySold
                ? SeededItems.PRICES.keySet()
                : allStackableTemplates.stream()
                        .filter(templateId -> templateId != SeededItems.ADENA)
                        .collect(Collectors.toSet());
    }

    private void keepStore() {
        storeTurns--;
        if (storeTurns > 0) {
            return;
        }
        if (tradersStore) {
            leftAsTrader = true;
            logOutWithStore();
        } else {
            closeStore();
        }
    }

    private void visitStore() {
        final List<Integer> stores = stores();
        if (!stores.isEmpty()) {
            final int owner = stores.get(random.nextInt(stores.size()));
            errand.addAll(look(owner));
            errand.add(() -> {});
            errand.add(() -> deal(owner));
        }
    }

    private void deal(int owner) {
        final StoreList store = shownStore();
        if (store == null || store.ownerObjectId() != owner || store.lines().isEmpty()) {
            missedStore(owner);
            return;
        }
        final StoreLine line = store.lines().get(random.nextInt(store.lines().size()));
        if (!store.selling()) {
            sellTo(owner, line);
            return;
        }
        final List<StoreLine> wanted = store.packaged()
                ? store.lines()
                : List.of(line.toBuilder()
                        .count(random.nextLong(Math.min(line.count(), MAX_OF_STACK)) + 1)
                        .build());
        wanted.forEach(bought -> requested(bought.templateId(), self));
        buy(owner, wanted, store.packaged());
    }

    private void sellTo(int owner, StoreLine line) {
        final HeldItem mine = oneOf(bag(), Set.of(line.templateId()));
        if (mine != null && line.count() > 0) {
            others.stream()
                    .filter(other -> other.objectId() == owner)
                    .findFirst()
                    .ifPresent(buyer -> requested(line.templateId(), buyer.self));
            sell(
                    owner,
                    line.toBuilder()
                            .objectId(mine.objectId())
                            .count(Math.min(mine.count(), line.count()))
                            .build());
        }
    }

    private void useMail() {
        switch (random.nextInt(4)) {
            case 0 -> {
                askForSent();
                errand.add(() -> pick(sent(), this::takeBack));
            }
            case 1, 2 -> {
                askForReceived();
                errand.add(() -> pick(received(), letter -> {
                    if (letter.returnable() && random.nextInt(4) == 0) {
                        sendBack(letter);
                    } else {
                        takeItems(letter);
                    }
                }));
            }
            default -> sendMail();
        }
    }

    private void pick(List<Letter> letters, Consumer<Letter> action) {
        if (letters != null && !letters.isEmpty()) {
            final Letter letter = letters.get(random.nextInt(letters.size()));
            requested(letter.templateId(), self);
            action.accept(letter);
        }
    }

    private void sendMail() {
        final HeldItem item = whole(bag());
        if (item == null) {
            return;
        }
        final List<CExSendPost.Attachment> attachments = new ArrayList<>();
        attachments.add(new CExSendPost.Attachment(item.objectId(), 1));
        final HeldItem stack = random.nextBoolean() ? stack(bag()) : null;
        if (stack != null) {
            attachments.add(new CExSendPost.Attachment(stack.objectId(), someOf(stack)));
        }
        final boolean paid = random.nextBoolean();
        requested(item.templateId(), Holder.MAIL);
        mailed = item.templateId();
        mailUnanswered = true;
        unansweredTurns = 0;
        sendMail(CExSendPost.builder()
                .receiverName(others.get(random.nextInt(others.size())).account())
                .cashOnDelivery(paid)
                .subject(String.valueOf(item.templateId()))
                .body("")
                .attachments(attachments)
                .codAdena(paid ? random.nextLong(1, MAX_PAYMENT) : 0)
                .build());
    }

    @Override
    protected void mailSent() {
        // When the answer is late, the receiver may have taken the item already.
        journal.moved(mailed, self, Holder.MAIL);
        mailUnanswered = false;
    }

    @Override
    protected void mailRefused() {
        mailUnanswered = false;
    }

    /** Called on the event loop. Mails the server neither sent nor refused, as far as the client was told. */
    int mailsWithoutAnswer() {
        return mailsWithoutAnswer;
    }

    /** Called on the event loop. */
    boolean waitsForMail() {
        return mailUnanswered;
    }

    private void visitFreightMerchant() {
        errand.addAll(open(Window.FREIGHT_SEND));
        errand.add(() -> {
            final HeldItem goods = oneOf(bag(), Set.of(SeededItems.FREIGHT));
            if (goods != null && freightReceiver != 0) {
                freightAsked = someOf(goods);
                write(out -> out.writeByte(SEND_FREIGHT)
                        .writeIntLE(freightReceiver)
                        .writeIntLE(1)
                        .writeIntLE(goods.objectId())
                        .writeLongLE(freightAsked));
            }
        });
    }

    /** Called on the event loop. Pieces the client was told are sent: told after the commit, so no crash takes them back. */
    long freightTold() {
        return freightTold;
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
        final long goodsBefore = goods();
        super.received(opcode, body);
        reportNew(heldBefore, bag(), self);
        reportDeposited(heldBefore);
        if (freightAsked > 0 && goods() == goodsBefore - freightAsked) {
            freightTold += freightAsked;
            freightAsked = 0;
        }
        switch (opcode) {
            case DROP_ITEM -> dropped(own.readIntLE(), own.readIntLE(), own.readIntLE());
            case TRADE_REQUESTED -> tradeRequester = own.readIntLE();
            case TRADE_STARTED -> tradeStarted(own.readIntLE());
            case TRADE_OTHER_ADDED -> otherAdded(own);
            case TRADE_ENDED -> trade = null;
            case FREIGHT_RECEIVERS -> freightReceiver = own.readIntLE() > 0 ? own.readIntLE() : 0;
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

    private void reportDeposited(Set<Integer> before) {
        if (deposit != null
                && before.contains(deposit.templateId())
                && !templates(bag()).contains(deposit.templateId())) {
            journal.seen(deposit.templateId(), deposit.to());
            deposit = null;
        }
    }

    /** Nothing but freight takes these from a bag. */
    private long goods() {
        return bag().values().stream()
                .filter(item -> item.templateId() == SeededItems.FREIGHT)
                .mapToLong(HeldItem::count)
                .sum();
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

    private record Deposit(int templateId, Holder to) {}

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
