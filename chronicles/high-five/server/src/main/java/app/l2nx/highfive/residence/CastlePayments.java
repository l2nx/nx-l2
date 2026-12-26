/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.residence;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.sevensigns.SevenSignsSettings;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Each payment commits together with what it is for. */
@Component
@RequiredArgsConstructor
public class CastlePayments {
    private final Items items;
    private final SevenSigns sevenSigns;

    public long priceOf(CastlePart part, int level) {
        final int price = ResidencePrices.getInstance().ofUpgrade(part, level);
        return switch (sevenSigns.getSealOwner(SevenSigns.SEAL_STRIFE)) {
            case SevenSigns.CABAL_DUSK -> price * 3L;
            case SevenSigns.CABAL_DAWN -> (long) (price * 0.8);
            default -> price;
        };
    }

    public boolean reinforce(Player player, Castle castle, CastlePart part, int level, List<Integer> doors) {
        return pay(player, priceOf(part, level), () -> doors.forEach(door -> castle.setDoorUpgrade(door, level)));
    }

    public boolean layTrap(Player player, Castle castle, int tower, int level) {
        return pay(player, priceOf(CastlePart.TRAP, level), () -> castle.setTrapUpgrade(tower, level));
    }

    /** Tells the player itself when the vault is too full or the adena too little. */
    public void deposit(Player player, Castle castle, long amount) {
        // A game master passes as the lord of a castle nobody owns, which keeps no treasury.
        if ((amount <= 0) || (castle.getOwnerId() <= 0)) {
            return;
        }
        if (amount > (GameSettings.ITEM.get().maxAdena() - castle.getTreasury())) {
            player.tell(MessageKey.YOU_HAVE_EXCEEDED_THE_STORAGE_CAPACITY_OF_THE_CASTLE_S_VAULT);
        } else if (!pay(player, amount, () -> castle.deposit(amount))) {
            player.tell(MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA);
        }
    }

    /**
     * A player without room for the adena is told here and gets {@code true}.
     *
     * @return {@code false} only when the vault holds less
     */
    public boolean withdraw(Player player, Castle castle, long amount) {
        if (amount <= 0) {
            return true;
        }
        if (amount > castle.getTreasury()) {
            return false;
        }
        if (amount > player.getInventory().adenaRoom()) {
            player.tell(MessageKey.YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT);
            return true;
        }
        WorldPartition.writeBehind().move(() -> {
            if (castle.withdraw(amount)) {
                items.give(player, Inventory.ADENA_ID, amount);
            }
        });
        return true;
    }

    public RentTerms termsOf(int function) {
        return ResidencePrices.getInstance()
                .of(
                        ResidenceKind.CASTLE,
                        switch (function) {
                            case Castle.FUNC_RESTORE_HP -> Rental.HP;
                            case Castle.FUNC_RESTORE_MP -> Rental.MP;
                            case Castle.FUNC_RESTORE_EXP -> Rental.EXP;
                            case Castle.FUNC_TELEPORT -> Rental.TELEPORT;
                            case Castle.FUNC_SUPPORT -> Rental.SUPPORT;
                            default -> throw new IllegalArgumentException("A castle has no function " + function);
                        });
    }

    /** @param level 0 to rent it no longer */
    public boolean rent(Player player, Castle castle, int function, int level) {
        if (level == 0) {
            return castle.updateFunctions(player, function, 0, 0, 0, false);
        }
        final RentTerms terms = termsOf(function);
        return castle.updateFunctions(
                player,
                function,
                level,
                terms.feeOf(level),
                terms.periodMillis(),
                castle.getFunction(function) == null);
    }

    public boolean buyCertificates(Player player, Castle castle) {
        final SevenSignsSettings.Certificate certificate =
                GameSettings.SEVEN_SIGNS.get().certificate();
        return pay(player, certificate.bundlePrice(), () -> {
            items.give(player, certificate.item(), certificate.bundle());
            castle.setTicketBuyCount(castle.getTicketBuyCount() + 1);
        });
    }

    private boolean pay(Player player, long price, Runnable bought) {
        if (player.getAdena() < price) {
            return false;
        }
        WorldPartition.writeBehind().move(() -> {
            if (items.take(player, List.of(Items.adena(price)))) {
                bought.run();
            }
        });
        return true;
    }
}
