/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.xml.RecipeData;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.entity.item.recipe.RecipeList;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.recipe.WorkshopOffer;
import app.l2nx.highfive.recipe.Workshops;
import app.l2nx.highfive.recipe.model.RecipeBook;
import app.l2nx.highfive.recipe.model.Workshop;
import app.l2nx.highfive.taskmanagers.AttackStanceTaskManager;
import app.l2nx.highfive.util.FloodProtectors;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("PlayerConfig")
@ResourceLock(WorldLoopExtension.LOCK)
class RequestRecipeShopListSetTest {
    private static final int RECIPE_ID = 10;
    private static final WorkshopOffer BEFORE = new WorkshopOffer(RECIPE_ID, 100);
    private static final WorkshopOffer SENT = new WorkshopOffer(RECIPE_ID, 500);

    private final Player player = WorldTestObjects.player(1);
    private final GameClient client = mock(GameClient.class);
    private final int maxItemsInPacket = PlayerConfig.MAX_ITEM_IN_PACKET;
    private final long maxAdena = PlayerConfig.MAX_ADENA;

    @BeforeEach
    void setLimits() {
        PlayerConfig.MAX_ITEM_IN_PACKET = 10;
        PlayerConfig.MAX_ADENA = 1_000_000;
    }

    @AfterEach
    void restoreLimits() {
        PlayerConfig.MAX_ITEM_IN_PACKET = maxItemsInPacket;
        PlayerConfig.MAX_ADENA = maxAdena;
    }

    @Nested
    class Run {
        @ParameterizedTest(name = "skill {0}: opened {1}")
        @CsvSource({"3, true", "2, false"})
        void run_shouldOpenTheWorkshop_onlyWithTheSkillForItsRecipes(int skill, boolean expected) {
            final RecipeList recipe = mock(RecipeList.class);
            when(recipe.getLevel()).thenReturn(3);
            when(recipe.isDwarvenRecipe()).thenReturn(true);
            final RecipeData recipes = mock(RecipeData.class);
            when(recipes.getRecipeList(RECIPE_ID)).thenReturn(recipe);
            final FloodProtectors floodProtectors = mock(FloodProtectors.class);
            when(floodProtectors.canPerformTransaction()).thenReturn(true);
            when(client.getFloodProtectors()).thenReturn(floodProtectors);
            when(client.getPlayer()).thenReturn(player);
            when(player.canOpenPrivateStore()).thenReturn(true);
            when(player.getSkillLevel(CommonSkill.CREATE_DWARVEN.getId())).thenReturn(skill);

            final List<WorkshopOffer> actual = WorldLoopExtension.callInPass(() -> {
                RecipeBook.KEY.attach(player, new RecipeBook(List.of(), Map.of(0, List.of(RECIPE_ID))));
                Workshop.KEY.attach(player, new Workshop(null, List.of(BEFORE)));
                try (MockedStatic<RecipeData> data = mockStatic(RecipeData.class);
                        MockedStatic<AttackStanceTaskManager> stances = mockStatic(AttackStanceTaskManager.class)) {
                    data.when(RecipeData::getInstance).thenReturn(recipes);
                    stances.when(AttackStanceTaskManager::getInstance).thenReturn(mock(AttackStanceTaskManager.class));
                    send(SENT);
                }
                return Workshops.offersOf(player);
            });

            assertThat(actual).containsExactly(expected ? SENT : BEFORE);
            if (expected) {
                verify(player).setPrivateStoreType(PrivateStoreType.MANUFACTURE);
            } else {
                verify(player, never()).setPrivateStoreType(any());
            }
        }
    }

    private void send(WorkshopOffer offer) {
        final ByteBuf frame =
                Unpooled.buffer().writeIntLE(1).writeIntLE(offer.recipeId()).writeLongLE(offer.price());
        final RequestRecipeShopListSet packet = new RequestRecipeShopListSet();
        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }
        packet.run();
    }
}
