/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.residence;

import app.l2nx.highfive.data.xml.IXmlReader;
import app.l2nx.highfive.util.StatSet;
import java.io.File;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.w3c.dom.Document;
import org.w3c.dom.Node;
import org.xml.sax.SAXParseException;

/** What it costs to rent a function of a residence, and to improve a castle. Read at the start only. */
@Slf4j
public final class ResidencePrices implements IXmlReader {
    private final Map<ResidenceKind, Map<Rental, RentTerms>> rents = new EnumMap<>(ResidenceKind.class);
    private final Map<CastlePart, Map<Integer, Integer>> upgrades = new EnumMap<>(CastlePart.class);

    ResidencePrices() {}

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
        parseDatapackFile("data/ResidenceFunctions.xml");
        log.info("Loaded the prices of {} kinds of residences.", rents.size());
    }

    @Override
    public void parseDocument(Document document, File file) {
        forEach(document, "list", list -> {
            for (ResidenceKind kind : ResidenceKind.values()) {
                forEach(list, kind.getElement(), residence -> {
                    forEach(residence, "function", function -> readRent(kind, function));
                    forEach(residence, "upgrade", this::readUpgrade);
                });
            }
        });
    }

    private void readRent(ResidenceKind kind, Node function) {
        final Rental rental = parseEnum(function.getAttributes(), Rental.class, "name");
        final Map<Integer, RentTerms.Level> levels = new HashMap<>();
        forEach(function, "level", node -> {
            final StatSet level = new StatSet(parseAttributes(node));
            levels.put(
                    level.getInt("value"),
                    RentTerms.Level.builder()
                            .fee(level.getInt("fee"))
                            .grades(gradesOf(level.getString("grades", null)))
                            .build());
        });
        rents.computeIfAbsent(kind, _ -> new EnumMap<>(Rental.class))
                .put(
                        rental,
                        RentTerms.builder()
                                .of(rental + " of a " + kind)
                                .days(parseInteger(function.getAttributes(), "days"))
                                .levels(levels)
                                .build());
    }

    private static Set<Integer> gradesOf(String grades) {
        if (grades == null) {
            return Set.of();
        }
        return Arrays.stream(StringUtils.split(grades)).map(Integer::valueOf).collect(Collectors.toSet());
    }

    private void readUpgrade(Node upgrade) {
        final Map<Integer, Integer> prices = new HashMap<>();
        forEach(upgrade, "level", node -> {
            final StatSet level = new StatSet(parseAttributes(node));
            prices.put(level.getInt("value"), level.getInt("fee"));
        });
        upgrades.put(parseEnum(upgrade.getAttributes(), CastlePart.class, "part"), prices);
    }

    public RentTerms of(ResidenceKind kind, Rental rental) {
        final RentTerms terms = rents.getOrDefault(kind, Map.of()).get(rental);
        if (terms == null) {
            throw new IllegalArgumentException("A " + kind + " has no " + rental);
        }
        return terms;
    }

    /** Before the Seal of Strife changes it. */
    public int ofUpgrade(CastlePart part, int level) {
        final Integer price = upgrades.getOrDefault(part, Map.of()).get(level);
        if (price == null) {
            throw new IllegalArgumentException("There is no level " + level + " of " + part);
        }
        return price;
    }

    // TODO: callers receive a bean through their constructor (#41).
    public static ResidencePrices getInstance() {
        return Holder.INSTANCE;
    }

    private static final class Holder {
        private static final ResidencePrices INSTANCE = new ResidencePrices();

        static {
            INSTANCE.load();
        }
    }
}
