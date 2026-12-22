/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.item.instance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.core.session.outbound.RecordingPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.OlympiadConfig;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.OptionData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldRegion;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.Elementals;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.mechanics.options.Augmentation;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillUseHolder;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.view.GroundItemFell;
import app.l2nx.highfive.replication.view.GroundItemShown;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.item.model.GroundPlace;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import app.l2nx.highfive.repository.item.model.ItemRow;
import app.l2nx.highfive.repository.pet.model.PetEntity;
import app.l2nx.highfive.util.StatSet;
import it.unimi.dsi.fastutil.ints.IntList;
import java.lang.reflect.RecordComponent;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.scheduling.TaskScheduler;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ItemTest {
    private static final int ITEM_ID = 20_000_002;
    private static final int OWNER_ID = 268_435_456;

    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final ItemRepository items = mock(ItemRepository.class);
    private final EtcItem template = new EtcItem(new StatSet(Map.of("item_id", ITEM_ID, "name", "x")));

    @BeforeEach
    void createManager() {
        new IdManager(registry);
        new ItemManager(
                items,
                registry,
                mock(WorldMail.class),
                new BackgroundQueries(Runnable::run, mock(TaskScheduler.class)));
    }

    @Nested
    class OwnershipCheck {
        @ParameterizedTest(name = "{0}")
        @MethodSource("ownerCheckedCalls")
        void ownerCheckedCall_shouldThrow_whenCalledOffTheLoop(Consumer<Item> call) {
            final Item item = item();

            assertThatThrownBy(() -> call.accept(item))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("touched from thread");
        }

        static Stream<Named<Consumer<Item>>> ownerCheckedCalls() {
            return Stream.of(
                    Named.of("getId (accessor)", Item::getId),
                    Named.of("getCount (accessor)", Item::getCount),
                    Named.of("getOwnerId (accessor)", Item::getOwnerId),
                    Named.of("getTemplate (accessor)", Item::getTemplate),
                    Named.of("getItemLocation (accessor)", Item::getItemLocation),
                    Named.of("getElementals (accessor)", Item::getElementals),
                    Named.of("hasElementals", Item::hasElementals),
                    Named.of("elementalCount", Item::elementalCount),
                    Named.of("setDropTime (accessor)", item -> item.setDropTime(1)),
                    Named.of("setCount", item -> item.setCount(2)),
                    Named.of("changeCount", item -> item.changeCount(ItemProcessType.NONE, 1, null, null)),
                    Named.of("setOwnerId", item -> item.setOwnerId(OWNER_ID)),
                    Named.of("setItemLocation", item -> item.setItemLocation(ItemLocation.INVENTORY)),
                    Named.of("setEnchantLevel", item -> item.setEnchantLevel(1)),
                    Named.of("setElementAttr", item -> item.setElementAttr(Elementals.FIRE, 10)),
                    Named.of("isEquipped", Item::isEquipped),
                    Named.of("isStackable", Item::isStackable),
                    Named.of("saveUnheld", Item::saveUnheld),
                    Named.of("getHolder", Item::getHolder),
                    Named.of("setHolder", item -> item.setHolder(null)),
                    Named.of("pickupMe", item -> item.pickupMe(null)),
                    Named.of("dropMe", item -> item.dropMe(null, 0, 0, 0)),
                    Named.of("decayMe", Item::decayMe),
                    Named.of("getOwner", Item::getOwner),
                    Named.of("clearEnchantStats", Item::clearEnchantStats),
                    Named.of("setHeading", item -> item.setHeading(0)),
                    Named.of("restore", _ -> Item.restore(0, null, 0)),
                    Named.of("isPending", Item::isPending),
                    Named.of("getPersistentId", Item::getPersistentId),
                    Named.of("hasPersistentId", Item::hasPersistentId),
                    Named.of("hasRow", Item::hasRow));
        }

        @Test
        void getCount_shouldAnswer_whenCalledOnTheLoop() {
            final Item item = item();

            final long actual = WorldLoopExtension.callInPass(item::getCount);

            assertThat(actual).isOne();
        }
    }

    @Nested
    class IsAvailable {
        // A refused cast leaves its skill behind: only a cast that goes on uses the item.
        @ParameterizedTest(name = "casting {0}")
        @ValueSource(booleans = {true, false})
        void isAvailable_shouldKeepBackWhatACastUsesUp_onlyWhileItGoesOn(boolean casting) {
            final Skill skill = mock(Skill.class);
            when(skill.getItemConsumeId()).thenReturn(ITEM_ID);
            final SkillUseHolder cast = new SkillUseHolder(skill, false, false);
            final Player player = mock(Player.class);
            when(player.isCastingNow()).thenReturn(casting);
            when(player.getCurrentSkill()).thenReturn(cast);

            final boolean available = WorldLoopExtension.callInPass(
                    () -> new Item(registry.allocateTransient(), template).isAvailable(player, false, true));

            assertThat(available).isEqualTo(!casting);
        }
    }

    @Nested
    class GetOlyEnchantLevel {
        @Test
        void getOlyEnchantLevel_shouldBeLimited_whenTheOwnerFightsInTheOlympiad() {
            final Player owner = mock(Player.class);
            when(owner.isInOlympiadMode()).thenReturn(true);
            final Item item = item();
            final int limit = OlympiadConfig.OLYMPIAD_ENCHANT_LIMIT;
            OlympiadConfig.OLYMPIAD_ENCHANT_LIMIT = 3;
            try {
                final int actual = WorldLoopExtension.callInPass(() -> {
                    try (MockedStatic<World> world = mockStatic(World.class)) {
                        world.when(() -> World.getPlayer(OWNER_ID)).thenReturn(owner);
                        item.setEnchantLevel(7);
                        item.setOwnerId(OWNER_ID);
                        return item.getOlyEnchantLevel();
                    }
                });

                assertThat(actual).isEqualTo(3);
            } finally {
                OlympiadConfig.OLYMPIAD_ENCHANT_LIMIT = limit;
            }
        }
    }

    @Nested
    class GetElementals {
        @Test
        void getElementals_shouldBeNull_whenTheItemHasNoAttribute() {
            final Item item = item();

            final Elementals[] actual = WorldLoopExtension.callInPass(item::getElementals);

            assertThat(actual).isNull();
        }

        @Test
        void getElementals_shouldKeepTheItemsAttributes_whenTheCallerWritesTheArray() {
            final Item item = item();

            final Integer actual = WorldLoopExtension.callInPass(() -> {
                item.setElementAttr(Elementals.FIRE, 10);
                item.getElementals()[0] = null;
                final Elementals fire = item.getElemental(Elementals.FIRE);
                return fire == null ? null : fire.getValue();
            });

            assertThat(actual).isEqualTo(10);
        }
    }

    @Nested
    class HasElementals {
        @ParameterizedTest(name = "{0}")
        @MethodSource("attributeChanges")
        void hasElementals_shouldFollowTheAttributes(Consumer<Item> change, boolean expected) {
            final Item item = item();

            final boolean actual = WorldLoopExtension.callInPass(() -> {
                change.accept(item);
                return item.hasElementals();
            });

            assertThat(actual).isEqualTo(expected);
        }

        static Stream<Arguments> attributeChanges() {
            return Stream.of(
                    Arguments.of(Named.<Consumer<Item>>of("no attribute", _ -> {}), false),
                    Arguments.of(
                            Named.<Consumer<Item>>of("attribute set", item -> item.setElementAttr(Elementals.FIRE, 10)),
                            true),
                    Arguments.of(
                            Named.<Consumer<Item>>of("last attribute cleared", item -> {
                                item.setElementAttr(Elementals.FIRE, 10);
                                item.clearElementAttr(Elementals.FIRE);
                            }),
                            false));
        }
    }

    @Nested
    class ElementalCount {
        @ParameterizedTest(name = "{0}")
        @MethodSource("attributeChanges")
        void elementalCount_shouldCountTheAttributes(Consumer<Item> change, int expected) {
            final Item item = item();

            final int actual = WorldLoopExtension.callInPass(() -> {
                change.accept(item);
                return item.elementalCount();
            });

            assertThat(actual).isEqualTo(expected);
        }

        static Stream<Arguments> attributeChanges() {
            return Stream.of(
                    Arguments.of(Named.<Consumer<Item>>of("no attribute", _ -> {}), 0),
                    Arguments.of(
                            Named.<Consumer<Item>>of("two attributes", item -> {
                                item.setElementAttr(Elementals.FIRE, 10);
                                item.setElementAttr(Elementals.WATER, 10);
                            }),
                            2),
                    Arguments.of(
                            Named.<Consumer<Item>>of("one attribute changed twice", item -> {
                                item.setElementAttr(Elementals.FIRE, 10);
                                item.setElementAttr(Elementals.FIRE, 20);
                            }),
                            1));
        }
    }

    /** The save compares the row by the instance: a change that keeps it is never written. */
    @Nested
    class Row {
        private static final Set<String> NEVER_CHANGE = Set.of("itemTemplateId", "expiresAt");

        @ParameterizedTest(name = "{0}")
        @MethodSource("changes")
        void row_shouldBeAnother_afterAChange(String column, Consumer<Item> change) {
            withOptions(() -> {
                final Item item = new Item(registry.allocateTransient(), shadowTemplate());
                final ItemRow before = item.row();

                change.accept(item);

                assertThat(item.row()).isNotSameAs(before);
                assertThat(value(item.row(), column)).isNotEqualTo(value(before, column));
            });
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("repeatableChanges")
        void row_shouldStayTheSame_whenTheChangeSetsWhatIsThere(String column, Consumer<Item> change) {
            withOptions(() -> {
                final Item item = new Item(registry.allocateTransient(), shadowTemplate());
                change.accept(item);
                final ItemRow changed = item.row();

                change.accept(item);

                assertThat(item.row()).isSameAs(changed);
            });
        }

        /** The client sees neither: the pet of a control item changes with every save. */
        @Test
        void row_shouldTellTheHolderOfACount_butNotOfThePetOrAVariable() {
            withOptions(() -> {
                final List<Long> told = new ArrayList<>();
                final Item item = new Item(registry.allocateTransient(), shadowTemplate());
                item.setHolder(new ItemHolding(() -> null, changing -> told.add(changing.getCount())));

                item.setPet(PetEntity.builder().name("Wolf").level(13).build());
                item.getVariables().set("visualId", 12);
                item.setCount(5);

                assertThat(told).as("the counts before each change").containsExactly(1L);
            });
        }

        /** Otherwise it is back after the next login. */
        @ParameterizedTest(name = "{0}")
        @MethodSource("takenAway")
        void row_shouldEqualTheRowBefore_whenWhatWasAddedIsTakenAway(Consumer<Item> addAndTakeAway) {
            withOptions(() -> {
                final Item item = new Item(registry.allocateTransient(), shadowTemplate());
                final ItemRow before = item.row();

                addAndTakeAway.accept(item);

                assertThat(item.row()).isEqualTo(before);
            });
        }

        static Stream<Named<Consumer<Item>>> takenAway() {
            return Stream.of(
                    Named.of("augmentation", item -> {
                        item.setAugmentation(new Augmentation(7));
                        item.removeAugmentation();
                    }),
                    Named.of("element", item -> {
                        item.setElementAttr(Elementals.FIRE, 10);
                        item.clearElementAttr(Elementals.FIRE);
                    }),
                    Named.of("variable", item -> {
                        item.getVariables().set("visualId", 12);
                        item.getVariables().remove("visualId");
                    }));
        }

        @Test
        void changes_shouldCoverEveryColumn() {
            final Set<String> covered =
                    changes().map(change -> (String) change.get()[0]).collect(Collectors.toSet());

            assertThat(Stream.of(ItemRow.class.getRecordComponents())
                            .map(RecordComponent::getName)
                            .filter(column -> !NEVER_CHANGE.contains(column)))
                    .containsExactlyInAnyOrderElementsOf(covered);
        }

        static Stream<Arguments> changes() {
            return Stream.of(
                    change("ownerId", item -> item.setOwnerId(OWNER_ID)),
                    change("count", item -> item.setCount(5)),
                    change("location", item -> item.setItemLocation(ItemLocation.CLANWH)),
                    change("locationSlot", item -> item.setItemLocation(ItemLocation.INVENTORY, 3)),
                    change("enchantLevel", item -> item.setEnchantLevel(4)),
                    change("customType1", item -> item.setCustomType1(5)),
                    change("customType2", item -> item.setCustomType2(6)),
                    change("mana", item -> item.decreaseMana(false)),
                    change("augmentationId", item -> item.setAugmentation(new Augmentation(7))),
                    change("elementals", item -> item.setElementAttr(Elementals.FIRE, 10)),
                    change("variables", item -> item.getVariables().set("visualId", 12)),
                    change(
                            "pet",
                            item -> item.setPet(
                                    PetEntity.builder().name("Wolf").level(13).build())),
                    change(
                            "ground",
                            item -> item.restoreOnGround(
                                    GroundPlace.builder().x(1).y(2).z(3).build(), 0)));
        }

        /** Without the mana: each call takes a unit away. */
        static Stream<Arguments> repeatableChanges() {
            return changes().filter(change -> !change.get()[0].equals("mana"));
        }

        private static Arguments change(String column, Consumer<Item> change) {
            return Arguments.of(column, change);
        }

        private static Object value(ItemRow row, String column) {
            try {
                return ItemRow.class.getMethod(column).invoke(row);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        private static EtcItem shadowTemplate() {
            return new EtcItem(new StatSet(Map.of("item_id", ITEM_ID, "name", "x", "duration", 60)));
        }

        private void withOptions(Runnable check) {
            WorldLoopExtension.runInPass(() -> {
                try (MockedStatic<OptionData> options = mockStatic(OptionData.class)) {
                    options.when(OptionData::getInstance).thenReturn(mock(OptionData.class));
                    World.init();
                    try {
                        check.run();
                    } finally {
                        World.init();
                    }
                }
            });
        }
    }

    @Nested
    class RestoreStored {
        /** Whoever loads a row while another object of it is still in the world, by a login or a received mail. */
        @Test
        void restoreStored_shouldKeepItsId_whenAnotherObjectOfTheRowGoesAfterIt() {
            final ItemEntity stored = ItemEntity.builder()
                    .id(EntityIds.next())
                    .itemTemplateId(ITEM_ID)
                    .count(1)
                    .location(ItemLocation.INVENTORY)
                    .version(1)
                    .build();

            withTemplate(() -> {
                final Item first = Item.restoreStored(OWNER_ID, stored);
                World.addObject(first);
                final Item second = Item.restoreStored(OWNER_ID, stored);
                World.addObject(second);
                assertThat(registry.findId(first.getObjectId())).contains(stored.id());

                World.removeObject(first);
                registry.release(first.getObjectId());

                assertThat(World.findObject(second.getObjectId())).isSameAs(second);
                assertThat(registry.findId(second.getObjectId())).contains(stored.id());
                assertThat(second.getPersistentId()).isEqualTo(stored.id());
                assertThat(first.getPersistentId()).isEqualTo(stored.id());
                assertThat(registry.handleOf(stored.id())).isEqualTo(second.getObjectId());
                World.removeObject(second);
                return null;
            });
        }
    }

    @Nested
    class SaveUnheld {
        private final int owner = registry.handleOf(EntityIds.next());

        @BeforeEach
        void bumpVersionsOnSave() {
            when(items.save(any())).thenAnswer(call -> {
                final ItemEntity saved = call.getArgument(0);
                return saved.toBuilder().version(saved.version() + 1).build();
            });
        }

        @Test
        void saveUnheld_shouldWriteNothingOnTheLoop_whenNoMoveRuns() {
            final Item item = item();

            final boolean actual = WorldLoopExtension.callInPass(() -> {
                item.setOwnerId(owner);
                item.setItemLocation(ItemLocation.CLANWH);
                item.saveUnheld();
                return mockingDetails(items).getInvocations().isEmpty();
            });

            assertThat(actual).isTrue();
        }

        @Test
        void saveUnheld_shouldInsertVersionZero_andTakeTheSavedVersion_whenTheItemWasCreatedInMemory() {
            final Item item = item();

            WorldLoopExtension.runInPass(() -> {
                item.setOwnerId(owner);
                item.setItemLocation(ItemLocation.INVENTORY);
                item.saveUnheld();
            });
            WorldLoopExtension.passAfter(Duration.ZERO);

            verify(items).save(argThat(saved -> saved.version() == 0));
            assertThat(WorldLoopExtension.callInPass(item::getVersion)).isOne();
        }

        @Test
        void saveUnheld_shouldUpdateWithTheReadVersion_whenTheItemWasLoaded() {
            final ArgumentCaptor<ItemEntity> saved = ArgumentCaptor.forClass(ItemEntity.class);

            final Item item = withTemplate(() -> {
                final ItemEntity stored = entity(3);
                final Item loaded = Item.restoreStored(owner, stored);
                loaded.setCount(5);
                loaded.saveUnheld();
                return loaded;
            });
            WorldLoopExtension.passAfter(Duration.ZERO);

            verify(items).save(saved.capture());
            assertThat(saved.getValue())
                    .extracting(ItemEntity::version, ItemEntity::count)
                    .containsExactly(3L, 5L);
            assertThat(WorldLoopExtension.callInPass(item::getVersion)).isEqualTo(4);
        }

        @Test
        void saveUnheld_shouldDeleteWithTheReadVersion_whenTheItemIsUsedUp() {
            withTemplate(() -> {
                final ItemEntity stored = entity(3);
                final Item item = Item.restoreStored(owner, stored);
                item.setCount(0);
                item.saveUnheld();
                return null;
            });
            WorldLoopExtension.passAfter(Duration.ZERO);

            verify(items).delete(argThat((ItemEntity deleted) -> deleted.version() == 3));
            verify(items, never()).save(any());
        }

        @Test
        void saveUnheld_shouldWriteAfterTheSaveOfThePreviousHolder_whenThatSaveIsInFlight() {
            final UUID characterId = EntityIds.next();
            final ItemHolding holding = new ItemHolding(() -> characterId, _ -> {});
            final Item item = item();

            WorldLoopExtension.runInPass(() -> {
                item.setOwnerId(owner);
                item.setItemLocation(ItemLocation.CLANWH);
                item.setVersion(3);
                item.setHolder(holding);
                WorldPartition.inFlightAggregates().tryBegin(characterId);
                item.setHolder(null);
                item.saveUnheld();
            });
            verifyNoInteractions(items);

            WorldLoopExtension.runInPass(() -> {
                item.setVersion(4);
                WorldPartition.inFlightAggregates().end(characterId);
            });
            WorldLoopExtension.passAfter(Duration.ZERO);

            verify(items).save(argThat((ItemEntity saved) -> saved.version() == 4));
            assertThat(WorldLoopExtension.callInPass(item::getVersion)).isEqualTo(5);
        }

        private Item insertedByALostCommit() {
            doThrow(new IllegalStateException("the answer to the commit was lost"))
                    .when(items)
                    .save(any());
            when(items.findVersion(any())).thenReturn(Optional.of(1L));
            final Item item = item();
            WorldLoopExtension.runInPass(() -> {
                item.setOwnerId(owner);
                item.setItemLocation(ItemLocation.CLANWH);
                item.saveUnheld();
            });
            WorldLoopExtension.passAfter(Duration.ZERO);
            return item;
        }

        private void retry() {
            WorldLoopExtension.passAfter(Duration.ofSeconds(2));
            WorldLoopExtension.passAfter(Duration.ZERO);
        }

        @Test
        void saveUnheld_shouldDeleteTheRow_whenTheItemIsUsedUpWhileItsFirstWriteRuns() {
            final Item item = item();
            doAnswer(call -> {
                        item.setCount(0);
                        item.saveUnheld();
                        return call.<ItemEntity>getArgument(0).toBuilder()
                                .version(1)
                                .build();
                    })
                    .when(items)
                    .save(any());

            WorldLoopExtension.runInPass(() -> {
                item.setOwnerId(owner);
                item.setItemLocation(ItemLocation.CLANWH);
                item.saveUnheld();
            });
            WorldLoopExtension.passAfter(Duration.ZERO);
            WorldLoopExtension.passAfter(Duration.ZERO);

            verify(items).delete(argThat((ItemEntity deleted) -> deleted.version() == 1));
        }

        @Test
        void saveUnheld_shouldDeleteTheRowAFailedSaveInserted_whenTheItemIsUsedUp() {
            final Item item = insertedByALostCommit();

            WorldLoopExtension.runInPass(() -> {
                item.setCount(0);
                item.saveUnheld();
            });
            retry();

            verify(items).delete(argThat((ItemEntity deleted) -> deleted.version() == 1));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("lastUses")
        void saveUnheld_shouldDeleteTheRowAFailedSaveInserted_whenItsNewHolderKeepsNoRow(Consumer<Item> lastUse) {
            final Item item = insertedByALostCommit();

            WorldLoopExtension.runInPass(() -> {
                item.setHolder(new ItemHolding(() -> null, _ -> {}));
                lastUse.accept(item);
            });
            retry();

            verify(items).delete(argThat((ItemEntity deleted) -> deleted.version() == 1));
        }

        static Stream<Named<Consumer<Item>>> lastUses() {
            return Stream.of(
                    Named.of("used up", item -> item.setCount(0)),
                    Named.of("sold", item -> item.setItemLocation(ItemLocation.REFUND)));
        }

        @Test
        void saveUnheld_shouldTellTheItemOfTheRowAFailedSaveInserted_whenACharacterHoldsItByThen() {
            final Item item = insertedByALostCommit();

            WorldLoopExtension.runInPass(() -> item.setHolder(new ItemHolding(() -> null, _ -> {})));
            retry();

            assertThat(WorldLoopExtension.callInPass(item::getVersion)).isOne();
            verify(items).save(any());
        }

        @Test
        void saveUnheld_shouldWriteNothing_whenACharacterHoldsTheItem() {
            final Item item = item();

            WorldLoopExtension.runInPass(() -> {
                item.setOwnerId(owner);
                item.setItemLocation(ItemLocation.INVENTORY);
                item.setHolder(new ItemHolding(() -> null, _ -> {}));
                item.saveUnheld();
            });

            verifyNoInteractions(items);
        }

        private ItemEntity entity(long version) {
            return ItemEntity.builder()
                    .id(EntityIds.next())
                    .ownerId(registry.assignId(owner))
                    .itemTemplateId(ITEM_ID)
                    .count(1)
                    .location(ItemLocation.INVENTORY)
                    .manaLeft(-1)
                    .version(version)
                    .elementals(Set.of())
                    .variables(Set.of())
                    .build();
        }

        @Test
        void saveUnheld_shouldWriteNothing_whenTheItemIsPending() {
            final Item item = item();

            WorldLoopExtension.runInPass(() -> {
                final IntList handle = IntList.of(item.getObjectId());
                WorldPartition.pendingItems().reserve(handle);
                try {
                    item.setOwnerId(OWNER_ID);
                    item.setItemLocation(ItemLocation.INVENTORY);
                    item.saveUnheld();
                } finally {
                    WorldPartition.pendingItems().release(handle);
                }
            });

            verifyNoInteractions(items);
        }
    }

    @Nested
    @ExtendWith(ClockBridgeExtension.class)
    @ResourceLock(ClockBridgeExtension.LOCK)
    class DropMe {
        @Test
        void dropMe_shouldLeaveTheItemHeldByTheMaster_whenItsPetDropsIt() {
            new IdManager(registry);
            final ItemHolding holding = new ItemHolding(() -> null, _ -> {});
            final Player master = mock(Player.class);
            when(master.getItemHolding()).thenReturn(holding);
            final Pet pet = mock(Pet.class);
            when(pet.isSummon()).thenReturn(true);
            when(pet.asSummon()).thenReturn(pet);
            when(pet.getOwner()).thenReturn(master);
            final Item item = WorldLoopExtension.callInPass(() -> {
                final Item dropped = new Item(registry.handleOf(EntityIds.next()), template);
                dropped.setItemLocation(ItemLocation.VOID);
                return dropped;
            });

            final List<Object> actual = WorldLoopExtension.callInPass(() -> {
                try (MockedStatic<Geo> geo = mockStatic(Geo.class)) {
                    geo.when(() -> Geo.reachable(any(), anyInt(), anyInt(), anyInt()))
                            .thenReturn(new Location(0, 0, 0));
                    World.init();
                    item.dropMe(pet, 0, 0, 0);
                }
                final List<Object> held =
                        List.of(item.getHolder() == holding, holding.onGround().contains(item));
                item.decayMe();
                return held;
            });

            assertThat(actual).containsExactly(true, true);
        }

        @Test
        void dropMe_shouldBeOneFallForAllWhoAreThere_andWhoComesLaterSeesItLying() {
            new IdManager(registry);
            final RecordingPort one = new RecordingPort();
            final RecordingPort other = new RecordingPort();
            final RecordingPort late = new RecordingPort();
            final Creature monster = mock(Creature.class);
            when(monster.getObjectId()).thenReturn(7);

            WorldLoopExtension.runInPass(() -> {
                final Item item = new Item(registry.handleOf(EntityIds.next()), template);
                item.setItemLocation(ItemLocation.VOID);
                try (MockedStatic<Geo> geo = mockStatic(Geo.class)) {
                    geo.when(() -> Geo.reachable(any(), anyInt(), anyInt(), anyInt()))
                            .thenReturn(new Location(0, 0, 0));
                    World.init();
                    stands(8, one);
                    stands(9, other);
                    item.dropMe(monster, 0, 0, 0);
                }
                WorldTestObjects.show(stands(10, late), item);
                item.decayMe();
            });

            assertThat(one.events().getFirst())
                    .isInstanceOfSatisfying(
                            GroundItemFell.class,
                            fell -> assertThat(fell.fromHandle()).isEqualTo(7))
                    .isSameAs(other.events().getFirst());
            assertThat(one.events())
                    .filteredOn(GroundItemShown.class::isInstance)
                    .isEmpty();
            assertThat(late.events().getFirst()).isInstanceOf(GroundItemShown.class);
        }

        private Player stands(int handle, RecordingPort port) {
            final Player viewer = WorldTestObjects.player(handle);
            final WorldRegion region = World.regionAt(viewer);
            when(viewer.isSpawned()).thenReturn(true);
            when(viewer.getPort()).thenReturn(port);
            doCallRealMethod().when(viewer).tell(any(ViewEvent.class));
            when(viewer.getWorldRegion()).thenReturn(region);
            region.addVisibleObject(viewer);
            return viewer;
        }
    }

    @Nested
    class DecayMe {
        @Test
        void decayMe_shouldMarkTheItemDestroyed_whenACharacterHoldsIt() {
            final ItemHolding holding = new ItemHolding(() -> null, _ -> {});
            final Item item = dropped(holding);

            final UUID expected = WorldLoopExtension.callInPass(item::getPersistentId);
            WorldLoopExtension.runInPass(item::decayMe);

            final Set<UUID> actual = WorldLoopExtension.callInPass(() -> Set.copyOf(holding.destroyed()));
            assertThat(actual).containsExactly(expected);
            verifyNoInteractions(items);
        }

        @Test
        void decayMe_shouldDeleteTheRowUnderItsVersionOffTheLoop_whenNoCharacterHoldsIt() {
            final Item item = dropped(null);

            final UUID expected = WorldLoopExtension.callInPass(item::getPersistentId);
            WorldLoopExtension.runInPass(item::decayMe);
            WorldLoopExtension.passAfter(Duration.ZERO);

            final long actual = WorldLoopExtension.callInPass(item::getVersion);
            verify(items)
                    .delete(argThat((ItemEntity deleted) -> deleted.id().equals(expected) && (deleted.version() == 2)));
            assertThat(actual).isZero();
        }

        private Item dropped(ItemHolding holding) {
            new IdManager(registry);
            return WorldLoopExtension.callInPass(() -> {
                final Item item = new Item(registry.handleOf(EntityIds.next()), template);
                item.setItemLocation(ItemLocation.VOID);
                item.setVersion(2);
                item.setHolder(holding);
                item.setSpawned(true);
                return item;
            });
        }
    }

    private <T> T withTemplate(Supplier<T> call) {
        final ItemData data = mock(ItemData.class);
        when(data.getTemplate(ITEM_ID)).thenReturn(template);
        try (MockedStatic<ItemData> itemData = mockStatic(ItemData.class)) {
            itemData.when(ItemData::getInstance).thenReturn(data);
            return WorldLoopExtension.callInPass(call);
        }
    }

    private Item item() {
        return WorldLoopExtension.callInPass(() -> new Item(registry.allocateTransient(), template));
    }
}
