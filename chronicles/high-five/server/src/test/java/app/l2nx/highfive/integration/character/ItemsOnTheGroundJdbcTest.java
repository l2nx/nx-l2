/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.character;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.LiveItems;
import app.l2nx.highfive.entity.item.instance.LyingItems;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.loot.GroundItems;
import app.l2nx.highfive.managers.CursedWeaponsManager;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.managers.ItemsOnGroundManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.pet.PetInventory;
import app.l2nx.highfive.siege.MercTicketManager;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The ground gives back after a restart what lay there, and an item is never in two places or in none. */
@ResourceLock("GameSettings.ITEM")
class ItemsOnTheGroundJdbcTest extends CharacterLoopFixture {
    private final Npc monster = mock(Npc.class);
    private ItemsOnGroundManager ground;
    private boolean saveDroppedItem;
    private Set<Integer> protectedItems;
    private int playersItemsAfter;

    @BeforeEach
    void startTheGround() {
        saveDroppedItem = GeneralConfig.SAVE_DROPPED_ITEM;
        protectedItems = GeneralConfig.LIST_PROTECTED_ITEMS;
        playersItemsAfter = GeneralConfig.AUTODESTROY_PLAYER_ITEM_AFTER;
        GeneralConfig.SAVE_DROPPED_ITEM = true;
        GeneralConfig.LIST_PROTECTED_ITEMS = Set.of();
        bound.add(bind(MercTicketManager.class, mock(MercTicketManager.class)));
        restart();
    }

    @AfterEach
    void clearTheGround() {
        GeneralConfig.SAVE_DROPPED_ITEM = saveDroppedItem;
        GeneralConfig.LIST_PROTECTED_ITEMS = protectedItems;
        GeneralConfig.AUTODESTROY_PLAYER_ITEM_AFTER = playersItemsAfter;
        forgetWhatLies();
    }

    private void forgetWhatLies() {
        forgetTheWorld();
        JDBC.sql("DELETE FROM items WHERE location = 'VOID'").update();
    }

    @Test
    void put_shouldComeBackWhereItLay_whenTheServerDiesAfterTheSaveOfTheDropper() {
        final Player dropper = login(storedCharacter());
        final UUID stone = drop(dropper, STONE_ID, 1);
        save(dropper);

        restart();

        assertThat(onGround(stone)).isEqualTo("10 20 30 x1");
        assertThat(carried(dropper, STONE_ID)).isZero();
    }

    @Test
    void put_shouldLeaveTheItemWithTheDropper_whenTheServerDiesBeforeTheSave() {
        final Player dropper = login(storedCharacter());
        final UUID stone = drop(dropper, STONE_ID, 1);

        restart();

        assertThat(onGround(stone)).isNull();
        assertThat(carried(dropper, STONE_ID)).isEqualTo(1);
    }

    @Test
    void put_shouldDivideTheStack_whenPartOfItIsDropped() {
        final Player dropper = login(storedCharacter());
        final UUID arrows = drop(dropper, ARROW_ID, 4);

        restart();
        assertThat(onGround(arrows)).as("nothing is saved yet").isNull();
        assertThat(carried(dropper, ARROW_ID)).isEqualTo(10);

        save(dropper);
        restart();
        assertThat(onGround(arrows)).isEqualTo("10 20 30 x4");
        assertThat(carried(dropper, ARROW_ID)).isEqualTo(6);
    }

    @Test
    void put_shouldStayOnTheGround_whenTheDropperLeavesTheGame() {
        final Player dropper = login(storedCharacter());
        final UUID stone = drop(dropper, STONE_ID, 1);

        logout(dropper);
        restart();

        assertThat(onGround(stone)).isEqualTo("10 20 30 x1");
    }

    @Test
    void take_shouldMoveTheRow_whenAnotherPlayerTakesASavedItem() {
        final Player dropper = login(storedCharacter());
        final Player picker = login(insertCharacter());
        final UUID stone = drop(dropper, STONE_ID, 1);
        save(dropper);

        pickUp(picker, stone);
        WorldLoopExtension.settle(executor);
        restart();

        assertThat(onGround(stone)).isNull();
        assertThat(carried(picker, STONE_ID)).isEqualTo(1);
        assertThat(placesOfOwnedItems()).isZero();
    }

    @Test
    void take_shouldGrowTheStackAndDeleteTheRow_whenThePickerCarriesTheSame() {
        final Player dropper = login(storedCharacter());
        final Player picker = login(storedCharacter());
        final UUID arrows = drop(dropper, ARROW_ID, 4);
        save(dropper);

        pickUp(picker, arrows);
        WorldLoopExtension.settle(executor);
        restart();

        assertThat(onGround(arrows)).isNull();
        assertThat(carried(picker, ARROW_ID)).isEqualTo(14);
        assertThat(carried(dropper, ARROW_ID)).isEqualTo(6);
    }

    @Test
    void take_shouldMoveTheRow_whenTheItemCameBackWithARestart() {
        final Player dropper = login(storedCharacter());
        final UUID stone = drop(dropper, STONE_ID, 1);
        logout(dropper);
        restart();
        final Player picker = login(insertCharacter());

        pickUp(picker, stone);
        WorldLoopExtension.settle(executor);
        restart();

        assertThat(onGround(stone)).isNull();
        assertThat(carried(picker, STONE_ID)).isEqualTo(1);
    }

    @Test
    void lay_shouldBeWrittenOnlyOnceItHasLain_whenAMonsterDropsTheItem() {
        final GroundItem loot = loot(monster);

        WorldLoopExtension.passAfter(Duration.ofSeconds(29));
        WorldLoopExtension.settle(executor);
        assertThat(rowsOnGround()).as("after 29 s").isZero();

        WorldLoopExtension.passAfter(Duration.ofSeconds(6));
        WorldLoopExtension.settle(executor);
        final UUID id = idOf(loot);
        restart();
        assertThat(onGround(id)).isEqualTo("10 20 30 x1");
    }

    @Test
    void lay_shouldNeverBeWritten_whenTheLootIsPickedUpAtOnce() {
        final Player picker = login(insertCharacter());
        final GroundItem loot = loot(monster);

        WorldLoopExtension.runInPass(() -> GroundItems.take(picker, loot));
        WorldLoopExtension.passAfter(Duration.ofSeconds(35));
        WorldLoopExtension.settle(executor);

        assertThat(rowsOnGround()).isZero();
    }

    @ParameterizedTest(name = "of an epic: {0}")
    @ValueSource(booleans = {true, false})
    void take_shouldBeStoredAtOnce_onlyWhenAnEpicLeftTheItem(boolean epic) {
        final Player picker = login(insertCharacter());
        final GroundItem loot = loot(monster);

        WorldLoopExtension.runInPass(() -> {
            if (epic) {
                loot.setLeftByAnEpic();
            }
            GroundItems.take(picker, loot);
        });
        WorldLoopExtension.settle(executor);
        restart();

        assertThat(carried(picker, STONE_ID)).isEqualTo(epic ? 1 : 0);
    }

    @Test
    void take_shouldTakeOverTheRow_whenTheFirstWriteOfTheLootIsStillRunning() {
        final Player picker = login(insertCharacter());
        final GroundItem loot = loot(monster);
        WorldLoopExtension.passAfter(Duration.ofSeconds(35));
        assertThat(executor).as("the write of the loot").isNotEmpty();
        final UUID id = idOf(loot);

        pickUp(picker, id);
        WorldLoopExtension.settle(executor);
        restart();

        assertThat(onGround(id)).isNull();
        assertThat(carried(picker, STONE_ID)).isEqualTo(1);
        assertThat(placesOfOwnedItems()).isZero();
    }

    @Test
    void put_shouldLeaveOneRow_whenItsFirstWriteIsStillRunning() {
        final Player picker = login(insertCharacter());
        final GroundItem loot = loot(monster);
        WorldLoopExtension.passAfter(Duration.ofSeconds(35));
        assertThat(executor).as("the write of the loot").isNotEmpty();
        final UUID id = idOf(loot);

        pickUp(picker, id);
        assertThat(drop(picker, STONE_ID, 1)).isEqualTo(id);
        while (!executor.isEmpty()) {
            executor.poll().run();
            assertThat(count("SELECT count(*) FROM items WHERE id = ?", id))
                    .as("rows a dying server would leave")
                    .isEqualTo(1);
            WorldLoopExtension.passAfter(Duration.ofMillis(50));
        }
        restart();

        assertThat(onGround(id)).isEqualTo("10 20 30 x1");
        assertThat(carried(picker, STONE_ID)).isZero();
        assertThat(placesOfOwnedItems()).isZero();
    }

    @Test
    void decayMe_shouldDeleteTheRow_whenSavedLootVanishes() {
        final GroundItem loot = loot(monster);
        WorldLoopExtension.passAfter(Duration.ofSeconds(35));
        WorldLoopExtension.settle(executor);
        assertThat(rowsOnGround()).isEqualTo(1);

        WorldLoopExtension.runInPass(loot::decayMe);
        WorldLoopExtension.settle(executor);

        assertThat(rowsOnGround()).isZero();
        assertThat(count("SELECT count(*) FROM items WHERE id = ?", idOf(loot))).isZero();
    }

    @Test
    void saveAll_shouldWriteTheFreshestLoot_whenTheServerStops() {
        final GroundItem loot = loot(monster);

        WorldLoopExtension.runInPass(ground::saveAll);
        WorldLoopExtension.settle(executor);
        final UUID id = idOf(loot);
        restart();

        assertThat(onGround(id)).isEqualTo("10 20 30 x1");
    }

    /** An auto-player would go on picking up, and the stop would never see its moves end. */
    @Test
    void take_shouldLeaveTheItem_whenTheLastSavesHaveBegun() {
        final Player dropper = login(storedCharacter());
        final Player picker = login(storedCharacter());
        final UUID arrows = drop(dropper, ARROW_ID, 4);

        WorldLoopExtension.runInPass(() -> WorldPartition.writeBehind().saveAll(() -> {}));
        pickUp(picker, arrows);
        WorldLoopExtension.settle(executor);
        restart();

        assertThat(onGround(arrows)).isEqualTo("10 20 30 x4");
        assertThat(carried(picker, ARROW_ID)).isEqualTo(10);
    }

    @Test
    void lay_shouldNotBeKept_whenAMonsterDropsTheItemInAnInstance() {
        when(monster.getInstanceId()).thenReturn(7);
        when(InstanceManager.getInstance().getInstance(7)).thenReturn(mock(Instance.class));

        final GroundItem loot = loot(monster);

        assertThat(WorldLoopExtension.callInPass(() -> loot.item().isKeptOnGround()))
                .isFalse();
    }

    /** Its castle puts a mercenary ticket back: kept here as well, it would come back twice (#377). */
    @Test
    void lay_shouldNotBeKept_whenNobodyDropsTheItem() {
        final GroundItem ticket = loot(null);

        assertThat(WorldLoopExtension.callInPass(() -> ticket.item().isKeptOnGround()))
                .isFalse();
    }

    @Test
    void put_shouldNotComeBack_whenTheItemIsACursedWeapon() {
        final Player dropper = login(storedCharacter());
        when(CursedWeaponsManager.getInstance().isCursed(STONE_ID)).thenReturn(true);
        final UUID weapon = drop(dropper, STONE_ID, 1);
        save(dropper);

        restart();

        assertThat(onGround(weapon)).isNull();
        assertThat(carried(dropper, STONE_ID)).isZero();
        assertThat(count("SELECT count(*) FROM items WHERE id = ?", weapon)).isZero();
    }

    @Test
    void load_shouldForgetOnlyWhatMonstersLeft_whenSavingIsOff() {
        final Player dropper = login(storedCharacter());
        final UUID stone = drop(dropper, STONE_ID, 1);
        save(dropper);
        final UUID loot = idOf(loot(monster));
        WorldLoopExtension.runInPass(ground::saveAll);
        WorldLoopExtension.settle(executor);
        assertThat(rowsOnGround()).isEqualTo(2);
        GeneralConfig.SAVE_DROPPED_ITEM = false;

        restart();

        assertThat(onGround(loot)).isNull();
        assertThat(count("SELECT count(*) FROM items WHERE id = ?", loot)).isZero();
        assertThat(onGround(stone)).isEqualTo("10 20 30 x1");
    }

    @Test
    void put_shouldComeBack_alsoWhenSavingIsOff() {
        GeneralConfig.SAVE_DROPPED_ITEM = false;
        final Player dropper = login(storedCharacter());
        final UUID stone = drop(dropper, STONE_ID, 1);

        logout(dropper);
        restart();

        assertThat(onGround(stone)).isEqualTo("10 20 30 x1");
    }

    /** Three quarters of its time before a restart, the rest after it. */
    @Test
    void put_shouldVanishAfterItsTime_whichARestartDoesNotBeginAnew(ManualGameClock wall) {
        GeneralConfig.AUTODESTROY_PLAYER_ITEM_AFTER = 40;
        final Player dropper = login(storedCharacter());
        final UUID stone = drop(dropper, STONE_ID, 1);
        logout(dropper);
        lie(wall, Duration.ofSeconds(30));

        restart();
        assertThat(onGround(stone)).as("after 30 s").isEqualTo("10 20 30 x1");

        lie(wall, Duration.ofSeconds(11));
        restart();
        assertThat(onGround(stone)).as("after 41 s").isNull();
        assertThat(count("SELECT count(*) FROM items WHERE id = ?", stone)).isZero();
    }

    /** The time of the wall is not that of the loop here, and an item vanishes by the wall. */
    private static void lie(ManualGameClock wall, Duration time) {
        wall.advance(time);
        WorldLoopExtension.passAfter(time);
    }

    @Test
    void lyingItems_shouldCountWhatACharacterLeft_overALoginAndARestart_untilItIsTaken() {
        final UUID character = storedCharacter();
        Player dropper = login(character);
        drop(dropper, STONE_ID, 1);
        final UUID arrows = drop(dropper, ARROW_ID, 4);
        assertThat(leftBy(character)).isEqualTo(2);

        logout(dropper);
        restart();
        dropper = login(character);
        assertThat(leftBy(character)).as("after a restart").isEqualTo(2);

        pickUp(dropper, arrows);
        assertThat(leftBy(character)).as("one is taken").isEqualTo(1);
    }

    private static int leftBy(UUID character) {
        return WorldLoopExtension.callInPass(() -> LyingItems.of(character));
    }

    /**
     * Two players and their pets put down and take what they like, are saved, leave and come back, the auto destroy takes
     * something. After every step, with writes still on their way, the database holds what a dying server would leave:
     * never more or less of an item than there is.
     */
    @Test
    void items_shouldNeitherBeLostNorDoubled_wheneverTheServerDies() {
        for (long seed = 1; seed <= 40; seed++) {
            GeneralConfig.SAVE_DROPPED_ITEM = seed % 2 == 0;
            new Play(seed).run();
            forgetWhatLies();
            restart();
        }
    }

    private final class Play {
        private static final int STEPS = 60;

        private final SplittableRandom random;
        private final List<String> moves = new ArrayList<>();
        private final List<UUID> characters = List.of(storedCharacter(), storedCharacter());
        private final List<Player> players = new ArrayList<>();
        private final Map<Player, Pet> pets = new HashMap<>();
        private final Map<Integer, Long> there = stored();
        // A later save may or may not have deleted it yet.
        private final Map<Integer, Long> destroyed = new HashMap<>();

        private Play(long seed) {
            random = new SplittableRandom(seed);
            moves.add("seed " + seed);
        }

        private void run() {
            characters.forEach(id -> players.add(enter(id)));
            for (int i = 0; i < STEPS; i++) {
                step();
                compare();
            }

            players.forEach(ItemsOnTheGroundJdbcTest.this::logout);
            destroyed.forEach((template, count) -> there.merge(template, -count, Long::sum));
            there.values().removeIf(count -> count == 0);
            assertThat(stored()).as("everything is saved after %s", moves).isEqualTo(there);
            restart();
            assertThat(WorldLoopExtension.callInPass(() -> lying().size()))
                    .as("the ground is read back after %s", moves)
                    .isEqualTo((int) rowsOnGround());
        }

        private void step() {
            final int who = random.nextInt(players.size());
            final Player player = players.get(who);
            switch (random.nextInt(12)) {
                case 0, 1, 2 -> putDown(player);
                case 3, 4 -> take(player, player);
                case 5 -> take(player, pets.get(player));
                case 6, 7 -> {
                    moves.add("save " + who);
                    WorldLoopExtension.runInPass(() -> WorldPartition.writeBehind()
                            .save(player.getCharacterId(), CommitMode.SYNCHRONOUS, _ -> {}));
                }
                case 8, 9 -> {
                    moves.add("one write is done");
                    if (!executor.isEmpty()) {
                        executor.poll().run();
                    }
                    WorldLoopExtension.passAfter(Duration.ofMillis(50));
                }
                case 10 -> {
                    moves.add("leave and return " + who);
                    logout(player);
                    players.set(who, enter(characters.get(who)));
                }
                default -> autoDestroy();
            }
        }

        private Player enter(UUID characterId) {
            final Player player = login(characterId);
            WorldLoopExtension.runInPass(() -> {
                final Pet pet = mock(Pet.class);
                final PetInventory bag = new PetInventory(pet);
                when(pet.controller()).thenReturn(player);
                when(pet.getOwner()).thenReturn(player);
                when(pet.isPet()).thenReturn(true);
                when(pet.asPet()).thenReturn(pet);
                when(pet.getInventory()).thenReturn(bag);
                when(pet.getInventoryLimit()).thenReturn(12);
                when(pet.getMaxLoad()).thenReturn(1_000_000);
                when(pet.getAI()).thenReturn(mock(CreatureAI.class));
                // As the real one: what it carries goes with its master, who comes back with it.
                doAnswer(_ -> {
                            bag.deleteMe();
                            World.removePet(player.getObjectId());
                            return null;
                        })
                        .when(pet)
                        .unSummon(player);
                World.addPet(player.getObjectId(), pet);
                player.setPet(pet);
                pets.put(player, pet);
            });
            return player;
        }

        private void putDown(Player player) {
            WorldLoopExtension.runInPass(() -> {
                final List<Item> bag = List.copyOf(player.getInventory().getItems());
                if (bag.isEmpty()) {
                    return;
                }
                final Item item = bag.get(random.nextInt(bag.size()));
                final long count = random.nextLong(1, item.getCount() + 1);
                moves.add("put %d of %d".formatted(count, item.getId()));
                GroundItems.put(player, item, count, 10, 20, 30);
            });
        }

        private void take(Player player, Playable picker) {
            WorldLoopExtension.runInPass(() -> {
                final List<GroundItem> lying = lying();
                if (!lying.isEmpty()) {
                    final GroundItem item = lying.get(random.nextInt(lying.size()));
                    moves.add("%s takes %d of %d"
                            .formatted(
                                    picker == player ? "player" : "pet",
                                    item.item().getCount(),
                                    item.getId()));
                    GroundItems.take(picker, item);
                }
            });
        }

        private void autoDestroy() {
            WorldLoopExtension.runInPass(() -> {
                final List<GroundItem> lying = lying();
                if (!lying.isEmpty()) {
                    final GroundItem item = lying.get(random.nextInt(lying.size()));
                    moves.add("destroyed %d of %d".formatted(item.item().getCount(), item.getId()));
                    destroyed.merge(item.getId(), item.item().getCount(), Long::sum);
                    item.decayMe();
                }
            });
        }

        private List<GroundItem> lying() {
            return World.getVisibleObjects().stream()
                    .filter(GroundItem.class::isInstance)
                    .map(GroundItem.class::cast)
                    .sorted(Comparator.comparing(GroundItem::getObjectId))
                    .toList();
        }

        private void compare() {
            final Map<Integer, Long> now = stored();
            there.forEach((template, count) -> assertThat(now.getOrDefault(template, 0L))
                    .as("the count of %d after %s", template, moves)
                    .isBetween(count - destroyed.getOrDefault(template, 0L), count));
            assertThat(WorldLoopExtension.callInPass(LyingItems::ofPlayers))
                    .as("the count of the ground after %s", moves)
                    .isEqualTo(WorldLoopExtension.callInPass(() -> lying().size()));
            WorldLoopExtension.runInPass(() -> assertThat(LiveItems.size())
                    .as("the items in memory after %s", moves)
                    .isEqualTo(lying().size()
                            + players.stream()
                                    .mapToInt(player -> player.containerItems().size())
                                    .sum()));
        }

        private Map<Integer, Long> stored() {
            final Map<Integer, Long> counts = new HashMap<>();
            JDBC.sql("SELECT item_template_id, sum(count) FROM items WHERE owner_id IN (:ids) OR location = 'VOID'"
                            + " GROUP BY item_template_id")
                    .param("ids", characters)
                    .query((row, _) -> counts.put(row.getInt(1), row.getLong(2)))
                    .list();
            return counts;
        }
    }

    private UUID drop(Player dropper, int itemTemplateId, long count) {
        final GroundItem dropped = WorldLoopExtension.callInPass(() ->
                GroundItems.put(dropper, dropper.getInventory().getItemByItemId(itemTemplateId), count, 10, 20, 30));
        return idOf(dropped);
    }

    private GroundItem loot(Creature dropper) {
        return WorldLoopExtension.callInPass(() -> {
            final Item loot = ItemManager.createItem(ItemProcessType.QUEST, STONE_ID, 1, null, null);
            return GroundItem.lay(loot, dropper, 10, 20, 30);
        });
    }

    private void pickUp(Player picker, UUID item) {
        WorldLoopExtension.runInPass(
                () -> GroundItems.take(picker, (GroundItem) World.findObject(registry.handleOf(item))));
    }

    private void save(Player player) {
        final List<SaveOutcome> outcomes = new ArrayList<>();
        WorldLoopExtension.runInPass(() ->
                WorldPartition.writeBehind().save(player.getCharacterId(), CommitMode.SYNCHRONOUS, outcomes::add));
        WorldLoopExtension.settle(executor);
        assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
    }

    /** What was not committed is lost: the ground is read from the database alone. */
    private void restart() {
        forgetTheWorld();
        ground = new ItemsOnGroundManager(itemRows);
        when(ItemsOnGroundManager.getInstance()).thenReturn(ground);
        WorldLoopExtension.runInPass(ground::load);
    }

    private void forgetTheWorld() {
        WorldLoopExtension.runInPass(HeldItems::forgetTheItems);
    }

    private UUID idOf(GroundItem item) {
        return WorldLoopExtension.callInPass(() -> item.item().getPersistentId());
    }

    private String onGround(UUID itemId) {
        return WorldLoopExtension.callInPass(
                () -> World.findObject(registry.handleOf(itemId)) instanceof GroundItem item
                        ? "%d %d %d x%d"
                                .formatted(
                                        item.getX(),
                                        item.getY(),
                                        item.getZ(),
                                        item.item().getCount())
                        : null);
    }

    private long carried(Player player, int itemTemplateId) {
        return JDBC.sql("""
            SELECT coalesce(sum(count), 0) FROM items WHERE owner_id = ? AND item_template_id = ?\
            """)
                .param(WorldLoopExtension.callInPass(player::getCharacterId))
                .param(itemTemplateId)
                .query(Long.class)
                .single();
    }

    private long rowsOnGround() {
        return count("SELECT count(*) FROM ground_items");
    }

    private long placesOfOwnedItems() {
        return count("""
            SELECT count(*) FROM ground_items g JOIN items i ON i.id = g.item_id
            WHERE i.location <> 'VOID' OR i.owner_id IS NOT NULL\
            """);
    }

    private long count(String sql, Object... params) {
        return JDBC.sql(sql).params(params).query(Long.class).single();
    }
}
