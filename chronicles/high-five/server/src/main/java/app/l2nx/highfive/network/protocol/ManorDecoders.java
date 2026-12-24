/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import app.l2nx.highfive.manor.command.BuySeeds;
import app.l2nx.highfive.manor.command.ListManorCastles;
import app.l2nx.highfive.manor.command.PlanCrops;
import app.l2nx.highfive.manor.command.PlanSeeds;
import app.l2nx.highfive.manor.command.SellCrops;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.PacketDecodeException;
import io.netty.buffer.ByteBuf;

public final class ManorDecoders {
    private static final int BYTES_PER_PURCHASE = Integer.BYTES + Long.BYTES;
    private static final int BYTES_PER_SALE = 3 * Integer.BYTES + Long.BYTES;
    private static final int BYTES_PER_SEED = Integer.BYTES + 2 * Long.BYTES;
    private static final int BYTES_PER_CROP = BYTES_PER_SEED + Byte.BYTES;

    private ManorDecoders() {}

    public static Object buySeeds(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "RequestBuySeed",
                frame,
                in -> new BuySeeds(in.readIntLE(), DealRows.read(in, 1, BYTES_PER_PURCHASE, ManorDecoders::purchase)));
    }

    public static Object sellCrops(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "RequestProcureCropList",
                frame,
                in -> new SellCrops(DealRows.read(in, 1, BYTES_PER_SALE, ManorDecoders::sale)));
    }

    public static Object planSeeds(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "RequestSetSeed",
                frame,
                in -> new PlanSeeds(in.readIntLE(), DealRows.read(in, 1, BYTES_PER_SEED, ManorDecoders::seed)));
    }

    public static Object planCrops(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "RequestSetCrop",
                frame,
                in -> new PlanCrops(in.readIntLE(), DealRows.read(in, 1, BYTES_PER_CROP, ManorDecoders::crop)));
    }

    private static BuySeeds.Line purchase(ByteBuf in) {
        final BuySeeds.Line line = new BuySeeds.Line(in.readIntLE(), in.readLongLE());
        if (line.count() < 1) {
            throw new PacketDecodeException(line.count() + " of the seed " + line.seedId());
        }
        return line;
    }

    private static SellCrops.Line sale(ByteBuf in) {
        return SellCrops.Line.builder()
                .itemHandle(in.readIntLE())
                .cropId(in.readIntLE())
                .castleId(in.readIntLE())
                .count(notNegative(in.readLongLE()))
                .build();
    }

    private static PlanSeeds.Line seed(ByteBuf in) {
        return new PlanSeeds.Line(in.readIntLE(), notNegative(in.readLongLE()), notNegative(in.readLongLE()));
    }

    private static PlanCrops.Line crop(ByteBuf in) {
        return new PlanCrops.Line(
                in.readIntLE(), notNegative(in.readLongLE()), notNegative(in.readLongLE()), in.readByte());
    }

    private static long notNegative(long value) {
        if (value < 0) {
            throw new PacketDecodeException("A row with " + value);
        }
        return value;
    }

    public static Object castles(ByteBuf frame, GameConnection connection) {
        return new ListManorCastles();
    }
}
