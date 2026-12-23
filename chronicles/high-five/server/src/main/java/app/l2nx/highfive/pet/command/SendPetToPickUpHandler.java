/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.pet.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.managers.FortSiegeManager;
import app.l2nx.highfive.managers.MercTicketManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.pet.PetBags;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

/** Every refusal is told: the client waits for an answer. */
@Component
class SendPetToPickUpHandler implements ContextCommandHandler<Player, SendPetToPickUp> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, SendPetToPickUp command) {
        final Pet pet = PetBags.petOf(player);
        if (pet == null) {
            return;
        }
        if (!(World.findObject(command.itemHandle()) instanceof GroundItem item)
                || !isForAPet(item)
                || pet.isDead()
                || pet.isOutOfControl()) {
            player.tell(ActionCancelled.INSTANCE);
        } else if (pet.isUncontrollable()) {
            PetBags.refuse(
                    player, MessageKey.YOUR_PET_IS_STARVING_AND_WILL_NOT_OBEY_UNTIL_IT_GETS_IT_S_FOOD_FEED_YOUR_PET);
        } else {
            pet.getAI().setIntentionPickUp(item);
        }
    }

    // Neither a posted mercenary nor the flag of a fortress siege.
    private static boolean isForAPet(GroundItem item) {
        return MercTicketManager.getInstance().getTicketCastleId(item.getId()) <= 0
                && !FortSiegeManager.getInstance().isCombat(item.getId());
    }
}
