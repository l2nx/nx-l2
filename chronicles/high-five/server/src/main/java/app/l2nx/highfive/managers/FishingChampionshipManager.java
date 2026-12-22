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
package app.l2nx.highfive.managers;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.TemplatePartWriter;
import app.l2nx.highfive.character.CharacterRowHolder;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Folk;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.html.DialogWindows;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SystemMessage;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.world.FishingChampionshipRepository;
import app.l2nx.highfive.repository.world.model.FishingChampionshipEntry;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.random.RandomGenerator;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.stereotype.Component;

/**
 * @author n0nam3
 * @date 08/08/2010 15:11
 */
@Slf4j
@Component
@SingleWriter
public class FishingChampionshipManager implements CharacterRowHolder {
    private static final UUID AGGREGATE_ID = AggregateIds.named(FishingChampionshipAggregate.TYPE);
    private static final String END_VARIABLE = "fishChampionshipEnd";

    // Not volatile: the bean exists before the world loop starts, and the loop's inbox hand-off publishes it.
    private static FishingChampionshipManager instance;

    // TODO: callers receive the bean through their constructor (#41).
    public static FishingChampionshipManager getInstance() {
        WorldPartition.assertOwner();
        final FishingChampionshipManager current = instance;
        if (current == null) {
            throw new IllegalStateException("FishingChampionshipManager is used before the Spring context created it.");
        }
        return current;
    }

    private final FishingChampionshipRepository championshipRepository;
    private final JdbcAggregateOperations template;

    protected long enddate = 0;
    protected final List<String> playersName = new ArrayList<>();
    protected final List<String> fishLength = new ArrayList<>();
    protected final List<String> winPlayersName = new ArrayList<>();
    protected final List<String> winFishLength = new ArrayList<>();
    protected final List<Fisher> tmpPlayers = new ArrayList<>();
    protected final List<Fisher> winPlayers = new ArrayList<>();
    protected double minFishLength = 0;
    protected boolean needRefresh = true;

    public FishingChampionshipManager(
            FishingChampionshipRepository championshipRepository, JdbcAggregateOperations template) {
        this.championshipRepository = championshipRepository;
        this.template = template;
        instance = this;
    }

    public void load() {
        WorldPartition.assertOwner();
        restoreData();
        refreshWinResult();
        recalculateMinLength();

        if (enddate <= ClockBridge.wallMillis()) {
            enddate = ClockBridge.wallMillis();
            new finishChamp().run();
        } else {
            WorldPartition.loop()
                    .schedule(new finishChamp(), enddate - ClockBridge.wallMillis(), TimeUnit.MILLISECONDS);
        }
    }

    protected void setEndOfChamp() {
        final Calendar finishtime = ClockBridge.calendar();
        finishtime.setTimeInMillis(enddate);
        finishtime.set(Calendar.MINUTE, 0);
        finishtime.set(Calendar.SECOND, 0);
        finishtime.add(Calendar.DAY_OF_MONTH, 6);
        finishtime.set(Calendar.DAY_OF_WEEK, 3);
        finishtime.set(Calendar.HOUR_OF_DAY, 19);
        enddate = finishtime.getTimeInMillis();
    }

    /** The rows read are the first saved-rows of the aggregate. */
    @StartupPass
    private void restoreData() {
        enddate = GlobalVariablesManager.getInstance().getLong(END_VARIABLE, 0);

        final List<FishingChampionshipEntry> stored = championshipRepository.findAll();
        for (FishingChampionshipEntry entry : stored) {
            final int objectId = IdManager.getInstance().handleOf(entry.id().characterId());
            final String name = CharInfoTable.getInstance().getNameById(objectId);
            if (!entry.id().winner()) {
                tmpPlayers.add(new Fisher(objectId, name, entry.fishLength(), 0));
            } else {
                winPlayers.add(new Fisher(objectId, name, entry.fishLength(), entry.rewarded() ? 2 : 1));
            }
        }
        WorldPartition.writeBehind()
                .register(new FishingChampionshipAggregate(
                        AGGREGATE_ID,
                        List.of(AggregatePart.keyed(
                                "fishing_championship_entries",
                                stored,
                                this::entryRows,
                                FishingChampionshipEntry::id,
                                new TemplatePartWriter<>(template),
                                championshipRepository::findAll))));
    }

    public List<FishingChampionshipEntry> entryRows() {
        WorldPartition.assertOwner();
        final List<FishingChampionshipEntry> rows = new ArrayList<>();
        addRows(rows, winPlayers, true);
        addRows(rows, tmpPlayers, false);
        return rows;
    }

    private static void addRows(List<FishingChampionshipEntry> rows, List<Fisher> fishers, boolean winner) {
        for (Fisher fisher : fishers) {
            IdManager.getInstance()
                    .findId(fisher.getObjectId())
                    .ifPresent(characterId -> rows.add(FishingChampionshipEntry.builder()
                            .id(new FishingChampionshipEntry.Key(characterId, winner))
                            .fishLength(fisher.getLength())
                            .rewarded(fisher.getRewardType() == 2)
                            .build()));
        }
    }

    @Override
    public void forgetCharacter(int handle, UUID characterId) {
        WorldPartition.assertOwner();
        if (tmpPlayers.removeIf(fisher -> fisher.getObjectId() == handle)) {
            recalculateMinLength();
            needRefresh = true;
        }
        if (winPlayers.removeIf(fisher -> fisher.getObjectId() == handle)) {
            refreshWinResult();
        }
    }

    public void newFish(Player pl, int lureId) {
        WorldPartition.assertOwner();
        if (!GeneralConfig.ALT_FISH_CHAMPIONSHIP_ENABLED) {
            return;
        }

        final RandomGenerator random = ClockBridge.random();
        double len = random.nextInt(60, 90) + (random.nextInt(1001) / 1000.);
        if ((lureId >= 8484) && (lureId <= 8486)) {
            len += random.nextInt(3001) / 1000.;
        }

        pl.sendPacket(new SystemMessage(SystemMessageId.YOU_CAUGHT_A_FISH_S1_IN_LENGTH).addString(String.valueOf(len)));

        if (tmpPlayers.size() < 5) {
            for (Fisher fisher : tmpPlayers) {
                if (fisher.getObjectId() == pl.getObjectId()) {
                    if (fisher.getLength() < len) {
                        fisher.setLength(len);
                        pl.sendPacket(
                                SystemMessageId
                                        .BECAUSE_OF_THE_SIZE_OF_FISH_CAUGHT_YOU_WILL_BE_REGISTERED_IN_THE_RANKING);
                        recalculateMinLength();
                    }
                    return;
                }
            }

            tmpPlayers.add(new Fisher(pl.getObjectId(), pl.getName(), len, 0));
            pl.sendPacket(SystemMessageId.BECAUSE_OF_THE_SIZE_OF_FISH_CAUGHT_YOU_WILL_BE_REGISTERED_IN_THE_RANKING);
            recalculateMinLength();
        } else if (minFishLength < len) {
            for (Fisher fisher : tmpPlayers) {
                if (fisher.getObjectId() == pl.getObjectId()) {
                    if (fisher.getLength() < len) {
                        fisher.setLength(len);
                        pl.sendPacket(
                                SystemMessageId
                                        .BECAUSE_OF_THE_SIZE_OF_FISH_CAUGHT_YOU_WILL_BE_REGISTERED_IN_THE_RANKING);
                        recalculateMinLength();
                    }
                    return;
                }
            }

            Fisher minFisher = null;
            double minLen = 99999.;
            for (Fisher fisher : tmpPlayers) {
                if (fisher.getLength() < minLen) {
                    minFisher = fisher;
                    minLen = minFisher.getLength();
                }
            }

            tmpPlayers.remove(minFisher);
            tmpPlayers.add(new Fisher(pl.getObjectId(), pl.getName(), len, 0));
            pl.sendPacket(SystemMessageId.BECAUSE_OF_THE_SIZE_OF_FISH_CAUGHT_YOU_WILL_BE_REGISTERED_IN_THE_RANKING);
            recalculateMinLength();
        }
    }

    private void recalculateMinLength() {
        double minLen = 99999.;
        for (Fisher fisher : tmpPlayers) {
            if (fisher.getLength() < minLen) {
                minLen = fisher.getLength();
            }
        }

        minFishLength = minLen;
    }

    public long getTimeRemaining() {
        WorldPartition.assertOwner();
        return (enddate - ClockBridge.wallMillis()) / 60000;
    }

    public String getWinnerName(int par) {
        WorldPartition.assertOwner();
        return winPlayersName.size() >= par ? winPlayersName.get(par - 1) : "None";
    }

    public String getCurrentName(int par) {
        WorldPartition.assertOwner();
        return playersName.size() >= par ? playersName.get(par - 1) : "None";
    }

    public String getFishLength(int par) {
        WorldPartition.assertOwner();
        return winFishLength.size() >= par ? winFishLength.get(par - 1) : "0";
    }

    public String getCurrentFishLength(int par) {
        WorldPartition.assertOwner();
        return fishLength.size() >= par ? fishLength.get(par - 1) : "0";
    }

    public boolean isWinner(int objectId) {
        WorldPartition.assertOwner();
        for (Fisher fisher : winPlayers) {
            if (fisher.getObjectId() == objectId) {
                return true;
            }
        }

        return false;
    }

    public void getReward(Player pl) {
        WorldPartition.assertOwner();
        for (Fisher fisher : winPlayers) {
            if ((fisher.getObjectId() == pl.getObjectId()) && (fisher.getRewardType() != 2)) {
                // The reward and the mark that it was taken commit together.
                WorldPartition.writeBehind().move(() -> reward(pl, fisher));
            }
        }
    }

    private void reward(Player pl, Fisher fisher) {
        int rewardCnt = 0;
        for (int x = 0; x < winPlayers.size(); x++) {
            if (winPlayers.get(x).getObjectId() == pl.getObjectId()) {
                switch (x) {
                    case 0: {
                        rewardCnt = GeneralConfig.ALT_FISH_CHAMPIONSHIP_REWARD_1;
                        break;
                    }
                    case 1: {
                        rewardCnt = GeneralConfig.ALT_FISH_CHAMPIONSHIP_REWARD_2;
                        break;
                    }
                    case 2: {
                        rewardCnt = GeneralConfig.ALT_FISH_CHAMPIONSHIP_REWARD_3;
                        break;
                    }
                    case 3: {
                        rewardCnt = GeneralConfig.ALT_FISH_CHAMPIONSHIP_REWARD_4;
                        break;
                    }
                    case 4: {
                        rewardCnt = GeneralConfig.ALT_FISH_CHAMPIONSHIP_REWARD_5;
                        break;
                    }
                }
            }
        }

        fisher.setRewardType(2);
        WorldPartition.writeBehind().join(AGGREGATE_ID);
        if (rewardCnt > 0) {
            pl.addItem(ItemProcessType.REWARD, GeneralConfig.ALT_FISH_CHAMPIONSHIP_REWARD_ITEM, rewardCnt, null, true);

            final HtmlDialog html = new HtmlDialog();
            html.setFile(pl, "data/html/fisherman/championship/fish_event_reward001.htm");
            DialogWindows.show(pl, html);
        }
    }

    public void showMidResult(Player pl) {
        WorldPartition.assertOwner();
        final HtmlDialog html = new HtmlDialog();

        if (needRefresh) {
            html.setFile(pl, "data/html/fisherman/championship/fish_event003.htm");
            DialogWindows.show(pl, html);

            refreshResult();
            WorldPartition.loop().schedule(new needRefresh(), 60000, TimeUnit.MILLISECONDS);
            return;
        }

        html.setFile(pl, "data/html/fisherman/championship/fish_event002.htm");

        String str = "";
        for (int x = 1; x <= 5; x++) {
            str += "<tr><td width=70 align=center>" + x + "</td>";
            str += "<td width=110 align=center>" + getCurrentName(x) + "</td>";
            str += "<td width=80 align=center>" + getCurrentFishLength(x) + "</td></tr>";
        }

        html.replace("%TABLE%", str);
        html.replace(
                "%prizeItem%",
                ItemData.getInstance()
                        .getTemplate(GeneralConfig.ALT_FISH_CHAMPIONSHIP_REWARD_ITEM)
                        .getName());
        html.replace("%prizeFirst%", String.valueOf(GeneralConfig.ALT_FISH_CHAMPIONSHIP_REWARD_1));
        html.replace("%prizeTwo%", String.valueOf(GeneralConfig.ALT_FISH_CHAMPIONSHIP_REWARD_2));
        html.replace("%prizeThree%", String.valueOf(GeneralConfig.ALT_FISH_CHAMPIONSHIP_REWARD_3));
        html.replace("%prizeFour%", String.valueOf(GeneralConfig.ALT_FISH_CHAMPIONSHIP_REWARD_4));
        html.replace("%prizeFive%", String.valueOf(GeneralConfig.ALT_FISH_CHAMPIONSHIP_REWARD_5));
        DialogWindows.show(pl, html);
    }

    public void showChampScreen(Player pl, Folk npc) {
        WorldPartition.assertOwner();
        final HtmlDialog html = new HtmlDialog();
        html.setFile(pl, "data/html/fisherman/championship/fish_event001.htm");

        String str = "";
        for (int x = 1; x <= 5; x++) {
            str += "<tr><td width=70 align=center>" + x + "</td>";
            str += "<td width=110 align=center>" + getWinnerName(x) + "</td>";
            str += "<td width=80 align=center>" + getFishLength(x) + "</td></tr>";
        }

        html.replace("%TABLE%", str);
        html.replace(
                "%prizeItem%",
                ItemData.getInstance()
                        .getTemplate(GeneralConfig.ALT_FISH_CHAMPIONSHIP_REWARD_ITEM)
                        .getName());
        html.replace("%prizeFirst%", String.valueOf(GeneralConfig.ALT_FISH_CHAMPIONSHIP_REWARD_1));
        html.replace("%prizeTwo%", String.valueOf(GeneralConfig.ALT_FISH_CHAMPIONSHIP_REWARD_2));
        html.replace("%prizeThree%", String.valueOf(GeneralConfig.ALT_FISH_CHAMPIONSHIP_REWARD_3));
        html.replace("%prizeFour%", String.valueOf(GeneralConfig.ALT_FISH_CHAMPIONSHIP_REWARD_4));
        html.replace("%prizeFive%", String.valueOf(GeneralConfig.ALT_FISH_CHAMPIONSHIP_REWARD_5));
        html.replace("%refresh%", String.valueOf(getTimeRemaining()));
        html.replace("%objectId%", String.valueOf(npc.getObjectId()));
        DialogWindows.show(pl, html);
    }

    private void refreshResult() {
        needRefresh = false;

        playersName.clear();
        fishLength.clear();

        Fisher fisher1;
        Fisher fisher2;

        for (int x = 0; x <= (tmpPlayers.size() - 1); x++) {
            for (int y = 0; y <= (tmpPlayers.size() - 2); y++) {
                fisher1 = tmpPlayers.get(y);
                fisher2 = tmpPlayers.get(y + 1);
                if (fisher1.getLength() < fisher2.getLength()) {
                    tmpPlayers.set(y, fisher2);
                    tmpPlayers.set(y + 1, fisher1);
                }
            }
        }

        for (int x = 0; x <= (tmpPlayers.size() - 1); x++) {
            playersName.add(tmpPlayers.get(x).getName());
            fishLength.add(String.valueOf(tmpPlayers.get(x).getLength()));
        }
    }

    protected void refreshWinResult() {
        winPlayersName.clear();
        winFishLength.clear();

        Fisher fisher1;
        Fisher fisher2;

        for (int x = 0; x <= (winPlayers.size() - 1); x++) {
            for (int y = 0; y <= (winPlayers.size() - 2); y++) {
                fisher1 = winPlayers.get(y);
                fisher2 = winPlayers.get(y + 1);
                if (fisher1.getLength() < fisher2.getLength()) {
                    winPlayers.set(y, fisher2);
                    winPlayers.set(y + 1, fisher1);
                }
            }
        }

        for (int x = 0; x <= (winPlayers.size() - 1); x++) {
            winPlayersName.add(winPlayers.get(x).getName());
            winFishLength.add(String.valueOf(winPlayers.get(x).getLength()));
        }
    }

    private class finishChamp implements Runnable {
        protected finishChamp() {}

        @Override
        public void run() {
            winPlayers.clear();
            for (Fisher fisher : tmpPlayers) {
                fisher.setRewardType(1);
                winPlayers.add(fisher);
            }

            tmpPlayers.clear();

            refreshWinResult();
            setEndOfChamp();
            GlobalVariablesManager.getInstance().set(END_VARIABLE, enddate);

            log.info("FishingChampionshipManager : new event period start.");
            WorldPartition.loop()
                    .schedule(new finishChamp(), enddate - ClockBridge.wallMillis(), TimeUnit.MILLISECONDS);
        }
    }

    private class needRefresh implements Runnable {
        protected needRefresh() {}

        @Override
        public void run() {
            needRefresh = true;
        }
    }

    private class Fisher {
        @Getter
        private final int objectId;

        @Getter
        @Setter
        private double length;

        @Getter
        private final String name;

        @Getter
        @Setter
        private int rewardType;

        public Fisher(int objectId, String name, double length, int rewardType) {
            this.objectId = objectId;
            this.name = name;
            this.length = length;
            this.rewardType = rewardType;
        }
    }
}
