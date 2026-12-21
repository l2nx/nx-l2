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
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.announce.Announcement;
import app.l2nx.highfive.mechanics.announce.AnnouncementType;
import app.l2nx.highfive.mechanics.announce.AutoAnnouncement;
import app.l2nx.highfive.mechanics.announce.IAnnouncement;
import app.l2nx.highfive.network.protocol.p267.serverpackets.CreatureSay;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.world.AnnouncementRepository;
import app.l2nx.highfive.repository.world.model.AnnouncementRow;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectRBTreeMap;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

/**
 * Loads announcements from database.
 * @author UnAfraid
 */
@Slf4j
@Component
@SingleWriter
public class AnnouncementsTable {
    private static AnnouncementsTable instance;

    private final Int2ObjectMap<IAnnouncement> announcements = new Int2ObjectRBTreeMap<>();

    private final AnnouncementRepository announcementRepository;

    public AnnouncementsTable(AnnouncementRepository announcementRepository) {
        this.announcementRepository = announcementRepository;
        instance = this;
    }

    public void load() {
        WorldPartition.assertOwner();
        announcements.clear();
        try {
            for (AnnouncementRow row : announcementRepository.findAll()) {
                final Announcement announce;
                switch (row.type()) {
                    case NORMAL:
                    case CRITICAL: {
                        announce = new Announcement(row);
                        break;
                    }
                    case AUTO_NORMAL:
                    case AUTO_CRITICAL: {
                        announce = new AutoAnnouncement(row);
                        break;
                    }
                    default: {
                        continue;
                    }
                }

                announcements.put(announce.getId(), announce);
            }
        } catch (DataAccessException e) {
            log.warn("Failed loading announcements:", e);
        }
    }

    public int insert(AnnouncementRow announcement) {
        WorldPartition.assertOwner();
        return announcementRepository.insert(announcement);
    }

    public void update(AnnouncementRow announcement) {
        WorldPartition.assertOwner();
        announcementRepository.update(announcement);
    }

    public void delete(int id) {
        WorldPartition.assertOwner();
        announcementRepository.delete(id);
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

    /**
     * Adds announcement
     * @param announce
     */
    public void addAnnouncement(IAnnouncement announce) {
        WorldPartition.assertOwner();
        if (announce.storeMe()) {
            announcements.put(announce.getId(), announce);
        }
    }

    /**
     * Removes announcement by id
     * @param id
     * @return {@code true} if announcement exists and was deleted successfully, {@code false} otherwise.
     */
    public boolean deleteAnnouncement(int id) {
        WorldPartition.assertOwner();
        final IAnnouncement announce = announcements.remove(id);
        return (announce != null) && announce.deleteMe();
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
