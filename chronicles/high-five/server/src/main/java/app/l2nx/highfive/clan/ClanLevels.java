/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan;

import app.l2nx.highfive.data.xml.IXmlReader;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.util.StatSet;
import java.io.File;
import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;
import lombok.Builder;
import lombok.extern.slf4j.Slf4j;
import org.w3c.dom.Document;
import org.xml.sax.SAXParseException;

/** What each level of a clan costs. Read at the start only. */
@Slf4j
public final class ClanLevels implements IXmlReader {
    private final Map<Integer, Price> prices = new TreeMap<>();

    ClanLevels() {}

    /**
     * @param item {@code null} for none
     * @param members at least so many
     * @param territory whether the clan has to own one
     */
    @Builder(toBuilder = true)
    public record Price(int sp, ItemHolder item, int reputation, int members, boolean territory) {}

    /** What a clan has to pay is not guessed: a mistake in the file stops the start. */
    @Override
    public boolean refusesBadFiles() {
        return true;
    }

    @Override
    public void onSchemaError(File file, SAXParseException error) {
        throw new IllegalArgumentException("line " + error.getLineNumber() + ": " + error.getMessage(), error);
    }

    @Override
    public void load() {
        parseDatapackFile("data/ClanLevels.xml");
        log.info("Loaded {} levels of clans.", prices.size());
    }

    @Override
    public void parseDocument(Document document, File file) {
        forEach(
                document,
                "list",
                list -> forEach(list, "level", node -> {
                    final StatSet level = new StatSet(parseAttributes(node));
                    prices.put(
                            level.getInt("value"),
                            Price.builder()
                                    .sp(level.getInt("sp", 0))
                                    .item(
                                            level.contains("itemId")
                                                    ? new ItemHolder(level.getInt("itemId"), level.getLong("itemCount"))
                                                    : null)
                                    .reputation(level.getInt("reputation", 0))
                                    .members(level.getInt("members", 0))
                                    .territory(level.getBoolean("territory", false))
                                    .build());
                }));
    }

    /** @return {@code null} when there is no such level */
    public Price priceOf(int level) {
        return prices.get(level);
    }

    /** By the level the clan gets. */
    public Map<Integer, Price> prices() {
        return Collections.unmodifiableMap(prices);
    }

    // TODO: callers receive a bean through their constructor (#41).
    public static ClanLevels getInstance() {
        return Holder.INSTANCE;
    }

    private static final class Holder {
        private static final ClanLevels INSTANCE = new ClanLevels();

        static {
            INSTANCE.load();
        }
    }
}
