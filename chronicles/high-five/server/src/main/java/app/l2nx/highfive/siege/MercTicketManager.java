/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.siege;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.TemplatePartWriter;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.data.xml.CastleData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Defender;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.partition.InTurns;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.siege.repository.CastleMercenary;
import app.l2nx.highfive.siege.repository.CastleMercenaryRepository;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.Builder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.stereotype.Component;

/**
 * This class is similar to the SiegeGuardManager, except it handles the loading of the mercenary tickets that are dropped on castle floors by the castle lords.<br>
 * These tickets (a.k.a. badges) need to be read after each server reboot except when the server crashed in the middle of an ongoing siege.<br>
 * In addition, this class keeps track of the added tickets, in order to properly limit the number of mercenaries in each castle and the number of mercenaries from each mercenary type.<br>
 * Finally, we provide auxiliary functions to identify the castle in which each item (and its corresponding NPC) belong to, in order to help avoid mixing them up.
 * @author yellowperil, Fulminus
 */
@Slf4j
@Component
@SingleWriter
public class MercTicketManager {
    // Not volatile: the bean exists before the world loop starts, and the loop's inbox hand-off publishes it.
    private static MercTicketManager instance;

    private final Set<GroundItem> droppedTickets = new ObjectLinkedOpenHashSet<>();
    private final Set<GroundItem> spentTickets = new ReferenceOpenHashSet<>();
    private final InTurns turns = new InTurns();

    private static final int TYPES_PER_CASTLE = 52;
    private static final int FIRST_NPC_ID = 35_010;
    private static final int FIRST_NEPHILIM_NPC_ID = 35_060;

    private static final int RUN_LENGTH = 10;

    private static final Int2ObjectMap<TicketType> TICKET_TYPES = ticketTypes();

    private final Int2ObjectMap<List<CastleMercenary>> mercenaries = new Int2ObjectLinkedOpenHashMap<>();

    private final CastleMercenaryRepository mercenaryRepository;
    private final JdbcAggregateOperations template;

    public MercTicketManager(CastleMercenaryRepository mercenaryRepository, JdbcAggregateOperations template) {
        this.mercenaryRepository = mercenaryRepository;
        this.template = template;
        instance = this;
    }

    public int getTicketCastleId(int itemId) {
        WorldPartition.assertOwner();
        final TicketType type = TICKET_TYPES.get(itemId);
        // TODO: give every Nephilim ticket a castle when #896 is done; only Gludio's can be used, yet all are sold.
        if ((type == null)
                || ((type.npcId() >= FIRST_NEPHILIM_NPC_ID) && (type.castleId() != CastleTickets.GLUDIO.castleId))) {
            return -1;
        }

        return type.castleId();
    }

    @StartupPass
    public void load() {
        WorldPartition.assertOwner();
        final List<CastleMercenary> stored = mercenaryRepository.findAllInHiringOrder();
        stored.forEach(mercenary -> hired(mercenary.castleId()).add(mercenary));
        final Map<Integer, List<CastleMercenary>> storedByCastle =
                stored.stream().collect(Collectors.groupingBy(CastleMercenary::castleId));
        for (Castle castle : CastleManager.getInstance().getCastles()) {
            final int castleId = castle.getResidenceId();
            WorldPartition.writeBehind()
                    .register(new CastleMercenariesAggregate(
                            aggregateId(castleId),
                            List.of(AggregatePart.keyed(
                                    "castle_mercenaries",
                                    storedByCastle.getOrDefault(castleId, List.of()),
                                    () -> findMercenaries(castleId),
                                    CastleMercenary::id,
                                    new TemplatePartWriter<>(template),
                                    () -> mercenaryRepository.findAllByCastleId(castleId)))));
        }

        final int[] mercPlaced = new int[20];
        for (CastleMercenary mercenary : stored) {
            final int x = mercenary.x();
            final int y = mercenary.y();
            final int z = mercenary.z();
            final Castle castle = CastleManager.getInstance().getCastle(x, y, z);
            if ((castle == null)
                    || (mercPlaced[castle.getResidenceId() - 1] >= getMaxAllowedMerc(castle.getResidenceId()))) {
                continue;
            }

            mercPlaced[castle.getResidenceId() - 1] += 1;
            if (castle.getSiege().isInProgress()) {
                continue;
            }

            // Other castles' tickets can spawn the same NPC.
            TICKET_TYPES.values().stream()
                    .filter(type -> (type.castleId() == castle.getResidenceId()) && (type.npcId() == mercenary.npcId()))
                    .findFirst()
                    .ifPresent(type -> droppedTickets.add(GroundItem.lay(new Item(type.itemId()), null, x, y, z)));
        }

        log.info("Loaded {} Mercenary Tickets", droppedTickets.size());
    }

    public List<CastleMercenary> findMercenaries(int castleId) {
        WorldPartition.assertOwner();
        return List.copyOf(mercenaries.getOrDefault(castleId, List.of()));
    }

    private static UUID aggregateId(int castleId) {
        return AggregateIds.named(CastleMercenariesAggregate.TYPE, castleId);
    }

    private List<CastleMercenary> hired(int castleId) {
        return mercenaries.computeIfAbsent(castleId, id -> new ArrayList<>());
    }

    /** Commits with the ticket the move takes for it. */
    public void saveMercenary(CastleMercenary mercenary) {
        WorldPartition.assertOwner();
        hired(mercenary.castleId()).add(mercenary);
        WorldPartition.writeBehind().join(aggregateId(mercenary.castleId()));
    }

    /**
     * A picked-up ticket knows only its mercenary's npc and spot, so every mercenary hired there goes. Commits with the ticket
     * the move gives back.
     */
    public void deleteMercenary(int npcId, int x, int y, int z) {
        WorldPartition.assertOwner();
        mercenaries.forEach((castleId, hired) -> {
            if (hired.removeIf(mercenary -> (mercenary.npcId() == npcId)
                    && (mercenary.x() == x)
                    && (mercenary.y() == y)
                    && (mercenary.z() == z))) {
                WorldPartition.writeBehind().join(aggregateId(castleId));
            }
        });
    }

    public void deleteMercenaries(int castleId) {
        WorldPartition.assertOwner();
        hired(castleId).clear();
        WorldPartition.writeBehind().join(aggregateId(castleId));
    }

    public boolean isAtTypeLimit(int itemId) {
        WorldPartition.assertOwner();
        final TicketType type = TICKET_TYPES.get(itemId);
        if (type == null) {
            return true;
        }

        int count = 0;
        for (GroundItem ticket : droppedTickets) {
            if (ticket.getId() == itemId) {
                count++;
            }
        }

        return count >= type.limit();
    }

    public boolean isAtCasleLimit(int itemId) {
        WorldPartition.assertOwner();
        final int castleId = getTicketCastleId(itemId);
        if (castleId <= 0) {
            return true;
        }

        final int limit = getMaxAllowedMerc(castleId);
        if (limit <= 0) {
            return true;
        }

        int count = 0;
        for (GroundItem ticket : droppedTickets) {
            if (getTicketCastleId(ticket.getId()) == castleId) {
                count++;
            }
        }

        return count >= limit;
    }

    public int getMaxAllowedMerc(int castleId) {
        WorldPartition.assertOwner();
        return CastleData.getInstance().getCastle(castleId).maxMercenaries();
    }

    public boolean isTooCloseToAnotherTicket(int x, int y, int z) {
        WorldPartition.assertOwner();
        for (GroundItem item : droppedTickets) {
            final double dx = x - item.getX();
            final double dy = y - item.getY();
            final double dz = z - item.getZ();
            if (((dx * dx) + (dy * dy) + (dz * dz)) < (25 * 25)) {
                return true;
            }
        }

        return false;
    }

    /** Returns the hired mercenary NPC id, or -1 when the item is not a ticket or the player is outside a castle. */
    public int addTicket(int itemId, Player player) {
        WorldPartition.assertOwner();
        final Castle castle = CastleManager.getInstance().getCastle(player);
        final TicketType type = TICKET_TYPES.get(itemId);
        if ((castle == null) || (type == null)) {
            return -1;
        }

        final int x = player.getX();
        final int y = player.getY();
        final int z = player.getZ();
        final int heading = player.getHeading();
        spawnMercenary(type.npcId(), x, y, z, 3000);
        castle.getSiege().getSiegeGuardManager().hireMerc(x, y, z, heading, type.npcId());
        droppedTickets.add(GroundItem.lay(new Item(itemId), null, x, y, z));
        return type.npcId();
    }

    private void spawnMercenary(int npcId, int x, int y, int z, int despawnDelay) {
        final NpcTemplate template = NpcData.getInstance().getTemplate(npcId);
        if (template == null) {
            return;
        }

        final Defender npc = new Defender(template);
        Health.fillHpMp(npc);
        npc.setDecayed(false);
        npc.spawnMe(x, y, z + 20);
        if (despawnDelay > 0) {
            npc.scheduleDespawn(despawnDelay);
        }
    }

    public void deleteTickets(int castleId) {
        WorldPartition.assertOwner();
        final List<GroundItem> ofTheCastle = droppedTickets.stream()
                .filter(ticket -> getTicketCastleId(ticket.getId()) == castleId)
                .toList();
        ofTheCastle.forEach(droppedTickets::remove);
        spentTickets.addAll(ofTheCastle);
        turns.sendAway(ofTheCastle, ticket -> {
            spentTickets.remove(ticket);
            ticket.decayMe();
        });
    }

    /** A ticket that only waits to vanish from the ground: its mercenary fights already. */
    public boolean isSpent(GroundItem item) {
        WorldPartition.assertOwner();
        return spentTickets.contains(item);
    }

    public void removeTicket(GroundItem item) {
        WorldPartition.assertOwner();
        final int itemId = item.getId();
        final TicketType type = TICKET_TYPES.get(itemId);
        final Castle castle = CastleManager.getInstance().getCastleById(getTicketCastleId(itemId));
        if ((type != null) && (castle != null)) {
            deleteMercenary(type.npcId(), item.getX(), item.getY(), item.getZ());
        }

        droppedTickets.remove(item);
    }

    // TODO: remove getInstance when callers receive the bean through their constructor (#41).
    public static MercTicketManager getInstance() {
        WorldPartition.assertOwner();
        final MercTicketManager current = instance;
        if (current == null) {
            throw new IllegalStateException("MercTicketManager is used before the Spring context created it.");
        }
        return current;
    }

    private static Int2ObjectMap<TicketType> ticketTypes() {
        final Int2ObjectMap<TicketType> types = new Int2ObjectLinkedOpenHashMap<>();
        for (CastleTickets castle : CastleTickets.values()) {
            for (int type = 0; type < TYPES_PER_CASTLE; type++) {
                final int itemId = castle.firstItemIds[type / RUN_LENGTH] + (type % RUN_LENGTH);
                types.put(
                        itemId,
                        TicketType.builder()
                                .itemId(itemId)
                                .castleId(castle.castleId)
                                .npcId(FIRST_NPC_ID + type)
                                .limit(castle.limitPerType)
                                .build());
            }
        }
        return types;
    }

    @Builder(toBuilder = true)
    private record TicketType(int itemId, int castleId, int npcId, int limit) {}

    // TODO: move the table into a datapack file when a reader and a schema for it exist.
    private enum CastleTickets {
        GLUDIO(1, 10, 3960, 6115, 6038, 6175, 6235, 6295),
        DION(2, 15, 3973, 6125, 6051, 6185, 6245, 6297),
        GIRAN(3, 10, 3986, 6135, 6064, 6195, 6255, 6299),
        OREN(4, 10, 3999, 6145, 6077, 6205, 6265, 6301),
        ADEN(5, 20, 4012, 6155, 6090, 6215, 6275, 6303),
        INNADRIL(6, 20, 5205, 6165, 6105, 6225, 6285, 6305),
        GODDARD(7, 20, 6779, 6802, 6792, 6812, 6822, 6832),
        RUNE(8, 20, 7973, 7998, 7988, 8008, 8018, 8028),
        SCHUTTGART(9, 20, 7918, 7941, 7931, 7951, 7961, 7971);

        private final int castleId;
        private final int limitPerType;
        private final int[] firstItemIds;

        CastleTickets(int castleId, int limitPerType, int... firstItemIds) {
            this.castleId = castleId;
            this.limitPerType = limitPerType;
            this.firstItemIds = firstItemIds;
        }
    }
}
