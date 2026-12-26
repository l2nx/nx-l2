/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.xml;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

class RecipeItemsTest {
    @Test
    void everyItemOfARecipe_shouldNameTheHandlerOfTheRecipes() throws IOException {
        final List<Integer> recipeItems = itemsOfTheRecipes();
        final Set<Integer> teaching = itemsWith("handler", "Recipes").stream()
                .map(RecipeItemsTest::idOf)
                .collect(Collectors.toSet());

        assertThat(recipeItems)
                .isNotEmpty()
                .filteredOn(item -> !teaching.contains(item))
                .as("items without the handler")
                .isEmpty();
    }

    @Test
    void everyItemOfTheTypeRecipe_shouldNameTheHandlerOfTheRecipes() throws IOException {
        assertThat(itemsWith("etcitem_type", "RECIPE"))
                .isNotEmpty()
                .filteredOn(item -> !hasValue(item, "handler", "Recipes"))
                .extracting(RecipeItemsTest::idOf)
                .as("items without the handler")
                .isEmpty();
    }

    @Test
    void everyItemOfARecipe_shouldBeNamedByOneRecipeOnly() {
        assertThat(itemsOfTheRecipes()).isNotEmpty().doesNotHaveDuplicates();
    }

    @Test
    void everyItemWithTheHandlerOfTheRecipes_shouldBeARecipe() throws IOException {
        final Set<Integer> named = Set.copyOf(itemsOfTheRecipes());

        assertThat(itemsWith("handler", "Recipes"))
                .isNotEmpty()
                .filteredOn(item -> !named.contains(idOf(item)) && !hasValue(item, "etcitem_type", "RECIPE"))
                .extracting(RecipeItemsTest::idOf)
                .as("items with the handler that are no recipe")
                .isEmpty();
    }

    private static List<Integer> itemsOfTheRecipes() {
        return elements(new File("data/Recipes.xml"), "item")
                .map(recipe -> Integer.valueOf(recipe.getAttribute("recipeId")))
                .toList();
    }

    private static List<Element> itemsWith(String name, String value) throws IOException {
        return itemFiles().stream()
                .flatMap(file -> elements(file, "item"))
                .filter(item -> hasValue(item, name, value))
                .toList();
    }

    private static boolean hasValue(Element item, String name, String value) {
        return elements(item.getElementsByTagName("set"))
                .anyMatch(set -> name.equals(set.getAttribute("name")) && value.equals(set.getAttribute("val")));
    }

    private static int idOf(Element item) {
        return Integer.parseInt(item.getAttribute("id"));
    }

    private static List<File> itemFiles() throws IOException {
        try (Stream<Path> files = Files.list(Path.of("data/stats/items"))) {
            return files.filter(file -> file.toString().endsWith(".xml"))
                    .map(Path::toFile)
                    .toList();
        }
    }

    private static Stream<Element> elements(File file, String name) {
        return elements(IXmlReader.parseXml(file).getElementsByTagName(name));
    }

    private static Stream<Element> elements(NodeList elements) {
        return IntStream.range(0, elements.getLength()).mapToObj(elements::item).map(Element.class::cast);
    }
}
