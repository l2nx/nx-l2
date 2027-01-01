/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.subclass;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.intThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.enums.CategoryType;
import app.l2nx.highfive.data.xml.CategoryData;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.subclass.ClassMasterTerms.Offer;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Supplier;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

class ClassMasterTermsTest {
    private static final int BOOK_OF_GIANTS = 6622;
    private static final int UNKNOWN_ITEM = 999_999;
    private static final String FREE = offer("FIRST_CLASS_GROUP", "<rewards/>");
    private static final String PAID =
            offer("FIRST_CLASS_GROUP", "<conditions><item id=\"57\" count=\"5\"/></conditions>");
    private static final String REWARDED = offer("FIRST_CLASS_GROUP", "<rewards><item id=\"6622\"/></rewards>");
    private static final String PAID_BY_OTHERS =
            offer("SECOND_CLASS_GROUP", "<conditions><item id=\"57\"/></conditions>");

    private final ClassMasterTerms terms = new ClassMasterTerms();

    @TempDir
    private Path folder;

    private static String offer(String group, String rest) {
        return "<classChangeOption name=\"Offer\"><appliesTo><category>%s</category></appliesTo>%s</classChangeOption>"
                .formatted(group, rest);
    }

    private static String fileWith(String offers) {
        return """
                <list xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                    xsi:noNamespaceSchemaLocation="../data/xsd/classMaster.xsd">
                    <classMaster classChangeEnabled="true">%s</classMaster>
                </list>
                """.formatted(offers);
    }

    private static String shippedWithEverythingOn() throws IOException {
        return Files.readString(Path.of("config/ClassMaster.xml")).replace("=\"false\"", "=\"true\"");
    }

    private void read(String content) throws IOException {
        final Path file = folder.resolve("ClassMaster.xml");
        Files.writeString(
                file,
                content.replace(
                        "../data/xsd/classMaster.xsd",
                        Path.of("data/xsd/classMaster.xsd").toUri().toString()));
        final ItemData items = mock(ItemData.class);
        when(items.getTemplate(intThat(id -> id != UNKNOWN_ITEM))).thenReturn(mock(ItemTemplate.class));
        try (MockedStatic<ItemData> bridge = mockStatic(ItemData.class)) {
            bridge.when(ItemData::getInstance).thenReturn(items);
            terms.parseFile(file.toFile());
        }
    }

    /** The Human Fighter is of the first group, the Warrior of the second, and so on. */
    private <T> T ask(Supplier<T> question) {
        final List<CategoryType> groups = List.of(
                CategoryType.FIRST_CLASS_GROUP,
                CategoryType.SECOND_CLASS_GROUP,
                CategoryType.THIRD_CLASS_GROUP,
                CategoryType.FOURTH_CLASS_GROUP);
        final CategoryData categories = mock(CategoryData.class);
        when(categories.isInCategory(any(), anyInt()))
                .thenAnswer(call -> groups.indexOf(call.<CategoryType>getArgument(0))
                        == PlayerClass.getPlayerClass(call.getArgument(1)).level());
        try (MockedStatic<CategoryData> bridge = mockStatic(CategoryData.class)) {
            bridge.when(CategoryData::getInstance).thenReturn(categories);
            return question.get();
        }
    }

    @Nested
    class Load {
        @Test
        void load_shouldOfferNothing_asShipped() {
            terms.load();

            assertThat(terms.isEnabled()).isFalse();
            assertThat(terms.isSpawned()).isFalse();
            assertThat(terms.reminds()).isFalse();
            assertThat(terms.getOffers()).isEmpty();
        }

        @Test
        void load_shouldKeepTheOffersInTheirOrder_whenEverythingIsOn() throws IOException {
            read(shippedWithEverythingOn());

            assertThat(terms.isEnabled()).isTrue();
            assertThat(terms.isSpawned()).isTrue();
            assertThat(terms.reminds()).isTrue();
            assertThat(terms.getOffers())
                    .extracting(Offer::name, Offer::groups)
                    .containsExactly(
                            tuple("Free", List.of(CategoryType.FIRST_CLASS_GROUP)),
                            tuple("1,000,000 Adena", List.of(CategoryType.SECOND_CLASS_GROUP)));
            assertThat(terms.getOffers().getFirst().cost()).isEmpty();
            assertThat(terms.getOffers().getLast().cost())
                    .extracting(ItemHolder::getId, ItemHolder::getCount)
                    .containsExactly(tuple(Inventory.ADENA_ID, 1_000_000L));
            assertThat(terms.getOffers())
                    .allMatch(offer -> offer.rewards().isEmpty())
                    .noneMatch(Offer::noble)
                    .noneMatch(Offer::hero);
        }

        @Test
        void load_shouldSpawnButNotRemind_whenTheFileDoesNotSay() throws IOException {
            read(fileWith(FREE));

            assertThat(terms.isSpawned()).isTrue();
            assertThat(terms.reminds()).isFalse();
        }

        @ParameterizedTest(name = "{0}")
        @CsvSource(
                delimiter = '|',
                value = {
                    "unknown group | <category>FIFTH_CLASS_GROUP</category> | there is no category FIFTH_CLASS_GROUP",
                    "no group | <!-- nobody --> | cvc-complex-type"
                })
        void load_shouldStopTheStart_whenAnOfferIsFor(String nobody, String wrong, String reason) throws IOException {
            final String mistaken = shippedWithEverythingOn().replace("<category>FIRST_CLASS_GROUP</category>", wrong);

            assertThatThrownBy(() -> read(mistaken))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("ClassMaster.xml")
                    .hasMessageContaining(reason);
        }

        @ParameterizedTest
        @ValueSource(strings = {"conditions", "rewards"})
        void load_shouldStopTheStart_whenAnItemHasNoId(String part) {
            final String mistaken =
                    fileWith(offer("FIRST_CLASS_GROUP", "<%1$s><item count=\"5\"/></%1$s>".formatted(part)));

            assertThatThrownBy(() -> read(mistaken))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("ClassMaster.xml")
                    .hasMessageContaining("'id' must appear on element 'item'");
        }

        @ParameterizedTest
        @ValueSource(strings = {"conditions", "rewards"})
        void load_shouldStopTheStart_whenAnItemIsUnknown(String part) {
            final String mistaken =
                    fileWith(offer("FIRST_CLASS_GROUP", "<%1$s><item id=\"999999\"/></%1$s>".formatted(part)));

            assertThatThrownBy(() -> read(mistaken))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("ClassMaster.xml")
                    .hasMessageContaining("there is no item 999999");
        }

        @Test
        void load_shouldReadTheRanks_amongTheRewards() throws IOException {
            read(fileWith(offer(
                    "THIRD_CLASS_GROUP", "<rewards><setNoble/><item id=\"6622\" count=\"2\"/><setHero/></rewards>")));

            final Offer actual = terms.getOffers().getFirst();
            assertThat(actual.noble()).isTrue();
            assertThat(actual.hero()).isTrue();
            assertThat(actual.rewards())
                    .extracting(ItemHolder::getId, ItemHolder::getCount)
                    .containsExactly(tuple(BOOK_OF_GIANTS, 2L));
        }

        @Test
        void load_shouldReadEveryGroupOfAnOffer() throws IOException {
            read(fileWith(offer("FIRST_CLASS_GROUP</category><category>SECOND_CLASS_GROUP", "")));

            assertThat(terms.getOffers().getFirst().groups())
                    .containsExactly(CategoryType.FIRST_CLASS_GROUP, CategoryType.SECOND_CLASS_GROUP);
        }

        @Test
        void load_shouldReadTheShippedExample_whenUncommented() throws IOException {
            read(shippedWithEverythingOn().replaceAll("(?s)<!--[^<]*(<classChangeOption.*?)-->", "$1"));

            final Offer actual = terms.getOffers().getLast();
            assertThat(actual.groups()).containsExactly(CategoryType.THIRD_CLASS_GROUP);
            assertThat(actual.rewards()).extracting(ItemHolder::getId).containsExactly(BOOK_OF_GIANTS);
            assertThat(actual.cost())
                    .extracting(ItemHolder::getId)
                    .containsExactly(Inventory.ADENA_ID, Inventory.ANCIENT_ADENA_ID);
        }
    }

    @Nested
    class OffersFor {
        @Test
        void offersFor_shouldTellThoseForAGroupOfTheClass() throws IOException {
            read(fileWith(FREE + PAID_BY_OTHERS + PAID));
            final List<Offer> all = terms.getOffers();

            assertThat(ask(() -> terms.offersFor(PlayerClass.FIGHTER))).containsExactly(all.getFirst(), all.getLast());
            assertThat(ask(() -> terms.offersFor(PlayerClass.WARRIOR))).containsExactly(all.get(1));
            assertThat(ask(() -> terms.offersFor(PlayerClass.DUELIST))).isEmpty();
        }
    }

    @Nested
    class LetsChoose {
        @ParameterizedTest(name = "{0}: {1}")
        @CsvSource({
            "none, false",
            "two for free, false",
            "one with a cost, true",
            "one with rewards, false",
            "two with rewards, true",
            "a cost for others, false"
        })
        void letsChoose_shouldNeedACost_orRewardsToPickFrom(String offers, boolean expected) throws IOException {
            read(fileWith(
                    switch (offers) {
                        case "none" -> PAID_BY_OTHERS;
                        case "two for free" -> FREE + FREE;
                        case "one with a cost" -> PAID;
                        case "one with rewards" -> FREE + REWARDED;
                        case "two with rewards" -> REWARDED + REWARDED;
                        case "a cost for others" -> FREE + PAID_BY_OTHERS;
                        default -> throw new IllegalArgumentException(offers);
                    }));

            assertThat(ask(() -> terms.letsChoose(PlayerClass.FIGHTER))).isEqualTo(expected);
        }
    }
}
