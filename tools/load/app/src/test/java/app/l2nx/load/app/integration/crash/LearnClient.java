/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.SkillLevel;
import io.netty.buffer.ByteBuf;
import io.netty.channel.EventLoop;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.concurrent.TimeUnit;

/**
 * Learns skills of its class and of its clan, again and again, and has one order of its clan reinforced: nothing else
 * changes its SP, its books and the reputation of its clan.
 */
final class LearnClient extends TownClient {
    static final String NAME = "crashlearn";
    /** In Gludio, within reach of {@link #TRAINER} and {@link #CLAN_MASTER}. */
    static final String PLACE = "x = -13635, y = 123042, z = -3103";

    static final List<Integer> ORDERS_OF_KNIGHTS = List.of(1001, 1002, 2001, 2002);

    private static final int TRAINER = 30326;
    private static final int CLAN_MASTER = 30288;
    private static final int CLASS_KIND = 0;
    private static final int CLAN_KIND = 2;

    private static final int LEARN = 0x7C;
    private static final int SKILL_LIST = 0x5F;
    private static final int OFFERS = 0x90;
    private static final int LEARNED = 0x94;
    private static final int SYSTEM_MESSAGE = 0x62;
    /** The answer to a skill no trainer offers now. */
    private static final int CANNOT_LEARN = 276;

    private static final int EXTENDED = 0xFE;
    private static final int CLAN_SKILLS = 0x3A;

    private static final int PAUSE_MS = 200;
    /** The clan has 64 levels to learn, and they have to last for all rounds. */
    private static final int MOST_CLAN_LESSONS = 15;

    private static final long PATIENCE_NANOS = TimeUnit.SECONDS.toNanos(10);
    private final SplittableRandom random;
    private final SkillPrices ofTheClass;
    private final int order;
    private final List<Lesson> lessons = new ArrayList<>();
    /** What it asks for although it has it. */
    private final Deque<PaidSkill> paid = new ArrayDeque<>();

    private Map<Integer, Integer> skills = Map.of();
    private Map<Integer, Integer> clanSkills = Map.of();
    private List<SkillLevel> offers;
    private Step step = Step.OPEN;
    private SkillLevel asked;
    private boolean ofClan;
    private boolean learned;
    private boolean refused;
    private boolean learns;
    private ClanLesson clanLesson = ClanLesson.AT_WILL;
    private int longestPauseMs;
    private long askedAt;

    LearnClient(EventLoop loop, SplittableRandom random, SkillPrices ofTheClass) {
        super(loop, NAME, null, 0);
        this.random = random;
        this.ofTheClass = ofTheClass;
        order = ORDERS_OF_KNIGHTS.get(random.nextInt(ORDERS_OF_KNIGHTS.size()));
    }

    /**
     * Called on the event loop.
     *
     * @param paid what the server must refuse to teach once more
     * @param longestPause between two lessons afterwards; {@code null} when it learns nothing
     */
    void play(List<PaidSkill> paid, Duration longestPause) {
        this.paid.addAll(paid);
        learns = longestPause != null;
        longestPauseMs = learns ? (int) longestPause.toMillis() : 0;
        turnLater(this::turn, PAUSE_MS);
    }

    /** Called on the event loop. */
    void stopLearning() {
        learns = false;
    }

    /** Called on the event loop: no lesson is one for the clan until {@link #learnForTheClan}. */
    void holdBackForTheClan() {
        clanLesson = ClanLesson.HELD_BACK;
    }

    /** Called on the event loop: the next lesson is one for the clan, whatever has been learned. */
    void learnForTheClan() {
        clanLesson = ClanLesson.WANTED;
    }

    /** Called on the event loop: whether it was told so since {@link #learnForTheClan}. */
    boolean hasLearnedForTheClan() {
        return clanLesson == ClanLesson.AT_WILL;
    }

    /** Called on the event loop. */
    boolean isRefusedWhatItHas() {
        return paid.isEmpty();
    }

    /** Called on the event loop; what the client was told it has learned. */
    List<Lesson> lessons() {
        return List.copyOf(lessons);
    }

    /** Called on the event loop; the level by skill, with the skills of the clan. */
    Map<Integer, Integer> skills() {
        return skills;
    }

    /** Called on the event loop; the level by skill. */
    Map<Integer, Integer> clanSkills() {
        return clanSkills;
    }

    private void turn() {
        if (stopped().isDone() || (paid.isEmpty() && !learns)) {
            return;
        }
        int pauseMs = PAUSE_MS;
        switch (step) {
            case OPEN -> {
                ofClan = paid.isEmpty() ? isNextOfClan() : paid.getFirst().ofClan();
                if (paid.isEmpty() && clanLesson == ClanLesson.WANTED) {
                    clanLesson = ClanLesson.ASKED;
                }
                offers = null;
                askedAt = System.nanoTime();
                open();
                step = Step.CHOOSE;
            }
            case CHOOSE -> {
                if (offers == null) {
                    assertPatience("a list of skills");
                } else if (paid.isEmpty()) {
                    ask(chosen());
                    step = Step.LEARN;
                } else {
                    ask(paid.getFirst().skill());
                    step = Step.REFUSED;
                }
            }
            case REFUSED -> {
                if (learned) {
                    throw new IllegalStateException(NAME + " was taught once more what it has: " + asked);
                }
                if (refused) {
                    paid.removeFirst();
                    step = Step.OPEN;
                } else {
                    assertPatience("a refusal of the skill " + asked + ", which it has");
                }
            }
            case LEARN -> {
                if (learned) {
                    lessons.add(new Lesson(asked, ofClan, System.nanoTime()));
                    if (clanLesson == ClanLesson.ASKED) {
                        clanLesson = ClanLesson.AT_WILL;
                    }
                    if (ofClan) {
                        reinforceTheOrder();
                    }
                    step = Step.OPEN;
                    pauseMs = random.nextInt(longestPauseMs / 5, longestPauseMs);
                } else {
                    assertPatience("the skill " + asked + (ofClan ? " of the clan" : ""));
                }
            }
        }
        turnLater(this::turn, pauseMs);
    }

    /** The first one is of its class. */
    private boolean isNextOfClan() {
        return switch (clanLesson) {
            case HELD_BACK -> false;
            case WANTED -> true;
            case ASKED, AT_WILL -> !lessons.isEmpty() && clanLessons() < MOST_CLAN_LESSONS && random.nextInt(3) == 0;
        };
    }

    private void open() {
        final int npc = ofClan ? CLAN_MASTER : TRAINER;
        // The first click selects the NPC, the second one talks to it.
        clickNpc(npc);
        clickNpc(npc);
        if (ofClan) {
            followScript("Script ClanMaster");
            follow(npc, "learn_clan_skills");
        } else {
            follow(npc, "SkillList");
        }
    }

    /**
     * By the pages, as the server follows only a link it has shown. Pressed twice, and again after each lesson for the clan:
     * only the first press of all may cost something.
     */
    private void reinforceTheOrder() {
        clickNpc(CLAN_MASTER);
        clickNpc(CLAN_MASTER);
        followScript("Script ClanMaster");
        followScript("Script ClanMaster 9000-14.htm");
        followScript("Script ClanMaster 9000-14g.htm");
        followScript("Script ClanMaster 9000-14%c.htm".formatted("hijk".charAt(ORDERS_OF_KNIGHTS.indexOf(order))));
        followScript("Script ClanMaster reinforce " + order);
        followScript("Script ClanMaster reinforce " + order);
    }

    private void ask(SkillLevel skill) {
        asked = skill;
        learned = false;
        refused = false;
        askedAt = System.nanoTime();
        write(out -> out.writeByte(LEARN)
                .writeIntLE(skill.skillId())
                .writeIntLE(skill.level())
                .writeIntLE(ofClan ? CLAN_KIND : CLASS_KIND));
    }

    /** Only the first one is for a book: the class has four, and each client of a run needs one. */
    private SkillLevel chosen() {
        final List<SkillLevel> wanted = offers.stream()
                .filter(offer -> ofTheClass.costsItems(offer) == lessons.isEmpty())
                .toList();
        final List<SkillLevel> choice = wanted.isEmpty() ? offers : wanted;
        return choice.get(random.nextInt(choice.size()));
    }

    private long clanLessons() {
        return lessons.stream().filter(Lesson::ofClan).count();
    }

    private void assertPatience(String awaited) {
        if (System.nanoTime() - askedAt > PATIENCE_NANOS) {
            throw new IllegalStateException(NAME + " did not get " + awaited + " after " + lessons.size() + " lessons");
        }
    }

    @Override
    protected void received(int opcode, ByteBuf body) {
        final ByteBuf own = body.slice();
        super.received(opcode, body);
        switch (opcode) {
            case SKILL_LIST -> {
                final Map<Integer, Integer> listed = new HashMap<>();
                for (int left = own.readIntLE(); left > 0; left--) {
                    own.skipBytes(Integer.BYTES); // passive
                    final int level = own.readIntLE();
                    listed.put(own.readIntLE(), level);
                    own.skipBytes(2 * Byte.BYTES); // disabled, may be enchanted
                }
                skills = Map.copyOf(listed);
            }
            case OFFERS -> {
                own.skipBytes(Integer.BYTES); // the kind
                final List<SkillLevel> listed = new ArrayList<>();
                for (int left = own.readIntLE(); left > 0; left--) {
                    listed.add(new SkillLevel(own.readIntLE(), own.readIntLE()));
                    own.skipBytes(3 * Integer.BYTES); // highest level, points, condition
                }
                offers = List.copyOf(listed);
            }
            case LEARNED -> learned = true;
            case SYSTEM_MESSAGE -> refused |= own.readIntLE() == CANNOT_LEARN;
            case EXTENDED -> {
                if (own.readUnsignedShortLE() == CLAN_SKILLS) {
                    final Map<Integer, Integer> listed = new HashMap<>();
                    final int count = own.readIntLE();
                    own.skipBytes(Integer.BYTES); // squad skills, which this clan has none of
                    for (int left = count; left > 0; left--) {
                        listed.put(own.readIntLE(), own.readIntLE());
                    }
                    clanSkills = Map.copyOf(listed);
                }
            }
            default -> {}
        }
    }

    /** @param toldAt nanoseconds of {@link System#nanoTime()} */
    record Lesson(SkillLevel skill, boolean ofClan, long toldAt) {}

    record PaidSkill(SkillLevel skill, boolean ofClan) {}

    private enum ClanLesson {
        AT_WILL,
        HELD_BACK,
        WANTED,
        ASKED
    }

    private enum Step {
        OPEN,
        CHOOSE,
        REFUSED,
        LEARN
    }
}
