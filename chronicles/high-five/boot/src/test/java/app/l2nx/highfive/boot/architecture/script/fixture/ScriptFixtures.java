/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.script.fixture;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.mechanics.siege.clanhalls.ClanHallSiege;
import app.l2nx.highfive.mechanics.siege.clanhalls.HallBattle;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.script.CharacterValue;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

public final class ScriptFixtures {
    private ScriptFixtures() {}

    public static final class Allowed implements Script {
        private static final int NPC = 1;

        private int clicks;

        @Override
        public void register(ScriptRegistration on) {
            on.npc(NPC).link("enter", this::enter);
        }

        private void enter(Click click) {
            clicks++;
            if (click.player().getLevel() > clicks) {
                click.open("enter.htm");
            }
        }
    }

    public static final class KeepsStaticState implements Script {
        private static int clicks;

        @Override
        public void register(ScriptRegistration on) {
            on.npc(1).link("enter", _ -> clicks++);
        }
    }

    public static final class KeepsAPlayer implements Script {
        @Override
        public void register(ScriptRegistration on) {}

        public static final class State {
            List<Player> challengers;
        }
    }

    public static final class KeepsAHandle implements Script {
        @Override
        public void register(ScriptRegistration on) {}

        public static final class State {
            int challenger;
        }
    }

    public static final class ReachesTheWorld implements Script {
        @Override
        public void register(ScriptRegistration on) {
            on.npc(1).link("enter", click -> World.removeObject(click.npc()));
        }
    }

    public static final class ReadsTheClock implements Script {
        private long entered;

        @Override
        public void register(ScriptRegistration on) {
            on.npc(1).link("enter", _ -> entered = ClockBridge.gameMillis());
        }
    }

    public static final class KnowsTheNetwork implements Script {
        @Override
        public void register(ScriptRegistration on) {
            on.npc(1).link("enter", click -> close(click.player().getClient()));
        }

        private static void close(GameClient client) {}
    }

    public static final class ChangesAPlayer implements Script {
        @Override
        public void register(ScriptRegistration on) {
            on.npc(1).link("enter", click -> click.player().setTitle("Winner"));
        }
    }

    public static final class ChangesAPlayerByReference implements Script {
        @Override
        public void register(ScriptRegistration on) {
            on.npc(1).link("enter", click -> run(click.player()::broadcastUserInfo));
        }

        private static void run(Runnable action) {
            action.run();
        }
    }

    public static final class TakesTheInventory implements Script {
        @Override
        public void register(ScriptRegistration on) {
            on.npc(1).link("enter", click -> keep(click.player().getInventory()));
        }

        private static void keep(PlayerInventory inventory) {}
    }

    /** The class outside is the script, the change hides in the class inside. */
    public static final class HidesInANestedClass implements Script {
        @Override
        public void register(ScriptRegistration on) {}

        public static final class Helper {
            void change(Player player) {
                player.setTitle("Winner");
            }
        }
    }

    public static class KeepsAFight implements Script {
        private boolean fighting;

        @Override
        public void register(ScriptRegistration on) {
            fighting = !fighting;
        }
    }

    public static class CountsVisitors implements Script {
        private final Map<Integer, Integer> visitors = new HashMap<>();

        @Override
        public void register(ScriptRegistration on) {}

        void came(int playerId) {
            visitors.merge(playerId, 1, Integer::sum);
        }
    }

    public static class HoldsRooms implements Script {
        private final Map<Integer, Room> rooms = Map.of(1, new Room());

        @Override
        public void register(ScriptRegistration on) {}

        void enter(int npcId) {
            rooms.get(npcId).entered++;
        }

        public static final class Room {
            private int entered;
        }
    }

    public static class KeepsARoomForEachNpc implements Script {
        private final ScriptState<Room> rooms = ScriptState.of(Room.class, Room::new);

        @Override
        public void register(ScriptRegistration on) {}

        void enter(WorldObject npc) {
            rooms.of(npc).entered++;
        }

        public static final class Room {
            private int entered;
        }
    }

    public static class HasABattleInEachSiege implements Script {
        private final ClanHallSiege<Battle> siege;

        public HasABattleInEachSiege(ClanHallSiege<Battle> siege) {
            this.siege = siege;
        }

        @Override
        public void register(ScriptRegistration on) {
            on.whenLoaded(siege::load);
        }

        public static final class Battle implements HallBattle {
            private int guardian;

            @Override
            public void begins() {
                guardian = 1;
            }

            @Override
            public void ends() {
                World.findObject(guardian);
            }
        }
    }

    public static class KnowsItsPlaces implements Script {
        private static final Map<Integer, Integer> PLACES = new HashMap<>();

        static {
            PLACES.put(1, 2);
        }

        @Override
        public void register(ScriptRegistration on) {}

        int place(int npcId) {
            return PLACES.get(npcId);
        }
    }

    public static final class NamesItsValue {
        static final CharacterValue VISITS = CharacterValue.named("Fair", "visits");
        static final List<CharacterValue> GIFTS = Stream.of("cake", "card")
                .map(gift -> CharacterValue.named("Fair", gift))
                .toList();
    }

    public static final class MakesUpANameAsItGoes {
        long visits(Player player, String event) {
            return CharacterValue.named("Fair", event).of(player);
        }
    }
}
