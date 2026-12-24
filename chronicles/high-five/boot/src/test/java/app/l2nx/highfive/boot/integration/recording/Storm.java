/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.inbox.InputItem;
import app.l2nx.engine.core.loop.inbox.InputSource;
import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.instance.Servitor;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.movement.MoveInput;
import app.l2nx.highfive.movement.command.MoveTo;
import app.l2nx.highfive.network.CrowdConnections;
import app.l2nx.highfive.network.Disconnection;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.SceneLoop;
import app.l2nx.highfive.skill.Hits;
import app.l2nx.highfive.taskmanagers.AttackStanceTaskManager;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.concurrent.TimeUnit;
import org.springframework.context.ApplicationContext;
import org.springframework.core.ResolvableType;
import org.springframework.test.util.ReflectionTestUtils;

/** Temporary: a minute of everything at once, to compare how a pass shares its time. */
final class Storm {
    private static final int SECONDS = Integer.parseInt(System.getenv().getOrDefault("STORM_SECONDS", "60"));
    // Without a pause: the next one lands before the hits of this one are done.
    private static final int CURSE_EVERY =
            String.valueOf(System.getenv("PASS_FORM")).endsWith("hits") ? 400 : 8_000;
    private static final int WALK_EVERY = 4_000;
    private static final int LEAVE_AT = 30_000;
    private static final String FORM = String.valueOf(System.getenv("PASS_FORM"));
    private static final boolean ALONE = FORM.endsWith("alone");
    private static final int LEAVERS = ALONE ? 40 : FORM.contains("300") ? 60 : 500;

    private final RecordedFight fight;
    private final CrowdConnections connections;
    private final List<Player> all;
    private final List<Location> places;
    private final Monster boss;
    private final ContextCommandHandler<Player, MoveTo> walking;
    private final Random random = new Random(7);
    private long at;
    private volatile long passBegan;
    private volatile boolean inPass;
    private static final boolean BLOW =
            String.valueOf(System.getenv("PASS_FORM")).startsWith("blow");
    // Not at a full second, when all that ticks by the second does, and not when the debuff of the last blow ends.
    private static final boolean APART = String.valueOf(System.getenv("PASS_FORM")).endsWith("apart");
    // The number of the blow whose pass runs now, 0 in all other passes.
    private volatile int blow;
    private int blows;
    private final java.util.Map<String, Integer> blowStacks = new java.util.concurrent.ConcurrentHashMap<>();
    private final long[] land = new long[4];

    private void sampleBlow(Thread loop) {
        final int number = blow;
        final StackTraceElement[] frames = loop.getStackTrace();
        int from = 0;
        while (from < frames.length && !frames[from].getMethodName().equals("runPhases")) {
            from++;
        }
        if (number == 0 || !inPass || from == frames.length) {
            return;
        }
        final String when = number == 1 ? "first" : "later";
        final StringBuilder way = new StringBuilder(when);
        int named = 0;
        for (int i = from - 1; i >= 0 && named < 14; i--) {
            if (frames[i].getClassName().startsWith("app.l2nx")
                    && !frames[i].getMethodName().startsWith("lambda")) {
                way.append(" > ")
                        .append(frames[i].getClassName().replaceFirst(".*\\.", ""))
                        .append('.')
                        .append(frames[i].getMethodName());
                blowStacks.merge(way.toString(), 1, Integer::sum);
                named++;
            }
        }
        blowStacks.merge(when, 1, Integer::sum);
    }

    private static long[] phases() {
        final long[] nanos = new long[PHASES.length];
        for (int i = 0; i < nanos.length; i++) {
            nanos[i] = (long) SceneLoop.meters
                    .get("l2nx.engine.pass.phase")
                    .tag("phase", PHASES[i])
                    .timer()
                    .totalTime(TimeUnit.NANOSECONDS);
        }
        return nanos;
    }

    private static final String[] PHASES = {"inbox", "deadlines", "systems", "side_effects", "replication", "flush"};

    private static String told(long took, long[] before, long[] after) {
        final StringBuilder text = new StringBuilder(took / 1_000 + " us:");
        for (int i = 0; i < PHASES.length; i++) {
            text.append(' ').append(PHASES[i]).append(' ').append((after[i] - before[i]) / 1_000);
        }
        return text.toString();
    }

    // As a cast does: it chooses when it begins, and hits when it is done.
    private List<app.l2nx.highfive.entity.WorldObject> aimedAt;

    private void aim(Skill curse) {
        final long begun = System.nanoTime();
        aimedAt = curse.getTargetList(boss, false);
        say("aim", aimedAt.size() + " chosen in us " + (System.nanoTime() - begun) / 1_000);
    }

    private void hit(Skill curse) {
        final long hitBefore = MassWork.NANOS[MassWork.Kind.HIT.ordinal()];
        final long begun = System.nanoTime();
        final List<app.l2nx.highfive.entity.WorldObject> targets = BLOW ? new ArrayList<>(aimedAt) : curse.getTargetList(boss, false);
        final long chosen = System.nanoTime();
        Hits.hit(boss, curse, targets);
        final long done = System.nanoTime();
        land[0] = targets.size();
        land[1] = chosen - begun;
        land[2] = done - chosen;
        land[3] = MassWork.NANOS[MassWork.Kind.HIT.ordinal()] - hitBefore;
    }

    private final java.util.Map<String, Integer> exitStacks = new java.util.concurrent.ConcurrentHashMap<>();
    private final java.util.Map<String, Integer> stacks = new java.util.concurrent.ConcurrentHashMap<>();

    /** What the loop does while a pass takes long. */
    private void watch(Thread loop) {
        final Thread watcher = new Thread(
                () -> {
                    while (!Thread.interrupted()) {
                        java.util.concurrent.locks.LockSupport.parkNanos(BLOW ? 200_000 : 500_000);
                        if (blow > 0 && inPass) {
                            sampleBlow(loop);
                        }
                        if (MassWork.exitRuns) {
                            // From the piece outwards to what it calls: where an exit spends its time.
                            final StackTraceElement[] frames = loop.getStackTrace();
                            int from = 0;
                            while (from < frames.length
                                    && !frames[from].getMethodName().equals("runOne")) {
                                from++;
                            }
                            if (from < frames.length) {
                                final StringBuilder way = new StringBuilder();
                                int named = 0;
                                for (int i = from - 1; i >= 0 && named < 9; i--) {
                                    if (frames[i].getClassName().startsWith("app.l2nx")
                                            && !frames[i].getMethodName().startsWith("lambda")
                                            && !frames[i].getMethodName().equals("guarded")) {
                                        way.append(" > ")
                                                .append(frames[i].getClassName().replaceFirst(".*\\.", ""))
                                                .append('.')
                                                .append(frames[i].getMethodName());
                                        exitStacks.merge(way.toString(), 1, Integer::sum);
                                        named++;
                                    }
                                }
                                exitStacks.merge("all", 1, Integer::sum);
                            }
                        }
                        if (inPass && System.nanoTime() - passBegan > 30_000_000) {
                            final StringBuilder text = new StringBuilder();
                            int kept = 0;
                            for (StackTraceElement frame : loop.getStackTrace()) {
                                if (frame.getClassName().startsWith("app.l2nx") && kept++ < 16) {
                                    text.append(' ')
                                            .append(frame.getClassName().replaceFirst(".*\\.", ""))
                                            .append('.')
                                            .append(frame.getMethodName())
                                            .append(':')
                                            .append(frame.getLineNumber());
                                }
                            }
                            stacks.merge("at " + at + text, 1, Integer::sum);
                        }
                    }
                },
                "storm-watch");
        watcher.setDaemon(true);
        watcher.start();
    }

    private final Waits timers = new Waits();
    private final Waits input = new Waits();

    /** How late each came, by the ten seconds it was due in. */
    private static final class Waits {
        private final List<List<Long>> micros = new ArrayList<>();

        void add(long due, long wait) {
            while (micros.size() <= due / 10_000) {
                micros.add(new ArrayList<>());
            }
            micros.get((int) (due / 10_000)).add(wait);
        }

        String all() {
            return of(micros.stream().flatMap(List::stream).toList());
        }

        String parts() {
            final StringBuilder text = new StringBuilder();
            micros.forEach(part -> text.append(" [").append(of(part)).append("]"));
            return text.toString();
        }

        private static String of(List<Long> some) {
            final long[] sorted =
                    some.stream().mapToLong(Long::longValue).sorted().toArray();
            return sorted.length == 0
                    ? "none"
                    : sorted.length + " median " + sorted[sorted.length / 2] + " p99 "
                            + sorted[(int) (sorted.length * 0.99)] + " worst " + sorted[sorted.length - 1];
        }
    }

    /** What a client sends, by the way of a session. */
    private final class Clicks implements InputSource {
        private final Player player;
        private final Location home;
        private final ArrayDeque<long[]> waiting = new ArrayDeque<>();
        private boolean signalled;

        private Clicks(Player player, Location home) {
            this.player = player;
            this.home = home;
        }

        void click(Loop loop) {
            send(loop, 0);
        }

        void send(Loop loop, long press) {
            waiting.add(new long[] {System.nanoTime(), at, press});
            if (trySignal()) {
                loop.signal(this);
            }
        }

        @Override
        public InputItem poll() {
            final long[] sent = waiting.poll();
            return sent == null ? null : sent[2] == 0 ? new Click(this, sent[1]) : new Press(this);
        }

        @Override
        public long nextArrival() {
            return waiting.peek()[0];
        }

        @Override
        public boolean hasInput() {
            return !waiting.isEmpty();
        }

        @Override
        public boolean trySignal() {
            final boolean first = !signalled;
            signalled = true;
            return first;
        }

        @Override
        public void clearSignal() {
            signalled = false;
        }
    }

    /** A skill is pressed, also while the one before it is still cast. */
    private final class Press implements InputItem {
        private final Clicks of;

        private Press(Clicks of) {
            this.of = of;
        }

        @Override
        public Object item() {
            return "press";
        }

        @Override
        public void execute(Loop loop) {
            if (of.player.isOnline()) {
                of.player.vitals().setMp(10_000, 10_000);
                pressed[of.player.useMagic(strike, true, false) ? 0 : 1]++;
            }
        }
    }

    private final Skill strike = SkillData.getInstance().getSkill(1_177, 1);
    private final long[] pressed = new long[2];
    private final List<Long> answered = new ArrayList<>();

    private final class Click implements InputItem {
        private final Clicks of;
        private final long sentAt;

        private Click(Clicks of, long sentAt) {
            this.of = of;
            this.sentAt = sentAt;
        }

        @Override
        public Object item() {
            return MoveTo.class;
        }

        @Override
        public void execute(Loop loop) {
            input.add(sentAt, sinceMicros(sentAt));
            final Player player = of.player;
            if (player.isOnline()) {
                walking.handle(
                        player,
                        new MoveTo(
                                of.home.getX() + random.nextInt(-300, 301),
                                of.home.getY() + random.nextInt(-300, 301),
                                of.home.getZ(),
                                player.getX(),
                                player.getY(),
                                player.getZ(),
                                MoveInput.MOUSE,
                                null));
            }
        }
    }

    @SuppressWarnings("unchecked")
    Storm(
            RecordedFight fight,
            CrowdConnections connections,
            ApplicationContext server,
            List<Player> all,
            List<Location> places,
            Monster boss) {
        this.fight = fight;
        this.connections = connections;
        this.all = all;
        this.places = places;
        this.boss = boss;
        walking = (ContextCommandHandler<Player, MoveTo>)
                server.getBeansOfType(ContextCommandHandler.class).values().stream()
                        .filter(handler -> ResolvableType.forClass(handler.getClass())
                                        .as(ContextCommandHandler.class)
                                        .resolveGeneric(1)
                                == MoveTo.class)
                        .findFirst()
                        .orElseThrow();
    }

    private long sinceMicros(long moment) {
        return (at - moment) * 1_000 + (System.nanoTime() - passBegan) / 1_000;
    }

    private static double sum(String kind) {
        return SceneLoop.meters
                .get("l2nx.engine.pass.items")
                .tag("kind", kind)
                .summary()
                .totalAmount();
    }

    private static double inboxMillis() {
        return SceneLoop.meters
                .get("l2nx.engine.pass.phase")
                .tag("phase", "inbox")
                .timer()
                .totalTime(TimeUnit.MILLISECONDS);
    }

    void play() {
        final Loop loop = fight.loop();
        final Skill curse = SkillData.getInstance().getSkill(4_109, 1);
        ReflectionTestUtils.setField(curse, "abnormalTime", APART ? 6 : Math.max(1, CURSE_EVERY / 1_000));
        final List<Clicks> walkers = new ArrayList<>();
        final List<Clicks> casters = new ArrayList<>();
        ReflectionTestUtils.setField(strike, "hitTime", 600);
        ReflectionTestUtils.setField(strike, "reuseDelay", 200);
        ReflectionTestUtils.setField(strike, "castRange", 1_500);
        fight.live();
        fight.act(() -> {
            for (int i = 0; i < all.size(); i++) {
                final Player player = all.get(i);
                if (i % 2 == 0) {
                    walkers.add(new Clicks(player, places.get(i)));
                } else if (System.getenv("PASS_FORM").startsWith("cast")) {
                    player.setTarget(boss);
                    casters.add(new Clicks(player, places.get(i)));
                } else {
                    player.setRunning();
                    player.getAI().setIntentionAttack(boss);
                    // Of those who strike every fifth.
                    if (i % 10 == 1) {
                        final Servitor servitor =
                                new Servitor(NpcData.getInstance().getTemplate(14_111), player);
                        servitor.setLifeTime(3_600_000);
                        servitor.setLifeTimeRemaining(3_600_000);
                        servitor.setInvul(true);
                        player.setPet(servitor);
                        servitor.spawnMe(player.getX() + 20, player.getY(), player.getZ());
                        servitor.getAI().setIntentionAttack(boss);
                    }
                }
            }
            loop.scheduleAtFixedRate(AttackStanceTaskManager.getInstance()::run, 1_000, 1_000, TimeUnit.MILLISECONDS);
        });
        // They run to the boss first.
        for (int i = 0; i < 100; i++) {
            fight.skip(Duration.ofMillis(50));
            connections.drain();
        }
        fight.act(() -> {
            for (int probe = 0; probe < SECONDS * 50; probe++) {
                final long due = probe * 20L + 20;
                loop.schedule(() -> timers.add(due, sinceMicros(due)), due, TimeUnit.MILLISECONDS);
            }
        });
        final long[] fighting = new long[3];
        fight.act(() -> all.forEach(player -> {
            fighting[0] += player.isAttackingNow() ? 1 : 0;
            fighting[1] += player.isMoving() ? 1 : 0;
            fighting[2] += player.hasSummon() && player.getSummon().isAttackingNow() ? 1 : 0;
        }));
        say(
                System.getenv("PASS_FORM"),
                "after the run to the boss: strike " + fighting[0] + ", walk " + fighting[1]
                        + ", servitors that strike " + fighting[2]);
        watch(Thread.currentThread());
        MassWork.ALL_WAITS.forEach(List::clear);
        Arrays.fill(MassWork.DONE, 0);
        Arrays.fill(MassWork.NANOS, 0);
        Arrays.fill(MassWork.TAILS, 0);
        MassWork.EACH_TAIL.clear();
        exitStacks.clear();
        Arrays.fill(MassWork.WAITED, 0);
        final ThreadMXBean threads = ManagementFactory.getThreadMXBean();
        final double timersBefore = sum("timer");
        final double inputBefore = sum("input");
        final List<long[]> passes = new ArrayList<>();
        final long[] worstInbox = new long[3];
        long took = 0;
        int asleep = 0;
        long nextCurse = APART ? 1_370 : 1_000;
        long gone = 0;
        long half = 0;
        final List<Player> leavers = List.copyOf(all.subList(all.size() - LEAVERS, all.size()));
        long nextTold = 5_000;
        int caster = 0;
        final List<long[]> messageTimes = new ArrayList<>();
        boolean left = false;
        int walker = 0;
        long aimed = 0;
        int alone = 0;
        long worstAfter = 0;
        long blownAt = 0;
        String worstTold = "";
        final List<Long> quiet = new ArrayList<>();
        while (at < SECONDS * 1_000L) {
            final long step = Math.max(1, (took + 999_999) / 1_000_000);
            at += step;
            while (walker < walkers.size() * (at / (double) WALK_EVERY)) {
                walkers.get(walker++ % walkers.size()).click(loop);
            }
            // Each presses about three times a second.
            while (!casters.isEmpty() && caster < casters.size() * (at / 333.0)) {
                casters.get(caster++ % casters.size()).send(loop, 1);
            }
            final boolean told = !BLOW && at >= nextTold;
            if (told) {
                // As when a siege begins.
                nextTold += 1_000;
                loop.execute(() -> app.l2nx.highfive.replication.RelationUpdates.changed(all));
            }
            if (BLOW && at >= nextCurse - 600 && aimed < nextCurse) {
                aimed = nextCurse;
                loop.execute(() -> loop.schedule(() -> aim(curse), 0, TimeUnit.MILLISECONDS));
            }
            if (at >= nextCurse) {
                nextCurse += CURSE_EVERY;
                // By a timer, as a cast ends.
                loop.execute(() -> loop.schedule(() -> hit(curse), 0, TimeUnit.MILLISECONDS));
                blow = ++blows;
                worstAfter = 0;
                blownAt = at;
            }
            if (ALONE && alone < LEAVERS && at >= 10_000 + alone * 400L) {
                final Player one = all.get(all.size() - 1 - alone++);
                loop.execute(() -> MassWork.leaveGame(MassWork.Kind.PLAYER, () -> Disconnection.of(one.getClient(), one).storeAndDelete()));
            }
            if (!BLOW && !ALONE && !left && at >= LEAVE_AT) {
                left = true;
                loop.execute(() -> {
                    for (int i = 0; i < LEAVERS; i++) {
                        final Player one = all.get(all.size() - 1 - i);
                        if (i % 2 == 0) {
                            Disconnection.throwOut(one);
                        } else {
                            // Back to its characters, as RestartHandler: the answer comes after the last list.
                            MassWork.leaveGame(MassWork.Kind.PLAYER, () -> {
                                final app.l2nx.highfive.entity.ClientView view = one.clientView();
                                Disconnection.of(one.getClient(), one).storeAndDelete();
                                view.whenLeft(() -> answered.add(at - LEAVE_AT));
                            });
                        }
                    }
                });
            }
            final long[] phasesBefore = phases();
            final long piecesBefore = MassWork.DONE[MassWork.Kind.HIT.ordinal()];
            final double messages = sum("message");
            final double inbox = inboxMillis();
            final double inputs = sum("input");
            final long cpu = threads.getCurrentThreadCpuTime();
            passBegan = System.nanoTime();
            inPass = true;
            fight.skip(Duration.ofMillis(step));
            inPass = false;
            took = System.nanoTime() - passBegan;
            if (BLOW) {
                final long[] phasesAfter = phases();
                final long pieces = MassWork.DONE[MassWork.Kind.HIT.ordinal()] - piecesBefore;
                if (blow > 0) {
                    say(
                            "blow " + blow,
                            told(took, phasesBefore, phasesAfter) + " | struck " + land[0] + ", us to choose them "
                                    + land[1] / 1_000 + ", to put them into the queue " + (land[2] - land[3]) / 1_000
                                    + ", pieces at once us " + land[3] / 1_000 + ", pieces of the pass " + pieces);
                    blow = 0;
                } else if (blows > 0 && at - blownAt < 2_000) {
                    if (took > worstAfter) {
                        worstAfter = took;
                        worstTold = "at +" + (at - blownAt) + " " + told(took, phasesBefore, phasesAfter)
                                + " | pieces of the pass " + pieces;
                    }
                } else {
                    if (worstAfter > 0) {
                        say("blow " + blows + " worst after it", worstTold);
                        worstAfter = 0;
                    }
                    quiet.add(took / 1_000);
                }
            }
            messageTimes.add(new long[] {loop.messagesNanos / 1_000, at, told ? 1 : 0});
            final long onCpu = threads.getCurrentThreadCpuTime() - cpu;
            if (took > 20_000_000 && onCpu < took / 2) {
                asleep++;
                took = onCpu;
            } else {
                passes.add(new long[] {took / 1_000, at});
            }
            if (sum("input") == inputs && inboxMillis() - inbox > worstInbox[0] / 1_000.0) {
                worstInbox[0] = (long) ((inboxMillis() - inbox) * 1_000);
                worstInbox[1] = (long) (sum("message") - messages);
                worstInbox[2] = at;
            }
            connections.drain();
            if (left && gone == 0) {
                final long still = online(leavers);
                if (still <= LEAVERS / 2 && half == 0) {
                    half = at - LEAVE_AT;
                }
                if (still == 0) {
                    gone = at - LEAVE_AT;
                }
            }
        }
        stacks.entrySet().stream()
                .sorted(java.util.Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(40)
                .forEach(entry -> say("stack " + entry.getValue(), entry.getKey()));
        for (String when : List.of("first", "later")) {
            final int all = blowStacks.getOrDefault(when, 1);
            blowStacks.entrySet().stream()
                    .filter(entry -> entry.getKey().startsWith(when) && entry.getValue() * 100 >= all * 3)
                    .sorted(java.util.Map.Entry.comparingByKey())
                    .limit(90)
                    .forEach(entry -> say("samples " + all + " " + entry.getValue() * 100 / all + "%", entry.getKey()));
        }
        if (!quiet.isEmpty()) {
            quiet.sort(null);
            say(
                    "blow",
                    "all other passes " + quiet.size() + ", us median " + quiet.get(quiet.size() / 2) + " p99 "
                            + quiet.get((int) (quiet.size() * 0.99)) + " worst " + quiet.getLast());
        }
        passes.sort((a, b) -> Long.compare(b[0], a[0]));
        final String form = System.getenv("PASS_FORM");
        say(
                form,
                "passes " + passes.size() + ", over 20 ms " + over(passes, 20) + ", over 30 ms " + over(passes, 30)
                        + ", over 40 ms " + over(passes, 40) + ", over 50 ms " + over(passes, 50) + ", asleep " + asleep
                        + ", busy ms "
                        + passes.stream().mapToLong(pass -> pass[0]).sum() / 1_000 + ", longest "
                        + passes.stream()
                                .limit(6)
                                .map(pass -> pass[0] + " us at " + pass[1])
                                .toList());
        say(
                form,
                "done: timers " + (long) (sum("timer") - timersBefore) + ", input "
                        + (long) (sum("input") - inputBefore) + ", pieces " + Arrays.toString(MassWork.DONE)
                        + ", their longest wait ms " + Arrays.toString(MassWork.WAITED));
        say(form, "timers late us: " + timers.all() + ", by ten seconds" + timers.parts());
        say(form, "input waits us: " + input.all() + ", by ten seconds" + input.parts());
        messageTimes.sort((a, b) -> Long.compare(b[0], a[0]));
        say(
                form,
                "messages of a pass, the longest: "
                        + messageTimes.stream()
                                .limit(12)
                                .map(one -> one[0] + " us at " + one[1] + (one[2] == 1 ? " told" : ""))
                                .toList()
                        + ", over 1 ms "
                        + messageTimes.stream().filter(one -> one[0] > 1_000).count() + ", messages in all "
                        + (long) sum("message") + ", pressed and taken " + pressed[0] + ", refused " + pressed[1]);
        final long exits = LEAVERS - online(leavers);
        final long player = MassWork.NANOS[MassWork.Kind.PLAYER.ordinal()] / 1_000;
        final long leaving = MassWork.NANOS[MassWork.Kind.LEAVING.ordinal()] / 1_000;
        say(
                form,
                "exits " + exits + ", us of the world for one " + (exits == 0 ? 0 : (player + leaving) / exits)
                        + ", of it the lists left later " + (exits == 0 ? 0 : MassWork.TAILS[1] / 1_000 / exits)
                        + " in " + MassWork.TAILS[0] + " pieces, " + tails() + ", ms by kind: player " + player / 1_000 + ", leaving "
                        + leaving / 1_000 + ", hit " + MassWork.NANOS[MassWork.Kind.HIT.ordinal()] / 1_000_000);
        final int samples = exitStacks.getOrDefault("all", 1);
        exitStacks.entrySet().stream()
                .filter(entry -> entry.getValue() * 100 >= samples * 4)
                .sorted(java.util.Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(45)
                .forEach(entry -> say("exit " + entry.getValue() * 100 / samples + "%", entry.getKey()));
        final long[] answers =
                answered.stream().mapToLong(Long::longValue).sorted().toArray();
        say(
                form,
                "back at their characters " + answers.length
                        + (answers.length == 0
                                ? ""
                                : ", half after ms " + answers[answers.length / 2] + ", the last after "
                                        + answers[answers.length - 1]));
        say(
                form,
                "of those who leave half is gone after ms " + half + ", the last after " + gone
                        + ", still there at the end " + online(leavers));
        for (MassWork.Kind kind : MassWork.Kind.values()) {
            final long[] waits = MassWork.ALL_WAITS.get(kind.ordinal()).stream()
                    .mapToLong(Long::longValue)
                    .sorted()
                    .toArray();
            if (waits.length > 0) {
                say(
                        form,
                        "waits ms of " + kind + ": " + waits.length + " median " + waits[waits.length / 2] + " p90 "
                                + waits[(int) (waits.length * 0.9)] + " worst " + waits[waits.length - 1]);
            }
        }
        say(
                form,
                "messages alone, worst pass: " + worstInbox[0] + " us, " + worstInbox[1] + " messages, at "
                        + worstInbox[2]);
    }

    /** In the world, or still in the lists of others. */
    private long online(List<Player> some) {
        long count = 0;
        for (Player player : some) {
            count += (boolean) ReflectionTestUtils.getField(player, "online")
                            || ReflectionTestUtils.getField(
                                            ReflectionTestUtils.getField(player, "clientView"), "toLeave")
                                    != null
                    ? 1
                    : 0;
        }
        return count;
    }

    private static String tails() {
        final long[] sorted = MassWork.EACH_TAIL.stream().mapToLong(Long::longValue).sorted().toArray();
        return sorted.length == 0 ? "none" : "us median " + sorted[sorted.length / 2] + " p99 " + sorted[(int) (sorted.length * 0.99)] + " worst " + sorted[sorted.length - 1];
    }

    private static long over(List<long[]> passes, int millis) {
        return passes.stream().filter(pass -> pass[0] > millis * 1_000L).count();
    }

    private static void say(String form, String what) {
        System.out.println("SCENE storm | " + form + " | " + what);
    }
}
