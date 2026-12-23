/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.holders.RecipeHolder;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.RecipeData;
import app.l2nx.highfive.entity.Bare;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.recipe.RecipeList;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.network.CrowdConnections;
import app.l2nx.highfive.network.protocol.p557.mapper.P557Benchmarks;
import app.l2nx.highfive.recipe.Crafts;
import app.l2nx.highfive.recipe.model.RecipeBook;
import app.l2nx.highfive.util.StatSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Level;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.annotations.Warmup;

/** One piece crafted by a loaded character. Run from the datapack directory. */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(1)
@State(Scope.Thread)
public class CraftBenchmark {
    private static final int RECIPE = 1;
    private static final int MATERIALS = 6;
    private static final int FIRST_MATERIAL = 40_000;
    private static final int PRODUCT = FIRST_MATERIAL - 1;

    private static final long ENOUGH = 1_000_000_000_000L;

    @Param({"140", "240"})
    private int otherItems;

    /** Whether a client of protocol 557 is told of it. */
    @Param({"false", "true"})
    private boolean connected;

    private CharacterFixture fixture;
    private CrowdConnections connections;
    private Player player;

    @Setup
    public void setUp() {
        PlayerConfig.load();
        // The bag may be fuller than that of any player.
        PlayerConfig.INVENTORY_MAXIMUM_NO_DWARF = 1_000;
        fixture = new CharacterFixture(100, otherItems, 0);
        fixture.open();
        player = fixture.player();
        final ItemTemplate[] templates = new ItemTemplate[FIRST_MATERIAL + MATERIALS];
        for (int id = FIRST_MATERIAL - 1; id < templates.length; id++) {
            templates[id] =
                    new EtcItem(new StatSet(Map.of("item_id", id, "name", "Bench " + id, "is_stackable", true)));
        }
        final ItemData items = new ItemData();
        Bare.set(ItemData.class, items, "allItems", templates);
        connections = new CrowdConnections(P557Benchmarks.crafting(items), 557, 1);
        if (connected) {
            Bare.set(Player.class, player, "client", Bare.client(connections.connect()));
        }
        final RecipeList recipe = new RecipeList(
                new StatSet(Map.of(
                        "id",
                        RECIPE,
                        "craftLevel",
                        0,
                        "recipeId",
                        1,
                        "recipeName",
                        "bench",
                        "successRate",
                        100,
                        "itemId",
                        PRODUCT,
                        "count",
                        1,
                        "mpCost",
                        0,
                        "isDwarvenRecipe",
                        true)),
                false);
        for (int i = 0; i < MATERIALS; i++) {
            recipe.addRecipe(new RecipeHolder(FIRST_MATERIAL + i, 5));
            final Item stack = new Item(IdManager.getInstance().getNextId(), (EtcItem) templates[FIRST_MATERIAL + i]);
            stack.setCount(ENOUGH);
            player.getInventory().addItem(ItemProcessType.NONE, stack, player, null);
        }
        Bare.set(RecipeData.class, RecipeData.getInstance(), "recipes", Map.of(RECIPE, recipe));
        RecipeBook.KEY.attach(player, new RecipeBook(List.of(RECIPE), Map.of()));
        player.getInventory().showFirst();
        if (!Crafts.craft(player, RECIPE)) {
            throw new IllegalStateException("The craft was refused");
        }
        if (connected && (connections.drain() == 0)) {
            throw new IllegalStateException("The client was told nothing");
        }
    }

    /** Not for each piece: the work of the network threads stays out of what is measured. */
    @Setup(Level.Iteration)
    public void drain() {
        connections.drain();
    }

    @TearDown
    public void tearDown() {
        connections.close();
        fixture.close();
    }

    @Benchmark
    public boolean piece() {
        return Crafts.craft(player, RECIPE);
    }
}
