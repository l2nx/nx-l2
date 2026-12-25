/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.managers.games;

import static app.l2nx.highfive.repository.LegacyValues.epochMillisOrZero;
import static app.l2nx.highfive.repository.LegacyValues.instantOrNull;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.TemplatePartWriter;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.chat.view.ServerLineShown;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.minigame.LotterySettings;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.item.model.LotteryTicket;
import app.l2nx.highfive.repository.minigame.LotteryRepository;
import app.l2nx.highfive.repository.minigame.model.Lottery;
import it.unimi.dsi.fastutil.ints.Int2ObjectRBTreeMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectSortedMap;
import java.util.Calendar;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@SingleWriter
public class LotteryManager {
    public static final long SECOND = 1000;
    public static final long MINUTE = 60000;

    private static final int TICKET_ITEM_ID = 4442;

    // Not volatile: the bean exists before the world loop starts, and the loop's inbox hand-off publishes it.
    private static LotteryManager instance;

    private static final UUID AGGREGATE_ID = AggregateIds.named(LotteryAggregate.TYPE);

    private final LotteryRepository lotteryRepository;
    private final ItemRepository itemRepository;
    private final BackgroundQueries queries;
    private final JdbcAggregateOperations template;

    // Every lottery by number: the draws of the finished ones answer the tickets players keep.
    private final Int2ObjectSortedMap<Lottery> lotteries = new Int2ObjectRBTreeMap<>();

    protected int id;

    protected long prize;

    protected boolean sellableTickets;

    protected boolean started;

    protected long endDate;

    public LotteryManager(
            LotteryRepository lotteryRepository,
            ItemRepository itemRepository,
            BackgroundQueries queries,
            JdbcAggregateOperations template) {
        this.lotteryRepository = lotteryRepository;
        this.itemRepository = itemRepository;
        this.queries = queries;
        this.template = template;
        instance = this;
    }

    public int getId() {
        WorldPartition.assertOwner();
        return id;
    }

    public long getPrize() {
        WorldPartition.assertOwner();
        return prize;
    }

    public boolean isSellableTickets() {
        WorldPartition.assertOwner();
        return sellableTickets;
    }

    public boolean isStarted() {
        WorldPartition.assertOwner();
        return started;
    }

    public long getEndDate() {
        WorldPartition.assertOwner();
        return endDate;
    }

    @StartupPass
    public void load() {
        WorldPartition.assertOwner();
        id = 1;
        final LotterySettings settings = GameSettings.LOTTERY.get();
        prize = settings.firstPrize();
        sellableTickets = false;
        started = false;
        endDate = ClockBridge.wallMillis();
        if (!settings.enabled()) {
            return;
        }

        // Read once at startup; the rows read are the first saved-rows of the aggregate.
        final List<Lottery> stored = lotteryRepository.findAll();
        stored.forEach(lottery -> lotteries.put(lottery.id(), lottery));
        WorldPartition.writeBehind()
                .register(new LotteryAggregate(
                        AGGREGATE_ID,
                        List.of(AggregatePart.keyed(
                                "lotteries",
                                stored,
                                this::lotteryRows,
                                Lottery::id,
                                new TemplatePartWriter<>(template),
                                lotteryRepository::findAll))));
        (new startLottery()).run();
    }

    public List<Lottery> lotteryRows() {
        WorldPartition.assertOwner();
        return List.copyOf(lotteries.values());
    }

    /** The prize is a state the ticket buys: inside its move it commits with the price. */
    public void increasePrize(long count) {
        WorldPartition.assertOwner();
        prize += count;
        lotteries.put(
                id,
                lotteries.get(id).toBuilder()
                        .prizePool(prize)
                        .nextPrizePool(prize)
                        .build());
        WorldPartition.writeBehind().join(AGGREGATE_ID);
    }

    private class startLottery implements Runnable {
        protected startLottery() {}

        @Override
        public void run() {
            final Lottery row = lotteries.isEmpty() ? null : lotteries.get(lotteries.lastIntKey());
            if (row != null) {
                if (row.finished()) {
                    prize = row.nextPrizePool();
                } else {
                    id = row.id();
                    prize = row.prizePool();
                    LotteryManager.this.endDate = epochMillisOrZero(row.endsAt());
                    if (LotteryManager.this.endDate <= (ClockBridge.wallMillis() + (2 * MINUTE))) {
                        (new finishLottery()).run();
                        return;
                    }

                    if (LotteryManager.this.endDate > ClockBridge.wallMillis()) {
                        started = true;
                        WorldPartition.loop()
                                .schedule(
                                        new finishLottery(),
                                        LotteryManager.this.endDate - ClockBridge.wallMillis(),
                                        TimeUnit.MILLISECONDS);
                        if (LotteryManager.this.endDate > (ClockBridge.wallMillis() + (12 * MINUTE))) {
                            sellableTickets = true;
                            WorldPartition.loop()
                                    .schedule(
                                            new stopSellingTickets(),
                                            LotteryManager.this.endDate - ClockBridge.wallMillis() - (10 * MINUTE),
                                            TimeUnit.MILLISECONDS);
                        }
                        return;
                    }
                }
            }

            final Calendar finishtime = ClockBridge.calendar();
            finishtime.setTimeInMillis(LotteryManager.this.endDate);
            finishtime.set(Calendar.MINUTE, 0);
            finishtime.set(Calendar.SECOND, 0);
            if (finishtime.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY) {
                finishtime.set(Calendar.HOUR_OF_DAY, 19);
                LotteryManager.this.endDate = finishtime.getTimeInMillis();
                LotteryManager.this.endDate += 604800000;
            } else {
                finishtime.set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY);
                finishtime.set(Calendar.HOUR_OF_DAY, 19);
                LotteryManager.this.endDate = finishtime.getTimeInMillis();
            }

            id = lotteries.isEmpty() ? 1 : lotteries.lastIntKey() + 1;
            lotteries.put(
                    id,
                    Lottery.builder()
                            .id(id)
                            .endsAt(instantOrNull(LotteryManager.this.endDate))
                            .prizePool(prize)
                            .nextPrizePool(prize)
                            .build());

            sellableTickets = true;
            started = true;
            World.broadcastToAllOnlinePlayers(ServerLineShown.announcing(ServerText.LOTTERY_TICKETS_ON_SALE)
                    .number(id)
                    .build());

            final long endDate = LotteryManager.this.endDate - ClockBridge.wallMillis();
            WorldPartition.loop()
                    .schedule(new stopSellingTickets(), Math.max(endDate - (10 * MINUTE), 0), TimeUnit.MILLISECONDS);
            WorldPartition.loop().schedule(new finishLottery(), Math.max(endDate, 0), TimeUnit.MILLISECONDS);
        }
    }

    private class stopSellingTickets implements Runnable {
        protected stopSellingTickets() {}

        @Override
        public void run() {
            sellableTickets = false;
            World.broadcastToAllOnlinePlayers(
                    MessageShown.of(MessageKey.LOTTERY_TICKET_SALES_HAVE_BEEN_TEMPORARILY_SUSPENDED));
        }
    }

    private class finishLottery implements Runnable {
        protected finishLottery() {}

        @Override
        public void run() {
            final int[] luckynums = new int[5];
            int luckynum = 0;
            for (int i = 0; i < 5; i++) {
                boolean found = true;

                while (found) {
                    luckynum = ClockBridge.random().nextInt(20) + 1;
                    found = false;
                    for (int j = 0; j < i; j++) {
                        if (luckynums[j] == luckynum) {
                            found = true;
                        }
                    }
                }

                luckynums[i] = luckynum;
            }

            int enchant = 0;
            int type2 = 0;
            for (int i = 0; i < 5; i++) {
                if (luckynums[i] < 17) {
                    enchant += 1 << (luckynums[i] - 1);
                } else {
                    type2 += 1 << (luckynums[i] - 17);
                }
            }

            // The tickets are rows of every character, loaded or not: sales stopped ten minutes before, so the rows of
            // the last tickets are stored by the time the draw reads them.
            final int lotteryId = id;
            final int drawnEnchant = enchant;
            final int drawnType2 = type2;
            // Tried again until it answers: without the tickets the draw pays nobody.
            queries.runUntilAnswered(
                    () -> itemRepository.findLotteryTickets(TICKET_ITEM_ID, lotteryId),
                    WorldPartition::offer,
                    tickets -> finish(lotteryId, drawnEnchant, drawnType2, tickets));
        }
    }

    private void finish(int lotteryId, int enchant, int type2, List<LotteryTicket> tickets) {
        int count1 = 0;
        int count2 = 0;
        int count3 = 0;
        int count4 = 0;

        for (LotteryTicket ticket : tickets) {
            int curenchant = ticket.enchantLevel() & enchant;
            int curtype2 = ticket.customType2() & type2;
            if ((curenchant == 0) && (curtype2 == 0)) {
                continue;
            }

            int count = 0;
            for (int i = 1; i <= 16; i++) {
                final int val = curenchant / 2;
                if (val != Math.round((double) curenchant / 2)) {
                    count++;
                }

                final int val2 = curtype2 / 2;
                if (val2 != ((double) curtype2 / 2)) {
                    count++;
                }

                curenchant = val;
                curtype2 = val2;
            }

            if (count == 5) {
                count1++;
            } else if (count == 4) {
                count2++;
            } else if (count == 3) {
                count3++;
            } else if (count > 0) {
                count4++;
            }
        }
        final LotterySettings settings = GameSettings.LOTTERY.get();

        final long prize4 = count4 * settings.prizeOfFewer();
        long prize1 = 0;
        long prize2 = 0;
        long prize3 = 0;
        if (count1 > 0) {
            prize1 = (long) (((prize - prize4) * settings.shareOfFive()) / count1);
        }

        if (count2 > 0) {
            prize2 = (long) (((prize - prize4) * settings.shareOfFour()) / count2);
        }

        if (count3 > 0) {
            prize3 = (long) (((prize - prize4) * settings.shareOfThree()) / count3);
        }

        // Each of the first three is for one winner, the fourth for all together.
        final long newprize = prize - ((prize1 * count1) + (prize2 * count2) + (prize3 * count3) + prize4);
        MessageShownBuilder sm;
        if (count1 > 0) {
            sm = MessageShown.builder(
                    MessageKey
                            .THE_PRIZE_AMOUNT_FOR_THE_WINNER_OF_LOTTERY_S1_IS_S2_ADENA_WE_HAVE_S3_FIRST_PRIZE_WINNERS);
            sm.number(id);
            sm.number(prize);
            sm.number(count1);
        } else {
            sm = MessageShown.builder(
                    MessageKey
                            .THE_PRIZE_AMOUNT_FOR_LUCKY_LOTTERY_S1_IS_S2_ADENA_THERE_WAS_NO_FIRST_PRIZE_WINNER_IN_THIS_DRAWING_THEREFORE_THE_JACKPOT_WILL_BE_ADDED_TO_THE_NEXT_DRAWING);
            sm.number(id);
            sm.number(prize);
        }

        World.broadcastToAllOnlinePlayers(sm.build());

        lotteries.put(
                lotteryId,
                lotteries.get(lotteryId).toBuilder()
                        .prizePool(prize)
                        .nextPrizePool(newprize)
                        .finished(true)
                        .winningMask1(enchant)
                        .winningMask2(type2)
                        .firstPrize(prize1)
                        .secondPrize(prize2)
                        .thirdPrize(prize3)
                        .build());

        WorldPartition.loop().schedule(new startLottery(), MINUTE, TimeUnit.MILLISECONDS);

        started = false;
    }

    public int[] decodeNumbers(int enchantValue, int type2Value) {
        WorldPartition.assertOwner();
        final int[] res = new int[5];
        int id = 0;
        int nr = 1;

        int enchant = enchantValue;
        while (enchant > 0) {
            final int val = enchant / 2;
            if (val != ((double) enchant / 2)) {
                res[id] = nr;
                id++;
            }

            enchant /= 2;
            nr++;
        }

        nr = 17;

        int type2 = type2Value;
        while (type2 > 0) {
            final int val = type2 / 2;
            if (val != ((double) type2 / 2)) {
                res[id] = nr;
                id++;
            }

            type2 /= 2;
            nr++;
        }

        return res;
    }

    public long[] checkTicket(Item item) {
        WorldPartition.assertOwner();
        return checkTicket(item.getCustomType1(), item.getEnchantLevel(), item.getCustomType2());
    }

    public long[] checkTicket(int id, int enchant, int type2) {
        WorldPartition.assertOwner();
        final long[] res = {0, 0};
        final Lottery draw = lotteries.get(id);
        if ((draw != null) && draw.finished()) {
            int curenchant = draw.winningMask1() & enchant;
            int curtype2 = draw.winningMask2() & type2;
            if ((curenchant == 0) && (curtype2 == 0)) {
                return res;
            }

            int count = 0;
            for (int i = 1; i <= 16; i++) {
                final int val = curenchant / 2;
                if (val != Math.round((double) curenchant / 2)) {
                    count++;
                }

                final int val2 = curtype2 / 2;
                if (val2 != ((double) curtype2 / 2)) {
                    count++;
                }

                curenchant = val;
                curtype2 = val2;
            }

            switch (count) {
                case 0: {
                    break;
                }
                case 5: {
                    res[0] = 1;
                    res[1] = draw.firstPrize();
                    break;
                }
                case 4: {
                    res[0] = 2;
                    res[1] = draw.secondPrize();
                    break;
                }
                case 3: {
                    res[0] = 3;
                    res[1] = draw.thirdPrize();
                    break;
                }
                default: {
                    res[0] = 4;
                    res[1] = GameSettings.LOTTERY.get().prizeOfFewer();
                }
            }
        }

        return res;
    }

    // TODO: callers receive the bean through their constructor (#41).
    public static LotteryManager getInstance() {
        WorldPartition.assertOwner();
        final LotteryManager current = instance;
        if (current == null) {
            throw new IllegalStateException("LotteryManager is used before the Spring context created it.");
        }
        return current;
    }
}
