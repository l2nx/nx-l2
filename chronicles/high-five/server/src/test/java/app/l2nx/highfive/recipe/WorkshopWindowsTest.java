/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.recipe;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Named.named;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.data.xml.RecipeData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Postures;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.entity.item.recipe.RecipeList;
import app.l2nx.highfive.movement.Seats;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.recipe.model.RecipeBook;
import app.l2nx.highfive.recipe.model.Workshop;
import app.l2nx.highfive.recipe.view.WorkshopCraftShown;
import app.l2nx.highfive.recipe.view.WorkshopEditorShown;
import app.l2nx.highfive.recipe.view.WorkshopShown;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.trade.BuffSales;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.trade.view.StoreSignShown;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class WorkshopWindowsTest {
    private static final int MASTER = 7;
    private static final int DWARVEN = 11;
    private static final int COMMON = 12;
    private static final WorkshopOffer BLADE = new WorkshopOffer(DWARVEN, 500);
    private static final WorkshopOffer SOUP = new WorkshopOffer(COMMON, 20);

    private final Player master = mock(Player.class);
    private final Player customer = mock(Player.class);
    private final MockedStatic<PrivateStores> stores = mockStatic(PrivateStores.class);
    private final MockedStatic<Postures> postures = mockStatic(Postures.class);
    private final MockedStatic<BuffSales> sales = mockStatic(BuffSales.class);
    private final MockedStatic<Replication> replication = mockStatic(Replication.class);
    private final MockedStatic<RecipeData> recipeData = mockStatic(RecipeData.class);

    @BeforeEach
    void setUp() {
        final RecipeData recipes = mock(RecipeData.class);
        for (int id : new int[] {DWARVEN, COMMON}) {
            final RecipeList recipe = mock(RecipeList.class);
            when(recipe.getId()).thenReturn(id);
            when(recipes.getRecipeList(id)).thenReturn(recipe);
        }
        recipeData.when(RecipeData::getInstance).thenReturn(recipes);
        when(master.getObjectId()).thenReturn(MASTER);
        when(master.getAdena()).thenReturn(1_000L);
        when(master.getCurrentMp()).thenReturn(30.9);
        when(master.getMaxMp()).thenReturn(90);
        when(customer.getAdena()).thenReturn(50L);
        when(master.getSkillLevel(anyInt())).thenReturn(5);
        WorldLoopExtension.runInPass(() -> {
            RecipeBook.KEY.attach(master, new RecipeBook(List.of(COMMON), Map.of(0, List.of(DWARVEN))));
            Workshop.KEY.attach(master, new Workshop(null, List.of(BLADE, SOUP)));
        });
    }

    @AfterEach
    void close() {
        recipeData.close();
        replication.close();
        sales.close();
        stores.close();
        postures.close();
    }

    @Nested
    class Edit {
        /** One book at a time: an offer of the other one the owner would not see, and would sell all the same. */
        @ParameterizedTest(name = "of dwarves: {0}")
        @CsvSource({"true", "false"})
        void edit_shouldShowOneBook_andForgetTheOffersOfTheOther(boolean dwarven) {
            edit(dwarven);

            final WorkshopOffer kept = dwarven ? BLADE : SOUP;
            verify(master)
                    .tell(WorkshopEditorShown.builder()
                            .ownerHandle(MASTER)
                            .adena(1_000)
                            .dwarven(dwarven)
                            .recipeIds(List.of(kept.recipeId()))
                            .offers(List.of(kept))
                            .build());
            assertThat(WorldLoopExtension.callInPass(() -> Workshops.offersOf(master)))
                    .containsExactly(kept);
        }

        @Test
        void edit_shouldCloseTheOpenStore_andGetTheOwnerUp() {
            stores.when(() -> PrivateStores.isOpen(master)).thenReturn(true);
            WorldLoopExtension.runInPass(() -> Seats.take(master));

            edit(true);

            stores.verify(() -> PrivateStores.close(master));
            verify(master).broadcastUserInfo();
            postures.verify(() -> Postures.standUp(master));
        }

        static Stream<Arguments> refusals() {
            return Stream.of(
                    refusal(
                            "the owner is dead",
                            test -> when(test.master.isAlikeDead()).thenReturn(true)),
                    refusal(
                            "the owner rides",
                            test -> when(test.master.isMounted()).thenReturn(true)),
                    refusal(
                            "the owner sells buffs",
                            test -> test.sales
                                    .when(() -> BuffSales.isOpen(test.master))
                                    .thenReturn(true)));
        }

        private static Arguments refusal(String name, Consumer<WorkshopWindowsTest> given) {
            return arguments(named(name, given));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("refusals")
        void edit_shouldOnlyEndTheClick(Consumer<WorkshopWindowsTest> given) {
            stores.when(() -> PrivateStores.isOpen(master)).thenReturn(true);
            given.accept(WorkshopWindowsTest.this);

            edit(true);

            verify(master).tell(ActionCancelled.INSTANCE);
            verify(master, never()).tell(any(WorkshopEditorShown.class));
            stores.verify(() -> PrivateStores.close(any()), never());
            assertThat(WorldLoopExtension.callInPass(() -> Workshops.offersOf(master)))
                    .containsExactly(BLADE, SOUP);
        }

        private void edit(boolean dwarven) {
            WorldLoopExtension.runInPass(() -> WorkshopWindows.edit(master, dwarven));
        }
    }

    /** The adena is that of the customer, the MP that of the master. */
    @Test
    void show_shouldShowTheOffersAndWhoPaysWithWhat() {
        WorldLoopExtension.runInPass(() -> WorkshopWindows.show(customer, master));

        verify(customer)
                .tell(WorkshopShown.builder()
                        .masterHandle(MASTER)
                        .mp(30)
                        .maxMp(90)
                        .adena(50)
                        .offers(List.of(BLADE, SOUP))
                        .build());
    }

    @Test
    void showCraft_shouldShowThePriceOfTheRecipe_andNothingOfOneThatIsNotOffered() {
        WorldLoopExtension.runInPass(() -> {
            WorkshopWindows.showCraft(customer, master, DWARVEN);
            WorkshopWindows.showCraft(customer, master, 99);
        });

        verify(customer)
                .tell(WorkshopCraftShown.builder()
                        .masterHandle(MASTER)
                        .offer(BLADE)
                        .mp(30)
                        .maxMp(90)
                        .build());
        verify(customer).tell(ActionCancelled.INSTANCE);
    }

    @ParameterizedTest
    @EnumSource(
            value = PrivateStoreType.class,
            names = {"MANUFACTURE", "SELL", "NONE"})
    void showSign_shouldHangOutTheSignOfAnOpenWorkshopOnly(PrivateStoreType kind) {
        stores.when(() -> PrivateStores.kindOf(master)).thenReturn(kind);

        WorldLoopExtension.runInPass(() -> {
            Workshops.setTitle(master, "Blades");
            WorkshopWindows.showSign(master, List.of(customer));
        });

        if (kind == PrivateStoreType.MANUFACTURE) {
            final StoreSignShown sign = new StoreSignShown(MASTER, PrivateStoreType.MANUFACTURE, "Blades");
            replication.verify(() -> Replication.tell(master, List.of(customer), sign));
        } else {
            replication.verifyNoInteractions();
        }
        verifyNoMoreInteractions(customer);
    }
}
