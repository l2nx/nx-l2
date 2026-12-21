/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.communitybbs.BB;

import static app.l2nx.highfive.repository.LegacyValues.epochMillisOrZero;

import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.repository.forum.model.TopicRow;

public class Topic {
    private final TopicRow row;
    private final Post post;

    public Topic(TopicRow row, Post post) {
        this.row = row;
        this.post = post;
    }

    public TopicRow row() {
        return row;
    }

    /**
     * @return the topic Id
     */
    public int getID() {
        return row.id();
    }

    public int getForumID() {
        return row.forumId();
    }

    public String getName() {
        return row.title();
    }

    public long getDate() {
        return epochMillisOrZero(row.createdAt());
    }

    public String getOwnerName() {
        return CharInfoTable.getInstance().getNameById(IdManager.getInstance().handleOf(row.characterId()));
    }

    public Post getPost() {
        return post;
    }
}
