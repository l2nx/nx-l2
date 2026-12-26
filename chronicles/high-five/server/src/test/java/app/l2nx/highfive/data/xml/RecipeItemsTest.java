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
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

class RecipeItemsTest {
    @Test
    void everyItemOfARecipe_shouldNameTheHandlerOfTheRecipes() throws IOException {
        final List<Integer> recipeItems = itemsOfTheRecipes();
        final Set<Integer> teaching = itemsThatTeachARecipe();

        assertThat(recipeItems)
                .isNotEmpty()
                .filteredOn(item -> !teaching.contains(item))
                .as("items without the handler")
                .isEmpty();
    }

    @Test
    void everyItemOfARecipe_shouldBeNamedByOneRecipeOnly() {
        assertThat(itemsOfTheRecipes()).isNotEmpty().doesNotHaveDuplicates();
    }

    private static List<Integer> itemsOfTheRecipes() {
        return elements(new File("data/Recipes.xml"), "item")
                .map(recipe -> Integer.valueOf(recipe.getAttribute("recipeId")))
                .toList();
    }

    private static Set<Integer> itemsThatTeachARecipe() throws IOException {
        final Set<Integer> items = new HashSet<>();
        for (File file : itemFiles()) {
            elements(file, "set")
                    .filter(set -> "handler".equals(set.getAttribute("name")))
                    .filter(set -> "Recipes".equals(set.getAttribute("val")))
                    .map(set -> (Element) set.getParentNode())
                    .forEach(item -> items.add(Integer.valueOf(item.getAttribute("id"))));
        }
        return items;
    }

    private static List<File> itemFiles() throws IOException {
        try (Stream<Path> files = Files.list(Path.of("data/stats/items"))) {
            return files.filter(file -> file.toString().endsWith(".xml"))
                    .map(Path::toFile)
                    .toList();
        }
    }

    private static Stream<Element> elements(File file, String name) {
        final NodeList elements = IXmlReader.parseXml(file).getElementsByTagName(name);
        return IntStream.range(0, elements.getLength()).mapToObj(elements::item).map(Element.class::cast);
    }
}
