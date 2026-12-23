/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.client;

import app.l2nx.load.bot.model.Position;
import app.l2nx.protocol.game.p557.clientpackets.CAction;
import app.l2nx.protocol.game.p557.clientpackets.CExChooseInventoryAttributeItem;
import app.l2nx.protocol.game.p557.clientpackets.CExTryToPutEnchantTargetItem;
import app.l2nx.protocol.game.p557.clientpackets.CPassCmdToServer;
import app.l2nx.protocol.game.p557.clientpackets.CRequestEnchantItem;
import app.l2nx.protocol.game.p557.clientpackets.CUseItem;
import app.l2nx.protocol.game.p557.serverpackets.GameServerExOpcode;
import app.l2nx.protocol.game.p557.serverpackets.GameServerOpcode;
import app.l2nx.protocol.game.p557.serverpackets.Item;
import app.l2nx.protocol.game.p557.serverpackets.SExChooseInventoryAttributeItem;
import app.l2nx.protocol.game.p557.serverpackets.SExPutEnchantTargetItemResult;
import app.l2nx.protocol.game.p557.serverpackets.SInventoryUpdate;
import app.l2nx.protocol.game.p557.serverpackets.SItemlist;
import app.l2nx.protocol.game.p557.serverpackets.SUserInfo;
import app.l2nx.protocol.game.p557.wire.CBuilderCommand;
import app.l2nx.protocol.game.p557.wire.CDestroyItem;
import app.l2nx.protocol.game.p557.wire.CDropItem;
import app.l2nx.protocol.game.p557.wire.CExAddEnchantScrollItem;
import app.l2nx.protocol.game.p557.wire.SDeleteObject;
import app.l2nx.protocol.game.p557.wire.SDropItem;
import app.l2nx.protocol.game.p557.wire.SExPutEnchantScrollItemResult;
import app.l2nx.protocol.game.p557.wire.SMyTargetSelected;
import app.l2nx.protocol.game.p557.wire.SSpawnItem;
import io.netty.buffer.ByteBuf;
import io.netty.channel.EventLoop;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Keeps what the server says of its bag and of the ground, as the client draws them. */
public final class BagClient extends P557Client {
    private static final int SPAWN_ITEM = 0x05;
    private static final int DELETE_OBJECT = 0x08;
    private static final int DROP_ITEM = 0x16;
    private static final int DRAW_HENNA = 0x6F;
    private static final int CRAFT = 0xB8;
    private static final int ORDER_CRAFT = 0xBF;
    private static final int NO_OFFERING = 16;
    private static final int MY_TARGET_SELECTED = 0xB9;
    private static final int WORKSHOP_SIGN = 0xE1;
    private static final int HENNAS = 0xE5;
    private static final int HENNA_OFFERS = 0xEE;
    private static final int EXTENDED = 0xFE;
    private static final int NPC_ID_OFFSET = 1_000_000;

    private final Map<Integer, HeldItem> bag = new ConcurrentHashMap<>();
    private final Map<Integer, GroundItem> ground = new ConcurrentHashMap<>();
    /** Power of the attack attribute by object id, for the items that have one. */
    private final Map<Integer, Integer> attributes = new ConcurrentHashMap<>();

    private volatile boolean scrollWindow;
    private volatile int itemToEnchant;
    private volatile int workshop;
    private volatile int scrollInTheWindow;
    private volatile Set<Integer> itemsForTheStone = Set.of();
    /** Object ids of the NPCs seen, by template. */
    private final Map<Integer, Integer> npcs = new ConcurrentHashMap<>();

    private volatile List<Integer> hennas = List.of();
    private volatile int target;
    private volatile int objectId;
    private volatile int talkingNpc;
    private volatile boolean hennaOffers;
    private volatile Position position;
    private volatile boolean listed;

    public BagClient(EventLoop loop, String name, boolean newcomer) {
        super(loop, name, newcomer);
    }

    /** Whether the whole bag and the own place have come. */
    public boolean isInGame() {
        return listed && (position != null);
    }

    public Position position() {
        return position;
    }

    /** By object id. */
    public Map<Integer, HeldItem> bag() {
        return Collections.unmodifiableMap(bag);
    }

    /** By object id. */
    public Map<Integer, GroundItem> ground() {
        return Collections.unmodifiableMap(ground);
    }

    /** By object id. */
    public Map<Integer, Integer> attributes() {
        return Collections.unmodifiableMap(attributes);
    }

    /** Whether the server has opened the window of a scroll that was used. */
    public boolean isScrollWindowOpen() {
        return scrollWindow;
    }

    /** @return object id of the item the server has let into that window */
    public int itemToEnchant() {
        return itemToEnchant;
    }

    /** @return object ids of what the window of a stone that was used offers */
    public Set<Integer> itemsForTheStone() {
        return itemsForTheStone;
    }

    public int objectId() {
        return objectId;
    }

    /** @return object id of what the server says is selected */
    public int target() {
        return target;
    }

    /** @return object id of an NPC in sight, {@code null} for none */
    public Integer npc(int templateId) {
        return npcs.get(templateId);
    }

    /** @return object id of the NPC whose page came last: the server drops a link the player cannot have seen */
    public int talkingNpc() {
        return talkingNpc;
    }

    /** @param link as the page writes it behind {@code bypass} */
    public void follow(String link) {
        write(new CPassCmdToServer(link)::encode);
    }

    /** Whether the server has listed the hennas it draws. */
    public boolean isHennaOffered() {
        return hennaOffers;
    }

    public void drawHenna(int hennaId) {
        write(out -> out.writeByte(DRAW_HENNA).writeIntLE(hennaId));
    }

    /** @return ids of the hennas the character wears */
    public List<Integer> hennas() {
        return hennas;
    }

    /** Without a use of the scroll: the window has stayed open. */
    public void putScroll(int scrollObjectId) {
        write(new CExAddEnchantScrollItem(scrollObjectId, 0)::write);
    }

    /** @return object id of the scroll the server has let into that window */
    public int scrollInTheWindow() {
        return scrollInTheWindow;
    }

    public void putIntoTheScrollWindow(int itemObjectId) {
        write(new CExTryToPutEnchantTargetItem(itemObjectId)::encode);
    }

    public void enchant(int itemObjectId) {
        write(new CRequestEnchantItem(itemObjectId)::encode);
    }

    public void addAttribute(int itemObjectId, long stones) {
        write(new CExChooseInventoryAttributeItem(itemObjectId, stones)::encode);
    }

    /** The client sends a packet for each piece, all at once. */
    public void craft(int recipeId, int pieces) {
        for (int i = 0; i < pieces; i++) {
            write(out -> out.writeByte(CRAFT).writeIntLE(recipeId).writeZero(NO_OFFERING));
        }
    }

    /** @return object id of the player whose workshop has opened last in sight */
    public int workshop() {
        return workshop;
    }

    /** From the workshop of another player, in the same way. */
    public void order(int masterObjectId, int recipeId, long price, int pieces) {
        for (int i = 0; i < pieces; i++) {
            write(out -> out.writeByte(ORDER_CRAFT)
                    .writeIntLE(masterObjectId)
                    .writeIntLE(recipeId)
                    .writeLongLE(price)
                    .writeZero(NO_OFFERING));
        }
    }

    /** Wears it, takes it off, consumes it or opens the window of a scroll or a stone. */
    public void use(int itemObjectId) {
        write(new CUseItem(itemObjectId, false)::encode);
    }

    public void drop(int itemObjectId, long count) {
        final Position at = position;
        write(new CDropItem(itemObjectId, count, at.x(), at.y(), at.z())::write);
    }

    /** What a game master writes behind {@code //}. */
    public void command(String line) {
        write(new CBuilderCommand(line)::write);
    }

    public void destroy(int itemObjectId, long count) {
        write(new CDestroyItem(itemObjectId, count)::write);
    }

    /** Picks up what lies on the ground. */
    public void click(int objectId) {
        final Position from = position;
        write(new CAction(objectId, from.x(), from.y(), from.z(), false)::encode);
    }

    @Override
    protected void received(int opcode, ByteBuf body) {
        if (opcode == GameServerOpcode.ITEMLIST.opcode()) {
            list(SItemlist.read(body));
        } else if (opcode == GameServerOpcode.INVENTORY_UPDATE.opcode()) {
            SInventoryUpdate.read(body).changes().forEach(this::change);
        } else if (opcode == GameServerOpcode.USER_INFO.opcode()) {
            final SUserInfo info = SUserInfo.read(body);
            objectId = info.objectId();
            final SUserInfo.Position place = info.position();
            if (place != null) {
                position = Position.builder()
                        .x(place.x())
                        .y(place.y())
                        .z(place.z())
                        .build();
            }
        } else if (opcode == SPAWN_ITEM) {
            final SSpawnItem item = SSpawnItem.read(body);
            ground.put(item.objectId(), new GroundItem(item.objectId(), item.itemId()));
        } else if (opcode == DROP_ITEM) {
            final SDropItem item = SDropItem.read(body);
            ground.put(item.objectId(), new GroundItem(item.objectId(), item.itemId()));
        } else if (opcode == DELETE_OBJECT) {
            ground.remove(SDeleteObject.read(body).objectId());
        } else if (opcode == GameServerOpcode.CHOOSE_INVENTORY_ITEM.opcode()) {
            scrollWindow = true;
        } else if (opcode == GameServerOpcode.NPC_INFO.opcode()) {
            see(body);
        } else if (opcode == GameServerOpcode.NPC_HTML_MESSAGE.opcode()) {
            talkingNpc = body.readIntLE();
        } else if (opcode == MY_TARGET_SELECTED) {
            target = SMyTargetSelected.read(body).objectId();
        } else if (opcode == HENNA_OFFERS) {
            hennaOffers = true;
        } else if (opcode == WORKSHOP_SIGN) {
            workshop = body.readIntLE();
        } else if (opcode == HENNAS) {
            wear(body);
        } else if (opcode == EXTENDED) {
            receivedExtended(body.readUnsignedShortLE(), body);
        }
    }

    private void receivedExtended(int opcode, ByteBuf body) {
        if (opcode == GameServerExOpcode.EX_PUT_ENCHANT_TARGET_ITEM_RESULT.opcode()) {
            itemToEnchant = SExPutEnchantTargetItemResult.read(body).objectId();
        } else if (opcode == SExPutEnchantScrollItemResult.EX_OPCODE) {
            scrollInTheWindow = body.readIntLE();
        } else if (opcode == GameServerExOpcode.EX_CHOOSE_INVENTORY_ATTRIBUTE_ITEM.opcode()) {
            itemsForTheStone =
                    Set.copyOf(SExChooseInventoryAttributeItem.read(body).itemObjectIds());
        }
    }

    private void see(ByteBuf body) {
        final int npc = body.readIntLE();
        body.skipBytes(Byte.BYTES);
        body.skipBytes(body.readUnsignedShortLE() / Byte.SIZE);
        body.skipBytes(body.readUnsignedByte());
        body.skipBytes(Short.BYTES);
        npcs.put(body.readIntLE() - NPC_ID_OFFSET, npc);
    }

    private void wear(ByteBuf body) {
        body.skipBytes(8 * Short.BYTES + Integer.BYTES);
        final List<Integer> worn = new ArrayList<>();
        for (int left = body.readIntLE(); left > 0; left--) {
            worn.add(body.readIntLE());
            body.skipBytes(Integer.BYTES);
        }
        hennas = List.copyOf(worn);
    }

    private void list(SItemlist part) {
        if (part instanceof SItemlist.Page page) {
            page.items().forEach(this::hold);
            listed = bag.size() == page.total();
        }
    }

    private void change(SInventoryUpdate.Change change) {
        if (change.type() == SInventoryUpdate.ChangeType.REMOVED) {
            bag.remove(change.item().objectId());
        } else {
            hold(change.item());
        }
    }

    private void hold(Item item) {
        if (item.attribute() != null) {
            attributes.put(item.objectId(), item.attribute().attackPower());
        }
        bag.put(
                item.objectId(),
                HeldItem.builder()
                        .objectId(item.objectId())
                        .templateId(item.itemId())
                        .count(item.count())
                        .equipped(item.equipped() != 0)
                        .enchantLevel(item.enchantLevel())
                        .build());
    }
}
