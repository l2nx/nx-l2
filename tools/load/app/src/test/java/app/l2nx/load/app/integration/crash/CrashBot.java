/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.client.GameClient;
import app.l2nx.load.app.integration.client.GroundItem;
import app.l2nx.load.app.integration.client.HeldItem;
import app.l2nx.load.app.integration.crash.model.Duty;
import app.l2nx.load.app.integration.crash.model.Holder;
import app.l2nx.load.app.integration.crash.model.Holder.Place;
import app.l2nx.load.app.integration.crash.model.Letter;
import app.l2nx.load.app.integration.crash.model.Recipe;
import app.l2nx.load.app.integration.crash.model.Round;
import app.l2nx.load.app.integration.crash.model.SaleKind;
import app.l2nx.load.app.integration.crash.model.StoreLine;
import app.l2nx.load.app.integration.crash.model.StoreList;
import app.l2nx.load.app.integration.crash.model.UnaskedLoss;
import app.l2nx.load.app.integration.crash.model.Workshop;
import app.l2nx.load.bot.intent.MoveTo;
import app.l2nx.load.bot.model.LoadBotState;
import app.l2nx.protocol.codec.Wire;
import app.l2nx.protocol.game.p267.clientpackets.CExSendPost;
import app.l2nx.protocol.game.p557.wire.CDestroyItem;
import io.netty.buffer.ByteBuf;
import io.netty.channel.EventLoop;
import java.io.IOException;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;

/** All bots of a run share one event loop: {@link Journal} is not thread-safe. */
@Slf4j
final class CrashBot extends StoreClient {
    private static final int USE_ITEM = 0x19;
    private static final int TRADE_REQUEST = 0x1A;
    private static final int ADD_TRADE_ITEM = 0x1B;
    private static final int TRADE_CONFIRM = 0x1C;
    private static final int GET_ITEM_FROM_PET = 0x2C;
    private static final int ANSWER_TRADE_REQUEST = 0x55;
    private static final int PET_USE_ITEM = 0x94;
    private static final int GIVE_ITEM_TO_PET = 0x95;
    private static final int PET_GET_ITEM = 0x98;
    private static final int DEPOSIT = 0x3B;
    private static final int WITHDRAW = 0x3C;
    private static final int SEND_FREIGHT = 0xA8;

    private static final int USE_ACTION = 0x56;
    private static final int SEND_PET_BACK = 19;

    private static final int DIE = 0x00;
    private static final int SKILL_USED = 0x48;
    private static final int DROP_ITEM = 0x16;
    private static final int TRADE_REQUESTED = 0x70;
    private static final int SHOW_MAP = 0x6C;
    private static final int MAP = 0xA3;
    /** A change of the bag is told at the end of a loop pass, maybe after the first answer, but before the second one. */
    private static final int ANSWERS_TO_REST = 2;

    private static final int INVITE = 0x42;
    private static final int SERVER_TEXT = 1983;
    /** Who was declined may not ask that player again for 10 s. */
    private static final long REQUESTS_FORGOTTEN_NANOS = TimeUnit.SECONDS.toNanos(10);

    private static final int ANSWER_INVITATION = 0x43;
    private static final int INVITED = 0x39;
    private static final int PARTY = 0x4E;
    private static final int MEMBER_JOINED = 0x4F;
    private static final int PARTY_CLOSED = 0x50;
    private static final int MEMBER_LEFT = 0x51;
    /** Who picks something up keeps it. Adena is shared all the same. */
    private static final int FINDERS_KEEPERS = 0;

    private static final int CRAFT = 0xB8;
    private static final int CHOOSE = 0xB0;
    /** The server numbers the lines of a list like this, to have room for enchanted items between them. */
    private static final int LINE_OF_A_LIST = 100_000;

    private static final int ATTRIBUTES_OF_A_LINE = 9 * Short.BYTES + 2 * Integer.BYTES;

    private static final int TRADE_STARTED = 0x14;
    private static final int TRADE_OTHER_ADDED = 0x1B;
    private static final int TRADE_ENDED = 0x1C;
    private static final int SYSTEM_MESSAGE = 0x62;

    private static final int TRADE_DENIED = 119;
    private static final int TRADE_SUCCESSFUL = 123;
    static final int MAIL_ACCEPTED = -1;
    private static final int FREIGHT_RECEIVERS = 0xC8;
    private static final int PET_INFO = 0xB2;
    private static final int PET_ITEM_LIST = 0xB3;
    private static final int PET_INVENTORY_UPDATE = 0xB4;
    private static final int PET_DELETE = 0xB7;

    /** A partner's first turn has come by then: once one of the two has confirmed, the other cannot offer any more. */
    private static final int TURNS_TO_OFFER = 5;

    private static final int MIN_REST_PAUSE_MS = 60;
    private static final int MIN_PAUSE_MS = 100;
    private static final int MAX_PAUSE_MS = 300;
    private static final int MAX_PET_ITEMS = 10;
    /** The bot does nothing until its deposit or mail is answered: an item that leaves the bag meanwhile went there. */
    private static final long ANSWER_NANOS = TimeUnit.SECONDS.toNanos(10);
    /** Longer than a mail whose answer was lost takes to be looked up. */
    private static final long LATE_ANSWER_NANOS = TimeUnit.SECONDS.toNanos(40);

    /** Longer than the few steps to an item on the ground take. Not every refusal has an answer. */
    private static final long PICK_UP_NANOS = TimeUnit.SECONDS.toNanos(2);

    /** Longer than a bot takes to its next turn, in which it answers. */
    private static final long TRADE_REQUEST_NANOS = TimeUnit.SECONDS.toNanos(3);

    /** Longer than any request takes, a mail whose commit is late included. */
    private static final Duration LONGEST_WAY = Duration.ofSeconds(60);

    /** Longer than a freight takes to commit. */
    private static final long FREIGHT_NANOS = TimeUnit.SECONDS.toNanos(3);

    private static final int MAX_PAYMENT = 1_000;

    private static final int MAX_PRICE = 1_000;
    private static final int MAX_PRICE_OF_PIECE = 10;
    /** Pieces in one line of a store: at the price of goods a buyer can pay for many. */
    private static final long MAX_OF_STACK = 20;
    /** More than the others buy in a round. */
    private static final long LARGE_STOCK = 1_000;

    private static final int MIN_STORE_TURNS = 30;
    /** Twice what it takes to sit down and to stand up again, 2.5 s each. */
    private static final long SEATED_WITHOUT_STORE_NANOS = TimeUnit.SECONDS.toNanos(10);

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

    private final boolean crafter;
    private final Holder self;
    private final Holder pet;
    private final Holder warehouse;
    private final Holder clanWarehouse;
    private final Map<Integer, HeldItem> petBag = new ConcurrentHashMap<>();
    private List<CrashBot> others = List.of();
    private Journal journal;
    private Duties duties;
    private boolean takesBack;
    private boolean goodsOnlySold;
    private TakeBack takeBack;
    private boolean playing;
    private volatile long gameEnteredAt;
    private volatile boolean petSummoned;
    /** What the pet had when it left, until it is back with that. */
    private Map<Integer, Long> petLeftWith;

    private volatile int petObjectId;
    private volatile boolean petDead;
    private int tradeRequester;
    private Trade trade;
    /** What the partner put into the last trade and has not arrived. */
    private final Set<Integer> expected = new HashSet<>();

    private boolean exchangeArrived;
    private volatile Throwable broken;
    private boolean exchangeSuccessful;
    // What is left of a visit to the warehouse keeper or the freight merchant.
    private final Deque<Runnable> errand = new ArrayDeque<>();
    /** Until the store closes, 0 without one. */
    private int storeTurns;

    private long seatedWithoutStoreSince;

    private boolean resting;
    /** Ids of what the server has said since {@link #awaitExchange}: a trade it refuses or ends has its reason here. */
    private final List<Integer> messages = new ArrayList<>();
    /** What the server said last in words of its own. */
    private String serverText;
    /** When it last asked another player for something, or answered one. */
    private long requestAt = System.nanoTime();

    /** Template of what the next trade has to offer first, 0 for nothing. */
    private int nextOffer;

    private boolean offersOnlyThat;

    /** Whose request to trade a bot at rest accepts, by object id. */
    private int awaitedPartner;

    private boolean invited;
    private boolean inParty;

    private boolean refusedAsBusy;
    private boolean leavesNow;
    private boolean leavesAfterExchange;
    private boolean leavesAfterPurchase;
    /** By template; the bot leaves once its bag holds exactly this. */
    private Map<Integer, Long> leavesWith;

    private boolean leavesOnceItGave;
    private boolean leavesOnceItGot;
    private Runnable whenChoosingCharacter = () -> {};
    private boolean leavesAsTrader;
    private boolean wellStocked;
    private boolean tradersStore;
    private volatile Map<Integer, HeldItem> bagWithStore = Map.of();
    private boolean left;
    private Deposit deposit;
    /** The template of the item in the last mail. */
    private int mailed;
    /** The template of the item asked out of the last mail. */
    private int askedOutOfAMail;

    private boolean mailItemArrived;
    private boolean mailReceived;

    private boolean mailUnanswered;
    /** 0 until the last mail is answered. */
    private int mailAnswer;

    /** What it asked out of a mail, or back, comes after a commit; the server answers every such request. */
    private boolean letterUnderway;
    /** The item on the ground it went for last. */
    private int pickUpAsked;

    private long pickUpAskedAt;

    /** When it asked for the deposit or the mail that is not answered yet. */
    private long askedAt;

    private int mailsWithoutAnswer;
    private int freightReceiver;
    private int answersLeft;
    private boolean answerAsked;
    private boolean tradeAsked;
    private long tradeAskedAt;
    private long freightAsked;
    private long freightAskedAt;
    private long freightTold;
    private long eaten;

    /** @param crafter whether its own store is always a workshop */
    CrashBot(EventLoop loop, String name, String clan, SplittableRandom random, SeededItems seed, boolean crafter) {
        super(loop, name, null, 0);
        this.loop = loop;
        this.random = random;
        this.crafter = crafter;
        wholeTemplates = seed.wholeTemplates();
        allStackableTemplates = seed.stackableTemplates();
        stackableTemplates = allStackableTemplates;
        self = new Holder(Place.BAG, name);
        pet = new Holder(Place.PET, name);
        warehouse = new Holder(Place.WAREHOUSE, name);
        clanWarehouse = new Holder(Place.CLAN_WAREHOUSE, clan);
    }

    @Override
    public void stateChanged(LoadBotState state) {
        if (state == LoadBotState.GAME_CONNECT) {
            gameEnteredAt = System.nanoTime();
        }
        super.stateChanged(state);
        if (state == LoadBotState.CHARACTER_SELECT) {
            whenChoosingCharacter.run();
        }
    }

    /**
     * By {@link System#nanoTime}, when the client turned to the game server. The list of characters that follows already
     * waits for their last saves, and so may the load after it.
     */
    long gameEnteredAt() {
        return gameEnteredAt;
    }

    /**
     * Called on the event loop. It drops what it was about to do and is gone at once, for the server saves a deal in the
     * moment it is made. It waits only for the end of a trade, a deposit, a mail it sent or freight.
     */
    void leaveNow() {
        leavesNow = true;
        errand.clear();
        storeTurns = Math.min(storeTurns, 1);
        if (isFree()) {
            goOut();
        }
    }

    /**
     * Of a bot in the midst of its play: what it asked for last may still change its bag, and once it is gone nobody sees
     * that. So it goes when the server has answered all of it.
     */
    private void leaveOnceAnswered() {
        leavesNow = true;
        errand.clear();
        storeTurns = Math.min(storeTurns, 1);
        answersLeft = ANSWERS_TO_REST + (answerAsked ? 1 : 0);
        askForAnAnswer();
    }

    /** Called on the event loop of a bot at rest that waits for the answer to its mail. */
    void leaveWithoutAnAnswer() {
        goOut();
    }

    private void goOut() {
        left = true;
        leave();
    }

    /** Called on the event loop. It ends what it is doing and starts nothing new, and calls off a trade it was not told to make. */
    void rest() {
        endInstructions();
        resting = true;
        answersLeft = ANSWERS_TO_REST;
        answerAsked = false;
    }

    /** With whom to trade and what to offer holds until that trade is through. */
    private void endInstructions() {
        awaitedPartner = 0;
        nextOffer = 0;
        offersOnlyThat = false;
    }

    /** Called on the event loop. */
    void wakeUp() {
        endInstructions();
        resting = false;
    }

    /** Called on the event loop. */
    boolean isIdle() {
        return resting && answersLeft == 0 && isFree() && !isStandingUp();
    }

    /** The other may still agree, and then a trade opens. Not every refusal has an answer. */
    private boolean isTradeAsked() {
        return tradeAsked && System.nanoTime() - tradeAskedAt < TRADE_REQUEST_NANOS;
    }

    /** The item is in the bag of somebody at the end of the pass in which it leaves the ground. */
    private boolean isPickUpUnderway() {
        return ground().containsKey(pickUpAsked) && System.nanoTime() - pickUpAskedAt < PICK_UP_NANOS;
    }

    /** A refused freight has no answer. */
    private boolean isFreightUnderway() {
        return freightAsked > 0 && System.nanoTime() - freightAskedAt < FREIGHT_NANOS;
    }

    private boolean isFree() {
        return trade == null
                && tradeRequester == 0
                && !isTradeAsked()
                && deposit == null
                && !mailUnanswered
                && !isFreightUnderway()
                && !letterUnderway
                && !isPickUpUnderway()
                && takeBack == null
                && storeTurns == 0
                && !isSeated()
                && errand.isEmpty();
    }

    /** Called on the event loop. The bot leaves in the moment its client has seen the next exchange through. */
    void leaveAfterExchange() {
        awaitExchange();
        leavesAfterExchange = true;
    }

    /** Called on the event loop. */
    void awaitExchange() {
        messages.clear();
        expected.clear();
        exchangeArrived = false;
        exchangeSuccessful = false;
    }

    /** Called on the event loop. Since {@link #awaitExchange}: the server says so, and what the partner gave is in the bag. */
    boolean hasExchanged() {
        return exchangeSuccessful && expected.isEmpty() && trade == null;
    }

    /** Called on the event loop. The bot leaves once an item that does not stack has left its bag, on whatever way. */
    void leaveOnceItGave() {
        leavesOnceItGave = true;
    }

    /** Called on the event loop. The same for an item that has come. */
    void leaveOnceItGot() {
        leavesOnceItGot = true;
    }

    /**
     * It no longer leaves once an item has moved. Called on the event loop.
     *
     * @return whether it stays; one may be leaving already
     */
    boolean stayAfterAll() {
        leavesOnceItGave = false;
        leavesOnceItGot = false;
        return !left && !leavesNow;
    }

    /** Called on the event loop. In the next trade nothing but this item, 0 for none, and a part of a stack. */
    void offerOnly(int templateId) {
        nextOffer = templateId;
        offersOnlyThat = true;
    }

    /** Called on the event loop. */
    void offerNext(int templateId) {
        offersOnlyThat = false;
        nextOffer = templateId;
    }

    /** Called on the event loop of a bot that rests. Takes a weapon into the hand, or puts it back. */
    void use(HeldItem item) {
        write(out -> out.writeByte(USE_ITEM).writeIntLE(item.objectId()).writeIntLE(0));
    }

    /** Called on the event loop of a bot that rests. */
    void invite(CrashBot other) {
        other.invited = false;
        requestAt = System.nanoTime();
        write(out -> {
            out.writeByte(INVITE);
            Wire.writeString(out, other.account());
            out.writeIntLE(FINDERS_KEEPERS);
        });
    }

    /** Called on the event loop. */
    boolean mayAskAnybody() {
        return System.nanoTime() - requestAt > REQUESTS_FORGOTTEN_NANOS;
    }

    /** Called on the event loop. */
    boolean isInvited() {
        return invited;
    }

    /** Called on the event loop. */
    void answerInvitation(boolean accepts) {
        invited = false;
        requestAt = System.nanoTime();
        write(out -> out.writeByte(ANSWER_INVITATION).writeIntLE(accepts ? 1 : 0));
    }

    /** Called on the event loop. */
    boolean isInParty() {
        return inParty;
    }

    long adena() {
        return counts(bag()).getOrDefault(SeededItems.ADENA, 0L);
    }

    /** Called on the event loop of a bot that rests. */
    /** Nobody else has a part in it, and the laws let a piece of food go. */
    void destroyOnePetFood() {
        bag().values().stream()
                .filter(item -> item.templateId() == SeededItems.PET_FOOD)
                .findFirst()
                .ifPresent(food -> write(new CDestroyItem(food.objectId(), 1)::write));
    }

    long petFood() {
        return counts(bag()).getOrDefault(SeededItems.PET_FOOD, 0L);
    }

    void dropAdena(long count) {
        drop(held(SeededItems.ADENA).objectId(), count);
    }

    /** Object ids. */
    Set<Integer> adenaOnTheGround() {
        return ground().values().stream()
                .filter(item -> item.templateId() == SeededItems.ADENA)
                .map(GroundItem::objectId)
                .collect(Collectors.toSet());
    }

    private HeldItem held(int templateId) {
        return bag().values().stream()
                .filter(item -> item.templateId() == templateId)
                .findFirst()
                .orElseThrow();
    }

    /** Called on the event loop of a bot that rests. */
    void requestTradeWith(CrashBot partner) {
        // Too far away the server refuses a trade, and bots walk to merchants and dropped items.
        send(new MoveTo(partner.position()));
        awaitedPartner = partner.objectId();
        partner.awaitedPartner = objectId();
        requestAt = System.nanoTime();
        write(out -> out.writeByte(TRADE_REQUEST).writeIntLE(partner.objectId()));
    }

    /** Called on the event loop of a bot that rests. For a while it sells some pieces of its largest stack of goods. */
    void sellPartOfAStack() {
        largestStackOfGoods().ifPresent(stack -> {
            openToSell(List.of(line(stack)), false);
            storeTurns = MIN_STORE_TURNS;
        });
    }

    /**
     * Called on the event loop of a bot that rests. The store stays open until {@link #endStore}, or until it has sold out.
     *
     * @return the template of what it sells
     */
    int sellOnePiece() {
        final HeldItem stack = largestStackOfGoods().orElseThrow();
        openToSell(List.of(line(stack).toBuilder().count(1).build()), false);
        storeTurns = Integer.MAX_VALUE;
        return stack.templateId();
    }

    /** Called on the event loop. */
    void endStore() {
        closeStore();
        forgetStore();
    }

    /** Called on the event loop once the store has sold out. It tells the server nothing: that has closed the store itself. */
    void forgetStore() {
        storeTurns = 0;
        seatedWithoutStoreSince = 0;
    }

    /** Called on the event loop. The bot leaves in the moment goods and adena of its next purchase have changed hands. */
    void leaveAfterPurchase() {
        leavesAfterPurchase = true;
    }

    /** Called on the event loop of a bot that rests. */
    void buyFrom(CrashBot seller) {
        visitOneOf(stores().stream().filter(owner -> owner == seller.objectId()).toList());
    }

    /** Called on the event loop of a bot that rests. It leaves once the pieces and the fee are gone from its bag. */
    void putPartOfAStackAwayAndLeave() {
        errand.addAll(open(Window.CLAN_DEPOSIT));
        errand.add(() -> {
            final HeldItem stack = stack(bag());
            if (stack == null || !isOpenForDeposit(Window.CLAN_DEPOSIT)) {
                return;
            }
            final long pieces = someOf(stack);
            // One template when the stack is adena itself.
            leavesWith = held(new HashSet<>(List.of(stack.templateId(), SeededItems.ADENA)));
            leavesWith.merge(stack.templateId(), -pieces, Long::sum);
            leavesWith.merge(SeededItems.ADENA, (long) -ItemLaws.WAREHOUSE_FEE, Long::sum);
            journal.askedToPutIn(account(), stack.templateId(), clanWarehouse, pieces);
            write(out -> out.writeByte(DEPOSIT)
                    .writeIntLE(1)
                    .writeIntLE(stack.objectId())
                    .writeLongLE(pieces));
        });
    }

    /** Called on the event loop of a bot that rests. */
    void sendFreight() {
        visitFreightMerchant();
    }

    /** Called on the event loop. Another client plays the character now. */
    void isReplaced() {
        left = true;
    }

    /** Before {@link #enter}. Run on the event loop right after the client has asked for its character. */
    void whenChoosingCharacter(Runnable action) {
        whenChoosingCharacter = action;
    }

    /** Called on the event loop, once all bots are in the world. */
    void play(List<CrashBot> bots, Journal journal, Duties duties, Round round) {
        this.duties = duties;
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
        // An owner who comes back sees what the character got while nobody played it.
        templates(bag()).forEach(templateId -> journal.seen(templateId, self));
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
    boolean hasLeft() {
        return left;
    }

    /** Called on the event loop. */
    void stopPlaying() {
        playing = false;
    }

    /** A connection the server cuts is no error of the bot: it does so when a second client comes. */
    @Override
    public void failed(Throwable cause) {
        if (!(cause instanceof IOException)) {
            broken = cause;
        }
        super.failed(cause);
    }

    /** Whoever waits for a bot that is broken would wait in vain. */
    void assertNotBroken() {
        if (broken != null) {
            throw new AssertionError(account() + " is broken", broken);
        }
    }

    private void turnLater() {
        final int pause = resting && storeTurns == 0
                ? random.nextInt(MIN_REST_PAUSE_MS, MIN_PAUSE_MS)
                : random.nextInt(MIN_PAUSE_MS, MAX_PAUSE_MS);
        // A scheduled task keeps its exception to itself, and the bot would only fall silent.
        loop.schedule(this::turn, pause, TimeUnit.MILLISECONDS).addListener(turn -> {
            if (!turn.isSuccess()) {
                failed(new IllegalStateException("The turn of " + unfinished(), turn.cause()));
            }
        });
    }

    private void turn() {
        if (!playing || left || stopped().isDone()) {
            return;
        }
        if (deposit != null || mailUnanswered) {
            if (System.nanoTime() - askedAt > (takesBack ? LATE_ANSWER_NANOS : ANSWER_NANOS)) {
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
            final int requester = tradeRequester;
            tradeRequester = 0;
            final boolean free = errand.isEmpty() && storeTurns == 0 && !leavesNow;
            final int answer = free && (!resting || requester == awaitedPartner) ? 1 : 0;
            requestAt = System.nanoTime();
            write(out -> out.writeByte(ANSWER_TRADE_REQUEST).writeIntLE(answer));
        } else if (storeTurns > 0) {
            keepStore();
        } else if (isSeated()) {
            awaitStanding();
        } else if (leavesNow) {
            if (answersLeft > 0) {
                askForAnAnswer();
            } else if (isFree()) {
                goOut();
                return;
            }
        } else if (!errand.isEmpty()) {
            errand.poll().run();
        } else if (leavesAsTrader && !letterUnderway) {
            if (crafter) {
                openWorkshop(SeededItems.ARROWS);
            } else {
                openToSell(false);
            }
            bagWithStore = Map.copyOf(bag());
            tradersStore = true;
            storeTurns = OPENING_TURNS;
        } else if (!leavesAsTrader) {
            act();
        }
        turnLater();
    }

    /**
     * What it asked for before may still take an item out of the bag, and not every request has an answer of its own. The
     * server handles them in their order, so all of them are done when it answers this one.
     */
    private void askForAnAnswer() {
        if (answersLeft > 0 && !answerAsked && isFree()) {
            answerAsked = true;
            write(out -> out.writeByte(SHOW_MAP));
        }
    }

    private void act() {
        if (resting) {
            askForAnAnswer();
            return;
        }
        final List<Duty> left = duties.left();
        if (duties.isTradersFirst() && random.nextBoolean()) {
            visitStore();
        } else if (!left.isEmpty() && random.nextBoolean()) {
            attempt(left.get(random.nextInt(left.size())));
        } else {
            switch (random.nextInt(takesBack ? 14 : 19)) {
                case 0, 1, 2, 3 -> requestTrade();
                case 4, 5 -> dropOne();
                case 6, 7 -> {
                    if (petSummoned && random.nextBoolean()) {
                        letPetPickUp(oneOnTheGround());
                    } else {
                        pickUpOne();
                    }
                }
                case 10, 11 -> useMail();
                case 12, 13 -> visitStore();
                case 14 -> openStore();
                case 15 -> visit(Window.DEPOSIT, Window.WITHDRAW, warehouse);
                case 16 -> visit(Window.CLAN_DEPOSIT, Window.CLAN_WITHDRAW, clanWarehouse);
                case 17 -> visitFreightMerchant();
                case 18 -> makeSomething();
                default -> usePet();
            }
        }
    }

    /** What it takes may be missing, and then this turn goes into providing it. */
    private void attempt(Duty duty) {
        switch (duty) {
            case EXCHANGE -> requestTrade();
            case DROP -> drop(whole(bag()));
            case PICK_UP -> {
                if (oneOnTheGround() == null) {
                    drop(whole(bag()));
                } else {
                    pickUpOne();
                }
            }
            case GIVE_TO_PET -> withPet(() -> giveToPet(whole(bag())));
            case TAKE_FROM_PET ->
                withPet(() -> {
                    final HeldItem carried = whole(petBag);
                    if (carried == null) {
                        giveToPet(whole(bag()));
                    } else {
                        takeFromPet(carried);
                    }
                });
            case LET_PET_PICK_UP ->
                withPet(() -> {
                    final GroundItem item = oneOnTheGround();
                    if (item == null) {
                        drop(whole(bag()));
                    } else {
                        letPetPickUp(item);
                    }
                });
            case FEED_PET -> withPet(this::feedPet);
            case CALL_PET_BACK ->
                withPet(() -> {
                    if (petBag.isEmpty()) {
                        giveToPet(whole(bag()));
                    } else {
                        sendPetBack();
                    }
                });
            case DEPOSIT, WITHDRAW -> visit(Window.DEPOSIT, Window.WITHDRAW, warehouse);
            case DEPOSIT_FOR_CLAN, WITHDRAW_FROM_CLAN ->
                visit(Window.CLAN_DEPOSIT, Window.CLAN_WITHDRAW, clanWarehouse);
            case SEND_FREIGHT -> visitFreightMerchant();
            case SEND_MAIL -> sendMail();
            case RECEIVE_MAIL -> withReceived(_ -> true, this::takeOut);
            case RETURN_MAIL -> withReceived(Letter::returnable, this::sendBack);
            case CANCEL_MAIL -> {
                askForSent();
                errand.add(() -> pickOrSend(sent(), this::takeBack));
            }
            case BUY_FROM_STORE -> visitOrOpen(() -> openToSell(false));
            case BUY_PACKAGE -> visitOrOpen(() -> openToSell(true));
            case SELL_TO_STORE -> visitOrOpen(this::openToBuy);
            case ORDER_IN_WORKSHOP -> {
                if (crafter) {
                    openStore();
                } else {
                    visitOneOf(workshops());
                }
            }
            case CRAFT_FOR_ONESELF -> {
                if (crafter) {
                    makeSomething();
                }
            }
            case EXCHANGE_WITH_NPC -> {
                if (!crafter) {
                    makeSomething();
                }
            }
        }
    }

    private void withPet(Runnable action) {
        if (petSummoned) {
            action.run();
        } else {
            usePet();
        }
    }

    private void withReceived(Predicate<Letter> suitable, Consumer<Letter> action) {
        askForReceived();
        errand.add(() -> pickOrSend(
                received() == null ? null : received().stream().filter(suitable).toList(), action));
    }

    private void pickOrSend(List<Letter> letters, Consumer<Letter> action) {
        if (letters != null && letters.isEmpty()) {
            sendMail();
        } else {
            pick(letters, action);
        }
    }

    /** Most visit, or everybody would sit in a store of its own. */
    private void visitOrOpen(Runnable open) {
        if (crafter) {
            visitStore();
        } else if (random.nextInt(4) == 0) {
            open.run();
            storeTurns = MIN_STORE_TURNS;
        } else {
            visitStore();
        }
    }

    @Override
    protected void mailSettled(Duty duty) {
        letterUnderway = false;
        done(duty);
    }

    /** A bot that does not play yet has no duties. */
    private void done(Duty duty) {
        if (duties != null) {
            duties.done(duty);
        }
    }

    @Override
    protected void soldInStore(SaleKind kind) {
        done(
                switch (kind) {
                    case FROM_A_STORE -> Duty.BUY_FROM_STORE;
                    case FROM_A_STORE_AS_PACKAGE -> Duty.BUY_PACKAGE;
                    case INTO_A_STORE -> Duty.SELL_TO_STORE;
                    case IN_A_WORKSHOP -> Duty.ORDER_IN_WORKSHOP;
                });
        if (leavesAfterPurchase) {
            leaveNow();
        }
    }

    private void requestTrade() {
        final CrashBot partner = others.get(random.nextInt(others.size()));
        tradeAsked = true;
        tradeAskedAt = System.nanoTime();
        requestAt = System.nanoTime();
        write(out -> out.writeByte(TRADE_REQUEST).writeIntLE(partner.objectId()));
    }

    private void trade() {
        trade.turns++;
        // One it said yes to before it was told to rest may open afterwards.
        final boolean untold = resting && trade.partner.objectId() != awaitedPartner;
        if (leavesNow || untold) {
            write(out -> out.writeByte(TRADE_CONFIRM).writeIntLE(0));
        } else if (trade.turns == 1) {
            offer();
        } else if (!resting && random.nextInt(20) == 0) {
            write(out -> out.writeByte(TRADE_CONFIRM).writeIntLE(0));
        } else if (!trade.confirmed && (!resting || trade.turns > TURNS_TO_OFFER)) {
            trade.confirmed = true;
            trade.offered.forEach(templateId -> journal.requested(templateId, trade.partner.self));
            write(out -> out.writeByte(TRADE_CONFIRM).writeIntLE(1));
        }
    }

    private void offer() {
        final HeldItem wanted = nextOffer == 0 ? null : oneOf(bag(), Set.of(nextOffer));
        if (wanted != null) {
            trade.offered.add(wanted.templateId());
            addToTrade(wanted, 1);
        }
        for (int left = offersOnlyThat ? 0 : random.nextInt(1, 4); left > 0; left--) {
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
            requestAt = System.nanoTime();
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
            pickUpAsked = item.objectId();
            pickUpAskedAt = System.nanoTime();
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
            errand.add(() -> withdraw(shelfHolder));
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
        journal.askedToPutIn(account(), item.templateId(), to, 1);
        final long pieces = stack == null ? 0 : someOf(stack);
        if (stack != null) {
            journal.askedToPutIn(account(), stack.templateId(), to, pieces);
        }
        deposit = new Deposit(item.templateId(), to);
        askedAt = System.nanoTime();
        write(out -> {
            out.writeByte(DEPOSIT).writeIntLE(stack == null ? 1 : 2);
            out.writeIntLE(item.objectId()).writeLongLE(1);
            if (stack != null) {
                out.writeIntLE(stack.objectId()).writeLongLE(pieces);
            }
        });
    }

    private void withdraw(Holder from) {
        final HeldItem item = random.nextInt(3) == 0 ? stack(shelf()) : whole(shelf());
        if (item != null) {
            requested(item.templateId(), self);
            journal.askedToTakeOut(item.templateId(), from);
            write(out -> out.writeByte(WITHDRAW)
                    .writeIntLE(1)
                    .writeIntLE(item.objectId())
                    .writeLongLE(someOf(item)));
        }
    }

    private void openStore() {
        if (crafter) {
            openWorkshop(SeededItems.ARROWS);
        } else if (random.nextInt(3) == 0) {
            openToBuy();
        } else {
            openToSell(random.nextInt(4) == 0);
        }
        storeTurns = random.nextInt(MIN_STORE_TURNS, MAX_STORE_TURNS);
    }

    private void openToSell(boolean packaged) {
        final Map<Integer, StoreLine> lines = new LinkedHashMap<>();
        for (int left = random.nextInt(1, 3); left > 0; left--) {
            final HeldItem item = goodsOnlySold ? oneOf(bag(), goodsOfStores()) : whole(bag());
            if (item != null) {
                lines.put(item.objectId(), line(item));
            }
        }
        final HeldItem stack = largestStackOfGoods().orElse(null);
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
        openToSell(List.copyOf(lines.values()), packaged);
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

    private Optional<HeldItem> largestStackOfGoods() {
        return bag().values().stream()
                .filter(item -> goodsOfStores().contains(item.templateId()))
                .max(Comparator.comparingLong(HeldItem::count));
    }

    private Set<Integer> goodsOfStores() {
        return goodsOnlySold
                ? SeededItems.PRICES.keySet()
                : allStackableTemplates.stream()
                        .filter(templateId -> templateId != SeededItems.ADENA)
                        .collect(Collectors.toSet());
    }

    /** The server makes who has no store any more stand up. The bot does not ask for it, or it would hide a missing one. */
    private void awaitStanding() {
        if (seatedWithoutStoreSince == 0) {
            seatedWithoutStoreSince = System.nanoTime();
        } else if (System.nanoTime() - seatedWithoutStoreSince > SEATED_WITHOUT_STORE_NANOS) {
            throw new IllegalStateException("still seated although its store is closed");
        }
    }

    private void keepStore() {
        seatedWithoutStoreSince = 0;
        storeTurns--;
        if (storeTurns > 0) {
            return;
        }
        if (tradersStore) {
            left = true;
            logOutWithStore();
        } else if (crafter) {
            closeWorkshop();
        } else {
            closeStore();
        }
    }

    private void visitStore() {
        final Set<Integer> present = others.stream().map(GameClient::objectId).collect(Collectors.toSet());
        visitOneOf(stores().stream()
                .filter(owner -> !duties.isTradersFirst() || !present.contains(owner))
                .toList());
    }

    private void visitOneOf(List<Integer> stores) {
        if (!stores.isEmpty()) {
            final int owner = stores.get(random.nextInt(stores.size()));
            errand.addAll(look(owner));
            errand.add(() -> {});
            errand.add(() -> deal(owner));
        }
    }

    private void deal(int owner) {
        final Workshop workshop = shownWorkshop();
        if (workshop != null
                && workshop.ownerObjectId() == owner
                && workshop.recipeId() == SeededItems.ARROWS.id()
                && workshop.price() == SeededItems.ARROWS.price()) {
            order(owner, SeededItems.ARROWS);
            return;
        }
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
                        takeOut(letter);
                    }
                }));
            }
            default -> sendMail();
        }
    }

    private void pick(List<Letter> letters, Consumer<Letter> action) {
        // One at a time, as the answer does not name the letter.
        if (letters != null && !letters.isEmpty() && !letterUnderway) {
            final Letter letter = letters.get(random.nextInt(letters.size()));
            requested(letter.templateId(), self);
            letterUnderway = true;
            action.accept(letter);
        }
    }

    private void takeOut(Letter letter) {
        askedOutOfAMail = letter.templateId();
        mailItemArrived = false;
        mailReceived = false;
        takeItems(letter);
    }

    private void sendMail() {
        sendMail(
                others.get(random.nextInt(others.size())),
                random.nextBoolean(),
                random.nextBoolean() ? stack(bag()) : null);
    }

    private void sendMail(CrashBot receiver, boolean paid, HeldItem stack) {
        final HeldItem item = whole(bag());
        // A failed mail and a failed request for a letter have the same answer.
        if (item == null || letterUnderway) {
            return;
        }
        final List<CExSendPost.Attachment> attachments = new ArrayList<>();
        attachments.add(new CExSendPost.Attachment(item.objectId(), 1));
        if (stack != null) {
            attachments.add(new CExSendPost.Attachment(stack.objectId(), someOf(stack)));
        }
        requested(item.templateId(), Holder.MAIL);
        mailed = item.templateId();
        mailUnanswered = true;
        mailAnswer = 0;
        askedAt = System.nanoTime();
        sendMail(CExSendPost.builder()
                .receiverName(receiver.account())
                .cashOnDelivery(paid)
                .subject(String.valueOf(item.templateId()))
                .body("")
                .attachments(attachments)
                .codAdena(paid ? random.nextLong(1, MAX_PAYMENT) : 0)
                .build());
    }

    /**
     * Called on the event loop of a bot that does not play. Sends an item that does not stack, if it has one. Without
     * payment: a payment changes the sender too, and is refused while the server does not know that the mail was sent.
     */
    void mailTo(CrashBot receiver, Journal journal) {
        this.journal = journal;
        sendMail(receiver, false, null);
    }

    @Override
    protected void letterRefused() {
        letterUnderway = false;
    }

    @Override
    protected void receiverBusy() {
        refusedAsBusy = true;
    }

    /** Called on the event loop. Whether the server refused what {@link #takeItemsOf} asked for, as it may at any moment. */
    boolean isRefusedAsBusy() {
        return refusedAsBusy;
    }

    /** Called on the event loop. */
    boolean canTrade() {
        return isIdle() && !left && !hasExchanged();
    }

    /** Called on the event loop. Empty after an exchange, else what is missing and what the server said. */
    String missingExchange() {
        return hasExchanged() ? "" : "still expects %s; %s".formatted(expected, stateAndMessages());
    }

    /** What the server refuses has its reason in a message. */
    String stateAndMessages() {
        return "%s; messages %s, last text %s; %s".formatted(unfinished(), messages, serverText, whereabouts());
    }

    void forgetMessages() {
        messages.clear();
    }

    /** Called on the event loop. What a bot that does not come to rest still waits for. */
    String unfinished() {
        return ("%s: answers left %d, trade %s, requester %d, deposit %s, mail %s, letter %s, pick up %s, store %d, seated %s, errand %d,"
                        + " leaves now %s, has asked to leave %s, leaves with %s and holds %s, last messages %s")
                .formatted(
                        account(),
                        answersLeft,
                        trade != null,
                        tradeRequester,
                        deposit != null,
                        mailUnanswered,
                        letterUnderway,
                        isPickUpUnderway(),
                        storeTurns,
                        isSeated(),
                        errand.size(),
                        leavesNow,
                        left,
                        leavesWith,
                        leavesWith == null ? null : held(leavesWith.keySet()),
                        messages.subList(Math.max(0, messages.size() - 5), messages.size()));
    }

    /** Called on the event loop. {@link #MAIL_ACCEPTED}, the message the server refused the last mail with, or 0 for none. */
    int mailAnswer() {
        return mailAnswer;
    }

    /** Called on the event loop. The template of the item in the last mail. */
    int mailed() {
        return mailed;
    }

    /** Called on the event loop of a bot that does not play, once the list it asked for has this letter. */
    void takeItemsOf(Letter letter, Journal journal) {
        refusedAsBusy = false;
        this.journal = journal;
        requested(letter.templateId(), self);
        takeItems(letter);
    }

    @Override
    protected void mailSent() {
        // When the answer is late, the receiver may have taken the item already.
        journal.moved(mailed, self, Holder.MAIL);
        done(Duty.SEND_MAIL);
        mailUnanswered = false;
        mailAnswer = MAIL_ACCEPTED;
    }

    @Override
    protected void mailRefused(int message) {
        log.info("The mail of {} with item {} was refused with message {}", account(), mailed, message);
        mailAnswer = message;
        mailUnanswered = false;
    }

    /** Called on the event loop. Mails the server neither sent nor refused, as far as the client was told. */
    int mailsWithoutAnswer() {
        return mailsWithoutAnswer;
    }

    /** By object id, what a leaving bot had when it opened its store. */
    Map<Integer, HeldItem> bagWithStore() {
        return bagWithStore;
    }

    /** Called on the event loop. */
    long goodsInStock() {
        return bag().values().stream()
                .filter(item -> goodsOfStores().contains(item.templateId()))
                .mapToLong(HeldItem::count)
                .max()
                .orElse(0);
    }

    /**
     * Called on the event loop of a bot that does not play, with the window open.
     *
     * @return {@code false} when it has nothing to put away
     */
    boolean putAway(Holder shelf, Journal journal) {
        this.journal = journal;
        deposit(shelf);
        return deposit != null;
    }

    /** Called on the event loop. */
    boolean waitsForDeposit() {
        return deposit != null;
    }

    /** Called on the event loop. */
    boolean waitsForMail() {
        return mailUnanswered;
    }

    /** Out of what nobody else gets: a crafter by its recipe, all others at the warehouse keeper. */
    private void makeSomething() {
        if (crafter) {
            write(out -> out.writeByte(CRAFT).writeIntLE(SeededItems.ARROWS.id()));
            return;
        }
        errand.addAll(open(Window.EXCHANGE));
        errand.add(() -> write(out -> {
            out.writeByte(CHOOSE).writeIntLE(SeededItems.EXCHANGE_LIST);
            out.writeIntLE(SeededItems.SCROLL.id() * LINE_OF_A_LIST).writeLongLE(1);
            out.writeZero(ATTRIBUTES_OF_A_LINE);
        }));
    }

    /** Whether what is gone has become what it should: the materials of a customer change in a workshop, never those of the crafter. */
    private boolean hasMade(Recipe recipe, Map<Integer, Long> before) {
        final Map<Integer, Long> now = counts(bag());
        return recipe.changes().entrySet().stream()
                .filter(change -> change.getKey() != SeededItems.ADENA)
                .allMatch(change -> now.getOrDefault(change.getKey(), 0L) - before.getOrDefault(change.getKey(), 0L)
                        == change.getValue());
    }

    private static Map<Integer, Long> counts(Map<Integer, HeldItem> items) {
        return items.values().stream().collect(Collectors.toMap(HeldItem::templateId, HeldItem::count, Long::sum));
    }

    private void visitFreightMerchant() {
        errand.addAll(open(Window.FREIGHT_SEND));
        errand.add(() -> {
            final HeldItem goods = oneOf(bag(), Set.of(SeededItems.FREIGHT));
            if (goods != null && freightReceiver != 0) {
                freightAsked = someOf(goods);
                freightAskedAt = System.nanoTime();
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

    /** Called on the event loop. Pieces of food its pets were seen to eat, on order or by themselves. */
    long eaten() {
        return eaten;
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
        if (random.nextInt(6) == 0) {
            feedPet();
            return;
        }
        if (random.nextInt(12) == 0) {
            sendPetBack();
            return;
        }
        final HeldItem carried = random.nextInt(4) == 0 ? stack(petBag) : whole(petBag);
        if (carried != null && (petBag.size() >= MAX_PET_ITEMS || random.nextBoolean())) {
            takeFromPet(carried);
            return;
        }
        final GroundItem dropped = random.nextBoolean() ? oneOnTheGround() : null;
        if (dropped != null) {
            letPetPickUp(dropped);
            return;
        }
        giveToPet(random.nextInt(4) == 0 ? stack(bag()) : whole(bag()));
    }

    private void feedPet() {
        final HeldItem food = oneOf(petBag, Set.of(SeededItems.PET_FOOD));
        if (food == null) {
            giveToPet(oneOf(bag(), Set.of(SeededItems.PET_FOOD)));
        } else {
            write(out -> out.writeByte(PET_USE_ITEM).writeIntLE(food.objectId()));
        }
    }

    boolean isPetSummoned() {
        return petSummoned;
    }

    boolean isPetDead() {
        return petDead;
    }

    int petObjectId() {
        return petObjectId;
    }

    /** By object id. */
    Map<Integer, HeldItem> petBag() {
        return Collections.unmodifiableMap(petBag);
    }

    /** Called on the event loop of a bot that does not play. The server refuses it for a while after the last time. */
    void callPet() {
        if (!petSummoned) {
            usePet();
        }
    }

    /** Called on the event loop of a bot that does not play. An item that does not stack, and some adena. */
    void loadPet(Journal journal) {
        this.journal = journal;
        giveToPet(whole(bag()));
        giveToPet(oneOf(bag(), Set.of(SeededItems.ADENA)));
    }

    /** Called on the event loop of a bot that does not play. */
    void unloadPet(Journal journal) {
        this.journal = journal;
        petBag.values().forEach(carried -> takeFromPet(carried, carried.count()));
    }

    /** Called on the event loop. */
    void sendPetBack() {
        write(out -> out.writeByte(USE_ACTION)
                .writeIntLE(SEND_PET_BACK)
                .writeIntLE(0)
                .writeByte(0));
    }

    private void takeFromPet(HeldItem carried) {
        takeFromPet(carried, someOf(carried));
    }

    private void takeFromPet(HeldItem carried, long count) {
        requested(carried.templateId(), self);
        write(out -> out.writeByte(GET_ITEM_FROM_PET)
                .writeIntLE(carried.objectId())
                .writeLongLE(count)
                .writeIntLE(0));
    }

    private void giveToPet(HeldItem given) {
        if (given != null) {
            requested(given.templateId(), pet);
            write(out ->
                    out.writeByte(GIVE_ITEM_TO_PET).writeIntLE(given.objectId()).writeLongLE(someOf(given)));
        }
    }

    private void letPetPickUp(GroundItem item) {
        if (item != null) {
            requested(item.templateId(), pet);
            write(out -> out.writeByte(PET_GET_ITEM).writeIntLE(item.objectId()));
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
        final Map<Integer, HeldItem> bagBefore = Map.copyOf(bag());
        final Set<Integer> heldBefore = templates(bagBefore);
        final long goodsBefore = goods();
        super.received(opcode, body);
        checkLosses(bagBefore);
        if (duties != null && hasMade(crafter ? SeededItems.ARROWS : SeededItems.SCROLL, counts(bagBefore))) {
            done(crafter ? Duty.CRAFT_FOR_ONESELF : Duty.EXCHANGE_WITH_NPC);
        }
        reportNew(heldBefore, bag(), self);
        arrived(heldBefore);
        reportDeposited(heldBefore);
        if (freightAsked > 0 && goods() == goodsBefore - freightAsked) {
            freightTold += freightAsked;
            done(Duty.SEND_FREIGHT);
            freightAsked = 0;
        }
        switch (opcode) {
            case DROP_ITEM -> dropped(own.readIntLE(), own.readIntLE(), own.readIntLE());
            case TRADE_REQUESTED -> tradeRequester = own.readIntLE();
            case INVITED -> invited = true;
            case PARTY, MEMBER_JOINED -> inParty = true;
            // Of two there is none left when one goes.
            case PARTY_CLOSED, MEMBER_LEFT -> inParty = false;
            case MAP -> {
                if (answerAsked) {
                    answerAsked = false;
                    answersLeft--;
                    if (leavesNow && !left) {
                        askForAnAnswer();
                        if (answersLeft == 0 && isFree()) {
                            goOut();
                        }
                    }
                }
            }
            case TRADE_STARTED -> {
                tradeAsked = false;
                tradeStarted(own.readIntLE());
            }
            case TRADE_OTHER_ADDED -> otherAdded(own);
            case TRADE_ENDED -> trade = null;
            // The end of a trade looks the same whether it went through or not.
            case SYSTEM_MESSAGE -> {
                final int message = own.readIntLE();
                messages.add(message);
                if (message == SERVER_TEXT) {
                    own.skipBytes(2 * Integer.BYTES); // one parameter, a text
                    serverText = Wire.readString(own);
                }
                if (message == TRADE_SUCCESSFUL) {
                    exchangeSuccessful = true;
                    endInstructions();
                }
                tradeAsked &= message != TRADE_DENIED;
                mailReceived |= message == MAIL_RECEIVED;
                letterUnderway &= message != MAIL_RECEIVED;
                exchangedOrReceived();
            }
            case FREIGHT_RECEIVERS -> freightReceiver = own.readIntLE() > 0 ? own.readIntLE() : 0;
            case PET_INFO -> {
                own.skipBytes(Integer.BYTES); // kind of summon
                petObjectId = own.readIntLE();
                petSummoned = true;
            }
            case PET_DELETE -> {
                petSummoned = false;
                petLeftWith = petDead || petBag.isEmpty() ? null : counts(petBag);
                petDead = false;
                petBag.clear();
            }
            case DIE -> petDead |= own.readIntLE() == petObjectId;
            case SKILL_USED -> {
                final boolean ofPet = own.readIntLE() == petObjectId;
                own.skipBytes(Integer.BYTES); // target
                if (ofPet && own.readIntLE() == SeededItems.EATING) {
                    eaten++;
                    done(Duty.FEED_PET);
                }
            }
            case PET_ITEM_LIST -> {
                petBagChanged(() -> replace(petBag, own));
                if (petLeftWith != null) {
                    if (counts(petBag).equals(petLeftWith)) {
                        done(Duty.CALL_PET_BACK);
                    }
                    petLeftWith = null;
                }
            }
            case PET_INVENTORY_UPDATE -> petBagChanged(() -> update(petBag, own));
            default -> {}
        }
        if (left || leavesNow) {
            return;
        }
        final Set<Integer> held = templates(bag());
        if (leavesAfterExchange && hasExchanged()
                || leavesWith != null && leavesWith.equals(held(leavesWith.keySet()))) {
            leaveNow();
        } else if (leavesOnceItGave && !held.containsAll(heldBefore)
                || leavesOnceItGot && !heldBefore.containsAll(held)) {
            leaveOnceAnswered();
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

    /** An item is only exchanged or received once the client has it, whatever the server says. */
    private void arrived(Set<Integer> heldBefore) {
        final Set<Integer> held = templates(bag());
        held.removeAll(heldBefore);
        exchangeArrived |= expected.removeAll(held);
        mailItemArrived |= held.contains(askedOutOfAMail);
        exchangedOrReceived();
    }

    private void exchangedOrReceived() {
        if (exchangeArrived && exchangeSuccessful) {
            done(Duty.EXCHANGE);
        }
        if (mailItemArrived && mailReceived) {
            done(Duty.RECEIVE_MAIL);
        }
    }

    private void tradeStarted(int partnerObjectId) {
        expected.clear();
        exchangeArrived = false;
        exchangeSuccessful = false;
        others.stream()
                .filter(other -> other.objectId() == partnerObjectId)
                .findFirst()
                .ifPresent(partner -> trade = new Trade(partner));
    }

    private void otherAdded(ByteBuf body) {
        body.skipBytes(2 * Short.BYTES + Integer.BYTES); // number of items, kind of item, object id
        final int templateId = body.readIntLE();
        requested(templateId, self);
        if (wholeTemplates.contains(templateId)) {
            expected.add(templateId);
        }
    }

    private void petBagChanged(Runnable change) {
        final Set<Integer> before = templates(petBag);
        change.run();
        reportNew(before, petBag, pet);
    }

    /** At any time, not only at rest: the server may take nothing out of a bag that no bot asked for. */
    private void checkLosses(Map<Integer, HeldItem> before) {
        if (journal == null) {
            return;
        }
        final Set<Integer> held = templates(bag());
        before.values().stream()
                .filter(item -> wholeTemplates.contains(item.templateId()) && !held.contains(item.templateId()))
                .filter(item -> !journal.isAskedAway(item.templateId(), self, LONGEST_WAY))
                .findFirst()
                .ifPresent(item -> broken = new UnaskedLoss(
                        item.objectId(),
                        "%s has left the bag of %s and no bot asked for it: %s"
                                .formatted(item, account(), journal.line(item.templateId()))));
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
