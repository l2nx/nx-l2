/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item;

import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.entity.itemcontainer.ItemContainer;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.objects.Reference2LongLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2LongMap;
import it.unimi.dsi.fastutil.objects.Reference2LongOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2ReferenceLinkedOpenHashMap;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Items that change hands: all transfers of a deal or none. A reward is no deal, {@link Items#give} never refuses it.
 * Everything is checked before the first item moves; there is no way back from an exception after that.
 */
@Slf4j
public final class ItemTransfers {
    private ItemTransfers() {}

    /**
     * @param from {@code null} for items that come into being
     * @param to {@code null} for items that are used up
     * @param item {@code null} for any of the template, the worn ones last
     * @param onMade gets every item of the template that comes into being and does not stack
     */
    public record Transfer(
            ItemContainer from, ItemContainer to, Item item, int itemTemplateId, long count, Consumer<Item> onMade) {
        public Transfer {
            if ((count <= 0) || (from == to)) {
                throw new IllegalArgumentException(
                        "A transfer of " + count + " of the item " + itemTemplateId + " from " + from + " to " + to);
            }
        }

        /** @param to {@code null} when the item is used up */
        public static Transfer of(Item item, long count, ItemContainer from, ItemContainer to) {
            return new Transfer(from, to, item, item.getId(), count, null);
        }

        public static Transfer move(int itemTemplateId, long count, ItemContainer from, ItemContainer to) {
            return new Transfer(from, to, null, itemTemplateId, count, null);
        }

        public static Transfer take(int itemTemplateId, long count, ItemContainer from) {
            return new Transfer(from, null, null, itemTemplateId, count, null);
        }

        public static Transfer give(int itemTemplateId, long count, ItemContainer to) {
            return give(itemTemplateId, count, to, null);
        }

        public static Transfer give(int itemTemplateId, long count, ItemContainer to, Consumer<Item> onMade) {
            return new Transfer(null, to, null, itemTemplateId, count, onMade);
        }
    }

    /** Why a deal did not happen, with what the player reads about it. */
    @RequiredArgsConstructor
    public enum Refusal {
        /** Too few, or held back by a letter or another transaction that is still being written. */
        NOT_HELD(MessageKey.INCORRECT_ITEM_COUNT),
        NO_SLOTS(MessageKey.YOUR_INVENTORY_IS_FULL),
        TOO_HEAVY(MessageKey.YOU_HAVE_EXCEEDED_THE_WEIGHT_LIMIT),
        ADENA_LIMIT(MessageKey.YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT);

        private final MessageKey message;

        public MessageKey message() {
            return message;
        }

        /** @param tooFew what the player reads when it was the price that is missing */
        public MessageKey message(MessageKey tooFew) {
            return this == NOT_HELD ? tooFew : message;
        }
    }

    /**
     * Who acts, for the item log and the audit of game masters: of two players each on what they hold, or what a game
     * master gives would go unseen when the other one closes the deal.
     */
    private record Acting(ItemProcessType process, Player actor, Object reference) {
        private Acting {
            // Without it the item log would miss what happened.
            Objects.requireNonNull(process, "process");
        }

        private Acting on(ItemContainer container) {
            return (reference instanceof Player other) && (container == other.getInventory())
                    ? new Acting(process, other, actor)
                    : this;
        }
    }

    /**
     * Room is counted on the result of the whole deal: the last stack paid leaves its slot to what is bought. Adena needs
     * no free slot.
     *
     * @return {@code null} when it is done
     */
    public static Refusal transfer(ItemProcessType process, List<Transfer> deal, Player actor, Object reference) {
        WorldPartition.assertOwner();
        final Plan plan = plan(deal);
        if (plan.refusal() == null) {
            WorldPartition.writeBehind().move(() -> apply(plan, new Acting(process, actor, reference)));
        }
        return plan.refusal();
    }

    /**
     * What a player pays or uses up: all of it or nothing.
     *
     * @param count 0 for what is free
     * @return whether it was taken
     */
    public static boolean take(
            ItemProcessType process, Player player, int itemTemplateId, long count, Object reference) {
        return take(process, player.getInventory(), itemTemplateId, count, player, reference);
    }

    public static boolean take(ItemProcessType process, Player player, Item item, long count, Object reference) {
        return take(process, player.getInventory(), item, count, player, reference);
    }

    /** From a container that pays itself, as the warehouse of a clan does. */
    public static boolean take(
            ItemProcessType process,
            ItemContainer from,
            int itemTemplateId,
            long count,
            Player actor,
            Object reference) {
        WorldPartition.assertOwner();
        return (count == 0)
                || (transfer(process, List.of(Transfer.take(itemTemplateId, count, from)), actor, reference) == null);
    }

    /** Of a named item nothing is planned: every shot comes here. */
    public static boolean take(
            ItemProcessType process, ItemContainer from, Item item, long count, Player actor, Object reference) {
        WorldPartition.assertOwner();
        if (count == 0) {
            return true;
        }

        if ((from.getItemByObjectId(item.getObjectId()) != item) || (item.getCount() < count)) {
            return false;
        }
        leave(Transfer.of(item, count, from, null), new Acting(process, actor, reference));
        return true;
    }

    /**
     * A reward is never refused: with a full bag it stays in it above the limit. Only adena above its own limit is lost.
     *
     * @return the item that holds it, {@code null} for a count of 0 and for an item that does not exist
     */
    public static Item give(ItemProcessType process, Player player, int itemTemplateId, long count, Object reference) {
        return give(process, player.getInventory(), itemTemplateId, count, player, reference);
    }

    public static Item give(
            ItemProcessType process, ItemContainer to, int itemTemplateId, long count, Player actor, Object reference) {
        WorldPartition.assertOwner();
        if (count <= 0) {
            return null;
        }
        final Acting by = new Acting(process, actor, reference);
        if (itemTemplateId == Inventory.ADENA_ID) {
            return giveAdena(to, count, by);
        }

        if (ItemData.getInstance().getTemplate(itemTemplateId) == null) {
            log.error("There is no item {} to give to {} for {}", itemTemplateId, to.getOwnerId(), process);
            return null;
        }
        return create(Transfer.give(itemTemplateId, count, to), by);
    }

    private static Item giveAdena(ItemContainer to, long count, Acting by) {
        final long given = Math.min(count, to.adenaRoom());
        if (given < count) {
            log.warn("{} lost {} adena of {}: the limit is reached", to.getOwnerId(), count - given, by.process());
        }
        if (given == 0) {
            return to.getItemByItemIdIncludingPending(Inventory.ADENA_ID);
        }

        showAFirstStack(to);
        return to.addItem(by.process(), Inventory.ADENA_ID, given, by.actor(), by.reference());
    }

    /**
     * An item nobody holds, as one from the ground, goes into the container; the caller has asked for the room.
     *
     * @return the item that holds it now, another one when it has joined a stack
     */
    public static Item put(ItemProcessType process, ItemContainer to, Item item, Player actor, Object reference) {
        WorldPartition.assertOwner();
        return to.addItem(process, item, actor, reference);
    }

    /**
     * Out of the bag into nobody's hands, as onto the ground.
     *
     * @return what has left: the item, or a new one for a part of its stack; {@code null} when it is not in the bag
     */
    public static Item takeOut(ItemProcessType process, Player player, Item item, long count, Object reference) {
        WorldPartition.assertOwner();
        return item == null
                ? null
                : player.getInventory().dropItem(process, item.getObjectId(), count, player, reference);
    }

    // The client shows no new stack of adena from an update alone.
    private static void showAFirstStack(ItemContainer container) {
        if ((container instanceof PlayerInventory inventory) && (inventory.getAdenaIncludingPending() == 0)) {
            inventory.show(false);
        }
    }

    /**
     * For a deal whose outcome is drawn: a refusal after the draw would let a player try until it is a good one.
     *
     * @return {@code null} when {@link #transfer} would do it now
     */
    public static Refusal refusalOf(List<Transfer> deal) {
        WorldPartition.assertOwner();
        return plan(deal).refusal();
    }

    private record Plan(List<Transfer> steps, Collection<Room> rooms, Refusal refusal) {}

    private static Plan plan(List<Transfer> deal) {
        final Reference2LongMap<Item> leaving = new Reference2LongLinkedOpenHashMap<>();
        final List<Transfer> steps = steps(deal, leaving);
        if (steps == null) {
            return new Plan(List.of(), List.of(), Refusal.NOT_HELD);
        }

        final Collection<Room> rooms = rooms(steps, leaving);
        for (Room room : rooms) {
            final Refusal refusal = room.refusal();
            if (refusal != null) {
                return new Plan(steps, rooms, refusal);
            }
        }
        return new Plan(steps, rooms, null);
    }

    /** The deal with an item in every take, {@code null} when something is missing. */
    private static List<Transfer> steps(List<Transfer> deal, Reference2LongMap<Item> leaving) {
        final List<Transfer> steps = new ArrayList<>(deal.size());
        // The named items first, so that a take of any of a template leaves them alone.
        for (Transfer transfer : deal) {
            final Item item = transfer.item();
            if (item == null) {
                continue;
            }

            if ((transfer.from().getItemByObjectId(item.getObjectId()) != item)
                    || ((item.getCount() - leaving.getLong(item)) < transfer.count())) {
                return null;
            }
            leaving.mergeLong(item, transfer.count(), Long::sum);
            steps.add(transfer);
        }

        for (Transfer transfer : deal) {
            if (transfer.item() != null) {
                continue;
            }

            if (transfer.from() == null) {
                steps.add(transfer);
                continue;
            }

            final Reference2LongMap<Item> before = new Reference2LongOpenHashMap<>(leaving);
            if (transfer.from().planTake(transfer.itemTemplateId(), transfer.count(), true, leaving) > 0) {
                return null;
            }
            for (Reference2LongMap.Entry<Item> planned : leaving.reference2LongEntrySet()) {
                final long part = planned.getLongValue() - before.getLong(planned.getKey());
                if (part > 0) {
                    steps.add(Transfer.of(planned.getKey(), part, transfer.from(), transfer.to()));
                }
            }
        }
        return steps;
    }

    private static Collection<Room> rooms(List<Transfer> steps, Reference2LongMap<Item> leaving) {
        final Map<ItemContainer, Room> rooms = new Reference2ReferenceLinkedOpenHashMap<>();
        for (Transfer step : steps) {
            final ItemTemplate template = ItemData.getInstance().getTemplate(step.itemTemplateId());
            if (step.from() != null) {
                rooms.computeIfAbsent(step.from(), Room::new).leaves(step, template, leaving);
            }
            if (step.to() != null) {
                rooms.computeIfAbsent(step.to(), Room::new).comes(step, template, leaving);
            }
        }
        return rooms.values();
    }

    /** What the deal changes in one container. The sums are exact: one that overflows fails before anything is done. */
    @RequiredArgsConstructor
    private static final class Room {
        private final ItemContainer container;
        private final IntSet newStacks = new IntOpenHashSet();
        private final IntSet emptied = new IntOpenHashSet();
        private long weight;
        private long slots;
        private long questSlots;
        private long adena;

        private void leaves(Transfer step, ItemTemplate template, Reference2LongMap<Item> leaving) {
            final Item item = step.item();
            count(template, -step.count());
            if ((template.getId() != Inventory.ADENA_ID)
                    && (leaving.getLong(item) == item.getCount())
                    && emptied.add(item.getObjectId())) {
                occupy(template, -1);
            }
        }

        private void comes(Transfer step, ItemTemplate template, Reference2LongMap<Item> leaving) {
            count(template, step.count());
            if (template.getId() == Inventory.ADENA_ID) {
                return;
            }

            if (!template.isStackable()) {
                occupy(template, step.count());
                return;
            }

            final Item stack = container.getItemByItemIdIncludingPending(template.getId());
            final boolean merges = (stack != null) && (leaving.getLong(stack) < stack.getCount());
            if (!merges && newStacks.add(template.getId())) {
                occupy(template, 1);
            }
        }

        private void count(ItemTemplate template, long count) {
            weight = Math.addExact(weight, Math.multiplyExact(count, (long) template.getWeight()));
            if (template.getId() == Inventory.ADENA_ID) {
                adena = Math.addExact(adena, count);
            }
        }

        private void occupy(ItemTemplate template, long count) {
            if (template.isQuestItem()) {
                questSlots = Math.addExact(questSlots, count);
            } else {
                slots = Math.addExact(slots, count);
            }
        }

        // What gets no worse is let through: a player above a limit may still trade down.
        private Refusal refusal() {
            if (!container.hasRoomForAdena(adena)) {
                return Refusal.ADENA_LIMIT;
            }
            if ((weight > 0) && !container.validateWeight(weight)) {
                return Refusal.TOO_HEAVY;
            }
            return container.hasSlots(spendsAllAdena() ? slots - 1 : slots, questSlots) ? null : Refusal.NO_SLOTS;
        }

        private boolean spendsAllAdena() {
            final Item held = container.getItemByItemIdIncludingPending(Inventory.ADENA_ID);
            return (held != null) && ((held.getCount() + adena) == 0);
        }
    }

    private static void apply(Plan plan, Acting acting) {
        for (Transfer step : plan.steps()) {
            if (step.itemTemplateId() == Inventory.ADENA_ID) {
                continue;
            }

            if (step.item() == null) {
                create(step, acting.on(step.to()));
            } else {
                leave(step, acting.on(step.from()));
            }
        }

        // One change for each container, first where it gets less: a stack is cut at the limit, also on the way.
        for (Room room : plan.rooms()) {
            if (room.adena < 0) {
                final Acting by = acting.on(room.container);
                done(room.container.destroyItemByItemId(
                        by.process(), Inventory.ADENA_ID, -room.adena, by.actor(), by.reference()));
            }
        }
        for (Room room : plan.rooms()) {
            if (room.adena > 0) {
                showAFirstStack(room.container);
                final Acting by = acting.on(room.container);
                room.container.addItem(by.process(), Inventory.ADENA_ID, room.adena, by.actor(), by.reference());
            }
        }
    }

    private static Item create(Transfer step, Acting by) {
        if (ItemData.getInstance().getTemplate(step.itemTemplateId()).isStackable()) {
            return step.to().addItem(by.process(), step.itemTemplateId(), step.count(), by.actor(), by.reference());
        }

        // One by one: without MultipleItemDrop the container makes a single one of any count.
        Item item = null;
        for (long i = 0; i < step.count(); i++) {
            item = step.to().addItem(by.process(), step.itemTemplateId(), 1, by.actor(), by.reference());
            if (step.onMade() != null) {
                step.onMade().accept(item);
            }
        }
        return item;
    }

    private static void leave(Transfer step, Acting by) {
        final Item item = step.item();
        if (item.isEquipped()
                && (step.count() == item.getCount())
                && (step.from() instanceof PlayerInventory inventory)) {
            inventory.takeOff(item);
            // The client leaves a used up item in the paperdoll.
            inventory.show(false);
        }
        done(
                step.to() == null
                        ? step.from().destroyItem(by.process(), item, step.count(), by.actor(), by.reference())
                        : step.from()
                                .transferItem(
                                        by.process(),
                                        item.getObjectId(),
                                        step.count(),
                                        step.to(),
                                        by.actor(),
                                        by.reference()));
    }

    private static void done(Item item) {
        if (item == null) {
            throw new IllegalStateException("A container refused a planned transfer");
        }
    }
}
