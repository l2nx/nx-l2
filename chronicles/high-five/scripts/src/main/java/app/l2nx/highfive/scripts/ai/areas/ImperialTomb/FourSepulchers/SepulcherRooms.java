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
package app.l2nx.highfive.scripts.ai.areas.ImperialTomb.FourSepulchers;

import app.l2nx.highfive.data.xml.IXmlReader;
import app.l2nx.highfive.entity.Location;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.w3c.dom.Document;
import org.w3c.dom.NamedNodeMap;

/** Who stands in the rooms of the four tombs, from the file of the script. A mistake in it stops the start. */
final class SepulcherRooms implements IXmlReader {
    private final Map<Room, List<Monster>> rooms = new HashMap<>();

    private record Room(int tomb, int number) {}

    record Monster(int npcId, Location place) {}

    SepulcherRooms() {
        load();
    }

    List<Monster> of(int tomb, int room) {
        return rooms.getOrDefault(new Room(tomb, room), List.of());
    }

    @Override
    public void load() {
        parseDatapackFile("data/scripts/ai/areas/ImperialTomb/FourSepulchers/FourSepulchers.xml");
    }

    @Override
    public void parseDocument(Document document, File file) {
        forEach(document, "list", list -> forEach(list, "spawn", spawn -> add(spawn.getAttributes())));
    }

    private void add(NamedNodeMap spawn) {
        rooms.computeIfAbsent(
                        new Room(parseInteger(spawn, "sepulcherId"), parseInteger(spawn, "wave")),
                        _ -> new ArrayList<>())
                .add(new Monster(
                        parseInteger(spawn, "npcId"),
                        new Location(
                                parseInteger(spawn, "x"),
                                parseInteger(spawn, "y"),
                                parseInteger(spawn, "z"),
                                parseInteger(spawn, "heading"))));
    }
}
