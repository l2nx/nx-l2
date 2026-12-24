/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shortcut;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.RowChanges;
import app.l2nx.engine.core.persistence.aggregate.Snapshot;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.autoshot.AutoShots;
import app.l2nx.highfive.autoshot.view.AutoShotsSwitched;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.item.PlayerInventoryHooksExtension;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.repository.character.model.CharacterShortcut;
import app.l2nx.highfive.shortcut.view.ShortcutShown;
import app.l2nx.highfive.shortcut.view.ShortcutsShown;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.RepetitionInfo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.InOrder;

@ExtendWith({WorldLoopExtension.class, PlayerInventoryHooksExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ShortcutsTest {
    private static final int SKILL_ID = 1177;
    private static final int SHOT_ID = 1835;
    private static final int OTHER_SHOT_ID = 2509;
    private static final UUID CHARACTER_ID = EntityIds.next();

    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final Player player = mock(Player.class);
    private final Map<Integer, Item> bag = new HashMap<>();
    private final List<ViewEvent> shown = new ArrayList<>();

    @BeforeEach
    void setUp() {
        new IdManager(registry);
        final PlayerInventory inventory = mock(PlayerInventory.class);
        when(inventory.getItemIncludingPending(anyInt())).thenAnswer(call -> bag.get(call.<Integer>getArgument(0)));
        final ClientPort port = mock(ClientPort.class);
        doAnswer(call -> shown.add(call.getArgument(0))).when(port).emit(any());
        when(player.getInventory()).thenReturn(inventory);
        when(player.getPort()).thenReturn(port);
        when(player.getCharacterId()).thenReturn(CHARACTER_ID);
    }

    /** Loads the rows and does the rest in the same pass. */
    private void with(Map<Integer, List<CharacterShortcut>> rows, Runnable rest) {
        WorldLoopExtension.runInPass(() -> {
            Shortcuts.load(player, rows);
            rest.run();
        });
    }

    private int itemInTheBag(UUID itemId) {
        final int handle = registry.handleOf(itemId);
        final Item item = mock(Item.class);
        when(item.getId()).thenReturn(SHOT_ID);
        when(item.getPersistentId()).thenReturn(itemId);
        bag.put(handle, item);
        return handle;
    }

    private static Shortcut shortcut(int position, ShortcutType type, int id) {
        return Shortcut.builder()
                .position(position)
                .type(type)
                .id(id)
                .level(type == ShortcutType.SKILL ? 1 : 0)
                .build();
    }

    private static CharacterShortcut row(int classIndex, int page, int slot, ShortcutType type, int id) {
        return CharacterShortcut.builder()
                .id(key(classIndex, page, slot))
                .shortcutType(type)
                .targetId(id)
                .skillLevel(type == ShortcutType.SKILL ? 1 : null)
                .build();
    }

    private static CharacterShortcut itemRow(int classIndex, int slot, UUID itemId) {
        return CharacterShortcut.builder()
                .id(key(classIndex, 0, slot))
                .shortcutType(ShortcutType.ITEM)
                .itemId(itemId)
                .build();
    }

    private static CharacterShortcut.Key key(int classIndex, int page, int slot) {
        return CharacterShortcut.Key.builder()
                .characterId(CHARACTER_ID)
                .classIndex(classIndex)
                .page(page)
                .slot(slot)
                .build();
    }

    @Nested
    class Load {
        @Test
        void rows_shouldNameTheItem_whenAnotherObjectOfItsRowReleasedTheHandle() {
            final UUID itemId = EntityIds.next();
            final int handle = itemInTheBag(itemId);

            with(Map.of(0, List.of(itemRow(0, 1, itemId))), () -> {
                registry.release(handle);

                assertThat(Shortcuts.rows(player)).containsExactly(itemRow(0, 1, itemId));
            });
        }

        @Test
        void load_shouldDropTheShortcutOfAnItemThatIsNotInTheBag_inEveryClass() {
            final UUID heldId = EntityIds.next();
            final UUID goneId = EntityIds.next();
            itemInTheBag(heldId);

            with(
                    Map.of(
                            0, List.of(itemRow(0, 1, goneId), row(0, 2, 3, ShortcutType.ACTION, 7)),
                            1, List.of(itemRow(1, 1, heldId), itemRow(1, 2, goneId))),
                    () -> assertThat(Shortcuts.rows(player))
                            .containsExactlyInAnyOrder(row(0, 2, 3, ShortcutType.ACTION, 7), itemRow(1, 1, heldId)));
        }
    }

    @Nested
    class Take {
        /** The save builds the rows off the loop while the game goes on. */
        @Test
        void take_shouldGiveTheRowsOfTheMoment_whenTheBarsAndTheBagChangeMeanwhile() {
            final UUID itemId = EntityIds.next();
            itemInTheBag(itemId);

            with(Map.of(0, List.of(itemRow(0, 1, itemId), row(0, 0, 2, ShortcutType.ACTION, 7))), () -> {
                final Snapshot<CharacterShortcut.Key, CharacterShortcut> taken = Shortcuts.take(player);

                Shortcuts.put(player, shortcut(1, ShortcutType.ACTION, 9));
                Shortcuts.put(player, shortcut(2, ShortcutType.ACTION, 8));
                bag.clear();

                assertThat(taken.rows(_ -> null).values())
                        .containsExactlyInAnyOrder(itemRow(0, 1, itemId), row(0, 0, 2, ShortcutType.ACTION, 7));
            });
        }
    }

    @Nested
    class Of {
        @Test
        void of_shouldKeepTheOrderPlaced_ofTheActiveClass() {
            with(Map.of(1, List.of(row(1, 0, 0, ShortcutType.ACTION, 9))), () -> {
                Shortcuts.put(player, shortcut(5, ShortcutType.ACTION, 1));
                Shortcuts.put(player, shortcut(1, ShortcutType.ACTION, 2));
                Shortcuts.put(player, shortcut(5, ShortcutType.ACTION, 3));

                assertThat(Shortcuts.of(player))
                        .containsExactly(shortcut(5, ShortcutType.ACTION, 3), shortcut(1, ShortcutType.ACTION, 2));
                assertThatThrownBy(() -> Shortcuts.of(player).clear())
                        .isInstanceOf(UnsupportedOperationException.class);
            });
        }

        @Test
        void of_shouldBeThoseOfTheClassSwitchedTo() {
            with(Map.of(1, List.of(row(1, 0, 0, ShortcutType.ACTION, 9))), () -> {
                Shortcuts.put(player, shortcut(5, ShortcutType.ACTION, 1));

                PlayerClasses.setIndex(player, 1);
                assertThat(Shortcuts.of(player)).containsExactly(shortcut(0, ShortcutType.ACTION, 9));

                PlayerClasses.setIndex(player, 0);
                assertThat(Shortcuts.of(player)).containsExactly(shortcut(5, ShortcutType.ACTION, 1));
            });
        }
    }

    @Nested
    class Put {
        @Test
        void put_shouldRefuseAnItemThatIsNotInTheBag() {
            with(Map.of(), () -> {
                Shortcuts.put(player, shortcut(0, ShortcutType.ITEM, 77));

                assertThat(Shortcuts.of(player)).isEmpty();
            });
        }
    }

    @Nested
    class Remove {
        @Test
        void remove_shouldEndTheAutomaticUseOfTheShot_betweenTheOthersAndTheList() {
            final int shot = itemInTheBag(EntityIds.next());

            with(Map.of(), () -> {
                AutoShots.turnOn(player, SHOT_ID);
                AutoShots.turnOn(player, OTHER_SHOT_ID);
                Shortcuts.put(player, shortcut(3, ShortcutType.ITEM, shot));
                Shortcuts.put(player, shortcut(4, ShortcutType.ACTION, 1));
                Shortcuts.remove(player, 3);
            });

            final InOrder order = inOrder(player);
            order.verify(player).tell(new AutoShotsSwitched(SHOT_ID, false));
            order.verify(player).tell(new AutoShotsSwitched(OTHER_SHOT_ID, true));
            assertThat(shown)
                    .containsExactly(new ShortcutsShown(List.of(ShownShortcut.builder()
                            .position(4)
                            .type(ShortcutType.ACTION)
                            .id(1)
                            .build())));
        }

        @Test
        void remove_shouldShowNothing_whenThePlaceIsEmpty() {
            with(Map.of(), () -> Shortcuts.remove(player, 3));

            assertThat(shown).isEmpty();
        }
    }

    @Nested
    class Forget {
        @Test
        void forget_shouldTakeTheShortcutFromEveryClass_andShowTheActiveOneOnce() {
            with(
                    Map.of(
                            0,
                                    List.of(
                                            row(0, 0, 0, ShortcutType.MACRO, 1000),
                                            row(0, 0, 1, ShortcutType.MACRO, 1000),
                                            row(0, 0, 2, ShortcutType.ACTION, 1000)),
                            1, List.of(row(1, 0, 0, ShortcutType.MACRO, 1000))),
                    () -> {
                        Shortcuts.forget(player, ShortcutType.MACRO, 1000);

                        assertThat(Shortcuts.rows(player)).containsExactly(row(0, 0, 2, ShortcutType.ACTION, 1000));
                    });

            assertThat(shown).hasSize(1);
        }

        @Test
        void forget_shouldShowNothing_whenOnlyAnotherClassHadTheShortcut() {
            with(
                    Map.of(1, List.of(row(1, 0, 0, ShortcutType.MACRO, 1000))),
                    () -> Shortcuts.forget(player, ShortcutType.MACRO, 1000));

            assertThat(shown).isEmpty();
        }

        @Test
        void forgetInActiveClass_shouldLeaveTheOtherClasses() {
            with(
                    Map.of(
                            0, List.of(row(0, 0, 0, ShortcutType.SKILL, SKILL_ID)),
                            1, List.of(row(1, 0, 0, ShortcutType.SKILL, SKILL_ID))),
                    () -> {
                        Shortcuts.forgetInActiveClass(player, ShortcutType.SKILL, SKILL_ID);

                        assertThat(Shortcuts.rows(player)).containsExactly(row(1, 0, 0, ShortcutType.SKILL, SKILL_ID));
                    });
        }

        /** An item may leave the bag while its character is still being loaded. */
        @Test
        void forget_shouldDoNothing_beforeTheLoad() {
            WorldLoopExtension.runInPass(() -> Shortcuts.forget(player, ShortcutType.ITEM, 5));

            assertThat(shown).isEmpty();
        }
    }

    @Nested
    class ChangeSkillLevel {
        @Test
        void changeSkillLevel_shouldShowEveryShortcutOfTheSkillAtItsNewLevel() {
            with(Map.of(), () -> {
                Shortcuts.put(player, shortcut(6, ShortcutType.SKILL, SKILL_ID));
                Shortcuts.put(player, shortcut(7, ShortcutType.SKILL, SKILL_ID + 1));

                Shortcuts.changeSkillLevel(player, SKILL_ID, 2);
            });

            assertThat(shown)
                    .containsExactly(new ShortcutShown(ShownShortcut.builder()
                            .position(6)
                            .type(ShortcutType.SKILL)
                            .id(SKILL_ID)
                            .level(2)
                            .build()));
        }
    }

    /** An item that left without its shortcuts would keep their rows, which then lead to an item of somebody else. */
    @Nested
    class RealBag {
        private HeldItems items;
        private EtcItem potion;
        private Player holder;
        private Player other;

        /** After the ids of the outer test, which these replace. */
        @BeforeEach
        void hold() {
            items = new HeldItems();
            potion = items.template(1060, "is_stackable", true, "shared_reuse_group", 8);
            holder = items.player(10, 10, 1_000);
            other = items.player(10, 10, 1_000);
        }

        @AfterEach
        void close() {
            items.close();
        }

        private Item heldWithShortcutsInTwoClasses() {
            when(holder.getCharacterId()).thenReturn(CHARACTER_ID);
            final Item item = items.hold(holder.getInventory(), potion, 5);
            final UUID itemId = item.getPersistentId();
            Shortcuts.load(other, Map.of());
            Shortcuts.load(holder, Map.of(0, List.of(itemRow(0, 1, itemId)), 1, List.of(itemRow(1, 2, itemId))));
            assertThat(Shortcuts.rows(holder)).hasSize(2);
            return item;
        }

        @Test
        void rows_shouldLoseTheItem_onceItIsUsedUp() {
            WorldLoopExtension.runInPass(() -> {
                final Item item = heldWithShortcutsInTwoClasses();

                holder.getInventory().destroyItem(ItemProcessType.NONE, item, 3, holder, null);
                assertThat(Shortcuts.rows(holder)).hasSize(2);

                holder.getInventory().destroyItem(ItemProcessType.NONE, item, 2, holder, null);
                assertThat(Shortcuts.rows(holder)).isEmpty();
            });
        }

        @Test
        void rows_shouldLoseTheItem_onceAnotherHoldsIt() {
            WorldLoopExtension.runInPass(() -> {
                final Item item = heldWithShortcutsInTwoClasses();

                holder.getInventory()
                        .transferItem(
                                ItemProcessType.TRANSFER, item.getObjectId(), 5, other.getInventory(), holder, null);

                assertThat(Shortcuts.rows(holder)).isEmpty();
            });
        }

        @Test
        void shown_shouldTellTheReuseGroupOfTheItem() {
            WorldLoopExtension.runInPass(() -> {
                heldWithShortcutsInTwoClasses();

                assertThat(ShortcutsShown.of(holder).shortcuts())
                        .extracting(ShownShortcut::reuseGroup)
                        .containsExactly(8);
            });
        }
    }

    /** Against a table that is written only with what a save finds changed, as {@code CharacterParts} does it. */
    @Nested
    class Save {
        private final Map<CharacterShortcut.Key, CharacterShortcut> table = new HashMap<>();
        private final AggregatePart<CharacterShortcut.Key, CharacterShortcut> part = AggregatePart.keyed(
                "character_shortcuts",
                List.of(),
                () -> Shortcuts.rows(player),
                CharacterShortcut::id,
                null,
                table::values,
                () -> Shortcuts.state(player));

        @RepeatedTest(200)
        void table_shouldEqualMemory_afterAnyOrderOfChangesAndSaves(RepetitionInfo repetition) {
            final Random random = new Random(repetition.getCurrentRepetition());
            with(Map.of(), () -> {
                for (int step = 0; step < 100; step++) {
                    act(random);
                    if (random.nextInt(4) == 0) {
                        save();
                        assertThat(table.values()).containsExactlyInAnyOrderElementsOf(Shortcuts.rows(player));
                        assertThat(table.values())
                                .filteredOn(row -> row.shortcutType() == ShortcutType.ITEM)
                                .allMatch(row -> bag.containsKey(registry.handleOf(row.itemId())));
                    }
                }
            });
        }

        @Test
        void state_shouldStayTheSame_untilAShortcutChanges() {
            with(Map.of(), () -> {
                Shortcuts.put(player, shortcut(0, ShortcutType.ACTION, 1));
                final Object saved = Shortcuts.state(player);

                Shortcuts.put(player, shortcut(0, ShortcutType.ACTION, 1));
                PlayerClasses.setIndex(player, 1);

                assertThat(Shortcuts.state(player)).isSameAs(saved);
            });
        }

        private void act(Random random) {
            final int position = random.nextInt(5);
            switch (random.nextInt(8)) {
                case 0 -> itemInTheBag(EntityIds.next());
                case 1, 2 -> {
                    if (!bag.isEmpty()) {
                        Shortcuts.put(player, shortcut(position, ShortcutType.ITEM, anyOfTheBag(random)));
                    }
                }
                case 3 -> {
                    if (!bag.isEmpty()) {
                        final int handle = anyOfTheBag(random);
                        Shortcuts.forget(player, ShortcutType.ITEM, handle);
                        bag.remove(handle);
                    }
                }
                case 4 -> Shortcuts.put(player, shortcut(position, ShortcutType.SKILL, random.nextInt(3)));
                case 5 -> Shortcuts.remove(player, position);
                case 6 -> PlayerClasses.setIndex(player, random.nextInt(3));
                default -> {
                    if (random.nextInt(4) == 0) {
                        Shortcuts.forgetClass(player, random.nextInt(3));
                    } else {
                        Shortcuts.changeSkillLevel(player, random.nextInt(3), 1 + random.nextInt(3));
                    }
                }
            }
        }

        private int anyOfTheBag(Random random) {
            return bag.keySet().stream()
                    .sorted()
                    .skip(random.nextInt(bag.size()))
                    .findFirst()
                    .orElseThrow();
        }

        private void save() {
            final RowChanges<CharacterShortcut.Key, CharacterShortcut> changes = part.changes();
            table.putAll(changes.inserts());
            table.putAll(changes.updates());
            table.keySet().removeAll(changes.deletes().keySet());
            part.committed(changes);
        }
    }
}
