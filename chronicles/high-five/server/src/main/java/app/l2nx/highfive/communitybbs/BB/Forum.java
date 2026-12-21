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

import app.l2nx.highfive.repository.forum.model.ForumRow;
import app.l2nx.highfive.repository.forum.model.ForumType;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.UUID;

/** In-memory forum with its topics; its row never changes. */
public class Forum {
    private final ForumRow row;
    private final Collection<Forum> children = new LinkedHashSet<>();
    private final Map<Integer, Topic> topic = new LinkedHashMap<>();

    public Forum(ForumRow row) {
        this.row = row;
    }

    public ForumRow row() {
        return row;
    }

    public void addChild(Forum child) {
        children.add(child);
    }

    public void removeChild(Forum child) {
        children.remove(child);
    }

    public int getTopicSize() {
        return topic.size();
    }

    public Topic getTopic(int j) {
        return topic.get(j);
    }

    public Collection<Topic> getTopics() {
        return topic.values();
    }

    public void addTopic(Topic t) {
        topic.put(t.getID(), t);
    }

    /**
     * @return the forum Id
     */
    public int getID() {
        return row.id();
    }

    /**
     * @return the name of a root or normal forum; {@code null} for a forum owned by a clan, character or account
     */
    public String getName() {
        return row.name();
    }

    public ForumType getType() {
        return row.forumType();
    }

    public Forum getChildByClan(UUID clanId) {
        for (Forum forum : children) {
            if ((forum.getType() == ForumType.CLAN) && clanId.equals(forum.row.clanId())) {
                return forum;
            }
        }

        return null;
    }

    public Forum getChildByAccount(UUID accountId) {
        for (Forum forum : children) {
            if (forum.isMemoOf(accountId)) {
                return forum;
            }
        }

        return null;
    }

    public boolean isMemoOf(UUID accountId) {
        return (getType() == ForumType.MEMO) && accountId.equals(row.accountId());
    }

    /**
     * @param id
     */
    public void rmTopicByID(int id) {
        topic.remove(id);
    }
}
