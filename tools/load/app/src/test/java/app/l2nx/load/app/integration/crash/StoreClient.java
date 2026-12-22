/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.client.HeldItem;
import app.l2nx.load.app.integration.crash.model.Deal;
import app.l2nx.load.app.integration.crash.model.Recipe;
import app.l2nx.load.app.integration.crash.model.SaleKind;
import app.l2nx.load.app.integration.crash.model.StoreLine;
import app.l2nx.load.app.integration.crash.model.StoreList;
import app.l2nx.load.app.integration.crash.model.Workshop;
import app.l2nx.load.bot.intent.CreateCharacter;
import io.netty.buffer.ByteBuf;
import io.netty.channel.EventLoop;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/** A client that keeps a private store and trades with those of others; used on the event loop. */
class StoreClient extends MailClient {
    private static final int LOGOUT = 0x00;
    private static final int USE_ACTION = 0x56;
    private static final int SIT_OR_STAND = 0;
    private static final int SELL = 0x31;
    private static final int BUY = 0x9A;
    private static final int BUY_FROM_STORE = 0x83;
    private static final int SELL_TO_STORE = 0x9F;
    private static final int STOP_SELLING = 0x96;
    private static final int STOP_BUYING = 0x9C;

    /** You have purchased one item, or some of a stack, from somebody. */
    private static final int CHANGE_WAIT_TYPE = 0x29;
    /** Longer than the 2.5 s the server takes from telling that a character stands up. */
    private static final long STANDING_UP_NANOS = TimeUnit.SECONDS.toNanos(3);

    private static final int SITTING = 0;
    private static final int EXTENDED = 0xFE;
    private static final int PACKAGE_TITLE = 0x80;
    private static final int SELL_TITLE = 0xA2;
    private static final int BUY_TITLE = 0xBF;
    private static final int WORKSHOP_TITLE = 0xE1;
    private static final int WORKSHOP_LIST = 0xDF;
    private static final int OFFER_CRAFTS = 0xBB;
    private static final int ORDER_CRAFT = 0xBF;
    private static final int SELL_LIST = 0xA1;
    private static final int BUY_LIST = 0xBE;

    private static final int MISSES = 2;

    /**
     * Who sits with a store in sight, by object id, with the times it did not answer. Somebody may play the character or
     * not.
     */
    private final Map<Integer, Integer> stores = new HashMap<>();

    private final Set<Integer> workshops = new HashSet<>();

    private StoreList shown;
    private Workshop shownWorkshop;
    private final Map<SaleKind, Integer> purchases = new EnumMap<>(SaleKind.class);
    private Deal deal;
    private boolean seated;
    private long waitChangedAt = System.nanoTime() - STANDING_UP_NANOS;

    StoreClient(EventLoop loop, String account, CreateCharacter newCharacter, int slot) {
        super(loop, account, newCharacter, slot);
    }

    /** What the store opened last sells or wants; {@code null} until the server has answered. */
    StoreList shownStore() {
        return shown;
    }

    /** The workshop opened last; {@code null} until the server has answered, or when it was a store. */
    Workshop shownWorkshop() {
        return shownWorkshop;
    }

    /** Those of {@link #stores} that were a workshop when they opened last. */
    List<Integer> workshops() {
        return stores.keySet().stream().filter(workshops::contains).toList();
    }

    /** Deals in the stores of others which the bag shows, goods and adena alike. */
    Map<SaleKind, Integer> purchases() {
        return Map.copyOf(purchases);
    }

    /** Called on the event loop when goods and adena have changed hands in the store of somebody else. */
    protected void soldInStore(SaleKind kind) {}

    /** Until it stands the server refuses the use of an item, and says nothing. */
    boolean isStandingUp() {
        return !seated && System.nanoTime() - waitChangedAt < STANDING_UP_NANOS;
    }

    /** After a store of its own has sold out the character stays seated, and then it cannot go to anybody. */
    boolean isSeated() {
        return seated;
    }

    /** Seated until the server says otherwise: it ignores this while the character is still sitting down. */
    void standUp() {
        write(out ->
                out.writeByte(USE_ACTION).writeIntLE(SIT_OR_STAND).writeIntLE(0).writeByte(0));
    }

    List<Integer> stores() {
        return List.copyOf(stores.keySet());
    }

    /** Its title is not shown again, so one missing answer does not make it gone. */
    void missedStore(int ownerObjectId) {
        if (stores.merge(ownerObjectId, 1, Integer::sum) >= MISSES) {
            stores.remove(ownerObjectId);
        }
    }

    /** Two steps: the first click selects the owner, the second one opens the store. */
    List<Runnable> look(int ownerObjectId) {
        return List.of(
                () -> {
                    shown = null;
                    shownWorkshop = null;
                    click(ownerObjectId);
                },
                () -> click(ownerObjectId));
    }

    void openToSell(List<StoreLine> lines, boolean packaged) {
        // A refused deal has no answer, and what the store of this client does could look like it.
        deal = null;
        write(out -> {
            out.writeByte(SELL).writeIntLE(packaged ? 1 : 0).writeIntLE(lines.size());
            for (StoreLine line : lines) {
                out.writeIntLE(line.objectId()).writeLongLE(line.count()).writeLongLE(line.price());
            }
        });
    }

    void openToBuy(List<StoreLine> lines) {
        deal = null;
        write(out -> {
            out.writeByte(BUY).writeIntLE(lines.size());
            for (StoreLine line : lines) {
                out.writeIntLE(line.templateId()).writeIntLE(0);
                out.writeLongLE(line.count()).writeLongLE(line.price());
                out.writeZero(4 * Integer.BYTES);
            }
        });
    }

    /** Not {@link #leave}, which goes back to the characters: the server refuses that to the owner of a store. */
    void logOutWithStore() {
        write(out -> out.writeByte(LOGOUT));
    }

    void closeStore() {
        write(out -> out.writeByte(STOP_SELLING));
        write(out -> out.writeByte(STOP_BUYING));
    }

    void openWorkshop(Recipe recipe) {
        deal = null;
        write(out -> out.writeByte(OFFER_CRAFTS)
                .writeIntLE(1)
                .writeIntLE(recipe.id())
                .writeLongLE(recipe.price()));
    }

    void closeWorkshop() {
        write(out -> out.writeByte(OFFER_CRAFTS).writeIntLE(0));
    }

    void order(int ownerObjectId, Recipe recipe) {
        final Map<Integer, Long> changes = new HashMap<>(recipe.changes());
        changes.put(SeededItems.ADENA, -recipe.price());
        expect(SaleKind.IN_A_WORKSHOP, changes);
        write(out -> out.writeByte(ORDER_CRAFT)
                .writeIntLE(ownerObjectId)
                .writeIntLE(recipe.id())
                .writeLongLE(recipe.price()));
    }

    void buy(int ownerObjectId, List<StoreLine> lines, boolean packaged) {
        expect(packaged ? SaleKind.FROM_A_STORE_AS_PACKAGE : SaleKind.FROM_A_STORE, lines, 1);
        write(out -> {
            out.writeByte(BUY_FROM_STORE).writeIntLE(ownerObjectId).writeIntLE(lines.size());
            for (StoreLine line : lines) {
                out.writeIntLE(line.objectId()).writeLongLE(line.count()).writeLongLE(line.price());
            }
        });
    }

    void sell(int ownerObjectId, StoreLine line) {
        expect(SaleKind.INTO_A_STORE, List.of(line), -1);
        write(out -> out.writeByte(SELL_TO_STORE)
                .writeIntLE(ownerObjectId)
                .writeIntLE(1)
                .writeIntLE(line.objectId())
                .writeIntLE(line.templateId())
                .writeIntLE(0)
                .writeLongLE(line.count())
                .writeLongLE(line.price()));
    }

    @Override
    protected void received(int opcode, ByteBuf body) {
        final ByteBuf own = body.slice();
        super.received(opcode, body);
        if (deal != null && deal.held().equals(held(deal.held().keySet()))) {
            final SaleKind done = deal.kind();
            deal = null;
            purchases.merge(done, 1, Integer::sum);
            soldInStore(done);
        }
        switch (opcode) {
            case SELL_LIST -> show(readStore(own, true));
            case BUY_LIST -> show(readStore(own, false));
            case CHANGE_WAIT_TYPE -> {
                if (own.readIntLE() == objectId()) {
                    seated = own.readIntLE() == SITTING;
                    waitChangedAt = System.nanoTime();
                }
            }
            case SELL_TITLE, BUY_TITLE -> storeOpened(own.readIntLE());
            case WORKSHOP_TITLE -> {
                final int owner = own.readIntLE();
                storeOpened(owner);
                workshops.add(owner);
            }
            case WORKSHOP_LIST -> {
                final int owner = own.readIntLE();
                own.skipBytes(2 * Integer.BYTES + Long.BYTES); // MP and most MP of the crafter, adena of the player
                if (own.readIntLE() > 0) {
                    final int recipe = own.readIntLE();
                    own.skipBytes(Integer.BYTES);
                    shownWorkshop = new Workshop(owner, recipe, own.readLongLE());
                    stores.computeIfPresent(owner, (_, _) -> 0);
                }
            }
            case EXTENDED -> {
                if (own.readUnsignedShortLE() == PACKAGE_TITLE) {
                    storeOpened(own.readIntLE());
                }
            }
            default -> {}
        }
    }

    /** @param sign of the goods: 1 when they come into the bag */
    private void expect(SaleKind kind, List<StoreLine> lines, int sign) {
        final Map<Integer, Long> changes = new HashMap<>();
        for (StoreLine line : lines) {
            changes.merge(line.templateId(), sign * line.count(), Long::sum);
            changes.merge(SeededItems.ADENA, -sign * line.count() * line.price(), Long::sum);
        }
        expect(kind, changes);
    }

    /** @param changes of the bag, by template */
    private void expect(SaleKind kind, Map<Integer, Long> changes) {
        final Map<Integer, Long> held = held(changes.keySet());
        changes.forEach((templateId, change) -> held.merge(templateId, change, Long::sum));
        deal = new Deal(kind, held);
    }

    /** Pieces in the bag, by template. */
    protected Map<Integer, Long> held(Set<Integer> templates) {
        final Map<Integer, Long> held = new HashMap<>();
        templates.forEach(templateId -> held.put(templateId, 0L));
        bag().values().stream()
                .filter(item -> templates.contains(item.templateId()))
                .forEach(item -> held.merge(item.templateId(), item.count(), Long::sum));
        return held;
    }

    private void storeOpened(int owner) {
        stores.put(owner, 0);
        workshops.remove(owner);
    }

    private void show(StoreList store) {
        shown = store;
        stores.computeIfPresent(store.ownerObjectId(), (_, _) -> 0);
    }

    private static StoreList readStore(ByteBuf in, boolean selling) {
        final StoreList.StoreListBuilder store =
                StoreList.builder().ownerObjectId(in.readIntLE()).selling(selling);
        store.packaged(selling && in.readIntLE() == 1);
        in.skipBytes(Long.BYTES); // adena of the player
        final List<StoreLine> lines = new ArrayList<>();
        for (int left = in.readIntLE(); left > 0; left--) {
            final HeldItem item = HeldItem.read(in);
            if (!selling) {
                in.skipBytes(Integer.BYTES); // the object id once more
            }
            final long price = in.readLongLE();
            in.skipBytes(Long.BYTES); // price of the merchants
            lines.add(StoreLine.builder()
                    .objectId(item.objectId())
                    .templateId(item.templateId())
                    .count(selling ? item.count() : in.readLongLE())
                    .price(price)
                    .build());
        }
        return store.lines(lines).build();
    }
}
