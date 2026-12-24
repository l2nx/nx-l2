/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.client.HeldItem;
import app.l2nx.load.app.integration.crash.model.HeldHarvest;
import io.netty.channel.EventLoop;
import java.util.List;
import java.util.SplittableRandom;

/** Buys seeds of a manor and sells crops to it, at random. */
final class GrowerClient extends DialogClient<HeldHarvest> {
    static final String NAME = "crashgrower";
    static final int MANAGER = 35_145;

    private static final int BUY_SEEDS = 0xC5;
    private static final int EXTENDED_REQUEST = 0xD0;
    private static final int SELL_CROPS = 0x02;
    /** A link of the page of the manager, who deals only with somebody it talks to. */
    private static final String DEALS = "manor_menu_select?ask=1&";

    private static final int LARGEST_DEAL = 20;

    private final SplittableRandom random;
    private boolean buys;

    GrowerClient(EventLoop loop, SplittableRandom random) {
        super(loop, NAME);
        this.random = random;
    }

    @Override
    protected boolean hasMoreToDo() {
        return false;
    }

    @Override
    protected void beginTheNext() {
        buys = random.nextBoolean();
        talk(MANAGER, List.of());
    }

    @Override
    protected void atTheLastPage() {
        if (!page().contains(DEALS)) {
            return;
        }
        final int count = 1 + random.nextInt(LARGEST_DEAL);
        if (buys) {
            askWith(
                    () -> write(out -> out.writeByte(BUY_SEEDS)
                            .writeIntLE(LordScenes.CASTLE)
                            .writeIntLE(1)
                            .writeIntLE(ManorLaws.SEED)
                            .writeLongLE(count)),
                    has().toBuilder()
                            .adena(has().adena() - count * ManorLaws.SEED_PRICE)
                            .seeds(has().seeds() + count)
                            .build());
        } else {
            final int crops = bag().values().stream()
                    .filter(item -> item.templateId() == ManorLaws.CROP)
                    .mapToInt(HeldItem::objectId)
                    .findAny()
                    .orElseThrow();
            askWith(
                    () -> write(out -> out.writeByte(EXTENDED_REQUEST)
                            .writeShortLE(SELL_CROPS)
                            .writeIntLE(1)
                            .writeIntLE(crops)
                            .writeIntLE(ManorLaws.CROP)
                            .writeIntLE(LordScenes.CASTLE)
                            .writeLongLE(count)),
                    has().toBuilder()
                            .crops(has().crops() - count)
                            .rewards(has().rewards() + count)
                            .build());
        }
    }

    @Override
    protected void waitsForAnAnswer() {
        if (asked().contains(inTheBag())) {
            agreed();
        }
    }

    private HeldHarvest inTheBag() {
        return HeldHarvest.builder()
                .adena(adena())
                .seeds(count(ManorLaws.SEED))
                .crops(count(ManorLaws.CROP))
                .rewards(count(ManorLaws.REWARD))
                .build();
    }

    @Override
    protected String deed() {
        return buys ? "a purchase of seeds" : "a sale of crops";
    }
}
