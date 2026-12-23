/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.pet.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.ItemTransfers.Refusal;
import app.l2nx.highfive.item.ItemTransfers.Transfer;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.pet.PetBags;
import app.l2nx.highfive.session.GameContexts;
import java.util.List;
import org.springframework.stereotype.Component;

/** Every refusal is told: the client waits for an answer. */
@Component
class TakeFromPetHandler implements ContextCommandHandler<Player, TakeFromPet> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, TakeFromPet command) {
        final Pet pet = PetBags.petOf(player);
        if (pet == null || !PetBags.mayMoveItems(player, ServerText.TAKING_FROM_PET_TOO_FAST)) {
            return;
        }
        final Item item = pet.getInventory().getItemByObjectId(command.itemHandle());
        if (item == null) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        // The pet eats by itself: the client may ask for more than is left.
        if (command.count() < 1 || command.count() > item.getCount()) {
            PetBags.refuse(player, MessageKey.INCORRECT_ITEM_COUNT);
            return;
        }
        final Refusal refusal = ItemTransfers.transfer(
                ItemProcessType.TRANSFER,
                List.of(Transfer.of(item, command.count(), pet.getInventory(), player.getInventory())),
                player,
                pet);
        if (refusal != null) {
            PetBags.refuse(player, refusal.message());
        }
    }
}
