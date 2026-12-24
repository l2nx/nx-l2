/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.manor.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.CastleManorManager;
import app.l2nx.highfive.mechanics.siege.manor.CropProcure;
import java.util.List;
import java.util.Objects;
import lombok.Builder;

/** The window in which a player sells crops to the manor of a castle. */
public record CropsToSellShown(int castleId, List<Row> rows) implements ViewEvent {
    public static CropsToSellShown of(Player seller, int castleId) {
        final CastleManorManager manor = CastleManorManager.getInstance();
        return new CropsToSellShown(
                castleId,
                manor.getCropIds().stream()
                        .sorted()
                        .map(seller.getInventory()::getItemByItemId)
                        .filter(Objects::nonNull)
                        .map(crops -> Row.builder()
                                .itemHandle(crops.getObjectId())
                                .cropId(crops.getId())
                                .traits(SeedTraits.of(manor.getSeedByCrop(crops.getId())))
                                .demand(demand(manor.getCropProcure(castleId, crops.getId(), false)))
                                .held(crops.getCount())
                                .build())
                        .toList());
    }

    private static Demand demand(CropProcure wanted) {
        return (wanted == null) || (wanted.getAmount() <= 0)
                ? null
                : new Demand(wanted.getAmount(), wanted.getPrice(), wanted.getReward());
    }

    /**
     * @param demand of the manor of the castle, {@code null} when it does not buy the crop
     * @param held how many the player has
     */
    @Builder(toBuilder = true)
    public record Row(int itemHandle, int cropId, SeedTraits traits, Demand demand, long held) {}

    /** @param reward 1 or 2 */
    @Builder(toBuilder = true)
    public record Demand(long left, long price, int reward) {}
}
