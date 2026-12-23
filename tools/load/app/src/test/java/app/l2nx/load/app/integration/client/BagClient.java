/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.client;

import app.l2nx.load.bot.model.Position;
import app.l2nx.protocol.game.p557.clientpackets.CAction;
import app.l2nx.protocol.game.p557.clientpackets.CUseItem;
import app.l2nx.protocol.game.p557.serverpackets.GameServerOpcode;
import app.l2nx.protocol.game.p557.serverpackets.Item;
import app.l2nx.protocol.game.p557.serverpackets.SInventoryUpdate;
import app.l2nx.protocol.game.p557.serverpackets.SItemlist;
import app.l2nx.protocol.game.p557.serverpackets.SUserInfo;
import app.l2nx.protocol.game.p557.wire.CBuilderCommand;
import app.l2nx.protocol.game.p557.wire.CDestroyItem;
import app.l2nx.protocol.game.p557.wire.CDropItem;
import app.l2nx.protocol.game.p557.wire.SDeleteObject;
import app.l2nx.protocol.game.p557.wire.SDropItem;
import app.l2nx.protocol.game.p557.wire.SSpawnItem;
import io.netty.buffer.ByteBuf;
import io.netty.channel.EventLoop;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Keeps what the server says of its bag and of the ground, as the client draws them. */
public final class BagClient extends P557Client {
    private static final int SPAWN_ITEM = 0x05;
    private static final int DELETE_OBJECT = 0x08;
    private static final int DROP_ITEM = 0x16;

    private final Map<Integer, HeldItem> bag = new ConcurrentHashMap<>();
    private final Map<Integer, GroundItem> ground = new ConcurrentHashMap<>();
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

    /** Wears it, takes it off or consumes it. */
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
            final SUserInfo.Position place = SUserInfo.read(body).position();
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
        }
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
