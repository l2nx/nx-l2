/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.xml;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.actor.Npc;
import java.io.File;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

class NpcTemplateTypeTest {
    private final TreeMap<Integer, String> types = new TreeMap<>();

    @Test
    void type_shouldNameAnNpcClass_forEveryTemplateOfTheDatapack() {
        final IXmlReader reader = new IXmlReader() {
            @Override
            public void load() {
                parseDatapackDirectory("data/stats/npcs", true);
            }

            @Override
            public void parseDocument(Document document, File file) {
                final NodeList npcs = document.getElementsByTagName("npc");
                for (int i = 0; i < npcs.getLength(); i++) {
                    final Element npc = (Element) npcs.item(i);
                    if (npc.hasAttribute("id") && npc.hasAttribute("type")) {
                        types.put(Integer.valueOf(npc.getAttribute("id")), npc.getAttribute("type"));
                    }
                }
            }
        };

        reader.load();
        final int read = types.size();
        types.values().removeIf(NpcTemplateTypeTest::isNpcClass);

        assertThat(read).isGreaterThan(9_000);
        assertThat(types).isEmpty();
    }

    private static boolean isNpcClass(String type) {
        try {
            Class.forName("app.l2nx.highfive.entity.actor.instance." + type, false, Npc.class.getClassLoader())
                    .asSubclass(Npc.class);
            return true;
        } catch (ClassNotFoundException | ClassCastException e) {
            return false;
        }
    }
}
