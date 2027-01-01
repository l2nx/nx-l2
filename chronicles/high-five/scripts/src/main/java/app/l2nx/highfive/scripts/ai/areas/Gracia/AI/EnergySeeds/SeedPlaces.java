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
package app.l2nx.highfive.scripts.ai.areas.Gracia.AI.EnergySeeds;

import app.l2nx.highfive.data.xml.IXmlReader;
import app.l2nx.highfive.entity.Location;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.w3c.dom.Document;
import org.w3c.dom.NamedNodeMap;

/** Where something stands in the seeds of Gracia, from the file of the script. A mistake in it stops the start. */
final class SeedPlaces implements IXmlReader {
    private final List<Place> places = new ArrayList<>();

    SeedPlaces() {
        load();
    }

    List<Place> of(Seed seed) {
        return places.stream().filter(place -> place.seed() == seed).toList();
    }

    @Override
    public void load() {
        parseDatapackFile("data/scripts/ai/areas/Gracia/AI/EnergySeeds/EnergySeeds.xml");
    }

    @Override
    public void parseDocument(Document document, File file) {
        forEach(
                document,
                "list",
                list -> forEach(list, "seed", seed -> {
                    final Seed name = parseEnum(seed.getAttributes(), Seed.class, "name");
                    forEach(seed, "group", group -> {
                        final List<Integer> npcIds = Arrays.stream(parseString(group.getAttributes(), "npcIds")
                                        .split(" "))
                                .map(Integer::valueOf)
                                .toList();
                        forEach(
                                group,
                                "place",
                                place -> places.add(Place.builder()
                                        .number(places.size())
                                        .seed(name)
                                        .npcIds(npcIds)
                                        .where(locationOf(place.getAttributes()))
                                        .build()));
                    });
                }));
    }

    private Location locationOf(NamedNodeMap place) {
        return new Location(
                parseInteger(place, "x"),
                parseInteger(place, "y"),
                parseInteger(place, "z"),
                parseInteger(place, "heading", 0));
    }
}
