/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.scenario;

import app.l2nx.load.bot.LoadBotView;
import app.l2nx.load.bot.intent.AcceptInvitation;
import app.l2nx.load.bot.intent.Intent;
import app.l2nx.load.bot.intent.InviteToParty;
import app.l2nx.load.bot.model.Union;
import app.l2nx.load.bot.observation.PartyMemberShown;
import app.l2nx.load.scenario.LoadBehaviour;
import app.l2nx.load.scenario.model.ActionSchedule;
import java.util.List;
import java.util.Optional;
import java.util.function.IntFunction;
import java.util.random.RandomGenerator;

/** Keeps a party together, whatever else its members do: the leader invites who is missing, and the others accept. */
final class PartyBehaviour implements LoadBehaviour {
    private static final double INVITE_EVERY = 2;

    private final List<Integer> others;
    private final IntFunction<String> name;
    private final LoadBehaviour part;
    private final ActionSchedule schedule;
    private double waited;
    private int asked;
    private boolean invited;

    /**
     * @param others whom the load bot invites, by index; empty for one that does not lead
     * @param part one with a schedule
     */
    PartyBehaviour(List<Integer> others, IntFunction<String> name, LoadBehaviour part) {
        this.others = others;
        this.name = name;
        this.part = part;
        schedule = part.schedule().orElseThrow();
    }

    @Override
    public Optional<ActionSchedule> schedule() {
        return Optional.of(schedule);
    }

    @Override
    public Intent next(LoadBotView bot, RandomGenerator random) {
        if (bot.invitation() == Union.PARTY) {
            return new AcceptInvitation(Union.PARTY);
        }
        waited += schedule.interval().toMillis() / 1_000.0;
        // Never twice in a row: one who takes a step every few seconds would do nothing else.
        if (!invited && waited >= INVITE_EVERY && bot.party().size() < others.size()) {
            waited = 0;
            invited = true;
            return new InviteToParty(name.apply(nextMissing(bot)));
        }
        invited = false;
        return part.next(bot, random);
    }

    /** In turn, since one who is not in the game yet must not keep the others waiting. */
    private int nextMissing(LoadBotView bot) {
        int member;
        do {
            member = others.get(asked++ % others.size());
        } while (isIn(bot, member));
        return member;
    }

    private static boolean isIn(LoadBotView bot, Integer member) {
        for (PartyMemberShown shown : bot.party()) {
            if (member.equals(shown.loadBot())) {
                return true;
            }
        }
        return false;
    }
}
