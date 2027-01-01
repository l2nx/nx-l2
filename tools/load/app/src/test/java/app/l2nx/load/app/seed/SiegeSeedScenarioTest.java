/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.seed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.load.app.seed.model.SiegeArmy;
import app.l2nx.load.bot.LoadBotView;
import app.l2nx.load.bot.intent.AcceptInvitation;
import app.l2nx.load.bot.intent.AdminCommand;
import app.l2nx.load.bot.intent.AdminTeleport;
import app.l2nx.load.bot.intent.Intent;
import app.l2nx.load.bot.intent.IntentKind;
import app.l2nx.load.bot.intent.Invite;
import app.l2nx.load.bot.intent.Logout;
import app.l2nx.load.bot.model.LoadBotIdentity;
import app.l2nx.load.bot.model.Position;
import app.l2nx.load.bot.model.Union;
import app.l2nx.load.scenario.LoadBehaviour;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class SiegeSeedScenarioTest {
    /** The marshal and five clans of four: three in the alliance that defends, two in the one that attacks. */
    private static final int BOTS = 21;

    private static final int CLAN = 4;

    /** More than the longest seed of so few takes. */
    private static final int STEPS = 500;

    private final SiegeSeedScenario scenario = new SiegeSeedScenario(new SiegeArmy("giran", 5, 10, true, BOTS), "load");
    private final List<Recruit> recruits =
            IntStream.range(0, BOTS).mapToObj(Recruit::new).toList();

    @Nested
    class Seed {
        @Test
        void seed_shouldBringEveryoneIntoTheirClan_andTheClansIntoTheirAlliances() {
            play(BOTS);

            assertThat(scenario.seeded()).isEqualTo(BOTS);
            assertThat(recruits).allMatch(recruit -> recruit.gone);
            assertThat(recruits.subList(1, BOTS))
                    .allSatisfy(soldier -> assertThat(soldier.clanOf).isEqualTo(1 + (soldier.index - 1) / CLAN * CLAN));
            assertThat(leaders()).extracting(leader -> leader.allianceOf).containsExactly(1, 1, 1, 13, 13);
        }

        @Test
        void seed_shouldPutTheAlliancesDownForTheirSides_theOwnerFirst() {
            play(BOTS);

            assertThat(leaders())
                    .extracting(leader -> leader.commands.getLast())
                    .containsExactly(
                            "setcastle giran",
                            "add_defender giran",
                            "add_defender giran",
                            "add_attacker giran",
                            "add_attacker giran");
        }

        @Test
        void seed_shouldGiveTheLeadersOfTheAttack_whatTheirHeadquartersCost() {
            play(BOTS);

            assertThat(recruits.stream()
                            .filter(recruit -> recruit.commands.contains("create_item 2131 300"))
                            .map(recruit -> recruit.index))
                    .containsExactly(13, 17);
        }

        @Test
        void seed_shouldBuffTheSoldiers_andGiveTheirClansTheirSkills() {
            play(BOTS);

            assertThat(recruits.subList(1, BOTS))
                    .allSatisfy(soldier ->
                            assertThat(soldier.commands).contains("setnoble", "add_skill 1405 2", "buff 1323"));
            assertThat(recruits.getFirst().commands).noneMatch(command -> command.startsWith("buff "));
            assertThat(recruits.stream()
                            .filter(recruit -> recruit.commands.contains("give_clan_skills"))
                            .toList())
                    .isEqualTo(leaders());
        }

        @Test
        void seed_shouldLeaveTheMarshalAGameMasterWithoutAClan() {
            play(BOTS);

            assertThat(recruits.getFirst().commands.getLast()).isEqualTo("changelvl loads0 100");
            assertThat(recruits.getFirst().clanOf).isNull();
        }

        @Test
        void seed_shouldAskAgain_whenTheServerDidNotHearTheFirstTime() {
            recruits.forEach(recruit -> recruit.deaf = 1);

            play(BOTS);

            assertThat(scenario.seeded()).isEqualTo(BOTS);
        }

        @Test
        void seed_shouldTeleportAgain_whenATeleportFailed() {
            recruits.forEach(recruit -> recruit.teleportsToFail = 2);

            play(BOTS);

            assertThat(scenario.seeded()).isEqualTo(BOTS);
        }

        @Test
        void seed_shouldNotCountAClan_whenOneOfItNeverCame() {
            play(BOTS - 1);

            assertThat(leaders().getLast().gone).isFalse();
            assertThat(scenario.seeded()).isLessThan(BOTS - 1);
        }
    }

    private List<Recruit> leaders() {
        return recruits.stream().filter(recruit -> recruit.index % CLAN == 1).toList();
    }

    private void play(int bots) {
        for (int step = 0; step < STEPS; step++) {
            for (Recruit recruit : recruits.subList(0, bots)) {
                recruit.step();
            }
        }
    }

    /** One load bot with as much of the server as the seed needs. */
    private final class Recruit {
        private final LoadBotView bot = mock(LoadBotView.class);
        private final SplittableRandom random = new SplittableRandom(1);
        private final List<String> commands = new ArrayList<>();
        private final int index;
        private final LoadBehaviour behaviour;
        private Integer clanOf;
        private Integer allianceOf;
        private Recruit inviter;
        private int deaf;
        private int teleportsToFail;
        private long failedTeleports;
        private boolean gone;

        private Recruit(int index) {
            this.index = index;
            when(bot.identity())
                    .thenReturn(LoadBotIdentity.builder()
                            .index(index)
                            .account("load" + index)
                            .password("secret")
                            .build());
            when(bot.selfObjectId()).thenReturn(objectId());
            when(bot.position()).thenReturn(Position.builder().x(1).y(2).z(3).build());
            behaviour = scenario.behaviour(bot);
        }

        private int objectId() {
            return 1_000 + index;
        }

        private void step() {
            if (gone) {
                return;
            }
            final Intent intent = behaviour.next(bot, random);
            switch (intent) {
                case null -> {}
                case AdminCommand admin -> command(admin.command());
                case AdminTeleport admin -> {
                    if (failedTeleports < teleportsToFail) {
                        failedTeleports++;
                        when(bot.failedIntents(IntentKind.ADMIN_TELEPORT)).thenReturn(failedTeleports);
                    } else {
                        when(bot.position()).thenReturn(admin.destination());
                    }
                }
                case Invite invite -> {
                    final Recruit asked = recruits.get(invite.objectId() - 1_000);
                    if (asked.deaf > 0) {
                        asked.deaf--;
                        return;
                    }
                    asked.inviter = this;
                    when(asked.bot.invitation()).thenReturn(invite.union());
                }
                case AcceptInvitation accepted -> {
                    when(bot.invitation()).thenReturn(null);
                    if (accepted.union() == Union.CLAN) {
                        clanOf = inviter.index;
                        when(bot.inClan()).thenReturn(true);
                    } else {
                        allianceOf = inviter.index;
                        when(bot.waiting(IntentKind.ACCEPT_INVITATION)).thenReturn(false);
                    }
                }
                case Logout _ -> gone = true;
                default -> throw new AssertionError("Unexpected " + intent);
            }
        }

        private void command(String command) {
            commands.add(command);
            final String[] words = command.split(" ");
            if (Arrays.asList(words).subList(0, Math.min(2, words.length)).equals(List.of("pledge", "create"))) {
                clanOf = index;
                when(bot.inClan()).thenReturn(true);
            } else if (command.startsWith("pledge ally ")) {
                allianceOf = index;
            }
        }
    }
}
