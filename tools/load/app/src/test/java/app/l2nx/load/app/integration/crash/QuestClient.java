/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.client.GroundItem;
import app.l2nx.load.app.integration.client.HeldItem;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import io.netty.channel.EventLoop;
import java.util.SplittableRandom;
import java.util.concurrent.TimeUnit;

/**
 * Gets the reward of a quest again and again, each time with a full bag. Nobody talks to a character with a bag as full as
 * that, so it puts down some things, asks for the page with the reward, and picks them up before it takes it.
 */
final class QuestClient extends TownClient {
    static final String NAME = "crashquest";
    static final String PLACE = "x = -119780, y = 51860, z = -792";

    /** Of a human; what belongs to a quest has a room of its own. */
    static final int SLOTS = 80;

    /** With the teeth, which the server counts and tells in a list of their own. */
    private static final int SLOTS_TO_TALK = 72;

    private static final int BIXON = 32175;
    private static final String QUEST = "Script Q00280_TheFoodChain ";
    private static final String START = "32175-03.htm";
    private static final String REWARD = "32175-11.html";

    private static final int PAGE = 0x19;
    private static final int EXTENDED = 0xFE;
    private static final int QUEST_PAGE = 0x8D;
    private static final int PAUSE_MS = 200;
    /** The armour of three rounds has to leave room for things to put down. */
    private static final int MOST_REWARDS = 18;

    private static final long PATIENCE_NANOS = TimeUnit.SECONDS.toNanos(10);

    private final EventLoop loop;
    private final SplittableRandom random;
    private Step step = Step.ASK;
    private String page;
    private long askedAt;
    private long armourBefore;
    private int rewards;

    QuestClient(EventLoop loop, SplittableRandom random) {
        super(loop, NAME, null, 0);
        this.loop = loop;
        this.random = random;
    }

    /** Called on the event loop. */
    void play() {
        turnLater(PAUSE_MS);
    }

    /** Called on the event loop. */
    int rewards() {
        return rewards;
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
        if (stopped().isDone() || rewards == MOST_REWARDS) {
            return;
        }
        int pauseMs = PAUSE_MS;
        switch (step) {
            case ASK -> {
                if (used() + 1 > SLOTS_TO_TALK) {
                    drop(filler().objectId(), 1);
                } else {
                    page = null;
                    askedAt = System.nanoTime();
                    clickNpc(BIXON);
                    clickNpc(BIXON);
                    followScript("Script");
                    step = Step.READ;
                }
            }
            case READ -> {
                if (page != null && page.contains(START)) {
                    followScript(QUEST + START);
                    step = Step.ASK;
                } else if (page != null && page.contains(REWARD)) {
                    step = Step.FILL;
                } else {
                    assertPatience("the page of the quest, not " + page);
                }
            }
            case FILL -> {
                if (used() < SLOTS) {
                    ground().values().stream()
                            .filter(item -> item.templateId() == SeededItems.FILLER)
                            .map(GroundItem::objectId)
                            .skip(random.nextInt(2))
                            .findFirst()
                            .ifPresent(this::click);
                } else {
                    askedAt = System.nanoTime();
                    armourBefore = armour();
                    followScript(QUEST + REWARD);
                    step = Step.TAKE;
                }
            }
            case TAKE -> {
                // One more than the bag has room for. Counted by the armour, not by the slots:
                // the quest for beginners hands out a thing of its own when it likes.
                if (armour() == armourBefore + 1 && used() > SLOTS) {
                    rewards++;
                    step = Step.ASK;
                    pauseMs = random.nextInt(5_000, 20_000);
                } else {
                    assertPatience("the reward for a full bag");
                }
            }
        }
        turnLater(pauseMs);
    }

    private void assertPatience(String awaited) {
        if (System.nanoTime() - askedAt > PATIENCE_NANOS) {
            throw new IllegalStateException(
                    NAME + " did not get " + awaited + ", with " + used() + " slots used and " + rewards + " rewards");
        }
    }

    private HeldItem filler() {
        return bag().values().stream()
                .filter(item -> item.templateId() == SeededItems.FILLER)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(NAME + " has nothing left to put down"));
    }

    private long armour() {
        return bag().values().stream()
                .filter(item -> SeededItems.TEETH.products().contains(item.templateId()))
                .count();
    }

    private int used() {
        return (int) bag().values().stream()
                .filter(item -> item.templateId() != SeededItems.TEETH.templateId())
                .count();
    }

    @Override
    protected void received(int opcode, ByteBuf body) {
        final ByteBuf own = body.slice();
        super.received(opcode, body);
        if (opcode == PAGE || opcode == EXTENDED && own.readUnsignedShortLE() == QUEST_PAGE) {
            own.skipBytes(Integer.BYTES); // the NPC
            page = Wire.readString(own);
        }
    }

    private enum Step {
        ASK,
        READ,
        FILL,
        TAKE
    }
}
