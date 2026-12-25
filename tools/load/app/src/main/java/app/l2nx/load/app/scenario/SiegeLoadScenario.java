/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.scenario;

import app.l2nx.load.app.seed.model.CharacterKit;
import app.l2nx.load.app.seed.model.SiegeArmy;
import app.l2nx.load.app.seed.place.SiegePlaces;
import app.l2nx.load.bot.LoadBotView;
import app.l2nx.load.bot.intent.AdminCommand;
import app.l2nx.load.bot.intent.Intent;
import app.l2nx.load.bot.intent.IntentKind;
import app.l2nx.load.bot.intent.UseSkill;
import app.l2nx.load.bot.observation.ObjectSeen;
import app.l2nx.load.scenario.LoadBehaviour;
import app.l2nx.load.scenario.LoadScenario;
import app.l2nx.load.scenario.model.ActionSchedule;
import java.time.Duration;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.random.RandomGenerator;
import java.util.stream.Stream;

/**
 * The siege of a castle. The first load bot begins it; the attackers come from their camp and strike the outer gate, and
 * once it is open both sides meet between the walls. Needs a snapshot seeded for this castle and for as many load bots.
 */
public final class SiegeLoadScenario implements LoadScenario {
    public static final String ID = "load-siege";

    /** Of the leader of an attacking clan, once the siege has begun. */
    private static final int BUILD_HEADQUARTERS = 247;

    private static final Duration WALK_EVERY = Duration.ofSeconds(4);

    private static final Set<IntentKind> REQUIRES = Collections.unmodifiableSet(EnumSet.of(
            IntentKind.ADMIN_COMMAND,
            IntentKind.INVITE,
            IntentKind.ACCEPT_INVITATION,
            IntentKind.ATTACK,
            IntentKind.USE_SKILL,
            IntentKind.USE_ITEM,
            IntentKind.RESURRECT_IN_PLACE,
            IntentKind.ACCEPT_RAISE,
            IntentKind.REVIVE_AT_RESTART_POINT,
            IntentKind.MOVE_TO));

    private final SiegeArmy army;
    private final int fightPercent;
    private final int walkPercent;
    private final Duration gatesStand;
    private final Duration measuredInsideWithin;
    private final String accountPrefix;
    private volatile boolean gateFallen;
    private volatile boolean gatesOpen;

    /**
     * @param army {@code null} when no castle is set
     * @param fightPercent of the soldiers so many fight and {@code walkPercent} walk about, the others stand
     * @param gatesStand the marshal opens the gates after so long, if no blow has broken the outer one before
     * @param measuredInsideWithin the measured window begins with the first blow at an enemy, at the latest so long after the
     *     warm-up; {@code null}: with the end of the warm-up, so the fight for the gate is measured too
     */
    public SiegeLoadScenario(
            SiegeArmy army,
            int fightPercent,
            int walkPercent,
            Duration gatesStand,
            Duration measuredInsideWithin,
            String accountPrefix) {
        this.army = army;
        this.fightPercent = fightPercent;
        this.walkPercent = walkPercent;
        this.gatesStand = gatesStand;
        this.measuredInsideWithin = measuredInsideWithin;
        this.accountPrefix = accountPrefix;
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public Set<IntentKind> requires() {
        if (army == null) {
            throw new IllegalArgumentException(ID + " needs l2nx.load.siege.castle, the one of its snapshot");
        }
        return REQUIRES;
    }

    /** Without a siege nobody is an enemy, so no blow lands. */
    @Override
    public Set<IntentKind> mustSucceed() {
        return Set.of(IntentKind.ATTACK, IntentKind.MOVE_TO);
    }

    /** A hit or a cast on its way refuses a walk. */
    @Override
    public double minWalkShare() {
        return 0.7;
    }

    @Override
    public Duration opensWithin() {
        return measuredInsideWithin;
    }

    @Override
    public boolean opensWindow(LoadBotView bot, IntentKind answered, int target) {
        final ObjectSeen struck = answered == IntentKind.ATTACK ? bot.visibleObject(target) : null;
        return struck != null && isEnemy(bot.identity().index(), struck);
    }

    @Override
    public int characterSlot() {
        return SiegeArmy.SLOT;
    }

    @Override
    public LoadBehaviour behaviour(LoadBotView bot) {
        final int index = bot.identity().index();
        if (index == SiegeArmy.MARSHAL) {
            return new Marshal();
        }
        final List<Integer> party = army.partyOf(index);
        final LoadBehaviour march = march(index);
        return new PartyBehaviour(
                party.getFirst() == index ? party.subList(1, party.size()) : List.of(),
                member -> army.characterName(accountPrefix, member),
                army.isBuffed() ? new BlessedBehaviour(march) : march);
    }

    private LoadBehaviour march(int index) {
        final SiegePlaces places = army.places();
        final LoadBehaviour part = part(index, Ground.of(places.inside()));
        final int clan = army.clanOf(index);
        if (army.defends(clan)) {
            return MarchBehaviour.defender(part);
        }
        return MarchBehaviour.attacker(
                List.of(army.among(places.front(), index), places.entrance(), army.among(places.inside(), index)),
                army.leads(index) ? new UseSkill(BUILD_HEADQUARTERS) : null,
                () -> gatesOpen,
                () -> assault(index),
                part);
    }

    private LoadBehaviour assault(int index) {
        if (army.heals(index) || SiegeArmy.placeOf(index) >= fightPercent) {
            return LoadBehaviour.idle();
        }
        final SiegePlaces places = army.places();
        final List<Integer> wings = places.outerGate();
        return new GateBehaviour(
                wings.get(index % wings.size()),
                army.among(places.beforeGate(), index),
                CharacterKit.of(index),
                () -> gateFallen = true);
    }

    private LoadBehaviour part(int index, Ground ground) {
        if (army.heals(index)) {
            return new HealerBehaviour(ground, seen -> isFriend(index, seen));
        }
        final int place = SiegeArmy.placeOf(index);
        if (place < fightPercent) {
            return new BattleBehaviour(
                    ground, CharacterKit.of(index), BattleRates.NORMAL, seen -> isEnemy(index, seen));
        }
        return place < fightPercent + walkPercent ? new WalkBehaviour(ground, WALK_EVERY) : LoadBehaviour.idle();
    }

    private boolean isFriend(int index, ObjectSeen seen) {
        return seen.kind() == ObjectSeen.Kind.CHARACTER
                && seen.loadBot() != null
                && seen.loadBot() != SiegeArmy.MARSHAL
                && !army.areEnemies(index, seen.loadBot());
    }

    private boolean isEnemy(int index, ObjectSeen seen) {
        return seen.kind() == ObjectSeen.Kind.CHARACTER
                && seen.loadBot() != null
                && army.areEnemies(index, seen.loadBot());
    }

    /**
     * Begins the siege, and opens what still stands once the outer gate has fallen or has stood for long enough. Never before
     * the server has put the gates up again for the siege.
     */
    private final class Marshal implements LoadBehaviour {
        private static final ActionSchedule SCHEDULE = ActionSchedule.builder()
                .interval(Duration.ofSeconds(1))
                .jitter(Duration.ZERO)
                .build();

        private static final int BEGINNING = 10;

        private final Iterator<AdminCommand> gates = Stream.concat(
                        Stream.of("startsiege " + army.castle()),
                        army.places().gates().stream().map(gate -> "open " + gate))
                .map(AdminCommand::new)
                .iterator();
        private int second;

        @Override
        public Optional<ActionSchedule> schedule() {
            return Optional.of(SCHEDULE);
        }

        @Override
        public Intent next(LoadBotView bot, RandomGenerator random) {
            second++;
            if (second > 1 && (second <= BEGINNING || !gateFallen && second <= gatesStand.toSeconds())) {
                return null;
            }
            if (gates.hasNext()) {
                return gates.next();
            }
            gatesOpen = true;
            return null;
        }
    }
}
