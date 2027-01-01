/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.subclass;

import app.l2nx.highfive.data.enums.CategoryType;
import app.l2nx.highfive.data.xml.CategoryData;
import app.l2nx.highfive.data.xml.IXmlReader;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import org.w3c.dom.Document;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

/** Empty and disabled until {@link #load()}: bean creation does not call it. */
@Slf4j
@Component
public class ClassMasterTerms implements IXmlReader {
    @Getter
    private boolean enabled;

    @Getter
    private boolean spawned;

    private boolean reminds;

    @Getter
    private List<Offer> offers = List.of();

    @Builder(toBuilder = true)
    public record Offer(
            @Nullable String name,
            List<CategoryType> groups,
            List<ItemHolder> cost,
            List<ItemHolder> rewards,
            boolean noble,
            boolean hero) {}

    @Override
    public void load() {
        parseDatapackFile("config/ClassMaster.xml");
        if (enabled) {
            log.info("Loaded {} class change options.", offers.size());
        }
    }

    @Override
    public void parseDocument(Document document, File file) {
        forEach(document, "list", list -> forEach(list, "classMaster", this::read));
    }

    private void read(Node classMaster) {
        final NamedNodeMap settings = classMaster.getAttributes();
        enabled = parseBoolean(settings, "classChangeEnabled", false);
        spawned = enabled && parseBoolean(settings, "spawnClassMasters", true);
        reminds = enabled && parseBoolean(settings, "showPopupWindow", false);

        final List<Offer> read = new ArrayList<>();
        if (enabled) {
            forEach(classMaster, "classChangeOption", option -> read.add(offerOf(option)));
        }
        offers = List.copyOf(read);
    }

    private Offer offerOf(Node option) {
        final Offer.OfferBuilder offer = Offer.builder().name(parseString(option.getAttributes(), "name"));
        final List<CategoryType> groups = new ArrayList<>();
        final List<ItemHolder> cost = new ArrayList<>();
        final List<ItemHolder> rewards = new ArrayList<>();
        forEach(option, "appliesTo", to -> forEach(to, "category", group -> groups.add(groupOf(group))));
        forEach(option, "conditions", conditions -> forEach(conditions, "item", item -> cost.add(itemOf(item))));
        forEach(option, "rewards", given -> {
            forEach(given, "item", item -> rewards.add(itemOf(item)));
            forEach(given, "setNoble", _ -> offer.noble(true));
            forEach(given, "setHero", _ -> offer.hero(true));
        });
        return offer.groups(List.copyOf(groups))
                .cost(List.copyOf(cost))
                .rewards(List.copyOf(rewards))
                .build();
    }

    private static CategoryType groupOf(Node node) {
        final String name = node.getTextContent().trim();
        final CategoryType group = CategoryType.findByName(name);
        if (group == null) {
            throw new IllegalArgumentException("there is no category " + name);
        }
        return group;
    }

    private ItemHolder itemOf(Node node) {
        final NamedNodeMap item = node.getAttributes();
        final int id = parseInteger(item, "id");
        if (ItemData.getInstance().getTemplate(id) == null) {
            throw new IllegalArgumentException("there is no item " + id);
        }
        return new ItemHolder(id, parseInteger(item, "count", 1));
    }

    /** Whether a player who may change the class sees the mark of the tutorial. */
    public boolean reminds() {
        return reminds;
    }

    /** @param from the class right before the one it is changed to, also when the player skips it */
    public List<Offer> offersFor(PlayerClass from) {
        return offers.stream()
                .filter(offer -> offer.groups().stream()
                        .anyMatch(group -> CategoryData.getInstance().isInCategory(group, from.getId())))
                .toList();
    }

    /** @param from as for {@link #offersFor} */
    public boolean letsChoose(PlayerClass from) {
        final List<Offer> open = offersFor(from);
        return open.stream().anyMatch(offer -> !offer.cost().isEmpty())
                || (open.stream().filter(offer -> !offer.rewards().isEmpty()).count() > 1);
    }
}
