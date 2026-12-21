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
package app.l2nx.highfive.communitybbs.BB;

import static app.l2nx.highfive.repository.LegacyValues.epochMillisOrZero;

import app.l2nx.highfive.repository.forum.model.PostRow;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.apache.commons.lang3.StringUtils;

/**
 * @author Maktakien
 */
public class Post {

    public static class CPost {
        private PostRow row;

        private CPost(PostRow row) {
            this.row = row;
        }

        public long getPostId() {
            return row.id();
        }

        public long getPostDate() {
            return epochMillisOrZero(row.createdAt());
        }

        public void setPostText(String postText) {
            row = row.toBuilder().content(storedText(postText)).build();
        }

        // Display text: the client shows nothing for a post without text.
        public String getPostText() {
            final String text = clean(row.content());
            return text == null ? "" : text;
        }
    }

    // Oldest first.
    private final List<CPost> post = new ArrayList<>();

    /**
     * @param rows the topic's posts, oldest first
     */
    public Post(Collection<PostRow> rows) {
        rows.forEach(row -> post.add(new CPost(row)));
    }

    public CPost getCPost(int index) {
        return (index >= 0) && (index < post.size()) ? post.get(index) : null;
    }

    public List<PostRow> rows() {
        return post.stream().map(cp -> cp.row).toList();
    }

    /** Drops the posts of a deleted character, whose rows the deletion cascades. */
    public void removeBy(UUID characterId) {
        post.removeIf(cp -> characterId.equals(cp.row.characterId()));
    }

    /** @return the text as it is stored: without tags, {@code null} for none */
    public static String storedText(String text) {
        final String cleaned = clean(text);
        return StringUtils.isBlank(cleaned) ? null : cleaned;
    }

    // A text that could smuggle a bypass is dropped whole.
    private static String clean(String text) {
        if (text == null) {
            return null;
        }

        final String lower = text.toLowerCase();
        if (lower.contains("action") && lower.contains("bypass")) {
            return null;
        }

        return text.replaceAll("<.*?>", "");
    }
}
