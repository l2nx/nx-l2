/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.siege;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.data.xml.IXmlReader;
import app.l2nx.highfive.entity.actor.instance.Defender;
import java.io.File;
import java.util.Map;
import java.util.TreeMap;
import javax.xml.xpath.XPath;
import javax.xml.xpath.XPathExpressionException;
import javax.xml.xpath.XPathFactory;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.w3c.dom.Document;

class MercenariesOfTheDatapackTest {
    private static final File MERCENARIES = new File(".", "data/stats/npcs/35000-35099.xml");

    @Test
    void ticket_shouldHireADefender_forEveryTicketOfTheManager() throws XPathExpressionException {
        final Document npcs = IXmlReader.parseXml(MERCENARIES);
        final XPath xpath = XPathFactory.newInstance().newXPath();
        final Map<Integer, ?> tickets =
                (Map<Integer, ?>) ReflectionTestUtils.getField(MercTicketManager.class, "TICKET_TYPES");

        final Map<Integer, String> hired = new TreeMap<>();
        for (Object ticket : tickets.values()) {
            final int npcId = ReflectionTestUtils.<Integer>invokeMethod(ticket, "npcId");
            hired.put(npcId, xpath.evaluate("/list/npc[@id=%d]/@type".formatted(npcId), npcs));
        }

        assertThat(hired).as("npc id and type").isNotEmpty();
        hired.values().removeIf(Defender.class.getSimpleName()::equals);
        assertThat(hired).as("npc id and type of those who do not defend").isEmpty();
    }
}
