/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.recipe.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.RecipeData;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Postures;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.entity.item.recipe.RecipeList;
import app.l2nx.highfive.item.ItemSettings;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.recipe.WorkshopOffer;
import app.l2nx.highfive.recipe.Workshops;
import app.l2nx.highfive.recipe.model.RecipeBook;
import app.l2nx.highfive.recipe.model.Workshop;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.trade.StoreOpener;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.ITEM")
class OpenWorkshopHandlerTest {
    private static final int RECIPE_ID = 10;
    private static final WorkshopOffer BEFORE = new WorkshopOffer(RECIPE_ID, 100);
    private static final WorkshopOffer SENT = new WorkshopOffer(RECIPE_ID, 500);

    private final Player player = WorldTestObjects.player(1);
    private final StoreOpener opener = mock(StoreOpener.class);
    private final RecipeList recipe = mock(RecipeList.class);
    private final ChangedSetting<ItemSettings> maxAdena = ChangedSetting.of(GameSettings.ITEM, "max-adena=1000000");
    private MockedStatic<RecipeData> data;
    private MockedStatic<Postures> postures;

    @BeforeEach
    void setUp() {
        when(recipe.getLevel()).thenReturn(3);
        when(recipe.isDwarvenRecipe()).thenReturn(true);
        when(player.getSkillLevel(CommonSkill.CREATE_DWARVEN.getId())).thenReturn(3);
        when(opener.mayOpen(player)).thenReturn(true);
        final RecipeData recipes = mock(RecipeData.class);
        when(recipes.getRecipeList(RECIPE_ID)).thenReturn(recipe);
        data = mockStatic(RecipeData.class);
        postures = mockStatic(Postures.class);
        data.when(RecipeData::getInstance).thenReturn(recipes);
        WorldLoopExtension.runInPass(() -> {
            RecipeBook.KEY.attach(player, new RecipeBook(List.of(), Map.of(0, List.of(RECIPE_ID))));
            Workshop.KEY.attach(player, new Workshop(null, List.of(BEFORE)));
            PrivateStores.open(player, PrivateStoreType.SELL);
        });
    }

    @AfterEach
    void tearDown() {
        data.close();
        postures.close();
        maxAdena.close();
    }

    @Test
    void handle_shouldOpenTheWorkshopWithItsOffers() {
        assertThat(after(SENT)).containsExactly(PrivateStoreType.MANUFACTURE, List.of(SENT));
    }

    @Test
    void handle_shouldRefuse_whenThePlayerHasNoSkillForARecipe() {
        when(player.getSkillLevel(CommonSkill.CREATE_DWARVEN.getId())).thenReturn(2);

        assertThat(after(SENT)).containsExactly(PrivateStoreType.SELL, List.of(BEFORE));
        verify(player).tell(ServerText.WORKSHOP_ONLY_WHAT_YOU_CAN_CRAFT);
    }

    @Test
    void handle_shouldRefuse_whenThePlayerDoesNotHoldARecipe() {
        WorldLoopExtension.runInPass(() -> RecipeBook.KEY.attach(player, new RecipeBook(List.of(), Map.of())));

        assertThat(after(SENT)).containsExactly(PrivateStoreType.SELL, List.of(BEFORE));
        verify(player).tell(ServerText.WORKSHOP_ONLY_WHAT_YOU_CAN_CRAFT);
    }

    @Test
    void handle_shouldRefuse_whenAPriceIsAboveTheAdenaLimit() {
        assertThat(after(new WorkshopOffer(RECIPE_ID, 1_000_001)))
                .containsExactly(PrivateStoreType.SELL, List.of(BEFORE));
        verify(player).tell(MessageKey.YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT);
    }

    @Test
    void handle_shouldRefuse_whenNoStoreMayOpenNow() {
        when(opener.mayOpen(player)).thenReturn(false);

        assertThat(after(SENT)).containsExactly(PrivateStoreType.SELL, List.of(BEFORE));
    }

    @Test
    void handle_shouldCloseTheStore_whenNothingIsOffered() {
        assertThat(after()).containsExactly(PrivateStoreType.NONE, List.of(BEFORE));
        verify(opener, never()).mayOpen(any());
    }

    private List<Object> after(WorkshopOffer... offers) {
        return WorldLoopExtension.callInPass(() -> {
            new OpenWorkshopHandler(opener).handle(player, new OpenWorkshop(List.of(offers)));
            return List.of(PrivateStores.kindOf(player), Workshops.offersOf(player));
        });
    }
}
