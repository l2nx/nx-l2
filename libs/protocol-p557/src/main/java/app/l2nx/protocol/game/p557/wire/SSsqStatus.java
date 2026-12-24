/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

/** The window of the Seven Signs: the number of a page and of the period, then the page. */
public record SSsqStatus(int period, Page page) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFB);
        out.writeByte(page.number());
        out.writeByte(period);
        page.write(out);
    }

    public sealed interface Page permits Standings, Festivals, Seals, Forecast {
        int number();

        void write(ByteBuf out);
    }

    /** @param periodMessage the system message that names the period, like {@code endMessage} its end */
    @Builder(toBuilder = true)
    public record Standings(
            int cycle,
            int periodMessage,
            int endMessage,
            int side,
            int seal,
            long stones,
            long ancientAdena,
            Standing dusk,
            Standing dawn)
            implements Page {
        @Override
        public int number() {
            return 1;
        }

        @Override
        public void write(ByteBuf out) {
            out.writeIntLE(cycle);
            out.writeIntLE(periodMessage);
            out.writeIntLE(endMessage);
            out.writeByte(side);
            out.writeByte(seal);
            out.writeLongLE(stones);
            out.writeLongLE(ancientAdena);
            dusk.write(out);
            dawn.write(out);
        }
    }

    public record Standing(long stones, long festivals, long total, int percent) {
        private void write(ByteBuf out) {
            out.writeLongLE(stones);
            out.writeLongLE(festivals);
            out.writeLongLE(total);
            out.writeByte(percent);
        }
    }

    public record Festivals(List<Festival> festivals) implements Page {
        @Override
        public int number() {
            return 2;
        }

        @Override
        public void write(ByteBuf out) {
            out.writeShortLE(1);
            out.writeByte(festivals.size());
            for (int i = 0; i < festivals.size(); i++) {
                out.writeByte(i + 1);
                out.writeIntLE(festivals.get(i).worth());
                festivals.get(i).dusk().write(out);
                festivals.get(i).dawn().write(out);
            }
        }
    }

    public record Festival(int worth, Best dusk, Best dawn) {}

    public record Best(long score, List<String> party) {
        private void write(ByteBuf out) {
            out.writeLongLE(score);
            out.writeByte(party.size());
            party.forEach(name -> Wire.writeString(out, name));
        }
    }

    public record Seals(int percentToKeep, int percentToTake, List<Seal> seals) implements Page {
        @Override
        public int number() {
            return 3;
        }

        @Override
        public void write(ByteBuf out) {
            out.writeByte(percentToKeep);
            out.writeByte(percentToTake);
            out.writeByte(seals.size());
            for (Seal seal : seals) {
                out.writeByte(seal.number());
                out.writeByte(seal.owner());
                out.writeByte(seal.duskPercent());
                out.writeByte(seal.dawnPercent());
            }
        }
    }

    public record Seal(int number, int owner, int duskPercent, int dawnPercent) {}

    public record Forecast(int winner, List<SealForecast> seals) implements Page {
        @Override
        public int number() {
            return 4;
        }

        @Override
        public void write(ByteBuf out) {
            out.writeByte(winner);
            out.writeByte(seals.size());
            for (SealForecast seal : seals) {
                out.writeByte(seal.number());
                out.writeByte(seal.owner());
                out.writeIntLE(seal.reasonMessage());
            }
        }
    }

    public record SealForecast(int number, int owner, int reasonMessage) {}
}
