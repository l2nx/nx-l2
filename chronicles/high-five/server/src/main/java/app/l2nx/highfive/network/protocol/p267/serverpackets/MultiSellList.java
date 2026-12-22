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
package app.l2nx.highfive.network.protocol.p267.serverpackets;

import app.l2nx.engine.core.item.Elements;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.item.ItemViews;
import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.shop.MultisellGood;
import app.l2nx.highfive.shop.MultisellOffer;
import app.l2nx.highfive.shop.view.MultisellShown;
import app.l2nx.network.codec.PacketWriter;
import java.util.List;
import java.util.stream.IntStream;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

/** One page of a multisell. */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public class MultiSellList extends ServerPacket {
    private static final int PAGE_SIZE = 40;
    private static final int NO_TYPE = 65_535;
    private static final int NO_ATTACK_ELEMENT = -2;
    private static final int NO_ELEMENT_OF_A_NEW_ITEM = -1;

    private final MultisellShown shown;
    /** From 0. */
    private final int page;

    private final ItemData items;

    /** At least one page, or an empty list would open no window. */
    public static List<MultiSellList> pages(MultisellShown shown, ItemData items) {
        return IntStream.range(0, pagesOf(shown))
                .mapToObj(page -> new MultiSellList(shown, page, items))
                .toList();
    }

    private static int pagesOf(MultisellShown shown) {
        return Math.max(1, Math.ceilDiv(shown.offers().size(), PAGE_SIZE));
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        final List<MultisellOffer> all = shown.offers();
        final List<MultisellOffer> offers = all.subList(page * PAGE_SIZE, Math.min(all.size(), (page + 1) * PAGE_SIZE));
        ServerPackets.MULTI_SELL_LIST.writeId(this, buffer);
        buffer.writeInt(shown.listId());
        buffer.writeInt(1 + page);
        buffer.writeInt((page + 1) == pagesOf(shown));
        buffer.writeInt(PAGE_SIZE);
        buffer.writeInt(offers.size());
        for (MultisellOffer offer : offers) {
            buffer.writeInt(offer.entryId());
            buffer.writeByte(offer.stackable());
            buffer.writeShort(0); // C6
            buffer.writeInt(0); // C6
            buffer.writeInt(0); // T1
            buffer.writeShort(65534); // T1
            for (int i = 0; i < 7; i++) {
                buffer.writeShort(0); // T1
            }
            buffer.writeShort(offer.products().size());
            buffer.writeShort(offer.price().size());
            for (MultisellGood product : offer.products()) {
                final ItemTemplate template = template(product);
                buffer.writeInt(id(product, template));
                buffer.writeInt(template == null ? 0 : template.getBodyPart().getMask());
                buffer.writeShort(template == null ? NO_TYPE : template.getType2());
                writeLook(product, buffer);
            }
            for (MultisellGood good : offer.price()) {
                final ItemTemplate template = template(good);
                buffer.writeInt(id(good, template));
                buffer.writeShort(template == null ? NO_TYPE : template.getType2());
                writeLook(good, buffer);
            }
        }
    }

    private ItemTemplate template(MultisellGood good) {
        return good.points() == null ? items.getTemplate(good.itemTemplateId()) : null;
    }

    private static int id(MultisellGood good, ItemTemplate template) {
        if (good.points() != null) {
            return good.points().getId();
        }
        return template == null ? good.itemTemplateId() : template.getDisplayId();
    }

    private void writeLook(MultisellGood good, PacketWriter buffer) {
        final ItemView like = good.like();
        final Elements elements = like == null ? null : like.elements();
        buffer.writeLong(good.count());
        buffer.writeShort(good.enchantLevel());
        buffer.writeInt(like == null ? 0 : ItemViews.augmentationId(like.augmentation()));
        buffer.writeInt(0); // mana
        buffer.writeShort(attackElement(good, elements));
        buffer.writeShort(elements == null ? 0 : elements.attackElementPower());
        buffer.writeShort(elements == null ? 0 : elements.fire());
        buffer.writeShort(elements == null ? 0 : elements.water());
        buffer.writeShort(elements == null ? 0 : elements.wind());
        buffer.writeShort(elements == null ? 0 : elements.earth());
        buffer.writeShort(elements == null ? 0 : elements.holy());
        buffer.writeShort(elements == null ? 0 : elements.dark());
    }

    private int attackElement(MultisellGood good, Elements elements) {
        if (elements != null) {
            return elements.attackElement() == null ? NO_ATTACK_ELEMENT : elements.attackElement();
        }
        if (good.like() != null) {
            return NO_ATTACK_ELEMENT;
        }
        final ItemTemplate template = template(good);
        final boolean madeEnchanted = (template != null)
                && !(template instanceof EtcItem)
                && (template.getDefaultEnchantLevel() > 0)
                && (template.getDefaultEnchantLevel() == good.enchantLevel());
        return madeEnchanted ? NO_ELEMENT_OF_A_NEW_ITEM : 0;
    }
}
