/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.stats;

import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.data.xml.IXmlReader;
import java.io.File;
import org.w3c.dom.Document;

/** What each point of a base stat is worth. */
class StatBonusReader implements IXmlReader {
    @Override
    public void load() {
        parseFile(new File(ServerConfig.DATAPACK_ROOT, "data/stats/statBonus.xml"));
    }

    @Override
    public void parseDocument(Document document, File file) {
        forEach(
                document,
                "list",
                list -> forEach(list, IXmlReader::isNode, node -> {
                    final BaseStat stat = BaseStat.valueOf(node.getNodeName());
                    forEach(
                            node,
                            "stat",
                            point -> stat.setBonus(
                                    parseInteger(point.getAttributes(), "value"),
                                    parseDouble(point.getAttributes(), "bonus")));
                }));
    }
}
