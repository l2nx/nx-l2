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
package app.l2nx.highfive.data.sql;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.InFlightAggregates;
import app.l2nx.engine.core.persistence.aggregate.TemplatePartWriter;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.announce.Announcement;
import app.l2nx.highfive.mechanics.announce.AnnouncementType;
import app.l2nx.highfive.mechanics.announce.AutoAnnouncement;
import app.l2nx.highfive.mechanics.announce.EventAnnouncement;
import app.l2nx.highfive.mechanics.announce.IAnnouncement;
import app.l2nx.highfive.network.protocol.p267.serverpackets.CreatureSay;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.world.AnnouncementRepository;
import app.l2nx.highfive.repository.world.model.AnnouncementRow;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectRBTreeMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.stereotype.Component;

/**
 * @author UnAfraid
 */
@Slf4j
@Component
@SingleWriter
public class AnnouncementsTable {
    private static final UUID AGGREGATE_ID = AggregateIds.named(AnnouncementsAggregate.TYPE);

    private static AnnouncementsTable instance;

    private final Int2ObjectMap<IAnnouncement> announcements = new Int2ObjectRBTreeMap<>();
    private AggregatePart<Integer, AnnouncementRow> part;

    private final AnnouncementRepository announcementRepository;
    private final JdbcAggregateOperations template;
    private final BackgroundQueries queries;

    public AnnouncementsTable(
            AnnouncementRepository announcementRepository,
            JdbcAggregateOperations template,
            BackgroundQueries queries) {
        this.announcementRepository = announcementRepository;
        this.template = template;
        this.queries = queries;
        instance = this;
    }

    @StartupPass
    public void load() {
        WorldPartition.assertOwner();
        final List<AnnouncementRow> stored = announcementRepository.findAll();
        for (AnnouncementRow row : stored) {
            final Announcement announce = switch (row.announcementType()) {
                case AUTO_NORMAL, AUTO_CRITICAL -> new AutoAnnouncement(row);
                case NORMAL, CRITICAL, EVENT -> new Announcement(row);
            };
            announcements.put(announce.getId(), announce);
        }

        part = AggregatePart.keyed(
                "announcements",
                stored,
                this::rows,
                AnnouncementRow::id,
                new TemplatePartWriter<>(template),
                announcementRepository::findAll);
        WorldPartition.writeBehind().register(new AnnouncementsAggregate(AGGREGATE_ID, List.of(part)));
    }

    public List<AnnouncementRow> rows() {
        WorldPartition.assertOwner();
        return announcements.values().stream()
                .filter(Announcement.class::isInstance)
                .map(announce -> ((Announcement) announce).toRow())
                .toList();
    }

    /**
     * Sending all announcements to the player
     * @param player
     */
    public void showAnnouncements(Player player) {
        WorldPartition.assertOwner();
        sendAnnouncements(player, AnnouncementType.NORMAL);
        sendAnnouncements(player, AnnouncementType.CRITICAL);
        sendAnnouncements(player, AnnouncementType.EVENT);
    }

    /**
     * Sends all announcements to the player by the specified type
     * @param player
     * @param type
     */
    private void sendAnnouncements(Player player, AnnouncementType type) {
        for (IAnnouncement announce : announcements.values()) {
            if (announce.isValid() && (announce.getType() == type)) {
                player.sendPacket(new CreatureSay(
                        null,
                        type == AnnouncementType.CRITICAL ? ChatType.CRITICAL_ANNOUNCE : ChatType.ANNOUNCEMENT,
                        player.getName(),
                        announce.getContent()));
            }
        }
    }

    public void addAnnouncement(EventAnnouncement announce) {
        WorldPartition.assertOwner();
        announcements.put(announce.getId(), announce);
    }

    /**
     * The id comes from the database, so the announcement enters memory once its row is inserted under the aggregate's
     * in-flight mark: no save runs meanwhile and the next finds the row saved.
     *
     * @param stored on the world loop: whether the announcement was stored and shows in the table
     */
    public void storeAnnouncement(Announcement announce, Consumer<Boolean> stored) {
        WorldPartition.assertOwner();
        final AnnouncementRow row = announce.toRow();
        final InFlightAggregates inFlight = WorldPartition.inFlightAggregates();
        inFlight.whenIdle(AGGREGATE_ID, () -> {
            inFlight.tryBegin(AGGREGATE_ID);
            queries.run(
                    () -> template.insert(row),
                    WorldPartition::offer,
                    inserted -> {
                        part.committedElsewhere(Map.of(inserted.id(), inserted), List.of());
                        announce.setId(inserted.id());
                        announcements.put(inserted.id(), announce);
                        inFlight.end(AGGREGATE_ID);
                        stored.accept(true);
                    },
                    failure -> {
                        log.error("Announcement of type {} not stored", announce.getType(), failure);
                        announce.deleteMe();
                        inFlight.end(AGGREGATE_ID);
                        stored.accept(false);
                    });
        });
    }

    /**
     * Removes announcement by id
     * @param id
     */
    public boolean deleteAnnouncement(int id) {
        WorldPartition.assertOwner();
        final IAnnouncement announce = announcements.remove(id);
        if (announce == null) {
            return false;
        }

        announce.deleteMe();
        return true;
    }

    /**
     * @param id
     * @return {@link IAnnouncement} by id
     */
    public IAnnouncement getAnnounce(int id) {
        WorldPartition.assertOwner();
        return announcements.get(id);
    }

    public List<IAnnouncement> getAllAnnouncements() {
        WorldPartition.assertOwner();
        return List.copyOf(announcements.values());
    }

    // TODO: callers receive the bean through their constructor (#41).
    public static AnnouncementsTable getInstance() {
        WorldPartition.assertOwner();
        final AnnouncementsTable current = instance;
        if (current == null) {
            throw new IllegalStateException("AnnouncementsTable is used before the Spring context created it.");
        }
        return current;
    }
}
