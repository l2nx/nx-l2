/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.prices;

import static org.mockito.Mockito.mock;

import app.l2nx.highfive.data.holders.RecipeHolder;
import app.l2nx.highfive.data.xml.BuyListData;
import app.l2nx.highfive.data.xml.EnchantItemData;
import app.l2nx.highfive.data.xml.EnchantItemGroupsData;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.MultisellData;
import app.l2nx.highfive.data.xml.RecipeData;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.enchant.EnchantItemGroup;
import app.l2nx.highfive.entity.item.enchant.EnchantScroll;
import app.l2nx.highfive.entity.item.holders.ExtractableProduct;
import app.l2nx.highfive.entity.item.recipe.RecipeList;
import app.l2nx.highfive.mechanics.buylist.BuyListHolder;
import app.l2nx.highfive.mechanics.multisell.Entry;
import app.l2nx.highfive.mechanics.multisell.Ingredient;
import app.l2nx.highfive.mechanics.multisell.ListContainer;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.mechanics.siege.manor.Seed;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.repository.item.BuylistStockRepository;
import app.l2nx.highfive.scripts.prices.Deal.Thing;
import app.l2nx.highfive.util.StatSet;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.IntPredicate;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

/**
 * Every deal the datapack offers without hunting: shops, multisells, crystals, enchanting, recipes, boxes, seal stones,
 * the manor, and the sale to a merchant. Left out: quests, augmenting, the lottery, the trades of single scripts, and
 * taxes, which only make a deal dearer.
 */
final class DealsOfTheDatapack {
    private static final Path DATA = Path.of("data");
    private static final Path SCRIPTS = Path.of("../scripts/src/main/java");
    private static final int ANY_NPC = -1;
    private static final int ANCIENT_ADENA = 5575;
    private static final int MOST_ENCHANT = 16;

    private static final Pattern NPC = Pattern.compile("<npc [^>]*\\bid=\"(\\d+)\"");
    private static final Pattern NPC_ID = Pattern.compile("\\bnpcId=\"(\\d+)\"");
    private static final Pattern NUMBER = Pattern.compile("\\b(\\d{5})\\b");
    private static final Pattern LINK_TO_MULTISELL = Pattern.compile("multisell[; ]+(\\d+)");

    private final List<Deal> deals = new ArrayList<>();
    private final Set<Integer> npcs;

    private DealsOfTheDatapack() throws IOException {
        npcs = npcsOfTheWorld();
    }

    /** @param withBoard whether the server has switched its community board with shops on */
    static List<Deal> read(boolean withBoard) throws IOException {
        final DealsOfTheDatapack datapack = new DealsOfTheDatapack();
        datapack.addShops();
        datapack.addMultisells(withBoard ? Set.of() : multisellsOfTheBoardOnly());
        datapack.addEnchanting();
        datapack.addRecipes();
        datapack.addSkillsOfBoxes();
        datapack.addSealStones();
        datapack.addManor();
        for (ItemTemplate item : ItemData.getInstance().getAllItems()) {
            if (item != null) {
                datapack.addCrystals(item);
                datapack.addBox(item);
                datapack.addSale(item);
            }
        }
        return List.copyOf(datapack.deals);
    }

    static String name(int itemId) {
        final ItemTemplate item = ItemData.getInstance().getTemplate(itemId);
        return item == null ? "points " + itemId : item.getName();
    }

    private void addShops() throws IOException {
        final BuyListData lists =
                new BuyListData(mock(BuylistStockRepository.class), mock(JdbcAggregateOperations.class));
        lists.load();
        for (int id : numbersOfFiles(DATA.resolve("buylists"))) {
            final BuyListHolder list = lists.getBuyList(id);
            if (npcs.stream().anyMatch(list::isNpcAllowed)) {
                list.getProducts()
                        .forEach(product -> deals.add(Deal.certain(
                                "shop " + id, adena(product.getPrice()), Map.of(Thing.of(product.getItemId()), 1.0))));
            }
        }
    }

    private void addMultisells(Set<Integer> closed) throws IOException {
        for (int id : numbersOfFiles(DATA.resolve("multisell"))) {
            final ListContainer list = MultisellData.getInstance().getList(id);
            if (!closed.contains(id)
                    && (list.isNpcAllowed(ANY_NPC) || npcs.stream().anyMatch(list::isNpcAllowed))) {
                list.getEntries().forEach(entry -> addEntry(list, entry));
            }
        }
    }

    private void addEntry(ListContainer list, Entry entry) {
        final String where = "multisell " + list.getListId() + ", entry " + entry.getEntryId();
        final Map<Thing, Double> price = things(entry.getIngredients());
        final Map<Thing, Double> goods = things(entry.getProducts());
        deals.add(Deal.certain(where, price, goods));
        if (!list.getMaintainEnchantment()) {
            return;
        }
        // The goods take over the enchant of what is given for them.
        entry.getIngredients().stream()
                .filter(Ingredient::isArmorOrWeapon)
                .map(Ingredient::getItemId)
                .findFirst()
                .ifPresent(given -> {
                    for (int enchant = 1; enchant <= MOST_ENCHANT; enchant++) {
                        deals.add(Deal.certain(
                                where, enchanted(price, enchant, given::equals), enchanted(goods, enchant, _ -> true)));
                    }
                });
    }

    private static Map<Thing, Double> enchanted(Map<Thing, Double> things, int enchant, IntPredicate which) {
        final Map<Thing, Double> enchanted = new HashMap<>();
        things.forEach((thing, count) -> {
            final ItemTemplate item = ItemData.getInstance().getTemplate(thing.itemId());
            final boolean takes = (item != null) && !(item instanceof EtcItem) && which.test(thing.itemId());
            enchanted.merge(takes ? new Thing(thing.itemId(), enchant) : thing, count, Double::sum);
        });
        return enchanted;
    }

    private static Map<Thing, Double> things(List<Ingredient> ingredients) {
        final Map<Thing, Double> things = new HashMap<>();
        for (Ingredient ingredient : ingredients) {
            things.merge(
                    new Thing(ingredient.getItemId(), ingredient.getEnchantLevel()),
                    (double) ingredient.getItemCount(),
                    Double::sum);
        }
        return things;
    }

    private void addCrystals(ItemTemplate item) {
        if (item.isCrystallizable() && isLasting(item)) {
            for (int enchant = 0; enchant <= MOST_ENCHANT; enchant++) {
                deals.add(Deal.certain(
                        "crystallizer",
                        Map.of(new Thing(item.getId(), enchant), 1.0),
                        Map.of(Thing.of(item.getCrystalItemId()), (double) item.getCrystalCount(enchant))));
            }
        }
    }

    /** Hero weapons need no word: nothing buys one. */
    private static boolean isLasting(ItemTemplate item) {
        return (item.getTime() < 0) && (item.getDuration() < 0);
    }

    private void addEnchanting() {
        final EnchantItemGroupsData groups = EnchantItemGroupsData.getInstance();
        for (EnchantScroll scroll : new EnchantItemData().getScrolls()) {
            for (ItemTemplate item : ItemData.getInstance().getAllItems()) {
                if ((item == null)
                        || !item.isEnchantable()
                        || !isLasting(item)
                        || (item.getCrystalTypePlus() != scroll.getGrade())
                        || ((item instanceof Weapon) != scroll.isWeapon())
                        || (!scroll.getItems().isEmpty() && !scroll.getItems().contains(item.getId()))) {
                    continue;
                }
                final EnchantItemGroup group = groups.getItemGroup(item, 0);
                if (group != null) {
                    for (int enchant = 0; enchant < Math.min(MOST_ENCHANT, scroll.getMaxEnchantLevel()); enchant++) {
                        addEnchant(item, enchant, scroll, (group.getChance(enchant) + scroll.getBonusRate()) / 100);
                    }
                }
            }
        }
    }

    private void addEnchant(ItemTemplate item, int enchant, EnchantScroll scroll, double chance) {
        final Map<Thing, Double> price = Map.of(new Thing(item.getId(), enchant), 1.0, Thing.of(scroll.getId()), 1.0);
        final Thing better = new Thing(item.getId(), enchant + 1);
        if (chance >= 1) {
            deals.add(Deal.certain("enchanting", price, Map.of(better, 1.0)));
            return;
        }
        final Map<Thing, Double> mean = new HashMap<>(Map.of(better, chance));
        if (scroll.isSafe()) {
            mean.put(new Thing(item.getId(), enchant), 1 - chance);
        } else if (scroll.isBlessed()) {
            mean.put(Thing.of(item.getId()), 1 - chance);
        } else {
            final int crystals = item.getCrystalCount(enchant) - ((item.getCrystalCount() + 1) / 2);
            mean.put(Thing.of(item.getCrystalItemId()), (1 - chance) * Math.max(1, crystals));
        }
        deals.add(Deal.chance("enchanting", price, mean));
    }

    private void addRecipes() {
        for (int itemId : RecipeData.getInstance().getAllItemIds()) {
            final RecipeList recipe = RecipeData.getInstance().getRecipeByItemId(itemId);
            final Map<Thing, Double> price = new HashMap<>();
            for (RecipeHolder part : recipe.getRecipes()) {
                price.merge(Thing.of(part.itemId()), (double) part.quantity(), Double::sum);
            }
            final double made = recipe.getSuccessRate() / 100.0;
            final double rare = recipe.hasRareProduct() ? recipe.getRarity() / 100.0 : 0;
            final Map<Thing, Double> mean = new HashMap<>();
            mean.put(Thing.of(recipe.getItemId()), made * (1 - rare) * recipe.getCount());
            if (rare > 0) {
                mean.merge(Thing.of(recipe.getRareItemId()), made * rare * recipe.getRareCount(), Double::sum);
            }
            final String where = "recipe " + recipe.getRecipeName();
            deals.add((made == 1) && (rare == 0) ? Deal.certain(where, price, mean) : Deal.chance(where, price, mean));
        }
    }

    private void addBox(ItemTemplate item) {
        if (!(item instanceof EtcItem box) || (box.getExtractableItems() == null)) {
            return;
        }
        final Map<Thing, Double> certain = new HashMap<>();
        final Map<Thing, Double> mean = new HashMap<>();
        final double each = box.getExtractableItems().stream()
                .mapToDouble(DealsOfTheDatapack::chanceOf)
                .sum();
        // A box that has to give a number of things is drawn from until it has.
        final double draws = Math.max(1, box.getExtractableCountMin() / each);
        for (ExtractableProduct product : box.getExtractableItems()) {
            final Thing thing = Thing.of(product.getId());
            if ((chanceOf(product) >= 1) && (box.getExtractableCountMax() == 0)) {
                certain.merge(thing, (double) product.getMin(), Double::sum);
            }
            mean.merge(thing, draws * chanceOf(product) * (product.getMin() + product.getMax()) / 2, Double::sum);
        }
        deals.add(new Deal("box", Map.of(Thing.of(box.getId()), 1.0), certain, mean));
    }

    private static double chanceOf(ExtractableProduct product) {
        return Math.min(1, product.getChance() / 100_000.0);
    }

    /** Boxes whose skill hands the things out. */
    private void addSkillsOfBoxes() throws IOException {
        final Map<Integer, List<Element>> skills = new HashMap<>();
        for (Path file : files(DATA.resolve("stats/skills"), ".xml")) {
            if (Files.readString(file).contains("\"Restoration")) {
                for (Element effect : elements(document(file).getDocumentElement(), "effect")) {
                    if (effect.getAttribute("name").matches("Restoration(Random)?")) {
                        final Element skill = (Element) effect.getParentNode().getParentNode();
                        skills.computeIfAbsent(Integer.valueOf(skill.getAttribute("id")), _ -> new ArrayList<>())
                                .add(effect);
                    }
                }
            }
        }
        for (ItemTemplate item : ItemData.getInstance().getAllItems()) {
            if ((item != null) && item.hasSkills()) {
                for (SkillHolder skill : item.getSkills()) {
                    skills.getOrDefault(skill.getSkillId(), List.of())
                            .forEach(effect -> addSkillOfABox(item, effect, skill.getSkillLevel()));
                }
            }
        }
    }

    private void addSkillOfABox(ItemTemplate box, Element effect, int level) {
        final Map<Thing, Double> price = Map.of(Thing.of(box.getId()), 1.0);
        if (effect.getAttribute("name").equals("Restoration")) {
            final Thing thing = Thing.of(Integer.parseInt(valueAt(effect, "itemId", level)));
            deals.add(Deal.certain("box", price, Map.of(thing, Double.valueOf(valueAt(effect, "itemCount", level)))));
            return;
        }
        final Map<Thing, Double> mean = new HashMap<>();
        for (Element item : elements(effect, "item")) {
            if (item.hasAttribute("id")) {
                final double chance = Double.parseDouble(((Element) item.getParentNode()).getAttribute("chance")) / 100;
                mean.merge(
                        Thing.of(Integer.parseInt(item.getAttribute("id"))),
                        chance * Double.parseDouble(item.getAttribute("count")),
                        Double::sum);
            }
        }
        deals.add(Deal.chance("box", price, mean));
    }

    /** A value is one for all levels, or has an element for each. */
    private static String valueAt(Element effect, String name, int level) {
        final Element values = elements(effect, name).getFirst();
        return elements(values, "value").stream()
                .filter(value -> value.getAttribute("level").equals(Integer.toString(level)))
                .findFirst()
                .orElse(values)
                .getTextContent()
                .trim();
    }

    private void addSealStones() {
        addSealStone(SevenSigns.SEAL_STONE_BLUE_ID, SevenSigns.calcAncientAdenaReward(1, 0, 0));
        addSealStone(SevenSigns.SEAL_STONE_GREEN_ID, SevenSigns.calcAncientAdenaReward(0, 1, 0));
        addSealStone(SevenSigns.SEAL_STONE_RED_ID, SevenSigns.calcAncientAdenaReward(0, 0, 1));
        deals.add(Deal.certain("priest of the Seven Signs", Map.of(Thing.of(ANCIENT_ADENA), 1.0), adena(1)));
        // Once a day.
        deals.add(Deal.certain(
                "Black Marketeer of Mammon", adena(2_000_000), Map.of(Thing.of(ANCIENT_ADENA), 500_000.0)));
    }

    private void addSealStone(int stone, long ancientAdena) {
        deals.add(Deal.certain(
                "priest of the Seven Signs", Map.of(Thing.of(stone), 1.0), Map.of(Thing.of(ANCIENT_ADENA), (double)
                        ancientAdena)));
    }

    /** At the prices of a lord who gives the most away. */
    private void addManor() {
        for (Element crop : elements(document(DATA.resolve("Seeds.xml")).getDocumentElement(), "crop")) {
            final StatSet values = new StatSet();
            values.set("castleId", ((Element) crop.getParentNode()).getAttribute("id"));
            for (int i = 0; i < crop.getAttributes().getLength(); i++) {
                final Node value = crop.getAttributes().item(i);
                values.set(value.getNodeName(), value.getNodeValue());
            }
            final Seed seed = new Seed(values);
            deals.add(Deal.certain("manor", adena(seed.getSeedMinPrice()), Map.of(Thing.of(seed.getSeedId()), 1.0)));
            for (int type = 1; type <= 2; type++) {
                final ItemTemplate reward = ItemData.getInstance().getTemplate(seed.getReward(type));
                if ((reward != null) && (reward.getReferencePrice() > 0)) {
                    deals.add(Deal.certain(
                            "manor",
                            Map.of(Thing.of(seed.getCropId()), (double) reward.getReferencePrice()),
                            Map.of(Thing.of(reward.getId()), (double) seed.getCropMaxPrice())));
                }
            }
        }
    }

    private void addSale(ItemTemplate item) {
        final int price = item.getReferencePrice() / 2;
        if (!item.isSellable() || (price == 0)) {
            return;
        }
        final int most = item instanceof EtcItem ? 0 : MOST_ENCHANT;
        for (int enchant = 0; enchant <= most; enchant++) {
            deals.add(Deal.certain("merchant", Map.of(new Thing(item.getId(), enchant), 1.0), adena(price)));
        }
    }

    private static Map<Thing, Double> adena(long count) {
        return Map.of(Deal.ADENA, (double) count);
    }

    /** Whom the data spawn, and whom a script may: it names the NPC by its number. */
    private static Set<Integer> npcsOfTheWorld() throws IOException {
        final Set<Integer> npcs = new TreeSet<>();
        for (Path folder : List.of(DATA.resolve("spawns"), DATA.resolve("instances"))) {
            for (Path file : files(folder, ".xml")) {
                collect(NPC, file, npcs);
            }
        }
        try (Stream<Path> files = Files.list(DATA)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".xml")).toList()) {
                collect(NPC_ID, file, npcs);
            }
        }
        for (Path file : files(SCRIPTS, ".java")) {
            collect(NUMBER, file, npcs);
        }
        return npcs;
    }

    private static Set<Integer> multisellsOfTheBoardOnly() throws IOException {
        final Set<Integer> ofTheBoard = new HashSet<>();
        final Set<Integer> ofOthers = new HashSet<>();
        for (Path page : files(DATA, ".html", ".htm")) {
            collect(LINK_TO_MULTISELL, page, page.toString().contains("CommunityBoard") ? ofTheBoard : ofOthers);
        }
        ofTheBoard.removeAll(ofOthers);
        return ofTheBoard;
    }

    private static void collect(Pattern number, Path file, Collection<Integer> numbers) throws IOException {
        number.matcher(Files.readString(file)).results().forEach(found -> numbers.add(Integer.valueOf(found.group(1))));
    }

    private static Set<Integer> numbersOfFiles(Path folder) throws IOException {
        final Set<Integer> numbers = new TreeSet<>();
        for (Path file : files(folder, ".xml")) {
            numbers.add(Integer.valueOf(file.getFileName().toString().replace(".xml", "")));
        }
        return numbers;
    }

    private static List<Path> files(Path folder, String... endings) throws IOException {
        try (Stream<Path> files = Files.walk(folder)) {
            return files.filter(path -> Stream.of(endings).anyMatch(path.toString()::endsWith))
                    .sorted()
                    .toList();
        }
    }

    private static Document document(Path file) {
        try {
            return DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file.toFile());
        } catch (IOException | ParserConfigurationException | SAXException e) {
            throw new IllegalStateException(file.toString(), e);
        }
    }

    private static List<Element> elements(Element parent, String name) {
        final NodeList found = parent.getElementsByTagName(name);
        return IntStream.range(0, found.getLength())
                .mapToObj(i -> (Element) found.item(i))
                .toList();
    }
}
