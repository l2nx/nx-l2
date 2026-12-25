/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.protocol.p267.game;

import app.l2nx.load.bot.intent.AcceptInvitation;
import app.l2nx.load.bot.intent.AcceptRaise;
import app.l2nx.load.bot.intent.AdminCommand;
import app.l2nx.load.bot.intent.AdminTeleport;
import app.l2nx.load.bot.intent.Attack;
import app.l2nx.load.bot.intent.Intent;
import app.l2nx.load.bot.intent.IntentKind;
import app.l2nx.load.bot.intent.Invite;
import app.l2nx.load.bot.intent.InviteToParty;
import app.l2nx.load.bot.intent.MoveTo;
import app.l2nx.load.bot.intent.ResurrectInPlace;
import app.l2nx.load.bot.intent.ReviveAtRestartPoint;
import app.l2nx.load.bot.intent.Say;
import app.l2nx.load.bot.intent.UseItem;
import app.l2nx.load.bot.intent.UseSkill;
import app.l2nx.load.bot.model.LoadBotIdentity;
import app.l2nx.load.bot.model.Position;
import app.l2nx.load.bot.model.Union;
import app.l2nx.load.bot.observation.CastStarted;
import app.l2nx.load.bot.observation.ClanShown;
import app.l2nx.load.bot.observation.Died;
import app.l2nx.load.bot.observation.DoorSeen;
import app.l2nx.load.bot.observation.Invited;
import app.l2nx.load.bot.observation.ObjectGone;
import app.l2nx.load.bot.observation.ObjectMoved;
import app.l2nx.load.bot.observation.ObjectSeen;
import app.l2nx.load.bot.observation.PartyClosed;
import app.l2nx.load.bot.observation.PartyMemberLeft;
import app.l2nx.load.bot.observation.PartyMemberShown;
import app.l2nx.load.bot.observation.RaiseOffered;
import app.l2nx.load.bot.observation.Revived;
import app.l2nx.load.bot.observation.RunSpeedChanged;
import app.l2nx.load.bot.observation.StatusChanged;
import app.l2nx.load.bot.observation.WeightPenaltyShown;
import app.l2nx.load.protocol.SessionListener;
import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.game.p267.ChatChannel;
import app.l2nx.protocol.game.p267.clientpackets.CAction;
import app.l2nx.protocol.game.p267.clientpackets.CAppearing;
import app.l2nx.protocol.game.p267.clientpackets.CMagicSkillUse;
import app.l2nx.protocol.game.p267.clientpackets.CMoveToLocation;
import app.l2nx.protocol.game.p267.clientpackets.CRestartPoint;
import app.l2nx.protocol.game.p267.clientpackets.CSay2;
import app.l2nx.protocol.game.p267.clientpackets.CSysCmd2;
import app.l2nx.protocol.game.p267.clientpackets.CValidatePosition;
import app.l2nx.protocol.game.p267.serverpackets.GameServerOpcode;
import app.l2nx.protocol.game.p267.serverpackets.SAttack;
import app.l2nx.protocol.game.p267.serverpackets.SDeleteObject;
import app.l2nx.protocol.game.p267.serverpackets.SDie;
import app.l2nx.protocol.game.p267.serverpackets.SMagicSkillUse;
import app.l2nx.protocol.game.p267.serverpackets.SMoveToLocation;
import app.l2nx.protocol.game.p267.serverpackets.SMoveToPawn;
import app.l2nx.protocol.game.p267.serverpackets.SMyTargetSelected;
import app.l2nx.protocol.game.p267.serverpackets.SRevive;
import app.l2nx.protocol.game.p267.serverpackets.SStatusUpdate;
import app.l2nx.protocol.game.p267.serverpackets.SStopMove;
import app.l2nx.protocol.game.p267.serverpackets.STeleportToLocation;
import app.l2nx.protocol.game.p267.serverpackets.SValidateLocation;
import app.l2nx.protocol.game.p267.serverpackets.head.CharInfoHead;
import app.l2nx.protocol.game.p267.serverpackets.head.NpcInfoHead;
import app.l2nx.protocol.game.p267.serverpackets.head.UserInfoHead;
import io.netty.buffer.ByteBuf;
import io.netty.channel.EventLoop;
import io.netty.util.concurrent.ScheduledFuture;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Iterator;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/**
 * Only the opcodes of {@link #frame} are decoded; broadcasts about other objects are dropped by the object id at their
 * head before any record is built.
 *
 * <p>{@code ActionFailed} names no order: the server sends it after every click and every refusal. It is taken for the refusal of
 * the last order, unless that began with a click or has been answered. So the end of an earlier hit may pass for the refusal of a
 * walk that got no answer, and a refused attack expires as a timeout.
 */
final class GameWorld {
    /** An {@code CAction} inside one flood protector tick of the last is dropped without an answer; a tick is 100 ms. */
    static final Duration CLICK_GAP = Duration.ofMillis(150);

    static final Duration VALIDATE_INTERVAL = Duration.ofSeconds(1);

    private static final int USE_ITEM = 0x19;
    private static final int REQUEST_JOIN_PLEDGE = 0x26;
    private static final int REQUEST_ANSWER_JOIN_PLEDGE = 0x27;
    private static final int REQUEST_JOIN_ALLY = 0x8C;
    private static final int REQUEST_ANSWER_JOIN_ALLY = 0x8D;
    private static final int DLG_ANSWER = 0xC6;
    private static final int REQUEST_JOIN_PARTY = 0x42;
    private static final int REQUEST_ANSWER_JOIN_PARTY = 0x43;
    private static final int ASK_JOIN_PARTY = 0x39;
    private static final int PARTY_SMALL_WINDOW_ALL = 0x4E;
    private static final int PARTY_SMALL_WINDOW_ADD = 0x4F;
    private static final int PARTY_SMALL_WINDOW_DELETE_ALL = 0x50;
    private static final int PARTY_SMALL_WINDOW_DELETE = 0x51;
    private static final int PARTY_SMALL_WINDOW_UPDATE = 0x52;
    private static final int ASK_JOIN_PLEDGE = 0x2C;
    private static final int JOIN_PLEDGE = 0x2D;
    private static final int PLEDGE_SHOW_MEMBER_LIST_ALL = 0x5A;
    private static final int ASK_JOIN_ALLIANCE = 0xBB;
    private static final int CONFIRM_DLG = 0xF3;
    private static final int DOOR_STATUS_UPDATE = 0x4D;
    private static final int STATIC_OBJECT = 0x9F;

    /** Of the static objects; the others are thrones, signs and the like. */
    private static final int DOOR = 1;

    /** The restart point the protocol library has no name for. */
    private static final int SIEGE_HEADQUARTERS = 4;

    /** "Somebody is making an attempt to resurrect you", a question. */
    private static final int RAISE = 1_510;

    /** A question in words of the server. Of a load bot it only asks whether a game master means some of its commands. */
    private static final int IN_WORDS = 1_987;

    /** "You have accepted the alliance". */
    private static final int ALLIANCE_ACCEPTED = 517;

    private static final int ETC_STATUS_UPDATE = 0xF9;
    private static final int NO_TARGET = 0;
    // Destinations the server never echoed stay until this many newer ones pushed them out.
    private static final int MAX_MOVES = 8;

    private final int selfObjectId;
    private final SessionListener listener;
    private final Consumer<Consumer<ByteBuf>> out;
    private final EventLoop loop;
    private final LongSupplier clock;
    private final OwnPosition own;
    /** What the listener knows of {@link #own}: the only place it hears of, so both cannot part. */
    private Position ownTold;

    private final Inventory inventory = new Inventory();
    private final ArrayDeque<Position> moves = new ArrayDeque<>();
    private Position teleport;
    private IntentKind revival = IntentKind.REVIVE_AT_RESTART_POINT;
    private int hp;
    private int mp;
    private double runSpeed;
    private int selectedTarget;
    private int clickingTarget;
    /** To be used on the target once it is selected; {@code null} when the click is an attack. */
    private UseSkill skillOnTarget;

    /** The last order, while an {@code ActionFailed} would be its refusal; {@code null} for none. */
    private IntentKind refusable;

    private int raiseQuestion;
    private ScheduledFuture<?> secondClick;
    private ScheduledFuture<?> validation;

    GameWorld(
            int selfObjectId,
            Position start,
            int hp,
            int mp,
            double runSpeed,
            SessionListener listener,
            Consumer<Consumer<ByteBuf>> out,
            EventLoop loop,
            LongSupplier clock) {
        this.selfObjectId = selfObjectId;
        this.hp = hp;
        this.mp = mp;
        this.runSpeed = runSpeed;
        this.listener = listener;
        this.out = out;
        this.loop = loop;
        this.clock = clock;
        own = new OwnPosition(start, runSpeed);
        ownTold = start;
    }

    void startValidating() {
        final long interval = VALIDATE_INTERVAL.toNanos();
        validation = loop.scheduleAtFixedRate(this::validatePosition, interval, interval, TimeUnit.NANOSECONDS);
    }

    void stop() {
        if (validation != null) {
            validation.cancel(false);
            validation = null;
        }
        cancelClick();
    }

    /** @return {@code false} when the intent is none of the world's */
    boolean send(Intent intent) {
        switch (intent) {
            case MoveTo move -> moveTo(move.destination());
            case Say say ->
                out.accept(CSay2.builder()
                        .text(say.text())
                        .channelCode(ChatChannel.GENERAL.code())
                        .build()::encode);
            case Attack attack -> attack(attack.targetObjectId());
            case UseSkill skill -> useSkill(skill);
            case ReviveAtRestartPoint restart ->
                revive(
                        IntentKind.REVIVE_AT_RESTART_POINT,
                        switch (restart.point()) {
                            case TOWN -> CRestartPoint.TO_RESTART_POINT;
                            case HEADQUARTERS -> SIEGE_HEADQUARTERS;
                        });
            case AcceptRaise _ -> {
                revival = IntentKind.ACCEPT_RAISE;
                agree(RAISE, raiseQuestion);
            }
            case ResurrectInPlace _ -> revive(IntentKind.RESURRECT_IN_PLACE, CRestartPoint.IN_PLACE);
            case UseItem use -> useItem(use.itemTemplateId());
            case Invite invite -> invite(invite);
            case InviteToParty invite -> {
                // Zero: whoever picks a drop up keeps it.
                out.accept(frame -> {
                    frame.writeByte(REQUEST_JOIN_PARTY);
                    writeString(frame, invite.name());
                    frame.writeIntLE(0);
                });
                listener.acknowledged(IntentKind.INVITE);
            }
            case AcceptInvitation accepted -> accept(accepted.union());
            case AdminCommand admin -> {
                out.accept(new CSysCmd2(admin.command())::encode);
                listener.acknowledged(IntentKind.ADMIN_COMMAND);
            }
            case AdminTeleport admin -> {
                final Position destination = admin.destination();
                teleport = destination;
                out.accept(
                        new CSysCmd2("move_to " + destination.x() + " " + destination.y() + " " + destination.z())
                                ::encode);
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    void frame(GameServerOpcode opcode, ByteBuf body) {
        switch (opcode) {
            case USER_INFO -> {
                final UserInfoHead head = UserInfoHead.read(body);
                own.sync(position(head.x(), head.y(), head.z()), clock.getAsLong());
                if (head.runSpeed() != runSpeed) {
                    runSpeed = head.runSpeed();
                    own.runSpeed(runSpeed, clock.getAsLong());
                    listener.observed(new RunSpeedChanged(runSpeed));
                }
                ownMoved();
            }
            case CHAR_INFO -> seen(CharInfoHead.read(body));
            case NPC_INFO -> seen(NpcInfoHead.read(body));
            case DELETE_OBJECT -> gone(SDeleteObject.read(body).objectId());
            case MOVE_TO_LOCATION -> moved(SMoveToLocation.read(body));
            case MOVE_TO_PAWN -> approaching(SMoveToPawn.read(body));
            case STOP_MOVE -> stopped(SStopMove.read(body));
            case VALIDATE_LOCATION -> corrected(SValidateLocation.read(body));
            case TELEPORT_TO_LOCATION -> teleported(STeleportToLocation.read(body));
            case ATTACK -> {
                if (concernsSelf(body)) {
                    attacked(SAttack.read(body));
                }
            }
            case MAGIC_SKILL_USE -> {
                if (concernsSelf(body)) {
                    cast(SMagicSkillUse.read(body));
                }
            }
            case SAY2 -> {
                if (concernsSelf(body)) {
                    listener.acknowledged(IntentKind.SAY);
                }
            }
            case DIE -> died(SDie.read(body).objectId());
            case REVIVE -> revived(SRevive.read(body).objectId());
            case STATUS_UPDATE -> {
                if (concernsSelf(body)) {
                    status(SStatusUpdate.read(body));
                }
            }
            case SYSTEM_MSG -> {
                if (body.readIntLE() == ALLIANCE_ACCEPTED) {
                    listener.acknowledged(IntentKind.ACCEPT_INVITATION, Union.ALLIANCE);
                }
            }
            case ACTION_FAIL -> refused();
            case MY_TARGET_SELECTED ->
                targetSelected(SMyTargetSelected.read(body).objectId());
            default -> {}
        }
    }

    /** The frames the protocol library has no opcode for. */
    void otherFrame(int opcode, ByteBuf body) {
        switch (opcode) {
            case Inventory.ITEM_LIST -> inventory.list(body);
            case Inventory.INVENTORY_UPDATE ->
                inventory.update(body).forEach(template -> {
                    answered(IntentKind.USE_ITEM);
                    listener.acknowledged(IntentKind.USE_ITEM, template);
                });
            // The charges come first.
            case ETC_STATUS_UPDATE ->
                listener.observed(
                        new WeightPenaltyShown(body.skipBytes(Integer.BYTES).readIntLE()));
            case CONFIRM_DLG -> asked(body);
            case STATIC_OBJECT -> staticObject(body);
            case DOOR_STATUS_UPDATE -> doorChanged(body);
            case ASK_JOIN_PARTY -> listener.observed(new Invited(Union.PARTY));
            case PARTY_SMALL_WINDOW_ALL -> partyShown(body);
            case PARTY_SMALL_WINDOW_ADD -> {
                // The leader and how drops are shared.
                body.skipBytes(2 * Integer.BYTES);
                partyMember(body);
            }
            case PARTY_SMALL_WINDOW_UPDATE -> partyMember(body);
            case PARTY_SMALL_WINDOW_DELETE -> listener.observed(new PartyMemberLeft(body.readIntLE()));
            case PARTY_SMALL_WINDOW_DELETE_ALL -> listener.observed(new PartyClosed());
            case ASK_JOIN_PLEDGE -> listener.observed(new Invited(Union.CLAN));
            case ASK_JOIN_ALLIANCE -> listener.observed(new Invited(Union.ALLIANCE));
            case JOIN_PLEDGE -> listener.acknowledged(IntentKind.ACCEPT_INVITATION, Union.CLAN);
            case PLEDGE_SHOW_MEMBER_LIST_ALL -> listener.observed(new ClanShown());
            default -> {}
        }
    }

    private void refused() {
        if (refusable != null) {
            listener.refused(refusable);
            refusable = null;
        }
    }

    private void answered(IntentKind kind) {
        if (refusable == kind) {
            refusable = null;
        }
    }

    private void staticObject(ByteBuf body) {
        final int id = body.readIntLE();
        final int objectId = body.readIntLE();
        if (body.readIntLE() == DOOR) {
            // Whether it can be selected, and its mesh.
            body.skipBytes(2 * Integer.BYTES);
            final boolean closed = body.readIntLE() != 0;
            // Whether it is an enemy's.
            body.skipBytes(Integer.BYTES);
            listener.observed(new DoorSeen(id, objectId, closed && body.readIntLE() > 0));
        }
    }

    private void doorChanged(ByteBuf body) {
        final int objectId = body.readIntLE();
        final boolean closed = body.readIntLE() != 0;
        // How damaged it is, and whether it is an enemy's.
        body.skipBytes(2 * Integer.BYTES);
        final int id = body.readIntLE();
        listener.observed(new DoorSeen(id, objectId, closed && body.readIntLE() > 0));
    }

    /** The number of the question comes last, behind parameters of many kinds. */
    private void asked(ByteBuf body) {
        final int text = body.getIntLE(body.readerIndex());
        final int question = body.getIntLE(body.writerIndex() - Integer.BYTES);
        if (text == RAISE) {
            raiseQuestion = question;
            listener.observed(new RaiseOffered());
        } else if (text == IN_WORDS) {
            agree(text, question);
        }
    }

    private void agree(int text, int question) {
        out.accept(frame ->
                frame.writeByte(DLG_ANSWER).writeIntLE(text).writeIntLE(1).writeIntLE(question));
    }

    private void partyShown(ByteBuf body) {
        // The leader and how drops are shared.
        body.skipBytes(2 * Integer.BYTES);
        final int members = body.readIntLE();
        for (int i = 0; i < members; i++) {
            partyMember(body);
            // Race and what nobody knows the meaning of, then the summon: a load bot has none.
            body.skipBytes(5 * Integer.BYTES);
        }
        listener.acknowledged(IntentKind.ACCEPT_INVITATION, Union.PARTY);
    }

    private void partyMember(ByteBuf body) {
        final int objectId = body.readIntLE();
        final Integer loadBot = LoadBotIdentity.indexIn(readString(body));
        // CP and its limit.
        body.skipBytes(2 * Integer.BYTES);
        listener.observed(PartyMemberShown.builder()
                .objectId(objectId)
                .loadBot(loadBot)
                .hp(body.readIntLE())
                .maxHp(body.readIntLE())
                .build());
        // MP and its limit, level and class.
        body.skipBytes(4 * Integer.BYTES);
    }

    private static String readString(ByteBuf body) {
        final StringBuilder text = new StringBuilder();
        for (char next = (char) body.readShortLE(); next != 0; next = (char) body.readShortLE()) {
            text.append(next);
        }
        return text.toString();
    }

    private static void writeString(ByteBuf frame, String text) {
        text.chars().forEach(frame::writeShortLE);
        frame.writeShortLE(0);
    }

    private void invite(Invite invite) {
        switch (invite.union()) {
            // Into the main part of the clan.
            case CLAN ->
                out.accept(frame -> frame.writeByte(REQUEST_JOIN_PLEDGE)
                        .writeIntLE(invite.objectId())
                        .writeIntLE(0));
            case ALLIANCE ->
                out.accept(frame -> frame.writeByte(REQUEST_JOIN_ALLY).writeIntLE(invite.objectId()));
            case PARTY -> throw new IllegalArgumentException("A player is invited to a party by name");
        }
        listener.acknowledged(IntentKind.INVITE);
    }

    private void accept(Union union) {
        final int answer = switch (union) {
            case CLAN -> REQUEST_ANSWER_JOIN_PLEDGE;
            case ALLIANCE -> REQUEST_ANSWER_JOIN_ALLY;
            case PARTY -> REQUEST_ANSWER_JOIN_PARTY;
        };
        out.accept(frame -> frame.writeByte(answer).writeIntLE(1));
    }

    private void useItem(int itemTemplateId) {
        final int objectId = inventory.objectId(itemTemplateId);
        if (objectId == Inventory.NO_OBJECT) {
            listener.failed(new IllegalStateException("No item " + itemTemplateId
                    + " in the inventory: does the database" + " have the kit of this scenario?"));
            return;
        }
        refusable = IntentKind.USE_ITEM;
        out.accept(frame -> frame.writeByte(USE_ITEM).writeIntLE(objectId).writeIntLE(0));
    }

    private void moveTo(Position destination) {
        // A second click still due would end the walk.
        cancelClick();
        if (moves.size() == MAX_MOVES) {
            moves.removeFirst();
        }
        moves.addLast(destination);
        final Position origin = own.current(clock.getAsLong());
        refusable = IntentKind.MOVE_TO;
        out.accept(CMoveToLocation.builder()
                .targetX(destination.x())
                .targetY(destination.y())
                .targetZ(destination.z())
                .originX(origin.x())
                .originY(origin.y())
                .originZ(origin.z())
                .movementMode(CMoveToLocation.MOUSE)
                .build()::encode);
    }

    /** A first click selects, a second click on the selected target attacks: {@code NpcClick}, {@code PlayerClick}. */
    private void attack(int target) {
        cancelClick();
        // Also for a target this side takes for selected: the server drops a selection by itself, and then selects
        // again.
        clickingTarget = target;
        click(target);
    }

    /** On somebody else: a click selects, and the skill follows the selection. */
    private void useSkill(UseSkill skill) {
        final Integer target = skill.targetObjectId();
        if (target == null || target == selectedTarget) {
            cast(skill.skillId());
            return;
        }
        cancelClick();
        clickingTarget = target;
        skillOnTarget = skill;
        click(target);
    }

    private void cast(int skillId) {
        refusable = IntentKind.USE_SKILL;
        out.accept(CMagicSkillUse.builder().skillId(skillId).build()::encode);
    }

    private void click(int target) {
        final Position origin = own.current(clock.getAsLong());
        refusable = null;
        out.accept(CAction.builder()
                .objectId(target)
                .originX(origin.x())
                .originY(origin.y())
                .originZ(origin.z())
                .actionId(CAction.LEFT_CLICK)
                .build()::encode);
    }

    private void targetSelected(int target) {
        selectedTarget = target;
        if (target == clickingTarget) {
            clickingTarget = NO_TARGET;
            if (skillOnTarget != null) {
                final int skillId = skillOnTarget.skillId();
                skillOnTarget = null;
                cast(skillId);
                return;
            }
            secondClick = loop.schedule(
                    () -> {
                        secondClick = null;
                        click(target);
                    },
                    CLICK_GAP.toNanos(),
                    TimeUnit.NANOSECONDS);
        }
    }

    private void cancelClick() {
        clickingTarget = NO_TARGET;
        skillOnTarget = null;
        if (secondClick != null) {
            secondClick.cancel(false);
            secondClick = null;
        }
    }

    private void clearTarget() {
        selectedTarget = NO_TARGET;
        cancelClick();
    }

    private void seen(CharInfoHead head) {
        listener.observed(ObjectSeen.builder()
                .objectId(head.objectId())
                .kind(ObjectSeen.Kind.CHARACTER)
                .position(position(head.x(), head.y(), head.z()))
                .loadBot(LoadBotIdentity.indexIn(head.name()))
                .dead(head.dead())
                .build());
    }

    private void seen(NpcInfoHead head) {
        listener.observed(ObjectSeen.builder()
                .objectId(head.objectId())
                .kind(head.attackable() ? ObjectSeen.Kind.MONSTER : ObjectSeen.Kind.NPC)
                .position(position(head.x(), head.y(), head.z()))
                .dead(head.dead())
                .build());
    }

    /** An object out of view stops being the server's target, and a monster comes back under the same object id. */
    private void gone(int objectId) {
        if (objectId == selectedTarget) {
            clearTarget();
            stoppedOnTheWay();
        }
        listener.observed(new ObjectGone(objectId));
    }

    /** How the server walks a character up to its target: no intent waits for it, only the position follows. */
    private void approaching(SMoveToPawn packet) {
        final Position target = position(packet.targetX(), packet.targetY(), packet.targetZ());
        if (packet.objectId() == selfObjectId) {
            final Position from = position(packet.x(), packet.y(), packet.z());
            own.moveTo(from, shortOf(target, from, packet.distance()), clock.getAsLong());
            ownMoved();
        } else {
            objectMoved(packet.objectId(), target);
        }
    }

    private void moved(SMoveToLocation packet) {
        final Position target = position(packet.targetX(), packet.targetY(), packet.targetZ());
        if (packet.objectId() == selfObjectId) {
            own.moveTo(position(packet.originX(), packet.originY(), packet.originZ()), target, clock.getAsLong());
            ownMoved();
            // From the goal to the goal: the walk before is over, which answers no order that waits.
            if (packet.originX() != packet.targetX() || packet.originY() != packet.targetY()) {
                acknowledgeMove(target);
            }
        } else {
            objectMoved(packet.objectId(), target);
        }
    }

    /**
     * The server corrects z by the geodata and, on a route around an obstacle, echoes its first node, so a destination is
     * matched by x and y, and an echo that matches none takes the oldest destination waiting.
     */
    private void acknowledgeMove(Position echoed) {
        answered(IntentKind.MOVE_TO);
        for (Iterator<Position> waiting = moves.iterator(); waiting.hasNext(); ) {
            final Position destination = waiting.next();
            if (destination.x() == echoed.x() && destination.y() == echoed.y()) {
                waiting.remove();
                listener.acknowledged(IntentKind.MOVE_TO, destination);
                return;
            }
        }
        if (moves.pollFirst() != null) {
            listener.acknowledged(IntentKind.MOVE_TO);
        }
    }

    private void stopped(SStopMove packet) {
        final Position position = position(packet.x(), packet.y(), packet.z());
        if (packet.objectId() == selfObjectId) {
            own.stop(position);
            ownMoved();
        } else {
            objectMoved(packet.objectId(), position);
        }
    }

    private void corrected(SValidateLocation packet) {
        final Position position = position(packet.x(), packet.y(), packet.z());
        if (packet.objectId() == selfObjectId) {
            own.sync(position, clock.getAsLong());
            ownMoved();
        } else {
            objectMoved(packet.objectId(), position);
        }
    }

    private void teleported(STeleportToLocation packet) {
        final Position position = position(packet.x(), packet.y(), packet.z());
        if (packet.objectId() != selfObjectId) {
            objectMoved(packet.objectId(), position);
            return;
        }
        // The server keeps the character teleporting, and a dead one dead, until the client appears.
        out.accept(CAppearing.INSTANCE::encode);
        own.stop(position);
        clearTarget();
        ownMoved();
        final Position awaited = teleport;
        if (awaited != null && awaited.x() == position.x() && awaited.y() == position.y()) {
            teleport = null;
            listener.acknowledged(IntentKind.ADMIN_TELEPORT, awaited);
        }
    }

    private void attacked(SAttack packet) {
        final Position position = position(packet.x(), packet.y(), packet.z());
        own.stop(position);
        ownMoved();
        listener.acknowledged(IntentKind.ATTACK, packet.hit().targetObjectId());
    }

    private void cast(SMagicSkillUse packet) {
        own.stop(position(packet.x(), packet.y(), packet.z()));
        ownMoved();
        listener.observed(new CastStarted(Duration.ofMillis(packet.hitTime())));
        answered(IntentKind.USE_SKILL);
        listener.acknowledged(IntentKind.USE_SKILL, packet.skillId());
    }

    private void revive(IntentKind kind, int point) {
        revival = kind;
        refusable = kind;
        out.accept(new CRestartPoint(point)::encode);
    }

    private void died(int objectId) {
        if (objectId == selfObjectId) {
            // Who may not go where it asked to is shown its death again.
            if (refusable == revival) {
                refused();
            }
            refusable = null;
            clearTarget();
            moves.clear();
        } else if (objectId == selectedTarget) {
            stoppedOnTheWay();
        }
        listener.observed(new Died(objectId));
    }

    /** {@link #approaching} reported the place of the target as the load bot's own; it only got part of the way. */
    private void stoppedOnTheWay() {
        ownTold = own.current(clock.getAsLong());
        objectMoved(selfObjectId, ownTold);
    }

    private void revived(int objectId) {
        listener.observed(new Revived(objectId));
        if (objectId == selfObjectId) {
            answered(revival);
            listener.acknowledged(revival);
        }
    }

    private void status(SStatusUpdate packet) {
        boolean changed = false;
        for (SStatusUpdate.Attribute attribute : packet.attributes()) {
            if (attribute.id() == SStatusUpdate.CUR_HP) {
                hp = attribute.value();
                changed = true;
            } else if (attribute.id() == SStatusUpdate.CUR_MP) {
                mp = attribute.value();
                changed = true;
            }
        }
        if (changed) {
            listener.observed(StatusChanged.builder().hp(hp).mp(mp).build());
        }
    }

    private void validatePosition() {
        final Position position = own.current(clock.getAsLong());
        out.accept(CValidatePosition.builder()
                .x(position.x())
                .y(position.y())
                .z(position.z())
                .build()::encode);
        listener.placeReported(position);
    }

    private void ownMoved() {
        final Position goal = own.goal();
        if (!goal.equals(ownTold)) {
            ownTold = goal;
            objectMoved(selfObjectId, goal);
        }
    }

    /** Where a client ends that is sent to a target and told how far from it to stop. Who is nearer stays. */
    private static Position shortOf(Position target, Position from, int distance) {
        final double left = Math.hypot((double) target.x() - from.x(), (double) target.y() - from.y());
        if (left <= distance) {
            return from;
        }
        final double part = (left - distance) / left;
        return Position.builder()
                .x(from.x() + (int) Math.round((target.x() - from.x()) * part))
                .y(from.y() + (int) Math.round((target.y() - from.y()) * part))
                .z(from.z() + (int) Math.round((target.z() - from.z()) * part))
                .build();
    }

    private void objectMoved(int objectId, Position position) {
        listener.observed(
                ObjectMoved.builder().objectId(objectId).position(position).build());
    }

    private boolean concernsSelf(ByteBuf body) {
        return Bodies.parse("object id", body, in -> in.getIntLE(in.readerIndex())) == selfObjectId;
    }

    private static Position position(int x, int y, int z) {
        return Position.builder().x(x).y(y).z(z).build();
    }
}
