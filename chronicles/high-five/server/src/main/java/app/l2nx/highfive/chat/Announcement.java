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
package app.l2nx.highfive.chat;

import app.l2nx.highfive.chat.repository.AnnouncementRow;
import app.l2nx.highfive.mechanics.announce.AnnouncementType;
import app.l2nx.highfive.mechanics.announce.IAnnouncement;
import lombok.Getter;
import lombok.Setter;

/**
 * @author UnAfraid
 */
public class Announcement implements IAnnouncement {

    @Getter
    @Setter
    protected int id;

    @Getter
    @Setter
    private AnnouncementType type;

    @Getter
    @Setter
    private String content;

    @Getter
    @Setter
    private String author;

    public Announcement(AnnouncementType type, String content, String author) {
        this.type = type;
        this.content = content;
        this.author = author;
    }

    public Announcement(AnnouncementRow row) {
        id = row.id();
        type = row.announcementType();
        content = row.content();
        author = row.author();
    }

    public AnnouncementRow toRow() {
        return AnnouncementRow.builder()
                .id(id)
                .announcementType(type)
                .content(content)
                .author(author)
                .build();
    }

    @Override
    public boolean isValid() {
        return true;
    }

    @Override
    public void deleteMe() {}
}
