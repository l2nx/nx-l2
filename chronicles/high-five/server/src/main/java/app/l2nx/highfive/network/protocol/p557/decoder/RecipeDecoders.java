/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.decoder;

import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.recipe.WorkshopOffer;
import app.l2nx.highfive.recipe.command.CraftItem;
import app.l2nx.highfive.recipe.command.ForgetRecipe;
import app.l2nx.highfive.recipe.command.OpenRecipeBook;
import app.l2nx.highfive.recipe.command.OpenWorkshop;
import app.l2nx.highfive.recipe.command.OrderCraft;
import app.l2nx.highfive.recipe.command.SetWorkshopTitle;
import app.l2nx.highfive.recipe.command.ShowCraft;
import app.l2nx.highfive.recipe.command.ShowWorkshop;
import app.l2nx.highfive.recipe.command.ShowWorkshopCraft;
import app.l2nx.highfive.trade.command.CloseStore;
import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.PacketDecodeException;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.lang3.StringUtils;

/** What a player asks of its recipe book and of a workshop. */
public final class RecipeDecoders {
    private static final int LONGEST_TITLE = 29;
    private static final int OFFER_BYTES = Integer.BYTES + Long.BYTES;

    private RecipeDecoders() {}

    /** The client names 0 for the dwarven recipes. */
    public static Object openBook(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestRecipeBookOpen", frame, in -> new OpenRecipeBook(in.readIntLE() == 0));
    }

    public static Object forget(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestRecipeBookDestroy", frame, in -> new ForgetRecipe(in.readIntLE()));
    }

    public static Object showCraft(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestRecipeItemMakeInfo", frame, in -> new ShowCraft(in.readIntLE()));
    }

    /** What stands behind the recipe is an offering for a better chance, which High Five has not; so it is in {@link #order}. */
    public static Object craft(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestRecipeItemMakeSelf", frame, in -> new CraftItem(in.readIntLE()));
    }

    public static Object title(ByteBuf frame, GameConnection connection) {
        final String title = Bodies.parse("RequestRecipeShopMessageSet", frame, Wire::readString);
        if (title.length() > LONGEST_TITLE) {
            throw new PacketDecodeException("A title of " + title.length() + " characters");
        }
        return new SetWorkshopTitle(StringUtils.trimToNull(title));
    }

    public static Object open(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestRecipeShopListSet", frame, in -> {
            final int count = Bodies.count(in.readIntLE(), in, OFFER_BYTES);
            final List<WorkshopOffer> offers = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                offers.add(offer(in));
            }
            return new OpenWorkshop(offers);
        });
    }

    public static Object close(ByteBuf frame, GameConnection connection) {
        return new CloseStore();
    }

    public static Object show(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestRecipeShopManagePrev", frame, in -> new ShowWorkshop(in.readIntLE()));
    }

    public static Object showOffer(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "RequestRecipeShopMakeInfo", frame, in -> new ShowWorkshopCraft(in.readIntLE(), in.readIntLE()));
    }

    public static Object order(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestRecipeShopMakeItem", frame, in -> {
            final int master = in.readIntLE();
            final WorkshopOffer seen = offer(in);
            return new OrderCraft(master, seen.recipeId(), seen.price());
        });
    }

    private static WorkshopOffer offer(ByteBuf in) {
        final int recipeId = in.readIntLE();
        final long price = in.readLongLE();
        if (price < 0) {
            throw new PacketDecodeException("The price " + price + " of the recipe " + recipeId);
        }
        return new WorkshopOffer(recipeId, price);
    }
}
