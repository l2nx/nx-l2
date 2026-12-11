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

import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.custom.FakePlayersConfig;
import app.l2nx.highfive.data.SpawnTable;
import app.l2nx.highfive.data.holders.FakePlayerChatHolder;
import app.l2nx.highfive.data.xml.FakePlayerData;
import app.l2nx.highfive.data.xml.IXmlReader;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.geoengine.GeoEngine;
import app.l2nx.highfive.network.protocol.p267.serverpackets.CreatureSay;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.util.StatSet;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.w3c.dom.Document;

/**
 * @author Mobius
 */
@Slf4j
public class FakePlayerChatManager implements IXmlReader {

    private static final int MIN_DELAY = 5000;
    private static final int MAX_DELAY = 15000;

    // Static data, published read-only when a load ends; a reload replaces it whole.
    private List<FakePlayerChatHolder> messages = List.of();
    private List<FakePlayerChatHolder> loadingMessages;

    protected FakePlayerChatManager() {
        load();
    }

    @Override
    public void load() {
        if (FakePlayersConfig.FAKE_PLAYERS_ENABLED) {
            FakePlayerData.getInstance().report();
            if (FakePlayersConfig.FAKE_PLAYER_CHAT) {
                loadingMessages = new ArrayList<>();
                parseDatapackFile("data/FakePlayerChatData.xml");
                messages = List.copyOf(loadingMessages);
                loadingMessages = null;
                log.info("Loaded {} chat templates.", messages.size());
            }
        }
    }

    @Override
    public void parseDocument(Document document, File file) {
        forEach(
                document,
                "list",
                listNode -> forEach(listNode, "fakePlayerChat", fakePlayerChatNode -> {
                    final StatSet set = new StatSet(parseAttributes(fakePlayerChatNode));

                    loadingMessages.add(new FakePlayerChatHolder(
                            set.getString("fpcName"),
                            set.getString("searchMethod"),
                            set.getString("searchText"),
                            set.getString("answers")));
                }));
    }

    public void manageChat(Player player, String fpcName, String message) {
        WorldPartition.loop()
                .schedule(
                        () -> manageResponce(player, fpcName, message),
                        ClockBridge.random().nextInt(MIN_DELAY, MAX_DELAY + 1),
                        TimeUnit.MILLISECONDS);
    }

    public void manageChat(Player player, String fpcName, String message, int minDelay, int maxDelay) {
        WorldPartition.loop()
                .schedule(
                        () -> manageResponce(player, fpcName, message),
                        minDelay < maxDelay ? ClockBridge.random().nextInt(minDelay, maxDelay + 1) : minDelay,
                        TimeUnit.MILLISECONDS);
    }

    private void manageResponce(Player player, String fpcName, String message) {
        if (player == null) {
            return;
        }

        final String text = message.toLowerCase();

        if (text.contains("can you see me")) {
            final Spawn spawn = SpawnTable.getInstance()
                    .getAnySpawn(FakePlayerData.getInstance().getNpcIdByName(fpcName));
            if (spawn != null) {
                final Npc npc = spawn.getLastSpawn();
                if (npc != null) {
                    if (npc.calculateDistance2D(player) < 3000) {
                        if (GeoEngine.getInstance().canSeeTarget(npc, player) && !player.isInvisible()) {
                            sendChat(
                                    player,
                                    fpcName,
                                    ClockBridge.random().nextBoolean()
                                            ? "i am not blind"
                                            : ClockBridge.random().nextBoolean() ? "of course i can" : "yes");
                        } else {
                            sendChat(
                                    player,
                                    fpcName,
                                    ClockBridge.random().nextBoolean()
                                            ? "i know you are around"
                                            : ClockBridge.random().nextBoolean()
                                                    ? "not at the moment :P"
                                                    : "no, where are you?");
                        }
                    } else {
                        sendChat(
                                player,
                                fpcName,
                                ClockBridge.random().nextBoolean()
                                        ? "nope, can't see you"
                                        : ClockBridge.random().nextBoolean() ? "nope" : "no");
                    }
                    return;
                }
            }
        }

        for (FakePlayerChatHolder chatHolder : messages) {
            if (!chatHolder.getFpcName().equals(fpcName)
                    && !chatHolder.getFpcName().equals("ALL")) {
                continue;
            }

            switch (chatHolder.getSearchMethod()) {
                case "EQUALS": {
                    if (text.equals(chatHolder.getSearchText().get(0))) {
                        sendChat(
                                player,
                                fpcName,
                                chatHolder
                                        .getAnswers()
                                        .get(ClockBridge.random()
                                                .nextInt(chatHolder.getAnswers().size())));
                    }
                    break;
                }
                case "STARTS_WITH": {
                    if (text.startsWith(chatHolder.getSearchText().get(0))) {
                        sendChat(
                                player,
                                fpcName,
                                chatHolder
                                        .getAnswers()
                                        .get(ClockBridge.random()
                                                .nextInt(chatHolder.getAnswers().size())));
                    }
                    break;
                }
                case "CONTAINS": {
                    boolean allFound = true;
                    for (String word : chatHolder.getSearchText()) {
                        if (!text.contains(word)) {
                            allFound = false;
                        }
                    }

                    if (allFound) {
                        sendChat(
                                player,
                                fpcName,
                                chatHolder
                                        .getAnswers()
                                        .get(ClockBridge.random()
                                                .nextInt(chatHolder.getAnswers().size())));
                    }
                    break;
                }
            }
        }
    }

    public void sendChat(Player player, String fpcName, String message) {
        final Spawn spawn = SpawnTable.getInstance()
                .getAnySpawn(FakePlayerData.getInstance().getNpcIdByName(fpcName));
        if (spawn != null) {
            final Npc npc = spawn.getLastSpawn();
            if (npc != null) {
                player.sendPacket(new CreatureSay(npc, ChatType.WHISPER, fpcName, message));
            }
        }
    }

    public static FakePlayerChatManager getInstance() {
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final FakePlayerChatManager INSTANCE = new FakePlayerChatManager();
    }
}
