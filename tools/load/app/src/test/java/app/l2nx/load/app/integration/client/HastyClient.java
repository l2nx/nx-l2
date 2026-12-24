/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.client;

import app.l2nx.load.bot.intent.CreateCharacter;
import app.l2nx.load.bot.model.LoadBotState;
import app.l2nx.protocol.game.p267.clientpackets.CRestart;
import io.netty.buffer.ByteBuf;
import io.netty.channel.EventLoop;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/** Asks to leave in the moment it enters the world, before the request to enter or right behind it. */
public final class HastyClient extends GameClient {
    public static final Consumer<ByteBuf> BACK_TO_THE_CHARACTERS = CRestart.INSTANCE::encode;
    public static final Consumer<ByteBuf> OUT_OF_THE_GAME = out -> out.writeByte(0x00);

    /** What the server answers, in its order. */
    public enum Answer {
        IN_THE_WORLD,
        REFUSED,
        CANCELLED,
        ACCEPTED
    }

    private static final int USER_INFO = 0x32;
    private static final int RESTART_RESPONSE = 0x71;
    private static final int ACTION_FAILED = 0x1F;

    private final Consumer<ByteBuf> request;
    private final boolean beforeTheEntry;
    private final List<Answer> answers = new CopyOnWriteArrayList<>();
    private volatile boolean asked;

    public HastyClient(EventLoop loop, String name, Consumer<ByteBuf> request, boolean beforeTheEntry) {
        super(loop, name, name, CreateCharacter.builder().name(name).build(), 0);
        this.request = request;
        this.beforeTheEntry = beforeTheEntry;
    }

    public List<Answer> answers() {
        return List.copyOf(answers);
    }

    @Override
    public void stateChanged(LoadBotState state) {
        if (state != LoadBotState.ENTERING) {
            super.stateChanged(state);
            return;
        }
        asked = true;
        if (beforeTheEntry) {
            write(request);
        }
        super.stateChanged(state);
        if (!beforeTheEntry) {
            write(request);
        }
    }

    @Override
    protected void received(int opcode, ByteBuf body) {
        super.received(opcode, body.slice());
        if (!asked) {
            return;
        }
        switch (opcode) {
            case USER_INFO -> answers.add(Answer.IN_THE_WORLD);
            case ACTION_FAILED -> answers.add(Answer.CANCELLED);
            case RESTART_RESPONSE -> answers.add(body.readIntLE() == 0 ? Answer.REFUSED : Answer.ACCEPTED);
            default -> {}
        }
    }
}
