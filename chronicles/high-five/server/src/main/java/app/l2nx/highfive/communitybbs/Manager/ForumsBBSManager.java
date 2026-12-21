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
package app.l2nx.highfive.communitybbs.Manager;

import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.InFlightAggregates;
import app.l2nx.engine.core.persistence.aggregate.TemplatePartWriter;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.character.CharacterRowHolder;
import app.l2nx.highfive.communitybbs.BB.Forum;
import app.l2nx.highfive.communitybbs.BB.Post;
import app.l2nx.highfive.communitybbs.BB.Topic;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.forum.ForumRepository;
import app.l2nx.highfive.repository.forum.PostRepository;
import app.l2nx.highfive.repository.forum.TopicRepository;
import app.l2nx.highfive.repository.forum.model.ForumPermission;
import app.l2nx.highfive.repository.forum.model.ForumRow;
import app.l2nx.highfive.repository.forum.model.ForumType;
import app.l2nx.highfive.repository.forum.model.PostRow;
import app.l2nx.highfive.repository.forum.model.TopicRow;
import app.l2nx.highfive.repository.forum.model.TopicType;
import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import lombok.Builder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** The whole board is one in-memory aggregate: no move touches it and nothing contends for it. */
@Slf4j
@Component
public class ForumsBBSManager extends BaseBBSManager implements CharacterRowHolder {
    private static final UUID AGGREGATE_ID = AggregateIds.named(ForumsAggregate.TYPE);

    // Not volatile: the bean exists before the world loop starts, and the loop's inbox hand-off publishes it.
    private static ForumsBBSManager instance;

    private final Map<Integer, Forum> forums = new LinkedHashMap<>();
    private AggregatePart<Integer, ForumRow> forumPart;
    private AggregatePart<Integer, TopicRow> topicPart;
    private AggregatePart<Long, PostRow> postPart;

    private final ForumRepository forumRepository;
    private final TopicRepository topicRepository;
    private final PostRepository postRepository;
    private final JdbcAggregateOperations template;
    private final TransactionTemplate transactions;
    private final BackgroundQueries queries;

    public ForumsBBSManager(
            ForumRepository forumRepository,
            TopicRepository topicRepository,
            PostRepository postRepository,
            JdbcAggregateOperations template,
            TransactionTemplate transactions,
            BackgroundQueries queries) {
        this.forumRepository = forumRepository;
        this.topicRepository = topicRepository;
        this.postRepository = postRepository;
        this.template = template;
        this.transactions = transactions;
        this.queries = queries;
        instance = this;
    }

    public void initRoot() {
        forums.clear();
        final List<ForumRow> storedForums = forumRepository.findAll();
        final List<TopicRow> storedTopics = topicRepository.findAll();
        final List<PostRow> storedPosts = postRepository.findAll();
        storedForums.stream().sorted(Comparator.comparingInt(ForumRow::id)).forEach(this::add);
        final Map<Integer, List<PostRow>> postsByTopic = storedPosts.stream()
                .sorted(Comparator.comparingLong(PostRow::id))
                .collect(Collectors.groupingBy(PostRow::topicId));
        storedTopics.stream()
                .sorted(Comparator.comparingInt(TopicRow::id))
                .forEach(row -> forums.get(row.forumId())
                        .addTopic(new Topic(row, new Post(postsByTopic.getOrDefault(row.id(), List.of())))));

        forumPart = AggregatePart.keyed(
                "forums",
                storedForums,
                this::forumRows,
                ForumRow::id,
                new TemplatePartWriter<>(template),
                forumRepository::findAll);
        topicPart = AggregatePart.keyed(
                "topics",
                storedTopics,
                this::topicRows,
                TopicRow::id,
                new TemplatePartWriter<>(template),
                topicRepository::findAll);
        postPart = AggregatePart.keyed(
                "posts",
                storedPosts,
                this::postRows,
                PostRow::id,
                new TemplatePartWriter<>(template),
                postRepository::findAll);
        WorldPartition.writeBehind()
                .register(new ForumsAggregate(AGGREGATE_ID, List.of(forumPart, topicPart, postPart)));
        log.info("Loaded {} forums.", forums.size());
    }

    private Forum add(ForumRow row) {
        final Forum forum = new Forum(row);
        forums.put(row.id(), forum);
        if (row.parentId() != null) {
            forums.get(row.parentId()).addChild(forum);
        }
        return forum;
    }

    public List<ForumRow> forumRows() {
        return forums.values().stream().map(Forum::row).toList();
    }

    public List<TopicRow> topicRows() {
        return forums.values().stream()
                .flatMap(forum -> forum.getTopics().stream())
                .map(Topic::row)
                .toList();
    }

    public List<PostRow> postRows() {
        return forums.values().stream()
                .flatMap(forum -> forum.getTopics().stream())
                .flatMap(topic -> topic.getPost().rows().stream())
                .toList();
    }

    @Override
    public void parsecmd(String command, Player player) {}

    /**
     * @return the forum by name
     */
    public Forum getForumByName(String name) {
        for (Forum forum : forums.values()) {
            if (name.equals(forum.getName())) {
                return forum;
            }
        }

        return null;
    }

    public Forum getForumByID(int idf) {
        return forums.get(idf);
    }

    /** @param ready on the world loop: the clan's forum, stored first when the clan has none */
    public void clanForum(UUID clanId, Consumer<Forum> ready) {
        final Forum root = getForumByName("ClanRoot");
        owned(
                () -> root.getChildByClan(clanId),
                ForumRow.builder()
                        .parentId(root.getID())
                        .forumType(ForumType.CLAN)
                        .permission(ForumPermission.CLANMEMBERONLY)
                        .clanId(clanId)
                        .build(),
                ready);
    }

    /** @param ready on the world loop: the account's memo forum, stored first when the account has none */
    public void memoForum(UUID accountId, Consumer<Forum> ready) {
        final Forum root = getForumByName("MemoRoot");
        owned(
                () -> root.getChildByAccount(accountId),
                ForumRow.builder()
                        .parentId(root.getID())
                        .forumType(ForumType.MEMO)
                        .permission(ForumPermission.OWNERONLY)
                        .accountId(accountId)
                        .build(),
                ready);
    }

    /**
     * The id comes from the database, so the forum enters memory once its row is inserted; a request queued behind
     * the insert then finds it instead of inserting a second row for the same owner.
     */
    private void owned(Supplier<Forum> existing, ForumRow row, Consumer<Forum> ready) {
        final Forum held = existing.get();
        if (held != null) {
            ready.accept(held);
            return;
        }

        final InFlightAggregates inFlight = WorldPartition.inFlightAggregates();
        inFlight.whenIdle(AGGREGATE_ID, () -> {
            final Forum stored = existing.get();
            if (stored != null) {
                ready.accept(stored);
                return;
            }
            inFlight.tryBegin(AGGREGATE_ID);
            queries.run(
                    () -> template.insert(row),
                    WorldPartition::offer,
                    inserted -> {
                        forumPart.committedElsewhere(Map.of(inserted.id(), inserted), List.of());
                        final Forum forum = add(inserted);
                        inFlight.end(AGGREGATE_ID);
                        ready.accept(forum);
                    },
                    failure -> {
                        log.error("Forum {} not stored", row, failure);
                        inFlight.end(AGGREGATE_ID);
                    });
        });
    }

    /**
     * Both ids come from the database, so the topic enters memory once both rows are inserted.
     *
     * @param stored on the world loop, once the forum shows the topic
     */
    public void createTopic(Forum forum, String title, UUID authorId, String content, Instant now, Runnable stored) {
        final TopicRow topic = TopicRow.builder()
                .forumId(forum.getID())
                .characterId(authorId)
                .title(title)
                .topicType(TopicType.MEMO)
                .createdAt(now)
                .build();
        final PostRow post = PostRow.builder()
                .characterId(authorId)
                .content(Post.storedText(content))
                .createdAt(now)
                .build();
        final InFlightAggregates inFlight = WorldPartition.inFlightAggregates();
        inFlight.whenIdle(AGGREGATE_ID, () -> {
            inFlight.tryBegin(AGGREGATE_ID);
            queries.run(
                    () -> transactions.execute(status -> {
                        final TopicRow insertedTopic = template.insert(topic);
                        return new StoredTopic(
                                insertedTopic,
                                template.insert(post.toBuilder()
                                        .topicId(insertedTopic.id())
                                        .build()));
                    }),
                    WorldPartition::offer,
                    inserted -> {
                        topicPart.committedElsewhere(Map.of(inserted.topic().id(), inserted.topic()), List.of());
                        postPart.committedElsewhere(Map.of(inserted.post().id(), inserted.post()), List.of());
                        forum.addTopic(new Topic(inserted.topic(), new Post(List.of(inserted.post()))));
                        inFlight.end(AGGREGATE_ID);
                        stored.run();
                    },
                    failure -> {
                        log.error("Topic {} of forum {} not stored", title, forum.getID(), failure);
                        inFlight.end(AGGREGATE_ID);
                    });
        });
    }

    /**
     * The database cascades the clan's deletion to its forum; memory follows so no save writes a dropped row.
     */
    public void releaseClan(UUID clanId) {
        forums.values().stream()
                .filter(forum -> clanId.equals(forum.row().clanId()))
                .toList()
                .forEach(this::remove);
    }

    /**
     * The database cascades a character's deletion to its mail forum, topics and posts; memory follows so no save
     * updates a dropped row.
     */
    @Override
    public void forgetCharacter(int handle) {
        IdManager.getInstance().findId(handle).ifPresent(characterId -> {
            forums.values().stream()
                    .filter(forum -> characterId.equals(forum.row().characterId()))
                    .toList()
                    .forEach(this::remove);
            for (Forum forum : forums.values()) {
                forum.getTopics()
                        .removeIf(topic -> characterId.equals(topic.row().characterId()));
                forum.getTopics().forEach(topic -> topic.getPost().removeBy(characterId));
            }
        });
    }

    private void remove(Forum forum) {
        forums.remove(forum.getID());
        forums.get(forum.row().parentId()).removeChild(forum);
    }

    @Override
    public void parsewrite(String ar1, String ar2, String ar3, String ar4, String ar5, Player player) {}

    // TODO: callers receive the bean through their constructor (#41).
    public static ForumsBBSManager getInstance() {
        final ForumsBBSManager current = instance;
        if (current == null) {
            throw new IllegalStateException("ForumsBBSManager is used before the Spring context created it.");
        }
        return current;
    }

    @Builder(toBuilder = true)
    private record StoredTopic(TopicRow topic, PostRow post) {}
}
