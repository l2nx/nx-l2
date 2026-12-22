/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mail;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.persistence.value.item.CommittedItemRow;
import app.l2nx.engine.core.persistence.value.item.HolderType;
import app.l2nx.engine.core.persistence.value.item.IncomingTargets;
import app.l2nx.engine.core.persistence.value.item.ItemRowState;
import app.l2nx.engine.core.persistence.value.item.ReservedItem;
import app.l2nx.engine.mail.ItemCount;
import app.l2nx.engine.mail.MailItems;
import app.l2nx.engine.mail.MailRefusal;
import app.l2nx.engine.mail.Reservation;
import app.l2nx.engine.mail.ReserveResult;
import app.l2nx.engine.mail.view.AttachmentSnapshot;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.entity.itemcontainer.ItemContainer;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.item.ItemReservations;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.References;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
class WorldMailItems implements MailItems {
    private final IdentityRegistry registry;
    private final ItemReservations reservations;

    /** A pending item is listed: it is mailable, only busy now, and reserving it answers so. */
    @Override
    public List<Integer> mailable(int characterHandle) {
        final Player player = character(characterHandle);
        final List<Item> items = new ArrayList<>();
        player.getInventory().collectItems(items, item -> mailable(player, item));
        return items.stream().map(Item::getObjectId).toList();
    }

    @Override
    public ReserveResult<Reservation> reserve(int characterHandle, List<ItemCount> items, long adena) {
        final Player player = character(characterHandle);
        final UUID characterId = player.getCharacterId();
        final IntSet handles = new IntOpenHashSet();
        final List<ReservedItem> reserved = new ArrayList<>(items.size());
        final List<AttachmentSnapshot> snapshots = new ArrayList<>(items.size());
        long attachedAdena = 0;
        for (ItemCount attached : items) {
            // Asked first: the manipulation check does not see a pending item, which would answer it as not mailable.
            final Item held = player.getInventory().getItemIncludingPending(attached.itemHandle());
            if ((held != null) && held.isPending()) {
                return new ReserveResult.Refused<>(MailRefusal.BUSY);
            }
            final Item item = (attached.count() < 1)
                    ? null
                    : player.checkItemManipulation(attached.itemHandle(), attached.count(), "attach");
            if ((item == null) || !mailable(player, item) || !handles.add(item.getObjectId())) {
                return new ReserveResult.Refused<>(MailRefusal.ITEM_NOT_MAILABLE);
            }
            if (item.getId() == Inventory.ADENA_ID) {
                attachedAdena += attached.count();
            }
            reserved.add(new ReservedItem(reservations.row(characterId, item), attached.count()));
            snapshots.add(ItemSnapshots.of(item, snapshots.size(), attached.count()));
        }

        Item fee = null;
        if (adena > 0) {
            fee = player.getInventory().getAdenaInstanceIncludingPending();
            if ((fee == null) || ((fee.getCount() - attachedAdena) < adena)) {
                return new ReserveResult.Refused<>(MailRefusal.NOT_ENOUGH_ADENA);
            }
            if (fee.isPending()) {
                return new ReserveResult.Refused<>(MailRefusal.BUSY);
            }
            handles.add(fee.getObjectId());
        }
        if (!WorldPartition.pendingItems().reserve(handles)) {
            return new ReserveResult.Refused<>(MailRefusal.BUSY);
        }
        return new ReserveResult.Reserved<>(Reservation.builder()
                .characterHandle(characterHandle)
                .characterId(characterId)
                .items(reserved)
                .adena(fee == null ? null : reservations.row(characterId, fee))
                .adenaAmount(adena)
                .snapshots(snapshots)
                .build());
    }

    @Override
    public void release(Reservation reservation) {
        reservations.release(leaving(reservation));
    }

    @Override
    public void applyOutgoing(Reservation reservation, List<CommittedItemRow> committedRows) {
        reservations.applyLeaving(
                reservation.characterHandle(), reservation.characterId(), leaving(reservation), committedRows);
    }

    @Override
    public ReserveResult<IncomingTargets> incomingTargets(
            int characterHandle, HolderType holder, List<AttachmentSnapshot> items, long adena) {
        final UUID characterId = References.required(registry, characterHandle);
        final Player player = reservations.loaded(characterHandle, characterId);
        if (player == null) {
            throw new IllegalStateException("No character " + characterId + " in memory");
        }
        final ItemContainer container = switch (holder) {
            case INVENTORY -> player.getInventory();
            case WAREHOUSE -> player.getWarehouse();
            case FREIGHT, MAIL -> throw new IllegalArgumentException("Mail delivers into no " + holder);
        };
        if ((holder == HolderType.WAREHOUSE) && (adena != 0)) {
            throw new IllegalArgumentException("A warehouse takes no payment: " + adena);
        }
        final IntSet handles = new IntOpenHashSet();
        final IntSet newStacks = new IntOpenHashSet();
        final List<ItemRowState> stacks = new ArrayList<>();
        long weight = 0;
        long slots = 0;
        long arrivingAdena = adena;
        for (AttachmentSnapshot snapshot : items) {
            final ItemTemplate template = ItemData.getInstance().getTemplate(snapshot.itemTemplateId());
            if (template == null) {
                slots++;
                continue;
            }
            weight += template.getWeight() * snapshot.count();
            if (template.getId() == Inventory.ADENA_ID) {
                arrivingAdena += snapshot.count();
            }
            if (!template.isStackable()) {
                slots += snapshot.count();
                continue;
            }
            final Item stack = container.getItemByItemIdIncludingPending(template.getId());
            if (stack == null) {
                if (newStacks.add(template.getId())) {
                    slots++;
                }
            } else if (handles.add(stack.getObjectId())) {
                stacks.add(reservations.row(characterId, stack));
            }
        }
        // Expired attachments go to the warehouse regardless of room; a refusal would strand them in the mail.
        if (holder == HolderType.WAREHOUSE) {
            return reserved(reservations.reserveIncoming(characterHandle, characterId, stacks, null, newStacks));
        }

        final PlayerInventory inventory = player.getInventory();
        if (!inventory.validateCapacity(slots)) {
            return new ReserveResult.Refused<>(MailRefusal.INVENTORY_FULL);
        }
        if (!inventory.validateWeight(weight)) {
            return new ReserveResult.Refused<>(MailRefusal.WEIGHT_LIMIT);
        }
        final Item adenaItem = inventory.getAdenaInstanceIncludingPending();
        final long balance = adenaItem == null ? 0 : adenaItem.getCount();
        // The transaction pays before it moves the attachments, so attached adena cannot pay.
        if (balance < -adena) {
            return new ReserveResult.Refused<>(MailRefusal.NOT_ENOUGH_ADENA);
        }
        if ((balance + arrivingAdena) > adenaLimit()) {
            return new ReserveResult.Refused<>(MailRefusal.ADENA_LIMIT);
        }
        ItemRowState adenaRow = null;
        if ((adena != 0) && (adenaItem != null)) {
            adenaRow = reservations.row(characterId, adenaItem);
        } else if (adena > 0) {
            newStacks.add(Inventory.ADENA_ID);
        }
        return reserved(reservations.reserveIncoming(characterHandle, characterId, stacks, adenaRow, newStacks));
    }

    @Override
    public void release(IncomingTargets targets) {
        reservations.release(targets);
    }

    @Override
    public void applyIncoming(IncomingTargets targets, List<CommittedItemRow> committedRows) {
        reservations.applyIncoming(targets, committedRows);
    }

    @Override
    public long adenaLimit() {
        return PlayerConfig.MAX_ADENA;
    }

    private static ReserveResult<IncomingTargets> reserved(IncomingTargets targets) {
        return targets == null ? new ReserveResult.Refused<>(MailRefusal.BUSY) : new ReserveResult.Reserved<>(targets);
    }

    private static boolean mailable(Player player, Item item) {
        return item.isAvailable(player, true, false) && player.getInventory().canManipulateWithItemId(item.getId());
    }

    // The fee leaves the adena row like an attached part of it.
    private static List<ReservedItem> leaving(Reservation reservation) {
        final List<ReservedItem> leaving = new ArrayList<>(reservation.items());
        if (reservation.adenaAmount() > 0) {
            leaving.add(new ReservedItem(reservation.adena(), reservation.adenaAmount()));
        }
        return leaving;
    }

    private static Player character(int characterHandle) {
        final Player player = World.getPlayer(characterHandle);
        if (player == null) {
            throw new IllegalStateException("No character " + characterHandle + " in the world");
        }
        return player;
    }
}
