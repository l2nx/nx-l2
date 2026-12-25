/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.RETURNS_MOCKS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.boot.ServerExit;
import app.l2nx.boot.ServerExitCode;
import app.l2nx.boot.integration.BootSmokeTest;
import app.l2nx.database.PostgresDatabase;
import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.timer.TimeBase;
import app.l2nx.engine.core.partition.PartitionRuntime;
import app.l2nx.engine.core.session.SessionFactory;
import app.l2nx.engine.core.session.command.Command;
import app.l2nx.engine.core.session.command.CommandDispatcher;
import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.highfive.GameServer;
import app.l2nx.highfive.OpenGamePort;
import app.l2nx.highfive.Shutdown;
import app.l2nx.highfive.WorldLoader;
import app.l2nx.highfive.WorldShutdown;
import app.l2nx.highfive.admin.ValueDeed;
import app.l2nx.highfive.autoplay.AutoPlayChoices;
import app.l2nx.highfive.autoplay.AutoPlayers;
import app.l2nx.highfive.autoshot.AutoShots;
import app.l2nx.highfive.boot.architecture.time.FileReadRules;
import app.l2nx.highfive.boot.integration.recording.CastRefusals;
import app.l2nx.highfive.boot.integration.recording.DamageCases;
import app.l2nx.highfive.boot.integration.recording.DoorCases;
import app.l2nx.highfive.boot.integration.recording.FightScenes;
import app.l2nx.highfive.boot.integration.recording.FightSpeeds;
import app.l2nx.highfive.boot.integration.recording.Ground;
import app.l2nx.highfive.boot.integration.recording.KarmaDeath;
import app.l2nx.highfive.boot.integration.recording.RecordedFight;
import app.l2nx.highfive.boot.integration.recording.RelationScenes;
import app.l2nx.highfive.boot.integration.recording.VoyageScenes;
import app.l2nx.highfive.boot.integration.recording.VoyageSpeeds;
import app.l2nx.highfive.boot.integration.recording.WornScenes;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.character.CharacterLoader;
import app.l2nx.highfive.character.ExperienceSwitch;
import app.l2nx.highfive.character.OfflinePlays;
import app.l2nx.highfive.character.PlayTimes;
import app.l2nx.highfive.character.StoredCharacter;
import app.l2nx.highfive.character.command.EndMovie;
import app.l2nx.highfive.character.view.OwnStateShown;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Whispers;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.GameTime;
import app.l2nx.highfive.combat.Damage;
import app.l2nx.highfive.combat.DeathPenalty;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.combat.LostExp;
import app.l2nx.highfive.combat.RestartPoint;
import app.l2nx.highfive.combat.RestartPoints;
import app.l2nx.highfive.combat.Resurrections;
import app.l2nx.highfive.combat.Unkillable;
import app.l2nx.highfive.combat.view.StatusIconsShown;
import app.l2nx.highfive.config.ConfigLoader;
import app.l2nx.highfive.config.FeatureConfig;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.GeoSettings;
import app.l2nx.highfive.config.GrandBossConfig;
import app.l2nx.highfive.config.NpcConfig;
import app.l2nx.highfive.config.OlympiadConfig;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.config.custom.AutoPlayConfig;
import app.l2nx.highfive.config.custom.OfflinePlayConfig;
import app.l2nx.highfive.data.holders.AccessRight;
import app.l2nx.highfive.data.holders.GrandBossSpawn;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.AdminData;
import app.l2nx.highfive.data.xml.BuyListData;
import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.data.xml.FenceData;
import app.l2nx.highfive.data.xml.GrandBossData;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.MapRegionData;
import app.l2nx.highfive.data.xml.MultisellData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.data.xml.OptionData;
import app.l2nx.highfive.data.xml.PetDataTable;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.data.xml.SpawnData;
import app.l2nx.highfive.data.xml.TeleporterData;
import app.l2nx.highfive.data.xml.TransformData;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.Parting;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.GameMasterStates;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.PlayerWorldEntry;
import app.l2nx.highfive.entity.actor.RankChanges;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.enums.creature.FenceState;
import app.l2nx.highfive.entity.actor.enums.creature.InstanceType;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.enums.player.TeleportWhereType;
import app.l2nx.highfive.entity.actor.instance.ControlTower;
import app.l2nx.highfive.entity.actor.instance.Defender;
import app.l2nx.highfive.entity.actor.instance.DungeonGatekeeper;
import app.l2nx.highfive.entity.actor.instance.EffectPoint;
import app.l2nx.highfive.entity.actor.instance.Fence;
import app.l2nx.highfive.entity.actor.instance.Folk;
import app.l2nx.highfive.entity.actor.instance.GrandBoss;
import app.l2nx.highfive.entity.actor.instance.Merchant;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.actor.instance.RaidBoss;
import app.l2nx.highfive.entity.actor.instance.Servitor;
import app.l2nx.highfive.entity.actor.instance.SiegeFlag;
import app.l2nx.highfive.entity.actor.instance.TamedBeast;
import app.l2nx.highfive.entity.actor.instance.Trainer;
import app.l2nx.highfive.entity.actor.instance.Trap;
import app.l2nx.highfive.entity.actor.stat.StatChanges;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.actor.transform.Transformations;
import app.l2nx.highfive.entity.actor.view.PlayerLooks;
import app.l2nx.highfive.entity.actor.view.PlayerProgress;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.auction.ItemAuction;
import app.l2nx.highfive.entity.item.auction.ItemAuctionInstance;
import app.l2nx.highfive.entity.item.auction.ItemAuctionState;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.enums.ShotType;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.LiveItems;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.entity.teleporter.TeleportHolder;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.entity.zone.type.BossZone;
import app.l2nx.highfive.entity.zone.type.CastleZone;
import app.l2nx.highfive.entity.zone.type.ClanHallZone;
import app.l2nx.highfive.entity.zone.type.FortZone;
import app.l2nx.highfive.entity.zone.type.JailZone;
import app.l2nx.highfive.entity.zone.type.NoRestartZone;
import app.l2nx.highfive.entity.zone.type.ResidenceZone;
import app.l2nx.highfive.entity.zone.type.SiegableHallZone;
import app.l2nx.highfive.entity.zone.type.SiegeZone;
import app.l2nx.highfive.faction.FactionSides;
import app.l2nx.highfive.fishing.Angling;
import app.l2nx.highfive.gracia.GraciaSeed;
import app.l2nx.highfive.gracia.GraciaSeeds;
import app.l2nx.highfive.gracia.SeedOfInfinity;
import app.l2nx.highfive.gracia.SeedState;
import app.l2nx.highfive.handler.ActionClickHandler;
import app.l2nx.highfive.handler.AdminCommandHandler;
import app.l2nx.highfive.handler.BypassHandler;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.html.DialogAction.FollowScriptLink;
import app.l2nx.highfive.html.DialogAction.TalkToScript;
import app.l2nx.highfive.html.DialogLinks;
import app.l2nx.highfive.html.command.FollowLink;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.inventory.command.SwitchAutoShots;
import app.l2nx.highfive.inventory.command.UseItem;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.ItemViews;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.itemauction.command.ShowItemAuction;
import app.l2nx.highfive.login.ListingAttribute;
import app.l2nx.highfive.login.LoginCommand;
import app.l2nx.highfive.login.LoginPort;
import app.l2nx.highfive.login.command.AuthenticationResult;
import app.l2nx.highfive.loot.GroundItems;
import app.l2nx.highfive.loot.Loot;
import app.l2nx.highfive.managers.CHSiegeManager;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.DimensionalRiftManager;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.FortSiegeManager;
import app.l2nx.highfive.managers.GrandBossManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.ItemAuctionManager;
import app.l2nx.highfive.managers.RaidBossPointsManager;
import app.l2nx.highfive.managers.RaidBossSpawnManager;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.managers.SiegeManager;
import app.l2nx.highfive.managers.StoredSiegableHall;
import app.l2nx.highfive.managers.WalkingManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.effects.AbstractEffect;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.ListenerRegisterType;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureDeath;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerExpEarned;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerLogin;
import app.l2nx.highfive.mechanics.events.listeners.AbstractEventListener;
import app.l2nx.highfive.mechanics.events.listeners.ConsumerEventListener;
import app.l2nx.highfive.mechanics.krateisCube.KrateiArena;
import app.l2nx.highfive.mechanics.olympiad.AbstractOlympiadGame;
import app.l2nx.highfive.mechanics.olympiad.Olympiad;
import app.l2nx.highfive.mechanics.olympiad.OlympiadGameManager;
import app.l2nx.highfive.mechanics.olympiad.OlympiadGameNonClassed;
import app.l2nx.highfive.mechanics.olympiad.OlympiadGameTask;
import app.l2nx.highfive.mechanics.olympiad.OlympiadManager;
import app.l2nx.highfive.mechanics.olympiad.Participant;
import app.l2nx.highfive.mechanics.olympiad.Spectators;
import app.l2nx.highfive.mechanics.options.Augmentation;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.QuestTimer;
import app.l2nx.highfive.mechanics.script.State;
import app.l2nx.highfive.mechanics.sevensigns.DimensionalRift;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.CombatFlag;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.siege.InterruptedSiege;
import app.l2nx.highfive.mechanics.siege.Siegable;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.mechanics.siege.SiegeClanType;
import app.l2nx.highfive.mechanics.siege.clanhalls.ClanHallSiege;
import app.l2nx.highfive.mechanics.siege.clanhalls.HallBattle;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegeStatus;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.mechanics.skill.EffectScope;
import app.l2nx.highfive.mechanics.skill.GroundPoint;
import app.l2nx.highfive.mechanics.skill.LearnedSkills;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.SkillOperateType;
import app.l2nx.highfive.mechanics.skill.enums.FlyType;
import app.l2nx.highfive.mechanics.skill.holders.SkillLearn;
import app.l2nx.highfive.mechanics.stats.Formulas;
import app.l2nx.highfive.mechanics.stats.Modifier;
import app.l2nx.highfive.mechanics.stats.Modifier.Op;
import app.l2nx.highfive.mechanics.stats.ModifierTemplate;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.mechanics.undergroundColiseum.UCTeam;
import app.l2nx.highfive.message.view.Movie;
import app.l2nx.highfive.minigame.KrateiCube;
import app.l2nx.highfive.mount.Mounts;
import app.l2nx.highfive.movement.Flights;
import app.l2nx.highfive.movement.MoveInput;
import app.l2nx.highfive.movement.ReportedPlaces;
import app.l2nx.highfive.movement.Seats;
import app.l2nx.highfive.movement.command.MoveTo;
import app.l2nx.highfive.movement.command.ReportPosition;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.LoginWarmUp;
import app.l2nx.highfive.network.UnconnectedClients;
import app.l2nx.highfive.network.gslink.LoginServerLink;
import app.l2nx.highfive.network.protocol.GameProtocolAdapter;
import app.l2nx.highfive.network.protocol.GameProtocolRegistry;
import app.l2nx.highfive.network.protocol.p267.P267Adapter;
import app.l2nx.highfive.network.protocol.p557.P557Adapter;
import app.l2nx.highfive.network.protocol.text.TextFiles;
import app.l2nx.highfive.observer.Observers;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.SceneLoop;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.period.ServerPeriods;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.pvp.Kills;
import app.l2nx.highfive.pvp.PvpFlag;
import app.l2nx.highfive.raidboss.BossStatus;
import app.l2nx.highfive.reload.Reload;
import app.l2nx.highfive.reload.Reloads;
import app.l2nx.highfive.replication.RelationUpdates;
import app.l2nx.highfive.replication.ReplicationLane;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.character.model.CharacterEntity;
import app.l2nx.highfive.repository.character.model.ClanPlace;
import app.l2nx.highfive.repository.character.model.Faction;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import app.l2nx.highfive.script.CharacterValue;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptLoader;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Scripts;
import app.l2nx.highfive.script.ServerValue;
import app.l2nx.highfive.script.ServerValues;
import app.l2nx.highfive.script.model.ScriptValueName;
import app.l2nx.highfive.script.model.ScriptValues;
import app.l2nx.highfive.session.SessionKey;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.shop.Shops;
import app.l2nx.highfive.shop.command.SellToShop;
import app.l2nx.highfive.shop.command.TakeRefund;
import app.l2nx.highfive.shortcut.Shortcut;
import app.l2nx.highfive.shortcut.ShortcutType;
import app.l2nx.highfive.shortcut.Shortcuts;
import app.l2nx.highfive.siege.SiegeSides;
import app.l2nx.highfive.skill.Charges;
import app.l2nx.highfive.skill.ClassSkills;
import app.l2nx.highfive.skill.Hits;
import app.l2nx.highfive.skill.SkillLearning;
import app.l2nx.highfive.skill.SkillSource;
import app.l2nx.highfive.skill.SkillTreeKind;
import app.l2nx.highfive.skill.Skills;
import app.l2nx.highfive.skill.Souls;
import app.l2nx.highfive.skill.command.ShowSkills;
import app.l2nx.highfive.subclass.ClassTransfers;
import app.l2nx.highfive.subclass.Subclasses;
import app.l2nx.highfive.taskmanagers.AttackStanceTaskManager;
import app.l2nx.highfive.taskmanagers.AutoPlayTaskManager;
import app.l2nx.highfive.taskmanagers.DecayTaskManager;
import app.l2nx.highfive.teleport.EntryPlace;
import app.l2nx.highfive.teleport.Observations;
import app.l2nx.highfive.util.StatSet;
import app.l2nx.highfive.vehicle.VehicleKind;
import app.l2nx.highfive.world.combat.CreatureDied;
import app.l2nx.highfive.world.combat.Hostility;
import app.l2nx.highfive.world.combat.Relations;
import app.l2nx.network.config.NetworkProperties;
import app.l2nx.protocol.codec.crypt.GameXorCipher;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.zaxxer.hikari.HikariDataSource;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import java.awt.Rectangle;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.classfile.ClassFile;
import java.lang.classfile.CodeElement;
import java.lang.classfile.CodeModel;
import java.lang.classfile.Instruction;
import java.lang.classfile.instruction.ConstantInstruction;
import java.lang.classfile.instruction.InvokeInstruction;
import java.lang.constant.ClassDesc;
import java.lang.management.ManagementFactory;
import java.lang.reflect.AccessFlag;
import java.lang.reflect.Constructor;
import java.net.Socket;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.DoubleSummaryStatistics;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import javax.management.JMException;
import javax.management.ObjectName;
import javax.sql.DataSource;
import jdk.jfr.Event;
import jdk.jfr.Name;
import jdk.jfr.Recording;
import jdk.jfr.consumer.RecordedClass;
import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordedMethod;
import jdk.jfr.consumer.RecordingFile;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.Appender;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestReporter;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.mockito.stubbing.Stubber;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.availability.AvailabilityChangeEvent;
import org.springframework.boot.availability.AvailabilityState;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.context.event.ApplicationStartedEvent;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationListener;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.Lifecycle;
import org.springframework.context.PayloadApplicationEvent;
import org.springframework.context.SmartLifecycle;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.context.event.EventListener;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The engine keeps static state, so the nested classes share one context and run in a fixed order, the engine stop last. */
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = {
            "l2nx.gslink.secret=high-five-application-test-secret",
            // Port 1 refuses at once, so the GS-link only retries in the background; 9014 may be another session's.
            "spring.grpc.client.channel.login.target=static://127.0.0.1:1",
            // The system picks it: 7777 may be taken by another server on this machine.
            "l2nx.game.client.port=0"
        })
// Imported explicitly: the nested test classes would not detect a configuration nested in the outer one.
@Import(HighFiveApplicationTest.LifecycleOrder.class)
class HighFiveApplicationTest extends BootSmokeTest {
    private static volatile int openPort;

    private static final int GREEN_LURE = 6_519;
    private static final int WIND_WALK = 1_204;
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final byte CHARACTER_SELECTION_INFO = 0x09;
    private static final byte[] XOR_KEY_TAIL = {
        (byte) 0xC8, (byte) 0x27, (byte) 0x93, (byte) 0x01, (byte) 0xA1, (byte) 0x6C, (byte) 0x31, (byte) 0x97
    };

    static {
        storeWorldState();
        FirstEntry.watchClasses();
    }

    @MockitoBean
    ServerExit serverExit;

    @Autowired
    GameServer gameServer;

    @Autowired
    ConfigurableApplicationContext context;

    /** Before every other test: whoever comes first pays for what the start of the server left out. */
    @Nested
    @Order(0)
    class FirstEntry {
        private static final Duration HEAVY = Duration.ofMillis(20);

        private static final Recording CLASSES = new Recording();

        @Autowired
        UnconnectedClients clients;

        // Before the server starts: one class that failed to initialize, and the JVM refuses to watch any of those
        // there are.
        static void watchClasses() {
            try {
                Class.forName(Proof.class.getName(), false, FirstEntry.class.getClassLoader());
            } catch (ClassNotFoundException e) {
                throw new IllegalStateException(e);
            }
            CLASSES.enable("jdk.MethodTrace")
                    .with("filter", "::<clinit>")
                    .withThreshold(HEAVY)
                    .withoutStackTrace();
            CLASSES.start();
        }

        @Test
        void enter_shouldInitializeNoHeavyClass_onAClientOfAnyProtocol(@TempDir Path directory) throws Exception {
            final Path file = directory.resolve("classes.jfr");
            final List<Player> players = StatCalculation.onLoop(() ->
                    clients.ofEachProtocol().stream().map(FirstEntry::playerOf).toList());
            try (CLASSES) {
                final boolean entered = StatCalculation.onLoop(() -> {
                    new Opened().commit();
                    players.forEach(player -> PlayerWorldEntry.enter(player, List.of()));
                    final boolean all = players.stream().allMatch(Player::hasEnteredWorld);
                    players.forEach(Player::leaveWorld);
                    Proof.use();
                    return all;
                });
                assertThat(entered).isTrue();
                CLASSES.dump(file);
            }

            final List<RecordedEvent> events = RecordingFile.readAllEvents(file);
            // By the clock of the recording: the whole entry takes less than 0.1 s, so another clock must not judge it.
            final Optional<Instant> opened = events.stream()
                    .filter(event -> event.getEventType().getName().equals(Opened.NAME))
                    .map(RecordedEvent::getStartTime)
                    .findFirst();
            final List<String> initialized = opened.stream()
                    .flatMap(since -> events.stream()
                            .filter(event -> event.getEventType().getName().equals("jdk.MethodTrace"))
                            .filter(event -> event.getStartTime().isAfter(since)))
                    .filter(event -> event.getThread().getJavaName().equals("l2nx-loop-world"))
                    .map(event ->
                            event.<RecordedMethod>getValue("method").getType().getName())
                    .toList();
            assertThat(initialized)
                    .as(
                            "the watch has seen nothing, not even its own heavy class: %d events, the mark of the entry %s",
                            events.size(), opened)
                    .contains(Proof.class.getName());
            assertThat(initialized)
                    .as("heavy classes the first players had to wait for")
                    .containsExactly(Proof.class.getName());
        }

        private static Player playerOf(GameClient client) {
            final Player player = StatScenario.player("Firstcomer", PlayerClass.DUELIST, 80);
            client.setAccountId(EntityIds.next());
            client.setPlayer(player);
            player.setClient(client);
            player.setOnline(true);
            return player;
        }

        /** The begin of the entry in the recording itself. */
        @Name(Opened.NAME)
        private static final class Opened extends Event {
            static final String NAME = "l2nx.test.Opened";
        }

        /** Heavy on purpose: without it in the recording the test would see nothing. */
        private static final class Proof {
            static {
                final long end = System.nanoTime() + HEAVY.multipliedBy(2).toNanos();
                while (System.nanoTime() < end) {
                    Thread.onSpinWait();
                }
            }

            static void use() {}
        }
    }

    @Nested
    @Order(1)
    class Start {
        private static final int MASTER_YOGI = 32_599;
        private static final Pattern SCRIPT_LINK = Pattern.compile(
                "=\"bypass\\s+(?:-h\\s+)?(?:npc_%objectId%_)?(Script [^\"$]*)\"", Pattern.CASE_INSENSITIVE);

        @Autowired
        GameProtocolRegistry protocolRegistry;

        @Autowired
        Scripts scripts;

        @Test
        void readiness_shouldBeUp_whenStarted() throws Exception {
            final HttpResponse<String> actual = get("/actuator/health/readiness");

            assertThat(actual.statusCode()).isEqualTo(200);
            final JsonNode body = JSON.readTree(actual.body());
            assertThat(body.path("status").asString()).isEqualTo("UP");
            assertThat(body.path("components").path("db").path("status").asString())
                    .isEqualTo("UP");
        }

        /** A thread takes over the priority of the one that makes it. */
        @Test
        void worldLoop_shouldBeTheOnlyThreadThatGoesBeforeTheOthers() {
            assertThat(Thread.getAllStackTraces().keySet())
                    .filteredOn(thread -> thread.getPriority() == Thread.MAX_PRIORITY)
                    .filteredOn(thread -> (thread.getThreadGroup() != null)
                            && !thread.getThreadGroup().getName().equals("system"))
                    .extracting(Thread::getName)
                    // Of the JDK, for a minute after any child process, as those of the containers of a test.
                    .filteredOn(name -> !name.equals("process reaper"))
                    .containsOnly("l2nx-loop-world");
        }

        @Test
        void clientPort_shouldAcceptTcp_whenStarted() throws Exception {
            try (Socket socket = connect(openPort)) {
                assertThat(socket.isConnected()).isTrue();
            }
        }

        @Test
        void clientPort_shouldAnswerTheProtocolVersionWithTheKeyPacket() throws Exception {
            try (Socket socket = connect(openPort)) {
                socket.getOutputStream().write(new byte[] {7, 0, 0x0E, 0x11, 0x01, 0, 0});
                final DataInputStream in = new DataInputStream(socket.getInputStream());
                final int length = in.readUnsignedByte() | (in.readUnsignedByte() << 8);
                final byte[] key = new byte[length - 2];
                in.readFully(key);

                assertThat(key[0]).isEqualTo((byte) 0x2E);
                assertThat(key[1]).as("protocol accepted").isEqualTo((byte) 1);
            }
        }

        /** One made later would read its file while the world runs and waits. */
        @Test
        void start_shouldMakeEverySingletonThatReadsAFile() {
            final JavaClasses game = new ClassFileImporter()
                    .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                    .importPackages("app.l2nx.highfive");

            assertThat(FileReadRules.singletonsReadingAFile(game))
                    .hasSizeGreaterThan(20)
                    .filteredOn(type -> !LifecycleOrder.CLASSES_IN_USE.contains(type))
                    .isEmpty();
        }

        @Test
        void start_shouldLoadTheWorldOnItsLoop_beforeThePortOpens() {
            final List<String> actual = LifecycleOrder.EVENTS.stream()
                    .takeWhile(event -> !event.startsWith("ready"))
                    .toList();

            assertThat(actual)
                    .containsExactly("load on l2nx-loop-world", "world loaded, port closed", "LivenessState CORRECT");
        }

        @Test
        void readiness_shouldAcceptTraffic_afterTheApplicationIsReady() {
            final List<String> actual = LifecycleOrder.EVENTS.stream()
                    .dropWhile(event -> !event.startsWith("ready"))
                    .limit(2)
                    .toList();

            assertThat(actual).containsExactly("ready, port open", "ReadinessState ACCEPTING_TRAFFIC");
        }

        /** Scripts of the new API only: what the old ones answer is known nowhere. */
        @Test
        void everyLinkOfAScript_shouldHaveAHandler() throws Exception {
            final List<FollowScriptLink> links = new ArrayList<>();
            try (Stream<Path> pages = Files.walk(Path.of("data"))) {
                for (Path page : pages.filter(file -> file.toString().matches(".*\\.html?"))
                        .toList()) {
                    SCRIPT_LINK
                            .matcher(Files.readString(page))
                            .results()
                            .map(link -> DialogLinks.parse(link.group(1).trim()))
                            .filter(FollowScriptLink.class::isInstance)
                            .map(FollowScriptLink.class::cast)
                            .forEach(links::add);
                }
            }

            final CompletableFuture<List<FollowScriptLink>> dead = new CompletableFuture<>();
            WorldPartition.loop()
                    .execute(() -> dead.complete(links.stream()
                            .filter(link -> scripts.owns(link.script())
                                    && !scripts.eventsOf(link.script()).contains(link.event()))
                            .toList()));
            assertThat(dead.get(1, TimeUnit.MINUTES)).isEmpty();
        }

        @Test
        void decay_shouldEndWhatScriptsKeepForTheNpc() throws Exception {
            final ScriptState<AtomicInteger> hits = ScriptState.of(AtomicInteger.class, AtomicInteger::new);
            final CompletableFuture<List<Integer>> counted = new CompletableFuture<>();
            WorldPartition.loop().execute(() -> {
                try {
                    final Npc npc = Quest.addSpawn(MASTER_YOGI, 16_111, 142_850, -2_707, 0);
                    final int alive = hits.of(npc).incrementAndGet();
                    npc.onDecay();
                    // As the respawn does with the same object.
                    npc.setDecayed(false);
                    counted.complete(List.of(alive, hits.of(npc).get()));
                    npc.deleteMe();
                } catch (RuntimeException e) {
                    counted.completeExceptionally(e);
                }
            });

            assertThat(counted.get(1, TimeUnit.MINUTES)).containsExactly(1, 0);
        }

        @Test
        void worldLoop_shouldRunOnItsOwnThread_whenStarted() {
            final boolean actual = Thread.getAllStackTraces().keySet().stream()
                    .anyMatch(thread -> thread.isAlive() && thread.getName().equals("l2nx-loop-world"));

            assertThat(actual).isTrue();
        }

        @Test
        void protocolRegistry_shouldServeBothClients_untilP557ReplacesP267() {
            assertThat(protocolRegistry.adapters())
                    .extracting(GameProtocolAdapter::id)
                    .containsExactlyInAnyOrder(P267Adapter.ID, P557Adapter.ID);
        }
    }

    @Nested
    class MenusOfNpcs {
        private static final Pattern PAGE_OF_AN_NPC = Pattern.compile("(\\d{4,6})\\b.*\\.html?");

        @Autowired
        Scripts scripts;

        /** The menu of an NPC may lead to a quest of another one. */
        @Test
        void everyTalkAPageOfAnNpcLeadsTo_shouldBeKnownToTheScript() throws Exception {
            final Map<String, Set<Integer>> npcsByScript = new HashMap<>();
            try (Stream<Path> pages = Files.walk(Path.of("data"))) {
                for (Path page : pages.toList()) {
                    final Matcher name =
                            PAGE_OF_AN_NPC.matcher(page.getFileName().toString());
                    if (!name.matches()) {
                        continue;
                    }
                    Start.SCRIPT_LINK
                            .matcher(Files.readString(page))
                            .results()
                            .map(link -> DialogLinks.parse(link.group(1).trim()))
                            .filter(TalkToScript.class::isInstance)
                            .map(TalkToScript.class::cast)
                            .forEach(talk -> npcsByScript
                                    .computeIfAbsent(talk.script(), _ -> new TreeSet<>())
                                    .add(Integer.parseInt(name.group(1))));
                }
            }

            final CompletableFuture<Map<String, Set<Integer>>> silent = new CompletableFuture<>();
            WorldPartition.loop().execute(() -> {
                npcsByScript.keySet().removeIf(script -> !scripts.owns(script));
                npcsByScript.forEach((script, npcs) -> npcs.removeAll(scripts.npcsOf(script)));
                npcsByScript.values().removeIf(Set::isEmpty);
                silent.complete(npcsByScript);
            });
            assertThat(silent.get(1, TimeUnit.MINUTES)).isEmpty();
        }
    }

    @Nested
    @Order(2)
    class Management {
        @Test
        void health_shouldBeDown_whenNoLoginServerAnswersTheGsLink() throws Exception {
            final HttpResponse<String> actual = get("/actuator/health");

            assertThat(actual.statusCode()).isEqualTo(503);
            final JsonNode components = JSON.readTree(actual.body()).path("components");
            assertThat(components.path("gsLink").path("status").asString()).isEqualTo("DOWN");
            assertThat(components.path("db").path("status").asString()).isEqualTo("UP");
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {"build", "git", "java", "os", "process"})
        void info_shouldExposeSection(String section) throws Exception {
            final HttpResponse<String> actual = get("/actuator/info");

            assertThat(actual.statusCode()).isEqualTo(200);
            assertThat(JSON.readTree(actual.body()).path(section).isObject())
                    .as("info section %s", section)
                    .isTrue();
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {"taskScheduler", "applicationTaskExecutor"})
        void prometheus_shouldExposeExecutorMetrics(String executor) throws Exception {
            final HttpResponse<String> actual = get("/actuator/prometheus");

            assertThat(actual.statusCode()).isEqualTo(200);
            assertThat(actual.body())
                    .as("executor %s", executor)
                    .containsPattern("executor_pool_size_threads\\{[^}]*name=\"" + executor + "\"");
        }

        @Test
        void prometheus_shouldExposeTheSessionDrainExecutor() throws Exception {
            final HttpResponse<String> actual = get("/actuator/prometheus");

            assertThat(actual.statusCode()).isEqualTo(200);
            assertThat(actual.body()).containsPattern("executor_pool_max_threads\\{[^}]*name=\"l2nx-game-packets\"");
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {"hikaricp_connections_active", "hikaricp_connections_acquire_seconds_bucket"})
        void prometheus_shouldExposeThePoolOfTheDatabase(String meter) throws Exception {
            final HttpResponse<String> actual = get("/actuator/prometheus");

            assertThat(actual.statusCode()).isEqualTo(200);
            assertThat(actual.body()).containsPattern("(?m)^" + meter + "\\{[^}]*pool=\"");
        }

        @Test
        void prometheus_shouldExposePlayersOnline() throws Exception {
            final HttpResponse<String> actual = get("/actuator/prometheus");

            assertThat(actual.statusCode()).isEqualTo(200);
            assertThat(actual.body()).contains("l2nx_players_online");
        }

        @Test
        void prometheus_shouldExposeEmptyWorldInbox() {
            // Legacy timers keep posting to the inbox, so a single scrape can catch it mid-drain.
            await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
                final HttpResponse<String> actual = get("/actuator/prometheus");

                assertThat(actual.statusCode()).isEqualTo(200);
                assertThat(actual.body())
                        .containsPattern("l2nx_engine_inbox_depth\\{[^}]*loop=\"world\"[^}]*\\} 0\\.0");
            });
        }

        @Test
        void prometheus_shouldCountWorldPasses_whenLegacyTimersRun() {
            await().atMost(Duration.ofSeconds(30))
                    .untilAsserted(() -> assertThat(get("/actuator/prometheus").body())
                            .containsPattern(
                                    "(?m)^l2nx_engine_pass_seconds_count\\{[^}]*loop=\"world\"[^}]*\\} [1-9]"));
        }
    }

    @Nested
    @Order(3)
    class ScriptZones {
        /** A script that waits for an unknown zone is told nothing, and what it does there never happens. */
        @Test
        @SuppressWarnings("unchecked")
        void everyZoneThatAScriptWaitsFor_shouldBeInTheDatapack() {
            final List<String> unknown = StatCalculation.onLoop(() -> Stream.of("scripts", "quests")
                    .map(kind -> (Map<String, Quest>) ReflectionTestUtils.getField(ScriptManager.getInstance(), kind))
                    .flatMap(kind -> kind.values().stream())
                    .flatMap(script -> script.getRegisteredIds(ListenerRegisterType.ZONE).stream()
                            .filter(id -> ZoneManager.getInstance().getZoneById(id) == null)
                            .map(id -> script.getName() + ": " + id))
                    .sorted()
                    .toList());

            assertThat(unknown).isEmpty();
        }

        /** It would get null at the moment a player needs the zone. */
        @Test
        void everyZoneThatAScriptAsksFor_shouldBeInTheDatapack() throws IOException {
            final Resource[] classes = new PathMatchingResourcePatternResolver()
                    .getResources("classpath*:app/l2nx/highfive/scripts/**/*.class");
            final Set<Object> asked = new HashSet<>();
            for (Resource script : classes) {
                ClassFile.of().parse(script.getContentAsByteArray()).methods().stream()
                        .flatMap(method -> method.code().stream())
                        .forEach(code -> collectZones(code, asked));
            }

            assertThat(asked).as("a check of the check").hasSizeGreaterThan(20);
            assertThat(StatCalculation.onLoop(() -> asked.stream()
                            .filter(zone -> (zone instanceof String name)
                                    ? ZoneManager.getInstance().getZoneByName(name) == null
                                    : ZoneManager.getInstance().getZoneById((Integer) zone) == null)
                            .toList()))
                    .isEmpty();
        }

        /** Only a number or a name that stands in the call itself. */
        private static void collectZones(CodeModel code, Set<Object> into) {
            Object argument = null;
            for (CodeElement element : code) {
                if ((element instanceof InvokeInstruction call)
                        && call.owner().asInternalName().endsWith("/ZoneManager")
                        && call.name().stringValue().startsWith("getZoneBy")
                        && (argument != null)) {
                    into.add(argument);
                }
                // The class of the zone may follow its number.
                final boolean isClass = (element instanceof ConstantInstruction constant)
                        && (constant.constantValue() instanceof ClassDesc);
                if ((element instanceof Instruction) && !isClass) {
                    argument = (element instanceof ConstantInstruction constant) ? constant.constantValue() : null;
                }
            }
        }
    }

    /** The attack on the Heart of Infinity by a channel of two parties, won and given up. */
    @Nested
    @Order(3)
    class AttacksOnTheHeartOfInfinity {
        private static final int TEMPLATE = 121;
        private static final int ABYSS_GAZE = 32_539;
        private static final int EKIMUS = 29_150;
        private static final int HOUND = 29_151;
        private static final int TUMOR = 18_708;
        private static final int DESTROYED_TUMOR = 32_535;
        private static final int TEAR_OF_A_FREED_SOUL = 13_797;
        private static final int PARTY = 9;
        private static final List<String> CHANNEL = IntStream.range(0, 2 * PARTY)
                .mapToObj(number -> "raider" + number)
                .toList();
        private static final Location ROOM_OF_EKIMUS = new Location(-179_548, 209_584, -15_504);
        private static final Location BEFORE_THE_ROOM = new Location(-179_537, 211_233, -15_472);
        private static final Duration OPENING_FILM = Duration.ofSeconds(84);
        private static final Duration UNTIL_A_DEATH_IS_TOLD = Duration.ofSeconds(8);

        @Test
        void channel_shouldSlayEkimus_andItsSecondPartyComeToHimThroughATumor() {
            inTheHeart((fight, run) -> {
                destroy(fight, run, 1);
                fight.act(() -> {
                    final Player neighbour = fight.player("neighbour", PlayerClass.WARLORD, 80, 0);
                    final Instance other = InstanceManager.getInstance().createDynamicInstance(TEMPLATE);
                    neighbour.teleToLocation(ROOM_OF_EKIMUS, other.getId(), 0);
                    neighbour.onTeleported();
                    final Player second = fight.creature(CHANNEL.get(PARTY));
                    fight.give(second, TEAR_OF_A_FREED_SOUL, 3);
                    party(fight, 1).forEach(raider -> {
                        raider.teleToLocation(run.getAliveNpcs(DESTROYED_TUMOR).getFirst(), run.getInstanceId(), 0);
                        raider.onTeleported();
                    });
                    script().onEvent("reenterechmus", null, second);
                    arrive(fight);
                    neighbour.onTeleported();
                });
                fight.require(
                        "the second party pays its tears",
                        () -> fight.<Player>creature(CHANNEL.get(PARTY))
                                        .getInventory()
                                        .getInventoryItemCount(TEAR_OF_A_FREED_SOUL, -1)
                                == 0);
                fight.require("and stands before Ekimus", () -> areAt(party(fight, 1), ROOM_OF_EKIMUS));
                fight.require("the first is put out", () -> areAt(party(fight, 0), BEFORE_THE_ROOM));
                fight.require(
                        "and nobody of another heart",
                        () -> areAt(Stream.of(fight.<Player>creature("neighbour")), ROOM_OF_EKIMUS));
                fight.act(() -> InstanceManager.getInstance()
                        .destroyInstance(fight.creature("neighbour").getInstanceId()));

                destroy(fight, run, 5);
                fight.require(
                        "without tumors the hounds stand helpless",
                        () -> hounds(run).allMatch(Creature::isParalyzed));
                fight.act(() -> strike(fight, run.getNpc(EKIMUS), 0));
                fight.play(Duration.ofMinutes(2).plusSeconds(50));
                fight.act(() -> strike(fight, run.getNpc(EKIMUS), 0));
                fight.play(Duration.ofSeconds(15));
                fight.require("the tumors live again", () -> alive(run, TUMOR) == 6);
                fight.require("and the hounds obey him", () -> hounds(run).noneMatch(Creature::isParalyzed));

                fight.act(() -> strike(fight, run.getNpc(EKIMUS), 1));
                fight.play(UNTIL_A_DEATH_IS_TOLD);
                fight.require(
                        "he is slain, and nobody is left of his", () -> alive(run, TUMOR) + alive(run, HOUND) == 0);
                fight.play(Duration.ofMinutes(5));
                fight.act(() -> arrive(fight));
                fight.require("five minutes later the heart is closed", () -> isClosed(run));
                fight.act(() -> ask(fight));
                fight.require(
                        "nobody comes again on the same day",
                        () -> leader(fight).getInstanceId() == 0);
                fight.skip(Duration.ofDays(1));
                fight.act(() -> ask(fight));
                fight.require("but the next one", () -> raiders(fight).allMatch(raider -> raider.getInstanceId() > 0));
            });
        }

        @Test
        void channel_shouldLose_whenNobodyStrikesEkimusForThreeMinutes() {
            inTheHeart((fight, run) -> {
                fight.play(Duration.ofMinutes(2));
                fight.require("he waits", () -> alive(run, EKIMUS) == 1);
                fight.play(Duration.ofSeconds(75));
                fight.require("but no longer than three minutes", () -> alive(run, EKIMUS) == 0);
                fight.play(Duration.ofMinutes(5));
                fight.act(() -> arrive(fight));
                fight.require("the heart is closed", () -> isClosed(run));
                fight.act(() -> ask(fight));
                fight.require(
                        "who has not struck may try again", () -> leader(fight).getInstanceId() > 0);
            });
        }

        private void inTheHeart(BiConsumer<RecordedFight, InstanceWorld> attack) {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = new InstanceWorld[1];
                final SeedState[] seed = new SeedState[1];
                fight.act(() -> {
                    seed[0] = GraciaSeeds.of(GraciaSeed.INFINITY);
                    CHANNEL.forEach(name ->
                            fight.player(name, PlayerClass.WARLORD, 80, 0).setInvul(true));
                    final CommandChannel channel = new CommandChannel(gather(fight, 0));
                    channel.addParty(gather(fight, PARTY).getParty());
                    ask(fight);
                    run[0] = InstanceManager.getInstance().getWorld(leader(fight));
                });
                try {
                    fight.require(
                            "both parties are in",
                            () -> (run[0].getTemplateId() == TEMPLATE)
                                    && raiders(fight)
                                            .allMatch(raider -> raider.getInstanceId() == run[0].getInstanceId()));
                    fight.act(() -> {
                        script().onEvent("warpechmus", null, leader(fight));
                        arrive(fight);
                    });
                    fight.require("the first goes to Ekimus", () -> areAt(party(fight, 0), ROOM_OF_EKIMUS));
                    fight.require(
                            "the second stays",
                            () -> party(fight, 1).noneMatch(raider -> areAt(Stream.of(raider), ROOM_OF_EKIMUS)));
                    fight.play(OPENING_FILM);
                    fight.require("he shows himself", () -> alive(run[0], EKIMUS) == 1);
                    fight.require("with two hounds", () -> alive(run[0], HOUND) == 2);
                    fight.require("six tumors feed him", () -> alive(run[0], TUMOR) == 6);
                    attack.accept(fight, run[0]);
                } finally {
                    fight.act(() -> {
                        GraciaSeeds.set(GraciaSeed.INFINITY, seed[0]);
                        raiders(fight).forEach(raider -> {
                            InstanceManager.getInstance().destroyInstance(raider.getInstanceId());
                            InstanceManager.getInstance().deleteInstanceTime(raider, TEMPLATE);
                        });
                        forget(leader(fight));
                    });
                }
            }));
        }

        private static Player gather(RecordedFight fight, int first) {
            final Player leader = fight.creature(CHANNEL.get(first));
            final Party party = new Party(leader, PartyDistributionType.FINDERS_KEEPERS);
            leader.setParty(party);
            CHANNEL.subList(first + 1, first + PARTY)
                    .forEach(name -> fight.<Player>creature(name).joinParty(party));
            return leader;
        }

        private static void ask(RecordedFight fight) {
            script().onTalk(new Npc(NpcData.getInstance().getTemplate(ABYSS_GAZE)), leader(fight));
            arrive(fight);
        }

        private static void arrive(RecordedFight fight) {
            raiders(fight).forEach(Player::onTeleported);
        }

        private static Stream<Player> raiders(RecordedFight fight) {
            return CHANNEL.stream().map(fight::creature);
        }

        private static Stream<Player> party(RecordedFight fight, int number) {
            return raiders(fight).skip((long) number * PARTY).limit(PARTY);
        }

        private static Player leader(RecordedFight fight) {
            return fight.creature(CHANNEL.getFirst());
        }

        private static boolean areAt(Stream<Player> players, Location place) {
            return players.allMatch(player -> player.isInsideRadius2D(place, 300));
        }

        private static void destroy(RecordedFight fight, InstanceWorld run, int tumors) {
            fight.act(() -> run.getAliveNpcs(TUMOR).stream()
                    .filter(Npc::isSpawned)
                    .limit(tumors)
                    .toList()
                    .forEach(tumor -> strike(fight, tumor, 1)));
            fight.play(UNTIL_A_DEATH_IS_TOLD);
        }

        private static void strike(RecordedFight fight, Npc npc, double partOfItsLife) {
            npc.reduceCurrentHp((npc.getMaxHp() * partOfItsLife) + 1, leader(fight), null);
        }

        private static Stream<Npc> hounds(InstanceWorld run) {
            return run.getAliveNpcs(HOUND).stream();
        }

        private static long alive(InstanceWorld run, int id) {
            return run.getAliveNpcs(id).stream().filter(Npc::isSpawned).count();
        }

        private static boolean isClosed(InstanceWorld run) {
            return InstanceManager.getInstance().getInstance(run.getInstanceId()) == null;
        }

        private static Quest script() {
            return ScriptManager.getInstance().getScript("HeartInfinityAttack");
        }
    }

    /** The attack on the Hall of Erosion by a channel of two parties: won, lost, and out of time. */
    @Nested
    @Order(3)
    class AttacksOnTheHallOfErosion {
        private static final int TEMPLATE = 119;
        private static final int MOUTH_OF_EKIMUS = 32_537;
        private static final int TUMOR = 18_708;
        private static final int DESTROYED_TUMOR = 32_535;
        private static final int COFFIN = 18_710;
        private static final int COHEMENES = 25_634;
        private static final String QUEST = "Q00696_ConquerTheHallOfErosion";
        private static final int PARTY = 9;
        private static final List<String> CHANNEL = IntStream.range(0, 2 * PARTY)
                .mapToObj(number -> "raider" + number)
                .toList();
        private static final Duration UNTIL_A_DEATH_IS_TOLD = Duration.ofSeconds(8);
        private static final Duration UNTIL_TUMORS_REVIVE = Duration.ofMinutes(3);

        @Test
        void channel_shouldDrawOutCohemenes_andWaitForTheNextDay() {
            inTheHall((fight, run) -> {
                destroy(fight, run, 3);
                fight.require("one tumor is enough to hide him", () -> alive(run, COHEMENES) == 0);
                fight.play(UNTIL_TUMORS_REVIVE);
                fight.require("the others come back to life", () -> alive(run, TUMOR) == 4);
                destroy(fight, run, 4);
                fight.require("without them he has to show himself", () -> alive(run, COHEMENES) == 1);
                fight.act(() -> strike(fight, run.getAliveNpcs(COHEMENES).getFirst()));
                fight.play(UNTIL_A_DEATH_IS_TOLD);
                fight.require(
                        "everybody has done the quest",
                        () -> raiders(fight)
                                .allMatch(raider -> raider.getQuestState(QUEST).getInt("cohemenes") == 1));

                fight.play(Duration.ofMinutes(5));
                fight.act(() -> arrive(fight));
                fight.require("five minutes later the hall is closed", () -> isClosed(run));
                fight.require(
                        "and everybody outside", () -> raiders(fight).allMatch(raider -> raider.getInstanceId() == 0));
                fight.act(() -> ask(fight));
                fight.require(
                        "nobody comes again on the same day",
                        () -> leader(fight).getInstanceId() == 0);
                fight.skip(Duration.ofDays(1));
                fight.act(() -> ask(fight));
                fight.require("but the next one", () -> raiders(fight).allMatch(raider -> raider.getInstanceId() > 0));
            });
        }

        @Test
        void channel_shouldLose_whenAllTumorsLiveAgainBesideHim() {
            inTheHall((fight, run) -> {
                destroy(fight, run, 4);
                fight.require("he is there", () -> alive(run, COHEMENES) == 1);
                fight.play(UNTIL_TUMORS_REVIVE);
                fight.require("he hides again", () -> alive(run, COHEMENES) == 0);
                fight.require("the tumors go with him", () -> alive(run, TUMOR) == 0);
                fight.require(
                        "and nobody has done the quest",
                        () -> raiders(fight)
                                .allMatch(raider -> raider.getQuestState(QUEST).getInt("cohemenes") == 0));
            });
        }

        @Test
        void hall_shouldLeaveNothingInTheOpenWorld_whenItsTimeIsOverBeforeATumorRevives() {
            inTheHall((fight, run) -> {
                final long[] before = new long[1];
                fight.act(() -> before[0] = inTheOpenWorld());
                // In steps: the hall counts its time by a timer after another.
                for (int second = 0; second < Duration.ofMinutes(38).toSeconds(); second++) {
                    fight.skip(Duration.ofSeconds(1));
                }
                destroy(fight, run, 4);
                fight.play(Duration.ofMinutes(2).plusSeconds(20));
                fight.require("its time is over", () -> isClosed(run));
                fight.play(UNTIL_TUMORS_REVIVE);
                fight.require("no tumor and no coffin stands outside", () -> inTheOpenWorld() == before[0]);
            });
        }

        private void inTheHall(BiConsumer<RecordedFight, InstanceWorld> attack) {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = new InstanceWorld[1];
                fight.act(() -> {
                    CHANNEL.forEach(name ->
                            fight.player(name, PlayerClass.WARLORD, 80, 0).setInvul(true));
                    final CommandChannel channel = new CommandChannel(gather(fight, 0));
                    channel.addParty(gather(fight, PARTY).getParty());
                    raiders(fight).skip(1).forEach(AttacksOnTheHallOfErosion::takeTheQuest);
                    ask(fight);
                });
                fight.require(
                        "one without the quest keeps all of them out",
                        () -> leader(fight).getInstanceId() == 0);
                fight.act(() -> {
                    takeTheQuest(leader(fight));
                    ask(fight);
                    run[0] = InstanceManager.getInstance().getWorld(leader(fight));
                });
                try {
                    fight.require(
                            "both parties are in the hall",
                            () -> (run[0].getTemplateId() == TEMPLATE)
                                    && raiders(fight)
                                            .allMatch(raider -> raider.getInstanceId() == run[0].getInstanceId()));
                    fight.require("four tumors live there", () -> alive(run[0], TUMOR) == 4);
                    attack.accept(fight, run[0]);
                } finally {
                    fight.act(() -> {
                        raiders(fight).forEach(raider -> {
                            InstanceManager.getInstance().destroyInstance(raider.getInstanceId());
                            InstanceManager.getInstance().deleteInstanceTime(raider, TEMPLATE);
                        });
                        forget(leader(fight));
                    });
                }
            }));
        }

        private static Player gather(RecordedFight fight, int first) {
            final Player leader = fight.creature(CHANNEL.get(first));
            final Party party = new Party(leader, PartyDistributionType.FINDERS_KEEPERS);
            leader.setParty(party);
            CHANNEL.subList(first + 1, first + PARTY)
                    .forEach(name -> fight.<Player>creature(name).joinParty(party));
            return leader;
        }

        private static void takeTheQuest(Player player) {
            ScriptManager.getInstance().getScript(QUEST).newQuestState(player).startQuest();
        }

        private static void ask(RecordedFight fight) {
            ScriptManager.getInstance()
                    .getScript("HallOfErosionAttack")
                    .onTalk(new Npc(NpcData.getInstance().getTemplate(MOUTH_OF_EKIMUS)), leader(fight));
            arrive(fight);
        }

        private static void arrive(RecordedFight fight) {
            raiders(fight).forEach(Player::onTeleported);
        }

        private static Stream<Player> raiders(RecordedFight fight) {
            return CHANNEL.stream().map(fight::creature);
        }

        private static Player leader(RecordedFight fight) {
            return fight.creature(CHANNEL.getFirst());
        }

        private static void destroy(RecordedFight fight, InstanceWorld run, int tumors) {
            fight.act(() -> run.getAliveNpcs(TUMOR).stream()
                    .filter(Npc::isSpawned)
                    .limit(tumors)
                    .toList()
                    .forEach(tumor -> strike(fight, tumor)));
            fight.play(UNTIL_A_DEATH_IS_TOLD);
        }

        private static void strike(RecordedFight fight, Npc npc) {
            npc.reduceCurrentHp(npc.getMaxHp() + 1, leader(fight), null);
        }

        private static long alive(InstanceWorld run, int id) {
            return run.getAliveNpcs(id).stream().filter(Npc::isSpawned).count();
        }

        private static boolean isClosed(InstanceWorld run) {
            return InstanceManager.getInstance().getInstance(run.getInstanceId()) == null;
        }

        private static long inTheOpenWorld() {
            final Set<Integer> ofTheHall = Set.of(TUMOR, DESTROYED_TUMOR, COFFIN);
            return World.getVisibleObjects().stream()
                    .filter(object -> (object instanceof Npc npc)
                            && (npc.getInstanceId() == 0)
                            && ofTheHall.contains(npc.getId()))
                    .count();
        }
    }

    /** The real scripts, monsters and places; time is played. */
    @Nested
    @Order(3)
    class DefencesOfTheSeedOfInfinity {
        private static final Rectangle WALL = new Rectangle(5_200, 4_700, 50, 600);

        /** Nobody fights. The player stands far from every monster, or unseen among them. */
        @ParameterizedTest
        @CsvSource({
            // The first of them leave after three minutes, the way and the seed take less than a minute.
            "HallOfErosionDefence, 32537, -183290, 209100, -11948, 180, 260",
            "HallOfErosionDefence, 32537, -179600, 209100, -11948, 180, 260",
            // The twentieth leaves after 20 seconds and 19 minutes.
            "HeartInfinityDefence, 32539, -179303, 213090, -15504, 1160, 1260",
            "HeartInfinityDefence, 32539, -179500, 207500, -15504, 1160, 1260"
        })
        void defence_shouldBeLost_whenNobodyDefends(
                String name, int gatekeeper, int x, int y, int z, int earliest, int latest) {
            final int[] lostAfter = {-1};
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final int[] run = new int[1];
                fight.act(() -> {
                    final Quest script = ScriptManager.getInstance().getScript(name);
                    final Player player = fight.player("player", PlayerClass.WARRIOR, 0);
                    player.setAccessLevel(100);
                    player.setInvul(true);
                    player.setInvisible(true);
                    script.onTalk(new Npc(NpcData.getInstance().getTemplate(gatekeeper)), player);
                    run[0] = player.getInstanceId();
                    player.teleToLocation(x, y, z);
                    player.onTeleported();
                });
                fight.requireWaysAroundWalls(() -> InstanceManager.getInstance().getInstance(run[0]).getNpcs().stream()
                        .filter(Attackable.class::isInstance)
                        .map(Attackable.class::cast)
                        .filter(Attackable::isSleepless)
                        .toList());
                for (int second = 1; (second <= latest) && (lostAfter[0] < 0); second++) {
                    fight.play(Duration.ofSeconds(1));
                    final int now = second;
                    fight.act(() -> {
                        final boolean over = InstanceManager.getInstance()
                                .getInstance(run[0])
                                .getNpcs()
                                .isEmpty();
                        if (over && (now > 30)) {
                            lostAfter[0] = now;
                        }
                    });
                }
                fight.act(() -> InstanceManager.getInstance().destroyInstance(run[0]));
            }));

            assertThat(lostAfter[0]).isBetween(earliest, latest);
        }

        @Test
        void sleepless_shouldGoAroundAWall_whereNobodyIsNear() {
            assertThat(farthestAside(new Ground(5_000, 5_000, 0, List.of(WALL)), 0, walker -> {}))
                    .isGreaterThan(250);
        }

        /** It has selected itself for that, and it always sees itself. */
        @Test
        void sleepless_shouldGoAroundAWall_upASlopeAfterItHasBuffedItself() {
            assertThat(farthestAside(
                            new Ground(5_000, 5_000, 0, List.of(WALL), 25),
                            25 * Ground.RISE,
                            walker -> walker.setTarget(walker)))
                    .isGreaterThan(250);
        }

        /** How far it has gone from the straight line to a place behind the wall. */
        private int farthestAside(Ground ground, int goalHeight, Consumer<Attackable> before) {
            final int monster = 20_148;
            final int[] aside = new int[1];
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final Attackable[] walker = new Attackable[1];
                fight.playOn(ground);
                fight.act(() -> {
                    walker[0] = Quest.addSpawn(monster, 5_000, 5_000, 0, 0, false, 0)
                            .asAttackable();
                    walker[0].setSleepless(true);
                    walker[0].setCanReturnToSpawnPoint(false);
                    before.accept(walker[0]);
                    walker[0].getAI().setIntentionMoveTo(new Location(5_500, 5_000, goalHeight));
                });
                fight.requireWaysAroundWalls(() -> List.of(walker[0]));
                fight.playUntil(() -> {
                    aside[0] = Math.max(aside[0], Math.abs(walker[0].getY() - 5_000));
                    return walker[0].isInsideRadius2D(5_500, 5_000, 0, 30);
                });
                fight.act(walker[0]::deleteMe);
            }));
            return aside[0];
        }
    }

    @Nested
    @Order(3)
    class OpenSeedOfInfinity {
        private static List<Integer> inside() {
            return StatCalculation.onLoop(() -> World.getVisibleObjects().stream()
                    .filter(Npc.class::isInstance)
                    .filter(npc -> (npc.getInstanceId() == 0) && (npc.getZ() < -9_000))
                    .filter(npc -> (npc.getX() > -188_714) && (npc.getX() < -171_874))
                    .filter(npc -> (npc.getY() > 204_665) && (npc.getY() < 220_348))
                    .map(npc -> npc.getId())
                    .toList());
        }

        private static void stage(int stage) {
            StatCalculation.onLoop(() -> {
                new SeedOfInfinity().begin(stage);
                return stage;
            });
        }

        /** 116 energy seeds, 22 stabilized seeds and the tumor in their middle. */
        @Test
        void npcs_shouldStandInTheSeed_whileItIsOpen() {
            final int before = inside().size();

            stage(3);
            await().atMost(Duration.ofSeconds(30))
                    .untilAsserted(() -> assertThat(inside()).hasSize(before + 139));
            stage(1);

            await().atMost(Duration.ofSeconds(30))
                    .untilAsserted(() -> assertThat(inside()).hasSize(before));
        }
    }

    /** Monsters choose no door: it is the players and their summons who break the shields. */
    @Nested
    @Order(3)
    class ShieldsOfTheSeedOfDestruction {
        private static final int ALENOS = 32_526;
        private static final int SHIELD = 12_240_005;
        /** Behind the first, it covers the other half of the passage. */
        private static final int SECOND_SHIELD = 12_240_006;

        private static final int MONSTER = 20_148;
        private static final int KAT = 14_111;
        private static final int DUAL_SWORDS = 2_516;
        /** The way beside the second shield. */
        private static final int WAY = 217_990;

        private static final int FLOOR = -12_400;
        private static final int BEFORE_THE_SHIELD = -241_050;
        private static final int BEHIND_IT = -241_190;
        private static final Duration SOME_SWINGS = Duration.ofSeconds(10);
        /** The passage and nothing else leads from one side to the other. */
        private static final Ground CORRIDOR = new Ground(
                BEFORE_THE_SHIELD,
                WAY,
                FLOOR,
                List.of(
                        new Rectangle(-241_140, 196_608, 50, 217_964 - 196_608),
                        new Rectangle(-241_140, 218_246, 50, 229_376 - 218_246)));

        private static Door enter(Player player) {
            player.setAccessLevel(100);
            ScriptManager.getInstance()
                    .getScript("SeedOfDestruction")
                    .onTalk(new Npc(NpcData.getInstance().getTemplate(ALENOS)), player);
            player.onTeleported();
            player.setAccessLevel(0);
            return shield(player, SHIELD);
        }

        private static Door shield(Player player, int id) {
            return InstanceManager.getInstance()
                    .getInstance(player.getInstanceId())
                    .getDoor(id);
        }

        private static boolean isWhole(Door shield) {
            return !shield.isDead() && (shield.getCurrentHp() == shield.getMaxHp()) && bars(shield);
        }

        private static boolean bars(Door shield) {
            return DoorData.getInstance()
                    .checkIfDoorsBetween(
                            BEFORE_THE_SHIELD,
                            WAY,
                            FLOOR + 20,
                            BEHIND_IT,
                            WAY,
                            FLOOR + 20,
                            shield.getInstanceId(),
                            false);
        }

        private static void strike(RecordedFight fight, String shield) {
            // The first click takes the target, the second one strikes it.
            fight.send("hero", "1f <%s> 00000000 00000000 00000000 00".formatted(shield));
            fight.play(Duration.ofSeconds(1));
            fight.send("hero", "1f <%s> 00000000 00000000 00000000 00".formatted(shield));
        }

        @Test
        void shield_shouldKeepAMonsterFromThePlayers_untilTheyAndTheirSummonHaveBrokenIt() {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                // Of the hero, of the other run, of the hero's next run.
                final Door[] shield = new Door[3];
                final Door[] second = new Door[1];
                final double[] hp = new double[1];
                final List<Integer> runs = new ArrayList<>();
                fight.playOn(CORRIDOR);
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.WARRIOR, 0);
                    final Player neighbour = fight.player("neighbour", PlayerClass.WARRIOR, 100);
                    fight.equip(hero, DUAL_SWORDS);
                    shield[0] = enter(hero);
                    shield[1] = enter(neighbour);
                    fight.name("shield", shield[0]);
                    runs.addAll(List.of(hero.getInstanceId(), neighbour.getInstanceId()));
                    hero.teleToLocation(BEFORE_THE_SHIELD, WAY, FLOOR);
                    hero.onTeleported();
                    final Attackable monster = Quest.addSpawn(
                                    MONSTER, BEHIND_IT, WAY, FLOOR, 0, false, 0, false, hero.getInstanceId())
                            .asAttackable();
                    monster.addDamageHate(hero, 0, 100_000);
                    monster.getAI().setIntentionAttack(hero);
                });
                try {
                    fight.play(SOME_SWINGS);
                    fight.require("the monster has not reached the hero", () -> isUnhurt(fight));
                    fight.require("nobody has struck the shield", () -> isWhole(shield[0]));

                    fight.act(() -> {
                        final Player hero = fight.creature("hero");
                        hero.teleToLocation(-241_075, 218_100, FLOOR);
                        hero.onTeleported();
                    });
                    strike(fight, "shield");
                    fight.play(SOME_SWINGS);
                    fight.require("the hero has hurt the shield", () -> {
                        hp[0] = shield[0].getCurrentHp();
                        return !shield[0].isDead() && (hp[0] < shield[0].getMaxHp());
                    });

                    fight.act(() -> {
                        final Player hero = fight.creature("hero");
                        hero.abortAttack();
                        hero.getAI().setIntentionIdle();
                        final Servitor kat = new Servitor(NpcData.getInstance().getTemplate(KAT), hero);
                        kat.setLifeTime((int) Duration.ofHours(1).toMillis());
                        hero.setPet(kat);
                        Health.fillHpMp(kat);
                        fight.place("kat", kat, 0);
                        kat.setInstanceId(hero.getInstanceId());
                        kat.teleToLocation(hero.getX(), hero.getY(), hero.getZ());
                        hp[0] = shield[0].getCurrentHp();
                        kat.getAI().setIntentionAttack(shield[0]);
                    });
                    fight.play(SOME_SWINGS);
                    fight.require("the summon has hurt it too", () -> shield[0].getCurrentHp() < hp[0]);

                    fight.require("the monster has not reached the hero in the fight", () -> isUnhurt(fight));

                    // Its 10,000 HP would take minutes. The summon breaks the first one, the hero the second.
                    fight.act(() -> Health.setHp(shield[0], 1));
                    fight.playUntil(shield[0]::isDead);
                    fight.require("half of the way is open", () -> !bars(shield[0]));
                    fight.require("the shield of the other run is whole", () -> isWhole(shield[1]));
                    fight.act(() -> {
                        second[0] = shield(fight.creature("hero"), SECOND_SHIELD);
                        fight.name("second", second[0]);
                        Health.setHp(second[0], 1);
                    });
                    strike(fight, "second");
                    fight.playUntil(second[0]::isDead);
                    fight.playUntil(() -> !isUnhurt(fight));

                    fight.act(() -> {
                        final Player hero = fight.creature("hero");
                        InstanceManager.getInstance().destroyInstance(runs.getFirst());
                        hero.onTeleported();
                        shield[2] = enter(hero);
                        runs.add(hero.getInstanceId());
                    });
                    fight.require(
                            "the next run is another one",
                            () -> runs.stream().distinct().count() == 3);
                    fight.require("its shield is whole", () -> isWhole(shield[2]));
                } finally {
                    fight.act(() -> runs.forEach(InstanceManager.getInstance()::destroyInstance));
                }
            }));
        }

        private static boolean isUnhurt(RecordedFight fight) {
            final Player hero = fight.creature("hero");
            return hero.getCurrentHp() == hero.getMaxHp();
        }
    }

    /** #675: whoever struck the last blow was thrown out of the lair, away from the drop and the cubes. */
    @Nested
    @Order(3)
    class DeathOfValakas {
        private static final int VALAKAS = 29_028;
        private static final int CUBE = 31_759;
        private static final int LAIR_ZONE = 12_010;
        private static final Location LAIR = new Location(212_852, -114_842, -1_632);
        private static final int ASLEEP = 0;
        private static final int FIGHTING = 2;

        @Test
        void valakas_shouldLeaveHisKillerInTheLair_whoSeesTheCubesThatLeadOut() {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final Npc[] valakas = new Npc[1];
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.WARRIOR, 0);
                    bosses().setStatus(VALAKAS, ASLEEP);
                    lair().allowPlayerEntry(hero, 30);
                    hero.setInvul(true);
                    hero.teleToLocation(LAIR.getX() + 300, LAIR.getY(), LAIR.getZ());
                    hero.onTeleported();
                    valakas[0] = Quest.addSpawn(VALAKAS, LAIR);
                    script().notifyEvent("VALAKAS_START_ENCOUNTER", valakas[0], null);
                });
                try {
                    fight.playUntil(() -> bosses().getStatus(VALAKAS) == FIGHTING);
                    fight.play(Duration.ofSeconds(3));
                    fight.act(() -> valakas[0].reduceCurrentHp(valakas[0].getMaxHp() + 1, hero(fight), null));
                    fight.play(Duration.ofSeconds(1));
                    fight.require("Valakas is dead", valakas[0]::isDead);
                    fight.require("his killer is in the lair", () -> lair().isInsideZone(hero(fight)));
                    fight.play(Duration.ofSeconds(17));
                    fight.require(
                            "the killer sees cubes",
                            () -> World.getVisibleObjects(hero(fight), Npc.class).stream()
                                    .anyMatch(npc -> npc.getId() == CUBE));
                } finally {
                    fight.act(() -> {
                        script().cancelAllQuestTimers();
                        World.getVisibleObjects().stream()
                                .filter(object -> (object instanceof Npc npc) && (npc.getId() == CUBE))
                                .toList()
                                .forEach(cube -> ((Npc) cube).deleteMe());
                        valakas[0].deleteMe();
                        bosses().setStatus(VALAKAS, ASLEEP);
                        forget(hero(fight));
                    });
                }
            }));
        }

        private static GrandBossManager bosses() {
            return GrandBossManager.getInstance();
        }

        private static BossZone lair() {
            return ZoneManager.getInstance().getZoneById(LAIR_ZONE, BossZone.class);
        }

        private static Quest script() {
            return ScriptManager.getInstance().getScript("Valakas");
        }
    }

    /** Antharas: a raid that only waits is put out, and one that slays him leaves its nest to the next one. */
    @Nested
    @Order(3)
    class RaidsOnAntharas {
        private static final int ANTHARAS = 29_068;
        private static final Set<Integer> MINIONS = Set.of(29_069, 29_190);
        private static final int HEART_OF_WARDING = 13_001;
        private static final int CUBE = 31_859;
        private static final int PORTAL_STONE = 3_865;
        private static final int NEST = 70_050;
        private static final Location IDLE = new Location(185_708, 114_298, -8_221);
        private static final List<String> RAID = List.of("hero", "mate");
        private static final Duration OPENING_SCENE = Duration.ofSeconds(30);

        @Test
        void nest_shouldBeReadyForTheNextRaid_whetherTheOneBeforeWaitedOrWon() {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    // Another scene may have slain him; it does nothing when he lives.
                    bosses().getFight(ANTHARAS).respawn();
                    for (String name : List.of("hero", "mate", "late")) {
                        final Player player = fight.player(name, PlayerClass.WARLORD, 80, 0);
                        player.setInvul(true);
                    }
                    final Party party = new Party(hero(fight), PartyDistributionType.FINDERS_KEEPERS);
                    hero(fight).setParty(party);
                    fight.<Player>creature("mate").joinParty(party);
                });
                try {
                    fight.act(() -> enter(fight, "hero"));
                    fight.require("without a portal stone nobody enters", () -> !isInside(fight, "hero"));
                    fight.act(() -> {
                        fight.give(hero(fight), PORTAL_STONE, 1);
                        fight.give(fight.creature("late"), PORTAL_STONE, 1);
                        enter(fight, "mate");
                    });
                    fight.require("nor at the word of a member", () -> !isInside(fight, "mate"));

                    awaitHim(fight);
                    fight.act(() -> enter(fight, "late"));
                    fight.require("nobody enters during the fight", () -> !isInside(fight, "late"));
                    fight.play(Duration.ofMinutes(16));
                    fight.act(() -> arrive(fight));
                    fight.require(
                            "nobody strikes him for a quarter of an hour, and he goes back",
                            () -> (status() == BossStatus.ALIVE) && antharas().isInsideRadius2D(IDLE, 300));
                    fight.require("the raid is put out", () -> RAID.stream().noneMatch(name -> isInside(fight, name)));

                    awaitHim(fight);
                    fight.act(() -> antharas().reduceCurrentHp(1, hero(fight), null));
                    fight.play(Duration.ofMinutes(5));
                    fight.require("his minions come", () -> minions() >= 2);
                    fight.act(() -> antharas().reduceCurrentHp(antharas().getMaxHp() + 1, hero(fight), null));
                    fight.play(Duration.ofSeconds(1));
                    fight.require("he is slain", () -> status() == BossStatus.DEAD);
                    fight.require("and his minions are gone", () -> minions() == 0);
                    fight.act(() -> {
                        click("EXIT", fight.creature("mate"), World.getNpc(CUBE));
                        arrive(fight);
                        enter(fight, "late");
                    });
                    fight.require("a cube leads out", () -> !isInside(fight, "mate"));
                    fight.require("who wants to go", () -> isInside(fight, "hero"));
                    fight.require("and nobody in", () -> !isInside(fight, "late"));
                    fight.play(Duration.ofMinutes(15));
                    fight.act(() -> arrive(fight));
                    fight.require(
                            "after a quarter of an hour the nest is empty",
                            () -> !isInside(fight, "hero") && (World.getNpc(CUBE) == null));

                    fight.skip(Duration.ofHours(
                            GrandBossConfig.ANTHARAS_SPAWN_INTERVAL + GrandBossConfig.ANTHARAS_SPAWN_RANDOM));
                    fight.require(
                            "until his time has come",
                            () -> (status() == BossStatus.ALIVE) && antharas().isInsideRadius2D(IDLE, 300));
                    fight.act(() -> enter(fight, "late"));
                    fight.require("for the next raid", () -> isInside(fight, "late"));
                } finally {
                    fight.act(() -> {
                        fight.<Player>creature("late")
                                .teleToLocation(World.getNpc(HEART_OF_WARDING).getLocation());
                        bosses().setStatus(ANTHARAS, BossStatus.ALIVE.ordinal());
                        RAID.forEach(name -> forget(fight.creature(name)));
                    });
                }
            }));
        }

        private void awaitHim(RecordedFight fight) {
            fight.act(() -> enter(fight, "hero"));
            fight.require("the leader takes the raid in", () -> RAID.stream().allMatch(name -> isInside(fight, name)));
            fight.require("before he comes", () -> status() == BossStatus.WAITING);
            fight.skip(Duration.ofMinutes(GrandBossConfig.ANTHARAS_WAIT_TIME));
            fight.play(OPENING_SCENE);
            fight.require(
                    "he comes into the nest",
                    () -> (status() == BossStatus.IN_FIGHT) && nest().isInsideZone(antharas()));
            fight.require("and is awake", () -> !((Attackable) antharas()).isCoreAIDisabled());
        }

        private void enter(RecordedFight fight, String name) {
            final Npc heart = World.getNpc(HEART_OF_WARDING);
            final List<String> group = RAID.contains(name) ? RAID : List.of(name);
            group.forEach(each -> {
                final Player player = fight.creature(each);
                player.teleToLocation(heart.getLocation(), 0, 0);
                player.onTeleported();
            });
            click("ENTER", fight.creature(name), heart);
            group.forEach(each -> fight.<Player>creature(each).onTeleported());
        }

        private void click(String link, Player player, Npc npc) {
            context.getBean(Scripts.class).click("Antharas", link, player, npc);
        }

        private static void arrive(RecordedFight fight) {
            RAID.forEach(name -> fight.<Player>creature(name).onTeleported());
        }

        private static boolean isInside(RecordedFight fight, String name) {
            return nest().isInsideZone(fight.<Player>creature(name));
        }

        private static long minions() {
            return nest().getCharactersInside().stream()
                    .filter(inside -> MINIONS.contains(inside.getId()) && !inside.isDead())
                    .count();
        }

        private static Npc antharas() {
            return World.getNpc(ANTHARAS);
        }

        private static BossStatus status() {
            return BossStatus.values()[bosses().getStatus(ANTHARAS)];
        }

        private static GrandBossManager bosses() {
            return GrandBossManager.getInstance();
        }

        private static ZoneType nest() {
            return ZoneManager.getInstance().getZoneById(NEST);
        }
    }

    /** As its script does when the time has come, old or new. Its former timers run by the clock of the server. */
    private void callTheBoss(String name, String comes) {
        final Quest old = ScriptManager.getInstance().getScript(name);
        if (old != null) {
            old.cancelAllQuestTimers();
            old.onEvent(comes, null, null);
            return;
        }
        ReflectionTestUtils.invokeMethod(newScript(name), "comeBack");
    }

    /** What its script does when the server has started, old or new. */
    private void restartTheBoss(String name) {
        final Quest old = ScriptManager.getInstance().getScript(name);
        if (old != null) {
            old.cancelAllQuestTimers();
            old.onActivate();
            return;
        }
        ReflectionTestUtils.invokeMethod(newScript(name), "restore");
    }

    private Object newScript(String name) {
        @SuppressWarnings("unchecked")
        final Map<String, ScriptRegistration> scripts = (Map<String, ScriptRegistration>)
                ReflectionTestUtils.getField(context.getBean(Scripts.class), "registrations");
        return scripts.get(name).script();
    }

    /** Core, Orfen and Queen Ant, each slain once, and the next one that begins from its beginning. */
    @Nested
    @Order(3)
    class RaidsOnCoreAndOrfen {
        private static final int CORE = 29_006;
        private static final int CUBE = 899_099;
        private static final int SUSCEPTOR = 29_011;
        private static final Set<Integer> GUARDS_OF_CORE = Set.of(29_007, 29_008, SUSCEPTOR);
        private static final int ORFEN = 29_014;
        private static final int RAIKEL_LEOS = 29_016;
        private static final int QUEEN_ANT = 29_001;
        private static final int LARVA = 29_002;
        private static final int NURSE = 29_003;
        private static final int COURT_GUARD = 29_005;
        private static final Location ENTRANCE_OF_CRUMA = new Location(17_253, 114_232, -3_440);
        private static final Location NEST_OF_ORFEN = new Location(43_728, 17_220, -4_342);
        private static final int ALIVE = 0;
        private static final Duration UNTIL_A_DEATH_IS_TOLD = Duration.ofSeconds(8);

        @Test
        void core_shouldCallItsGuardsBack_andKnowNoIntruderWhenItReturns() {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                begin(fight, "Core", "core_unlock", CORE, GUARDS_OF_CORE);
                try {
                    fight.require("seventeen guards stand around it", () -> guards() == 17);
                    fight.require("it knows of no intruder", () -> !isAttacked());
                    fight.act(() -> one(CORE).reduceCurrentHp(1, hero(fight), null));
                    fight.play(Duration.ofSeconds(1));
                    fight.require("until one strikes", RaidsOnCoreAndOrfen::isAttacked);
                    slay(fight, SUSCEPTOR);
                    fight.require("a guard falls", () -> guards() == 16);
                    fight.play(Duration.ofMinutes(5));
                    fight.require("its place stays empty for five minutes", () -> guards() == 16);
                    fight.play(Duration.ofMinutes(1));
                    fight.require("and is taken after six", () -> guards() == 17);

                    slay(fight, CORE);
                    fight.require("it is destroyed", () -> status(CORE) != ALIVE);
                    fight.require("and forgets the intruders", () -> !isAttacked());
                    fight.require("two cubes lead out", () -> standing(Set.of(CUBE)) == 2);
                    fight.act(() -> {
                        final TeleportHolder ways = TeleporterData.getInstance().getHolder(CUBE, "OTHER");
                        ways.doTeleport(hero(fight), one(CUBE), 1);
                        hero(fight).onTeleported();
                    });
                    fight.require("to the entrance", () -> hero(fight).isInsideRadius2D(ENTRANCE_OF_CRUMA, 300));
                    fight.require("the guards are gone", () -> guards() == 0);
                    fight.play(Duration.ofMinutes(15));
                    fight.require("and the cubes", () -> standing(Set.of(CUBE)) == 0);

                    fight.skip(
                            Duration.ofHours(GrandBossConfig.CORE_SPAWN_INTERVAL + GrandBossConfig.CORE_SPAWN_RANDOM));
                    fight.require(
                            "it returns with all of them",
                            () -> (status(CORE) == ALIVE) && (standing(Set.of(CORE)) == 1) && (guards() == 17));
                } finally {
                    fight.act(() -> forget(hero(fight)));
                }
            }));
        }

        @Test
        void orfen_shouldFleeToHerNest_andTheNextOneStayWhereSheCame() {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                begin(fight, "Orfen", "orfen_unlock", ORFEN, Set.of(RAIKEL_LEOS));
                try {
                    fight.require("four guards come with her", () -> standing(Set.of(RAIKEL_LEOS)) == 4);
                    fight.require("far from her nest", () -> !isInTheNest());
                    drive(fight, 0.6);
                    fight.require("below half of her life she flees there", RaidsOnCoreAndOrfen::isInTheNest);
                    fight.play(Duration.ofSeconds(11));
                    fight.require(
                            "and her guards follow",
                            () -> all(Set.of(RAIKEL_LEOS))
                                    .allMatch(guard -> guard.isInsideRadius2D(one(ORFEN), 3_000)));
                    fight.act(() -> Health.setHp(one(ORFEN), one(ORFEN).getMaxHp()));
                    fight.play(Duration.ofSeconds(11));
                    fight.require("healed she leaves it", () -> !isInTheNest());

                    slay(fight, RAIKEL_LEOS);
                    fight.require("a guard falls", () -> standing(Set.of(RAIKEL_LEOS)) == 3);
                    fight.play(Duration.ofMinutes(6));
                    fight.require("and is back after six minutes", () -> standing(Set.of(RAIKEL_LEOS)) == 4);

                    drive(fight, 0.6);
                    fight.require("she flees again", RaidsOnCoreAndOrfen::isInTheNest);
                    slay(fight, ORFEN);
                    fight.require("she is slain in her nest", () -> status(ORFEN) != ALIVE);
                    fight.require("her guards are gone", () -> standing(Set.of(RAIKEL_LEOS)) == 0);

                    fight.skip(Duration.ofHours(
                            GrandBossConfig.ORFEN_SPAWN_INTERVAL + GrandBossConfig.ORFEN_SPAWN_RANDOM));
                    fight.require(
                            "the next one comes with hers",
                            () -> (status(ORFEN) == ALIVE) && (standing(Set.of(RAIKEL_LEOS)) == 4));
                    final Location[] came = new Location[1];
                    fight.act(() -> came[0] = new Location(one(ORFEN)));
                    fight.play(Duration.ofSeconds(11));
                    fight.require(
                            "and does not leave the place at once",
                            () -> one(ORFEN).isInsideRadius2D(came[0], 1_000));
                } finally {
                    fight.act(() -> forget(hero(fight)));
                }
            }));
        }

        /** Whoever wounds the larva keeps the nurses from the queen. */
        @Test
        void queenAnt_shouldBeHealedAfterHerLarva_andTakeItWithHer() {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                begin(fight, "QueenAnt", "queen_unlock", QUEEN_ANT, Set.of(LARVA, NURSE, COURT_GUARD));
                try {
                    fight.require("six nurses", () -> standing(Set.of(NURSE)) == 6);
                    fight.require("eight guards of her court", () -> standing(Set.of(COURT_GUARD)) == 8);
                    fight.require("and her larva", () -> standing(Set.of(LARVA)) == 1);

                    fight.act(() -> {
                        one(LARVA).reduceCurrentHp(one(LARVA).getMaxHp() * 2.0, hero(fight), null);
                        Health.setHp(one(QUEEN_ANT), one(QUEEN_ANT).getMaxHp() / 2.0);
                    });
                    fight.require("no blow kills the larva", () -> standing(Set.of(LARVA)) == 1);
                    final double[] wounded = new double[2];
                    fight.act(() -> {
                        wounded[0] = one(LARVA).getCurrentHp();
                        wounded[1] = one(QUEEN_ANT).getMaxHp() / 2.0;
                    });
                    fight.play(Duration.ofSeconds(40));
                    fight.require("the nurses heal it", () -> one(LARVA).getCurrentHp() > (wounded[0] + 100));
                    fight.act(() -> Health.setHp(one(LARVA), one(LARVA).getMaxHp()));
                    fight.play(Duration.ofSeconds(40));
                    fight.require("and then her", () -> one(QUEEN_ANT).getCurrentHp() > (wounded[1] + 100));

                    slay(fight, QUEEN_ANT);
                    fight.require("she is slain", () -> status(QUEEN_ANT) != ALIVE);
                    fight.require("and nobody of hers is left", () -> standing(Set.of(LARVA, NURSE, COURT_GUARD)) == 0);
                    fight.skip(Duration.ofHours(
                            GrandBossConfig.QUEEN_ANT_SPAWN_INTERVAL + GrandBossConfig.QUEEN_ANT_SPAWN_RANDOM));
                    fight.require(
                            "the next one comes with all of them",
                            () -> (status(QUEEN_ANT) == ALIVE)
                                    && (standing(Set.of(LARVA)) == 1)
                                    && (standing(Set.of(NURSE)) == 6)
                                    && (standing(Set.of(COURT_GUARD)) == 8));
                } finally {
                    fight.act(() -> forget(hero(fight)));
                }
            }));
        }

        /** Whoever stands there has lived by the clock of the server, or was slain by another scene. */
        private void begin(RecordedFight fight, String script, String comes, int boss, Set<Integer> guards) {
            fight.act(() -> {
                // First, or the script brings back whoever is taken away.
                if (script(script) != null) {
                    script(script).cancelAllQuestTimers();
                }
                all(guards).forEach(Npc::deleteMe);
                all(Set.of(CUBE)).forEach(Npc::deleteMe);
                all(Set.of(boss)).forEach(Npc::deleteMe);
                callTheBoss(script, comes);
                final Player hero = fight.player("hero", PlayerClass.WARLORD, 50, 0);
                hero.setInvul(true);
                hero.teleToLocation(one(boss).getLocation(), 0, 0);
                hero.onTeleported();
            });
            fight.require("it is there", () -> status(boss) == ALIVE);
        }

        private static void drive(RecordedFight fight, double partOfHerLife) {
            fight.act(() -> one(ORFEN).reduceCurrentHp(one(ORFEN).getMaxHp() * partOfHerLife, hero(fight), null));
            fight.play(Duration.ofSeconds(1));
            fight.act(() -> hero(fight).onTeleported());
        }

        private static void slay(RecordedFight fight, int id) {
            fight.act(() -> one(id).reduceCurrentHp(one(id).getMaxHp() + 1, hero(fight), null));
            fight.play(UNTIL_A_DEATH_IS_TOLD);
        }

        private static boolean isInTheNest() {
            return one(ORFEN).isInsideRadius2D(NEST_OF_ORFEN, 1_000);
        }

        private static boolean isAttacked() {
            return ServerValue.named("Core", "attacked").get() == 1;
        }

        private static long guards() {
            return standing(GUARDS_OF_CORE);
        }

        private static long standing(Set<Integer> ids) {
            return all(ids).count();
        }

        private static Npc one(int id) {
            return all(Set.of(id)).findFirst().orElseThrow();
        }

        private static Stream<Npc> all(Set<Integer> ids) {
            return World.getVisibleObjects().stream()
                    .filter(object -> (object instanceof Npc npc) && !npc.isDead() && ids.contains(npc.getId()))
                    .map(Npc.class::cast)
                    .toList()
                    .stream();
        }

        private static int status(int boss) {
            return GrandBossManager.getInstance().getStatus(boss);
        }

        private static Quest script(String name) {
            return ScriptManager.getInstance().getScript(name);
        }
    }

    /** Sailren: a raid that leaves its beasts alone is put out, and the one that slays them all meets it. */
    @Nested
    @Order(3)
    class RaidsOnSailren {
        private static final int STATUE = 32_109;
        private static final int VELOCIRAPTOR = 22_218;
        private static final int PTEROSAUR = 22_199;
        private static final int TYRANNOSAURUS = 22_217;
        private static final int SAILREN = 29_065;
        private static final int CUBE = 32_107;
        private static final int GAZKH = 8_784;
        private static final int LAIR = 70_049;
        private static final Location ON_THE_ISLAND = new Location(23_664, -8_464, -1_345);
        private static final Set<Integer> BEASTS = Set.of(VELOCIRAPTOR, PTEROSAUR, TYRANNOSAURUS, SAILREN);
        private static final List<String> RAID = List.of("hero", "mate");
        private static final Duration UNTIL_A_DEATH_IS_TOLD = Duration.ofSeconds(4);

        @Test
        void lair_shouldBeReadyForTheNextRaid_whetherTheOneBeforeWaitedOrWon() {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                gather(fight);
                try {
                    fight.act(() -> {
                        assertThat(enter(fight, "late")).as("alone").isEqualTo("32109-01.html");
                        assertThat(enter(fight, "mate")).as("a member").isEqualTo("32109-03.html");
                        assertThat(enter(fight, "hero")).as("without gazkh").isEqualTo("32109-02.html");
                        fight.give(hero(fight), GAZKH, 2);
                    });
                    awaitTheFirst(fight);
                    slay(fight, VELOCIRAPTOR);
                    fight.require("one of them falls", () -> standing(VELOCIRAPTOR) == 2);
                    fight.play(Duration.ofMinutes(13));
                    fight.act(() -> arrive(fight));
                    fight.require(
                            "nobody strikes for ten minutes, and the raid is put out",
                            () -> RAID.stream().noneMatch(name -> isInside(fight, name)));
                    fight.require("with the beasts", () -> beasts() == 0);

                    awaitTheFirst(fight);
                    fight.act(() -> assertThat(enter(fight, "hero"))
                            .as("during the fight")
                            .isEqualTo("32109-05.html"));
                    slay(fight, VELOCIRAPTOR);
                    slay(fight, VELOCIRAPTOR);
                    fight.require("two do not call the next", () -> standing(PTEROSAUR) == 0);
                    slay(fight, VELOCIRAPTOR);
                    fight.require("three do", () -> standing(PTEROSAUR) == 1);
                    slay(fight, PTEROSAUR);
                    fight.require("and it the last", () -> standing(TYRANNOSAURUS) == 1);
                    slay(fight, TYRANNOSAURUS);
                    fight.require("then the lair is still", () -> beasts() == 0);
                    fight.play(Duration.ofMinutes(3));
                    fight.require("for three minutes", () -> standing(SAILREN) == 1);
                    fight.require(
                            "Sailren shows itself unharmed", () -> one(SAILREN).isInvul());
                    fight.play(Duration.ofSeconds(27));
                    fight.require("before it fights", () -> !one(SAILREN).isInvul());
                    slay(fight, SAILREN);
                    fight.require("it is slain, and a cube leads out", () -> standing(CUBE) == 1);
                    fight.act(() -> {
                        assertThat(enter(fight, "hero")).as("after its death").isEqualTo("32109-04.html");
                        script().onEvent("EXIT", one(CUBE), fight.creature("mate"));
                        arrive(fight);
                    });
                    fight.require("who wants to go", () -> !isInside(fight, "mate"));
                    fight.require("and nobody else", () -> isInside(fight, "hero"));
                    fight.play(Duration.ofMinutes(5));
                    fight.act(() -> arrive(fight));
                    fight.require(
                            "after five minutes the lair is empty",
                            () -> !isInside(fight, "hero") && (standing(CUBE) == 0));

                    fight.skip(Duration.ofHours(1));
                    fight.act(() -> fight.give(hero(fight), GAZKH, 1));
                    awaitTheFirst(fight);
                } finally {
                    leave(fight);
                }
            }));
        }

        @Test
        void raid_shouldPlanNothingAnyMore_whenItIsOver() {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                gather(fight);
                try {
                    fight.act(() -> fight.give(hero(fight), GAZKH, 1));
                    awaitTheFirst(fight);
                    fight.act(() -> {
                        final Npc stranger = Quest.addSpawn(TYRANNOSAURUS, ON_THE_ISLAND, false, 0);
                        stranger.reduceCurrentHp(stranger.getMaxHp() + 1, hero(fight), null);
                    });
                    fight.play(Duration.ofMinutes(5));
                    fight.require("a beast of the island is none of the raid", () -> beasts() == 3);
                    fight.act(() -> one(VELOCIRAPTOR).reduceCurrentHp(1, hero(fight), null));
                    for (int i = 0; i < 9; i++) {
                        fight.play(Duration.ofMinutes(5));
                        fight.act(() -> one(VELOCIRAPTOR).reduceCurrentHp(1, hero(fight), null));
                    }
                    for (int beast : List.of(VELOCIRAPTOR, VELOCIRAPTOR, VELOCIRAPTOR, PTEROSAUR, TYRANNOSAURUS)) {
                        slay(fight, beast);
                    }
                    fight.require("the time is not over yet", () -> isInside(fight, "hero"));
                    fight.play(Duration.ofMinutes(5));
                    fight.act(() -> arrive(fight));
                    fight.require("then the raid is put out", () -> !isInside(fight, "hero"));
                    fight.require("and the lair stays empty", () -> beasts() == 0);
                } finally {
                    leave(fight);
                }
            }));
        }

        private static void gather(RecordedFight fight) {
            fight.act(() -> {
                script().cancelAllQuestTimers();
                script().onEvent("CLEAR_STATUS", null, null);
                for (String name : List.of("hero", "mate", "late")) {
                    fight.player(name, PlayerClass.WARLORD, 80, 0).setInvul(true);
                }
                final Party party = new Party(hero(fight), PartyDistributionType.FINDERS_KEEPERS);
                hero(fight).setParty(party);
                fight.<Player>creature("mate").joinParty(party);
            });
        }

        private static void leave(RecordedFight fight) {
            fight.act(() -> {
                script().cancelAllQuestTimers();
                script().onEvent("TIME_OUT", null, null);
                RAID.forEach(name -> forget(fight.creature(name)));
            });
        }

        private static void awaitTheFirst(RecordedFight fight) {
            fight.act(() -> {
                assertThat(enter(fight, "hero")).isNull();
                arrive(fight);
            });
            fight.require("the leader takes the raid in", () -> RAID.stream().allMatch(name -> isInside(fight, name)));
            fight.require("nothing is there yet", () -> beasts() == 0);
            fight.play(Duration.ofSeconds(61));
            fight.require("three beasts come after a minute", () -> (standing(VELOCIRAPTOR) == 3) && (beasts() == 3));
        }

        /** Who is inside asks from there: the statue does not look where the one before it stands. */
        private static String enter(RecordedFight fight, String name) {
            final Npc statue = World.getNpc(STATUE);
            final List<String> group = RAID.contains(name) ? RAID : List.of(name);
            if (group.stream().noneMatch(each -> isInside(fight, each))) {
                group.forEach(each -> {
                    final Player player = fight.creature(each);
                    player.teleToLocation(statue.getLocation(), 0, 0);
                    player.onTeleported();
                });
            }
            return script().onEvent("ENTER", statue, fight.creature(name));
        }

        private static void slay(RecordedFight fight, int id) {
            fight.act(() -> one(id).reduceCurrentHp(one(id).getMaxHp() + 1, hero(fight), null));
            fight.play(UNTIL_A_DEATH_IS_TOLD);
        }

        private static void arrive(RecordedFight fight) {
            RAID.forEach(name -> fight.<Player>creature(name).onTeleported());
        }

        private static boolean isInside(RecordedFight fight, String name) {
            return ZoneManager.getInstance().getZoneById(LAIR).isInsideZone(fight.<Player>creature(name));
        }

        private static long beasts() {
            return BEASTS.stream().mapToLong(RaidsOnSailren::standing).sum();
        }

        private static long standing(int id) {
            return all(id).count();
        }

        private static Npc one(int id) {
            return all(id).findFirst().orElseThrow();
        }

        private static Stream<Npc> all(int id) {
            return ZoneManager.getInstance().getZoneById(LAIR).getCharactersInside().stream()
                    .filter(inside -> (inside instanceof Npc npc) && !npc.isDead() && (npc.getId() == id))
                    .map(Npc.class::cast)
                    .toList()
                    .stream();
        }

        private static Quest script() {
            return ScriptManager.getInstance().getScript("Sailren");
        }
    }

    /** Doctor Chaos: his golem goes when nobody fights it, and slain it keeps him away for days. */
    @Nested
    @Order(3)
    class RagesOfDoctorChaos {
        private static final int DOCTOR = 32_033;
        private static final int GOLEM = 25_512;
        private static final int CALM = 0;
        private static final Location FAR_AWAY = new Location(83_400, 147_943, -3_404);
        private static final Duration UNTIL_THE_GOLEM_STANDS = Duration.ofSeconds(18);

        @Test
        void doctor_shouldComeBack_whetherHisGolemIsLeftOrDestroyed() {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    if (script() != null) {
                        script().cancelAllQuestTimers();
                    }
                    all(DOCTOR).forEach(Npc::deleteMe);
                    all(GOLEM).forEach(Npc::deleteMe);
                    callTheBoss("DrChaos", "reset_drchaos");
                    fight.player("hero", PlayerClass.WARLORD, 50, 0).setInvul(true);
                    go(fight, FAR_AWAY);
                });
                try {
                    fight.play(Duration.ofMinutes(2));
                    fight.require("nobody troubles him", () -> (status() == CALM) && (standing(DOCTOR) == 1));
                    anger(fight);
                    fight.act(() -> go(fight, FAR_AWAY));
                    fight.play(Duration.ofMinutes(32));
                    fight.require(
                            "nobody strikes the golem for half an hour, and he is himself again",
                            () -> (status() == CALM) && (standing(DOCTOR) == 1) && (standing(GOLEM) == 0));
                    fight.play(Duration.ofMinutes(3));
                    fight.require("and stays alone", () -> (standing(DOCTOR) == 1) && (standing(GOLEM) == 0));

                    anger(fight);
                    fight.act(() -> {
                        all(GOLEM).forEach(Npc::deleteMe);
                        restartTheBoss("DrChaos");
                    });
                    fight.require("after a restart of the server the golem still stands", () -> standing(GOLEM) == 1);
                    final Location[] stood = new Location[1];
                    fight.act(() -> {
                        stood[0] = new Location(one(GOLEM));
                        one(GOLEM)
                                .teleToLocation(
                                        new Location(stood[0].getX() + 11_000, stood[0].getY(), stood[0].getZ()), 0, 0);
                    });
                    fight.play(Duration.ofSeconds(11));
                    fight.require("and is fetched from afar", () -> one(GOLEM).isInsideRadius2D(stood[0], 1_000));
                    fight.act(() -> one(GOLEM).reduceCurrentHp(one(GOLEM).getMaxHp() + 1, hero(fight), null));
                    fight.play(Duration.ofSeconds(8));
                    fight.require("the golem is destroyed", () -> (status() != CALM) && (standing(GOLEM) == 0));
                    fight.act(() -> go(fight, FAR_AWAY));
                    fight.play(Duration.ofMinutes(35));
                    fight.require("and he does not come in its place", () -> standing(DOCTOR) + standing(GOLEM) == 0);
                    fight.skip(Duration.ofHours(60));
                    fight.require(
                            "until his time has come",
                            () -> (status() == CALM) && (standing(DOCTOR) == 1) && (standing(GOLEM) == 0));
                } finally {
                    fight.act(() -> forget(hero(fight)));
                }
            }));
        }

        private static void anger(RecordedFight fight) {
            fight.act(() -> go(fight, one(DOCTOR).getLocation()));
            fight.play(Duration.ofSeconds(20));
            fight.require("he bears a guest for a while", () -> status() == CALM);
            fight.play(Duration.ofSeconds(12));
            fight.require("but not for half a minute", () -> (status() != CALM) && (standing(GOLEM) == 0));
            fight.play(UNTIL_THE_GOLEM_STANDS);
            fight.require("his golem takes his place", () -> (standing(GOLEM) == 1) && (standing(DOCTOR) == 0));
        }

        private static void go(RecordedFight fight, Location to) {
            hero(fight).teleToLocation(to, 0, 0);
            hero(fight).onTeleported();
        }

        private static int status() {
            return GrandBossManager.getInstance().getStatus(GOLEM);
        }

        private static long standing(int id) {
            return all(id).count();
        }

        private static Npc one(int id) {
            return all(id).findFirst().orElseThrow();
        }

        private static Stream<Npc> all(int id) {
            return World.getVisibleObjects().stream()
                    .filter(object -> (object instanceof Npc npc) && !npc.isDead() && (npc.getId() == id))
                    .map(Npc.class::cast)
                    .toList()
                    .stream();
        }

        private static Quest script() {
            return ScriptManager.getInstance().getScript("DrChaos");
        }
    }

    /** Queen Shyeed: while she lives her nest is strong, and whoever slays her takes that strength until she returns. */
    @Nested
    @Order(3)
    class ReignOfQueenShyeed {
        private static final int SHYEED = 25_671;
        private static final int REPLETE_POWER = 6_171;
        private static final int FURY_OF_MONSTERS = 200_103;
        private static final int FURY_SHOWN = 200_104;
        private static final int STRENGTH_OF_PLAYERS = 200_105;
        private static final Location IN_THE_NEST = new Location(79_634, -55_000, -6_104);

        @Test
        void nest_shouldFavourItsMonsters_andAfterHerDeathThePlayers_untilSheReturns() {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    queens().forEach(Npc::deleteMe);
                    ServerValue.named("QueenShyeed", "comesAt").set(0);
                    callTheBoss("QueenShyeed", "respawn");
                    final Player hero = fight.player("hero", PlayerClass.WARLORD, 80, 0);
                    hero.setInvul(true);
                    hero.teleToLocation(IN_THE_NEST, 0, 0);
                    hero.onTeleported();
                });
                try {
                    fight.require("she is there", () -> queens().count() == 1);
                    fight.require("and favours her monsters", () -> isFavoured(true, false));

                    fight.play(Duration.ofHours(3));
                    fight.require("she stays for three hours", () -> queens().count() == 0);
                    fight.require("and favours nobody when she goes", () -> isFavoured(false, false));

                    fight.skip(Duration.ofDays(1));
                    fight.play(Duration.ofSeconds(1));
                    fight.require("within a day she is back", () -> queens().count() == 1);
                    fight.require("with her favour", () -> isFavoured(true, false));
                    fight.act(() ->
                            queens().forEach(queen -> queen.reduceCurrentHp(queen.getMaxHp() + 1, hero(fight), null)));
                    fight.play(Duration.ofSeconds(8));
                    fight.require("her death gives it to the players", () -> isFavoured(false, true));
                    fight.require("who feel it", () -> hero(fight).isAffectedBySkill(REPLETE_POWER));

                    fight.skip(Duration.ofDays(1));
                    fight.play(Duration.ofSeconds(1));
                    fight.require("until she is back", () -> (queens().count() == 1) && isFavoured(true, false));
                } finally {
                    fight.act(() -> forget(hero(fight)));
                }
            }));
        }

        private static boolean isFavoured(boolean monsters, boolean players) {
            return (isOn(FURY_OF_MONSTERS) == monsters)
                    && (isOn(FURY_SHOWN) == monsters)
                    && (isOn(STRENGTH_OF_PLAYERS) == players);
        }

        private static boolean isOn(int zone) {
            return ZoneManager.getInstance().getZoneById(zone).isEnabled();
        }

        private static Stream<Npc> queens() {
            return World.getVisibleObjects().stream()
                    .filter(object -> (object instanceof Npc npc) && !npc.isDead() && (npc.getId() == SHYEED))
                    .map(Npc.class::cast)
                    .toList()
                    .stream();
        }
    }

    /** Anais lights a furnace at each quarter of his health, and a ward of the grail comes out of it. */
    @Nested
    @Order(3)
    class FightsWithAnais {
        private static final int ANAIS = 25_701;
        private static final int FURNACE = 18_915;
        private static final int WARD = 18_929;
        private static final int BURNING = 1;
        private static final int BURNT_OUT = 2;
        private static final Location BETWEEN_THE_FURNACES = new Location(112_798, -76_800, -10);

        @Test
        void furnaces_shouldBeLitOneAfterAnother_andAgainInTheNextFight() {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    npcs(ANAIS).forEach(Npc::deleteMe);
                    final Player hero = fight.player("hero", PlayerClass.WARLORD, 84, 0);
                    hero.setInvul(true);
                    hero.teleToLocation(BETWEEN_THE_FURNACES, 0, 0);
                    hero.onTeleported();
                });
                try {
                    for (int time = 0; time < 2; time++) {
                        fight.act(() -> {
                            npcs(FURNACE).forEach(furnace -> furnace.setDisplayEffect(0));
                            Quest.addSpawn(ANAIS, BETWEEN_THE_FURNACES, false, 0);
                        });
                        fight.play(Duration.ofSeconds(1));
                        for (int quarter = 0; quarter < 4; quarter++) {
                            final int lit = quarter + 1;
                            final double left = 1 - (quarter * 0.25) - 0.01;
                            fight.act(() -> {
                                final Npc anais = npcs(ANAIS).findFirst().orElseThrow();
                                Health.setHp(anais, anais.getMaxHp() * left);
                                anais.reduceCurrentHp(1, hero(fight), null);
                            });
                            fight.play(Duration.ofSeconds(4));
                            fight.require("one more furnace burns", () -> furnaces(BURNING) == 1);
                            fight.require(
                                    "and a ward comes out of it",
                                    () -> npcs(WARD).count() == 1);
                            fight.play(Duration.ofSeconds(21));
                            fight.require(
                                    "the ward goes with its fire",
                                    () -> npcs(WARD).count() == 0);
                            fight.require("which does not burn again", () -> furnaces(BURNT_OUT) == lit);
                        }
                        fight.act(() -> npcs(ANAIS).forEach(Npc::deleteMe));
                    }
                } finally {
                    fight.act(() -> forget(hero(fight)));
                }
            }));
        }

        private static long furnaces(int display) {
            return npcs(FURNACE)
                    .filter(furnace -> furnace.getDisplayEffect() == display)
                    .count();
        }

        private static Stream<Npc> npcs(int id) {
            return World.getVisibleObjects().stream()
                    .filter(object -> (object instanceof Npc npc) && !npc.isDead() && (npc.getId() == id))
                    .map(Npc.class::cast)
                    .toList()
                    .stream();
        }
    }

    /** Baium is woken twice: left alone he turns to stone again, and slain he is one another week. */
    @Nested
    @Order(3)
    class AwakeningsOfBaium {
        private static final int BAIUM = 29_020;
        private static final int STONE = 29_025;
        private static final int ARCHANGEL = 29_021;
        private static final int VORTEX = 31_862;
        private static final int CUBE = 31_842;
        private static final int BLOODED_FABRIC = 4_295;
        private static final int ASLEEP = 0;
        private static final int FIGHTING = 2;
        private static final int DEAD = 3;
        private static final Location ON_THE_ROOF = new Location(114_077, 15_882, 10_078);
        private static final Location BEFORE_BAIUM = new Location(115_910, 17_337, 10_105);
        private static final List<String> RAID = List.of("hero", "mate");
        /** The tremor, the gestures, the first victim, and the angels. */
        private static final Duration AWAKENING = Duration.ofSeconds(28);

        @Test
        void raid_shouldFindHimAsleepAgain_whetherItLeavesHimOrSlaysHim() {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    putToSleep();
                    for (String name : List.of("hero", "mate", "late")) {
                        final Player player = fight.player(name, PlayerClass.WARLORD, 80, 0);
                        player.setInvul(true);
                        player.teleToLocation(World.getNpc(VORTEX).getLocation(), 0, 0);
                        player.onTeleported();
                    }
                });
                try {
                    fight.act(() -> assertThat(enter(fight, "hero")).isEqualTo("31862-01.html"));
                    wake(fight);
                    fight.act(() -> {
                        fight.give(fight.creature("late"), BLOODED_FABRIC, 1);
                        assertThat(enter(fight, "late")).as("during the fight").isEqualTo("31862-02.html");
                    });
                    fight.require("who is late keeps the fabric", () -> count(fight, "late") == 1);

                    fight.play(Duration.ofMinutes(32));
                    fight.act(() -> arrive(fight));
                    fight.require(
                            "nobody strikes him for half an hour, and he is stone again",
                            () -> (status() == ASLEEP) && (standing(STONE) == 1) && (standing(BAIUM) == 0));
                    fight.require("without his angels", () -> standing(ARCHANGEL) == 0);
                    fight.require("and without the raid", () -> RAID.stream().noneMatch(name -> isInside(fight, name)));

                    wake(fight);
                    fight.act(() -> {
                        final Npc baium = World.getNpc(BAIUM);
                        baium.reduceCurrentHp(baium.getMaxHp() + 1, hero(fight), null);
                    });
                    fight.play(Duration.ofSeconds(8));
                    fight.require("he is slain", () -> status() == DEAD);
                    fight.act(() -> {
                        assertThat(enter(fight, "late")).as("after his death").isEqualTo("31862-03.html");
                        script().onEvent("EXIT", World.getNpc(CUBE), fight.creature("mate"));
                        arrive(fight);
                    });
                    fight.require("a cube leads out", () -> !isInside(fight, "mate"));
                    fight.require("who wants to go", () -> isInside(fight, "hero"));
                    fight.play(Duration.ofMinutes(15));
                    fight.act(() -> arrive(fight));
                    fight.require("after a quarter of an hour everybody is out", () -> !isInside(fight, "hero"));
                    fight.require("with the cube and the angels", () -> standing(CUBE) + standing(ARCHANGEL) == 0);
                    fight.require("and he does not stand there yet", () -> standing(STONE) == 0);

                    fight.skip(Duration.ofHours(
                            GrandBossConfig.BAIUM_SPAWN_INTERVAL + GrandBossConfig.BAIUM_SPAWN_RANDOM));
                    fight.require("until his time has come", () -> (status() == ASLEEP) && (standing(STONE) == 1));
                    fight.act(() -> assertThat(enter(fight, "late")).isNull());
                    fight.require("for who has kept the fabric", () -> isInside(fight, "late"));
                } finally {
                    fight.act(() -> {
                        putToSleep();
                        RAID.forEach(name -> forget(fight.creature(name)));
                    });
                }
            }));
        }

        /** Whatever another scene has left on the roof. */
        private static void putToSleep() {
            script().cancelAllQuestTimers();
            script().onEvent("CLEAR_ZONE", null, null);
            script().onEvent("CLEAR_STATUS", null, null);
        }

        private static void wake(RecordedFight fight) {
            fight.act(() -> RAID.forEach(name -> {
                fight.give(fight.creature(name), BLOODED_FABRIC, 1);
                assertThat(enter(fight, name)).isNull();
            }));
            fight.require(
                    "the raid is on the roof",
                    () -> RAID.stream()
                            .allMatch(name -> fight.<Player>creature(name).isInsideRadius2D(ON_THE_ROOF, 300)));
            fight.require("for a fabric each", () -> RAID.stream().allMatch(name -> count(fight, name) == 0));
            fight.act(() -> script().onEvent("WAKE_UP", World.getNpc(STONE), hero(fight)));
            fight.require(
                    "he wakes up", () -> (status() == FIGHTING) && (standing(BAIUM) == 1) && (standing(STONE) == 0));
            fight.play(Duration.ofSeconds(17));
            fight.act(() -> arrive(fight));
            fight.require("who woke him is taken before him", () -> hero(fight).isInsideRadius2D(BEFORE_BAIUM, 300));
            fight.play(AWAKENING.minusSeconds(17));
            fight.require("five angels come", () -> standing(ARCHANGEL) == 5);
            fight.play(Duration.ofSeconds(5));
            fight.require("and he fights", () -> World.getNpc(BAIUM).isInCombat());
        }

        private static String enter(RecordedFight fight, String name) {
            final Player player = fight.creature(name);
            final String page = script().onEvent("ENTER", World.getNpc(VORTEX), player);
            player.onTeleported();
            return page;
        }

        private static void arrive(RecordedFight fight) {
            RAID.forEach(name -> fight.<Player>creature(name).onTeleported());
        }

        private static boolean isInside(RecordedFight fight, String name) {
            return fight.<Player>creature(name).getZ() > ON_THE_ROOF.getZ() - 500;
        }

        private static long count(RecordedFight fight, String name) {
            return fight.<Player>creature(name).getInventory().getInventoryItemCount(BLOODED_FABRIC, -1);
        }

        private static long standing(int id) {
            return World.getVisibleObjects().stream()
                    .filter(object -> (object instanceof Npc npc) && (npc.getId() == id) && !npc.isDead())
                    .count();
        }

        private static int status() {
            return GrandBossManager.getInstance().getStatus(BAIUM);
        }

        private static Quest script() {
            return ScriptManager.getInstance().getScript("Baium");
        }
    }

    /** #676: the cube left the player inside the instance. The whole run is played, from the alarm to that cube. */
    @Nested
    @Order(3)
    class RunOfTheLastImperialTomb {
        private static final int GUIDE = 32_011;
        private static final int CUBE = 29_061;
        private static final int ALARM = 18_328;
        private static final int CHOIR_PLAYER = 18_339;
        private static final int FRINTEZZA = 29_045;
        private static final int FIRST_SCARLET = 29_046;
        private static final int SECOND_SCARLET = 29_047;
        private static final int DOOR_OF_THE_FIRST_ROOM = 17_130_051;
        private static final int DOOR_OF_THE_FIRST_ROUTE = 17_130_042;
        private static final int DOOR_OF_THE_SECOND_ROOM = 17_130_061;
        private static final int DOOR_OF_THE_SECOND_ROUTE = 17_130_045;
        private static final int OUTSIDE = 0;

        @Test
        void frintezza_shouldDieWithTheSecondScarlet_andLetThePlayersOut() {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = new InstanceWorld[1];
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.WARRIOR, 0);
                    hero.setAccessLevel(100);
                    ScriptManager.getInstance()
                            .getScript("LastImperialTomb")
                            .onTalk(new Npc(NpcData.getInstance().getTemplate(GUIDE)), hero);
                    hero.onTeleported();
                    hero.setAccessLevel(0);
                    hero.setInvul(true);
                    run[0] = InstanceManager.getInstance().getWorld(hero);
                });
                try {
                    fight.require("the first room is closed", () -> !isOpen(run[0], DOOR_OF_THE_FIRST_ROOM));
                    kill(fight, run[0], ALARM);
                    fight.require("the alarm opens the first room", () -> isOpen(run[0], DOOR_OF_THE_FIRST_ROOM));
                    fight.require("the way on is closed", () -> !isOpen(run[0], DOOR_OF_THE_FIRST_ROUTE));
                    kill(fight, run[0], 18_329, 18_330, 18_331, 18_332, 18_333);
                    fight.require("the first route is open", () -> isOpen(run[0], DOOR_OF_THE_FIRST_ROUTE));
                    fight.require("the choir is closed", () -> !isOpen(run[0], DOOR_OF_THE_SECOND_ROOM));
                    kill(fight, run[0], CHOIR_PLAYER);
                    fight.require("the choir comes out", () -> isOpen(run[0], DOOR_OF_THE_SECOND_ROOM));
                    fight.require("the second route is closed", () -> !isOpen(run[0], DOOR_OF_THE_SECOND_ROUTE));
                    kill(fight, run[0], 18_334, 18_335, 18_336, 18_337, 18_338);
                    fight.require("the second route is open", () -> isOpen(run[0], DOOR_OF_THE_SECOND_ROUTE));

                    fight.play(Duration.ofMinutes(9));
                    fight.require("Frintezza waits ten minutes", () -> alive(run[0], FRINTEZZA) == 0);
                    fight.play(Duration.ofMinutes(1).plusSeconds(20));
                    fight.require("the doors shut before the fight", () -> !isOpen(run[0], DOOR_OF_THE_SECOND_ROUTE));
                    fight.playUntil(() -> alive(run[0], FIRST_SCARLET) == 1);
                    fight.playUntil(() -> !only(run[0], FIRST_SCARLET).isInvul());
                    fight.require(
                            "the player may move again", () -> !hero(fight).isImmobilized());
                    fight.require(
                            "Frintezza cannot be hurt",
                            () -> only(run[0], FRINTEZZA).isInvul());
                    fight.require("four portraits hang there", () -> alive(run[0], 29_048, 29_049) == 4);
                    fight.play(Duration.ofSeconds(25));
                    fight.require("demons come out of the portraits", () -> alive(run[0], 29_050, 29_051) > 0);

                    fight.act(() -> hurtTo(run[0], fight, 0.79));
                    fight.play(Duration.ofSeconds(10));
                    fight.act(() -> hurtTo(run[0], fight, 0.19));
                    fight.playUntil(() -> alive(run[0], SECOND_SCARLET) == 1);
                    fight.playUntil(() -> !only(run[0], SECOND_SCARLET).isInvul());
                    fight.require("the first Scarlet is gone", () -> alive(run[0], FIRST_SCARLET) == 0);
                    fight.require(
                            "the player may move in the second fight",
                            () -> !hero(fight).isImmobilized());

                    kill(fight, run[0], SECOND_SCARLET);
                    fight.playUntil(() -> alive(run[0], FRINTEZZA) == 0);
                    fight.playUntil(() -> isOpen(run[0], DOOR_OF_THE_SECOND_ROUTE));
                    fight.require("the doors open again", () -> isOpen(run[0], DOOR_OF_THE_FIRST_ROOM));
                    fight.require("no demon is left", () -> alive(run[0], 29_050, 29_051) == 0);
                    fight.require("the player may go", () -> !hero(fight).isImmobilized());
                    fight.act(() -> {
                        ScriptManager.getInstance()
                                .getScript("LastImperialTomb")
                                .onTalk(only(run[0], CUBE), hero(fight));
                        hero(fight).onTeleported();
                    });
                    fight.require("the cube leads out", () -> hero(fight).getInstanceId() == OUTSIDE);
                } finally {
                    fight.act(() -> {
                        InstanceManager.getInstance().destroyInstance(run[0].getInstanceId());
                        forget(hero(fight));
                    });
                }
            }));
        }

        private static boolean isOpen(InstanceWorld run, int door) {
            return run.getDoor(door).isOpen();
        }

        private static int alive(InstanceWorld run, int... ids) {
            return run.getAliveNpcs(ids).size();
        }

        private static Npc only(InstanceWorld run, int id) {
            return run.getAliveNpcs(id).getFirst();
        }

        private static void kill(RecordedFight fight, InstanceWorld run, int... ids) {
            fight.act(() ->
                    run.getAliveNpcs(ids).forEach(npc -> npc.reduceCurrentHp(npc.getMaxHp() + 1, hero(fight), null)));
            // A script hears of a kill some seconds later.
            fight.play(Duration.ofSeconds(8));
        }

        private static void hurtTo(InstanceWorld run, RecordedFight fight, double part) {
            final Npc scarlet = only(run, FIRST_SCARLET);
            scarlet.reduceCurrentHp(scarlet.getCurrentHp() - (scarlet.getMaxHp() * part), hero(fight), null);
        }
    }

    /** Two raids: the first one wins, the second one leaves him alone. */
    @Nested
    @Order(3)
    class RaidsOfBeleth {
        private static final int BELETH = 29_118;
        private static final int FALSE_BELETH = 29_119;
        private static final int COFFIN = 32_470;
        private static final int RING = 10_314;
        private static final int CHAMBER = 12_018;
        private static final int ENTRANCE = 20_240_001;
        private static final int WAY_TO_THE_COFFIN = 20_240_002;
        private static final Location IN_THE_CHAMBER = new Location(16_342, 209_557, -9_352);
        private static final int ALIVE = 0;
        private static final int ENTERED = 1;
        private static final int FIGHTING = 2;
        private static final int DEAD = 3;
        private static final int WAVES = 5;

        @Test
        void beleth_shouldGiveOneRing_andOpenHisChamberToTheNextRaid() {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    fight.player("hero", PlayerClass.WARRIOR, 0).setInvul(true);
                    script().notifyEvent("BELETH_UNLOCK", null, null);
                });
                try {
                    enter(fight);
                    fight.require("the entrance is open while the raid gathers", () -> isOpen(ENTRANCE));
                    fight.play(Duration.ofMinutes(5).plusSeconds(20));
                    fight.require("the entrance is shut", () -> !isOpen(ENTRANCE));
                    fight.require("the player looks on", () -> hero(fight).isImmobilized());
                    fight.play(Duration.ofSeconds(70));
                    fight.require("the player may move", () -> !hero(fight).isImmobilized());
                    for (int wave = 1; wave <= WAVES; wave++) {
                        final int now = wave;
                        fight.play(Duration.ofSeconds(62));
                        fight.require("wave %d of false Beleths".formatted(now), () -> count(FALSE_BELETH) == 32);
                        fight.require("the real one does not show himself yet", () -> count(BELETH) == 0);
                        fight.act(() -> strikeDown(fight, FALSE_BELETH));
                        fight.play(Duration.ofSeconds(8));
                        fight.require("they are gone after wave %d".formatted(now), () -> count(FALSE_BELETH) == 0);
                    }
                    fight.play(Duration.ofSeconds(62));
                    fight.require("the real one comes", () -> count(BELETH) == 1);
                    fight.act(() -> strikeDown(fight, BELETH));
                    fight.require("his death is recorded at once", () -> status() == DEAD);
                    fight.play(Duration.ofSeconds(40));
                    fight.require("the way to the coffin is open", () -> isOpen(WAY_TO_THE_COFFIN));
                    fight.require("the player may go there", () -> !hero(fight).isImmobilized());
                    fight.act(() -> {
                        talkToTheCoffin(fight);
                        talkToTheCoffin(fight);
                    });
                    fight.require(
                            "there is one ring",
                            () -> hero(fight).getInventory().getInventoryItemCount(RING, -1) == 1);

                    fight.act(() -> {
                        hero(fight).teleToLocation(TeleportWhereType.TOWN);
                        hero(fight).onTeleported();
                        script().notifyEvent("BELETH_UNLOCK", null, null);
                    });
                    fight.require("he is back and his entrance is open", () -> (status() == ALIVE) && isOpen(ENTRANCE));
                    enter(fight);
                    fight.require("the coffin of the last raid is gone", () -> count(COFFIN) == 0);
                    fight.play(Duration.ofMinutes(8));
                    fight.require("the second raid meets false Beleths", () -> count(FALSE_BELETH) == 32);
                    fight.play(Duration.ofMinutes(17));
                    fight.require("nobody fights, so he is asleep again", () -> status() == ALIVE);
                    fight.require("nothing is left of the raid", () -> count(FALSE_BELETH) == 0);
                    fight.require("the players are out", () -> !chamber().isInsideZone(hero(fight)));
                    fight.require("the next raid may enter", () -> isOpen(ENTRANCE));
                } finally {
                    fight.act(() -> {
                        script().cancelAllQuestTimers();
                        chamber().getCharactersInside().stream()
                                .filter(Npc.class::isInstance)
                                .forEach(npc -> ((Npc) npc).deleteMe());
                        GrandBossManager.getInstance().setStatus(BELETH, ALIVE);
                        forget(hero(fight));
                    });
                }
            }));
        }

        private static void enter(RecordedFight fight) {
            fight.act(() -> {
                GrandBossManager.getInstance().setStatus(BELETH, ENTERED);
                chamber().allowPlayerEntry(hero(fight), 30);
                hero(fight).teleToLocation(IN_THE_CHAMBER);
                hero(fight).onTeleported();
            });
            fight.play(Duration.ofSeconds(1));
            fight.require("the raid has begun", () -> status() == FIGHTING);
        }

        private static void strikeDown(RecordedFight fight, int id) {
            World.getVisibleObjects().stream()
                    .filter(object -> (object instanceof Npc npc) && (npc.getId() == id) && !npc.isDead())
                    .map(Npc.class::cast)
                    .toList()
                    .forEach(npc -> npc.reduceCurrentHp(npc.getMaxHp() + 1, hero(fight), null));
        }

        private static void talkToTheCoffin(RecordedFight fight) {
            script().onTalk(new Npc(NpcData.getInstance().getTemplate(COFFIN)), hero(fight));
        }

        private static long count(int id) {
            return World.getVisibleObjects().stream()
                    .filter(object -> (object instanceof Npc npc) && (npc.getId() == id) && !npc.isDead())
                    .count();
        }

        private static int status() {
            return GrandBossManager.getInstance().getStatus(BELETH);
        }

        private static boolean isOpen(int door) {
            return DoorData.getInstance().getDoor(door).isOpen();
        }

        private static BossZone chamber() {
            return ZoneManager.getInstance().getZoneById(CHAMBER, BossZone.class);
        }

        private static Quest script() {
            return ScriptManager.getInstance().getScript("Beleth");
        }
    }

    /** The Conquerors' Sepulcher from the statue to the goblet, and the same party again an hour later. */
    @Nested
    @Order(3)
    class RunsOfTheFourSepulchers {
        private static final int STATUE = 31_921;
        private static final int SEPULCHER = 200_221;
        private static final int[] GATEKEEPERS = {31_925, 31_926, 31_927, 31_928, 31_929};
        private static final int[] GATES = {25_150_012, 25_150_013, 25_150_014, 25_150_015, 25_150_016};
        private static final int MYSTERIOUS_CHEST = 31_468;
        private static final int KEY_CHEST = 31_467;
        private static final int TELEPORTER = 31_452;
        private static final int REWARD_CHEST = 18_256;
        private static final int CONQUEROR = 25_346;
        private static final int ENTRANCE_PASS = 7_075;
        private static final int USED_PASS = 7_261;
        private static final int CHAPEL_KEY = 7_260;
        private static final int GOBLET = 7_256;
        private static final List<String> PARTY = List.of("hero", "second", "third", "fourth");

        @Test
        void party_shouldWinAGoblet_andFindTheSepulcherFromItsBeginning_anHourLater() {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    final Quest goblets = ScriptManager.getInstance().getScript("Q00620_FourGoblets");
                    Party party = null;
                    for (String name : PARTY) {
                        final Player member = fight.player(name, PlayerClass.WARRIOR, 0);
                        member.setInvul(true);
                        goblets.newQuestState(member).setState(State.STARTED);
                        fight.give(member, ENTRANCE_PASS, 2);
                        if (party == null) {
                            party = new Party(member, PartyDistributionType.FINDERS_KEEPERS);
                            member.setParty(party);
                        } else {
                            member.joinParty(party);
                        }
                    }
                    gather(fight);
                });
                try {
                    fight.act(() -> talk(fight, statue(), "ENTER"));
                    fight.require(
                            "nobody enters before the hour", () -> !sepulcher().hasPlayersInside());

                    fight.play(Duration.ofMinutes(56));
                    fight.act(() -> talk(fight, statue(), "ENTER"));
                    fight.require("the party is in", () -> membersInside(fight) == PARTY.size());
                    fight.require("a pass is taken from each", () -> held(fight, ENTRANCE_PASS) == PARTY.size());
                    fight.require("a used one is given to each", () -> held(fight, USED_PASS) == PARTY.size());
                    fight.play(Duration.ofMinutes(4).plusSeconds(5));
                    for (int room = 0; room < GATES.length; room++) {
                        clearTheRoom(fight);
                        passTheGate(fight, room);
                    }
                    fight.playUntil(() -> !inside(CONQUEROR).isEmpty());
                    fight.act(() -> strikeDown(fight, inside(CONQUEROR)));
                    fight.play(Duration.ofSeconds(10));
                    fight.require("the goblet is with who is near", () -> held(fight, GOBLET) >= 1);
                    fight.require(
                            "the way out is there", () -> inside(TELEPORTER).size() == 1);
                    fight.require(
                            "so are the chests", () -> !inside(REWARD_CHEST).isEmpty());

                    fight.play(Duration.ofMinutes(50));
                    fight.require(
                            "the time is over for everybody", () -> !sepulcher().hasPlayersInside());
                    fight.act(() -> gather(fight));
                    waitForTheHour(fight);
                    fight.act(() -> talk(fight, statue(), "ENTER"));
                    fight.require("the party is in again", () -> membersInside(fight) == PARTY.size());
                    fight.require(
                            "nothing of the first run is left",
                            () -> inside(REWARD_CHEST, TELEPORTER).isEmpty());
                    fight.require(
                            "every gate is shut", () -> IntStream.of(GATES).noneMatch(gate -> isOpen(gate)));
                    fight.play(Duration.ofMinutes(5));
                    clearTheRoom(fight);
                    passTheGate(fight, 0);
                } finally {
                    fight.act(() -> {
                        script().cancelAllQuestTimers();
                        inside(MYSTERIOUS_CHEST, KEY_CHEST, TELEPORTER).forEach(Npc::deleteMe);
                        monsters().forEach(Npc::deleteMe);
                        PARTY.forEach(name -> forget(fight.creature(name)));
                    });
                }
            }));
        }

        /** Until there is a key: a monster that comes later is struck down too, and a petrified one once it can be. */
        private static void clearTheRoom(RecordedFight fight) {
            fight.require(
                    "a chest calls the monsters", () -> inside(MYSTERIOUS_CHEST).size() == 1);
            fight.act(() -> script().onFirstTalk(inside(MYSTERIOUS_CHEST).getFirst(), hero(fight)));
            fight.require("they have come", () -> !monsters().isEmpty());
            final boolean[] key = new boolean[1];
            for (int step = 0; (step < 100) && !key[0]; step++) {
                fight.act(() -> strikeDown(fight, monsters()));
                fight.play(Duration.ofSeconds(6));
                fight.act(() -> key[0] = !inside(KEY_CHEST).isEmpty());
            }
            fight.require("there is a key", () -> inside(KEY_CHEST).size() == 1);
            fight.act(() -> script().onFirstTalk(inside(KEY_CHEST).getFirst(), hero(fight)));
            fight.require("the hero has it", () -> held(fight, CHAPEL_KEY) == 1);
        }

        private static void passTheGate(RecordedFight fight, int room) {
            fight.require("the gate %d is shut".formatted(room + 1), () -> !isOpen(GATES[room]));
            fight.act(() -> talk(fight, inside(GATEKEEPERS[room]).getFirst(), "OPEN_GATE"));
            fight.require("the gate %d opens".formatted(room + 1), () -> isOpen(GATES[room]));
            fight.play(Duration.ofSeconds(16));
            fight.require("and shuts behind them", () -> !isOpen(GATES[room]));
        }

        private static void waitForTheHour(RecordedFight fight) {
            final int[] minute = new int[1];
            for (int waited = 0; waited < 60; waited++) {
                fight.act(() -> minute[0] = (int) (ClockBridge.wallMillis() / 60_000 % 60));
                if (minute[0] >= 55) {
                    return;
                }
                fight.play(Duration.ofMinutes(1));
            }
        }

        private static void gather(RecordedFight fight) {
            for (String name : PARTY) {
                final Player member = fight.creature(name);
                member.teleToLocation(181_000, -85_595, -7_200);
                member.onTeleported();
            }
        }

        private static void talk(RecordedFight fight, Npc npc, String event) {
            script().onEvent(event, npc, hero(fight));
            for (String name : PARTY) {
                ((Player) fight.creature(name)).onTeleported();
            }
        }

        private static void strikeDown(RecordedFight fight, List<Npc> npcs) {
            npcs.forEach(npc -> npc.reduceCurrentHp(npc.getMaxHp() + 1, hero(fight), null));
        }

        private static Npc statue() {
            return World.getNpc(STATUE);
        }

        private static List<Npc> monsters() {
            return sepulcher().getCharactersInside().stream()
                    .filter(Monster.class::isInstance)
                    .map(Npc.class::cast)
                    .filter(npc -> !npc.isDead())
                    .toList();
        }

        private static List<Npc> inside(int... ids) {
            return sepulcher().getCharactersInside().stream()
                    .filter(Npc.class::isInstance)
                    .map(Npc.class::cast)
                    .filter(npc -> !npc.isDead() && IntStream.of(ids).anyMatch(id -> id == npc.getId()))
                    .toList();
        }

        private static long membersInside(RecordedFight fight) {
            return PARTY.stream()
                    .filter(name -> sepulcher().isCharacterInZone(fight.creature(name)))
                    .count();
        }

        private static long held(RecordedFight fight, int item) {
            return PARTY.stream()
                    .mapToLong(name ->
                            ((Player) fight.creature(name)).getInventory().getInventoryItemCount(item, -1))
                    .sum();
        }

        private static boolean isOpen(int door) {
            return DoorData.getInstance().getDoor(door).isOpen();
        }

        private static ZoneType sepulcher() {
            return ZoneManager.getInstance().getZoneById(SEPULCHER);
        }

        private static Quest script() {
            return ScriptManager.getInstance().getScript("FourSepulchers");
        }
    }

    /** Tully's Workshop: its doors, the seventh floor and what Tully leaves behind him. */
    @Nested
    @Order(3)
    class TullysWorkshop {
        private static final int DOORMAN = 18_445;
        private static final int[] HIS_DOORS = {19_260_001, 19_260_002};
        private static final int[] FOLLOWERS = {25_600, 25_601, 25_602};
        private static final int CUBE = 32_467;
        private static final Location SEVENTH_FLOOR = new Location(-12_501, 281_397, -11_936);
        private static final int EIGHTH_FLOOR = -10_492;
        private static final int TULLY = 25_544;
        private static final Location HIS_ROOM = new Location(-12_557, 273_901, -9_000);
        private static final int[] DOORS_OF_HIS_ROOM = {19_260_051, 19_260_052};
        private static final int CONTRAPTION = 32_371;
        private static final int TOMBSTONE = 32_344;
        private static final int[] MEDALS = {10_427, 10_428, 10_429, 10_430, 10_431};

        @Test
        void doorman_shouldOpenItsDoors_andShutThemTwoMinutesLater() {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.WARRIOR, 0);
                    script().onEvent("open", World.getNpc(DOORMAN), hero);
                });
                fight.require("the doors are open", () -> areOpen(HIS_DOORS));
                fight.play(Duration.ofSeconds(125));
                fight.require(
                        "the doors are shut", () -> IntStream.of(HIS_DOORS).noneMatch(door -> areOpen(door)));
            }));
        }

        @Test
        void seventhFloor_shouldLetThePlayersOut_onceItsMastersAreDead() {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    moveTo(fight.player("hero", PlayerClass.WARRIOR, 0), SEVENTH_FLOOR);
                    hero(fight).setInvul(true);
                });
                try {
                    fight.require(
                            "three masters are there",
                            () -> seen(fight, FOLLOWERS).size() == 3);
                    fight.act(() -> seen(fight, FOLLOWERS)
                            .forEach(npc -> npc.reduceCurrentHp(npc.getMaxHp() + 1, hero(fight), null)));
                    fight.play(Duration.ofSeconds(70));
                    fight.require(
                            "the cube is on their floor",
                            () -> seen(fight, CUBE).size() == 1);
                    fight.act(() ->
                            moveTo(hero(fight), seen(fight, CUBE).getFirst().getLocation()));
                    fight.play(Duration.ofMinutes(10));
                    fight.act(() -> hero(fight).onTeleported());
                    fight.require(
                            "it takes whoever stands near it to the eighth",
                            () -> hero(fight).getZ() > EIGHTH_FLOOR - 100);
                    fight.play(Duration.ofMinutes(2).plusSeconds(5));
                    fight.act(() -> moveTo(hero(fight), SEVENTH_FLOOR));
                    fight.require(
                            "the masters are back", () -> seen(fight, FOLLOWERS).size() == 3);
                } finally {
                    fight.act(() -> forget(hero(fight)));
                }
            }));
        }

        @Test
        void tully_shouldLeaveFiveMedals_whichOpenTheWayOut() {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final List<String> names = List.of("hero", "second", "third", "fourth", "fifth");
                fight.act(() -> {
                    Party party = null;
                    for (String name : names) {
                        final Player member = fight.player(name, PlayerClass.WARRIOR, 0);
                        member.setInvul(true);
                        moveTo(member, HIS_ROOM);
                        if (party == null) {
                            party = new Party(member, PartyDistributionType.FINDERS_KEEPERS);
                            member.setParty(party);
                        } else {
                            member.joinParty(party);
                        }
                    }
                    final Npc tully = Quest.addSpawn(TULLY, HIS_ROOM);
                    tully.reduceCurrentHp(tully.getMaxHp() + 1, hero(fight), null);
                });
                try {
                    fight.play(Duration.ofSeconds(10));
                    fight.require("his room is open", () -> areOpen(DOORS_OF_HIS_ROOM));
                    // They fight the golems first, and the detonator gives them ten minutes.
                    fight.play(Duration.ofMinutes(2));
                    fight.require(
                            "five contraptions wait",
                            () -> seen(fight, CONTRAPTION).size() == MEDALS.length);
                    fight.act(() -> {
                        final List<Npc> contraptions = seen(fight, CONTRAPTION);
                        for (int i = 0; i < names.size(); i++) {
                            script().onEvent("take_reward", contraptions.get(i), fight.creature(names.get(i)));
                        }
                    });
                    fight.require(
                            "each of the five has its own medal",
                            () -> IntStream.of(MEDALS)
                                    .allMatch(medal -> names.stream()
                                                    .mapToLong(name -> ((Player) fight.creature(name))
                                                            .getInventory()
                                                            .getInventoryItemCount(medal, -1))
                                                    .sum()
                                            == 1));
                    fight.act(() -> {
                        final Npc tombstone = seen(fight, TOMBSTONE).getFirst();
                        names.forEach(name -> moveTo(fight.creature(name), tombstone.getLocation()));
                        script().onTalk(tombstone, hero(fight));
                        names.forEach(name -> ((Player) fight.creature(name)).onTeleported());
                    });
                    fight.require(
                            "they are out",
                            () -> names.stream()
                                    .allMatch(name ->
                                            ((Player) fight.creature(name)).isInsideRadius2D(26_612, 248_567, 0, 200)));
                } finally {
                    fight.act(() -> names.forEach(name -> forget(fight.creature(name))));
                }
            }));
        }

        private static void moveTo(Player player, Location place) {
            player.teleToLocation(place);
            player.onTeleported();
        }

        private static boolean areOpen(int... doors) {
            return IntStream.of(doors)
                    .allMatch(door -> DoorData.getInstance().getDoor(door).isOpen());
        }

        /** On the floor of the hero: a player sees through the ceilings, and each floor has a cube of its own. */
        private static List<Npc> seen(RecordedFight fight, int... ids) {
            return World.getVisibleObjects(hero(fight), Npc.class).stream()
                    .filter(npc -> !npc.isDead()
                            && (Math.abs(npc.getZ() - hero(fight).getZ()) < 700)
                            && IntStream.of(ids).anyMatch(id -> id == npc.getId()))
                    .toList();
        }

        private static Quest script() {
            return ScriptManager.getInstance().getScript("TullyWorkshop");
        }
    }

    /** The Monastery of Silence: both tombs, Etis van Etina, the way out and in again. */
    @Nested
    @Order(3)
    class RunOfTheMonasteryOfSilence {
        private static final int ODD_GLOBE = 32_815;
        private static final int ERIS = 32_792;
        private static final int ELCADIA = 32_787;
        private static final int ETIS = 18_949;
        private static final int[] GUARDIANS_OF_SOLINA = {18_952, 18_953, 18_954, 18_955};
        private static final int[] GUARDIANS_OF_THE_TOMB = {18_956, 18_957, 18_958, 18_959};
        private static final int A_DOOR_OF_THE_ROOMS = 21_100_001;
        private static final int[] DOORS_BEFORE_THE_TOMB = {21_100_101, 21_100_102, 21_100_103, 21_100_104};
        private static final int DOOR_OF_THE_TOMB = 21_100_018;
        /** Scroll, shield, sword and staff, each with what is done with it. */
        private static final Map<Integer, String> RELICS =
                Map.of(17_228, "USE_SCROLL", 17_229, "USE_SHIELD", 17_230, "USE_SWORD", 17_231, "USE_STAFF");

        @Test
        void player_shouldPassBothTombs_andLeaveWithElcadiaAfterTheDeathOfEtis() {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = new InstanceWorld[1];
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.WARRIOR, 0);
                    hero.setInvul(true);
                    start("Q10295_SevenSignsSolinasTomb", hero).setCond(1);
                    start("Q10296_SevenSignsOneWhoSeeksThePowerOfTheSeal", hero).setCond(2);
                    RELICS.keySet().forEach(relic -> fight.give(hero, relic, 1));
                    run[0] = enter(hero);
                });
                try {
                    fight.play(Duration.ofSeconds(2));
                    fight.require("Elcadia comes along", () -> alive(run[0], ELCADIA) == 1);
                    fight.require("the rooms are open", () -> isOpen(run[0], A_DOOR_OF_THE_ROOMS));
                    fight.require("the way to the tomb is shut", () -> !isOpen(run[0], DOORS_BEFORE_THE_TOMB));

                    does(fight, run[0], "ENTER_Q10295");
                    RELICS.values().forEach(use -> does(fight, run[0], use));
                    // Without a relic nothing comes.
                    does(fight, run[0], "USE_SCROLL");
                    fight.require("a guardian for each relic", () -> alive(run[0], GUARDIANS_OF_SOLINA) == 4);
                    kill(fight, run[0], GUARDIANS_OF_SOLINA);
                    fight.require(
                            "the quest goes on",
                            () -> counter(fight, "Q10295_SevenSignsSolinasTomb", "sealBroken") == 1);

                    does(fight, run[0], "CASKET_ROOM");
                    does(fight, run[0], "TOMB_GUARDIAN_SPAWN");
                    fight.require("the way to the tomb is open", () -> isOpen(run[0], DOORS_BEFORE_THE_TOMB));
                    fight.require("the tomb is not", () -> !isOpen(run[0], DOOR_OF_THE_TOMB));
                    kill(fight, run[0], GUARDIANS_OF_THE_TOMB);
                    fight.require("now it is", () -> isOpen(run[0], DOOR_OF_THE_TOMB));
                    fight.require(
                            "the quest is done here",
                            () -> counter(fight, "Q10295_SevenSignsSolinasTomb", "tombOpened") == 1);

                    does(fight, run[0], "START_MOVIE_Q10296");
                    fight.play(Duration.ofSeconds(61));
                    fight.act(() -> hero(fight).onTeleported());
                    fight.require("Etis waits after the film", () -> alive(run[0], ETIS) == 1);
                    kill(fight, run[0], ETIS);
                    fight.require(
                            "his death counts",
                            () -> counter(fight, "Q10296_SevenSignsOneWhoSeeksThePowerOfTheSeal", "etisDefeated") == 1);
                    fight.play(Duration.ofSeconds(65));
                    fight.require(
                            "Elcadia is back with the player",
                            () -> run[0].getAliveNpcs(ELCADIA).getFirst().isInsideRadius2D(hero(fight), 300));

                    does(fight, run[0], "EXIT");
                    fight.require("the player is out", () -> hero(fight).getInstanceId() == 0);
                    fight.require("Elcadia is not left behind", () -> alive(run[0], ELCADIA) == 0);
                    fight.act(() -> enter(hero(fight)));
                    fight.require("Elcadia comes along again", () -> alive(run[0], ELCADIA) == 1);
                } finally {
                    fight.act(() -> InstanceManager.getInstance().destroyInstance(run[0].getInstanceId()));
                }
            }));
        }

        private static InstanceWorld enter(Player player) {
            script().onTalk(new Npc(NpcData.getInstance().getTemplate(ODD_GLOBE)), player);
            player.onTeleported();
            return InstanceManager.getInstance().getWorld(player);
        }

        private static QuestState start(String quest, Player player) {
            final QuestState state =
                    ScriptManager.getInstance().getScript(quest).newQuestState(player);
            state.setState(State.STARTED);
            return state;
        }

        private static int counter(RecordedFight fight, String quest, String name) {
            return hero(fight).getQuestState(quest).getInt(name);
        }

        private static void does(RecordedFight fight, InstanceWorld run, String event) {
            fight.act(() -> {
                script().onEvent(event, run.getNpc(ERIS), hero(fight));
                hero(fight).onTeleported();
            });
        }

        private static void kill(RecordedFight fight, InstanceWorld run, int... ids) {
            fight.act(() ->
                    run.getAliveNpcs(ids).forEach(npc -> npc.reduceCurrentHp(npc.getMaxHp() + 1, hero(fight), null)));
            fight.play(Duration.ofSeconds(8));
        }

        /** The list of an instance keeps whom a script has taken away. */
        private static long alive(InstanceWorld run, int... ids) {
            return run.getAliveNpcs(ids).stream().filter(Npc::isSpawned).count();
        }

        private static boolean isOpen(InstanceWorld run, int... doors) {
            return IntStream.of(doors).allMatch(door -> run.getDoor(door).isOpen());
        }

        private static Quest script() {
            return ScriptManager.getInstance().getScript("SSQMonasteryOfSilence");
        }
    }

    /** Rim Kamaloka of level 40, from the pathfinder to the reward and back to him. */
    @Nested
    @Order(3)
    class RunOfRimKamaloka {
        private static final int PATHFINDER = 32_484;
        private static final int REWARDER = 32_485;
        private static final String LEVEL_40 = "3";
        private static final int TEMPLATE = 49;
        private static final int KANABION = 22_461;
        private static final int DOPPLER = 22_462;
        private static final int ESSENCE = 13_002;

        @Test
        void player_shouldBeRewardedOnce_andWaitForTheNextDay() {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = new InstanceWorld[1];
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.WARRIOR, 0);
                    hero.setInvul(true);
                    hero.teleToLocation(World.getNpc(PATHFINDER).getLocation());
                    hero.onTeleported();
                    ask(hero, World.getNpc(PATHFINDER), LEVEL_40);
                    run[0] = InstanceManager.getInstance().getWorld(hero);
                });
                try {
                    fight.require("he is in his own run", () -> run[0].getTemplateId() == TEMPLATE);
                    fight.play(Duration.ofSeconds(2));
                    fight.require("four Kanabions are there", () -> alive(run[0], KANABION) == 4);
                    fight.require("he may still leave and come back", () -> !isLocked(fight));
                    for (int second = 2; second < 1_190; second += 6) {
                        fight.act(() -> run[0].getAliveNpcs(Monster.class).stream()
                                .filter(Monster::isSpawned)
                                .forEach(npc -> npc.reduceCurrentHp(npc.getMaxHp() + 1, hero(fight), null)));
                        fight.play(Duration.ofSeconds(6));
                    }
                    fight.require("the run is taken", () -> isLocked(fight));
                    fight.require("nobody rewards him before the end", () -> alive(run[0], REWARDER) == 0);
                    fight.play(Duration.ofSeconds(20));
                    fight.require(
                            "the monsters are gone",
                            () -> run[0].getAliveNpcs(Monster.class).isEmpty());
                    fight.act(() -> {
                        ask(hero(fight), run[0].getNpc(REWARDER), "Reward");
                        ask(hero(fight), run[0].getNpc(REWARDER), "Reward");
                    });
                    fight.require("he is rewarded once", () -> essences(fight) == 5);

                    fight.act(() -> ask(hero(fight), run[0].getNpc(REWARDER), "Exit"));
                    fight.require(
                            "he is back with the pathfinder",
                            () -> (hero(fight).getInstanceId() == 0)
                                    && hero(fight).isInsideRadius2D(World.getNpc(PATHFINDER), 200));
                    fight.act(() -> InstanceManager.getInstance().destroyInstance(run[0].getInstanceId()));
                    fight.act(() -> ask(hero(fight), World.getNpc(PATHFINDER), LEVEL_40));
                    fight.require("no second run on this day", () -> hero(fight).getInstanceId() == 0);
                } finally {
                    fight.act(() -> {
                        InstanceManager.getInstance().destroyInstance(run[0].getInstanceId());
                        InstanceManager.getInstance().deleteInstanceTime(hero(fight), TEMPLATE);
                    });
                }
            }));
        }

        /** #681: five times in a hundred, so many of them are struck. */
        @Test
        void strongFirstBlow_shouldCallADoppler() {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = new InstanceWorld[1];
                final boolean[] called = new boolean[1];
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.WARRIOR, 0);
                    hero.setInvul(true);
                    ask(hero, World.getNpc(PATHFINDER), LEVEL_40);
                    run[0] = InstanceManager.getInstance().getWorld(hero);
                });
                try {
                    for (int round = 0; (round < 30) && !called[0]; round++) {
                        fight.play(Duration.ofSeconds(2));
                        fight.act(() -> run[0].getAliveNpcs(KANABION).stream()
                                .filter(Npc::isSpawned)
                                .forEach(npc -> npc.reduceCurrentHp(npc.getMaxHp() / 2.0, hero(fight), null)));
                        fight.play(Duration.ofSeconds(1));
                        fight.act(() -> {
                            called[0] = alive(run[0], DOPPLER) > 0;
                            // Nobody gets the credit, so their deaths call nobody.
                            run[0].getAliveNpcs(KANABION).forEach(npc -> npc.doDie(null));
                        });
                        fight.play(Duration.ofSeconds(35));
                    }
                    fight.require("a Doppler has come", () -> called[0]);
                } finally {
                    fight.act(() -> {
                        InstanceManager.getInstance().destroyInstance(run[0].getInstanceId());
                        InstanceManager.getInstance().deleteInstanceTime(hero(fight), TEMPLATE);
                    });
                }
            }));
        }

        private static void ask(Player player, Npc npc, String event) {
            ScriptManager.getInstance().getScript("RimKamaloka").onEvent(event, npc, player);
            player.onTeleported();
        }

        private static int alive(InstanceWorld run, int id) {
            return run.getAliveNpcs(id).size();
        }

        private static boolean isLocked(RecordedFight fight) {
            return InstanceManager.getInstance().getInstanceTime(hero(fight), TEMPLATE) > ClockBridge.wallMillis();
        }

        private static long essences(RecordedFight fight) {
            return hero(fight).getInventory().getInventoryItemCount(ESSENCE, -1);
        }
    }

    /** The Labyrinth of the Abyss for level 39: its three rooms weaken the boss, and one run a day is allowed. */
    @Nested
    @Order(3)
    class RunOfALabyrinth {
        private static final int CAPTAIN = 30_332;
        private static final String LEVEL_39 = "5";
        private static final int TEMPLATE = 74;
        /** The shaman looks like the others; with it their coming back ends. */
        private static final int FIRST_ROOM = 22_489;

        private static final int SECOND_ROOM = 22_490;
        private static final int SMALL_BOSS = 25_617;
        private static final int BOSS = 29_132;
        private static final int TELEPORTER = 32_496;
        /** What each room takes from the boss. */
        private static final int DEFENCE_GONE = 5_699;

        private static final int MAGIC_DEFENCE_GONE = 5_700;
        private static final int ATTACK_GONE = 5_701;

        @Test
        void party_shouldWeakenTheBossRoomByRoom_andBeRefusedOnTheSameDay() {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = new InstanceWorld[1];
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.WARRIOR, 0);
                    final Player mate = fight.player("mate", PlayerClass.WARRIOR, 100);
                    final Party party = new Party(hero, PartyDistributionType.FINDERS_KEEPERS);
                    hero.setParty(party);
                    mate.joinParty(party);
                    for (Player player : List.of(hero, mate)) {
                        player.setInvul(true);
                        player.teleToLocation(captain().getLocation());
                        player.onTeleported();
                    }
                    enter(fight);
                    run[0] = InstanceManager.getInstance().getWorld(hero);
                });
                try {
                    fight.require("both are in", () -> mate(fight).getInstanceId() == run[0].getInstanceId());
                    fight.require("in the labyrinth", () -> run[0].getTemplateId() == TEMPLATE);
                    final long[] ofTheFirstRoom = new long[1];
                    fight.act(() -> ofTheFirstRoom[0] = alive(run[0], FIRST_ROOM));
                    strikeDown(fight, run[0], FIRST_ROOM);
                    fight.require("the first room weakens the boss", () -> isUnder(run[0], DEFENCE_GONE));
                    fight.play(Duration.ofSeconds(40));
                    fight.require(
                            "with the shaman gone nobody comes back",
                            () -> (ofTheFirstRoom[0] > 1) && (alive(run[0], FIRST_ROOM) == 0));

                    strikeDown(fight, run[0], SECOND_ROOM);
                    fight.require("the second room weakens him too", () -> isUnder(run[0], MAGIC_DEFENCE_GONE));
                    fight.require("the run is not taken yet", () -> !isTaken(hero(fight)));
                    strikeDown(fight, run[0], SMALL_BOSS);
                    fight.require("so does the small boss", () -> isUnder(run[0], ATTACK_GONE));
                    fight.require(
                            "his death takes the run of the day from both",
                            () -> isTaken(hero(fight)) && isTaken(mate(fight)));
                    strikeDown(fight, run[0], BOSS);
                    fight.require("the boss is dead", () -> alive(run[0], BOSS) == 0);

                    fight.act(() -> {
                        script().onTalk(run[0].getNpc(TELEPORTER), hero(fight));
                        hero(fight).onTeleported();
                        mate(fight).onTeleported();
                    });
                    fight.require(
                            "both are with the captain again",
                            () -> Stream.of(hero(fight), mate(fight))
                                    .allMatch(player ->
                                            (player.getInstanceId() == 0) && player.isInsideRadius2D(captain(), 300)));
                    fight.play(Duration.ofMinutes(6));
                    fight.require(
                            "the run is closed",
                            () -> InstanceManager.getInstance().getInstance(run[0].getInstanceId()) == null);
                    fight.act(() -> enter(fight));
                    fight.require("no second one on this day", () -> hero(fight).getInstanceId() == 0);
                } finally {
                    fight.act(() -> {
                        InstanceManager.getInstance().destroyInstance(run[0].getInstanceId());
                        for (Player player : List.of(hero(fight), mate(fight))) {
                            InstanceManager.getInstance().deleteInstanceTime(player, TEMPLATE);
                            forget(player);
                        }
                    });
                }
            }));
        }

        private static void enter(RecordedFight fight) {
            script().onEvent(LEVEL_39, captain(), hero(fight));
            hero(fight).onTeleported();
            mate(fight).onTeleported();
        }

        private static Player mate(RecordedFight fight) {
            return fight.creature("mate");
        }

        private static Npc captain() {
            return World.getNpc(CAPTAIN);
        }

        private static boolean isTaken(Player player) {
            return InstanceManager.getInstance().getInstanceTime(player, TEMPLATE) > ClockBridge.wallMillis();
        }

        private static boolean isUnder(InstanceWorld run, int skill) {
            return run.getNpc(BOSS).isAffectedBySkill(skill);
        }

        private static long alive(InstanceWorld run, int id) {
            return run.getAliveNpcs(id).stream().filter(Npc::isSpawned).count();
        }

        private static void strikeDown(RecordedFight fight, InstanceWorld run, int id) {
            fight.act(() -> run.getAliveNpcs(id).stream()
                    .filter(Npc::isSpawned)
                    .forEach(npc -> npc.reduceCurrentHp(npc.getMaxHp() + 1, hero(fight), null)));
            fight.play(Duration.ofSeconds(8));
        }

        private static Quest script() {
            return ScriptManager.getInstance().getScript("Kamaloka");
        }
    }

    /** Nornil's Garden: the bridges and gates that its guardians hold, their keys, and the three words at the end. */
    @Nested
    @Order(3)
    class RunOfNornilsGarden {
        private static final int TEMPLATE = 11;
        private static final int GUARD_OUTSIDE = 32_330;
        private static final int WAY_OUT = 32_258;
        private static final int FIRST_GUARD = 18_362;
        private static final int GUARD_OF_RODENPICULA = 18_357;
        private static final Location OUTSIDE = new Location(-74_058, 52_040, -3_680);
        /** Guardian, its key, the skill of the key, the gate of the key. */
        private static final List<List<Integer>> KEYS = List.of(
                List.of(18_352, 9_703, 2_343, 16_200_002),
                List.of(18_353, 9_704, 2_344, 16_200_005),
                List.of(18_354, 9_705, 2_345, 16_200_009),
                List.of(18_355, 9_706, 2_346, 16_200_003),
                List.of(18_356, 9_707, 2_347, 16_200_007),
                List.of(GUARD_OF_RODENPICULA, 9_708, 2_348, 16_200_008),
                List.of(18_360, 9_710, 2_350, 16_200_006),
                List.of(18_361, 9_711, 2_351, 16_200_011),
                List.of(25_528, 9_712, 2_352, 16_200_012));

        private static final Map<Integer, Integer> BRIDGES =
                Map.of(18_356, 16_200_024, GUARD_OF_RODENPICULA, 16_200_025, 18_359, 16_200_023);
        private static final Map<Location, Integer> GATES_THAT_OPEN_THEMSELVES = Map.of(
                new Location(-109_700, 76_290, -12_625), 16_200_001,
                new Location(-107_400, 80_650, -12_915), 16_200_004,
                new Location(-110_850, 84_100, -12_975), 16_200_013);
        /** Gate, its door, how many letters its word has. */
        private static final List<List<Integer>> WORDS =
                List.of(List.of(32_260, 16_200_014, 3), List.of(32_261, 16_200_015, 3), List.of(32_262, 16_200_016, 4));

        @Test
        void party_shouldOpenEveryGate_andComeAgain() {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = new InstanceWorld[1];
                fight.act(() -> {
                    final Player hero = player(fight, "hero", PlayerClass.MALE_SOLDIER);
                    final Party party = new Party(hero, PartyDistributionType.FINDERS_KEEPERS);
                    hero.setParty(party);
                    player(fight, "mate", PlayerClass.FIGHTER).joinParty(party);
                    assertThat(ask(fight)).as("without the quest of a kamael").isEqualTo("32330-08.html");
                    ScriptManager.getInstance()
                            .getScript("Q00179_IntoTheLargeCavern")
                            .newQuestState(hero)
                            .startQuest();
                    assertThat(ask(fight)).isNull();
                    run[0] = InstanceManager.getInstance().getWorld(hero);
                });
                try {
                    fight.require(
                            "both are in",
                            () -> run[0].getTemplateId() == TEMPLATE
                                    && mate(fight).getInstanceId() == run[0].getInstanceId());
                    final int[] guards = new int[1];
                    fight.act(() -> {
                        guards[0] = run[0].getAliveNpcs().size();
                        run[0].getAliveNpcs(FIRST_GUARD).stream()
                                .filter(guard -> guard.isInsideRadius2D(new Location(-109_702, 74_696, -12_528), 200))
                                .findFirst()
                                .orElseThrow()
                                .reduceCurrentHp(1, hero(fight), null);
                    });
                    fight.play(Duration.ofSeconds(2));
                    fight.require(
                            "the first guard calls four others",
                            () -> run[0].getAliveNpcs().size() == guards[0] + 4);

                    GATES_THAT_OPEN_THEMSELVES.forEach((place, gate) -> {
                        fight.require("the gate is closed", () -> !isOpen(run[0], gate));
                        fight.act(() -> walkTo(hero(fight), run[0], place));
                        fight.play(Duration.ofSeconds(1));
                        fight.require("gate " + gate + " opens before who comes", () -> isOpen(run[0], gate));
                    });
                    BRIDGES.forEach((guard, bridge) -> {
                        fight.require("the bridge is up", () -> !isOpen(run[0], bridge));
                        strikeDown(fight, run[0], guard);
                        fight.require("its guard has kept bridge " + bridge, () -> isOpen(run[0], bridge));
                    });
                    for (List<Integer> key : KEYS) {
                        if (!BRIDGES.containsKey(key.getFirst())) {
                            strikeDown(fight, run[0], key.getFirst());
                        }
                        fight.require("key " + key.get(1) + " lies there", () -> hasDropped(run[0], key.get(1)));
                        fight.require("its gate is closed", () -> !isOpen(run[0], key.getLast()));
                        fight.act(() -> unlock(fight, run[0], key.get(1), key.get(2), key.getLast()));
                        fight.play(Duration.ofSeconds(9));
                        fight.require("the key opens gate " + key.getLast(), () -> isOpen(run[0], key.getLast()));
                        fight.require("and is used up", () -> count(hero(fight), key.get(1)) == 0);
                    }
                    for (List<Integer> word : WORDS) {
                        final int door = word.get(1);
                        fight.act(() -> say(fight, run[0], word.getFirst(), word.getLast() - 1));
                        fight.require("a wrong word opens nothing", () -> !isOpen(run[0], door));
                        fight.act(() -> say(fight, run[0], word.getFirst(), word.getLast()));
                        fight.require("the right one opens door " + door, () -> isOpen(run[0], door));
                    }

                    fight.act(() -> {
                        for (Player player : List.of(hero(fight), mate(fight))) {
                            script().onEvent("exit", run[0].getNpc(WAY_OUT), player);
                            player.onTeleported();
                        }
                    });
                    fight.require("both are out", () -> isOutside(hero(fight)) && isOutside(mate(fight)));
                    fight.play(Duration.ofMinutes(5).plusSeconds(5));
                    fight.require(
                            "the empty garden is closed",
                            () -> InstanceManager.getInstance().getInstance(run[0].getInstanceId()) == null);
                    final InstanceWorld first = run[0];
                    fight.act(() -> {
                        assertThat(ask(fight)).isNull();
                        run[0] = InstanceManager.getInstance().getWorld(hero(fight));
                    });
                    fight.require(
                            "they may come again, to closed gates",
                            () -> (run[0].getInstanceId() != first.getInstanceId())
                                    && KEYS.stream().noneMatch(key -> isOpen(run[0], key.getLast())));
                } finally {
                    fight.act(() -> {
                        if (run[0] != null) {
                            InstanceManager.getInstance().destroyInstance(run[0].getInstanceId());
                        }
                        List.of(hero(fight), mate(fight)).forEach(HighFiveApplicationTest::forget);
                    });
                }
            }));
        }

        private static Player player(RecordedFight fight, String name, PlayerClass playerClass) {
            final Player player = fight.player(name, playerClass, 18, 0);
            player.setInvul(true);
            return player;
        }

        private static Player mate(RecordedFight fight) {
            return fight.creature("mate");
        }

        private static String ask(RecordedFight fight) {
            final Npc guard = World.getNpc(GUARD_OUTSIDE);
            for (Player player : List.of(hero(fight), mate(fight))) {
                player.teleToLocation(guard.getLocation(), 0, 0);
                player.onTeleported();
            }
            script().onFirstTalk(guard, hero(fight));
            final String page = script().onEvent("enter_instance", guard, hero(fight));
            hero(fight).onTeleported();
            mate(fight).onTeleported();
            return page;
        }

        /** The letters of the pages, from the first one to the last. */
        private static void say(RecordedFight fight, InstanceWorld run, int gate, int letters) {
            final Npc npc = run.getNpc(gate);
            assertThat(script().onTalk(npc, hero(fight))).isEqualTo(gate + "-01.html");
            script().onEvent(gate + "-02.html", npc, hero(fight));
            for (int letter = 1; letter <= letters; letter++) {
                assertThat(script().onEvent(String.valueOf(letter), npc, hero(fight)))
                        .isEqualTo(gate + "-0" + (letter + 2) + ".html");
            }
            script().onEvent("check", npc, hero(fight));
        }

        private static void unlock(RecordedFight fight, InstanceWorld run, int key, int skill, int gate) {
            final Door door = run.getDoor(gate);
            final Player hero = hero(fight);
            hero.teleToLocation(door.getLocation(), run.getInstanceId(), 0);
            hero.onTeleported();
            fight.give(hero, key, 1);
            hero.setTarget(door);
            hero.doCast(SkillData.getInstance().getSkill(skill, 1));
        }

        /** On foot: who is still loading a place enters no zone. */
        private static void walkTo(Player player, InstanceWorld run, Location place) {
            player.teleToLocation(
                    new Location(place.getX(), place.getY() + 1_000, place.getZ()), run.getInstanceId(), 0);
            player.onTeleported();
            player.setXYZ(place);
            player.revalidateZone(true);
        }

        private static void strikeDown(RecordedFight fight, InstanceWorld run, int guard) {
            fight.act(() -> run.getAliveNpcs(guard).forEach(npc -> npc.doDie(hero(fight))));
            fight.play(Duration.ofSeconds(8));
        }

        private static boolean hasDropped(InstanceWorld run, int item) {
            return World.getVisibleObjects().stream()
                    .anyMatch(object -> (object instanceof GroundItem dropped)
                            && (dropped.getId() == item)
                            && (dropped.getInstanceId() == run.getInstanceId()));
        }

        private static boolean isOutside(Player player) {
            return (player.getInstanceId() == 0) && player.isInsideRadius2D(OUTSIDE, 300);
        }

        private static boolean isOpen(InstanceWorld run, int door) {
            return run.getDoor(door).isOpen();
        }

        private static long count(Player player, int item) {
            return player.getInventory().getInventoryItemCount(item, -1);
        }

        private static Quest script() {
            return ScriptManager.getInstance().getScript("NornilsGarden");
        }
    }

    /** What scripts plan for after a death, and later than the body stays. */
    @Nested
    @Order(3)
    class LongAfterADeath {
        /** Far from everybody whom the server has brought. */
        private static final Location PLACE = new Location(50_000, -10_000, -3_000);

        private static final Location ALTAR = new Location(74_914, -101_922, -967);

        @ParameterizedTest(name = "raid {0}")
        @CsvSource({"25283, -10111", "25286, -13102"})
        void spirit_shouldComeToLeadOutOfTheNecropolis(int raid, int y) {
            afterTheDeathOf(raid, new Location(184_410, y, -5_488), fight -> {
                fight.play(Duration.ofSeconds(4));
                fight.require(
                        "the spirit takes its time",
                        () -> standing(fight, 31_112).isEmpty());
                fight.play(Duration.ofSeconds(6));
                fight.require("and comes", () -> standing(fight, 31_112).size() == 1);
            });
        }

        @Test
        void doorsOfTheBaseTower_shouldCloseAMinuteAfterGuzensDeath() {
            final Door door = StatCalculation.onLoop(() -> {
                final Door first = DoorData.getInstance().getDoor(20_260_004);
                Doors.close(first);
                return first;
            });
            afterTheDeathOf(22_362, PLACE, fight -> {
                fight.require("his death opens them", door::isOpen);
                fight.play(Duration.ofMinutes(1));
                fight.require("for a minute", () -> !door.isOpen());
                fight.act(() -> Doors.open(door));
            });
        }

        @ParameterizedTest(name = "helper {0}")
        @ValueSource(ints = {18_809, 18_810})
        void helperOfVarangka_shouldComeBack_whileSheLives(int helper) {
            afterTheDeathOf(helper, ALTAR, fight -> {
                final Npc[] varangka = new Npc[1];
                fight.act(() -> {
                    varangka[0] = Quest.addSpawn(18_808, ALTAR);
                    ((Attackable) varangka[0]).disableCoreAI(true);
                    varangka[0].setTarget(hero(fight));
                    sheIs(varangka[0]);
                });
                try {
                    fight.play(Duration.ofSeconds(50));
                    fight.require(
                            "not within a minute", () -> standing(fight, helper).isEmpty());
                    // Two minutes from when the script hears of the death, seconds after it.
                    fight.play(Duration.ofSeconds(70));
                    fight.require("but within two", () -> World.getNpc(helper) != null);
                } finally {
                    fight.act(() -> {
                        Stream.of(World.getNpc(helper), varangka[0])
                                .filter(Objects::nonNull)
                                .forEach(Npc::deleteMe);
                        sheIs(null);
                    });
                }
            });
        }

        @Test
        void heralds_shouldSpeakAndLeave_afterEachVictoryOverADragon() {
            final int herald = 4_326;
            final String saying = "30";
            final Npc antharas = mock(Npc.class);
            when(antharas.getId()).thenReturn(29_068);
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    // A scene in which a dragon has fallen leaves its heralds behind, and they keep the clock of that
                    // scene.
                    heralds().cancelAllQuestTimers();
                    heralds().onEvent("despawn", null, null);
                    final Player hero = fight.player("hero", PlayerClass.WARLORD, 80, 0);
                    hero.teleToLocation(new Location(81_925, 148_302, -3_464), 0, 0);
                    hero.onTeleported();
                });
                for (int victory = 0; victory < 2; victory++) {
                    fight.act(() -> heralds().onKill(antharas, hero(fight), false));
                    fight.require("one stands in each town", () -> everywhere(herald) == 11);
                    fight.record();
                    fight.play(Duration.ofSeconds(4));
                    fight.require("and speaks", () -> fight.got("hero", saying));
                    fight.skip(Duration.ofHours(4));
                    fight.require("for four hours", () -> everywhere(herald) == 0);
                }
            }));
        }

        private static Quest heralds() {
            return ScriptManager.getInstance().getScript("NevitsHerald");
        }

        private static long everywhere(int id) {
            return World.getVisibleObjects().stream()
                    .filter(object -> (object instanceof Npc npc) && (npc.getId() == id))
                    .count();
        }

        @Test
        void spawn_shouldBringNobody_intoAnInstanceThatIsClosed() {
            StatCalculation.onLoop(() -> {
                final int instance =
                        InstanceManager.getInstance().createDynamicInstance(119).getId();
                InstanceManager.getInstance().destroyInstance(instance);

                final Npc npc = Quest.addSpawn(null, 18_708, 1_000, 1_000, -1_000, 0, false, 0, false, instance);

                try {
                    assertThat(npc).isNull();
                } finally {
                    if (npc != null) {
                        npc.deleteMe();
                    }
                }
                return null;
            });
        }

        /** It dies at that place by the hand of the hero; the script knows of it when the rest is played. */
        private void afterTheDeathOf(int id, Location place, Consumer<RecordedFight> rest) {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.WARLORD, 80, 0);
                    hero.setInvul(true);
                    hero.teleToLocation(place, 0, 0);
                    hero.onTeleported();
                    final Npc npc = Quest.addSpawn(id, place);
                    npc.reduceCurrentHp(npc.getMaxHp() + 1, hero, null);
                });
                try {
                    fight.play(Duration.ofSeconds(4));
                    rest.accept(fight);
                } finally {
                    fight.act(() -> {
                        World.getVisibleObjectsInRange(hero(fight), Npc.class, 500)
                                .forEach(Npc::deleteMe);
                        forget(hero(fight));
                    });
                }
            }));
        }

        private static void sheIs(Npc varangka) {
            ReflectionTestUtils.setField(
                    ScriptManager.getInstance().getScript("Q00311_ExpulsionOfEvilSpirits"), "varangka", varangka);
        }

        private static List<Npc> standing(RecordedFight fight, int id) {
            return World.getVisibleObjectsInRange(hero(fight), Npc.class, 500).stream()
                    .filter(npc -> (npc.getId() == id) && !npc.isDead())
                    .toList();
        }
    }

    /** The Dark Cloud Mansion: seven rooms, each opened by the one before it, and a crystal for both who have come. */
    @Nested
    @Order(3)
    class RunOfTheDarkCloudMansion {
        private static final int TEMPLATE = 9;
        private static final int YIYEN = 32_282;
        private static final int SYMBOL_OF_TRUTH = 32_291;
        private static final int MONOLITH = 32_324;
        private static final int SHADOW_COLUMN = 22_402;
        private static final int GOLEMS = 18_369;
        private static final int CRYSTAL = 9_690;
        private static final int DOOR_OF_THE_START = 24_230_001;
        private static final int DOOR_OF_THE_FIRST_ROOM = 24_230_002;
        private static final int DOOR_OF_THE_SECOND_ROOM = 24_230_005;
        private static final int DOOR_OF_THE_THIRD_ROOM = 24_230_003;
        private static final int DOOR_OF_THE_FOURTH_ROOM = 24_230_004;
        private static final int DOOR_OF_THE_FIFTH_ROOM = 24_230_006;
        private static final int FIRST_WALL = 24_230_007;
        private static final int ROWS_OF_COLUMNS = 7;
        private static final Location OUTSIDE = new Location(139_968, 150_367, -3_111);
        private static final Duration UNTIL_A_DEATH_IS_TOLD = Duration.ofSeconds(8);

        @Test
        void pair_shouldPassEveryRoom_andHaveACrystalEach() {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = new InstanceWorld[1];
                fight.act(() -> {
                    final Party party = new Party(player(fight, "hero"), PartyDistributionType.FINDERS_KEEPERS);
                    hero(fight).setParty(party);
                    player(fight, "mate").joinParty(party);
                    run[0] = enter(fight);
                });
                try {
                    fight.require(
                            "both are in",
                            () -> run[0].getTemplateId() == TEMPLATE
                                    && mate(fight).getInstanceId() == run[0].getInstanceId());
                    fight.require("before a closed door", () -> !isOpen(run[0], DOOR_OF_THE_START));

                    clear(fight, run[0]);
                    fight.require("the hall comes after the start", () -> isOpen(run[0], DOOR_OF_THE_START));
                    clear(fight, run[0]);
                    fight.require("then the first room", () -> isOpen(run[0], DOOR_OF_THE_FIRST_ROOM));
                    clear(fight, run[0]);
                    fight.require(
                            "the hall is full again", () -> !monsters(run[0]).isEmpty());
                    clear(fight, run[0]);
                    fight.require("then the second room", () -> isOpen(run[0], DOOR_OF_THE_SECOND_ROOM));

                    touchTheMonoliths(fight, run[0]);
                    fight.require(
                            "the stones touched in their order go",
                            () -> run[0].getAliveNpcs(MONOLITH).stream().noneMatch(Npc::isSpawned));
                    clear(fight, run[0]);
                    fight.require("then the third room", () -> isOpen(run[0], DOOR_OF_THE_THIRD_ROOM));
                    clear(fight, run[0]);
                    fight.require("then the fourth room", () -> isOpen(run[0], DOOR_OF_THE_FOURTH_ROOM));

                    breakTheColumns(fight, run[0]);
                    fight.require(
                            "behind the last wall somebody waits",
                            () -> !samples(run[0], "ThirdRoom2").isEmpty());
                    clear(fight, run[0]);
                    fight.require("then the fifth room", () -> isOpen(run[0], DOOR_OF_THE_FIFTH_ROOM));

                    fight.act(() -> scratch(fight, sample(run[0], 0)));
                    fight.play(Duration.ofSeconds(5));
                    fight.require(
                            "a false Beleth is left alone with who struck him",
                            () -> samples(run[0], "FifthRoom").size() == 1);
                    clear(fight, run[0]);
                    fight.play(Duration.ofSeconds(7));
                    fight.require(
                            "after his death all seven stand again",
                            () -> samples(run[0], "FifthRoom").size() == 7);
                    for (int found = 0; found < 3; found++) {
                        fight.act(() -> scratch(fight, sample(run[0], 1)));
                        fight.play(Duration.ofSeconds(2));
                    }
                    fight.require(
                            "the three true ones end it",
                            () -> !run[0].getAliveNpcs(SYMBOL_OF_TRUTH).isEmpty());

                    fight.act(() -> {
                        final Npc symbol = run[0].getNpc(SYMBOL_OF_TRUTH);
                        for (Player player : List.of(hero(fight), hero(fight), mate(fight))) {
                            script().onFirstTalk(symbol, player);
                        }
                    });
                    fight.require("each has one crystal", () -> (count(hero(fight)) == 1) && (count(mate(fight)) == 1));
                    fight.act(() -> leave(run[0], hero(fight)));
                    fight.require("who is ready goes", () -> isOutside(hero(fight)));
                    fight.require("without the other", () -> mate(fight).getInstanceId() == run[0].getInstanceId());
                    fight.act(() -> leave(run[0], mate(fight)));
                    fight.require(
                            "the last one closes the mansion",
                            () -> isOutside(mate(fight))
                                    && InstanceManager.getInstance().getInstance(run[0].getInstanceId()) == null);

                    final InstanceWorld first = run[0];
                    fight.act(() -> run[0] = enter(fight));
                    fight.require(
                            "both may come again at once",
                            () -> (run[0].getInstanceId() != first.getInstanceId())
                                    && !isOpen(run[0], DOOR_OF_THE_START));
                } finally {
                    fight.act(() -> InstanceManager.getInstance().destroyInstance(run[0].getInstanceId()));
                }
            }));
        }

        /** Nobody knows their order: who errs has a golem to kill, and tries another one. */
        private static void touchTheMonoliths(RecordedFight fight, InstanceWorld run) {
            fight.act(() -> {
                final List<Npc> stones = List.copyOf(run.getAliveNpcs(MONOLITH));
                assertThat(stones).hasSize(6);
                script().onFirstTalk(stones.getFirst(), hero(fight));
                for (int round = 0; round < stones.size(); round++) {
                    stones.stream().filter(Npc::isSpawned).forEach(stone -> script().onFirstTalk(stone, hero(fight)));
                }
            });
            fight.require(
                    "a wrong stone calls a golem",
                    () -> !run.getAliveNpcs(GOLEMS, GOLEMS + 1).isEmpty());
        }

        private static void breakTheColumns(RecordedFight fight, InstanceWorld run) {
            for (int row = 0; row < ROWS_OF_COLUMNS; row++) {
                final int wall = FIRST_WALL + row;
                final int[] y = {179_280 - (125 * row)};
                fight.require("a wall stands behind each row", () -> !isOpen(run, wall));
                fight.act(() -> run.getAliveNpcs(SHADOW_COLUMN).stream()
                        .filter(column -> column.getSpawn().getY() == y[0])
                        .filter(column -> !column.isInvul())
                        .findFirst()
                        .orElseThrow()
                        .doDie(hero(fight)));
                fight.play(UNTIL_A_DEATH_IS_TOLD);
                fight.require("and falls with a true column of it", () -> isOpen(run, wall));
            }
        }

        private static Player player(RecordedFight fight, String name) {
            final Player player = fight.player(name, PlayerClass.WARLORD, 80, 0);
            player.setInvul(true);
            return player;
        }

        private static Player mate(RecordedFight fight) {
            return fight.creature("mate");
        }

        private static InstanceWorld enter(RecordedFight fight) {
            final Npc yiyen = World.getNpc(YIYEN);
            for (Player player : List.of(hero(fight), mate(fight))) {
                player.teleToLocation(yiyen.getLocation(), 0, 0);
                player.onTeleported();
            }
            script().onTalk(yiyen, hero(fight));
            hero(fight).onTeleported();
            mate(fight).onTeleported();
            return InstanceManager.getInstance().getWorld(hero(fight));
        }

        private static void leave(InstanceWorld run, Player player) {
            script().onTalk(run.getNpc(SYMBOL_OF_TRUTH), player);
            player.onTeleported();
        }

        private static boolean isOutside(Player player) {
            return (player.getInstanceId() == 0) && player.isInsideRadius2D(OUTSIDE, 300);
        }

        private static List<Npc> monsters(InstanceWorld run) {
            return run.getAliveNpcs().stream()
                    .filter(npc -> npc.isSpawned() && npc.isMonster() && (npc.getId() != SHADOW_COLUMN))
                    .toList();
        }

        private static void clear(RecordedFight fight, InstanceWorld run) {
            fight.act(() -> monsters(run).forEach(monster -> monster.doDie(hero(fight))));
            fight.play(UNTIL_A_DEATH_IS_TOLD);
        }

        private static void scratch(RecordedFight fight, Npc sample) {
            sample.reduceCurrentHp(1, hero(fight), null);
        }

        /** @param status 1 for a true one that nobody has struck, 0 for a false one */
        private static Npc sample(InstanceWorld run, int status) {
            return entries(run, "FifthRoom")
                    .filter(entry -> (int) ReflectionTestUtils.getField(entry, "status") == status)
                    .filter(entry -> (int) ReflectionTestUtils.getField(entry, "count") == 0)
                    .map(entry -> (Npc) ReflectionTestUtils.getField(entry, "npc"))
                    .findFirst()
                    .orElseThrow();
        }

        private static List<Npc> samples(InstanceWorld run, String room) {
            return entries(run, room)
                    .map(entry -> (Npc) ReflectionTestUtils.getField(entry, "npc"))
                    .filter(npc -> npc.isSpawned() && !npc.isDead())
                    .toList();
        }

        private static Stream<?> entries(InstanceWorld run, String room) {
            return ((List<?>)
                            ReflectionTestUtils.getField(run.getParameters().getObject(room, Object.class), "npcList"))
                    .stream();
        }

        private static boolean isOpen(InstanceWorld run, int door) {
            return run.getDoor(door).isOpen();
        }

        private static long count(Player player) {
            return player.getInventory().getInventoryItemCount(CRYSTAL, -1);
        }

        private static Quest script() {
            return ScriptManager.getInstance().getScript("DarkCloudMansion");
        }
    }

    /** Rainbow Springs Chateau: four clans register, one breaks the gourd of its arena, and the next siege has no trace of it. */
    @Nested
    @Order(3)
    class SiegesOfRainbowSprings {
        private static final int MESSENGER = 35_604;
        private static final int COORDINATOR = 35_603;
        private static final int CHEST = 35_593;
        private static final int WAR_DECREE = 8_034;
        private static final int NECTAR_SKILL = 2_240;
        private static final Set<Integer> DRINKS = Set.of(8_030, 8_031, 8_032, 8_033);
        private static final List<Integer> YETIS = List.of(35_596, 35_597, 35_598, 35_599);
        private static final List<Integer> GOURDS = List.of(35_588, 35_589, 35_590, 35_591);
        private static final List<Location> ARENAS = List.of(
                new Location(151_562, -127_080, -2_214),
                new Location(153_141, -125_335, -2_214),
                new Location(153_892, -127_530, -2_214),
                new Location(155_657, -125_752, -2_214));
        private static final List<String> CLANS = List.of("Gold", "Silver", "Bronze", "Copper", "Iron");
        private static final int LETTER_A = 8_035;
        /** Of the items from there on; 8044 is none. */
        private static final String LETTERS = "ABCDEFGHI_KLNOPRSTUWY";

        private static final List<String> WORDS =
                List.of("BABYDUCK", "ALBATROS", "PELICAN", "KINGFISHER", "CYGNUS", "TRITON", "RAINBOW", "SPRING");
        private static final Duration UNTIL_THE_SIEGE = Duration.ofHours(1);

        @Autowired
        JdbcClient jdbc;

        @Test
        void clan_shouldWinTheHall_andKeepNothingOfTheSiegeInTheNextOne() {
            stage(this::play);
        }

        /** The clans play from the beginning, those who were in their arena without passing the caretaker again. */
        @Test
        void clan_shouldWinTheHall_inTheSiegeThatGoesOnAfterARestart() {
            stage(this::playOverARestart);
        }

        private void stage(Consumer<RecordedFight> play) {
            final Map<String, UUID> rows = CLANS.stream().collect(Collectors.toMap(name -> name, _ -> insertClan()));
            StatCalculation.onLoop(() -> {
                try {
                    return RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                        fight.act(() -> {
                            siege().cancelSiegeTask();
                            CLANS.forEach(name -> found(fight, name, rows.get(name)));
                        });
                        try {
                            play.accept(fight);
                        } finally {
                            fight.act(() -> {
                                siege().cancelSiegeTask();
                                siege().endSiege();
                                hall().free();
                                CLANS.forEach(
                                        name -> clans().remove(clan(fight, name).getId()));
                            });
                        }
                    });
                } finally {
                    siege().updateSiege();
                }
            });
        }

        private void play(RecordedFight fight) {
            fight.record();
            register(fight, "Gold", 40);
            register(fight, "Silver", 30);
            register(fight, "Bronze", 20);
            register(fight, "Copper", 50);
            register(fight, "Iron", 10);
            for (String clan : List.of("Gold", "Silver", "Bronze", "Copper")) {
                fight.require(clan + " has registered", () -> takesPart(fight, clan));
            }
            fight.require("the fifth is told that it is late", () -> fight.read("Iron0", "Four clans have already"));
            fight.require("and keeps its decrees", () -> count(fight, "Iron", WAR_DECREE) == 10);
            fight.require("the decrees are paid", () -> count(fight, "Gold", WAR_DECREE) == 0);
            click(fight, "Copper", MESSENGER, "35604-15.htm", "Cancel");
            fight.require("who withdraws has half of them back", () -> count(fight, "Copper", WAR_DECREE) == 25);
            click(fight, "Iron", MESSENGER, "Register");
            fight.require("the place is free", () -> takesPart(fight, "Iron"));

            final long[] date = new long[1];
            click(fight, "Gold", COORDINATOR);
            fight.require(
                    "before the last hour the arenas are closed",
                    () -> fight.read("Gold0", "The arena is closed at this time"));
            fight.act(() -> {
                date[0] = hall().getSiegeDate().getTimeInMillis();
                siege().prepareOwner();
            });
            click(fight, "Copper", MESSENGER, "Register");
            fight.require(
                    "the registration is over",
                    () -> fight.read("Copper0", "Registration for the Clan Hall war game is finished"));
            final List<String> byDecrees = List.of("Gold", "Silver", "Bronze", "Iron");
            byDecrees.forEach(name -> click(fight, name, COORDINATOR, "GoToArena"));
            for (int arena = 0; arena < ARENAS.size(); arena++) {
                final int here = arena;
                fight.require(
                        byDecrees.get(arena) + " has its own arena",
                        () -> party(fight, byDecrees.get(here))
                                .allMatch(member -> member.isInsideRadius2D(ARENAS.get(here), 300)));
            }

            fight.skip(UNTIL_THE_SIEGE);
            fight.play(Duration.ofSeconds(12));
            fight.require("the siege has begun", () -> hall().isInSiege());
            for (int arena = 0; arena < ARENAS.size(); arena++) {
                final int here = arena;
                fight.require(
                        "a yeti waits in arena " + arena,
                        () -> World.getNpc(YETIS.get(here)).isInsideRadius2D(ARENAS.get(here), 300));
                fight.require("beside a gourd", () -> gourd(here).isInsideRadius2D(ARENAS.get(here), 300));
                fight.require(
                        "among four chests",
                        () -> chests(leader(fight, byDecrees.get(here))).size() == 4);
            }

            click(fight, "Iron", YETIS.getLast(), "seeItem");
            fight.act(() -> wordOf(fight, "Iron")
                    .chars()
                    .forEach(letter -> fight.give(leader(fight, "Iron"), itemOf(letter), 1)));
            click(fight, "Iron", YETIS.getLast(), "getItem");
            fight.require(
                    "the letters of the word are worth a drink",
                    () -> DRINKS.stream()
                                    .mapToLong(drink -> count(fight, "Iron", drink))
                                    .sum()
                            == 1);
            fight.require(
                    "and are gone",
                    () -> wordOf(fight, "Iron").chars().allMatch(letter -> count(fight, "Iron", itemOf(letter)) == 0));

            final double[] health = new double[1];
            fight.act(() -> {
                health[0] = gourd(0).getCurrentHp();
                final Player leader = leader(fight, "Gold");
                final Npc yeti = World.getNpc(YETIS.getFirst());
                leader.setXYZ(yeti.getX() + 30, yeti.getY(), yeti.getZ());
                fight.give(leader, 8_030, 1);
                leader.setTarget(yeti);
                leader.doCast(SkillData.getInstance().getSkill(NECTAR_SKILL, 1));
            });
            fight.play(Duration.ofSeconds(8));
            fight.require("nectar for the yeti hurts the gourd", () -> gourd(0).getCurrentHp() < (health[0] - 900));
            fight.act(() -> gourd(0).reduceCurrentHp(gourd(0).getMaxHp() + 1, leader(fight, "Gold"), null));
            fight.play(Duration.ofSeconds(8));
            fight.require(
                    "who breaks it has the hall",
                    () -> hall().getOwnerId() == clan(fight, "Gold").getId());
            fight.require("the arenas are empty", () -> isEmptyOf(fight, byDecrees));
            fight.require(
                    "everybody there hears how long they have",
                    () -> byDecrees.stream()
                            .allMatch(
                                    name -> fight.heard(
                                            name + 1,
                                            NpcStringId
                                                    .GRARR_FOR_THE_NEXT_2_MINUTES_OR_SO_THE_GAME_ARENA_ARE_WILL_BE_CLEANED_THROW_ANY_ITEMS_YOU_DON_T_NEED_TO_THE_FLOOR_NOW)));
            fight.require("the registration is open again", () -> hall().isRegistering());
            fight.require("for a later day", () -> hall().getSiegeDate().getTimeInMillis() > date[0]);
            fight.play(Duration.ofMinutes(2));
            fight.act(() -> byDecrees.forEach(name -> party(fight, name).forEach(Player::onTeleported)));
            fight.require(
                    "everybody is sent to a town",
                    () -> byDecrees.stream()
                            .flatMap(name -> party(fight, name))
                            .noneMatch(member ->
                                    ARENAS.stream().anyMatch(arena -> member.isInsideRadius2D(arena, 1_000))));

            register(fight, "Copper", 5);
            fight.require("Copper takes part this time", () -> takesPart(fight, "Copper"));
            fight.act(() -> siege().prepareOwner());
            for (String clan : List.of("Silver", "Gold", "Copper")) {
                click(fight, clan, COORDINATOR, "GoToArena");
            }
            fight.require(
                    "who has not registered this time stays out",
                    () -> fight.read("Silver0", "Have you registered for the game?")
                            && party(fight, "Silver").noneMatch(member -> isInAnArena(member)));
            fight.require(
                    "the owner plays for its hall, against the other",
                    () -> Stream.of("Gold", "Copper")
                            .flatMap(clan -> party(fight, clan))
                            .allMatch(member -> isInAnArena(member)));
            fight.skip(UNTIL_THE_SIEGE);
            fight.play(Duration.ofSeconds(12));
            fight.require("the next siege has begun", () -> hall().isInSiege());
            fight.require("with two arenas", () -> (gourd(0) != null) && (gourd(1) != null) && (gourd(2) == null));
            fight.require("and whole gourds", () -> gourd(0).getCurrentHp() == gourd(0).getMaxHp());
            final Duration[] length = new Duration[1];
            fight.act(() -> length[0] = hall().getSiegeTimeLeft());
            fight.skip(length[0]);
            fight.play(Duration.ofSeconds(1));
            fight.require("it ends when its time is over", () -> hall().isRegistering());
            fight.require("and leaves nothing", () -> isEmptyOf(fight, List.of("Gold", "Copper")));
        }

        private void playOverARestart(RecordedFight fight) {
            final List<String> besiegers = List.of("Gold", "Silver");
            register(fight, "Gold", 40);
            register(fight, "Silver", 30);
            fight.act(() -> siege().prepareOwner());
            besiegers.forEach(name -> click(fight, name, COORDINATOR, "GoToArena"));
            fight.skip(UNTIL_THE_SIEGE);
            fight.play(Duration.ofSeconds(12));
            fight.act(() -> {
                gourd(0).reduceCurrentHp(1_000, leader(fight, "Silver"), null);
                restart(Duration.ofMinutes(40));
                party(fight, "Silver")
                        .forEach(member ->
                                member.teleToLocation(World.getNpc(MESSENGER).getLocation(), 0, 0));
            });
            fight.play(Duration.ofSeconds(1));
            fight.require("nobody plays yet", () -> hall().isWaitingBattle() && isEmptyOf(fight, besiegers));
            fight.act(() -> party(fight, "Silver").forEach(Player::onTeleported));
            click(fight, "Silver", COORDINATOR, "GoToArena");
            fight.require("the arenas are open", () -> party(fight, "Silver").allMatch(member -> isInAnArena(member)));

            fight.skip(Duration.ofMinutes(5));
            fight.play(Duration.ofSeconds(12));
            fight.require("the siege goes on", () -> hall().isInSiege());
            fight.require(
                    "with whole gourds", () -> (gourd(1) != null) && (gourd(0).getCurrentHp() == gourd(0).getMaxHp()));
            fight.act(() -> {
                final Duration left = hall().getSiegeTimeLeft();
                assertThat(left).as("until its usual end").isBetween(Duration.ofMinutes(14), Duration.ofMinutes(15));
                gourd(0).reduceCurrentHp(gourd(0).getMaxHp() + 1, leader(fight, "Gold"), null);
            });
            fight.play(Duration.ofSeconds(8));
            fight.require(
                    "who breaks it has the hall",
                    () -> hall().getOwnerId() == clan(fight, "Gold").getId());
            fight.play(Duration.ofMinutes(2));
            fight.act(() -> besiegers.forEach(name -> party(fight, name).forEach(Player::onTeleported)));
            fight.require(
                    "everybody is sent to a town",
                    () -> besiegers.stream()
                            .flatMap(name -> party(fight, name))
                            .noneMatch(member ->
                                    ARENAS.stream().anyMatch(arena -> member.isInsideRadius2D(arena, 1_000))));
        }

        /** What is left of the siege is its rows, read into a script that has just been loaded. */
        @SuppressWarnings("unchecked")
        private static void restart(Duration afterTheBegin) {
            final CHSiegeManager halls = CHSiegeManager.getInstance();
            final StoredSiegableHall rows = StoredSiegableHall.builder()
                    .functions(List.of())
                    .attackers(List.of())
                    .flagWarAttackers(List.of())
                    .flagWarMembers(List.of())
                    .rainbowSpringsAttackers(siege().registrations().rows().rainbowSpringsAttackers())
                    .build();
            final ClanHallSiege<?> siege = siege();
            siege.cancelSiegeTask();
            forgetTheGames(siege);
            siege.clearAttackers();
            hall().updateSiegeZone(false);
            hall().updateSiegeStatus(SiegeStatus.REGISTERING);
            final Map<Integer, StoredSiegableHall> stored =
                    new HashMap<>((Map<Integer, StoredSiegableHall>) ReflectionTestUtils.getField(halls, "stored"));
            stored.put(ClanHallSiege.RAINBOW_SPRINGS, rows);
            ReflectionTestUtils.setField(halls, "stored", stored);
            hall().setSiege(null);
            ReflectionTestUtils.setField(
                    hall(), "siegeBeganAt", ClockBridge.wallClock().instant().minus(afterTheBegin));
            siege.load();
        }

        /** Who went into the arenas is forgotten first, or they would be sent home. */
        private static void forgetTheGames(ClanHallSiege<?> siege) {
            final Object arenas = ReflectionTestUtils.getField(siege.registrations(), "arenas");
            ((Set<?>) ReflectionTestUtils.getField(arenas, "players")).clear();
            siege.battle().ifPresent(HallBattle::ends);
            ReflectionTestUtils.setField(siege, "battle", null);
        }

        /** Its leader and four members, all of them in one party before the messenger. */
        private static void found(RecordedFight fight, String name, UUID row) {
            final List<Player> members = IntStream.range(0, 5)
                    .mapToObj(number -> fight.player(name + number, PlayerClass.WARLORD, 80, 0))
                    .toList();
            final Player leader = members.getFirst();
            final Clan clan = new Clan(IdManager.getInstance().handleOf(row), row, name);
            members.forEach(member -> clan.addClanMember(member, 0));
            clan.setLeader(clan.getClanMember(leader.getObjectId()));
            clan.setLevel(5);
            clans().put(clan.getId(), clan);
            final Party party = new Party(leader, PartyDistributionType.FINDERS_KEEPERS);
            leader.setParty(party);
            members.stream().skip(1).forEach(member -> member.joinParty(party));
            members.forEach(member -> {
                member.setInvul(true);
                member.teleToLocation(World.getNpc(MESSENGER).getLocation(), 0, 0);
                member.onTeleported();
            });
        }

        private UUID insertClan() {
            final UUID id = EntityIds.next();
            jdbc.sql("INSERT INTO clans (id, name, leader_character_id) VALUES (?, ?, ?)")
                    .params(id, "h" + id.toString().replace("-", "").substring(17), insertCharacter(jdbc))
                    .update();
            return id;
        }

        private void register(RecordedFight fight, String clan, int decrees) {
            fight.act(() -> fight.give(leader(fight, clan), WAR_DECREE, decrees));
            click(fight, clan, MESSENGER, "Register");
        }

        /** Its leader talks to the NPC and follows the links, one after the other. */
        private void click(RecordedFight fight, String clan, int npc, String... links) {
            fight.act(() -> {
                final Player leader = leader(fight, clan);
                leader.teleToLocation(World.getNpc(npc).getLocation(), 0, 0);
                leader.onTeleported();
                World.getNpc(npc).openTalk(leader, 0);
            });
            for (String link : links) {
                fight.play(Duration.ofSeconds(1));
                fight.act(() -> {
                    ((ContextCommandHandler<Player, FollowLink>)
                                    context.getBean(FollowLink.class.getPackageName() + ".FollowLinkHandler"))
                            .handle(leader(fight, clan), new FollowLink("Script RainbowSpringsChateau " + link));
                    party(fight, clan).forEach(Player::onTeleported);
                });
            }
            fight.play(Duration.ofSeconds(1));
        }

        private static boolean takesPart(RecordedFight fight, String clan) {
            return siege().checkIsAttacker(clan(fight, clan));
        }

        private static boolean isInAnArena(Player player) {
            return ARENAS.stream().anyMatch(arena -> player.isInsideRadius2D(arena, 300));
        }

        private static String wordOf(RecordedFight fight, String clan) {
            return WORDS.stream()
                    .filter(word -> fight.read(clan + 0, word))
                    .findFirst()
                    .orElseThrow();
        }

        private static int itemOf(int letter) {
            return LETTER_A + LETTERS.indexOf(letter);
        }

        private static Stream<Player> party(RecordedFight fight, String clan) {
            return IntStream.range(0, 5).mapToObj(number -> fight.creature(clan + number));
        }

        private static Player leader(RecordedFight fight, String clan) {
            return fight.creature(clan + 0);
        }

        private static Clan clan(RecordedFight fight, String name) {
            return leader(fight, name).getClan();
        }

        private static long count(RecordedFight fight, String clan, int item) {
            return leader(fight, clan).getInventory().getInventoryItemCount(item, -1);
        }

        /** {@code null} when that arena has none. */
        private static Npc gourd(int arena) {
            return World.getNpc(GOURDS.get(arena));
        }

        private static List<Npc> chests(Player near) {
            return World.getVisibleObjectsInRange(near, Npc.class, 700).stream()
                    .filter(npc -> npc.getId() == CHEST)
                    .toList();
        }

        private static boolean isEmptyOf(RecordedFight fight, List<String> clans) {
            return Stream.concat(YETIS.stream(), GOURDS.stream()).allMatch(id -> World.getNpc(id) == null)
                    && clans.stream()
                            .allMatch(clan -> chests(leader(fight, clan)).isEmpty());
        }

        @SuppressWarnings("unchecked")
        private static Map<Integer, Clan> clans() {
            return (Map<Integer, Clan>) ReflectionTestUtils.getField(ClanTable.getInstance(), "clans");
        }

        private static SiegableHall hall() {
            return CHSiegeManager.getInstance().getSiegableHall(ClanHallSiege.RAINBOW_SPRINGS);
        }

        private static ClanHallSiege<?> siege() {
            return hall().getSiege();
        }
    }

    /** Three halls have a lord: the clan that has hurt him most gets the hall, whoever strikes the last blow. */
    @Nested
    @Order(3)
    class SiegesOfHallsWithALord {
        private enum Hall {
            DEVASTATED_CASTLE(ClanHallSiege.DEVASTATED_CASTLE, 35_410, true, new Location(178_390, -13_500, -2_200)),
            /** Its siege waits for the night. */
            FORTRESS_OF_THE_DEAD(ClanHallSiege.FORTRESS_OF_DEAD, 35_629, true, new Location(58_100, -31_300, 300)),
            /** Nobody registers, and Nurka comes to one of three places. */
            FORTRESS_OF_RESISTANCE(ClanHallSiege.FORTRESS_OF_RESISTANCE, 35_375, false, null);

            private final int id;
            private final int lord;
            private final boolean registers;
            /** Where the attackers may set up their headquarters, {@code null} for a hall without such a place. */
            private final Location headquarters;

            Hall(int id, int lord, boolean registers, Location headquarters) {
                this.id = id;
                this.lord = lord;
                this.registers = registers;
                this.headquarters = headquarters;
            }
        }

        /** All but the last one take part; that has another hall. */
        private static final List<String> CLANS = List.of("Strong", "Weak", "Stranger");

        private static final int ANOTHER_HALL = 22;
        private static final int BUILD_HEADQUARTERS = 247;
        private static final int GEMSTONE_C = 2_131;
        /** In minutes of the day of the game, for the dead. */
        private static final int NIGHT_ENDS = 7 * 60;

        private static final Duration UNTIL_THE_SIEGE = Duration.ofHours(1);

        private Hall hall;

        @Autowired
        JdbcClient jdbc;

        /** Nor is the damage of a stranger in the way of the one that has done most. */
        @ParameterizedTest
        @EnumSource(Hall.class)
        void clan_shouldWin_withMoreDamageThanTheOneThatKills(Hall hall) {
            stage(hall, fight -> {
                begin(fight);
                fight.act(() -> strike(fight, "Stranger", 0.5));
                fight.act(() -> strike(fight, "Strong", 0.3));
                fight.act(() -> kill(fight, "Weak"));
                requireTheEnd(fight);
                fight.require("the strong one has the hall", () -> owns(fight, "Strong"));
            });
        }

        /** Nobody who takes part has hurt him. */
        @ParameterizedTest
        @EnumSource(Hall.class)
        void siege_shouldEndInADraw_whenAStrangerKillsTheLord(Hall hall) {
            stage(hall, fight -> {
                begin(fight);
                fight.act(() -> kill(fight, "Stranger"));
                requireTheEnd(fight);
                fight.require("the hall has no owner", () -> hall().getOwnerId() == 0);
            });
        }

        /** The damage from before is not stored: with it the strong one would have won. */
        @ParameterizedTest
        @EnumSource(Hall.class)
        void clan_shouldWin_withTheDamageAfterARestart(Hall hall) {
            stage(hall, fight -> {
                begin(fight);
                fight.act(() -> strike(fight, "Strong", 0.7));
                fight.act(() -> strike(fight, "Weak", 0.1));
                restart(fight, Duration.ofMinutes(20));
                fight.require("the siege goes on", () -> hall().isInSiege());
                fight.require("the lord stands whole", () -> lord().getCurrentHp() == lord().getMaxHp());

                fight.act(() -> strike(fight, "Weak", 0.7));
                fight.act(() -> kill(fight, "Strong"));
                requireTheEnd(fight);
                fight.require("the weak one has the hall", () -> owns(fight, "Weak"));
            });
        }

        @ParameterizedTest
        @EnumSource(Hall.class)
        void siege_shouldGoOnAfterARestart_untilItsUsualEnd(Hall hall) {
            stage(hall, fight -> {
                begin(fight);
                restart(fight, Duration.ofMinutes(59));
                fight.play(Duration.ofSeconds(30));
                fight.require(
                        "it goes on",
                        () -> hall().isInSiege()
                                && hall().getSiegeZone().isActive()
                                && (siege().checkIsAttacker(clan(fight, "Weak")) == hall.registers));
                fight.require("with the lord", () -> lord() != null);

                fight.play(Duration.ofSeconds(30));
                requireTheEnd(fight);
                fight.require("the hall has no owner", () -> hall().getOwnerId() == 0);
            });
        }

        /** The client says it of a "castle / fortress / hideout siege". */
        @ParameterizedTest
        @EnumSource(value = Hall.class, names = "FORTRESS_OF_RESISTANCE", mode = EnumSource.Mode.EXCLUDE)
        void attacker_shouldSetUpItsHeadquarters_andGetUpThere(Hall hall) {
            stage(hall, fight -> {
                buildHeadquarters(fight, "Strong", hall.headquarters);
                fight.require("there is none without a siege", () -> World.getNpc(SiegeFlag.HEADQUARTERS) == null);

                begin(fight);
                buildHeadquarters(fight, "Stranger", hall.headquarters);
                buildHeadquarters(
                        fight,
                        "Weak",
                        new Location(
                                hall.headquarters.getX(), hall.headquarters.getY() + 2_000, hall.headquarters.getZ()));
                fight.require(
                        "none for a stranger, and none outside the place for it",
                        () -> World.getNpc(SiegeFlag.HEADQUARTERS) == null);
                buildHeadquarters(fight, "Strong", hall.headquarters);
                fight.require(
                        "an attacker has one",
                        () -> siege().getAttackerClan(clan(fight, "Strong")).getNumFlags() == 1);

                fight.act(() -> {
                    final Player leader = leader(fight, "Strong");
                    leader.teleToLocation(
                            hall.headquarters.getX() + 1_000, hall.headquarters.getY(), hall.headquarters.getZ());
                    leader.onTeleported();
                    leader.setInvul(false);
                    leader.reduceCurrentHp(leader.getMaxHp() + leader.getMaxCp() + 1, leader(fight, "Weak"), null);
                });
                fight.play(Duration.ofSeconds(1));
                fight.act(() -> RestartPoints.choose(leader(fight, "Strong"), RestartPoint.SIEGE_HQ));
                fight.play(Duration.ofSeconds(1));
                fight.act(() -> leader(fight, "Strong").onTeleported());
                fight.require(
                        "who has died gets up there",
                        () -> !leader(fight, "Strong").isDead()
                                && leader(fight, "Strong").isInsideRadius2D(hall.headquarters, 200));

                fight.act(() -> siege().endInADraw());
                fight.play(Duration.ofSeconds(2));
                fight.require("it goes with the siege", () -> World.getNpc(SiegeFlag.HEADQUARTERS) == null);
            });
        }

        private void buildHeadquarters(RecordedFight fight, String clan, Location place) {
            fight.act(() -> {
                final Player leader = leader(fight, clan);
                leader.teleToLocation(place, 0, 0);
                leader.onTeleported();
                fight.give(leader, GEMSTONE_C, 300);
                final Skill headquarters = SkillData.getInstance().getSkill(BUILD_HEADQUARTERS, 1);
                Skills.grant(leader, SkillSource.SIEGE, List.of(headquarters));
                leader.useMagic(headquarters, false, false);
            });
            fight.play(Duration.ofSeconds(6));
        }

        private void stage(Hall hall, Consumer<RecordedFight> play) {
            this.hall = hall;
            final Map<String, UUID> rows = CLANS.stream().collect(Collectors.toMap(name -> name, _ -> insertClan()));
            StatCalculation.onLoop(() -> {
                try {
                    return RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                        fight.act(() -> {
                            siege().cancelSiegeTask();
                            CLANS.forEach(name -> found(fight, name, rows.get(name)));
                            // They have not joined their clans as players do, so nobody has been told of it.
                            SiegeSides.tell(CLANS.stream()
                                    .map(name -> leader(fight, name))
                                    .toList());
                        });
                        try {
                            play.accept(fight);
                        } finally {
                            fight.act(() -> {
                                siege().cancelSiegeTask();
                                siege().endSiege();
                                hall().free();
                                CLANS.forEach(
                                        name -> clans().remove(clan(fight, name).getId()));
                            });
                        }
                    });
                } finally {
                    siege().updateSiege();
                }
            });
        }

        private void begin(RecordedFight fight) {
            fight.act(() -> {
                if (hall.registers) {
                    for (String name : List.of("Strong", "Weak")) {
                        CHSiegeManager.getInstance().registerClan(clan(fight, name), hall(), leader(fight, name));
                    }
                }
                clan(fight, "Stranger").setHideoutId(ANOTHER_HALL);
                siege().prepareOwner();
            });
            fight.require("the registration is over", () -> hall().isWaitingBattle());
            fight.skip(UNTIL_THE_SIEGE);
            fight.play(Duration.ofSeconds(1));
            final Duration[] putOff = {Duration.ZERO};
            fight.act(() -> {
                if (!hall().isInSiege()) {
                    putOff[0] = Duration.ofMillis(hall().getNextSiegeTime() - ClockBridge.wallMillis());
                }
            });
            fight.skip(putOff[0]);
            fight.play(Duration.ofSeconds(1));
            fight.require("the siege has begun", () -> hall().isInSiege());
            fight.require(
                    "the dead wait for the night",
                    () -> (hall != Hall.FORTRESS_OF_THE_DEAD) || (GameTime.minutesOfDay() < NIGHT_ENDS));
            fight.require("the lord holds the castle", () -> lord() != null);
            fight.require("the clans take part", () -> siege().getAttackerCount() == (hall.registers ? 2 : 0));
        }

        private void strike(RecordedFight fight, String clan, double partOfHisHealth) {
            lord().reduceCurrentHp(lord().getMaxHp() * partOfHisHealth, leader(fight, clan), null);
        }

        private void kill(RecordedFight fight, String clan) {
            lord().reduceCurrentHp(lord().getCurrentHp() + 1, leader(fight, clan), null);
        }

        private void requireTheEnd(RecordedFight fight) {
            fight.play(Duration.ofSeconds(8));
            fight.require(
                    "the siege is over",
                    () -> hall().isRegistering()
                            && hall().stateRows().getFirst().siegeBeganAt() == null
                            && (siege().getAttackerCount() == 0));
            fight.require("the lord is gone", () -> lord() == null);
            fight.require(
                    "the next one is some days ahead",
                    () -> Duration.ofMillis(hall().getNextSiegeTime() - ClockBridge.wallMillis())
                                    .compareTo(Duration.ofDays(1))
                            > 0);
        }

        /** What is left of the siege is its rows: the clans, and its begin. */
        @SuppressWarnings("unchecked")
        private void restart(RecordedFight fight, Duration afterTheBegin) {
            final CHSiegeManager[] halls = new CHSiegeManager[1];
            final StoredSiegableHall[] rows = new StoredSiegableHall[1];
            fight.act(() -> {
                halls[0] = CHSiegeManager.getInstance();
                rows[0] = StoredSiegableHall.builder()
                        .functions(List.of())
                        .attackers(siege().registrations().rows().attackers())
                        .flagWarAttackers(List.of())
                        .flagWarMembers(List.of())
                        .rainbowSpringsAttackers(List.of())
                        .build();
                siege().cancelSiegeTask();
                siege().endSiege();
                siege().cancelSiegeTask();
            });
            fight.play(Duration.ofSeconds(1));
            fight.require("nothing is left in memory", () -> (lord() == null) && (siege().getAttackerCount() == 0));
            fight.act(() -> {
                final Map<Integer, StoredSiegableHall> stored = new HashMap<>(
                        (Map<Integer, StoredSiegableHall>) ReflectionTestUtils.getField(halls[0], "stored"));
                stored.put(hall.id, rows[0]);
                ReflectionTestUtils.setField(halls[0], "stored", stored);
                final ClanHallSiege<?> siege = siege();
                hall().setSiege(null);
                ReflectionTestUtils.setField(
                        hall(),
                        "siegeBeganAt",
                        ClockBridge.wallClock().instant().minus(afterTheBegin));
                siege.load();
            });
            fight.play(Duration.ofSeconds(1));
        }

        /** Far from the castle: the monsters around it would wake, and go to sleep only after the scene, on another loop. */
        private static void found(RecordedFight fight, String name, UUID row) {
            final Player leader = fight.player(name, PlayerClass.WARLORD, 80, 0);
            final Clan clan = new Clan(IdManager.getInstance().handleOf(row), row, name);
            clan.addClanMember(leader, 0);
            clan.setLeader(clan.getClanMember(leader.getObjectId()));
            clan.setLevel(5);
            clans().put(clan.getId(), clan);
            leader.setInvul(true);
        }

        private UUID insertClan() {
            final UUID id = EntityIds.next();
            jdbc.sql("INSERT INTO clans (id, name, leader_character_id) VALUES (?, ?, ?)")
                    .params(id, "g" + id.toString().replace("-", "").substring(17), insertCharacter(jdbc))
                    .update();
            return id;
        }

        private static Player leader(RecordedFight fight, String clan) {
            return fight.creature(clan);
        }

        private static Clan clan(RecordedFight fight, String name) {
            return leader(fight, name).getClan();
        }

        private boolean owns(RecordedFight fight, String clan) {
            return hall().getOwnerId() == clan(fight, clan).getId();
        }

        /** {@code null} while he is not there. */
        private Npc lord() {
            return World.getNpc(hall.lord);
        }

        @SuppressWarnings("unchecked")
        private static Map<Integer, Clan> clans() {
            return (Map<Integer, Clan>) ReflectionTestUtils.getField(ClanTable.getInstance(), "clans");
        }

        private SiegableHall hall() {
            return CHSiegeManager.getInstance().getSiegableHall(hall.id);
        }

        private ClanHallSiege<?> siege() {
            return hall().getSiege();
        }
    }

    /** Bandit Stronghold: two clans fight each other, the server goes down, and the one that is left meets the owner. */
    @Nested
    @Order(3)
    class WarOfTheFlags {
        private static final int MESSENGER = 35_437;
        private static final int FIRST_WARRIOR = 35_428;
        private static final int FIRST_FLAG = 35_423;
        private static final int WARRIOR_OF_GOLD = 35_430;
        private static final List<Integer> OUTER_DOORS = List.of(22_170_001, 22_170_002);
        private static final List<Integer> INNER_DOORS = List.of(22_170_003, 22_170_004);
        private static final Location CAMP_OF_THE_OWNER = new Location(81_981, -15_708, -1_858);
        private static final Location CAMP_OF_THE_LAST = new Location(84_375, -17_060, -1_860);
        private static final List<String> CLANS = List.of("Lords", "Gold", "Silver");
        private static final Duration UNTIL_THE_SIEGE = Duration.ofHours(1);
        private static final Duration GATHERING = Duration.ofMinutes(5);

        @Autowired
        JdbcClient jdbc;

        @ParameterizedTest(name = "the server goes down in the first war: {0}")
        @ValueSource(booleans = {false, true})
        void clan_shouldBeatTheOther_andThenTheOwner(boolean goesDown) {
            final Map<String, UUID> rows = CLANS.stream().collect(Collectors.toMap(name -> name, _ -> insertClan()));
            StatCalculation.onLoop(() -> {
                try {
                    return RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                        fight.act(() -> {
                            siege().cancelSiegeTask();
                            CLANS.forEach(name -> found(fight, name, rows.get(name)));
                        });
                        try {
                            play(fight, goesDown);
                        } finally {
                            fight.act(() -> {
                                siege().cancelSiegeTask();
                                siege().endSiege();
                                hall().free();
                                CLANS.forEach(
                                        name -> clans().remove(clan(fight, name).getId()));
                            });
                        }
                    });
                } finally {
                    siege().updateSiege();
                }
            });
        }

        private void play(RecordedFight fight, boolean goesDown) {
            fight.act(() -> {
                hall().setOwner(clan(fight, "Lords"));
            });
            // Who has no certificate is offered to pay.
            click(fight, "Gold", "Register wQuest", "Register wFee");
            click(fight, "Silver", "Register wQuest", "Register wFee");
            fight.require("both have paid", () -> adena(fight, "Gold") == 0 && adena(fight, "Silver") == 0);
            click(fight, "Gold", "35437-21.htm", "35437-18b.htm", "Select_NPC " + WARRIOR_OF_GOLD);
            fight.require(
                    "each has a flag of its own, and Gold the warrior of its choice",
                    () -> CHSiegeManager.getInstance().findFlagWarAttackers(ClanHallSiege.BANDIT_STRONGHOLD).stream()
                            .map(clan -> Arrays.asList(clan.flagNpcId(), clan.allyNpcId()))
                            .toList()
                            .equals(List.of(
                                    Arrays.asList(FIRST_FLAG, WARRIOR_OF_GOLD), Arrays.asList(FIRST_FLAG + 1, null))));
            fight.act(() -> siege().prepareOwner());
            fight.skip(UNTIL_THE_SIEGE);
            fight.play(Duration.ofSeconds(1));
            fight.require("the clans gather", () -> areOpen(OUTER_DOORS) && !hall().isInSiege());
            fight.require("the owner keeps its hall meanwhile", () -> owns(fight, "Lords"));
            fight.skip(GATHERING);
            fight.play(Duration.ofSeconds(2));
            fight.require("the gates are shut", () -> !areOpen(OUTER_DOORS));
            fight.require("the war has begun", () -> hall().isInSiege());
            requireTheWarOfTheChallengers(fight);

            if (goesDown) {
                fight.act(() -> restart(Duration.ofMinutes(30)));
                fight.play(Duration.ofSeconds(2));
                fight.require("the clans gather again", () -> areOpen(OUTER_DOORS) && !hall().isInSiege());
                fight.require("nobody stands on the field", () -> warriors().isEmpty());
                fight.skip(GATHERING);
                fight.play(Duration.ofSeconds(2));
                fight.require("the war goes on", () -> hall().isInSiege() && !areOpen(OUTER_DOORS));
                requireTheWarOfTheChallengers(fight);
                fight.act(() -> assertThat(hall().getSiegeTimeLeft())
                        .as("until its usual end")
                        .isBetween(Duration.ofMinutes(24), Duration.ofMinutes(25)));
            }

            fight.act(() -> warrior(FIRST_WARRIOR).doDie(leader(fight, "Gold")));
            fight.play(Duration.ofSeconds(8));
            fight.require("the way to the owner is open", () -> areOpen(INNER_DOORS));
            fight.require("nobody has won yet", () -> hall().isInSiege() && owns(fight, "Lords"));
            fight.skip(GATHERING);
            fight.play(Duration.ofSeconds(2));
            fight.require("and shut again", () -> !areOpen(INNER_DOORS));
            fight.require("the last challenger stands near the owner", () -> isNear(WARRIOR_OF_GOLD, CAMP_OF_THE_LAST));
            fight.require("who has a warrior too", () -> isNear(FIRST_WARRIOR, CAMP_OF_THE_OWNER));

            fight.act(() -> warrior(FIRST_WARRIOR).doDie(leader(fight, "Gold")));
            fight.play(Duration.ofSeconds(8));
            fight.require("the last clan has the hall", () -> owns(fight, "Gold"));
            fight.require(
                    "the war is over",
                    () -> hall().isRegistering() && warriors().isEmpty());
        }

        private static void requireTheWarOfTheChallengers(RecordedFight fight) {
            fight.require(
                    "each challenger has its warrior",
                    () -> warriors().stream()
                            .map(Npc::getId)
                            .sorted()
                            .toList()
                            .equals(List.of(FIRST_WARRIOR, WARRIOR_OF_GOLD)));
            fight.require(
                    "which spares its own clan alone",
                    () -> warrior(WARRIOR_OF_GOLD).spares(leader(fight, "Gold"))
                            && !warrior(WARRIOR_OF_GOLD).spares(leader(fight, "Silver")));
        }

        /** What is left of the war is its rows: the clans, their members and the warriors they have chosen, and its begin. */
        @SuppressWarnings("unchecked")
        private static void restart(Duration afterTheBegin) {
            final CHSiegeManager halls = CHSiegeManager.getInstance();
            final StoredSiegableHall rows = StoredSiegableHall.builder()
                    .functions(List.of())
                    .attackers(siege().registrations().rows().attackers())
                    .flagWarAttackers(siege().registrations().rows().flagWarAttackers())
                    .flagWarMembers(siege().registrations().rows().flagWarMembers())
                    .rainbowSpringsAttackers(List.of())
                    .build();
            final ClanHallSiege<?> siege = siege();
            siege.cancelSiegeTask();
            warriors().forEach(Npc::deleteMe);
            siege.clearAttackers();
            ReflectionTestUtils.setField(siege, "battle", null);
            hall().updateSiegeZone(false);
            hall().updateSiegeStatus(SiegeStatus.REGISTERING);
            final Map<Integer, StoredSiegableHall> stored =
                    new HashMap<>((Map<Integer, StoredSiegableHall>) ReflectionTestUtils.getField(halls, "stored"));
            stored.put(ClanHallSiege.BANDIT_STRONGHOLD, rows);
            ReflectionTestUtils.setField(halls, "stored", stored);
            hall().setSiege(null);
            ReflectionTestUtils.setField(
                    hall(), "siegeBeganAt", ClockBridge.wallClock().instant().minus(afterTheBegin));
            siege.load();
        }

        private static void found(RecordedFight fight, String name, UUID row) {
            final Player leader = fight.player(name, PlayerClass.WARLORD, 80, 0);
            final Clan clan = new Clan(IdManager.getInstance().handleOf(row), row, name);
            clan.addClanMember(leader, 0);
            clan.setLeader(clan.getClanMember(leader.getObjectId()));
            clan.setLevel(5);
            clans().put(clan.getId(), clan);
            fight.give(leader, Inventory.ADENA_ID, 200_000);
            leader.setInvul(true);
            leader.teleToLocation(World.getNpc(MESSENGER).getLocation(), 0, 0);
            leader.onTeleported();
        }

        private UUID insertClan() {
            final UUID id = EntityIds.next();
            jdbc.sql("INSERT INTO clans (id, name, leader_character_id) VALUES (?, ?, ?)")
                    .params(id, "f" + id.toString().replace("-", "").substring(17), insertCharacter(jdbc))
                    .update();
            return id;
        }

        /** Talks to the messenger and follows one link after the other; the server refuses one the open page does not offer. */
        @SuppressWarnings("unchecked")
        private void click(RecordedFight fight, String clan, String... links) {
            fight.act(() -> World.getNpc(MESSENGER).openTalk(leader(fight, clan), 0));
            for (String link : links) {
                fight.play(Duration.ofSeconds(1));
                fight.act(() -> ((ContextCommandHandler<Player, FollowLink>)
                                context.getBean(FollowLink.class.getPackageName() + ".FollowLinkHandler"))
                        .handle(leader(fight, clan), new FollowLink("Script BanditStronghold " + link)));
            }
            fight.play(Duration.ofSeconds(1));
        }

        private static long adena(RecordedFight fight, String clan) {
            return leader(fight, clan).getAdena();
        }

        private static Player leader(RecordedFight fight, String clan) {
            return fight.creature(clan);
        }

        private static Clan clan(RecordedFight fight, String name) {
            return leader(fight, name).getClan();
        }

        private static boolean owns(RecordedFight fight, String clan) {
            return hall().getOwnerId() == clan(fight, clan).getId();
        }

        private static boolean areOpen(List<Integer> doors) {
            return doors.stream()
                    .allMatch(id -> DoorData.getInstance().getDoor(id).isOpen());
        }

        private static List<Defender> warriors() {
            return World.getVisibleObjects().stream()
                    .filter(Defender.class::isInstance)
                    .map(Defender.class::cast)
                    .filter(npc ->
                            !npc.isDead() && (npc.getId() >= FIRST_WARRIOR) && (npc.getId() < (FIRST_WARRIOR + 5)))
                    .toList();
        }

        private static Defender warrior(int id) {
            return warriors().stream()
                    .filter(npc -> npc.getId() == id)
                    .findFirst()
                    .orElseThrow();
        }

        /** It walks to the middle of the field at once. */
        private static boolean isNear(int warrior, Location camp) {
            return warrior(warrior).isInsideRadius2D(camp, 500);
        }

        @SuppressWarnings("unchecked")
        private static Map<Integer, Clan> clans() {
            return (Map<Integer, Clan>) ReflectionTestUtils.getField(ClanTable.getInstance(), "clans");
        }

        private static SiegableHall hall() {
            return CHSiegeManager.getInstance().getSiegableHall(ClanHallSiege.BANDIT_STRONGHOLD);
        }

        private static ClanHallSiege<?> siege() {
            return hall().getSiege();
        }
    }

    /** The Tower of Naia: its lock and its rooms, and the challenge of the spores under it, which ends with Epidos. */
    @Nested
    @Order(3)
    class ChallengesOfTheTowerOfNaia {
        private static final int LOCK = 18_491;
        private static final int CONTROLLER = 18_492;
        private static final int FIRST_MANAGER = 18_494;
        private static final int ENTRANCE_OF_THE_ROOM = 18_250_001;
        private static final int EXIT_OF_THE_ROOM = 18_250_002;
        private static final Set<Integer> MONSTERS_OF_THE_ROOM = Set.of(22_393, 22_394);
        private static final int ELPY = 25_604;
        private static final int BASIC_SPORE = 25_613;
        private static final int SPORE_OF_FIRE = 25_605;
        private static final Set<Integer> SPORES_OF_THE_ELEMENTS = Set.of(SPORE_OF_FIRE, 25_606, 25_607, 25_608);
        private static final int EPIDOS_OF_FIRE = 25_610;
        private static final int CUBE = 32_376;
        private static final int DOOR_OF_THE_CORE = 18_250_025;
        private static final int POISON_OF_THE_CORE = 200_100;
        private static final Location BEFORE_THE_ROOM = new Location(-47_271, 246_098, -9_120);
        private static final Location IN_THE_ROOM = new Location(-46_200, 246_100, -9_120);
        private static final Location OUTSIDE = new Location(16_110, 243_841, 11_616);
        private static final Location IN_THE_CORE = new Location(-45_474, 247_450, -13_994);
        private static final Duration UNTIL_A_DEATH_IS_TOLD = Duration.ofSeconds(8);

        @Test
        void party_shouldBreakTheLock_andClearARoom_beforeItsTimeIsOver() {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    final Party party = new Party(player(fight, "hero"), PartyDistributionType.FINDERS_KEEPERS);
                    hero(fight).setParty(party);
                    player(fight, "mate").joinParty(party);
                    player(fight, "stranger");
                    bring(fight, World.getNpc(CONTROLLER).getLocation(), "hero", "mate");
                    ask(fight, CONTROLLER, "teleport", "hero");
                });
                try {
                    fight.require(
                            "the lock keeps the party out",
                            () -> isAt(fight, World.getNpc(CONTROLLER), "hero", "mate"));
                    fight.act(() -> {
                        final Npc lock = World.getNpc(LOCK);
                        lock.reduceCurrentHp(lock.getMaxHp() * 0.95, hero(fight), null);
                    });
                    fight.play(Duration.ofSeconds(1));
                    fight.act(() -> ask(fight, CONTROLLER, "teleport", "hero"));
                    fight.require("a broken one lets all of it in", () -> isAt(fight, BEFORE_THE_ROOM, "hero", "mate"));
                    fight.require("and is gone", () -> World.getNpc(LOCK) == null);

                    fight.act(() -> {
                        bring(fight, IN_THE_ROOM, "hero", "mate", "stranger");
                        ask(fight, FIRST_MANAGER, "go", "stranger");
                    });
                    fight.require(
                            "the machine obeys only a party",
                            () -> ofTheRoom(fight).isEmpty());
                    fight.act(() -> ask(fight, FIRST_MANAGER, "go", "hero"));
                    fight.require("who is not of it is put out", () -> isAt(fight, OUTSIDE, "stranger"));
                    fight.require(
                            "both doors are closed", () -> !isOpen(ENTRANCE_OF_THE_ROOM) && !isOpen(EXIT_OF_THE_ROOM));
                    fight.require(
                            "six monsters keep the room", () -> ofTheRoom(fight).size() == 6);
                    fight.act(() -> strikeDown(fight, ofTheRoom(fight)));
                    fight.play(UNTIL_A_DEATH_IS_TOLD);
                    fight.require("with the last of them the way on is open", () -> isOpen(EXIT_OF_THE_ROOM));

                    fight.play(Duration.ofMinutes(5));
                    fight.act(() -> arrive(fight, "hero", "mate"));
                    fight.require(
                            "five minutes later who is still there is put out",
                            () -> isAt(fight, OUTSIDE, "hero", "mate"));
                    fight.require(
                            "and the room waits for the next party",
                            () -> isOpen(ENTRANCE_OF_THE_ROOM) && !isOpen(EXIT_OF_THE_ROOM));
                    fight.act(() -> {
                        bring(fight, IN_THE_ROOM, "hero", "mate");
                        ask(fight, FIRST_MANAGER, "go", "hero");
                    });
                    fight.require("which finds it full", () -> ofTheRoom(fight).size() == 6);
                    fight.play(Duration.ofMinutes(15));
                    fight.require("the lock is there again", () -> World.getNpc(LOCK) != null);
                } finally {
                    fight.act(() -> forget(hero(fight)));
                }
            }));
        }

        @Test
        void hero_shouldCallEpidos_andFindTheElpyAgainAnotherDay() {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    player(fight, "hero");
                    bring(fight, IN_THE_CORE, "hero");
                });
                try {
                    fight.require("the way to the core is open", () -> isOpen(DOOR_OF_THE_CORE));
                    fight.act(() -> strikeDown(fight, around(fight, ELPY)));
                    fight.play(UNTIL_A_DEATH_IS_TOLD);
                    fight.require("the death of the elpy closes it", () -> !isOpen(DOOR_OF_THE_CORE));
                    fight.require("fills the core with poison", () -> isPoisoned());
                    fight.require(
                            "and with spores", () -> around(fight, BASIC_SPORE).size() == 10);
                    fight.act(() -> strikeDown(fight, around(fight, BASIC_SPORE)));

                    fight.play(UNTIL_A_DEATH_IS_TOLD);

                    // Fire alone: a spore of water, left alone, turns into fire after a minute.
                    // A death may bring wind or earth instead: there is more fire than chance can take away.
                    fight.act(() -> {
                        for (int i = 0; i < 20; i++) {
                            Quest.addSpawn(SPORE_OF_FIRE, IN_THE_CORE);
                        }
                    });
                    final boolean[] here = new boolean[1];
                    for (int second = 0; (second < 1_800) && !here[0]; second++) {
                        fight.play(Duration.ofSeconds(1));
                        fight.act(() -> {
                            strikeDown(fight, around(fight, SPORE_OF_FIRE));
                            here[0] = !around(fight, EPIDOS_OF_FIRE).isEmpty();
                        });
                    }
                    fight.require("the spores have become Epidos", () -> here[0]);
                    fight.require(
                            "all of them",
                            () -> near(fight, 3_000, SPORES_OF_THE_ELEMENTS).isEmpty());
                    fight.require("the poison is gone", () -> !isPoisoned());
                    fight.act(() -> strikeDown(fight, around(fight, EPIDOS_OF_FIRE)));
                    fight.play(UNTIL_A_DEATH_IS_TOLD);
                    fight.require(
                            "his death leaves the cube",
                            () -> around(fight, CUBE).size() == 1);
                    fight.require("and no elpy yet", () -> around(fight, ELPY).isEmpty());

                    fight.skip(Duration.ofHours(60));
                    fight.require(
                            "she comes back, in two days and a half at the latest",
                            () -> around(fight, ELPY).size() == 1);
                    fight.require("and the way is open", () -> isOpen(DOOR_OF_THE_CORE));
                    fight.act(() -> strikeDown(fight, around(fight, ELPY)));
                    fight.play(UNTIL_A_DEATH_IS_TOLD);
                    fight.require(
                            "for the next challenge",
                            () -> around(fight, BASIC_SPORE).size() == 10);
                } finally {
                    fight.act(() -> {
                        for (int left : List.of(BASIC_SPORE, CUBE)) {
                            around(fight, left).forEach(Npc::deleteMe);
                        }
                        forget(hero(fight));
                    });
                    fight.skip(Duration.ofHours(60));
                }
            }));
        }

        private static Player player(RecordedFight fight, String name) {
            final Player player = fight.player(name, PlayerClass.WARLORD, 85, 0);
            player.setInvul(true);
            // Without it Hellbound, with the tower on it, sends a player away.
            ScriptManager.getInstance()
                    .getScript("Q00130_PathToHellbound")
                    .newQuestState(player)
                    .setState(State.COMPLETED);
            return player;
        }

        private static void bring(RecordedFight fight, Location place, String... names) {
            for (String name : names) {
                fight.<Player>creature(name).teleToLocation(place, 0, 0);
            }
            arrive(fight, names);
        }

        private static void arrive(RecordedFight fight, String... names) {
            for (String name : names) {
                fight.<Player>creature(name).onTeleported();
            }
        }

        private static void ask(RecordedFight fight, int npc, String event, String name) {
            ScriptManager.getInstance()
                    .getScript("TowerOfNaia")
                    .onEvent(event, World.getNpc(npc), fight.creature(name));
            for (String each : List.of("hero", "mate", "stranger")) {
                arrive(fight, each);
            }
        }

        private static boolean isAt(RecordedFight fight, ILocational place, String... names) {
            return Stream.of(names)
                    .allMatch(name -> fight.<Player>creature(name).isInsideRadius3D(place, 300));
        }

        private static List<Npc> ofTheRoom(RecordedFight fight) {
            return near(fight, 1_500, MONSTERS_OF_THE_ROOM);
        }

        private static List<Npc> around(RecordedFight fight, int id) {
            return near(fight, 3_000, Set.of(id));
        }

        private static List<Npc> near(RecordedFight fight, int range, Set<Integer> ids) {
            return World.getVisibleObjectsInRange(hero(fight), Npc.class, range).stream()
                    .filter(npc -> !npc.isDead() && ids.contains(npc.getId()))
                    .filter(npc -> Math.abs(npc.getZ() - hero(fight).getZ()) < 400)
                    .toList();
        }

        private static void strikeDown(RecordedFight fight, List<Npc> npcs) {
            npcs.forEach(npc -> npc.reduceCurrentHp(npc.getMaxHp() + 1, hero(fight), null));
        }

        private static boolean isOpen(int door) {
            return DoorData.getInstance().getDoor(door).isOpen();
        }

        private static boolean isPoisoned() {
            return ZoneManager.getInstance().getZoneById(POISON_OF_THE_CORE).isEnabled();
        }
    }

    /** Pailaka with the injured dragon, once in the life of a character: from the shaman to the reward. */
    @Nested
    @Order(3)
    class RescueOfTheInjuredDragon {
        private static final int TEMPLATE = 45;
        private static final int SHAMAN = 32_499;
        private static final int SUPPORTER_AT_THE_ENTRANCE = 32_502;
        private static final int OFFICER = 32_509;
        private static final int SUPPORTER_WITH_THE_REWARD = 32_512;
        private static final int LATANA = 18_660;
        private static final int SPEAR = 13_052;
        private static final int ENHANCED_SPEAR = 13_053;
        private static final int COMPLETE_SPEAR = 13_054;
        private static final int FIRST_UPGRADE = 13_056;
        private static final int SECOND_UPGRADE = 13_057;
        private static final int SHIRT = 13_296;
        /** Recruits, footmen, warriors, officers, elite guards and their commanders: they carry the first upgrade. */
        private static final int[] FIRST_WALLS = {18_635, 18_636, 18_642, 18_646, 18_653, 18_654};
        /** Great magi, generals, head guards, the guards of the prophet and himself: the second one. */
        private static final int[] LAST_WALLS = {18_649, 18_650, 18_655, 18_657, 18_659};
        /** Behind the first wall, and where a player lands who walks past it. */
        private static final Location BEHIND_THE_FIRST_WALL = new Location(121_600, -45_700, -2_908);

        private static final Location BEFORE_THE_FIRST_WALL = new Location(123_167, -45_743, -3_023);

        @Test
        void player_shouldGrowTheSpear_defeatLatana_andBeRewardedOnce() {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = new InstanceWorld[1];
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.WARLORD, 75, 0);
                    hero.setInvul(true);
                    bring(hero, World.getNpc(SHAMAN).getLocation(), 0);
                    quest().newQuestState(hero);
                    quest().onEvent("start", World.getNpc(SHAMAN), hero);
                    quest().onEvent("3", World.getNpc(SHAMAN), hero);
                    hero.onTeleported();
                    run[0] = InstanceManager.getInstance().getWorld(hero);
                });
                try {
                    fight.require("he is in a Pailaka of his own", () -> run[0].getTemplateId() == TEMPLATE);
                    fight.act(() -> quest().onEvent("2", run[0].getNpc(SUPPORTER_AT_THE_ENTRANCE), hero(fight)));
                    fight.require("the supporter gives him the spear", () -> count(fight, SPEAR) == 1);

                    fight.act(() -> walkPastTheFirstWall(hero(fight), run[0].getInstanceId()));
                    fight.play(Duration.ofSeconds(1));
                    fight.act(() -> hero(fight).onTeleported());
                    fight.require(
                            "nobody walks past a wall that stands",
                            () -> hero(fight).isInsideRadius2D(BEFORE_THE_FIRST_WALL, 300));

                    strikeDown(fight, run[0], FIRST_WALLS);
                    fight.require("the walls have brought the first upgrade", () -> count(fight, FIRST_UPGRADE) == 1);
                    fight.act(() -> walkPastTheFirstWall(hero(fight), run[0].getInstanceId()));
                    fight.play(Duration.ofSeconds(1));
                    fight.require(
                            "past a fallen one he may go",
                            () -> hero(fight).isInsideRadius2D(BEHIND_THE_FIRST_WALL, 300));
                    fight.act(() -> quest().onEvent("1", run[0].getNpc(OFFICER), hero(fight)));
                    fight.require(
                            "the officer enhances the spear",
                            () -> (count(fight, ENHANCED_SPEAR) == 1) && (count(fight, SPEAR) == 0));
                    strikeDown(fight, run[0], LAST_WALLS);
                    fight.require("the last walls have brought the second", () -> count(fight, SECOND_UPGRADE) == 1);
                    fight.act(() -> quest().onEvent("1", run[0].getNpc(OFFICER), hero(fight)));
                    fight.require("the spear is complete", () -> count(fight, COMPLETE_SPEAR) == 1);

                    fight.act(() -> bring(hero(fight), new Location(105_600, -41_800, -1_800), run[0].getInstanceId()));
                    fight.play(Duration.ofSeconds(45));
                    fight.require(
                            "after the film Latana fights",
                            () -> !((Attackable) run[0].getNpc(LATANA)).isCoreAIDisabled());
                    fight.require(
                            "with him",
                            () -> hero(fight) == run[0].getNpc(LATANA).getTarget());
                    strikeDown(fight, run[0], LATANA);
                    fight.require(
                            "with her defeat somebody comes with the reward",
                            () -> alive(run[0], SUPPORTER_WITH_THE_REWARD) == 1);
                    fight.act(() -> {
                        quest().onEvent("1", run[0].getNpc(SUPPORTER_WITH_THE_REWARD), hero(fight));
                        quest().onEvent("1", run[0].getNpc(SUPPORTER_WITH_THE_REWARD), hero(fight));
                    });
                    fight.require("he is rewarded once", () -> count(fight, SHIRT) == 1);
                    fight.require("and the spear stays there", () -> count(fight, COMPLETE_SPEAR) == 0);
                    fight.play(Duration.ofMillis(GeneralConfig.INSTANCE_FINISH_TIME)
                            .plusSeconds(1));
                    fight.act(() -> hero(fight).onTeleported());
                    fight.require(
                            "the run is closed",
                            () -> InstanceManager.getInstance().getInstance(run[0].getInstanceId()) == null);
                    fight.require(
                            "he is with the shaman again",
                            () -> (hero(fight).getInstanceId() == 0)
                                    && hero(fight).isInsideRadius2D(World.getNpc(SHAMAN), 300));
                    fight.act(() -> {
                        quest().onEvent("start", World.getNpc(SHAMAN), hero(fight));
                        quest().onEvent("3", World.getNpc(SHAMAN), hero(fight));
                    });
                    fight.require(
                            "who has done it does not enter again",
                            () -> hero(fight).getInstanceId() == 0);
                } finally {
                    fight.act(() -> {
                        InstanceManager.getInstance().destroyInstance(run[0].getInstanceId());
                        forget(hero(fight));
                    });
                }
            }));
        }

        private static void bring(Player player, Location place, int instance) {
            player.teleToLocation(place, instance, 0);
            player.onTeleported();
        }

        /** On foot: who is still loading a place enters no zone. */
        private static void walkPastTheFirstWall(Player player, int instance) {
            bring(player, BEFORE_THE_FIRST_WALL, instance);
            player.setXYZ(BEHIND_THE_FIRST_WALL);
            player.revalidateZone(true);
        }

        private static long count(RecordedFight fight, int item) {
            return hero(fight).getInventory().getInventoryItemCount(item, -1);
        }

        private static long alive(InstanceWorld run, int id) {
            return run.getAliveNpcs(id).stream().filter(Npc::isSpawned).count();
        }

        private static void strikeDown(RecordedFight fight, InstanceWorld run, int... ids) {
            fight.act(() -> run.getAliveNpcs(ids).stream()
                    .filter(Npc::isSpawned)
                    .forEach(npc -> npc.reduceCurrentHp(npc.getMaxHp() + 1, hero(fight), null)));
            fight.play(Duration.ofSeconds(8));
        }

        private static Quest quest() {
            return ScriptManager.getInstance().getScript("Q00144_PailakaInjuredDragon");
        }
    }

    /** Seer Ugoros receives one guest at a time, who has a pass for him. */
    @Nested
    @Order(3)
    class GuestsOfUgoros {
        private static final int UGOROS = 18_863;
        private static final int BATRACOS = 32_740;
        private static final int ABYSS_WEED = 18_867;
        private static final int PASS = 15_496;
        private static final int HIGH_GRADE_SCALE = 15_497;
        private static final int MIDDLE_GRADE_SCALE = 15_498;
        private static final String SCRIPT = "SeerUgoros";
        private static final String QUEST = "Q00288_HandleWithCare";
        private static final Location HIS_ROOM = new Location(96_804, 85_604, -3_720);
        private static final Location AT_THE_DOOR = new Location(94_763, 83_562, -3_425);

        /** He eats the weed when nobody keeps him from it, and then his scales are worth less. */
        @ParameterizedTest(name = "the guest strikes the weed: {0}")
        @ValueSource(booleans = {true, false})
        void guest_shouldBringBackAScale_andTheNextOneFindHimAgain(boolean strikesTheWeed) {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    beginAnew();
                    for (String name : List.of("hero", "next")) {
                        final Player guest = fight.player(name, PlayerClass.WARLORD, 82, 0);
                        guest.setInvul(true);
                        bring(guest, AT_THE_DOOR);
                        final QuestState quest =
                                ScriptManager.getInstance().getScript(QUEST).newQuestState(guest);
                        quest.setState(State.STARTED);
                        quest.setCond(1);
                    }
                    ask(hero(fight), "teleportInside");
                });
                try {
                    fight.require("without a pass nobody gets in", () -> !isInHisRoom(hero(fight)));
                    fight.act(() -> {
                        fight.give(hero(fight), PASS, 1);
                        ask(hero(fight), "teleportInside");
                    });
                    fight.require("with one he does", () -> isInHisRoom(hero(fight)));
                    fight.require("and the pass is gone", () -> count(hero(fight), PASS) == 0);
                    fight.act(() -> {
                        fight.give(next(fight), PASS, 1);
                        ask(next(fight), "teleportInside");
                    });
                    fight.require("the next one waits", () -> !isInHisRoom(next(fight)));
                    fight.require("and keeps the pass", () -> count(next(fight), PASS) == 1);

                    fight.act(() -> seer().reduceCurrentHp(seer().getMaxHp() / 2.0, hero(fight), null));
                    final double[] health = new double[1];
                    fight.act(() -> health[0] = seer().getCurrentHp());
                    final boolean[] gone = new boolean[1];
                    for (int step = 0; (step < 240) && !gone[0]; step++) {
                        fight.play(Duration.ofMillis(250));
                        fight.act(() -> gone[0] = hasGoneForTheWeed());
                    }
                    fight.require("he goes for the abyss weed", this::hasGoneForTheWeed);
                    if (strikesTheWeed) {
                        fight.act(() -> hunted().reduceCurrentHp(1, hero(fight), null));
                        // Not longer: he goes for the next weed at once, and may eat that one.
                        fight.play(Duration.ofMillis(200));
                    } else {
                        fight.act(() -> hunted().doDie(seer()));
                        fight.play(Duration.ofSeconds(4));
                        fight.require("it makes him stronger", () -> seer().getCurrentHp() > health[0]);
                    }
                    fight.act(() -> seer().doDie(hero(fight)));
                    fight.play(Duration.ofSeconds(8));
                    fight.require(
                            "the scale tells whether he has eaten",
                            () -> (count(hero(fight), HIGH_GRADE_SCALE) == (strikesTheWeed ? 1 : 0))
                                    && (count(hero(fight), MIDDLE_GRADE_SCALE) == (strikesTheWeed ? 0 : 1)));

                    fight.play(Duration.ofSeconds(50));
                    fight.act(() -> hero(fight).onTeleported());
                    fight.require("the guest is shown out", () -> hero(fight).isInsideRadius2D(AT_THE_DOOR, 300));
                    fight.play(Duration.ofSeconds(12));
                    fight.require("he is there again", () -> seer() != null);
                    fight.act(() -> ask(next(fight), "teleportInside"));
                    fight.require("for the next one", () -> isInHisRoom(next(fight)));
                    fight.act(() -> ask(next(fight), "teleport_back"));
                    fight.require("who may go at once", () -> next(fight).isInsideRadius2D(AT_THE_DOOR, 300));
                    fight.play(Duration.ofSeconds(4));
                } finally {
                    fight.act(() -> List.of(hero(fight), next(fight)).forEach(HighFiveApplicationTest::forget));
                }
            }));
        }

        private void beginAnew() {
            final Quest old = ScriptManager.getInstance().getScript(SCRIPT);
            if (old == null) {
                // The server may have brought him before, and he walks about by its clock.
                World.getVisibleObjects().stream()
                        .filter(object -> (object instanceof Npc npc) && (npc.getId() == UGOROS))
                        .toList()
                        .forEach(object -> ((Npc) object).deleteMe());
                ReflectionTestUtils.invokeMethod(newScript(SCRIPT), "come");
                return;
            }
            // His timers of before run on the loop of the server, which waits, and keep new ones from starting.
            old.cancelQuestTimers("ugoros_respawn");
            old.cancelQuestTimers("ugoros_shout");
            old.onEvent(seer() == null ? "ugoros_respawn" : "ugoros_shout", null, null);
            seer().teleToLocation(HIS_ROOM);
        }

        private static void bring(Player player, Location place) {
            player.teleToLocation(place, 0, 0);
            player.onTeleported();
        }

        private void ask(Player player, String event) {
            final Npc batracos = World.getNpc(BATRACOS);
            final Quest old = ScriptManager.getInstance().getScript(SCRIPT);
            if (old == null) {
                context.getBean(Scripts.class).click(SCRIPT, event, player, batracos);
            } else {
                old.onEvent(event, batracos, player);
            }
            player.onTeleported();
        }

        private static Player next(RecordedFight fight) {
            return fight.creature("next");
        }

        /** {@code null} while he is dead. */
        private static Npc seer() {
            final Npc seer = World.getNpc(UGOROS);
            return (seer == null) || seer.isDead() ? null : seer;
        }

        private static Creature hunted() {
            return seer().asAttackable().getMostHated();
        }

        private boolean hasGoneForTheWeed() {
            return (hunted() instanceof Npc weed) && (weed.getId() == ABYSS_WEED) && !weed.isDead();
        }

        private static boolean isInHisRoom(Player player) {
            return player.isInsideRadius2D(HIS_ROOM, 1_500);
        }

        private static long count(Player player, int item) {
            return player.getInventory().getInventoryItemCount(item, -1);
        }
    }

    /** The Crystal Caverns by the way of the Emerald Square, from the Oracle Guide to Darnel and Baylor and back to it. */
    @Nested
    @Order(3)
    class RunOfTheCrystalCaverns {
        private static final int TEMPLATE = 10;
        private static final int GUIDE_AT_THE_ENTRANCE = 32_281;
        private static final int GUIDE_BEHIND_A_BOSS = 32_280;
        private static final int GUIDE_BEHIND_BAYLOR = 32_279;
        private static final int CONTAMINATED_CRYSTAL = 9_690;
        private static final int SECRET_KEY = 9_694;
        private static final int BLUE_CRYSTAL = 9_695;
        private static final int RED_CRYSTAL = 9_696;
        private static final int CLEAR_CRYSTAL = 9_697;
        private static final int LOHAN = 22_275;
        private static final int PROVO = 22_277;
        private static final int TOURMALINE = 22_292;
        private static final int TEROD = 22_301;
        private static final int DOLPH = 22_299;
        private static final int DARNEL = 25_531;
        private static final int BAYLOR = 29_099;
        private static final int ALARM = 18_474;
        private static final int DETECT_TRAP = 470;
        private static final int DEFUSE_TRAP = 471;
        private static final int TEARS = 25_534;
        private static final int GOLEM = 32_328;
        private static final int CRYSTAL_FRAGMENT = 9_693;
        private static final int SCALE_OF_A_DRAGON = 2_369;
        private static final int KECHI = 25_532;
        private static final int HENCHMAN = 25_533;
        private static final int RED_CORAL = 9_692;
        private static final int HEAL = 1_011;
        private static final int FALSE_ORACLE = 32_274;
        private static final int FIRST_ORACLE = 32_275;
        private static final List<Location> BEHIND_THE_ORACLES = List.of(
                new Location(147_529, 152_587, -12_169),
                new Location(150_194, 152_610, -12_169),
                new Location(149_743, 149_986, -12_141));
        private static final int LEVEL = 82;
        /** The secret rooms behind a door each; the first is behind the trap. */
        private static final List<Location> SECRET_ROOMS = List.of(
                new Location(144_213, 142_492, -11_850),
                new Location(147_442, 143_729, -12_200),
                new Location(149_477, 143_528, -12_075));

        private static final int FIRST_SECRET_DOOR = 24_220_002;
        private static final Location DOOR_OF_THE_STEAM = new Location(144_653, 152_606, -12_126);
        private static final Location DEEP_IN_THE_STEAM = new Location(146_795, 152_641, -12_165);

        @Test
        void party_shouldReachDarnelAndBaylor_andWaitForTheNextDay() {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = new InstanceWorld[1];
                fight.act(() -> {
                    gather(fight);
                    run[0] = enter(fight);
                });
                try {
                    fight.require("both are in the caverns", () -> areInside(fight, run[0]));
                    fight.require(
                            "the run is taken with the entry", () -> isTaken(hero(fight)) && isTaken(mate(fight)));

                    fight.act(
                            () -> script().onEvent("EmeraldSteam", run[0].getNpc(GUIDE_AT_THE_ENTRANCE), hero(fight)));
                    fight.require("the way to the gatekeepers is open", () -> isOpen(run[0], 24_220_021));
                    fight.require(
                            "two guards stand beside each of them",
                            () -> (alive(run[0], 22_276) == 2) && (alive(run[0], 22_278) == 2));
                    strikeDown(fight, run[0], LOHAN);
                    fight.require("with Lohan's death the other way is closed", () -> alive(run[0], PROVO) == 0);
                    clear(fight, run[0]);
                    for (int guard : new int[] {TOURMALINE, TEROD, TOURMALINE, DOLPH}) {
                        fight.require("one guard after the other", () -> alive(run[0], guard) == 1);
                        strikeDown(fight, run[0], guard);
                    }

                    fight.act(() -> {
                        bring(hero(fight), new Location(143_680, 142_608, -11_886), run[0].getInstanceId());
                        final Trap trap = Objects.requireNonNull(
                                World.getNearestVisibleObjectInRange(hero(fight), Trap.class, 300, _ -> true));
                        SkillData.getInstance().getSkill(DETECT_TRAP, 7).applyEffects(hero(fight), trap);
                        SkillData.getInstance().getSkill(DEFUSE_TRAP, 7).applyEffects(hero(fight), trap);
                    });
                    fight.play(Duration.ofSeconds(1));
                    fight.require("the trap held the first secret room shut", () -> isOpen(run[0], 24_220_001));
                    clear(fight, run[0]);

                    fight.act(() -> fight.give(hero(fight), SECRET_KEY, SECRET_ROOMS.size()));
                    for (int room = 0; room < SECRET_ROOMS.size(); room++) {
                        final int door = FIRST_SECRET_DOOR + room;
                        final Location place = SECRET_ROOMS.get(room);
                        fight.act(() -> bring(hero(fight), place, run[0].getInstanceId()));
                        fight.play(Duration.ofSeconds(1));
                        fight.require("the key opens the room", () -> isOpen(run[0], door));
                        if (room == (SECRET_ROOMS.size() - 1)) {
                            fight.act(
                                    () -> monsters(run[0]).stream().skip(1).forEach(monster -> strike(fight, monster)));
                            fight.play(Duration.ofSeconds(8));
                            fight.require(
                                    "Darnel waits for the last of them",
                                    () -> (alive(run[0], DARNEL) == 0)
                                            && !monsters(run[0]).isEmpty());
                        }
                        clear(fight, run[0]);
                    }
                    fight.require("the keys are used up", () -> count(hero(fight), SECRET_KEY) == 0);
                    fight.require("Darnel is here", () -> alive(run[0], DARNEL) == 1);
                    fight.require(
                            "and the way to him open", () -> isOpen(run[0], 24_220_005) && isOpen(run[0], 24_220_006));
                    strikeDown(fight, run[0], DARNEL);
                    fight.require(
                            "each has a blue crystal for the contaminated one",
                            () -> both(fight).stream()
                                    .allMatch(player -> (count(player, BLUE_CRYSTAL) == 1)
                                            && (count(player, CONTAMINATED_CRYSTAL) == 0)));

                    fight.act(() -> {
                        both(fight)
                                .forEach(player ->
                                        bring(player, new Location(152_761, 145_950, -12_588), run[0].getInstanceId()));
                        script().onTalk(run[0].getNpc(GUIDE_BEHIND_A_BOSS), hero(fight));
                        arrive(fight);
                    });
                    fight.require(
                            "nobody comes to Baylor with one crystal",
                            () -> !hero(fight).isParalyzed());
                    fight.act(() -> {
                        both(fight).forEach(player -> {
                            fight.give(player, RED_CRYSTAL, 1);
                            fight.give(player, CLEAR_CRYSTAL, 1);
                        });
                        script().onTalk(run[0].getNpc(GUIDE_BEHIND_A_BOSS), hero(fight));
                        arrive(fight);
                    });
                    fight.require(
                            "with all three both stand in his ring and cannot move",
                            () -> both(fight).stream()
                                    .allMatch(player -> player.isParalyzed()
                                            && player.isInsideRadius2D(new Location(153_571, 142_075, -12_737), 200)));
                    fight.play(Duration.ofSeconds(62));
                    fight.require("he has come", () -> alive(run[0], BAYLOR) == 1);
                    fight.require(
                            "and they may fight", () -> both(fight).stream().noneMatch(Player::isParalyzed));
                    fight.act(() -> run[0].getNpc(BAYLOR)
                            .reduceCurrentHp(run[0].getNpc(BAYLOR).getMaxHp() / 10.0, hero(fight), null));
                    fight.play(Duration.ofSeconds(45));
                    fight.require("an alarm goes off in the fight", () -> alive(run[0], ALARM) == 1);
                    strikeDown(fight, run[0], ALARM);
                    strikeDown(fight, run[0], BAYLOR);
                    fight.require("he is dead", () -> alive(run[0], BAYLOR) == 0);
                    fight.require("and somebody leads out", () -> alive(run[0], GUIDE_BEHIND_BAYLOR) == 1);
                    fight.act(() -> script().onEvent("TeleportOut", run[0].getNpc(GUIDE_BEHIND_BAYLOR), hero(fight)));
                    fight.play(Duration.ofMinutes(5));
                    fight.act(() -> arrive(fight));
                    fight.require("five minutes later the run is closed", () -> isClosed(run[0]));
                    fight.require(
                            "and both are at the entrance",
                            () -> both(fight).stream()
                                    .allMatch(player -> (player.getInstanceId() == 0)
                                            && player.isInsideRadius2D(World.getNpc(GUIDE_AT_THE_ENTRANCE), 1_000)));

                    fight.act(() -> {
                        both(fight).forEach(player -> {
                            fight.give(player, CONTAMINATED_CRYSTAL, 1);
                            bringToTheEntrance(player);
                        });
                        enter(fight);
                    });
                    fight.require("no second run on this day", () -> hero(fight).getInstanceId() == 0);
                    fight.act(() -> {
                        both(fight)
                                .forEach(player -> InstanceManager.getInstance().deleteInstanceTime(player, TEMPLATE));
                        run[0] = enter(fight);
                    });
                    fight.require("one on the next", () -> areInside(fight, run[0]));
                    fight.require(
                            "from its beginning",
                            () -> !isOpen(run[0], 24_220_021) && (alive(run[0], GUIDE_AT_THE_ENTRANCE) == 1));
                } finally {
                    fight.act(() -> {
                        InstanceManager.getInstance().destroyInstance(run[0].getInstanceId());
                        both(fight).forEach(player -> {
                            InstanceManager.getInstance().deleteInstanceTime(player, TEMPLATE);
                            forget(player);
                        });
                    });
                }
            }));
        }

        /** Through the NPC, as a player does. */
        @Test
        void steamRoom_shouldBeginAgain_eachTimeItsFiveMinutesAreOver() {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = new InstanceWorld[1];
                fight.act(() -> {
                    gather(fight);
                    run[0] = enter(fight);
                });
                try {
                    fight.act(
                            () -> script().onEvent("EmeraldSteam", run[0].getNpc(GUIDE_AT_THE_ENTRANCE), hero(fight)));
                    strikeDown(fight, run[0], PROVO);
                    fight.require("Provo's death fills the corridor of steam", () -> steamed(run[0]) == 6);
                    for (int time = 0; time < 2; time++) {
                        fight.act(() -> {
                            both(fight).forEach(player -> bring(player, DEEP_IN_THE_STEAM, run[0].getInstanceId()));
                            strike(fight, run[0].getAliveNpcs(22_418).getFirst());
                        });
                        fight.play(Duration.ofMinutes(4));
                        fight.require("one of them is dead", () -> steamed(run[0]) == 5);
                        fight.play(Duration.ofMinutes(1));
                        fight.act(() -> arrive(fight));
                        fight.require(
                                "after five minutes the party begins from the door",
                                () -> both(fight).stream()
                                        .allMatch(player -> player.isInsideRadius2D(DOOR_OF_THE_STEAM, 300)));
                        fight.require("with all of them again", () -> steamed(run[0]) == 6);
                    }
                } finally {
                    fight.act(() -> {
                        InstanceManager.getInstance().destroyInstance(run[0].getInstanceId());
                        both(fight)
                                .forEach(player -> InstanceManager.getInstance().deleteInstanceTime(player, TEMPLATE));
                    });
                }
            }));
        }

        /** Two golems that eat their way to a door each, and Tears, who has to be cured of her invulnerability. */
        @Test
        void party_shouldFeedTheGolems_andSlayTears_byTheWayOfTheCoralGarden() {
            inTheCaverns((fight, run) -> {
                fight.act(() -> script().onEvent("CoralGarden", run.getNpc(GUIDE_AT_THE_ENTRANCE), hero(fight)));
                fight.require(
                        "the way to the garden is open", () -> isOpen(run, 24_220_024) && isOpen(run, 24_220_025));
                clear(fight, run);
                fight.require("Tears waits behind a door", () -> (alive(run, TEARS) == 1) && !isOpen(run, 24_220_026));
                fight.require("two golems stand in the empty garden", () -> alive(run, GOLEM) == 2);

                final List<Npc> golems = new ArrayList<>();
                fight.act(() -> run.getAliveNpcs(GOLEM).stream()
                        .sorted(Comparator.comparingInt(Npc::getX))
                        .forEach(golems::add));
                feed(fight, golems.getFirst(), 139_494);
                fight.require("one golem at its place opens nothing", () -> !isOpen(run, 24_220_026));
                feed(fight, golems.getLast(), 142_999);
                fight.require("two do", () -> isOpen(run, 24_220_026));

                final Npc tears = ask(fight, () -> run.getNpc(TEARS));
                fight.act(() -> {
                    both(fight).forEach(player -> bring(player, tears.getLocation(), run.getInstanceId()));
                    tears.reduceCurrentHp(tears.getMaxHp() * 0.95, hero(fight), null);
                });
                fight.play(Duration.ofSeconds(1));
                fight.require("near her death nothing harms her", tears::isInvul);
                for (int time = 0; (time < 20) && ask(fight, tears::isInvul); time++) {
                    fight.act(() -> both(fight).forEach(player -> see(tears, player, SCALE_OF_A_DRAGON)));
                    fight.play(Duration.ofSeconds(4));
                }
                fight.require("until everybody uses a dragon's scale at once", () -> !tears.isInvul());
                strikeDown(fight, run, TEARS);
                requireTheCrystal(fight, run, CLEAR_CRYSTAL);
            });
        }

        /** It goes to the nearest fragment within 300, and to the next one from there. */
        private static void feed(RecordedFight fight, Npc golem, int to) {
            for (int time = 0; (time < 8) && ask(fight, () -> Math.abs(golem.getX() - to) > 90); time++) {
                fight.act(() -> {
                    final int step = Math.clamp((long) to - golem.getX(), -250, 250);
                    GroundItems.dropAt(
                            golem, hero(fight), CRYSTAL_FRAGMENT, 1, golem.getX() + step, golem.getY(), golem.getZ());
                });
                fight.play(Duration.ofSeconds(20));
            }
            fight.require("the golem has come to its place", () -> Math.abs(golem.getX() - to) <= 90);
        }

        private static <T> T ask(RecordedFight fight, Supplier<T> question) {
            final List<T> answer = new ArrayList<>(1);
            fight.act(() -> answer.add(question.get()));
            return answer.getFirst();
        }

        private static void see(Npc npc, Player caster, int skill) {
            script().onSkillSee(npc, caster, SkillData.getInstance().getSkill(skill, 1), List.of(npc), false);
        }

        private static void requireTheCrystal(RecordedFight fight, InstanceWorld run, int crystal) {
            fight.require(
                    "each has the crystal of this way for the contaminated one",
                    () -> both(fight).stream()
                            .allMatch(player ->
                                    (count(player, crystal) == 1) && (count(player, CONTAMINATED_CRYSTAL) == 0)));
            fight.require("a guide stands there", () -> alive(run, GUIDE_BEHIND_A_BOSS) == 1);
        }

        private void inTheCaverns(BiConsumer<RecordedFight, InstanceWorld> way) {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = new InstanceWorld[1];
                fight.act(() -> {
                    gather(fight);
                    run[0] = enter(fight);
                });
                try {
                    way.accept(fight, run[0]);
                } finally {
                    fight.act(() -> {
                        InstanceManager.getInstance().destroyInstance(run[0].getInstanceId());
                        both(fight).forEach(player -> {
                            InstanceManager.getInstance().deleteInstanceTime(player, TEMPLATE);
                            forget(player);
                        });
                    });
                }
            }));
        }

        /** Three corridors, an Oracle at the end of each, and Kechi behind the last. */
        @Test
        void party_shouldSlayKechi_byTheWayOfTheSteamCorridor() {
            inTheCaverns((fight, run) -> {
                fight.act(() -> script().onEvent("EmeraldSteam", run.getNpc(GUIDE_AT_THE_ENTRANCE), hero(fight)));
                strikeDown(fight, run, PROVO);
                clear(fight, run);
                for (int corridor = 0; corridor < BEHIND_THE_ORACLES.size(); corridor++) {
                    final int number = FIRST_ORACLE + corridor;
                    final Npc oracle = ask(fight, () -> run.getNpc(number));
                    final Location behind = BEHIND_THE_ORACLES.get(corridor);
                    fight.require("the corridor is empty", () -> monsters(run).isEmpty());
                    fight.act(() -> {
                        both(fight).forEach(player -> bring(player, oracle.getLocation(), run.getInstanceId()));
                        for (int time = 0; (time < 200) && (alive(run, FALSE_ORACLE) > 0); time++) {
                            see(oracle, hero(fight), HEAL);
                        }
                        script().onTalk(oracle, hero(fight));
                        arrive(fight);
                    });
                    fight.require("healed the true one stays alone", () -> alive(run, FALSE_ORACLE) == 0);
                    fight.require(
                            "without coral nobody goes on and nothing begins",
                            () -> monsters(run).isEmpty() && !hero(fight).isInsideRadius2D(behind, 300));
                    fight.act(() -> {
                        both(fight).forEach(player -> fight.give(player, RED_CORAL, 1));
                        script().onTalk(oracle, hero(fight));
                        arrive(fight);
                    });
                    fight.require(
                            "for coral both stand in the next corridor",
                            () -> both(fight).stream()
                                    .allMatch(player ->
                                            player.isInsideRadius2D(behind, 300) && (count(player, RED_CORAL) == 0)));
                    fight.require("with its monsters", () -> !monsters(run).isEmpty());
                    if (corridor < (BEHIND_THE_ORACLES.size() - 1)) {
                        clear(fight, run);
                    }
                }
                fight.act(() -> monsters(run).forEach(monster -> strike(fight, monster)));
                fight.play(Duration.ofSeconds(8));

                fight.require("Kechi is here", () -> alive(run, KECHI) == 1);
                fight.require("and the way to it open", () -> isOpen(run, 24_220_023) && isOpen(run, 24_220_061));
                fight.act(() -> {
                    final Npc kechi = run.getNpc(KECHI);
                    both(fight).forEach(player -> bring(player, kechi.getLocation(), run.getInstanceId()));
                    kechi.reduceCurrentHp(1, hero(fight), null);
                });
                fight.play(Duration.ofSeconds(5));
                fight.require(
                        "the fight begins behind shut doors",
                        () -> !isOpen(run, 24_220_023) && !isOpen(run, 24_220_061));
                fight.play(Duration.ofMinutes(1));
                fight.require("nine henchmen come", () -> alive(run, HENCHMAN) == 9);
                strikeDown(fight, run, KECHI);
                requireTheCrystal(fight, run, RED_CRYSTAL);
                fight.play(Duration.ofMinutes(3));
                fight.require("and no more of them after its death", () -> alive(run, HENCHMAN) == 9);
            });
        }

        private static long steamed(InstanceWorld run) {
            return alive(run, 22_305) + alive(run, 22_418);
        }

        /** Before the entrance, each with a crystal. */
        private static void gather(RecordedFight fight) {
            final Player hero = fight.player("hero", PlayerClass.WARLORD, LEVEL, 0);
            final Party party = new Party(hero, PartyDistributionType.FINDERS_KEEPERS);
            hero.setParty(party);
            fight.player("mate", PlayerClass.WARLORD, LEVEL, 100).joinParty(party);
            both(fight).forEach(player -> {
                player.setInvul(true);
                fight.give(player, CONTAMINATED_CRYSTAL, 1);
                bringToTheEntrance(player);
            });
        }

        private static InstanceWorld enter(RecordedFight fight) {
            script().onTalk(World.getNpc(GUIDE_AT_THE_ENTRANCE), hero(fight));
            arrive(fight);
            return InstanceManager.getInstance().getWorld(hero(fight));
        }

        private static void bringToTheEntrance(Player player) {
            bring(player, World.getNpc(GUIDE_AT_THE_ENTRANCE).getLocation(), 0);
        }

        private static void bring(Player player, Location place, int instance) {
            player.teleToLocation(place, instance, 0);
            player.onTeleported();
        }

        /** The clients have loaded the new place. */
        private static void arrive(RecordedFight fight) {
            both(fight).forEach(Player::onTeleported);
        }

        private static List<Player> both(RecordedFight fight) {
            return List.of(hero(fight), mate(fight));
        }

        private static Player mate(RecordedFight fight) {
            return fight.creature("mate");
        }

        private static boolean areInside(RecordedFight fight, InstanceWorld run) {
            return (run != null)
                    && both(fight).stream().allMatch(player -> player.getInstanceId() == run.getInstanceId());
        }

        private static boolean isTaken(Player player) {
            return InstanceManager.getInstance().getInstanceTime(player, TEMPLATE) > ClockBridge.wallMillis();
        }

        private static boolean isOpen(InstanceWorld run, int door) {
            return run.getDoor(door).isOpen();
        }

        private static boolean isClosed(InstanceWorld run) {
            return InstanceManager.getInstance().getInstance(run.getInstanceId()) == null;
        }

        private static long count(Player player, int item) {
            return player.getInventory().getInventoryItemCount(item, -1);
        }

        private static long alive(InstanceWorld run, int id) {
            return run.getAliveNpcs(id).stream().filter(Npc::isSpawned).count();
        }

        private static List<Monster> monsters(InstanceWorld run) {
            return run.getAliveNpcs(Monster.class).stream()
                    .filter(Monster::isSpawned)
                    .toList();
        }

        /** Every monster of the run, until none has been left; a boss that comes with the last of them stays. */
        private static void clear(RecordedFight fight, InstanceWorld run) {
            fight.act(() -> monsters(run).forEach(monster -> strike(fight, monster)));
            fight.play(Duration.ofSeconds(8));
        }

        private static void strikeDown(RecordedFight fight, InstanceWorld run, int id) {
            fight.act(() -> run.getAliveNpcs(id).stream().filter(Npc::isSpawned).forEach(npc -> strike(fight, npc)));
            fight.play(Duration.ofSeconds(8));
        }

        private static void strike(RecordedFight fight, Npc npc) {
            npc.setInvul(false);
            npc.reduceCurrentHp(npc.getMaxHp() + 1, hero(fight), null);
        }

        private static Quest script() {
            return ScriptManager.getInstance().getScript("CrystalCaverns");
        }
    }

    /** The Chambers of Delusion: the rooms change under a party until it goes, or until the raid of a great one is over. */
    @Nested
    @Order(3)
    class RunsOfTheChambersOfDelusion {
        private static final int EAST = 127;
        private static final int GUARDIAN_OF_THE_EAST = 32_658;
        private static final int AENKINEL_OF_THE_EAST = 25_690;
        private static final int GREAT = 131;
        private static final int GUARDIAN_OF_THE_GREAT_SEAL = 32_662;
        private static final int AENKINEL_OF_THE_GREAT_SEAL = 25_694;
        private static final int MARK_OF_DELUSION = 15_311;
        private static final int LEVEL = 82;
        private static final List<String> PARTY = List.of("leader", "mate", "quitter");
        /** Eight to ten minutes, with the earthquake before it. */
        private static final Duration UNTIL_THE_NEXT_ROOM = Duration.ofSeconds(601);

        private static final Duration UNTIL_ITS_DEATH_IS_TOLD = Duration.ofSeconds(8);

        @Test
        void party_shouldGoFromRoomToRoom_andComeAgainAtOnce() {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = {gather(fight, GUARDIAN_OF_THE_EAST)};
                try {
                    fight.require("the party is in the chamber", () -> run[0].getTemplateId() == EAST);
                    fight.require("in one room of it", () -> areTogether(fight, PARTY));
                    fight.require(
                            "the leader alone has the mark",
                            () -> (marks(fight, "leader") == 1) && marks(fight, "mate") == 0);

                    final Location[] room = new Location[1];
                    fight.act(() -> {
                        room[0] = leader(fight).getLocation();
                        ask(fight, run[0], "leader", "next_room");
                    });
                    fight.require("the leader takes them to another room", () -> isAnother(fight, room[0]));
                    fight.require("all of them", () -> areTogether(fight, PARTY));
                    fight.require("for the mark", () -> marks(fight, "leader") == 0);
                    fight.act(() -> {
                        room[0] = leader(fight).getLocation();
                        ask(fight, run[0], "leader", "next_room");
                    });
                    fight.require("without one nobody goes", () -> !isAnother(fight, room[0]));

                    fight.play(UNTIL_THE_NEXT_ROOM);
                    arrive(fight);
                    fight.require("the rooms change by themselves", () -> isAnother(fight, room[0]));
                    fight.require("for all of them", () -> areTogether(fight, PARTY));

                    fight.act(() -> quitter(fight).leaveParty());
                    fight.play(Duration.ofSeconds(61));
                    arrive(fight);
                    fight.require(
                            "who leaves the party is put out, where it came from",
                            () -> isWith(quitter(fight), GUARDIAN_OF_THE_EAST));
                    fight.require("the others stay", () -> isInside(fight, run[0], "leader", "mate"));

                    fight.act(
                            () -> run[0].getAliveNpcs(AENKINEL_OF_THE_EAST).forEach(boss -> boss.doDie(leader(fight))));
                    fight.play(UNTIL_ITS_DEATH_IS_TOLD);
                    fight.require(
                            "his death leaves the boxes", () -> !boxes(run[0]).isEmpty());
                    fight.act(() -> room[0] = leader(fight).getLocation());
                    fight.play(Duration.ofSeconds(61));
                    arrive(fight);
                    fight.require("a minute after it the room changes", () -> isAnother(fight, room[0]));
                    fight.play(Duration.ofSeconds(10));
                    fight.require(
                            "and he comes back",
                            () -> !run[0].getAliveNpcs(AENKINEL_OF_THE_EAST).isEmpty());

                    fight.act(() -> ask(fight, run[0], "leader", "go_out"));
                    fight.require(
                            "the leader takes them out",
                            () -> isWith(leader(fight), GUARDIAN_OF_THE_EAST)
                                    && isWith(mate(fight), GUARDIAN_OF_THE_EAST));
                    fight.play(Duration.ofSeconds(61));
                    fight.require("and closes the chamber behind them", () -> isClosed(run[0]));

                    final InstanceWorld first = run[0];
                    fight.act(() -> run[0] = enter(fight, GUARDIAN_OF_THE_EAST));
                    fight.require(
                            "they may come again at once, into a new one",
                            () -> isInside(fight, run[0], "leader", "mate")
                                    && (run[0].getInstanceId() != first.getInstanceId()));
                    fight.require("with a new mark", () -> marks(fight, "leader") == 1);
                } finally {
                    leaveNothing(fight, run[0], EAST);
                }
            }));
        }

        @Test
        void party_shouldMeetTheRaidAtTheEnd_andWaitForTheNextDay() {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = {gather(fight, GUARDIAN_OF_THE_GREAT_SEAL)};
                try {
                    fight.require("the party is in the great chamber", () -> run[0].getTemplateId() == GREAT);
                    fight.play(Duration.ofMinutes(60));
                    arrive(fight);
                    fight.require(
                            "in the last minutes it stands before the raid",
                            () -> areTogether(fight, PARTY)
                                    && run[0].getAliveNpcs(AENKINEL_OF_THE_GREAT_SEAL).stream()
                                            .anyMatch(boss -> boss.isInsideRadius2D(leader(fight), 1_000)));
                    fight.require("and has got more time for it", () -> isInside(fight, run[0], "leader", "mate"));

                    final Location[] room = new Location[1];
                    fight.act(() -> room[0] = leader(fight).getLocation());
                    fight.play(UNTIL_THE_NEXT_ROOM);
                    arrive(fight);
                    fight.require("nobody is taken from that room", () -> !isAnother(fight, room[0]));

                    fight.act(() ->
                            run[0].getAliveNpcs(AENKINEL_OF_THE_GREAT_SEAL).forEach(boss -> boss.doDie(leader(fight))));
                    fight.play(UNTIL_ITS_DEATH_IS_TOLD);
                    fight.require(
                            "his death leaves the boxes", () -> !boxes(run[0]).isEmpty());
                    fight.require(
                            "and takes the run of the day from everybody",
                            () -> PARTY.stream().allMatch(name -> isTaken(fight.creature(name))));
                    fight.play(Duration.ofMinutes(5).plusSeconds(1));
                    arrive(fight);
                    fight.require("five minutes later the chamber is closed", () -> isClosed(run[0]));
                    fight.require(
                            "and all are outside",
                            () -> PARTY.stream()
                                    .allMatch(name -> fight.creature(name).getInstanceId() == 0));

                    fight.act(() -> {
                        PARTY.forEach(name -> bring(fight.creature(name), GUARDIAN_OF_THE_GREAT_SEAL));
                        enter(fight, GUARDIAN_OF_THE_GREAT_SEAL);
                    });
                    fight.require(
                            "no second run on this day", () -> leader(fight).getInstanceId() == 0);

                    fight.act(() -> {
                        PARTY.forEach(
                                name -> InstanceManager.getInstance().deleteInstanceTime(fight.creature(name), GREAT));
                        run[0] = enter(fight, GUARDIAN_OF_THE_GREAT_SEAL);
                    });
                    fight.require(
                            "one on the next, with its raid",
                            () -> isInside(fight, run[0], "leader", "mate", "quitter")
                                    && !run[0].getAliveNpcs(AENKINEL_OF_THE_GREAT_SEAL)
                                            .isEmpty());
                } finally {
                    leaveNothing(fight, run[0], GREAT);
                }
            }));
        }

        private static InstanceWorld gather(RecordedFight fight, int guardian) {
            final InstanceWorld[] run = new InstanceWorld[1];
            fight.act(() -> {
                final Player leader = fight.player("leader", PlayerClass.WARLORD, LEVEL, 0);
                final Party party = new Party(leader, PartyDistributionType.FINDERS_KEEPERS);
                leader.setParty(party);
                fight.player("mate", PlayerClass.WARLORD, LEVEL, 100).joinParty(party);
                fight.player("quitter", PlayerClass.WARLORD, LEVEL, 200).joinParty(party);
                for (String name : PARTY) {
                    fight.<Player>creature(name).setInvul(true);
                    bring(fight.creature(name), guardian);
                }
                run[0] = enter(fight, guardian);
            });
            return run[0];
        }

        private static void bring(Player player, int guardian) {
            player.teleToLocation(World.getNpc(guardian).getLocation());
            player.onTeleported();
        }

        /** Through the NPC, as a player does. */
        private static InstanceWorld enter(RecordedFight fight, int guardian) {
            final Npc npc = World.getNpc(guardian);
            chamberOf(guardian).onTalk(npc, leader(fight));
            PARTY.forEach(name -> fight.<Player>creature(name).onTeleported());
            return InstanceManager.getInstance().getWorld(leader(fight));
        }

        private static void ask(RecordedFight fight, InstanceWorld run, String who, String event) {
            final Player player = fight.creature(who);
            final Npc manager = run.getAliveNpcs().stream()
                    .filter(npc -> npc.getName().equals("Delusion Manager"))
                    .min(Comparator.comparingDouble(player::calculateDistance2D))
                    .orElseThrow();
            chamberOf(run.getTemplateId() == EAST ? GUARDIAN_OF_THE_EAST : GUARDIAN_OF_THE_GREAT_SEAL)
                    .onEvent(event, manager, player);
            PARTY.forEach(name -> fight.<Player>creature(name).onTeleported());
        }

        /** The clients have loaded the new place. */
        private static void arrive(RecordedFight fight) {
            fight.act(() -> PARTY.forEach(name -> fight.<Player>creature(name).onTeleported()));
        }

        private static Quest chamberOf(int guardian) {
            return ScriptManager.getInstance()
                    .getScript(guardian == GUARDIAN_OF_THE_EAST ? "ChamberOfDelusionEast" : "ChamberOfDelusionSquare");
        }

        private static Player leader(RecordedFight fight) {
            return fight.creature("leader");
        }

        private static Player mate(RecordedFight fight) {
            return fight.creature("mate");
        }

        private static Player quitter(RecordedFight fight) {
            return fight.creature("quitter");
        }

        private static boolean areTogether(RecordedFight fight, List<String> names) {
            return names.stream()
                    .allMatch(name -> fight.<Player>creature(name).isInsideRadius2D(leader(fight), 300)
                            && (fight.creature(name).getInstanceId()
                                    == leader(fight).getInstanceId()));
        }

        /** The rooms lie 850 and more from one another. */
        private static boolean isAnother(RecordedFight fight, Location room) {
            return !leader(fight).isInsideRadius2D(room, 500);
        }

        private static boolean isInside(RecordedFight fight, InstanceWorld run, String... names) {
            return Stream.of(names).allMatch(name -> fight.creature(name).getInstanceId() == run.getInstanceId());
        }

        private static boolean isWith(Player player, int guardian) {
            return (player.getInstanceId() == 0) && player.isInsideRadius2D(World.getNpc(guardian), 300);
        }

        private static List<Npc> boxes(InstanceWorld run) {
            return run.getAliveNpcs().stream()
                    .filter(npc -> (npc.getId() == 18_838) || (npc.getId() == 18_820))
                    .toList();
        }

        private static long marks(RecordedFight fight, String name) {
            return fight.<Player>creature(name).getInventory().getInventoryItemCount(MARK_OF_DELUSION, -1);
        }

        private static boolean isTaken(Player player) {
            return InstanceManager.getInstance().getInstanceTime(player, GREAT) > ClockBridge.wallMillis();
        }

        private static boolean isClosed(InstanceWorld run) {
            return InstanceManager.getInstance().getInstance(run.getInstanceId()) == null;
        }

        private static void leaveNothing(RecordedFight fight, InstanceWorld run, int template) {
            fight.act(() -> {
                InstanceManager.getInstance().destroyInstance(run.getInstanceId());
                for (String name : PARTY) {
                    InstanceManager.getInstance().deleteInstanceTime(fight.creature(name), template);
                    forget(fight.creature(name));
                }
            });
        }
    }

    /** Freya, all four stages, with a player who has logged in again on the way. */
    @Nested
    @Order(3)
    class FightWithFreya {
        private static final int SIRRA = 32_762;
        private static final int DOOR = 23_140_101;
        private static final int FREYA_ON_THE_THRONE = 29_177;
        private static final int FREYA_AT_HER_SPELL = 29_178;
        private static final int JINIA_IN_THE_FIGHT = 18_850;
        private static final int KEGOR = 18_851;
        private static final String QUEST = "Q10286_ReunionWithSirra";

        /** The hard one has a boss of its own, no part of the quest, and six minutes for Glakias. */
        private enum Mode {
            EASY("enterEasy", 139, 29_179, 18_855, 25_699),
            HARD("enterHardcore", 144, 29_180, 18_856, 25_700);

            private final String entry;
            private final int template;
            private final int freya;
            private final int knight;
            private final int glakias;

            Mode(String entry, int template, int freya, int knight, int glakias) {
                this.entry = entry;
                this.template = template;
                this.freya = freya;
                this.knight = knight;
                this.glakias = glakias;
            }
        }

        /** #682: the script has known only the players of the first entry. */
        @ParameterizedTest
        @EnumSource
        void freya_shouldFightThroughFourStages_andNotForgetWhoHasLoggedInAgain(Mode mode) {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = new InstanceWorld[1];
                fight.act(() -> {
                    enter(fight, mode);
                    run[0] = InstanceManager.getInstance().getWorld(hero(fight));
                });
                try {
                    fight.require("both are in", () -> run[0].getAllowed().size() == 2);
                    fight.act(() -> {
                        final Location place = mate(fight).getLocation();
                        fight.reenter("mate", StatScenario::saved);
                        mate(fight).teleToLocation(place, run[0].getInstanceId(), 0);
                        mate(fight).onTeleported();
                        for (Player player : List.of(hero(fight), mate(fight))) {
                            player.setInvul(true);
                            final QuestState quest =
                                    ScriptManager.getInstance().getScript(QUEST).newQuestState(player);
                            quest.setState(State.STARTED);
                            quest.setCond(5);
                        }
                        script().onEvent("openDoor", run[0].getNpc(SIRRA), hero(fight));
                    });
                    fight.require("the door is open", () -> run[0].getDoor(DOOR).isOpen());
                    fight.require(
                            "the quest of the first goes on", () -> cond(hero(fight)) == (mode == Mode.EASY ? 6 : 5));
                    fight.require("so does that of the other", () -> cond(mate(fight)) == (mode == Mode.EASY ? 6 : 5));

                    fight.play(Duration.ofSeconds(62));
                    fight.require(
                            "the door is shut", () -> !run[0].getDoor(DOOR).isOpen());
                    fight.play(Duration.ofSeconds(60));
                    fight.require("Freya sits on her throne", () -> alive(run[0], FREYA_ON_THE_THRONE) == 1);
                    fight.require("her knights are there", () -> alive(run[0], mode.knight) > 0);
                    strike(fight, run[0], FREYA_ON_THE_THRONE, 1);
                    fight.play(Duration.ofSeconds(2));
                    fight.require("she leaves the throne", () -> alive(run[0], FREYA_ON_THE_THRONE) == 0);
                    fight.require("and her knights fall", () -> alive(run[0], mode.knight) == 0);

                    fight.play(Duration.ofSeconds(90));
                    fight.require("she is at her spell", () -> alive(run[0], FREYA_AT_HER_SPELL) == 1);
                    fight.require("ten knights and one", () -> alive(run[0], mode.knight) == 11);
                    strike(fight, run[0], mode.knight, 1);
                    fight.play(Duration.ofSeconds(15));
                    fight.require("Glakias comes", () -> alive(run[0], mode.glakias) == 1);
                    strike(fight, run[0], mode.glakias, 1);
                    fight.play(Duration.ofSeconds(95));
                    fight.require("she comes down herself", () -> alive(run[0], mode.freya) == 1);
                    fight.require("and is no longer at her spell", () -> alive(run[0], FREYA_AT_HER_SPELL) == 0);

                    fight.act(() -> List.of(hero(fight), mate(fight)).forEach(player -> player.setInvul(false)));
                    strike(fight, run[0], mode.freya, 0.81);
                    fight.play(Duration.ofSeconds(1));
                    fight.require(
                            "both are safe during the film",
                            () -> hero(fight).isInvul() && mate(fight).isInvul());
                    fight.play(Duration.ofSeconds(27));
                    fight.require(
                            "and no longer",
                            () -> !hero(fight).isInvul() && !mate(fight).isInvul());
                    fight.act(() -> List.of(hero(fight), mate(fight)).forEach(player -> player.setInvul(true)));
                    fight.require("Jinia has come", () -> alive(run[0], JINIA_IN_THE_FIGHT) == 1);
                    fight.require("and Kegor", () -> alive(run[0], KEGOR) == 1);

                    strike(fight, run[0], mode.freya, 1);
                    fight.play(Duration.ofSeconds(25));
                    fight.require("Jinia goes", () -> alive(run[0], JINIA_IN_THE_FIGHT) == 0);
                    fight.require("Kegor waits for a word", () -> alive(run[0], KEGOR) == 1);
                    fight.act(() -> script().onEvent("killFreya", run[0].getNpc(KEGOR), hero(fight)));
                    fight.require("the quest is done here", () -> cond(hero(fight)) == (mode == Mode.EASY ? 7 : 5));
                    fight.require(
                            "this run is taken",
                            () -> List.of(hero(fight), mate(fight)).stream()
                                    .allMatch(player ->
                                            InstanceManager.getInstance().getInstanceTime(player, mode.template)
                                                    > ClockBridge.wallMillis()));
                } finally {
                    fight.act(() -> {
                        InstanceManager.getInstance().destroyInstance(run[0].getInstanceId());
                        for (Player player : List.of(hero(fight), mate(fight))) {
                            InstanceManager.getInstance().deleteInstanceTime(player, mode.template);
                            forget(player);
                        }
                    });
                }
            }));
        }

        @Test
        void hardFreya_shouldWin_whenGlakiasLivesForSixMinutes() {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final Mode mode = Mode.HARD;
                final InstanceWorld[] run = new InstanceWorld[1];
                fight.act(() -> {
                    enter(fight, mode);
                    run[0] = InstanceManager.getInstance().getWorld(hero(fight));
                    List.of(hero(fight), mate(fight)).forEach(player -> player.setInvul(true));
                    script().onEvent("openDoor", run[0].getNpc(SIRRA), hero(fight));
                });
                try {
                    fight.play(Duration.ofSeconds(122));
                    strike(fight, run[0], FREYA_ON_THE_THRONE, 1);
                    fight.play(Duration.ofSeconds(92));
                    strike(fight, run[0], mode.knight, 1);
                    fight.play(Duration.ofSeconds(15));
                    fight.require("Glakias comes", () -> alive(run[0], mode.glakias) == 1);

                    fight.play(Duration.ofMinutes(6).plusSeconds(22));
                    fight.require("Freya never comes down", () -> alive(run[0], mode.freya) == 0);
                    fight.play(Duration.ofMillis(GeneralConfig.INSTANCE_FINISH_TIME)
                            .plusSeconds(1));
                    fight.act(() -> List.of(hero(fight), mate(fight)).forEach(Player::onTeleported));
                    fight.require(
                            "the run is closed",
                            () -> InstanceManager.getInstance().getInstance(run[0].getInstanceId()) == null);
                    fight.require(
                            "both are out",
                            () -> (hero(fight).getInstanceId() == 0)
                                    && (mate(fight).getInstanceId() == 0));
                } finally {
                    fight.act(() -> {
                        InstanceManager.getInstance().destroyInstance(run[0].getInstanceId());
                        List.of(hero(fight), mate(fight)).forEach(HighFiveApplicationTest::forget);
                    });
                }
            }));
        }

        private static void enter(RecordedFight fight, Mode mode) {
            final Player hero = fight.player("hero", PlayerClass.WARRIOR, 0);
            final Player mate = fight.player("mate", PlayerClass.WARRIOR, 100);
            final Party party = new Party(hero, PartyDistributionType.FINDERS_KEEPERS);
            hero.setParty(party);
            mate.joinParty(party);
            hero.setAccessLevel(100);
            script().onEvent(mode.entry, null, hero);
            hero.setAccessLevel(0);
            hero.onTeleported();
            mate.onTeleported();
        }

        private static Player mate(RecordedFight fight) {
            return fight.creature("mate");
        }

        private static int cond(Player player) {
            return player.getQuestState(QUEST).getCond();
        }

        private static long alive(InstanceWorld run, int id) {
            return run.getAliveNpcs(id).stream().filter(Npc::isSpawned).count();
        }

        private static void strike(RecordedFight fight, InstanceWorld run, int id, double part) {
            fight.act(() -> run.getAliveNpcs(id).stream()
                    .filter(Npc::isSpawned)
                    .forEach(npc -> npc.reduceCurrentHp((npc.getMaxHp() * part) + 1, hero(fight), null)));
            fight.play(Duration.ofSeconds(8));
        }

        private static Quest script() {
            return ScriptManager.getInstance().getScript("IceQueensCastleBattle");
        }
    }

    private static Player hero(RecordedFight fight) {
        return fight.creature("hero");
    }

    /** The database knows no character of a scene, and could not store what it has earned. */
    private static void forget(Player player) {
        player.removeFromBossZone();
        RaidBossPointsManager.getInstance().forgetCharacter(player.getObjectId(), player.getCharacterId());
    }

    /** #661: the goal of the approach lay inside the door, and the door barred the way to it. */
    @Nested
    @Order(3)
    class ApproachToADoor {
        private static final int DUAL_SWORDS = 2_516;
        private static final int BOW = 13;
        private static final int ARROWS = 17;
        private static final int WIND_STRIKE = 1_177;
        private static final int KAT = 14_111;

        /** Their boxes are so deep that a weapon reaches the place of the door only from inside, or from an angle. */
        private enum Goal {
            SCHUTTGART(22_130_011, 74_780, -152_613, -40, 0, 1),
            GODDARD(24_160_017, 150_256, -48_549, -1_768, 0, 1),
            FORTRESS(18_200_001, -54_253, 89_640, -2_864, 0, 1),
            /** Stands in the Seed of Destruction. */
            SHIELD(12_240_005, -241_094, 218_059, -12_400, 1, 0);

            private final int door;
            /** The middle of its face, on the side of the attacker. */
            private final Location face;

            private final int outX;
            private final int outY;

            Goal(int door, int x, int y, int floor, int outX, int outY) {
                this.door = door;
                face = new Location(x, y, floor);
                this.outX = outX;
                this.outY = outY;
            }

            private Location from(int steps, int angle) {
                final int forward = (int) (steps * Math.cos(Math.toRadians(angle)));
                final int aside = (int) (steps * Math.sin(Math.toRadians(angle)));
                return new Location(
                        face.getX() + (outX * forward) + (outY * aside),
                        face.getY() + (outY * forward) + (outX * aside),
                        face.getZ());
            }
        }

        static Stream<Arguments> approaches() {
            final Stream<Arguments> bySword = Stream.of(Goal.values())
                    .flatMap(goal -> IntStream.of(134, 600)
                            .boxed()
                            .flatMap(
                                    steps -> Stream.of(0, 60).map(angle -> Arguments.of(goal, "sword", steps, angle))));
            // No magic hurts the shield.
            final Stream<Arguments> otherwise = Stream.of(
                            Arguments.of(Goal.FORTRESS, "bow"),
                            Arguments.of(Goal.SHIELD, "bow"),
                            Arguments.of(Goal.FORTRESS, "summon"),
                            Arguments.of(Goal.SHIELD, "summon"),
                            Arguments.of(Goal.FORTRESS, "skill"),
                            Arguments.of(Goal.SCHUTTGART, "skill"))
                    .map(Arguments::get)
                    .flatMap(who ->
                            Stream.of(Arguments.of(who[0], who[1], 134, 0), Arguments.of(who[0], who[1], 600, 60)));
            return Stream.concat(bySword, otherwise);
        }

        @ParameterizedTest(name = "{0} by {1} from {2} steps at {3} degrees")
        @MethodSource("approaches")
        void attacker_shouldGoToADoorAndStrikeIt_andStandWhoReachesIt(Goal goal, String by, int steps, int angle) {
            final Location start = goal.from(steps, angle);
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final Door[] door = new Door[1];
                fight.playOn(new Ground(start.getX(), start.getY(), start.getZ(), List.of()));
                fight.act(() -> {
                    final Player hero =
                            fight.player("hero", by.equals("skill") ? PlayerClass.MAGE : PlayerClass.WARRIOR, 0);
                    hero.setInvul(true);
                    door[0] = goal == Goal.SHIELD
                            ? ShieldsOfTheSeedOfDestruction.enter(hero)
                            : DoorData.getInstance().getDoor(goal.door);
                    door[0].setIsAttackableDoor(true);
                    fight.name("door", door[0]);
                    hero.teleToLocation(start.getX(), start.getY(), start.getZ());
                    hero.onTeleported();
                    switch (by) {
                        case "sword" -> fight.equip(hero, DUAL_SWORDS);
                        case "bow" -> {
                            fight.equip(hero, BOW);
                            fight.give(hero, ARROWS, 100);
                        }
                        case "skill" ->
                            Skills.add(
                                    hero,
                                    SkillSource.LEARNED,
                                    SkillData.getInstance().getSkill(WIND_STRIKE, 1));
                        default -> summon(fight, hero, door[0]);
                    }
                });
                try {
                    if (by.equals("skill")) {
                        // Past the rule that a skill is for a door under siege only.
                        fight.act(() -> {
                            final Player hero = fight.creature("hero");
                            hero.setTarget(door[0]);
                            hero.getAI()
                                    .setIntentionCast(SkillData.getInstance().getSkill(WIND_STRIKE, 1), door[0]);
                        });
                    } else if (!by.equals("summon")) {
                        fight.send("hero", "1f <door> 00000000 00000000 00000000 00");
                        fight.play(Duration.ofSeconds(1));
                        fight.send("hero", "1f <door> 00000000 00000000 00000000 00");
                    }
                    fight.playUntil(() -> door[0].getCurrentHp() < door[0].getMaxHp());

                    final Player hero = fight.creature("hero");
                    fight.require(
                            "the hero has not gone into the door",
                            () -> !DoorData.getInstance()
                                    .checkIfDoorsBetween(
                                            start.getX(),
                                            start.getY(),
                                            start.getZ() + 20,
                                            hero.getX(),
                                            hero.getY(),
                                            start.getZ() + 20,
                                            hero.getInstanceId(),
                                            false));
                    final boolean reached = by.equals("skill") || (by.equals("bow") && (steps == 134));
                    fight.require(
                            reached ? "the hero stands where it stood" : "the hero or its summon has come nearer",
                            () -> by.equals("summon") || (reached == (hero.calculateDistance2D(start) < 1)));
                } finally {
                    fight.act(() -> {
                        Health.setHp(door[0], door[0].getMaxHp());
                        if (goal == Goal.SHIELD) {
                            InstanceManager.getInstance().destroyInstance(door[0].getInstanceId());
                        } else {
                            door[0].setIsAttackableDoor(false);
                        }
                    });
                }
            }));
        }

        private static void summon(RecordedFight fight, Player hero, Door door) {
            final Servitor kat = new Servitor(NpcData.getInstance().getTemplate(KAT), hero);
            kat.setLifeTime((int) Duration.ofHours(1).toMillis());
            hero.setPet(kat);
            Health.fillHpMp(kat);
            fight.place("kat", kat, 0);
            kat.setInstanceId(hero.getInstanceId());
            kat.teleToLocation(hero.getX(), hero.getY(), hero.getZ());
            kat.getAI().setIntentionAttack(door);
        }
    }

    /** The warden, the run and its raids are those of the server; only the fortress belongs to a clan of the scene. */
    @Nested
    @Order(3)
    class RaidsUnderAFortress {
        private static final int WARDEN = 35_666;
        private static final int SHANTY_FORTRESS = 101;
        private static final int INDEPENDENT = 1;
        private static final int DUNGEON_LEADERS_MARK = 9_797;
        private static final List<String> KNIGHTS = List.of("leader", "fighter", "deserter", "latecomer");
        private static final int RAIDS = 3;
        private static final Duration UNTIL_THE_NEXT_RAID = Duration.ofMinutes(2);
        private static final Duration UNTIL_ITS_DEATH_IS_TOLD = Duration.ofSeconds(6);

        /** A party may let somebody go and take somebody in until the last blow. */
        @Test
        void lastRaid_shouldPayWhoIsInside_andNobodyElseOfTheParty() {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final int[] run = new int[1];
                final int[] state = new int[1];
                fight.act(() -> {
                    state[0] = fortress().getFortState();
                    fortress().setFortState(INDEPENDENT, fortress().getContractedCastleId());
                    final Player leader = onTheQuest(fight, "leader", 0);
                    final Party party = new Party(leader, PartyDistributionType.FINDERS_KEEPERS);
                    leader.setParty(party);
                    final List<Player> entering =
                            List.of(leader, onTheQuest(fight, "fighter", 50), onTheQuest(fight, "deserter", 100));
                    entering.stream().skip(1).forEach(member -> member.joinParty(party));

                    final Npc warden = new Npc(NpcData.getInstance().getTemplate(WARDEN));
                    warden.setXYZ(-53_422, 158_079, -2_055);
                    assertThat(quest().onEvent("enter", warden, leader))
                            .as("page of the warden")
                            .contains("Knights");
                    entering.forEach(Player::onTeleported);
                    run[0] = leader.getInstanceId();
                });
                try {
                    fight.require("the party is in a run", () -> run[0] > 0);
                    for (int raid = 1; raid <= RAIDS; raid++) {
                        fight.play(UNTIL_THE_NEXT_RAID.plusSeconds(1));
                        if (raid == RAIDS) {
                            fight.act(() -> {
                                final Player deserter = fight.creature("deserter");
                                deserter.setInstanceId(0);
                                deserter.teleToLocation(100, 1, 0);
                                deserter.onTeleported();
                                onTheQuest(fight, "latecomer", 150)
                                        .joinParty(
                                                fight.<Player>creature("leader").getParty());
                            });
                        }
                        fight.act(() -> {
                            assertThat(raidsOf(run[0])).hasSize(1);
                            raidsOf(run[0]).getFirst().doDie(fight.creature("leader"));
                        });
                        fight.play(UNTIL_ITS_DEATH_IS_TOLD);
                    }

                    fight.act(() -> {
                        assertThat(marksOf(fight, "leader")).as("leader").isPositive();
                        assertThat(marksOf(fight, "fighter")).as("fighter").isEqualTo(marksOf(fight, "leader"));
                        assertThat(marksOf(fight, "deserter")).as("deserter").isZero();
                        assertThat(marksOf(fight, "latecomer")).as("latecomer").isZero();
                    });
                } finally {
                    fight.act(() -> {
                        InstanceManager.getInstance().destroyInstance(run[0]);
                        // No row of theirs is in the database, so the points they got for the raids could not be saved.
                        KNIGHTS.stream()
                                .map(fight::<Player>creature)
                                .filter(Objects::nonNull)
                                .forEach(player -> RaidBossPointsManager.getInstance()
                                        .forgetCharacter(player.getObjectId(), player.getCharacterId()));
                        fortress().setFortState(state[0], fortress().getContractedCastleId());
                    });
                }
            }));
        }

        private static Player onTheQuest(RecordedFight fight, String name, int x) {
            final Player player = fight.player(name, PlayerClass.WARRIOR, x);
            final Clan clan = new Clan(player.getObjectId(), EntityIds.next(), "Knights");
            clan.setFortId(SHANTY_FORTRESS);
            clan.setLeader(new ClanMember(clan, player));
            player.setClan(clan);
            quest().newQuestState(player).startQuest();
            return player;
        }

        private static Quest quest() {
            return ScriptManager.getInstance().getScript("Q00511_AwlUnderFoot");
        }

        private static Fort fortress() {
            return FortManager.getInstance().getFortById(SHANTY_FORTRESS);
        }

        private static List<RaidBoss> raidsOf(int run) {
            return InstanceManager.getInstance().getInstance(run).getNpcs().stream()
                    .filter(RaidBoss.class::isInstance)
                    .map(RaidBoss.class::cast)
                    .filter(raid -> !raid.isDead())
                    .toList();
        }

        private static long marksOf(RecordedFight fight, String name) {
            return fight.<Player>creature(name).getInventory().getInventoryItemCount(DUNGEON_LEADERS_MARK, -1);
        }
    }

    /** Only a bean has the transaction its annotation asks for. */
    @Nested
    @Order(2)
    class TransactionOfARepository {
        @Autowired
        CharacterRepository characters;

        @Autowired
        JdbcClient jdbc;

        @Test
        void updateClanPlaces_shouldChangeNobody_whenOnePlaceIsRefused() {
            final UUID clanId = EntityIds.next();
            final UUID leader = insertCharacter(jdbc);
            final UUID member = insertCharacter(jdbc);
            jdbc.sql("INSERT INTO clans (id, name, leader_character_id) VALUES (?, ?, ?)")
                    .params(clanId, "k" + clanId.toString().replace("-", "").substring(17), leader)
                    .update();
            jdbc.sql("UPDATE characters SET clan_id = ? WHERE id IN (?, ?)")
                    .params(clanId, leader, member)
                    .update();
            final ClanPlace moved = ClanPlace.builder()
                    .characterId(leader)
                    .clanId(clanId)
                    .pledgeType(100)
                    .build();
            final ClanPlace refused = moved.toBuilder()
                    .characterId(member)
                    .apprenticeId(EntityIds.next())
                    .build();

            assertThatThrownBy(() -> characters.updateClanPlaces(List.of(moved, refused)))
                    .isInstanceOf(DataIntegrityViolationException.class);

            assertThat(jdbc.sql("SELECT pledge_type FROM characters WHERE clan_id = ?")
                            .param(clanId)
                            .query(Integer.class)
                            .list())
                    .containsExactly(0, 0);
        }
    }

    private static UUID insertCharacter(JdbcClient jdbc) {
        final UUID id = EntityIds.next();
        jdbc.sql("""
                INSERT INTO characters (
                    id, account_id, name, race, sex, face, hair_style, hair_color, class_id, base_class_id,
                    character_level, max_hp, current_hp, max_cp, current_cp, max_mp, current_mp,
                    x, y, z, created_at, last_access_at)
                VALUES (?, ?, ?, 'HUMAN', 'MALE', 0, 0, 0, 0, 0, 1, 100, 100, 50, 50, 30, 30, 0, 0, 0, now(), now())
                """)
                .params(
                        id,
                        EntityIds.next(),
                        "r" + id.toString().replace("-", "").substring(17))
                .update();
        return id;
    }

    @Nested
    @Order(2)
    class DeathOfABoss {
        private static final int BAIUM = 29_020;
        private static final int STONE_OF_BAIUM = 29_025;
        private static final int ARCHANGEL = 29_021;
        private static final int ORFEN = 29_014;
        private static final int DEAD = 3;
        /** Far less than the 30 seconds of the write-behind window. */
        private static final Duration AT_ONCE = Duration.ofSeconds(5);

        @Autowired
        JdbcClient jdbc;

        /** All of the datapack: a new one whose script does not record the death stands there again after a restart. */
        @Test
        void everyGrandBoss_shouldBeStoredAsDeadWithTheTimeOfItsReturn_whenAnNpcKilledIt() {
            final int alive = 0;
            final List<Integer> bosses = StatCalculation.onLoop(() -> {
                final GrandBossManager stored = GrandBossManager.getInstance();
                final List<Integer> ids = GrandBossData.getInstance().getBosses().stream()
                        .map(GrandBossSpawn::npcId)
                        .toList();
                for (int id : ids) {
                    stored.getStatSet(id).set("respawn_time", 0);
                    stored.setStatus(id, alive);
                    final Location place = new Location(116_033, 17_447, 10_107);
                    Quest.addSpawn(id, place).doDie(Quest.addSpawn(ARCHANGEL, place));
                }
                return ids;
            });

            assertThat(bosses).isNotEmpty();
            await().atMost(AT_ONCE)
                    .untilAsserted(() -> assertThat(jdbc.sql("""
                                    SELECT npc_id FROM grand_boss_states
                                    WHERE status <> :alive AND respawn_at > now() + interval '1 hour'
                                    """)
                                    .param("alive", alive)
                                    .query(Integer.class)
                                    .list())
                            .containsAll(bosses));
        }

        /** Of the instance, its boss; an NPC gives the last hit, and the character has left the game before. */
        @ParameterizedTest(name = "{2}")
        @CsvSource({
            "136, 29047, Frintezza",
            "110, 29163, Tiat",
            "139, 29179, Freya",
            "144, 29180, Freya for the strong",
            "133, 29176, Zaken by day",
            "114, 29022, Zaken by night",
            "135, 29181, Zaken for the strong",
            "57, 18554, Kamaloka",
            "73, 25616, the small boss of a labyrinth",
            "73, 29129, the boss of a labyrinth",
            "131, 25694, Chamber of Delusion"
        })
        void bossOfARun_shouldLockItForWhoHasLeft_withItsDeath(int template, int bossId, String name) {
            final UUID characterId = insertCharacter(jdbc);
            final Player whoLeft = mock(Player.class);

            StatCalculation.onLoop(() -> {
                when(whoLeft.getObjectId()).thenReturn(IdManager.getInstance().handleOf(characterId));
                final InstanceWorld run = new InstanceWorld();
                run.setInstance(InstanceManager.getInstance().createDynamicInstance(template));
                InstanceManager.getInstance().addWorld(run);
                run.addAllowed(whoLeft);
                final Location place = new Location(116_033, 17_447, 10_107);
                final Npc boss = Quest.addSpawn(
                        bossId, place.getX(), place.getY(), place.getZ(), 0, false, 0, false, run.getInstanceId());
                return boss.doDie(Quest.addSpawn(ARCHANGEL, place));
            });

            await().atMost(Duration.ofSeconds(30))
                    .untilAsserted(() -> assertThat(jdbc.sql("""
                                    SELECT instance_template_id FROM character_instance_times
                                    WHERE character_id = ? AND reenter_at > now()
                                    """)
                                    .param(characterId)
                                    .query(Integer.class)
                                    .list())
                            .containsExactly(template));
        }

        /** Its target is drawn from all it sees, but it goes on fighting whom it hates. */
        @Test
        void confusedMonster_shouldNotHurtABoss_unlessItHatesTheBossItself() {
            final int madness = 1_105;
            final Set<String> targets = new HashSet<>();
            final List<Boolean> hurt = new ArrayList<>();
            StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    fight.player("player", PlayerClass.WARRIOR, 1).setInvul(true);
                    fight.monster("monster", 20);
                    final GrandBoss boss = fight.place(
                            "boss", new GrandBoss(NpcData.getInstance().getTemplate(ORFEN)), 40);
                    Health.fillHpMp(boss);
                    boss.disableCoreAI(true);
                });
                hurt.add(isHurtWithin(fight, Duration.ofMinutes(2), monster -> {
                    SkillData.getInstance().getSkill(madness, 18).applyEffects(fight.creature("player"), monster);
                    // In the first pass it has seen nobody yet.
                    if (monster.getTarget() != null) {
                        targets.add(monster.getTarget().getName());
                    }
                }));
                hurt.add(isHurtWithin(fight, Duration.ofMinutes(2), monster -> {
                    monster.clearAggroList();
                    monster.addDamageHate(fight.creature("boss"), 1, 100);
                }));
            }));

            assertThat(targets).contains("Orfen");
            assertThat(hurt).as("confused, then hating the boss").containsExactly(false, true);
        }

        private static boolean isHurtWithin(RecordedFight fight, Duration time, Consumer<Monster> every) {
            final AtomicBoolean hurt = new AtomicBoolean();
            for (int second = 0; second < time.toSeconds(); second++) {
                fight.act(() -> every.accept(fight.creature("monster")));
                fight.play(Duration.ofSeconds(1));
                fight.act(() -> {
                    final Creature boss = fight.creature("boss");
                    if (boss.getCurrentHp() < boss.getMaxHp()) {
                        hurt.set(true);
                    }
                });
            }
            return hurt.get();
        }

        /** The script hears of the death itself: a kill by an NPC is no kill of a player. */
        @Test
        void baium_shouldBeStoredAsDeadWithTheTimeOfHisReturn_whenAnNpcKilledHim() {
            StatCalculation.onLoop(() -> {
                final Location place = new Location(116_033, 17_447, 10_107);
                try (StatScenario scenario = new StatScenario("player", StatCalculation.WARRIOR, 60, 0)) {
                    ScriptManager.getInstance()
                            .getScript("Baium")
                            .notifyEvent("WAKE_UP", Quest.addSpawn(STONE_OF_BAIUM, place), scenario.owner);
                }
                return GrandBossManager.getInstance().getBoss(BAIUM).doDie(Quest.addSpawn(ARCHANGEL, place));
            });

            await().atMost(AT_ONCE)
                    .untilAsserted(() -> assertThat(
                                    jdbc.sql("""
                                    SELECT status, respawn_at > now() + interval '1 day' AS returns_later
                                    FROM grand_boss_states WHERE npc_id = :boss
                                    """).param("boss", BAIUM).query().listOfRows())
                            .singleElement()
                            .satisfies(row -> {
                                assertThat(row).containsEntry("status", DEAD);
                                assertThat(row).containsEntry("returns_later", true);
                            }));
        }
    }

    /**
     * The numbers come from the calculation this one replaced, so a line that turns red means a changed stat. After a wanted
     * change take the file the test leaves in the temporary directory.
     */
    @Nested
    @Order(3)
    class StatCalculation {
        private static final int WARRIOR = 0;
        private static final int BAGUETTE_SHIELD = 14_791;
        private static final int SIGIL = 21_811;
        private static final int ENCHANTED_ARMOUR = 2_381;
        private static final int ENCHANT_OPTIONS_SHIRT = 21_580;
        private static final int RING = 881;
        private static final int TRANSFORM = 1;

        private static <T> T onLoop(Supplier<T> work) {
            final CompletableFuture<T> done = new CompletableFuture<>();
            WorldPartition.offer(() -> {
                try {
                    done.complete(work.get());
                } catch (RuntimeException | Error e) {
                    done.completeExceptionally(e);
                }
            });
            return done.orTimeout(2, TimeUnit.MINUTES).join();
        }

        @Test
        void attackRange_shouldBeTheWeapons_whenTheShieldWithARangeComesLast() {
            final List<Integer> actual = onLoop(() -> {
                try (StatScenario scenario = new StatScenario("player", WARRIOR, 60, 0)) {
                    scenario.apply("equip:2");
                    final int sword = scenario.owner.getPhysicalAttackRange();
                    scenario.apply("equip:" + BAGUETTE_SHIELD);
                    return List.of(sword, scenario.owner.getPhysicalAttackRange());
                }
            });

            assertThat(actual.get(1)).isEqualTo(actual.get(0));
        }

        @Test
        void onTeleported_shouldStartTheRegeneration_whenTheMaximumRoseOnTheLoadingScreen() {
            final StatScenario scenario = onLoop(() -> new StatScenario("player", WARRIOR, 60, 0));
            final Player player = scenario.owner;
            try {
                final double before = onLoop(() -> {
                    Health.fill(player);
                    player.setTeleporting(true);
                    scenario.apply("skill:121:1");
                    return player.getCurrentHp();
                });
                onLoop(() -> {
                    player.onTeleported();
                    return null;
                });

                await().atMost(Duration.ofSeconds(30))
                        .untilAsserted(
                                () -> assertThat(onLoop(player::getCurrentHp)).isGreaterThan(before));
            } finally {
                onLoop(() -> {
                    player.getStatus().stopHpMpRegeneration();
                    player.decayMe();
                    scenario.close();
                    return null;
                });
            }
        }

        @Test
        void shieldDefence_shouldBeZero_whenTheSigilHasNone() {
            final int actual = onLoop(() -> {
                try (StatScenario scenario = new StatScenario("player", WARRIOR, 60, 0)) {
                    scenario.apply("equip:" + SIGIL);
                    return scenario.owner.getShldDef();
                }
            });

            assertThat(actual).isZero();
        }

        // #354: the slot's defence was taken for its number.
        @ParameterizedTest(name = "item {0} in slot {1}")
        @CsvSource({
            "358, 6, POWER_DEFENCE",
            "2380, 11, POWER_DEFENCE",
            "505, 1, POWER_DEFENCE",
            "556, 12, POWER_DEFENCE",
            "845, 9, MAGIC_DEFENCE",
            "876, 14, MAGIC_DEFENCE",
            "907, 4, MAGIC_DEFENCE"
        })
        void defence_shouldReplaceTheBareSlotOfTheTransformation_whenAnItemIsWorn(int itemId, int slot, Stat stat) {
            final double[] actual = onLoop(() -> {
                try (StatScenario scenario = new StatScenario("player", WARRIOR, 60, 0)) {
                    final Player player = scenario.owner;
                    scenario.apply("transform:" + TRANSFORM);
                    final double bare = player.calcStat(stat, 1_000);
                    final double perPoint = player.calcStat(stat, 1_001) - bare;
                    scenario.apply("equip:" + itemId);
                    final Item worn = player.getInventory().getPaperdollItem(slot);
                    final double given = worn.getTemplate().getModifiers().stream()
                            .filter(modifier -> modifier.getStat() == stat)
                            .mapToDouble(ModifierTemplate::getValue)
                            .sum();
                    return new double[] {
                        (player.calcStat(stat, 1_000) - bare) / perPoint,
                        given - Shapes.of(player).getBaseDefBySlot(player, slot)
                    };
                }
            });

            assertThat(actual[0]).isCloseTo(actual[1], within(1e-6));
        }

        @Test
        void hp_shouldStayFull_whenWhatIsWornIsReckonedAnew() {
            final StatScenario scenario = onLoop(() -> new StatScenario("player", WARRIOR, 60, 0));
            final Player player = scenario.owner;
            final double full = onLoop(() -> {
                scenario.apply("equip:" + ENCHANTED_ARMOUR);
                scenario.apply("enchant:" + Inventory.PAPERDOLL_CHEST + ":10");
                Health.setHp(player, player.getMaxHp());
                return player.getCurrentHp();
            });
            onLoop(() -> {
                player.getInventory().settle();
                return null;
            });

            final double actual = onLoop(() -> {
                scenario.close();
                return player.getCurrentHp();
            });

            assertThat(actual).isEqualTo(full);
        }

        // Its order number had the percent buffs multiply it.
        @Test
        void maxHp_shouldAddAFlatBuffAfterThePercentOnes() {
            final double[] actual = onLoop(() -> {
                try (StatScenario scenario = new StatScenario("player", WARRIOR, 60, 0)) {
                    scenario.apply("skill:121:1");
                    final double percent = scenario.owner.calcStat(Stat.MAX_HP, 1_000);
                    scenario.apply("skill:5743:1");
                    return new double[] {percent, scenario.owner.calcStat(Stat.MAX_HP, 1_000)};
                }
            });

            assertThat(actual[1]).isCloseTo(actual[0] + 100, within(1e-6));
        }

        @Test
        void settle_shouldCountTheOptionsOfAnEnchantOnce_howeverOftenItRuns() {
            final double[] actual = onLoop(() -> {
                try (StatScenario scenario = new StatScenario("player", WARRIOR, 60, 0)) {
                    scenario.apply("equip:" + ENCHANT_OPTIONS_SHIRT);
                    final String none = scenario.values();
                    scenario.apply("enchant:" + Inventory.PAPERDOLL_UNDER + ":5");
                    final String once = scenario.values();
                    scenario.owner.getInventory().settle();
                    return new double[] {
                        once.equals(none) ? 1 : 0, scenario.values().equals(once) ? 1 : 0
                    };
                }
            });

            assertThat(actual).containsExactly(0, 1);
        }

        @Test
        void maxHp_shouldCountTheSameAugmentationOfTwoItemsTwice() {
            final List<Double> actual = onLoop(() -> {
                try (StatScenario scenario = new StatScenario("player", WARRIOR, 60, 0)) {
                    final Player player = scenario.owner;
                    final int option = IntStream.range(1, 20_000)
                            .filter(id -> OptionData.getInstance().getOptions(id) != null)
                            .filter(id -> OptionData.getInstance().getOptions(id).modifiers(player).stream()
                                    .anyMatch(modifier -> modifier.stat() == Stat.MAX_HP))
                            .findFirst()
                            .orElseThrow();
                    final double none = player.calcStat(Stat.MAX_HP, 1_000);
                    final List<Double> more = new ArrayList<>();
                    final Item[] rings = new Item[2];
                    for (int i = 0; i < rings.length; i++) {
                        rings[i] = player.getInventory().addItem(ItemProcessType.REWARD, RING, 1, player, null);
                        rings[i].setAugmentation(new Augmentation(option));
                        player.getInventory().equipItem(rings[i]);
                        more.add(player.calcStat(Stat.MAX_HP, 1_000) - none);
                    }
                    player.getInventory().unEquipItemInSlot(rings[0].getLocationSlot());
                    more.add(player.calcStat(Stat.MAX_HP, 1_000) - none);
                    return more;
                }
            });

            assertThat(actual.get(0)).isPositive();
            assertThat(actual.get(1)).isCloseTo(2 * actual.get(0), within(1e-6));
            assertThat(actual.get(2)).isCloseTo(actual.get(0), within(1e-6));
        }

        // #355: the weapon's random damage was rolled twice, once of them against the option.
        @Test
        void physicalDamage_shouldRollTheWeaponOnce_andNotAtAllWhenTheOptionIsOff() {
            final double[] actual = onLoop(() -> {
                final boolean before = PlayerConfig.RANDOMIZE_AUTO_ATTACK_DAMAGE;
                try (StatScenario scenario = new StatScenario("player", WARRIOR, 60, 0)) {
                    scenario.apply("equip:2");
                    PlayerConfig.RANDOMIZE_AUTO_ATTACK_DAMAGE = false;
                    final double still = spread(scenario);
                    PlayerConfig.RANDOMIZE_AUTO_ATTACK_DAMAGE = true;
                    final double random = scenario.owner.calcStat(Stat.RANDOM_DAMAGE, 0) / 100;
                    return new double[] {still, spread(scenario), (1 + random) / (1 - random)};
                } finally {
                    PlayerConfig.RANDOMIZE_AUTO_ATTACK_DAMAGE = before;
                }
            });

            assertThat(actual[0]).isEqualTo(1);
            assertThat(actual[1]).isGreaterThan(1).isLessThanOrEqualTo(actual[2] + 1e-9);
        }

        /** The highest damage of many hits over the lowest. */
        private static double spread(StatScenario scenario) {
            final DoubleSummaryStatistics damage = IntStream.range(0, 2_000)
                    .mapToDouble(_ -> Formulas.calcPhysDam(
                            scenario.owner, scenario.target, null, Formulas.SHIELD_DEFENSE_FAILED, false, false))
                    .summaryStatistics();
            return damage.getMax() / damage.getMin();
        }

        // #400
        @Test
        void vitals_shouldFollowTheMaximum_whenADeadPlayerLosesALevel() {
            final StatScenario scenario = onLoop(() -> new StatScenario("player", WARRIOR, 60, 0));
            final Player player = scenario.owner;
            onLoop(() -> {
                Health.setMp(player, player.getMaxMp());
                player.vitals().setDead(true);
                player.getStat().addLevel((byte) -1);
                return null;
            });

            final double[] actual = onLoop(() -> {
                scenario.close();
                return new double[] {player.getCurrentMp(), player.getMaxMp()};
            });

            assertThat(actual[0]).isEqualTo(actual[1]);
        }

        @Test
        void maximum_shouldChangeNothing_whenItIsRead() {
            final double[] actual = onLoop(() -> {
                try (StatScenario scenario = new StatScenario("player", WARRIOR, 60, 0)) {
                    final Player player = scenario.owner;
                    final Object buff = new Object();
                    StatChanges.put(player, buff, List.of(Modifier.always(Stat.MAX_HP, Op.ADD, 500)));
                    Health.setHp(player, player.getMaxHp());
                    final double full = player.getCurrentHp();
                    StatChanges.remove(player, buff);
                    player.getMaxHp();
                    return new double[] {full, player.getCurrentHp()};
                }
            });

            assertThat(actual[1]).isEqualTo(actual[0]);
        }

        @Test
        void stats_shouldStayAsRecorded_onCreaturesOfTheRealDatapack() throws IOException {
            final List<String> recorded = Files.readAllLines(Path.of(
                    getClass().getResource("/stats-golden.txt").getPath().replaceFirst("^/(?=\\w:)", "")));
            final List<String> actual =
                    onLoop(() -> recorded.stream().map(StatScenario::replay).toList());

            Files.write(Path.of(System.getProperty("java.io.tmpdir"), "stats-golden.txt"), actual);
            assertThat(actual).hasSize(500).isEqualTo(recorded);
        }
    }

    /** The recorded lines of a scene. */
    private static List<String> recorded(String resource) throws IOException {
        try (InputStream file = HighFiveApplicationTest.class.getResourceAsStream(resource)) {
            assertThat(file).as("a record of the scene").isNotNull();
            return new String(file.readAllBytes(), StandardCharsets.UTF_8)
                    .lines()
                    .toList();
        }
    }

    /** Where a run leaves what it has got, to replace a record that has changed on purpose. */
    private static Path ofTheRun(String folder) {
        return Path.of(System.getProperty("java.io.tmpdir"), folder);
    }

    private static void write(Path folder, String file, List<String> lines) throws IOException {
        Files.createDirectories(folder);
        Files.write(folder.resolve(file), lines);
    }

    /** What the clients of protocol 267 get in a fight. The files are what the packets did before combat had events. */
    @Nested
    @Order(3)
    class Fights {
        static Stream<String> scenes() {
            return FightScenes.all().keySet().stream();
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("scenes")
        void fight_shouldSendWhatIsRecorded(String scene) throws IOException {
            final List<String> actual = StatCalculation.onLoop(() -> RecordedFight.stage(
                    context,
                    StatScenario::player,
                    scene.hashCode(),
                    FightScenes.all().get(scene)));

            final String file = scene.replace(' ', '-') + ".txt";
            write(ofTheRun("fights"), file, actual);
            assertThat(byClient(actual)).isEqualTo(byClient(recorded("/fights/" + file)));
        }

        static Stream<String> voyages() {
            return VoyageScenes.all().keySet().stream();
        }

        /** Every ship on its whole way: where it is, and what the clients get of it. */
        @ParameterizedTest(name = "{0}")
        @MethodSource("voyages")
        void voyage_shouldSendWhatIsRecorded(String scene) throws IOException {
            final List<String> actual = StatCalculation.onLoop(() -> RecordedFight.stage(
                    context,
                    StatScenario::player,
                    scene.hashCode(),
                    VoyageScenes.all().get(scene)));

            final String file = scene.replace(' ', '-') + ".txt";
            write(ofTheRun("voyages"), file, actual);
            assertThat(byClient(actual)).isEqualTo(byClient(recorded("/voyages/" + file)));
        }

        @ParameterizedTest
        @EnumSource(VehicleKind.class)
        void teleport_shouldTakeThePassengerAlongOnlyWithTheShip(VehicleKind kind) {
            StatCalculation.onLoop(() -> RecordedFight.stage(
                    context, StatScenario::player, 7, fight -> VoyageScenes.teleports(fight, kind)));
        }

        /** Random cases with one seed: what is left of everybody is what it was before the damage had one method. */
        @Test
        void damage_shouldLeaveWhatIsRecorded_inRandomCases() throws IOException {
            final List<String> actual = new ArrayList<>();
            StatCalculation.onLoop(() -> RecordedFight.stage(
                    context, StatScenario::player, 1, fight -> DamageCases.play(fight, 1, 3_000, actual)));

            final Path written = Path.of(System.getProperty("java.io.tmpdir"), "fights", "damage-cases.txt");
            Files.createDirectories(written.getParent());
            Files.write(written, actual);
            try (InputStream recorded = getClass().getResourceAsStream("/damage-cases.txt")) {
                assertThat(recorded).as("a record of the cases").isNotNull();
                assertThat(actual)
                        .containsExactlyElementsOf(new String(recorded.readAllBytes(), StandardCharsets.UTF_8)
                                .lines()
                                .toList());
            }
        }

        /** What a gate and a wall make of a blow, a skill and every effect there is. */
        @Test
        void door_shouldTakeWhatIsRecorded() throws IOException {
            final List<String> actual = new ArrayList<>();
            DoorCases.all()
                    .forEach((name, scene) -> StatCalculation.onLoop(() -> RecordedFight.stage(
                            context,
                            StatScenario::player,
                            name.hashCode(),
                            fight -> actual.add(name + ": " + scene.apply(fight)))));

            write(ofTheRun("fights"), "door-cases.txt", actual);
            assertThat(actual).isEqualTo(recorded("/door-cases.txt"));
        }

        /** Of two reasons not to use a skill the player hears the same one as ever. */
        @Test
        void useMagic_shouldRefuseAsIsRecorded() throws IOException {
            final List<String> actual = CastRefusals.all(scene ->
                    StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, scene)));

            write(ofTheRun("fights"), "cast-refusals.txt", actual);
            assertThat(actual).isEqualTo(recorded("/cast-refusals.txt"));
        }

        // No client can tell whether another one got its packet before or after.
        private static Map<String, List<String>> byClient(List<String> lines) {
            return lines.stream().collect(Collectors.groupingBy(line -> line.split(" ", 3)[1]));
        }
    }

    @Nested
    @Order(3)
    class FirstLogin {
        @Autowired
        LoginWarmUp warmUp;

        @Autowired
        CharacterLoader loader;

        @Autowired
        DataSource database;

        @Autowired
        MeterRegistry meters;

        private Map<String, Integer> held() {
            final Loop loop = WorldPartition.loop();
            return Map.of(
                    "objects",
                    World.getVisibleObjectsCount(),
                    "players",
                    World.getPlayersCount(),
                    "items",
                    LiveItems.size(),
                    "handles",
                    IdManager.getInstance().getAllocatedIdCount(),
                    "aggregates",
                    WorldPartition.writeBehind().aggregates().size(),
                    "in flight",
                    WorldPartition.inFlightAggregates().aggregates().size(),
                    "busy characters",
                    WorldPartition.loadedCharacters().busy().size(),
                    "timers",
                    loop.timers(TimeBase.GAME).size()
                            + loop.timers(TimeBase.WALL).size(),
                    "mass work",
                    meters.get("l2nx.mass.work.waiting").gauges().stream()
                            .mapToInt(waiting -> (int) waiting.value())
                            .sum());
        }

        private List<Integer> rows() {
            final JdbcClient jdbc = JdbcClient.create(database);
            return Stream.of("characters", "items", "character_skills", "account_prime_points", "account_hardware")
                    .map(table -> jdbc.sql("SELECT count(*) FROM game." + table)
                            .query(Integer.class)
                            .single())
                    .toList();
        }

        /** The character does not exist: no player, no save and no later pass may meet it. */
        @Test
        void warmUp_shouldLeaveNothingBehind() {
            final List<Integer> rowsBefore = rows();

            // In one pass, so nothing else changes the numbers meanwhile.
            final List<Map<String, Integer>> actual = StatCalculation.onLoop(() -> {
                spendTheShare();
                final Map<String, Integer> before = held();
                assertThat(warmUp.run()).as("went through").isTrue();
                return List.of(before, held());
            });

            assertThat(actual.get(1)).isEqualTo(actual.get(0));
            assertThat(rows()).isEqualTo(rowsBefore);
            assertThat(isKnown("The warm-up of the login")).isFalse();
        }

        /** From now on every piece waits for its turn, as on a machine that is slow. */
        private static void spendTheShare() {
            MassWork.run(MassWork.Kind.FLAG, () -> {
                final long end = System.nanoTime() + Duration.ofMillis(20).toNanos();
                while (System.nanoTime() < end) {
                    Thread.onSpinWait();
                }
            });
        }

        /** With an item of no known template, which gets a handle all the same. */
        @Test
        void rehearse_shouldLeaveNothingBehind_whenItFails() {
            final StoredCharacter sample = StatScenario.stored("Rehearsal", PlayerClass.DUELIST, 80).toBuilder()
                    .inventory(List.of(item(57), item(999_999)))
                    .build();

            final List<Map<String, Integer>> actual = StatCalculation.onLoop(() -> {
                final Map<String, Integer> before = held();
                assertThatThrownBy(() -> loader.rehearse(sample, _ -> {
                            throw new IllegalStateException("a window failed");
                        }))
                        .hasMessage("a window failed");
                return List.of(before, held());
            });

            assertThat(actual.get(1)).isEqualTo(actual.get(0));
            assertThat(isKnown("Rehearsal")).isFalse();
        }

        /** The warm-up spends the time of its pass, so what it had left in a queue would wait for a later one. */
        @Test
        void warmUp_shouldLeaveNothingToTheNextPass() {
            final double failedBefore = failures();
            final List<Player> built = new ArrayList<>();
            StatCalculation.onLoop(() -> {
                warmUp.run();
                loader.rehearse(StatScenario.stored("Rehearsal", PlayerClass.DUELIST, 80), built::add);
                return null;
            });

            final boolean waits = StatCalculation.onLoop(() -> {
                final Player player = built.getFirst();
                return player.getStats().isMarked()
                        || Arrays.stream(ReplicationLane.values())
                                .anyMatch(receivers ->
                                        !player.changedState(receivers).isEmpty());
            });

            assertThat(waits).as("waits in a queue").isFalse();
            assertThat(failures()).as("work of the loop that threw").isEqualTo(failedBefore);
            assertThat(isKnown("Rehearsal")).isFalse();
            assertThat(isKnown("The warm-up of the login")).isFalse();
        }

        private double failures() {
            return meters.get("l2nx.engine.failures").tag("loop", "world").counters().stream()
                    .mapToDouble(Counter::count)
                    .sum();
        }

        // Whoever is found by name can be blocked, invited and written to.
        private boolean isKnown(String name) {
            return StatCalculation.onLoop(() -> CharInfoTable.getInstance().doesCharNameExist(name));
        }

        private ItemEntity item(int templateId) {
            return ItemEntity.builder()
                    .id(EntityIds.next())
                    .itemTemplateId(templateId)
                    .count(1)
                    .location(ItemLocation.INVENTORY)
                    .build();
        }
    }

    /** A castle has changed hands, and the server went down before every former owner had lost its circlet. */
    @Nested
    @Order(3)
    class LeftoverCirclets {
        private static final int CIRCLET_OF_GLUDIO = 6_838;
        private static final int CIRCLET_OF_RUNE = 8_182;

        @Autowired
        UnconnectedClients clients;

        @ParameterizedTest(name = "castle of the clan: {0}")
        @CsvSource({"0, 0", "1, 1"})
        void enter_shouldLeaveOnlyTheCircletOfTheOwnCastle(int castle, int ofGludio) {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(
                    context,
                    StatScenario::player,
                    7,
                    fight -> fight.act(() -> {
                        final Player player =
                                FirstEntry.playerOf(clients.ofEachProtocol().getFirst());
                        final Clan clan = new Clan(player.getObjectId(), EntityIds.next(), "Keepers");
                        clan.setCastleId(castle);
                        clan.setLeader(new ClanMember(clan, player));
                        player.setClan(clan);
                        fight.give(player, CIRCLET_OF_GLUDIO, 1);
                        fight.give(player, CIRCLET_OF_RUNE, 1);

                        PlayerWorldEntry.enter(player, List.of());

                        assertThat(player.hasEnteredWorld()).isTrue();
                        assertThat(count(player, CIRCLET_OF_GLUDIO)).isEqualTo(ofGludio);
                        assertThat(count(player, CIRCLET_OF_RUNE)).isZero();
                        player.leaveWorld();
                    })));
        }

        private static long count(Player player, int item) {
            return player.getInventory().getInventoryItemCount(item, -1);
        }
    }

    @Nested
    @Order(3)
    class NpcCrawl {
        @ParameterizedTest
        @ValueSource(
                strings = {
                    "Abercrombie",
                    "ArenaManager",
                    "Asamah",
                    "AvantGarde",
                    "BlackJudge",
                    "BlackMarketeerOfMammon",
                    "CastleBlacksmith",
                    "CastleCourtMagician",
                    "CastleMercenaryManager",
                    "CastleSiegeManager",
                    "CastleWarehouse",
                    "ClanTrader",
                    "DelusionTeleport",
                    "FameManager",
                    "FortressArcherCaptain",
                    "FortressSiegeManager",
                    "HealerTrainer",
                    "HuntingGroundsTeleport",
                    "Kier"
                })
        void crawl(String script) {
            StatCalculation.onLoop(() -> app.l2nx.highfive.boot.integration.recording.NpcCrawler.crawl(
                            context, StatScenario::player, script))
                    .forEach(line -> System.out.println("REC|" + script + "|" + line));
        }

        @ParameterizedTest
        @ValueSource(
                strings = {
                    "SoulTrader",
                    "StrongholdsTeleports",
                    "Survivor",
                    "SymbolMaker",
                    "MonumentOfHeroes",
                    "TeleportToFantasy",
                    "TeleportToRaceTrack",
                    "TeleportToUndergroundColiseum",
                    "TeleportWithCharm",
                    "SubclassCertification",
                    "SupportUnitCaptain",
                    "WeaverOlf",
                    "WyvernManager",
                    "GolemTrader",
                    "WastedCorpse",
                    "RandomSpawn",
                    "TownPets",
                    "NpcBuffers",
                    "CabaleBuffer",
                    "NpcMarks"
                })
        void second(String script) {
            crawl(script);
        }

        @ParameterizedTest
        @ValueSource(
                strings = {
                    "FortuneTelling",
                    "GeneralDilios",
                    "Klemis",
                    "Lekon",
                    "Nottingale",
                    "Seyo",
                    "Budenka",
                    "Deltuva",
                    "Falk",
                    "Kanaf",
                    "Solomon",
                    "Bernarde",
                    "Buron",
                    "Hude",
                    "Jude",
                    "Kief",
                    "Natives",
                    "AbyssGaze",
                    "EkimusMouth"
                })
        void third(String script) {
            crawl(script);
        }

        @ParameterizedTest
        @ValueSource(strings = {"StakatoNestTeleporter", "PaganTeleporters"})
        void fourth(String script) {
            crawl(script);
        }

        @ParameterizedTest
        @ValueSource(
                strings = {
                    "Ballista",
                    "BlackdaggerWing",
                    "BleedingFly",
                    "CrimsonHatuOtis",
                    "DustRider",
                    "EmeraldHorn",
                    "Epidos",
                    "GatekeeperSpirit",
                    "Gordon",
                    "MuscleBomber",
                    "NevitsHerald",
                    "PolymorphingAngel",
                    "Remnants",
                    "Sandstorms",
                    "Selina",
                    "ShadowSummoner",
                    "SinWardens",
                    "TimakOrcTroopLeader",
                    "WarriorFishingBlock"
                })
        void fifth(String script) {
            crawl(script);
        }

        @ParameterizedTest
        @ValueSource(
                strings = {
                    "SummonPc",
                    "LegendOrcBuff",
                    "FrightenedRagnaOrc",
                    "Rooney",
                    "FrozenLabyrinth",
                    "GiantsCave",
                    "StarStones",
                    "Amaskari",
                    "Chimeras",
                    "DemonPrince",
                    "Keltas",
                    "NaiaLock"
                })
        void sixth(String script) {
            crawl(script);
        }

        @ParameterizedTest
        @ValueSource(
                strings = {
                    "OutpostCaptain",
                    "Ranku",
                    "Slaves",
                    "Typhoon",
                    "HotSprings",
                    "EvasGiftBox",
                    "IsleOfPrayer",
                    "PaganKeys",
                    "PavelArchaic",
                    "PlainsOfDion",
                    "DarkWaterDragon",
                    "PlainsOfLizardman",
                    "StakatoNest"
                })
        void seventh(String script) {
            crawl(script);
        }
    }

    @Nested
    @Order(3)
    class SentAwayWithACrowd {
        private static final int GIRAN = 3;
        private static final int NOBODY = -1;
        /** A teleport lands somewhere near its place. */
        private static final int FAR = 200;

        private static final int LONG_SWORD = 2;
        private static final int SERVITOR = 14_111;

        // Every piece takes the share of its interval, however late the test begins: whatever comes after the first one
        // waits.
        private final AtomicLong nanos = new AtomicLong();
        private MassWork previous;

        @BeforeEach
        void letEverythingWait() {
            previous = StatCalculation.onLoop(() -> MassWork.swap(
                    new MassWork(() -> nanos.addAndGet(Duration.ofHours(1).toNanos()))));
        }

        @AfterEach
        void restoreTheQueue() {
            StatCalculation.onLoop(() -> MassWork.swap(previous));
        }

        /** What is saved at the logout is where it was sent, not where it stood; the zone of Giran goes beyond its walls. */
        @Test
        void leaveWorld_shouldBringThePlayerWhereItWasSent_whenItStillWaitsForItsTurn() {
            StatCalculation.onLoop(() -> {
                final CastleZone castle =
                        CastleManager.getInstance().getCastleById(GIRAN).getResidenceZone();
                final Player player = StatScenario.player(PlayerClass.DUELIST, 80);
                final boolean anyPoint = PlayerConfig.RANDOM_RESPAWN_IN_TOWN_ENABLED;
                PlayerConfig.RANDOM_RESPAWN_IN_TOWN_ENABLED = false;
                try {
                    final Location sentTo = castle.getBanishSpawnLoc();
                    Location inside = castle.getZone().getRandomPoint();
                    while (distance(inside, sentTo) < FAR) {
                        inside = castle.getZone().getRandomPoint();
                    }
                    player.setOnline(true);
                    player.spawnMe(inside.getX(), inside.getY(), inside.getZ());
                    assertThat(castle.isCharacterInZone(player)).as("is inside").isTrue();

                    castle.banishForeigners(NOBODY);

                    assertThat(Parting.isInRoom(player)).as("waits").isTrue();
                    assertThat(castle.isCharacterInZone(player))
                            .as("is still inside")
                            .isTrue();

                    player.leaveWorld();

                    assertThat(player.getInstanceId()).isZero();
                    assertThat(castle.isCharacterInZone(player)).as("is out").isFalse();
                    final CharacterEntity saved = player.characterRow();
                    assertThat(distance(new Location(saved.x(), saved.y(), saved.z()), sentTo))
                            .as("is saved so far from where it was sent")
                            .isLessThan(FAR);
                } finally {
                    PlayerConfig.RANDOM_RESPAWN_IN_TOWN_ENABLED = anyPoint;
                }
                return null;
            });
        }

        private static double distance(Location one, Location other) {
            return Math.hypot(one.getX() - other.getX(), one.getY() - other.getY());
        }

        @Test
        void whatThePlayerDrops_shouldLieWhereItCameFrom_whenItWaits() {
            assertThatWhatFallsLiesWhereThePlayerCameFrom(player -> {
                final Item sword = player.getInventory().addItem(ItemProcessType.REWARD, LONG_SWORD, 1, player, null);
                GroundItems.put(player, sword, 1, player.getX(), player.getY(), player.getZ());
            });
        }

        @Test
        void whatTheBagHasNoRoomFor_shouldLieWhereThePlayerCameFrom_whenItWaits() {
            assertThatWhatFallsLiesWhereThePlayerCameFrom(player -> {
                final boolean limited = PlayerConfig.AUTO_LOOT_SLOT_LIMIT;
                // There is time for loot, though not for those who are sent away.
                final MassWork waiting = MassWork.swap(new MassWork(() -> 0));
                try {
                    PlayerConfig.AUTO_LOOT_SLOT_LIMIT = true;
                    Loot.autoLoot(player, LONG_SWORD, player.getInventory().freeSlots(false) + 1L, null);
                } finally {
                    PlayerConfig.AUTO_LOOT_SLOT_LIMIT = limited;
                    MassWork.swap(waiting);
                }
            });
        }

        @Test
        void whatADeathTakes_shouldLieWhereThePlayerCameFrom_whenItWaits() {
            assertThatWhatFallsLiesWhereThePlayerCameFrom(player -> KarmaDeath.sure(() -> {
                player.getInventory().addItem(ItemProcessType.REWARD, LONG_SWORD, 1, player, null);
                KarmaDeath.prepare(player);
                player.doDie(StatScenario.player("killer", PlayerClass.WARRIOR, 80));
            }));
        }

        /** It would stand among those who stay, seen by none of them. */
        @Test
        void summonOfWhoHasGone_shouldBeOutOfReach_untilItsOwnerArrives() {
            whileItWaitsInAnInstance((player, instance) -> {
                final Summon servitor = player.getSummon();
                assertThat(Parting.isInRoom(servitor))
                        .as("waits with its owner")
                        .isTrue();

                MassWork.finish(player);

                assertThat(player.getInstanceId()).as("the owner").isEqualTo(instance);
                assertThat(servitor.isInWorldWith(player)).as("is reached").isFalse();

                player.onTeleported();
                // It comes in a turn of its own.
                MassWork.finish(player);

                assertThat(servitor.isInWorldWith(player))
                        .as("is with its owner")
                        .isTrue();
                assertThat(servitor.isSpawned()).isTrue();
            });
        }

        /** Its instance has no gates, so it would walk through a closed one. */
        @Test
        void whoWaits_shouldNeitherWalkNorCast() {
            whileItWaitsInAnInstance((player, _) -> {
                player.getAI().setIntentionMoveTo(new Location(100, 1, 0));
                player.moveToLocation(100, 1, 0, 0);

                assertThat(player.isMoving()).as("walks").isFalse();
                assertThat(player.isAllSkillsDisabled()).as("may not cast").isTrue();
            });
        }

        private static void assertThatWhatFallsLiesWhereThePlayerCameFrom(Consumer<Player> act) {
            whileItWaitsInAnInstance((player, instance) -> {
                final Set<GroundItem> before = lying();

                act.accept(player);

                final Set<GroundItem> fallen = lying();
                fallen.removeAll(before);
                assertThat(fallen)
                        .isNotEmpty()
                        .allSatisfy(item -> assertThat(item.getInstanceId()).isEqualTo(instance));
                fallen.forEach(GroundItem::decayMe);
            });
        }

        private static void whileItWaitsInAnInstance(BiConsumer<Player, Integer> act) {
            StatCalculation.onLoop(() -> {
                final int instance =
                        InstanceManager.getInstance().createDynamicInstance(0).getId();
                final Player player = StatScenario.player(PlayerClass.DUELIST, 80);
                player.setOnline(true);
                player.spawnMe(1, 1, 0);
                final Servitor servitor = new Servitor(NpcData.getInstance().getTemplate(SERVITOR), player);
                player.setPet(servitor);
                servitor.spawnMe(20, 1, 0);
                player.setInstanceId(instance);
                try {
                    Parting.sendAway(List.of(player), _ -> true, going -> going.teleToLocation(5_000, 1, 0));
                    assertThat(Parting.isInRoom(player)).as("waits").isTrue();

                    act.accept(player, instance);
                } finally {
                    player.leaveWorld();
                    InstanceManager.getInstance().destroyInstance(instance);
                }
                return null;
            });
        }

        private static Set<GroundItem> lying() {
            return World.getVisibleObjects().stream()
                    .filter(GroundItem.class::isInstance)
                    .map(GroundItem.class::cast)
                    .collect(Collectors.toSet());
        }
    }

    /** What wearing an item does: the skills, the stats, the delays and the packets of every change. */
    @Nested
    @Order(3)
    class Worn {
        private static final int DISMISS_AGATHION = 3_267;
        private static final int TRANSFORM_DISPEL = 3_499;
        private static final int BUFFALO = 103;
        private static final int CRITICAL_UP = 8_239;
        private static final int CANCELS_CRITICAL_UP = 8_249;
        private static final List<Integer> WORN_FROM_HEAD_TO_FOOT =
                List.of(1, 641, 365, 388, 512, 5_765, 5_777, 881, 9_592, 9_914);

        static Stream<String> scenes() {
            return WornScenes.all(StatScenario::saved).keySet().stream();
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("scenes")
        void wearing_shouldDoWhatIsRecorded(String scene) throws IOException {
            final WornScenes.Scene wearing = WornScenes.all(StatScenario::saved).get(scene);

            final List<String> actual = record(scene, fight -> wearing.play(fight, StatScenario::numbers));

            final String file = scene.replace(' ', '-') + ".txt";
            write(ofTheRun("worn"), file, actual);
            assertThat(actual).isEqualTo(recorded("/worn/" + file));
        }

        /**
         * {@code PlayerInventory.changed} counts on it: one that put an item on or took one off in the middle of a change
         * would let the skill of the new item start without its delay.
         */
        @Test
        void skillsOfTakingOff_shouldLeaveWhatIsWorn() {
            final ItemData data = ItemData.getInstance();
            final Map<Integer, Skill> ofTakingOff = Stream.of(
                            data.getAllArmorsId(), data.getAllWeaponsId(), data.getAllEtcItemsId())
                    .flatMap(Collection::stream)
                    .map(data::getTemplate)
                    .map(ItemTemplate::getUnequipSkill)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toMap(Skill::getId, Function.identity(), (one, _) -> one));
            assertThat(ofTakingOff)
                    .as("skills of taking off: a new one may not put an item on or take one off")
                    .containsOnlyKeys(DISMISS_AGATHION, 619, 839, TRANSFORM_DISPEL, 3_422, CANCELS_CRITICAL_UP);

            StatCalculation.onLoop(() -> RecordedFight.stage(
                    context,
                    StatScenario::player,
                    1,
                    fight -> ofTakingOff
                            .values()
                            .forEach(skill -> fight.act(() -> {
                                final Player player =
                                        fight.player("taking off " + skill.getId(), PlayerClass.WARRIOR, 1);
                                for (int item : WORN_FROM_HEAD_TO_FOOT) {
                                    fight.equip(player, item);
                                }
                                // Two of the effects they end.
                                TransformData.getInstance().transformPlayer(BUFFALO, player);
                                SkillData.getInstance().getSkill(CRITICAL_UP, 1).applyEffects(player, player);
                                final List<Item> worn = player.getInventory().getPaperdollItems();
                                assertThat(worn).hasSameSizeAs(WORN_FROM_HEAD_TO_FOOT);

                                skill.activateSkill(player, List.of(player));

                                assertThat(player.getInventory().getPaperdollItems())
                                        .as("what is worn after skill %s", skill)
                                        .isEqualTo(worn);
                            }))));
        }

        /**
         * A tool, not a check: {@code ./gradlew :chronicles:high-five:boot:recordWorn} writes what every item and every
         * armor set does to {@code build/worn-records}, to compare two versions.
         */
        @Test
        @Tag("worn-record")
        void recordEveryItemAndSet() throws IOException {
            final Path records = Path.of(System.getProperty("worn.records"));
            write(records, "items.txt", record("items", fight -> WornScenes.items(fight, StatScenario::numbers)));

            final List<String> sets = new ArrayList<>();
            for (WornScenes.Scene set : WornScenes.sets()) {
                sets.addAll(record("sets", fight -> set.play(fight, StatScenario::numbers)));
            }
            write(records, "sets.txt", sets);
        }

        private List<String> record(String scene, Function<RecordedFight, List<String>> wearing) {
            final List<String> lines = new ArrayList<>();
            StatCalculation.onLoop(() -> RecordedFight.stage(
                    context, StatScenario::player, scene.hashCode(), fight -> lines.addAll(wearing.apply(fight))));
            return lines;
        }
    }

    /** Skills by who gives them, with the real skills of classes and transformations. */
    @Nested
    @Order(3)
    class SourcesOfSkills {
        private static final int SOULSHOT = 1_835;
        // The packets as the client of High Five gets them: ShortCutInit, and ExAutoSoulShot of the shot above, on.
        private static final String SHORTCUT_LIST = "hero gets 45";
        private static final String SHOTS_ON = "hero gets fe0c002b07000001000000";
        private static final int AGGRESSION = 28;
        private static final int CLAN_BODY = 370;
        private static final int DIVINE_WARRIOR = 312;
        private static final int DIVINE_KNIGHT = 313;

        @Test
        void changeOfClass_shouldTakeTheSkillsOfTheClass_andNothingElse() {
            play(PlayerClass.PHOENIX_KNIGHT, player -> {
                LearnedSkills.learn(player, skill(AGGRESSION, 12));
                Skills.grant(player, SkillSource.CLAN, List.of(skill(CLAN_BODY, 1)));
                Skills.grant(player, SkillSource.GAME_MASTER, List.of(skill(7_029, 1)));
                DeathPenalty.load(player, 2);
                DeathPenalty.applySkill(player);
                RankChanges.setNoble(player, true);
                RankChanges.setHero(player, true);
                final Set<Integer> before = Set.copyOf(Skills.all(player).keySet());

                assertThat(Subclasses.add(player, PlayerClass.SORCERER.getId())).isTrue();

                assertThat(Skills.known(player, AGGRESSION)).isNull();
                assertThat(Skills.all(player).keySet())
                        .filteredOn(id -> Skills.levelFrom(player, SkillSource.LEARNED, id) > 0)
                        .containsExactlyInAnyOrderElementsOf(
                                LearnedSkills.levels(player, 1).keySet());
                assertThat(List.of(SkillSource.CLAN, SkillSource.GAME_MASTER, SkillSource.DEATH_PENALTY))
                        .allMatch(source -> !Skills.from(player, source).isEmpty());
                assertThat(Skills.from(player, SkillSource.NOBLE)).isNotEmpty();
                // A hero is one in the main class only.
                assertThat(Skills.from(player, SkillSource.HERO)).isEmpty();

                assertThat(Subclasses.change(player, 0)).isTrue();

                assertThat(Skills.known(player, AGGRESSION).getLevel()).isEqualTo(12);
                assertThat(Skills.all(player).keySet()).containsAll(before);
            });
        }

        /** The client switches its automatic shots off with every new list of shortcuts, the server goes on using them. */
        @Test
        void newShortcuts_shouldBeFollowedByTheAutomaticShots_afterAChangeOfClassAndAfterLearning() {
            final boolean learnsByItself = PlayerConfig.AUTO_LEARN_SKILLS;
            final List<String> lines =
                    StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                        fight.act(() -> {
                            final Player hero = fight.player("hero", PlayerClass.PHOENIX_KNIGHT, 1);
                            AutoShots.turnOn(hero, SOULSHOT);
                        });
                        fight.record();
                        try {
                            PlayerConfig.AUTO_LEARN_SKILLS = true;
                            fight.act(() -> {
                                final Player hero = fight.creature("hero");
                                assertThat(ClassSkills.learnAll(hero, false, true, true))
                                        .isPositive();
                            });
                            PlayerConfig.AUTO_LEARN_SKILLS = false;
                            fight.act(() -> {
                                final Player hero = fight.creature("hero");
                                assertThat(Subclasses.add(hero, PlayerClass.SORCERER.getId()))
                                        .isTrue();
                            });
                        } finally {
                            PlayerConfig.AUTO_LEARN_SKILLS = learnsByItself;
                        }
                    }));

            final List<String> shown = lines.stream()
                    .filter(line -> line.contains(SHORTCUT_LIST) || line.contains(SHOTS_ON))
                    .map(line -> line.contains(SHOTS_ON) ? "shots" : "list")
                    .toList();
            assertThat(shown).containsExactly("list", "shots", "list", "shots");
        }

        @Test
        void transformation_shouldTakeItsSkillsBack_andLeaveTheirShortcuts() {
            play(PlayerClass.TITAN, player -> {
                final Set<Integer> before = Set.copyOf(Skills.all(player).keySet());
                TransformData.getInstance().transformPlayer(DIVINE_WARRIOR, player);
                final int ofTheTransformation = Skills.from(player, SkillSource.TRANSFORMATION).values().stream()
                        .filter(skill -> skill.isActive() && !before.contains(skill.getId()))
                        .findFirst()
                        .orElseThrow()
                        .getId();
                Shortcuts.put(
                        player,
                        Shortcut.builder()
                                .type(ShortcutType.SKILL)
                                .id(ofTheTransformation)
                                .level(1)
                                .build());

                Transformations.end(player);

                assertThat(Skills.all(player).keySet()).isEqualTo(before);
                assertThat(Shortcuts.of(player)).hasSize(1);

                TransformData.getInstance().transformPlayer(DIVINE_WARRIOR, player);

                assertThat(Skills.known(player, ofTheTransformation)).isNotNull();
                Transformations.end(player);
            });
        }

        // Else a stance would hide what the trainer has to teach, or let a skill be enchanted that was never learned.
        @Test
        void transformation_shouldChangeNothing_ofWhatMayBeLearned() {
            play(PlayerClass.PHOENIX_KNIGHT, player -> {
                LearnedSkills.learn(player, skill(AGGRESSION, 12));
                final Set<SkillLearn> before = learnable(player);

                TransformData.getInstance().transformPlayer(DIVINE_KNIGHT, player);

                assertThat(Skills.known(player, AGGRESSION).getLevel()).isGreaterThan(12);
                assertThat(learnable(player)).isEqualTo(before);
                Transformations.end(player);
            });
        }

        private static Set<SkillLearn> learnable(Player player) {
            return Set.copyOf(
                    SkillTreeData.getInstance().getAvailableSkills(player, player.getPlayerClass(), true, true));
        }

        private void play(PlayerClass playerClass, Consumer<Player> work) {
            StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                final Player[] player = new Player[1];
                fight.act(() -> player[0] = fight.player("hero", playerClass, 1));
                fight.act(() -> work.accept(player[0]));
            }));
        }

        private static Skill skill(int id, int level) {
            return SkillData.getInstance().getSkill(id, level);
        }
    }

    /** Whoever returns to a village has left the rift; before, the next jump pulled it back in and its party held it. */
    @Nested
    class LeavingTheDimensionalRift {
        private static final byte RECRUITS = 1;
        private static final byte FIRST_ROOM = 1;
        private static final Location GIRAN = new Location(83_400, 147_943, -3_404);
        private static final int JUMP_SECONDS = 10;
        private static final String LEAVE_PARTY = "44";

        @Test
        void jump_shouldLeaveWhereItIs_whoHasLeft() {
            stage(3, (fight, members) -> {
                final Player gone = members.getFirst();
                teleport(fight, gone);

                jump(fight, members);

                fight.act(() -> {
                    assertThat(gone.isInsideRadius2D(GIRAN, 500))
                            .as("who has left")
                            .isTrue();
                    assertThat(members.get(1).isInsideRadius2D(GIRAN, 500)).isFalse();
                    assertThat(gone.getParty().isInDimensionalRift())
                            .as("the others go on")
                            .isTrue();
                });
            });
        }

        @Test
        void jump_shouldLeaveWhereItIs_whoIsStillOnItsWayToTheVillage() {
            stage(3, (fight, members) -> {
                final Player gone = members.getFirst();
                fight.act(() -> gone.teleToLocation(GIRAN));

                jump(fight, members);

                fight.act(() -> assertThat(gone.isInsideRadius2D(GIRAN, 500)).isTrue());
            });
        }

        @Test
        void jump_shouldTakeAlong_whoStillLoadsTheRoomBefore() {
            stage(3, (fight, members) -> {
                final Player slow = members.getLast();
                playAJump(fight);
                arrive(fight, members.subList(0, 2));

                jump(fight, members);

                fight.act(() -> {
                    final DimensionalRift rift = slow.getParty().getDimensionalRift();
                    assertThat(members)
                            .allMatch(member -> member.isInsideRadius2D(rift.getRoomCoord(rift.getCurrentRoom()), 300));
                });
            });
        }

        @Test
        void leaveParty_shouldBeAllowed_onlyToWhoHasLeftTheRift() {
            stage(4, (fight, members) -> {
                // Not the leader, with whom the party ends.
                teleport(fight, members.getLast());

                fight.send("member3", LEAVE_PARTY);
                fight.send("member1", LEAVE_PARTY);
                fight.play(Duration.ofSeconds(1));

                fight.act(() ->
                        assertThat(members).extracting(Player::isInParty).containsExactly(true, true, true, false));
            });
        }

        @Test
        void rift_shouldEnd_whenTooFewAreLeftInside() {
            stage(2, (fight, members) -> {
                teleport(fight, members.getFirst());

                fight.act(() -> {
                    final Player last = members.getLast();
                    assertThat(last.getParty().isInDimensionalRift()).isFalse();
                    assertThat(DimensionalRiftManager.getInstance()
                                    .checkIfInPeaceZone(last.getX(), last.getY(), last.getZ()))
                            .as("in the waiting room")
                            .isTrue();
                });
            });
        }

        private void stage(int count, BiConsumer<RecordedFight, List<Player>> scene) {
            final int shortest = GeneralConfig.RIFT_AUTO_JUMPS_TIME_MIN;
            final int longest = GeneralConfig.RIFT_AUTO_JUMPS_TIME_MAX;
            final int spawnDelay = GeneralConfig.RIFT_SPAWN_DELAY;
            StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 7, fight -> {
                final List<Player> members = new ArrayList<>();
                try {
                    GeneralConfig.RIFT_AUTO_JUMPS_TIME_MIN = JUMP_SECONDS;
                    GeneralConfig.RIFT_AUTO_JUMPS_TIME_MAX = JUMP_SECONDS;
                    GeneralConfig.RIFT_SPAWN_DELAY = (int) Duration.ofHours(1).toMillis();
                    fight.act(() -> {
                        for (int i = 0; i < count; i++) {
                            members.add(fight.player("member" + i, PlayerClass.WARRIOR, 1 + 40 * i));
                        }
                        final Party party = new Party(members.getFirst(), PartyDistributionType.FINDERS_KEEPERS);
                        members.getFirst().setParty(party);
                        members.stream().skip(1).forEach(member -> member.joinParty(party));
                        new DimensionalRift(party, RECRUITS, FIRST_ROOM);
                    });
                    arrive(fight, members);

                    scene.accept(fight, members);
                } finally {
                    fight.act(() -> members.stream()
                            .map(Player::getParty)
                            .filter(party -> party != null && party.isInDimensionalRift())
                            .findFirst()
                            .ifPresent(party -> party.getDimensionalRift().killRift()));
                    GeneralConfig.RIFT_AUTO_JUMPS_TIME_MIN = shortest;
                    GeneralConfig.RIFT_AUTO_JUMPS_TIME_MAX = longest;
                    GeneralConfig.RIFT_SPAWN_DELAY = spawnDelay;
                }
            }));
        }

        private static void teleport(RecordedFight fight, Player member) {
            fight.act(() -> member.teleToLocation(GIRAN));
            arrive(fight, List.of(member));
        }

        /** The room of a boss holds them half as long again. */
        private static void playAJump(RecordedFight fight) {
            fight.play(Duration.ofSeconds(JUMP_SECONDS + JUMP_SECONDS / 2 + 1));
        }

        private static void jump(RecordedFight fight, List<Player> members) {
            playAJump(fight);
            arrive(fight, members);
        }

        /** The client says so when it has loaded the place. */
        private static void arrive(RecordedFight fight, List<Player> members) {
            fight.act(() -> members.stream().filter(Player::isTeleporting).forEach(Player::onTeleported));
        }
    }

    /** The Beast Handler's Whip: its skills are the only way to tell a tamed beast something. */
    @Nested
    class WhipOfABeastHandler {
        private static final int WHIP = 15_473;
        private static final int GOLDEN_SPICE = 15_474;
        private static final int ALPINE_KOOKABURRA = 18_869;
        private static final int RELEASE = 8_362;
        private static final int USE_ABILITY = 8_364;
        private static final int RELEASE_ALL = 8_378;
        private static final int FERAL_MIGHT = 6_431;
        private static final int FERAL_SHIELD = 6_666;
        private static final String INCORRECT_TARGET = "6290000000";

        @Test
        void useAbility_shouldBlessTheOwnerWithEverySkillOfTheBeast() {
            stage((fight, hero) -> {
                order(fight, hero, USE_ABILITY, beastOf(fight, hero));
                fight.play(Duration.ofSeconds(8));

                fight.act(() -> assertThat(List.of(FERAL_MIGHT, FERAL_SHIELD)).allMatch(hero::isAffectedBySkill));
            });
        }

        @Test
        void release_shouldLeaveTheOtherBeasts() {
            stage((fight, hero) -> {
                final TamedBeast released = beastOf(fight, hero);
                final TamedBeast kept = beastOf(fight, hero);

                order(fight, hero, RELEASE, released);

                fight.act(() -> assertThat(hero.getTrainedBeasts()).containsExactly(kept));
            });
        }

        @Test
        void releaseAll_shouldLeaveNone() {
            stage((fight, hero) -> {
                beastOf(fight, hero);
                beastOf(fight, hero);

                order(fight, hero, RELEASE_ALL, hero);

                fight.act(() -> assertThat(hero.getTrainedBeasts()).isEmpty());
            });
        }

        @Test
        void order_shouldBeRefused_whenTheBeastIsSomebodyElses() {
            stage((fight, hero) -> {
                final TamedBeast beast = beastOf(fight, hero);
                final Player[] stranger = new Player[1];
                fight.act(() -> stranger[0] = fight.player("stranger", PlayerClass.WARRIOR, 40));
                fight.record();

                order(fight, stranger[0], RELEASE, beast);

                assertThat(fight.got("stranger", INCORRECT_TARGET)).isTrue();
                fight.act(() -> assertThat(hero.getTrainedBeasts()).containsExactly(beast));
            });
        }

        private void stage(BiConsumer<RecordedFight, Player> scene) {
            StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 7, fight -> {
                final Player[] hero = new Player[1];
                fight.act(() -> hero[0] = fight.player("hero", PlayerClass.WARRIOR, 1));
                try {
                    scene.accept(fight, hero[0]);
                } finally {
                    fight.act(() -> {
                        final Collection<TamedBeast> beasts = hero[0].getTrainedBeasts();
                        if (beasts != null) {
                            beasts.forEach(TamedBeast::deleteMe);
                        }
                    });
                }
            }));
        }

        private static TamedBeast beastOf(RecordedFight fight, Player owner) {
            final TamedBeast[] beast = new TamedBeast[1];
            fight.act(() -> {
                beast[0] = new TamedBeast(ALPINE_KOOKABURRA, owner, GOLDEN_SPICE, 30, 1, 0, true);
                beast[0].addBeastSkill(SkillData.getInstance().getSkill(FERAL_MIGHT, 1));
                beast[0].addBeastSkill(SkillData.getInstance().getSkill(FERAL_SHIELD, 1));
            });
            return beast[0];
        }

        private static void order(RecordedFight fight, Player player, int order, Creature target) {
            fight.act(() -> {
                fight.equip(player, WHIP);
                assertThat(player.getKnownSkill(order))
                        .as("the whip gives the order")
                        .isNotNull();
                player.setTarget(target);
                player.useMagic(player.getKnownSkill(order), false, false);
            });
            fight.play(Duration.ofSeconds(1));
        }
    }

    /** Nobody looks different for the sake of a border, so a click would go by the answer from before. */
    @Nested
    class BorderOfAZone {
        private static final int KAT = 14_111;

        private record Crossing(Consumer<Pair> before, Consumer<Pair> happens) {}

        private record Pair(Player hero, Player rival) {
            private List<Player> both() {
                return List.of(hero, rival);
            }
        }

        static Map<String, Crossing> crossings() {
            final Consumer<Pair> flag = pair -> PvpFlag.set(pair.rival, 1);
            final Map<String, Crossing> crossings = new LinkedHashMap<>();
            crossings.put("both into an arena", new Crossing(_ -> {}, pair -> cross(pair.both(), ZoneId.PVP, true)));
            crossings.put(
                    "one out of the arena",
                    new Crossing(
                            pair -> cross(pair.both(), ZoneId.PVP, true),
                            pair -> cross(List.of(pair.hero), ZoneId.PVP, false)));
            for (ZoneId peace : List.of(ZoneId.PEACE, ZoneId.NO_PVP)) {
                crossings.put(
                        "who has a flag into " + peace,
                        new Crossing(flag, pair -> cross(List.of(pair.rival), peace, true)));
                crossings.put(
                        "who sees one with a flag into " + peace,
                        new Crossing(flag, pair -> cross(List.of(pair.hero), peace, true)));
                crossings.put(
                        "who has a flag out of " + peace,
                        new Crossing(
                                flag.andThen(pair -> cross(List.of(pair.rival), peace, true)),
                                pair -> cross(List.of(pair.rival), peace, false)));
            }
            crossings.put(
                    "the arena becomes the zone of a siege around two of one clan",
                    new Crossing(
                            pair -> {
                                clanOf(pair);
                                cross(pair.both(), ZoneId.PVP, true);
                            },
                            pair -> cross(pair.both(), ZoneId.SIEGE, true)));
            return crossings;
        }

        static Stream<Arguments> names() {
            return crossings().keySet().stream().map(Arguments::of);
        }

        private static void cross(List<Player> players, ZoneId zone, boolean inside) {
            players.forEach(player -> player.setInsideZone(zone, inside));
        }

        private static void clanOf(Pair pair) {
            final Clan clan = new Clan(pair.hero.getObjectId(), EntityIds.next(), "Mates");
            clan.addClanMember(pair.hero, 0);
            clan.setLeader(clan.getClanMember(pair.hero.getObjectId()));
            clan.addClanMember(pair.rival, 0);
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("names")
        void clients_shouldKnowWhomAClickAttacks(String name) {
            final Crossing crossing = crossings().get(name);
            StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 7, fight -> {
                final Pair[] pair = new Pair[1];
                fight.act(() -> pair[0] = new Pair(
                        fight.player("hero", PlayerClass.WARRIOR, 1), fight.player("rival", PlayerClass.WARRIOR, 40)));
                fight.play(Duration.ofSeconds(1));
                fight.act(() -> crossing.before.accept(pair[0]));
                fight.play(Duration.ofSeconds(1));
                final List<Boolean> before = new ArrayList<>();
                fight.act(() -> {
                    // Whatever the scene has begun with, both know it now.
                    pair[0].both().forEach(RelationUpdates::tellChanged);
                    before.addAll(answers(pair[0]));
                });

                fight.act(() -> crossing.happens.accept(pair[0]));
                fight.play(Duration.ofSeconds(1));

                fight.act(() -> {
                    assertThat(answers(pair[0]))
                            .as("somebody may attack another one")
                            .isNotEqualTo(before);
                    assertThat(isKnown(pair[0].hero, pair[0].rival))
                            .as("to the hero")
                            .isTrue();
                    assertThat(isKnown(pair[0].rival, pair[0].hero))
                            .as("to the rival")
                            .isTrue();
                });
            }));
        }

        /** The summon stands where it stands: in peace it is safe, whatever a click on its master does. */
        @ParameterizedTest(name = "{0}")
        @EnumSource(names = {"PEACE", "NO_PVP"})
        void clients_shouldKnowWhetherAClickAttacksASummon_whenItCrossesAlone(ZoneId peace) {
            withASummon((fight, pair, summon) -> {
                fight.act(() -> summon.setInsideZone(peace, true));
                fight.play(Duration.ofSeconds(1));
                fight.act(() -> assertThatItIsKnown(pair.rival, summon, false));

                fight.act(() -> summon.setInsideZone(peace, false));
                fight.play(Duration.ofSeconds(1));
                fight.act(() -> assertThatItIsKnown(pair.rival, summon, true));
            });
        }

        @Test
        void clients_shouldKnowThatASummonIsSafe_whenItsMasterIsShownAnew() {
            withASummon((fight, pair, summon) -> {
                fight.act(() -> summon.setInsideZone(ZoneId.PEACE, true));
                fight.play(Duration.ofSeconds(1));

                fight.act(() -> Karma.set(pair.hero, 1_000));
                fight.play(Duration.ofSeconds(1));

                fight.act(() -> {
                    assertThat(isKnown(pair.rival, pair.hero)).as("the master").isTrue();
                    assertThatItIsKnown(pair.rival, summon, false);
                });
            });
        }

        private interface SceneWithASummon {
            void play(RecordedFight fight, Pair pair, Servitor summon);
        }

        private void withASummon(SceneWithASummon scene) {
            StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 7, fight -> {
                final Pair[] pair = new Pair[1];
                final Servitor[] summon = new Servitor[1];
                fight.act(() -> {
                    pair[0] = new Pair(
                            fight.player("hero", PlayerClass.WARRIOR, 1),
                            fight.player("rival", PlayerClass.WARRIOR, 40));
                    summon[0] = new Servitor(NpcData.getInstance().getTemplate(KAT), pair[0].hero);
                    summon[0].setLifeTime((int) Duration.ofHours(1).toMillis());
                    Health.fillHpMp(summon[0]);
                    pair[0].hero.setPet(summon[0]);
                    fight.place("kat", summon[0], 20);
                    PvpFlag.set(pair[0].hero, 1);
                });
                fight.play(Duration.ofSeconds(1));
                fight.act(() -> assertThatItIsKnown(pair[0].rival, summon[0], true));

                scene.play(fight, pair[0], summon[0]);
            }));
        }

        private static void assertThatItIsKnown(Player viewer, Servitor summon, boolean attackable) {
            assertThat(Hostility.attacksOnClick(viewer, summon))
                    .as("a click attacks the summon")
                    .isEqualTo(attackable);
            assertThat(isKnown(viewer, summon)).as("the client knows").isTrue();
        }

        private static List<Boolean> answers(Pair pair) {
            return List.of(
                    Hostility.attacksOnClick(pair.hero, pair.rival), Hostility.attacksOnClick(pair.rival, pair.hero));
        }

        private static boolean isKnown(Player viewer, Playable shown) {
            return !viewer.clientView()
                    .learnRelation(
                            shown, Relations.of(shown.controller(), viewer), Hostility.attacksOnClick(viewer, shown));
        }
    }

    /** Whom a leader brings by the data comes back by the data, on a started server with its real files. */
    @Nested
    @Order(3)
    class MinionBornAgain {
        private static final int PASSAGEWAY_CAPTAIN = 22_370;
        private static final int PASSAGEWAY_GUARD = 22_371;
        private static final Duration GUARD_RETURNS = Duration.ofMinutes(2);
        /** Far from the recorded fights, which see every monster around them. */
        private static final Location PLACE = new Location(-172_000, 40_000, 0);

        @ParameterizedTest(name = "{0}")
        @CsvSource({
            "a raid with the usual six minutes, 25001, 25002, 360",
            "a raid with a time of its own, 29040, 29041, 30",
            "an ordinary leader, 22370, 22371, 120",
            "sooner than the body of the former is gone, 22163, 22165, 1",
            "another time by the setting, 22423, 22424, 30"
        })
        void minion_shouldComeBackOnce_afterItsTime(String what, int leaderId, int minionId, int seconds) {
            withTheLeader(leaderId, (fight, leader) -> {
                final long all = ask(fight, () -> standing(leader, minionId));
                fight.act(() -> fell(leader, minionId));
                fight.play(Duration.ofSeconds(seconds).minusMillis(500));
                fight.require("not before its time", () -> standing(leader, minionId) == (all - 1));
                fight.play(Duration.ofSeconds(1));
                fight.require("then it is back", () -> standing(leader, minionId) == all);
                fight.require(
                        "and its leader knows of no other",
                        () -> leader.getMinionList().getSpawnedMinions().stream()
                                .noneMatch(Monster::isDead));
                fight.play(Duration.ofSeconds(seconds).multipliedBy(2).plusSeconds(10));
                fight.require("once", () -> standing(leader, minionId) == all);
            });
        }

        @Test
        void minion_shouldNeverComeBack_whenTheDataSayNothing() {
            final int watchman = 22_320;
            final int slave = 22_322;
            withTheLeader(watchman, (fight, leader) -> {
                fight.act(() -> fell(leader, slave));
                fight.play(Duration.ofMinutes(30));
                fight.require("its place stays empty", () -> standing(leader, slave) == 0);
            });
        }

        @Test
        void leader_shouldHaveNoMoreMinionsThanTheDataSay_whenItReturnsBeforeAFallenOne() {
            withTheLeader(PASSAGEWAY_CAPTAIN, (fight, leader) -> {
                fight.act(() -> {
                    letItReturn(leader, 30);
                    fell(leader, PASSAGEWAY_GUARD);
                    leader.doDie(null);
                });
                fight.play(Duration.ofMinutes(1));
                fight.require(
                        "it returns with four", () -> !leader.isDead() && (standing(leader, PASSAGEWAY_GUARD) == 4));
                fight.play(GUARD_RETURNS);
                fight.require("and no fifth follows", () -> standing(leader, PASSAGEWAY_GUARD) == 4);
            });
        }

        /** The slaves of a watchman run away when it is slain, and leave the world alive. */
        @Test
        void leader_shouldReturnWithItsMinions_whenTheFormerHaveLeftAlive() {
            final int watchman = 22_320;
            final int slave = 22_322;
            withTheLeader(watchman, (fight, leader) -> {
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.WARLORD, 80, 0);
                    letItReturn(leader, 60);
                    leader.reduceCurrentHp(leader.getMaxHp() + 1, hero, null);
                });
                fight.play(Duration.ofSeconds(30));
                fight.require("they are free", () -> standing(leader, slave) == 0);
                fight.play(Duration.ofMinutes(1));
                fight.require("the next one has its own", () -> !leader.isDead() && (standing(leader, slave) == 1));
            });
        }

        @Test
        void minion_shouldNotBeReplaced_whenItIsRaised() {
            withTheLeader(PASSAGEWAY_CAPTAIN, (fight, leader) -> {
                final Monster fallen = ask(fight, () -> {
                    final Monster minion =
                            minions(leader, PASSAGEWAY_GUARD).findFirst().orElseThrow();
                    minion.doDie(null);
                    return minion;
                });
                fight.play(Duration.ofSeconds(3));
                fight.act(() -> {
                    DecayTaskManager.getInstance().cancel(fallen);
                    fallen.doRevive();
                });
                fight.require("the leader has it again", () -> standing(leader, PASSAGEWAY_GUARD) == 4);
                fight.play(GUARD_RETURNS);
                fight.require("and nobody in its place", () -> standing(leader, PASSAGEWAY_GUARD) == 4);
                fight.act(() -> fallen.doDie(null));
                fight.play(GUARD_RETURNS.plusSeconds(1));
                fight.require("it falls again, and one comes back", () -> standing(leader, PASSAGEWAY_GUARD) == 4);
            });
        }

        /** The data say six minutes for her guards, her script knows better. */
        @Test
        void royalGuard_shouldComeBackAfterTheTimeOfTheScript() {
            final int queenAnt = 29_001;
            final int royalGuard = 29_005;
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    World.getVisibleObjects().stream()
                            .filter(object -> object.getId() == queenAnt)
                            .toList()
                            .forEach(queen -> ((Monster) queen).deleteMe());
                    callTheBoss("QueenAnt", "queen_unlock");
                });
                final Monster queen = ask(fight, () -> World.getNpc(queenAnt).asMonster());
                final long all = ask(fight, () -> standing(queen, royalGuard));
                fight.act(() -> fell(queen, royalGuard));
                fight.play(Duration.ofSeconds(279));
                fight.require("not before 280 seconds", () -> standing(queen, royalGuard) == (all - 1));
                fight.play(Duration.ofSeconds(42));
                fight.require("within 320", () -> standing(queen, royalGuard) == all);
                fight.play(Duration.ofMinutes(2));
                fight.require("and once", () -> standing(queen, royalGuard) == all);
            }));
        }

        @Test
        void minion_shouldNotComeBack_toADeadLeader() {
            withTheLeader(PASSAGEWAY_CAPTAIN, (fight, leader) -> {
                fight.act(() -> {
                    fell(leader, PASSAGEWAY_GUARD);
                    leader.doDie(null);
                    fell(leader, PASSAGEWAY_GUARD);
                });
                fight.play(GUARD_RETURNS.plusSeconds(5));
                fight.require("two are left of four", () -> standing(leader, PASSAGEWAY_GUARD) == 2);
            });
        }

        @Test
        void minion_shouldNotComeBack_afterTheInstanceIsClosed() {
            final int[] instance = new int[1];
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    instance[0] = InstanceManager.getInstance()
                            .createDynamicInstance(0)
                            .getId();
                    final Monster leader = Quest.addSpawn(
                                    PASSAGEWAY_CAPTAIN,
                                    PLACE.getX(),
                                    PLACE.getY(),
                                    PLACE.getZ(),
                                    0,
                                    false,
                                    0,
                                    false,
                                    instance[0])
                            .asMonster();
                    fell(leader, PASSAGEWAY_GUARD);
                    InstanceManager.getInstance().destroyInstance(instance[0]);
                });
                fight.play(GUARD_RETURNS.plusSeconds(5));
                fight.require(
                        "nobody stands where the instance was",
                        () -> World.getVisibleObjects().stream()
                                .filter(object -> object.getId() == PASSAGEWAY_GUARD)
                                .noneMatch(guard -> (guard.getInstanceId() == instance[0])
                                        || ((Npc) guard).isInsideRadius2D(PLACE, 1_000)));
            }));
        }

        /** It goes for whom its leader hates most, and is not paid for the blows its leader took. */
        @Test
        void minion_shouldTakeTheHateOfItsLeader_withoutTheDamage() {
            final int highPriest = 22_163;
            final int layperson = 22_165;
            withTheLeader(highPriest, (fight, leader) -> {
                fight.act(() -> {
                    final Monster hitter = fight.monster("hitter", 40);
                    final Monster taunter = fight.monster("taunter", 80);
                    List.of(leader, hitter, taunter).forEach(monster -> monster.disableCoreAI(true));
                    List.of(hitter, taunter).forEach(monster -> monster.teleToLocation(PLACE, 0, 0));
                    fell(leader, layperson);
                    leader.addDamageHate(hitter, 900, 10);
                    leader.addDamageHate(taunter, 1, 50);
                });
                final Set<Monster> former =
                        ask(fight, () -> Set.copyOf(minions(leader, layperson).toList()));
                fight.play(Duration.ofMillis(1_100));
                fight.act(() -> {
                    final Monster minion = minions(leader, layperson)
                            .filter(each -> !former.contains(each))
                            .findFirst()
                            .orElseThrow();
                    final Creature hitter = fight.creature("hitter");
                    final Creature taunter = fight.creature("taunter");
                    assertThat(List.of(
                                    minion.getAggroInfo(hitter).getHate(),
                                    minion.getAggroInfo(taunter).getHate()))
                            .containsExactly(10L, 50L);
                    assertThat(List.of(
                                    minion.getAggroInfo(hitter).getDamage(),
                                    minion.getAggroInfo(taunter).getDamage()))
                            .containsOnly(0L);
                    assertThat(minion.getMostHated()).isSameAs(taunter);
                });
            });
        }

        private void withTheLeader(int leaderId, BiConsumer<RecordedFight, Monster> life) {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final Monster leader = ask(
                        fight, () -> Quest.addSpawn(leaderId, PLACE, false, 0).asMonster());
                try {
                    life.accept(fight, leader);
                } finally {
                    fight.act(() -> {
                        leader.getSpawn().stopRespawn();
                        leader.deleteMe();
                    });
                    // Until the bodies are gone.
                    fight.play(Duration.ofSeconds(10));
                }
            }));
        }

        private static <T> T ask(RecordedFight fight, Supplier<T> question) {
            final List<T> answer = new ArrayList<>(1);
            fight.act(() -> answer.add(question.get()));
            return answer.getFirst();
        }

        private static void letItReturn(Monster leader, int seconds) {
            leader.getSpawn().setAmount(1);
            leader.getSpawn().setRespawnDelay(seconds);
            leader.getSpawn().startRespawn();
        }

        private static void fell(Monster leader, int minionId) {
            minions(leader, minionId).findFirst().orElseThrow().doDie(null);
        }

        private static long standing(Monster leader, int minionId) {
            return minions(leader, minionId).count();
        }

        private static Stream<Monster> minions(Monster leader, int minionId) {
            return leader.getMinionList().getSpawnedMinions().stream()
                    .filter(minion -> minion.isSpawned() && !minion.isDead() && (minion.getId() == minionId));
        }
    }

    /** What a saga has called into the world is gone with the server or with its player, and is called again. */
    @Nested
    @Order(3)
    class SagaOfThePhoenixKnight {
        private static final String NAME = "Q00070_SagaOfThePhoenixKnight";
        private static final int FIRST_ENEMY = 27_286;
        private static final int ARCHON = 27_219;
        private static final int LAST_ENEMY = 27_278;
        private static final int THIRD_TABLET = 31_650;

        @ParameterizedTest(name = "{0} at step {1}")
        @CsvSource({"7-1, 8, 31650, 27286", "10-1, 17, 31657, 27278"})
        void enemy_shouldBeCalledOnce_whileItIsThere(String event, int step, int tablet, int enemy) {
            play(hero -> {
                begin(hero, step);

                click(hero, tablet, event);
                click(hero, tablet, event);

                assertThat(World.getNpc(enemy)).isNotNull();
                World.getNpc(enemy).deleteMe();
                assertThat(World.getNpc(enemy)).as("a second one").isNull();
            });
        }

        @Test
        void enemy_shouldGoWithItsPlayer_andBeCalledAgainByIt() {
            StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 70, fight -> {
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.PALADIN, 1);
                    begin(hero, 8);
                    click(hero, THIRD_TABLET, "7-1");
                    assertThat(World.getNpc(FIRST_ENEMY)).isNotNull();
                });
                fight.act(() -> leave(fight.creature("hero")));
                fight.play(Duration.ofSeconds(2));
                fight.act(() -> {
                    final Npc left = World.getNpc(FIRST_ENEMY);
                    clear();
                    final Player back = fight.player("back", PlayerClass.PALADIN, 1);
                    begin(back, 8);

                    assertThat(left).as("who stays after the player").isNull();
                    click(back, THIRD_TABLET, "7-1");
                    assertThat(World.getNpc(FIRST_ENEMY)).isNotNull();
                });
                fight.act(() -> leave(fight.creature("back")));
                fight.play(Duration.ofSeconds(1));
                fight.act(SagaOfThePhoenixKnight::clear);
            }));
        }

        private void play(Consumer<Player> work) {
            StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 70, fight -> {
                try {
                    fight.act(() -> work.accept(fight.player("hero", PlayerClass.PALADIN, 1)));
                } finally {
                    fight.act(() -> leave(fight.creature("hero")));
                    fight.play(Duration.ofSeconds(1));
                    fight.act(SagaOfThePhoenixKnight::clear);
                }
            }));
        }

        private static void begin(Player player, int step) {
            final QuestState state = ScriptManager.getInstance().getScript(NAME).newQuestState(player);
            state.setState(State.STARTED);
            state.setCond(step);
            // As the entry to the world does.
            Lives.begin(player);
        }

        private void click(Player player, int tablet, String event) {
            final Npc npc = Quest.addSpawn(tablet, player);
            context.getBean(Scripts.class).click(NAME, event, player, npc);
            npc.deleteMe();
        }

        private static void leave(Player player) {
            player.leaveWorld();
        }

        /** Else a failed scene would leave them to the others. */
        private static void clear() {
            for (int template : new int[] {FIRST_ENEMY, ARCHON, LAST_ENEMY}) {
                for (Npc npc = World.getNpc(template); npc != null; npc = World.getNpc(template)) {
                    npc.deleteMe();
                }
            }
        }
    }

    /** What listens to a death comes to its end also when the killer dies in the same pass. */
    @Nested
    @Order(3)
    class Deaths {
        private static final int LONG_SWORD = 2;
        private static final int DEATH_PENALTY = 5_076;

        @Test
        void doDie_shouldReelTheLinesIn_whenTwoFishingPlayersKillEachOther() {
            killEachOther(
                    (first, second) -> List.of(first, second).forEach(player -> {
                        final Item lure =
                                player.getInventory().addItem(ItemProcessType.REWARD, GREEN_LURE, 1, player, null);
                        Angling.cast(player, lure, new Location(200, 1, 0), false);
                        assertThat(Angling.isFishing(player)).isTrue();
                    }),
                    (first, second) -> assertThat(List.of(first, second))
                            .noneMatch(Angling::isFishing)
                            .noneMatch(Creature::isImmobilized));
        }

        @Test
        void doDie_shouldGivePointsAndRespawn_whenTwoPlayersOfKrateisCubeKillEachOther() {
            final KrateiArena arena = mock(KrateiArena.class);

            killEachOther(
                    (first, second) -> {
                        KrateiCube.enter(first, arena);
                        KrateiCube.enter(second, arena);
                    },
                    (first, second) -> {
                        verify(arena).setRespawnTask(first);
                        verify(arena).setRespawnTask(second);
                        verify(arena).addPoints(first, true);
                        verify(arena).addPoints(second, true);
                    });
        }

        @Test
        void doDie_shouldTellBothTeams_whenTwoPlayersOfTheUndergroundColiseumKillEachOther() {
            final UCTeam teamOfTheFirst = mock(UCTeam.class);
            final UCTeam teamOfTheSecond = mock(UCTeam.class);

            killEachOther(
                    (first, second) -> {
                        first.setParty(partyOf(teamOfTheFirst));
                        second.setParty(partyOf(teamOfTheSecond));
                    },
                    (first, second) -> {
                        verify(teamOfTheFirst).onKill(first, second);
                        verify(teamOfTheSecond).onKill(second, first);
                        first.setParty(null);
                        second.setParty(null);
                    });
        }

        @Test
        void doDie_shouldAnnounceTheDeathOnceAndWithTheEffectsStillOn_whenAPlayerIsKilledTwice() {
            final List<Boolean> hadTheBuff = new ArrayList<>();
            final ApplicationListener<PayloadApplicationEvent<CreatureDied>> listener = new ApplicationListener<>() {
                @Override
                public void onApplicationEvent(PayloadApplicationEvent<CreatureDied> event) {
                    final Creature dead = event.getPayload().creature();
                    hadTheBuff.add(dead.isDead() && dead.isAffectedBySkill(WIND_WALK));
                }
            };
            context.addApplicationListener(listener);
            try {
                killEachOther(
                        (first, second) ->
                                SkillData.getInstance().getSkill(WIND_WALK, 1).applyEffects(first, first),
                        (first, second) -> {
                            first.doDie(second);
                            assertThat(first.isAffectedBySkill(WIND_WALK)).isFalse();
                        });
            } finally {
                context.removeApplicationListener(listener);
            }

            assertThat(hadTheBuff).containsExactly(true, false);
        }

        @Test
        void onTeleported_shouldRaiseThePlayer_whenItWasResurrectedOnTheWay() {
            moveTheDead(player -> {
                player.doRevive();
                assertThat(player.isDead()).isTrue();

                player.onTeleported();
                assertThat(player.isDead()).isFalse();
            });
        }

        @Test
        void onTeleported_shouldShowTheWindowOfTheDeathAgain_whenThePlayerIsStillDead() {
            assertThat(moveTheDead(Player::onTeleported)).anyMatch(line -> line.contains("moved gets 00<moved>01"));
        }

        @Test
        void doDie_shouldForgetTheExperienceOfAnEarlierDeath_whenNobodyKilledThePlayer() {
            StatCalculation.onLoop(() -> RecordedFight.stage(
                    context,
                    StatScenario::player,
                    1,
                    fight -> fight.act(() -> {
                        final Player player = fight.player("dead", PlayerClass.WARRIOR, 1);
                        LostExp.load(player, player.getExp() + 1_000);

                        player.doDie(null);

                        assertThat(LostExp.of(player)).isZero();
                    })));
        }

        @Test
        void doRevive_shouldGiveBackTheExperience_toWhoeverRefusesThatOfKills() {
            StatCalculation.onLoop(() -> RecordedFight.stage(
                    context,
                    StatScenario::player,
                    1,
                    fight -> fight.act(() -> {
                        final Player player = fight.player("dead", PlayerClass.WARRIOR, 1);
                        final long before = player.getExp();
                        final long sp = player.getSp();
                        ExperienceSwitch.turnOff(player);

                        player.addExpAndSp(1_000, 10);
                        assertThat(List.of(player.getExp(), player.getSp())).containsExactly(before, sp + 10);

                        player.doDie(null);
                        LostExp.load(player, before + 1_000);
                        player.doRevive(100);
                        assertThat(player.getExp()).isEqualTo(before + 1_000);
                    })));
        }

        /** Souls are counted from what is earned, and who refuses experience refuses that and nothing else. */
        @Test
        void experience_shouldBeEarnedByKillsAndRewards_notByGmsAndResurrections() {
            final Map<String, Consumer<Player>> ways = new LinkedHashMap<>();
            ways.put("a kill or a contest", player -> player.addExpAndSp(1_000, 0, true));
            ways.put("a quest", player -> Quest.addExpAndSp(player, 1_000, 0));
            ways.put("a GM adds experience", player -> command(player, "admin_add_exp_sp 1000 0"));
            ways.put("a GM sets the level", player -> command(player, "admin_set_level " + (player.getLevel() + 1)));
            ways.put("a resurrection", player -> {
                LostExp.load(player, player.getExp() + 1_000);
                LostExp.giveBack(player, 100);
            });
            final List<String> earned = new ArrayList<>();
            final List<String> refused = new ArrayList<>();

            StatCalculation.onLoop(() -> RecordedFight.stage(
                    context,
                    StatScenario::player,
                    1,
                    fight -> fight.act(() -> {
                        final Player player = fight.player("hunter", PlayerClass.WARRIOR, 1);
                        ExperienceSwitch.turnOff(player);
                        ways.forEach((way, give) -> {
                            final AbstractEventListener listener = new ConsumerEventListener(
                                    player,
                                    EventType.ON_PLAYER_EXP_EARNED,
                                    (OnPlayerExpEarned event) -> earned.add(way),
                                    this);
                            player.addListener(listener);
                            final long before = player.getExp();
                            give.accept(player);
                            player.removeListener(listener);
                            if (player.getExp() == before) {
                                refused.add(way);
                            }
                        });
                    })));

            assertThat(earned).containsExactly("a kill or a contest", "a quest");
            assertThat(refused).isEqualTo(earned);
        }

        /** The target of the command is the GM itself. */
        private static void command(Player player, String command) {
            player.setTarget(player);
            AdminCommandHandler.getInstance()
                    .getHandler(command.substring(0, command.indexOf(' ')))
                    .onCommand(command, player);
        }

        @ParameterizedTest
        @ValueSource(booleans = {true, false})
        void soulEating_shouldTakeASoulForEveryKill_whetherTheExperienceIsRefusedOrNot(boolean refused) {
            final int souls = StatCalculation.onLoop(() -> {
                final AtomicInteger held = new AtomicInteger();
                RecordedFight.stage(
                        context,
                        StatScenario::player,
                        1,
                        fight -> fight.act(() -> {
                            final Player player = fight.player("hunter", PlayerClass.TROOPER, 1);
                            Skills.add(
                                    player,
                                    SkillSource.LEARNED,
                                    SkillData.getInstance().getSkill(467, 1));
                            if (refused) {
                                ExperienceSwitch.turnOff(player);
                            }
                            player.addExpAndSp(1_000, 0, true);
                            player.addExpAndSp(1_000, 0, true);
                            held.set(Souls.of(player));
                        }));
                return held.get();
            });

            assertThat(souls).isEqualTo(2);
        }

        /** The penalty of the death would take it. */
        @Test
        void doDie_shouldFirstGiveWhatAnEarlierKillHasBrought() {
            final List<Boolean> deadWhenPaid = new ArrayList<>();
            StatCalculation.onLoop(() -> RecordedFight.stage(
                    context,
                    StatScenario::player,
                    1,
                    fight -> fight.act(() -> {
                        final Player player = fight.player("dead", PlayerClass.WARRIOR, 1);
                        final AtomicLong nanos = new AtomicLong();
                        final MassWork previous = MassWork.swap(new MassWork(() -> nanos.addAndGet(1_000_000_000)));
                        try {
                            MassWork.run(MassWork.Kind.LOOT, () -> {});
                            MassWork.run(MassWork.Kind.LOOT, player, () -> deadWhenPaid.add(player.isDead()));

                            player.doDie(null);
                        } finally {
                            MassWork.swap(previous);
                        }
                    })));

            assertThat(deadWhenPaid).containsExactly(false);
        }

        /** What falls and the penalty are reckoned from the karma the player had, so the karma goes last. */
        @Test
        void doDie_shouldTakeItsStepsInTheirOrder() {
            final List<String> steps = new ArrayList<>();
            final Player[] dying = new Player[1];
            final ApplicationListener<PayloadApplicationEvent<CreatureDied>> marked = new ApplicationListener<>() {
                @Override
                public void onApplicationEvent(PayloadApplicationEvent<CreatureDied> event) {
                    if (event.getPayload().creature() == dying[0]) {
                        steps.add("marked dead: " + costsOf(dying[0]));
                    }
                }
            };
            context.addApplicationListener(marked);
            try {
                StatCalculation.onLoop(() -> RecordedFight.stage(
                        context,
                        StatScenario::player,
                        1,
                        fight -> KarmaDeath.sure(() -> fight.act(() -> {
                            final Player dead = fight.player("dead", PlayerClass.WARRIOR, 1);
                            final Player killer = fight.player("killer", PlayerClass.WARRIOR, 20);
                            dying[0] = dead;
                            KarmaDeath.prepare(dead);
                            fight.give(dead, LONG_SWORD, 1);
                            SkillData.getInstance().getSkill(WIND_WALK, 1).applyEffects(dead, dead);
                            dead.addListener(new ConsumerEventListener(
                                    dead,
                                    EventType.ON_CREATURE_DEATH,
                                    (OnCreatureDeath _) -> steps.add("scripts: " + costsOf(dead)),
                                    this));
                            final AtomicLong nanos = new AtomicLong();
                            final MassWork previous = MassWork.swap(new MassWork(() -> nanos.addAndGet(1_000_000_000)));
                            try {
                                MassWork.run(MassWork.Kind.LOOT, () -> {});
                                MassWork.run(
                                        MassWork.Kind.LOOT,
                                        dead,
                                        () -> steps.add("what was due to it: " + costsOf(dead)));

                                dead.doDie(killer);
                            } finally {
                                MassWork.swap(previous);
                            }
                            steps.add("over: " + costsOf(dead));
                        }))));
            } finally {
                context.removeApplicationListener(marked);
            }

            assertThat(steps)
                    .containsExactly(
                            "what was due to it: alive, buff on, sword held, experience whole, karma 150, penalty 0",
                            "scripts: alive, buff on, sword held, experience whole, karma 150, penalty 0",
                            "marked dead: dead, buff on, sword held, experience whole, karma 150, penalty 0",
                            "over: dead, buff off, sword lost, experience less, karma 0, penalty 1");
        }

        /** A clan without reputation has none to give to the other, but the loser still pays. */
        @ParameterizedTest(name = "at war {0}, reputation of the loser {1}: given {2}, taken {3}")
        @CsvSource({"true, 100, true, true", "true, 0, false, true", "false, 100, false, false"})
        void doDie_shouldCostTheClanReputation_whenItIsAtWarWithThatOfTheKiller(
                boolean atWar, int reputation, boolean given, boolean taken) {
            StatCalculation.onLoop(() -> RecordedFight.stage(
                    context,
                    StatScenario::player,
                    1,
                    fight -> fight.act(() -> {
                        final Player dead = fight.player("dead", PlayerClass.WARRIOR, 1);
                        final Player killer = fight.player("killer", PlayerClass.WARRIOR, 20);
                        final Clan loser = clanOf(dead, 1_001, reputation);
                        final Clan winner = clanOf(killer, 1_002, 100);
                        when(loser.isAtWarWith(1_002)).thenReturn(atWar);
                        when(winner.isAtWarWith(1_001)).thenReturn(atWar);
                        final UUID idOfTheLoser =
                                joinsItsSave(doAnswer -> doAnswer.when(loser).takeReputationScore(anyInt()));
                        final UUID idOfTheWinner =
                                joinsItsSave(doAnswer -> doAnswer.when(winner).addReputationScore(anyInt()));
                        try {
                            dead.doDie(killer);
                        } finally {
                            dead.setClan(null);
                            killer.setClan(null);
                            // Out of a clan that is only a mock, so nobody else says it.
                            RelationUpdates.changedBothWays(dead);
                            RelationUpdates.changedBothWays(killer);
                        }

                        verify(winner, times(given ? 1 : 0))
                                .addReputationScore(FeatureConfig.REPUTATION_SCORE_PER_KILL);
                        verify(loser, times(taken ? 1 : 0))
                                .takeReputationScore(FeatureConfig.REPUTATION_SCORE_PER_KILL);
                        // The players keep saves of their own, or a siege would tie everybody in it together.
                        assertThat(Stream.of(
                                                idOfTheLoser,
                                                idOfTheWinner,
                                                dead.getCharacterId(),
                                                killer.getCharacterId())
                                        .filter(WorldPartition.writeBehind()::isLinked))
                                .isEqualTo(given && taken ? List.of(idOfTheLoser, idOfTheWinner) : List.of());
                    })));
        }

        /** As a clan does with each change of its reputation. */
        private static UUID joinsItsSave(Consumer<Stubber> change) {
            final UUID id = EntityIds.next();
            change.accept(doAnswer(_ -> {
                WorldPartition.writeBehind().join(id);
                return null;
            }));
            return id;
        }

        private static Clan clanOf(Player member, int handle, int reputation) {
            final Clan clan = mock(Clan.class);
            when(clan.getId()).thenReturn(handle);
            when(clan.getName()).thenReturn("Clan" + handle);
            when(clan.isMember(member.getObjectId())).thenReturn(true);
            when(clan.getReputationScore()).thenReturn(reputation);
            member.setClan(clan);
            return clan;
        }

        private static String costsOf(Player player) {
            return "%s, buff %s, sword %s, experience %s, karma %d, penalty %d"
                    .formatted(
                            player.isDead() ? "dead" : "alive",
                            player.isAffectedBySkill(WIND_WALK) ? "on" : "off",
                            player.getInventory().getItemByItemId(LONG_SWORD) == null ? "lost" : "held",
                            player.getExp() == KarmaDeath.expBefore(player) ? "whole" : "less",
                            Karma.of(player),
                            player.getSkillLevel(DEATH_PENALTY));
        }

        /** Returns what the client gets from the arrival on. */
        private List<String> moveTheDead(Consumer<Player> onTheWay) {
            return StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                fight.act(() -> {
                    final Player player = fight.player("moved", PlayerClass.WARRIOR, 1);
                    player.doDie(null);
                    player.teleToLocation(200, 1, 0);
                });
                fight.record();
                fight.act(() -> onTheWay.accept(fight.creature("moved")));
            }));
        }

        private static Party partyOf(UCTeam team) {
            final Party party = mock(Party.class);
            when(party.getUCState()).thenReturn(team);
            return party;
        }

        private void killEachOther(BiConsumer<Player, Player> before, BiConsumer<Player, Player> after) {
            StatCalculation.onLoop(() -> RecordedFight.stage(
                    context,
                    StatScenario::player,
                    1,
                    fight -> fight.act(() -> {
                        final Player first = fight.player("first", PlayerClass.WARRIOR, 1);
                        final Player second = fight.player("second", PlayerClass.WARRIOR, 20);
                        before.accept(first, second);
                        first.doDie(second);
                        second.doDie(first);
                        assertThat(List.of(first, second)).allMatch(Creature::isDead);
                        after.accept(first, second);
                    })));
        }
    }

    /** The points of a kill are those of the datapack. */
    @Nested
    @Order(3)
    class RaidPoints {
        private static final int GREYCLAW_KUTUS = 25_001;
        private static final Pattern NPC = Pattern.compile("<npc id=\"(\\d+)\".*?</npc>", Pattern.DOTALL);
        private static final Pattern POINTS = Pattern.compile("<acquire [^>]*raidPoints=\"(\\d+)");

        @Test
        void everyBoss_shouldGiveTheNumberOfItsData_andNothingWithoutOne() throws IOException {
            final Map<Integer, Integer> data = pointsOfTheDatapack();
            final List<NpcTemplate> bosses = NpcData.getInstance().getAllNpcOfClassType("RaidBoss", "GrandBoss");
            final Map<Integer, Integer> expected = bosses.stream()
                    .map(NpcTemplate::getId)
                    .filter(data::containsKey)
                    .collect(Collectors.toMap(Function.identity(), data::get));
            assertThat(expected).isNotEmpty().hasSizeLessThan(bosses.size());

            final Map<Integer, Integer> given = new HashMap<>();
            kill(
                    bosses,
                    fight -> List.of(fight.player("killer", PlayerClass.WARRIOR, 1)),
                    (_, points) -> given.putAll(points));

            assertThat(given).isEqualTo(expected);
        }

        @Test
        void everyMemberOfTheParty_shouldGetTheWholeNumber() throws IOException {
            final int whole = pointsOfTheDatapack().get(GREYCLAW_KUTUS);

            final Map<String, Map<Integer, Integer>> given = new HashMap<>();
            kill(
                    List.of(NpcData.getInstance().getTemplate(GREYCLAW_KUTUS)),
                    fight -> {
                        final Player killer = fight.player("killer", PlayerClass.WARRIOR, 1);
                        final Player member = fight.player("member", PlayerClass.MAGE, 20);
                        final Party party = new Party(killer, PartyDistributionType.FINDERS_KEEPERS);
                        killer.setParty(party);
                        member.joinParty(party);
                        return List.of(killer, member);
                    },
                    (player, points) -> given.put(player.getName(), points));

            assertThat(given)
                    .isEqualTo(
                            Map.of("killer", Map.of(GREYCLAW_KUTUS, whole), "member", Map.of(GREYCLAW_KUTUS, whole)));
        }

        /** The first of the players kills; the scripts and the respawn of the bosses hear nothing of it. */
        private void kill(
                List<NpcTemplate> bosses,
                Function<RecordedFight, List<Player>> players,
                BiConsumer<Player, Map<Integer, Integer>> points) {
            StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                try (MockedStatic<EventDispatcher> _ = mockStatic(EventDispatcher.class, RETURNS_MOCKS);
                        MockedStatic<RaidBossSpawnManager> _ = mockStatic(RaidBossSpawnManager.class, RETURNS_MOCKS)) {
                    fight.act(() -> {
                        final List<Player> party = players.apply(fight);
                        final RaidBossPointsManager manager = RaidBossPointsManager.getInstance();
                        try {
                            for (NpcTemplate template : bosses) {
                                final Monster boss =
                                        template.isType("RaidBoss") ? new RaidBoss(template) : new GrandBoss(template);
                                fight.place("boss " + template.getId(), boss, 40)
                                        .doDie(party.getFirst());
                            }
                            party.forEach(player -> points.accept(player, manager.getList(player)));
                        } finally {
                            // They are in no database, so their points must not be saved.
                            party.forEach(
                                    player -> manager.forgetCharacter(player.getObjectId(), player.getCharacterId()));
                        }
                    });
                }
            }));
        }

        private static Map<Integer, Integer> pointsOfTheDatapack() throws IOException {
            final Map<Integer, Integer> points = new HashMap<>();
            try (Stream<Path> files =
                    Files.walk(ServerConfig.DATAPACK_ROOT.toPath().resolve("data/stats/npcs"))) {
                for (Path file :
                        files.filter(path -> path.toString().endsWith(".xml")).toList()) {
                    NPC.matcher(Files.readString(file))
                            .results()
                            .forEach(npc -> POINTS.matcher(npc.group())
                                    .results()
                                    .forEach(number -> points.put(
                                            Integer.valueOf(npc.group(1)), Integer.valueOf(number.group(1)))));
                }
            }
            return points;
        }
    }

    /** Every event that changes what players are to each other; the scene itself ends with the check of what they were told. */
    @Nested
    @Order(3)
    class RelationsAfterAnEvent {
        static Set<String> events() {
            return RelationScenes.all().keySet();
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("events")
        void clients_shouldKnowWhatOthersAreToThem(String event) {
            StatCalculation.onLoop(() -> RecordedFight.stage(
                    context, StatScenario::player, 1, RelationScenes.all().get(event)));
        }
    }

    /** Only by {@code measureFights}: it takes a minute and checks nothing but that every blow and skill lands. */
    @Nested
    @Order(3)
    @Tag("fight-speed")
    class FightSpeed {
        @Test
        void measure() {
            StatCalculation.onLoop(
                    () -> RecordedFight.stageForMeasuring(context, StatScenario::player, 1, FightSpeeds::mix));
            // The first time warms up what all of them run, or whoever comes first pays for it.
            for (String time : List.of("WARM-UP ", "SPEED ")) {
                FightSpeeds.all().forEach((name, scene) -> {
                    final String speed = StatCalculation.onLoop(() -> speedOf(scene));
                    System.out.println(time + name + "|" + speed);
                });
            }
        }

        @ParameterizedTest(name = "{0} passengers")
        @ValueSource(ints = {0, 50, 500})
        void voyage(int passengers) {
            // The first voyage warms up.
            for (String time : List.of("WARM-UP ", "SPEED ")) {
                final String[] speed = new String[1];
                StatCalculation.onLoop(() -> RecordedFight.stage(
                        context, StatScenario::player, 1, fight -> speed[0] = VoyageSpeeds.measure(fight, passengers)));
                System.out.println(time + "ship with " + passengers + " passengers|" + speed[0]);
            }
        }

        private String speedOf(Function<RecordedFight, FightSpeeds.Measured> scene) {
            final String[] speed = new String[1];
            RecordedFight.stageForMeasuring(
                    context,
                    StatScenario::player,
                    1,
                    fight -> speed[0] = FightSpeeds.measure(fight, scene.apply(fight)));
            return speed[0];
        }
    }

    @Nested
    @Order(3)
    class WandersInAnInstance {
        /** The monsters of the Mithril Mine may wander by their own data and walk no round: only the template forbids it. */
        @ParameterizedTest(name = "template {0}: somebody wanders {2}")
        @CsvSource({"138, general, false", "43, general, true"})
        void monsters_shouldWanderOnlyWhereTheTemplateLetsThem(int template, String group, boolean wander) {
            final List<Boolean> wandering = StatCalculation.onLoop(() -> {
                final Instance instance = InstanceManager.getInstance().createDynamicInstance(template);
                try {
                    return instance.spawnGroup(group).stream()
                            .filter(Npc::isMonster)
                            .map(Npc::isRandomWalkingEnabled)
                            .toList();
                } finally {
                    InstanceManager.getInstance().destroyInstance(instance.getId());
                }
            });

            assertThat(wandering).as("a check of the check").isNotEmpty();
            assertThat(wandering.contains(true)).isEqualTo(wander);
        }
    }

    /**
     * Whom a skill of each target type picks. A line that turns red means other targets. After a wanted change take the
     * file from the temporary directory.
     */
    @Nested
    @Order(3)
    class SkillTargets {
        @Test
        void targets_shouldStayAsRecorded_forEveryTargetType() throws IOException {
            final List<String> actual = StatCalculation.onLoop(() -> {
                try (TargetScene scene = new TargetScene()) {
                    return scene.record();
                }
            });

            Files.write(Path.of(System.getProperty("java.io.tmpdir"), "targets-golden.txt"), actual);
            assertThat(actual)
                    .isEqualTo(Files.readAllLines(Path.of(getClass()
                            .getResource("/targets-golden.txt")
                            .getPath()
                            .replaceFirst("^/(?=\\w:)", ""))));
        }
    }

    @Nested
    @Order(3)
    class Traps {
        // Its attack speed stretches the cast to 1.9 s, longer than the hit time the trap waited for.
        private static final int SLOW_TRAP = 18_737;
        private static final int MONSTER = 16_019;

        @Test
        void trap_shouldHit_whenItsCastLastsLongerThanTheHitTimeOfTheSkill() {
            final Monster target = StatCalculation.onLoop(() -> {
                final Monster monster = new Monster(NpcData.getInstance().getTemplate(MONSTER));
                Unkillable.begin(monster);
                Health.setHp(monster, monster.getMaxHp());
                monster.spawnMe(1, 1, 0);
                return monster;
            });
            final double before = StatCalculation.onLoop(target::getCurrentHp);
            final Trap trap = StatCalculation.onLoop(() -> {
                final Trap armed = new Trap(NpcData.getInstance().getTemplate(SLOW_TRAP), 0, -1);
                Health.fillHpMp(armed);
                armed.spawnMe(1, 1, 0);
                armed.triggerTrap(target);
                return armed;
            });
            try {
                await().atMost(Duration.ofSeconds(30)).until(() -> !StatCalculation.onLoop(trap::isSpawned));

                assertThat(StatCalculation.onLoop(target::getCurrentHp)).isLessThan(before);
            } finally {
                StatCalculation.onLoop(() -> {
                    trap.unSummon();
                    return target.deleteMe();
                });
            }
        }
    }

    /** Healers learn a skill of each other for it. It is given with the class; the login only makes up for what is missing. */
    @Nested
    @Order(3)
    class HolyPomanders {
        @ParameterizedTest(name = "{1}")
        @CsvSource({
            "BISHOP, CARDINAL, 15307, 1",
            "ELDER, EVA_SAINT, 15308, 1",
            "SHILLIEN_ELDER, SHILLIEN_SAINT, 15309, 4"
        })
        void pomander_shouldBeGivenOnce_whenTheHealerLogsInAfterItsTransfer(
                PlayerClass before, PlayerClass after, int pomander, long count) {
            final List<Long> actual = StatCalculation.onLoop(() -> {
                try (StatScenario scenario = new StatScenario("player", before.getId(), 76, 0)) {
                    final Player healer = scenario.owner;
                    final List<Long> held = new ArrayList<>();
                    ClassTransfers.transfer(healer, after.getId());
                    held.add(heldBy(healer, pomander));
                    logIn(healer);
                    held.add(heldBy(healer, pomander));

                    healer.getInventory()
                            .getAllItemsByItemId(pomander)
                            .forEach(item ->
                                    ItemTransfers.take(ItemProcessType.DESTROY, healer, item, item.getCount(), null));
                    held.add(heldBy(healer, pomander));
                    logIn(healer);
                    held.add(heldBy(healer, pomander));
                    return held;
                }
            });

            assertThat(actual)
                    .as("after the transfer, after a login, thrown away, after another login")
                    .containsExactly(count, count, 0L, count);
        }

        private static long heldBy(Player player, int item) {
            return player.getInventory().getInventoryItemCount(item, -1);
        }

        private static void logIn(Player player) {
            EventDispatcher.getInstance().notifyEvent(new OnPlayerLogin(player, null), player);
        }
    }

    /** A reload refuses what the start only warns of, so the files of the datapack must have nothing of the kind. */
    @Nested
    @Order(3)
    class FileReloads {
        static Stream<Arguments> kinds() {
            return Stream.of(
                    Arguments.of("access", (Supplier<Reload<?>>) AdminData::getInstance),
                    Arguments.of("buylist", (Supplier<Reload<?>>) BuyListData::getInstance),
                    Arguments.of("config", (Supplier<Reload<?>>) ConfigLoader::reload),
                    Arguments.of("html", (Supplier<Reload<?>>)
                            () -> HtmCache.getInstance().all()),
                    Arguments.of("localisations", (Supplier<Reload<?>>) TextFiles::getInstance),
                    Arguments.of("multisell", (Supplier<Reload<?>>) MultisellData::getInstance));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("kinds")
        void request_shouldTakeTheFilesOfTheDatapack(String kind, Supplier<Reload<?>> reload) {
            final CompletableFuture<String> outcome = new CompletableFuture<>();
            StatCalculation.onLoop(() -> {
                Reloads.getInstance().request(kind, reload.get(), () -> outcome.complete("done"), outcome::complete);
                return null;
            });

            assertThat(outcome).succeedsWithin(Duration.ofMinutes(1)).isEqualTo("done");
        }
    }

    /** Whoever logs in inside a residence of somebody else comes into the game in the town of that place. */
    @Nested
    @Order(3)
    class EntryPlaces {
        private static final int GIRAN = 3;
        private static final int SEED_OF_DESTRUCTION = 60_009;
        private static final int SEED_OF_INFINITY = 60_010;

        @Test
        void town_shouldLieOutsideEveryResidence_forWhoeverIsSentOutOfOne() {
            final List<String> sentIntoAnother = StatCalculation.onLoop(() -> {
                final Player player = StatScenario.player(PlayerClass.DUELIST, 80);
                final List<ResidenceZone> residences = Stream.of(
                                CastleZone.class, FortZone.class, ClanHallZone.class, SiegableHallZone.class)
                        .flatMap(type -> ZoneManager.getInstance().getAllZones(type).stream())
                        .map(ResidenceZone.class::cast)
                        .toList();
                assertThat(residences).hasSizeGreaterThan(70);
                final List<String> wrong = new ArrayList<>();
                for (ResidenceZone residence : residences) {
                    final Location inside = residence.getZone().getRandomPoint();
                    player.setXYZ(inside.getX(), inside.getY(), inside.getZ());
                    final Location town = MapRegionData.getInstance().getTeleToLocation(player, TeleportWhereType.TOWN);
                    if (ZoneManager.getInstance().getZones(town).stream().anyMatch(ResidenceZone.class::isInstance)) {
                        wrong.add(residence.getName() + " to " + town);
                    }
                }
                return wrong;
            });

            assertThat(sentIntoAnother).isEmpty();
        }

        /** A teleport right after the entry has the client load a second place while it loads the first one. */
        @Test
        void entry_shouldTeleportNobody_whereverTheCharacterWasSaved() {
            final Set<String> closed = StatCalculation.onLoop(() -> {
                final ZoneManager all = ZoneManager.getInstance();
                final List<ZoneType> zones = Stream.concat(
                                Stream.of(NoRestartZone.class, BossZone.class, JailZone.class)
                                        .flatMap(type -> all.getAllZones(type).stream())
                                        .map(ZoneType.class::cast),
                                Stream.of(SEED_OF_DESTRUCTION, SEED_OF_INFINITY).map(all::getZoneById))
                        .toList();
                final Map<String, Location> places = new LinkedHashMap<>();
                zones.forEach(zone -> places.put(
                        zone.getClass().getSimpleName() + " " + zone.getId(),
                        zone.getZone().getRandomPoint()));
                places.put(
                        "rift",
                        DimensionalRiftManager.getInstance()
                                .getRoom((byte) 1, (byte) 1)
                                .getTeleportCoorinates());
                final Set<String> moved = new HashSet<>();
                final List<String> teleported = new ArrayList<>();
                for (Map.Entry<String, Location> place : places.entrySet()) {
                    final Player player = StatScenario.player(PlayerClass.DUELIST, 80);
                    PlayTimes.startWith(player, 0, Instant.EPOCH);
                    final Location saved = place.getValue();
                    player.setXYZ(saved.getX(), saved.getY(), saved.getZ());

                    EntryPlace.settle(player);
                    if ((player.getX() != saved.getX()) || (player.getY() != saved.getY())) {
                        moved.add(place.getKey().split(" ")[0]);
                    }
                    player.setOnline(true);
                    // Not into the world: that wakes the monsters around for the scenes of others.
                    final List<ZoneType> entered = all.getZones(player.getX(), player.getY(), player.getZ());
                    entered.forEach(zone -> zone.revalidateInZone(player));
                    EntryPlace.leaveWhatHasClosedSince(player);

                    if (player.isTeleporting()) {
                        teleported.add(place.getKey() + " at " + saved);
                    }
                    entered.forEach(zone -> zone.removeCharacter(player));
                    player.setOnline(false);
                }
                assertThat(teleported).isEmpty();
                return moved;
            });

            assertThat(closed)
                    .as("kinds of places that were closed")
                    .contains("NoRestartZone", "BossZone", "JailZone", "rift");
        }

        /** The one place where a logout and a crash could differ: what is saved is where the player stands. */
        @Test
        void leaveWorld_shouldSaveWhatACrashWouldLeave_onTheFieldOfACastle() {
            StatCalculation.onLoop(() -> {
                final SiegeZone field =
                        CastleManager.getInstance().getCastleById(GIRAN).getZone();
                final Player player = StatScenario.player(PlayerClass.DUELIST, 80);
                final Location place = field.getZone().getRandomPoint();
                player.setOnline(true);
                player.spawnMe(place.getX(), place.getY(), place.getZ());
                assertThat(field.isCharacterInZone(player))
                        .as("is on the field")
                        .isTrue();
                final CharacterEntity afterACrash = player.characterRow();

                player.leaveWorld();

                final CharacterEntity saved = player.characterRow();
                assertThat(List.of(saved.x(), saved.y(), saved.z()))
                        .isEqualTo(List.of(afterACrash.x(), afterACrash.y(), afterACrash.z()));
                return null;
            });
        }
    }

    @Nested
    @Order(3)
    class SpawnFiles {
        private static final int FIRST_FAKE_PLAYER = 80_000;
        private static final int UNKNOWN = 99_999;

        /** The templates of the fake players are not loaded while they are off, and nobody has made a mistake. */
        @Test
        void spawnOfAnUnknownNpc_shouldBeLogged_unlessItIsAFakePlayer() {
            final List<String> warnings = new CopyOnWriteArrayList<>();
            final Appender appender = new AbstractAppender("spawns", null, null, true, Property.EMPTY_ARRAY) {
                @Override
                public void append(LogEvent event) {
                    warnings.add(event.getMessage().getFormattedMessage());
                }
            };
            appender.start();
            final Logger logger = (Logger) LogManager.getLogger(SpawnData.class);
            logger.addAppender(appender);
            try {
                StatCalculation.onLoop(() -> Stream.of(FIRST_FAKE_PLAYER, UNKNOWN)
                        .map(id ->
                                ReflectionTestUtils.<Boolean>invokeMethod(SpawnData.getInstance(), "checkTemplate", id))
                        .toList());

                await().untilAsserted(() ->
                        assertThat(warnings).containsExactly("Requested spawn for non-existing NPC: 99999."));
            } finally {
                logger.removeAppender(appender);
            }
        }
    }

    @Nested
    @Order(3)
    class RightsOfCommands {
        /** Commands of the chat with a dot, which ask for the same rights. */
        private static final Set<String> VOICED =
                Set.of("admin_banchat", "admin_chatban", "admin_unbanchat", "admin_chatunban");

        /** A command without rights is left to the master, and rights without a command look as if they gave something. */
        @Test
        void rights_shouldNameEveryCommandAndNoOther() {
            final List<Set<String>> commands = StatCalculation.onLoop(() -> {
                final Map<?, ?> handlers =
                        (Map<?, ?>) ReflectionTestUtils.getField(AdminCommandHandler.getInstance(), "datatable");
                return List.of(
                        handlers.keySet().stream().map(String.class::cast).collect(Collectors.toSet()),
                        AdminData.getInstance().getAdminCommandAccessRights().stream()
                                .map(AccessRight::getCommand)
                                .filter(command -> !VOICED.contains(command))
                                .collect(Collectors.toSet()));
            });

            assertThat(commands.getLast()).isEqualTo(commands.getFirst());
        }
    }

    /** A mount is hungry with its own hunger, whoever else walks beside its rider. */
    @Nested
    @Order(3)
    class Riding {
        private static final int WYVERN = 12_621;
        private static final int SERVITOR = 14_111;

        @ParameterizedTest(name = "a servitor beside it: {0}")
        @ValueSource(booleans = {false, true})
        void mount_shouldGrowHungry(boolean withServitor) {
            StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                final int[] full = new int[1];
                fight.act(() -> {
                    final Player rider = fight.player("rider", PlayerClass.WARRIOR, 1);
                    if (withServitor) {
                        final Servitor servitor =
                                new Servitor(NpcData.getInstance().getTemplate(SERVITOR), rider);
                        rider.setPet(servitor);
                        fight.place("servitor", servitor, 10);
                    }
                    assertThat(Mounts.mount(rider, WYVERN, true)).isTrue();
                    full[0] = Mounts.foodOf(rider);
                    assertThat(full[0]).isPositive();
                });
                fight.play(Duration.ofSeconds(11));

                fight.act(() -> {
                    final Player rider = fight.creature("rider");
                    assertThat(Mounts.foodOf(rider)).isLessThan(full[0]);
                    Mounts.dismount(rider);
                });
            }));
        }

        private static final int STRIDER = 12_526;
        private static final int COMBAT_FLAG = 9_819;
        private static final int LURE = 6_519;
        /** Of the numbers of a message the first is its id, all of four bytes with the lowest first. */
        private static final Pattern MESSAGE = Pattern.compile(".* rider gets 62([0-9a-f]{8}).*");

        /** In ten seconds of peace, at level 40. */
        @ParameterizedTest(name = "after a ride on {0}")
        @CsvSource({"0, 20", "12621, 20", "12526, 20"})
        void wyvern_shouldEatItsOwnShare_whateverWasRiddenBefore(int before, int eaten) {
            final int[] food = new int[2];
            ride(fight -> {
                fight.act(() -> {
                    final Player rider = fight.creature("rider");
                    if (before != 0) {
                        assertThat(Mounts.mount(rider, before, true)).isTrue();
                        assertThat(Mounts.dismount(rider)).isTrue();
                    }
                    assertThat(Mounts.mount(rider, WYVERN, true)).isTrue();
                    food[0] = Mounts.foodOf(rider);
                });
                fight.play(Duration.ofMillis(10_100));
                fight.act(() -> food[1] = Mounts.foodOf(rider(fight)));
            });

            assertThat(food[0] - food[1]).isEqualTo(eaten);
        }

        @Test
        void mount_shouldThrowItsRider_whenTheFoodIsOut() {
            assertThat(ride(fight -> {
                        fight.act(() -> {
                            final Player rider = fight.creature("rider");
                            Mounts.mount(rider, STRIDER, true);
                            Mounts.feed(rider, 5 - Mounts.foodOf(rider));
                        });
                        fight.play(Duration.ofMillis(10_100));
                        fight.act(() ->
                                assertThat(isRiding(fight)).as("one more meal").isTrue());
                        fight.play(Duration.ofSeconds(10));
                    }))
                    .containsExactly(1_248);
        }

        @Test
        void rent_shouldEndWithItsTime() {
            ride(fight -> {
                fight.act(() -> {
                    final Player rider = fight.creature("rider");
                    Mounts.rent(rider, STRIDER, 60);
                });
                fight.play(Duration.ofSeconds(59));
                fight.act(() -> assertThat(isRiding(fight)).isTrue());
                fight.play(Duration.ofSeconds(2));
                fight.act(() -> {
                    assertThat(isRiding(fight)).isFalse();
                    assertThat(Mounts.isRented(rider(fight))).isFalse();
                });
            });
        }

        @ParameterizedTest(name = "leaves in time: {0}")
        @ValueSource(booleans = {true, false})
        void wyvern_shouldBeTaken_whereNobodyMayLand(boolean leaves) {
            ride(fight -> {
                fight.act(() -> {
                    final Player rider = fight.creature("rider");
                    Mounts.mount(rider, WYVERN, false);
                    Mounts.landWithin(rider, 5);
                });
                fight.play(Duration.ofSeconds(4));
                fight.act(() -> {
                    if (leaves) {
                        Mounts.flyOn(rider(fight));
                    }
                    assertThat(isRiding(fight)).isTrue();
                });
                fight.play(Duration.ofSeconds(2));
                fight.act(() -> assertThat(isRiding(fight)).isEqualTo(leaves));
            });
        }

        @Test
        void strider_shouldTakeItsHungerAlong_andBringItBack() {
            ride(fight -> {
                final Item[] collar = new Item[1];
                fight.act(() -> {
                    collar[0] = strider(fight);
                    fight.<Pet>creature("strider").setCurrentFed(3_000);
                    assertThat(Mounts.mountOrDismount(rider(fight), fight.creature("strider")))
                            .isTrue();
                });
                fight.play(Duration.ofMillis(10_100));
                fight.act(() -> {
                    final Player rider = fight.creature("rider");
                    assertThat(Mounts.foodOf(rider)).isBetween(2_950, 2_999);
                    final int left = Mounts.foodOf(rider);
                    assertThat(Mounts.mountOrDismount(rider, null)).isTrue();
                    assertThat(isRiding(fight)).isFalse();
                    assertThat(collar[0].getPet().fed()).isEqualTo(left);
                });
            });
        }

        /** A siege or a cursed weapon has taken the rented one before its time. */
        @Test
        void rent_shouldEndWithTheRide_andLeaveTheNextOneAlone() {
            ride(fight -> {
                fight.act(() -> {
                    Mounts.rent(rider(fight), STRIDER, 60);
                    Mounts.dismount(rider(fight));
                    assertThat(Mounts.isRented(rider(fight))).isFalse();
                    Mounts.mount(rider(fight), STRIDER, false);
                });
                fight.play(Duration.ofSeconds(61));
                fight.act(() -> assertThat(isRiding(fight)).isTrue());
            });
        }

        /** Its rider dies and lives again: the mount is as hungry as it was, and one that eats nothing still does not. */
        @ParameterizedTest(name = "eats: {0}")
        @CsvSource({"true, 1500", "false, 0"})
        void mount_shouldKeepItsHunger_throughTheDeathOfItsRider(boolean eats, int food) {
            ride(fight -> {
                fight.act(() -> {
                    Mounts.mount(rider(fight), STRIDER, eats);
                    if (eats) {
                        Mounts.feed(rider(fight), 1_500 - Mounts.foodOf(rider(fight)));
                    }
                    rider(fight).doDie(null);
                });
                fight.play(Duration.ofSeconds(30));
                fight.act(() -> {
                    assertThat(isRiding(fight)).as("still on it").isTrue();
                    rider(fight).doRevive();
                    assertThat(Mounts.foodOf(rider(fight))).isEqualTo(food);
                });
                fight.play(Duration.ofMillis(10_100));
                // Four units a meal at this level.
                fight.act(() -> assertThat(Mounts.foodOf(rider(fight))).isEqualTo(eats ? food - 4 : 0));
            });
        }

        /** What keeps the rider from its strider, in the order it is told. */
        private static Map<Integer, Consumer<RecordedFight>> hindrances() {
            final Map<Integer, Consumer<RecordedFight>> hindrances = new LinkedHashMap<>();
            hindrances.put(1_009, fight -> rider(fight).vitals().setDead(true));
            hindrances.put(
                    1_010, fight -> fight.<Pet>creature("strider").vitals().setDead(true));
            // Its pet is in battle with it, so the message about the rider (1012) is never told.
            hindrances.put(1_011, fight -> rider(fight).getAI().setAutoAttacking(true));
            hindrances.put(1_013, fight -> Seats.take(rider(fight)));
            hindrances.put(
                    1_470,
                    fight -> Angling.cast(
                            rider(fight),
                            fight.give(rider(fight), LURE, 1),
                            rider(fight).getLocation(),
                            false));
            hindrances.put(1_983, fight -> fight.give(rider(fight), COMBAT_FLAG, 1));
            hindrances.put(1_008, fight -> fight.<Pet>creature("strider").setCurrentFed(1));
            hindrances.put(1_846, fight -> fight.<Pet>creature("strider").setXYZ(1_000, 1, 0));
            return hindrances;
        }

        /** With each one also all those that come after it. */
        @Test
        void mountPlayer_shouldTellTheFirstReasonAgainstIt() {
            final List<Integer> reasons = List.copyOf(hindrances().keySet());
            final List<List<Integer>> told = new ArrayList<>();
            for (int first = 0; first <= reasons.size(); first++) {
                final List<Integer> present = reasons.subList(first, reasons.size());
                final boolean[] rides = new boolean[1];
                final int from = first;
                final List<Integer> messages = ride(fight -> {
                    fight.act(() -> strider(fight));
                    fight.act(() ->
                            present.forEach(reason -> hindrances().get(reason).accept(fight)));
                    fight.record();
                    fight.act(() -> rides[0] = Mounts.mountOrDismount(rider(fight), fight.creature("strider")));
                });
                assertThat(rides[0]).as("with " + present).isEqualTo(from == reasons.size());
                // Those before it are of the hindrances themselves.
                told.add(
                        messages.stream().skip(Math.max(0, messages.size() - 1)).toList());
            }

            final List<List<Integer>> expected =
                    new ArrayList<>(reasons.stream().map(List::of).toList());
            expected.add(List.of());
            assertThat(told).isEqualTo(expected);
        }

        /** The numbers of the messages the rider gets. */
        private List<Integer> ride(Consumer<RecordedFight> scene) {
            final List<Integer> messages = new ArrayList<>();
            StatCalculation.onLoop(() -> {
                RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                            fight.act(() -> fight.player("rider", PlayerClass.WARRIOR, 1));
                            fight.record();
                            scene.accept(fight);
                        })
                        .stream()
                        .map(MESSAGE::matcher)
                        .filter(Matcher::matches)
                        .map(got -> Integer.reverseBytes(Integer.parseUnsignedInt(got.group(1), 16)))
                        .forEach(messages::add);
                return null;
            });
            return messages;
        }

        /** Beside its master. Returns what it is called with. */
        private static Item strider(RecordedFight fight) {
            final Player rider = rider(fight);
            final Item collar = fight.give(rider, PetDataTable.getInstance().getPetItemsByNpc(STRIDER), 1);
            final Pet strider = new Pet(NpcData.getInstance().getTemplate(STRIDER), rider, collar);
            rider.setPet(strider);
            World.addPet(rider.getObjectId(), strider);
            fight.place("strider", strider, 40);
            Health.fillHpMp(strider);
            strider.setCurrentFed(strider.getMaxFed());
            return collar;
        }

        private static Player rider(RecordedFight fight) {
            return fight.creature("rider");
        }

        private static boolean isRiding(RecordedFight fight) {
            return rider(fight).isMounted();
        }
    }

    /** Each of these zones ends 45 units before a line of the zone grid, or nearer. */
    @Nested
    @Order(3)
    class ZoneThatEndsAtAGridLine {
        private static final int ADEN = 5;

        @ParameterizedTest(name = "{0}")
        @CsvSource({
            "WATER, -245744, 163885, -4000, -245744, 163830",
            "SIEGE, 151593, 45, 0, 151593, -10",
            "PEACE, 32813, -50427, 0, 32758, -50427"
        })
        void step_shouldEndTheZone_whenItCrossesTheLine(ZoneId zone, int x, int y, int z, int nextX, int nextY) {
            final SiegeZone aden =
                    StatCalculation.onLoop(() -> ZoneManager.getInstance().getZoneByResidenceId(ADEN, SiegeZone.class));
            StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                fight.act(() -> {
                    aden.setActive(true);
                    final Player walker = fight.player("walker", PlayerClass.WARRIOR, 1);
                    walker.setXYZ(x, y, z);
                    walker.revalidateZone(true);
                    assertThat(walker.isInsideZone(zone)).isTrue();
                    walker.moveToLocation(nextX, nextY, z, 0);
                });
                fight.play(Duration.ofSeconds(3));

                fight.act(() -> {
                    final Player walker = fight.creature("walker");
                    // As the movement of the server does; a scene has none.
                    walker.updatePosition();
                    aden.setActive(false);
                    assertThat(walker.getX()).isEqualTo(nextX);
                    assertThat(walker.getY()).isEqualTo(nextY);
                    assertThat(walker.isInsideZone(zone)).isFalse();
                });
            }));
        }
    }

    /** Three clients that are loading: one that goes about inside a place, one that comes in, and one that leaves it. */
    private static final class LoadingClients {
        private static final Location FAR = new Location(0, 1, 0);
        private static final List<String> LATE = List.of("within", "incoming");

        private final RecordedFight fight;
        private final Supplier<ZoneType> zone;

        private LoadingClients(RecordedFight fight, Supplier<ZoneType> zone) {
            this.fight = fight;
            this.zone = zone;
        }

        static LoadingClients around(RecordedFight fight, Supplier<Location> place, Supplier<ZoneType> zone) {
            final LoadingClients clients = new LoadingClients(fight, zone);
            final Location[] inside = new Location[1];
            fight.act(() -> {
                inside[0] = place.get();
                for (String name : List.of("within", "incoming", "leaving")) {
                    final Player player = fight.player(name, PlayerClass.WARLORD, 80, 0);
                    player.setInvul(true);
                    if (zone.get() instanceof BossZone lair) {
                        lair.allowPlayerEntry(player, 60);
                    }
                }
                for (String name : List.of("within", "leaving")) {
                    clients.player(name).teleToLocation(inside[0], 0, 0);
                    clients.player(name).onTeleported();
                }
            });
            fight.require(
                    "two are inside",
                    () -> zone.get().isCharacterInZone(clients.player("within"))
                            && zone.get().isCharacterInZone(clients.player("leaving")));
            fight.act(() -> {
                clients.player("within").teleToLocation(inside[0], 0, 0);
                clients.player("incoming").teleToLocation(inside[0], 0, 0);
                clients.player("leaving").teleToLocation(FAR, 0, 0);
            });
            return clients;
        }

        void arriveAndGo() {
            fight.act(() -> List.of("within", "incoming", "leaving")
                    .forEach(name -> player(name).onTeleported()));
            fight.play(Duration.ofSeconds(1));
            fight.require(
                    "who has arrived inside is on its way out",
                    () -> LATE.stream().allMatch(name -> player(name).isTeleporting()));
            fight.act(() -> LATE.forEach(name -> player(name).onTeleported()));
            fight.require(
                    "and is outside",
                    () -> LATE.stream().noneMatch(name -> zone.get().isCharacterInZone(player(name))));
            fight.require(
                    "who has left stays where it went",
                    () -> !player("leaving").isTeleporting()
                            && player("leaving").isInsideRadius2D(FAR, 100));
        }

        private Player player(String name) {
            return fight.creature(name);
        }
    }

    @Nested
    @Order(3)
    class SentAwayWhileLoading {
        private static final int FORT = 101;
        private static final int DEVASTATED_CASTLE = 34;
        private static final int LAIR_OF_VALAKAS = 12_010;

        private enum Place {
            FORT_AT_THE_END {
                @Override
                ZoneType zone() {
                    return FortManager.getInstance().getFortById(FORT).getZone();
                }

                @Override
                void sendAway() {
                    FortManager.getInstance().getFortById(FORT).getZone().banishForeigners(-1);
                }
            },
            FORT_BY_ITS_OWNER {
                @Override
                ZoneType zone() {
                    return FortManager.getInstance().getFortById(FORT).getResidenceZone();
                }

                @Override
                void sendAway() {
                    FortManager.getInstance()
                            .getFortById(FORT)
                            .getResidenceZone()
                            .banishForeigners(1);
                }
            },
            HALL {
                @Override
                ZoneType zone() {
                    return hall().getZone();
                }

                @Override
                void sendAway() {
                    hall().banishForeigners();
                }

                private SiegableHall hall() {
                    return CHSiegeManager.getInstance().getSiegableHall(DEVASTATED_CASTLE);
                }
            },
            LAIR {
                @Override
                ZoneType zone() {
                    return ZoneManager.getInstance().getZoneById(LAIR_OF_VALAKAS);
                }

                @Override
                void sendAway() {
                    ((BossZone) zone()).oustAllPlayers();
                }
            };

            abstract ZoneType zone();

            abstract void sendAway();
        }

        private enum EndOfALoading {
            ARRIVAL {
                @Override
                void come(RecordedFight fight, Player player) {
                    fight.act(player::onTeleported);
                }
            },
            TIME_LIMIT {
                @Override
                void come(RecordedFight fight, Player player) {
                    fight.play(Duration.ofSeconds(PlayerConfig.TELEPORT_WATCHDOG_TIMEOUT + 1));
                }
            },
            LOGOUT {
                @Override
                void come(RecordedFight fight, Player player) {
                    fight.act(player::leaveWorld);
                }
            };

            abstract void come(RecordedFight fight, Player player);
        }

        @ParameterizedTest
        @EnumSource(EndOfALoading.class)
        void player_shouldCountAsLoading_untilItArrivesOrLeaves(EndOfALoading end) {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final Player[] player = new Player[1];
                fight.act(() -> {
                    player[0] = fight.player("traveller", PlayerClass.WARLORD, 80, 0);
                    player[0].setOnline(true);
                    player[0].teleToLocation(5_000, 1, 0);
                });
                fight.require("it is loading", () -> World.getLoadingPlayers().contains(player[0]));

                end.come(fight, player[0]);

                fight.require("no more", () -> !World.getLoadingPlayers().contains(player[0]));
            }));
        }

        @ParameterizedTest
        @EnumSource(Place.class)
        void lateOnes_shouldGoWithTheOthers(Place place) {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final LoadingClients clients = LoadingClients.around(
                        fight, () -> place.zone().getZone().getRandomPoint(), place::zone);
                fight.act(place::sendAway);
                fight.play(Duration.ofSeconds(1));
                clients.arriveAndGo();
            }));
        }
    }

    /** The battlefields of Dion and Oren lie on both sides of a line of the zone grid, 32,768 units apart. */
    @Nested
    @Order(3)
    class SiegeOverARestart {
        private static final int GIRAN = 3;
        private static final Location CAMP = new Location(110_000, 145_000, -2_700);

        private final UUID leaderId = EntityIds.next();
        private final UUID clanId = EntityIds.next();
        private int attacker;

        @BeforeEach
        void storeAClan() {
            final JdbcTemplate jdbc = context.getBean(JdbcTemplate.class);
            jdbc.update("""
                INSERT INTO characters (
                    id, account_id, name, race, sex, face, hair_style, hair_color, class_id, base_class_id,
                    character_level, max_hp, current_hp, max_cp, current_cp, max_mp, current_mp,
                    x, y, z, created_at, last_access_at)
                VALUES (?, ?, 'besieger', 'HUMAN', 'MALE', 0, 0, 0, 0, 0, 1, 100, 100, 50, 50, 30, 30, 0, 0, 0, now(), now())
                """, leaderId, EntityIds.next());
            jdbc.update(
                    "INSERT INTO clans (id, name, leader_character_id) VALUES (?, 'Besiegers', ?)", clanId, leaderId);
            StatCalculation.onLoop(() -> {
                attacker = IdManager.getInstance().handleOf(clanId);
                clans().put(attacker, new Clan(attacker, clanId, "Besiegers"));
                return null;
            });
        }

        @AfterEach
        void forgetTheClan() {
            StatCalculation.onLoop(() -> clans().remove(attacker));
            context.getBean(JdbcTemplate.class).update("DELETE FROM clans WHERE id = ?", clanId);
            context.getBean(JdbcTemplate.class).update("DELETE FROM characters WHERE id = ?", leaderId);
        }

        private static Int2ObjectMap<Clan> clans() {
            return (Int2ObjectMap<Clan>) ReflectionTestUtils.getField(ClanTable.getInstance(), "clans");
        }

        /** The gate that was only damaged stands whole. */
        @Test
        void siege_shouldGoOn_withItsRuinsAndTheHeadquarters() {
            final List<Object> before = new ArrayList<>();
            final List<Object> after = new ArrayList<>();
            final List<Object> goesOn = new ArrayList<>();
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final Siege[] interrupted = new Siege[1];
                fight.act(() -> {
                    sieges().saveSiegeClan(GIRAN, attacker, SiegeClanType.ATTACKER);
                    interrupted[0] = giran().getSiege();
                    interrupted[0].startAutoTask();
                    interrupted[0].startSiege();
                });
                fight.play(Duration.ofSeconds(1));
                fight.act(() -> {
                    giran().getDoors().getFirst().destroy();
                    final Door damaged = giran().getDoors().get(1);
                    Health.setHp(damaged, 1);
                    towersOf(interrupted[0]).get(1).doDie(null);
                    SiegeFlag.stand(interrupted[0], clans().get(attacker), CAMP, true);
                    before.addAll(sieges().ruinRows(giran()));
                    before.addAll(sieges().headquartersRows(giran()));

                    final InterruptedSiege stored = InterruptedSiege.builder()
                            .course(sieges().courseRows(giran()).getFirst())
                            .ruins(sieges().ruinRows(giran()))
                            .headquarters(sieges().headquartersRows(giran()))
                            .build();
                    forget(interrupted[0], giran());
                    ((Int2ObjectMap<InterruptedSiege>) ReflectionTestUtils.getField(sieges(), "interrupted"))
                            .put(GIRAN, stored);
                    ReflectionTestUtils.setField(giran(), "siege", null);
                    giran().getSiege();
                });
                fight.play(Duration.ofSeconds(3));
                fight.act(() -> {
                    after.addAll(sieges().ruinRows(giran()));
                    after.addAll(sieges().headquartersRows(giran()));
                    goesOn.addAll(List.of(
                            giran().getSiege().isInProgress(),
                            giran().getZone().isActive(),
                            towersOf(giran().getSiege()).size(),
                            giran().getDoors().get(1).getCurrentHp()
                                    == giran().getDoors().get(1).getMaxHp()));
                    giran().getSiege().endSiege();
                });
                fight.play(Duration.ofSeconds(1));
                fight.act(() -> goesOn.add(sieges().courseRows(giran()).isEmpty()));
            }));

            assertThat(before).hasSize(3);
            assertThat(after).containsExactlyInAnyOrderElementsOf(before);
            assertThat(goesOn).startsWith(true, true).endsWith(true, true);
        }

        /** Its begin does not wait for them, and they do not begin inside. */
        @ParameterizedTest(name = "at the end: {0}")
        @ValueSource(booleans = {false, true})
        void siege_shouldSendAwayWhoIsStillLoading(boolean atTheEnd) {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    sieges().saveSiegeClan(GIRAN, attacker, SiegeClanType.ATTACKER);
                    giran().getSiege().startAutoTask();
                });
                if (atTheEnd) {
                    fight.act(() -> giran().getSiege().startSiege());
                    fight.play(Duration.ofSeconds(1));
                }
                final LoadingClients clients = LoadingClients.around(fight, () -> CAMP, () -> giran().getZone());
                try {
                    fight.act(() -> {
                        if (atTheEnd) {
                            giran().getSiege().endSiege();
                        } else {
                            giran().getSiege().startSiege();
                        }
                    });
                    fight.play(Duration.ofSeconds(1));
                    fight.require(
                            "it does not wait",
                            () -> giran().getSiege().isInProgress() != atTheEnd
                                    && giran().getZone().isActive() != atTheEnd);
                    clients.arriveAndGo();
                } finally {
                    fight.act(() -> giran().getSiege().endSiege());
                    fight.play(Duration.ofSeconds(1));
                }
            }));
        }

        private static SiegeManager sieges() {
            return SiegeManager.getInstance();
        }

        private static Castle giran() {
            return CastleManager.getInstance().getCastleById(GIRAN);
        }

        private static List<ControlTower> towersOf(Siege siege) {
            return (List<ControlTower>) ReflectionTestUtils.getField(siege, "controlTowers");
        }

        /** What the end of the process does to it. */
        private static void forget(Siege siege, Castle castle) {
            ReflectionTestUtils.invokeMethod(siege, "removeTowers");
            ReflectionTestUtils.invokeMethod(siege, "removeFlags");
            ReflectionTestUtils.setField(siege, "inProgress", false);
            castle.getZone().setActive(false);
            for (Door door : castle.getDoors()) {
                door.rebuild(door.getMaxHp());
                Health.setHp(door, door.getMaxHp());
            }
        }
    }

    /** Each with the real skill, at the camp before Giran or at the fortress of Shanty. */
    @Nested
    @Order(3)
    class RaisesInASiege {
        private static final int GIRAN = 3;
        private static final int SHANTY = 101;
        private static final Location BEFORE_GIRAN = new Location(110_000, 145_000, -2_700);
        private static final Location BEFORE_SHANTY = new Location(-56_000, 156_500, -2_000);
        private static final int FAR_AWAY = 1_000;
        private static final int RESURRECTION = 1_016;
        private static final int MASS_RESURRECTION = 1_254;
        private static final int BATTLEGROUND_SCROLL = 2_393;
        private static final int ITEM_OF_THE_SCROLL = 10_150;
        private static final String NO_BASE_CAMP = message(716);
        private static final String TOWER_DESTROYED = message(717);
        private static final String NOT_ON_A_BATTLEFIELD = message(1_053);

        private final Map<String, UUID> rows = new HashMap<>();
        private final List<UUID> leaders = new ArrayList<>();

        @Autowired
        JdbcClient jdbc;

        @BeforeEach
        void storeTheClans() {
            for (String name : List.of("Besiegers", "Defenders")) {
                final UUID id = EntityIds.next();
                final UUID leader = insertCharacter(jdbc);
                jdbc.sql("INSERT INTO clans (id, name, leader_character_id) VALUES (?, ?, ?)")
                        .params(id, "r" + id.toString().replace("-", "").substring(17), leader)
                        .update();
                leaders.add(leader);
                rows.put(name, id);
            }
        }

        @AfterEach
        void forgetTheClans() {
            rows.values()
                    .forEach(id ->
                            jdbc.sql("DELETE FROM clans WHERE id = ?").param(id).update());
            leaders.forEach(id ->
                    jdbc.sql("DELETE FROM characters WHERE id = ?").param(id).update());
        }

        private static String message(int id) {
            return "62%08x".formatted(Integer.reverseBytes(id));
        }

        @Test
        void attacker_shouldBeRaised_onlyWhileTheHeadquartersStand() {
            atGiran("Besiegers", fight -> {
                assertRefused(fight, RESURRECTION, NO_BASE_CAMP);

                fight.act(() -> SiegeFlag.stand(giran(), clan(fight), BEFORE_GIRAN, false));
                assertAsked(fight, RESURRECTION);
            });
        }

        @Test
        void attacker_shouldNotBeRaised_onceTheHeadquartersHaveFallen() {
            atGiran("Besiegers", fight -> {
                fight.act(() -> SiegeFlag.stand(giran(), clan(fight), BEFORE_GIRAN, false));
                fight.act(() -> giran().getAttackerClan(clan(fight)).removeFlags());
                fight.play(Duration.ofSeconds(1));

                assertRefused(fight, RESURRECTION, NO_BASE_CAMP);
            });
        }

        @ParameterizedTest(name = "{0} of three towers have fallen")
        @CsvSource({"0, true", "1, true", "2, false", "3, false"})
        void defender_shouldBeRaised_whileTwoTowersStand(int fallen, boolean raised) {
            atGiran("Defenders", fight -> {
                fight.act(() -> towers().subList(0, fallen).forEach(tower -> tower.doDie(null)));

                if (raised) {
                    assertAsked(fight, RESURRECTION);
                } else {
                    assertRefused(fight, RESURRECTION, TOWER_DESTROYED);
                }
            });
        }

        @Test
        void scroll_shouldRaiseADefender_whenNoTowerIsLeft() {
            atGiran("Defenders", fight -> {
                fight.act(() -> {
                    towers().forEach(tower -> tower.doDie(null));
                    fight.give(fight.creature("healer"), ITEM_OF_THE_SCROLL, 1);
                });

                assertAsked(fight, BATTLEGROUND_SCROLL);
            });
        }

        @Test
        void passerBy_shouldNotBeRaised() {
            atGiran(null, fight -> assertRefused(fight, RESURRECTION, NOT_ON_A_BATTLEFIELD));
        }

        @Test
        void massResurrection_shouldReachOnlyWhoLiesOutsideTheBattlefield_withoutHeadquarters() {
            atGiran("Besiegers", fight -> {
                fight.act(() -> {
                    // The zone ends at 108,972.
                    final Player outside = arrives(fight, "outside", new Location(108_500, 145_000, -2_700));
                    clan(fight).addClanMember(outside, 0);
                    outside.doDie(null);
                    arrives(fight, "healer", new Location(109_200, 145_000, -2_700));
                });
                fight.play(Duration.ofSeconds(1));

                cast(fight, MASS_RESURRECTION);
                fight.playUntil(() -> Resurrections.isOffered(fight.creature("outside")));
                fight.require("nobody asks the one before the castle", () -> !Resurrections.isOffered(dead(fight)));
            });
        }

        @Test
        void attackerOfAFortress_shouldBeRaised_onlyWhileTheHeadquartersStand() {
            atShanty(fight -> {
                assertRefused(fight, RESURRECTION, NO_BASE_CAMP);

                fight.act(() -> SiegeFlag.stand(shanty().getSiege(), clan(fight), BEFORE_SHANTY, false));
                assertAsked(fight, RESURRECTION);
            });
        }

        private void atGiran(String side, Consumer<RecordedFight> play) {
            besiege(
                    RaisesInASiege::giran,
                    () -> {
                        final SiegeManager sieges = SiegeManager.getInstance();
                        sieges.saveSiegeClan(GIRAN, found("Besiegers").getId(), SiegeClanType.ATTACKER);
                        sieges.saveSiegeClan(GIRAN, found("Defenders").getId(), SiegeClanType.DEFENDER);
                        giran().startAutoTask();
                    },
                    clan -> SiegeManager.getInstance().deleteSiegeClan(GIRAN, clan),
                    fight -> playAt(fight, BEFORE_GIRAN, side, play));
        }

        private void atShanty(Consumer<RecordedFight> play) {
            besiege(
                    () -> shanty().getSiege(),
                    () -> {
                        FortSiegeManager.getInstance()
                                .saveSiegeClan(SHANTY, found("Besiegers").getId());
                        ReflectionTestUtils.invokeMethod(shanty().getSiege(), "loadSiegeClan");
                    },
                    clan -> FortSiegeManager.getInstance().deleteSiegeClan(SHANTY, clan),
                    fight -> playAt(fight, BEFORE_SHANTY, "Besiegers", play));
        }

        /** Whatever fails, the siege ends and nobody stays registered. */
        private void besiege(
                Supplier<Siegable> siege, Runnable register, IntConsumer unregister, Consumer<RecordedFight> play) {
            StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                try {
                    fight.act(() -> {
                        register.run();
                        siege.get().startSiege();
                    });
                    fight.play(Duration.ofSeconds(1));
                    play.accept(fight);
                } finally {
                    fight.act(() -> siege.get().endSiege());
                    fight.play(Duration.ofSeconds(1));
                    fight.act(() -> rows.values().forEach(row -> {
                        final int clan = IdManager.getInstance().handleOf(row);
                        unregister.accept(clan);
                        clans().remove(clan);
                    }));
                }
            }));
        }

        /** The healer stands beside the dead one, both of the side; {@code null} for passers-by. */
        private void playAt(RecordedFight fight, Location place, String side, Consumer<RecordedFight> play) {
            fight.act(() -> {
                for (String name : List.of("dead", "healer")) {
                    final Player player = arrives(fight, name, place);
                    if (side != null) {
                        clans().get(IdManager.getInstance().handleOf(rows.get(side)))
                                .addClanMember(player, 0);
                    }
                }
                dead(fight).doDie(null);
                // The guards of the siege would break the cast, which takes twelve seconds.
                fight.<Player>creature("healer").setInvul(true);
            });
            fight.play(Duration.ofSeconds(1));
            fight.record();
            play.accept(fight);
        }

        private static Player arrives(RecordedFight fight, String name, Location place) {
            final Player player = fight.creature(name) == null
                    ? fight.player(name, PlayerClass.BISHOP, 80, FAR_AWAY)
                    : fight.creature(name);
            player.teleToLocation(place, 0, 0);
            player.onTeleported();
            return player;
        }

        private static void cast(RecordedFight fight, int skillId) {
            fight.act(() -> {
                final Player healer = fight.creature("healer");
                healer.setTarget(dead(fight));
                healer.useMagic(SkillData.getInstance().getSkill(skillId, 1), false, false);
            });
        }

        private static void assertAsked(RecordedFight fight, int skillId) {
            cast(fight, skillId);
            fight.playUntil(() -> Resurrections.isOffered(dead(fight)));
        }

        private static void assertRefused(RecordedFight fight, int skillId, String reason) {
            cast(fight, skillId);
            assertThat(fight.got("healer", reason)).isTrue();
            fight.require(
                    "nothing is cast", () -> !fight.<Player>creature("healer").isCastingNow());
        }

        private Clan found(String name) {
            final UUID row = rows.get(name);
            final Clan clan = new Clan(IdManager.getInstance().handleOf(row), row, name);
            clans().put(clan.getId(), clan);
            return clan;
        }

        private static Player dead(RecordedFight fight) {
            return fight.creature("dead");
        }

        private static Clan clan(RecordedFight fight) {
            return dead(fight).getClan();
        }

        private static Int2ObjectMap<Clan> clans() {
            return (Int2ObjectMap<Clan>) ReflectionTestUtils.getField(ClanTable.getInstance(), "clans");
        }

        private static List<ControlTower> towers() {
            return List.copyOf((List<ControlTower>) ReflectionTestUtils.getField(giran(), "controlTowers"));
        }

        private static Siege giran() {
            return CastleManager.getInstance().getCastleById(GIRAN).getSiege();
        }

        private static Fort shanty() {
            return FortManager.getInstance().getFortById(SHANTY);
        }
    }

    @Nested
    @Order(3)
    class SiegeOnBothSidesOfAGridLine {
        private static final int DION = 2;
        private static final int X = 22_000;
        private static final int LINE = 163_840;
        private static final int Z = 0;
        private static final int STEP = 30;

        @ParameterizedTest(name = "led by the keys: {0}")
        @ValueSource(booleans = {false, true})
        void setXyz_shouldKeepThePlayerInTheSiege_whenItCrossesTheLine(boolean ledByTheKeys) {
            onTheField((field, player) -> {
                player.spawnMe(X, LINE - STEP, Z);
                player.revalidateZone(true);
                assertThat(player.isInsideZone(ZoneId.SIEGE)).isTrue();

                if (ledByTheKeys) {
                    assertThat(context.getBean(ReportedPlaces.class).follow(player, X, LINE + STEP, Z))
                            .isTrue();
                } else {
                    player.setXYZ(X, LINE + STEP, Z);
                }

                assertThat(player.getY()).isEqualTo(LINE + STEP);
                assertThat(PvpFlag.of(player))
                        .as("the flag of who leaves a siege")
                        .isZero();
                assertThat(player.isInsideZone(ZoneId.SIEGE)).isTrue();

                player.setXYZ(X, LINE + 5_000, Z);
                player.revalidateZone(true);

                assertThat(player.isInsideZone(ZoneId.SIEGE)).isFalse();
            });
        }

        /** A character that is created or loaded gets its place before it enters, and one that logs out after it has left. */
        @Test
        void setXyz_shouldLetNobodyIn_whoIsNotInTheWorld() {
            onTheField((field, player) -> {
                player.setXYZInvisible(X, LINE + STEP, Z);

                assertThat(field.isCharacterInZone(player)).isFalse();
            });
        }

        private static void onTheField(BiConsumer<SiegeZone, Player> test) {
            StatCalculation.onLoop(() -> {
                final SiegeZone field = ZoneManager.getInstance().getZoneByResidenceId(DION, SiegeZone.class);
                assertThat(field.isInsideZone(X, LINE - STEP, Z) && field.isInsideZone(X, LINE + STEP, Z))
                        .isTrue();
                final Player player = StatScenario.player(PlayerClass.WARRIOR, 60);
                field.setActive(true);
                try {
                    test.accept(field, player);
                } finally {
                    ZoneManager.getInstance().getRegion(player).removeFromZones(player);
                    field.setActive(false);
                    PvpFlag.end(player);
                    player.getStatus().stopHpMpRegeneration();
                    player.decayMe();
                }
                return null;
            });
        }
    }

    /** The energy that is left is just enough for one more cast, which takes four seconds. */
    @Nested
    @Order(3)
    class LastChargeOfATalisman {
        private static final int BRACELET = 9_592;
        private static final int WILD_MAGIC = 9_915;
        private static final int WILD_MAGIC_SKILL = 3_277;
        private static final int ENERGY = 6;
        private static final int CP_POTION = 9_952;
        private static final int CP_POTION_SKILL = 3_332;
        private static final int SOUL_ORE = 1_785;
        private static final Duration UNTIL_ITS_SKILL_IS_READY = Duration.ofSeconds(31);

        @Test
        void lastCharge_shouldWork_andTheTalismanGoAfterTheCast() {
            wearing(WILD_MAGIC, ENERGY, fight -> {
                fight.act(() -> {
                    assertThat(cast(fight, WILD_MAGIC_SKILL)).isTrue();
                    assertThat(talisman(fight).getMana()).isZero();
                    assertThat(talisman(fight).isEquipped()).isTrue();
                    assertThat(hero(fight).getInventory().hasEnergyFor(skill(WILD_MAGIC_SKILL)))
                            .as("a second cast is paid")
                            .isFalse();
                });
                fight.play(Duration.ofSeconds(6));

                fight.act(() -> {
                    assertThat(hero(fight).isAffectedBySkill(WILD_MAGIC_SKILL)).isTrue();
                    assertThat(talisman(fight)).isNull();
                });
            });
        }

        @Test
        void talismanWithoutEnergy_shouldGoAtOnce_whenItIsTakenOffInTheCast() {
            wearing(WILD_MAGIC, ENERGY, fight -> {
                fight.act(() -> {
                    assertThat(cast(fight, WILD_MAGIC_SKILL)).isTrue();
                    hero(fight).getInventory().unEquipItemInSlot(talisman(fight).getLocationSlot());
                    assertThat(talisman(fight)).isNull();
                });
                fight.play(Duration.ofSeconds(6));

                fight.act(() -> assertThat(hero(fight).isAffectedBySkill(WILD_MAGIC_SKILL))
                        .isFalse());
            });
        }

        @Test
        void talismanWithoutEnergy_shouldGo_whenTheCastIsBrokenOff() {
            wearing(
                    WILD_MAGIC,
                    ENERGY,
                    fight -> fight.act(() -> {
                        assertThat(cast(fight, WILD_MAGIC_SKILL)).isTrue();
                        hero(fight).abortCast();
                        assertThat(talisman(fight)).isNull();
                    }));
        }

        /** It is stored as it is worn, without energy: so does a server that dies in the cast. */
        @Test
        void talismanWithoutEnergy_shouldBeGone_afterALoginThatFollowsTheCast() {
            wearing(WILD_MAGIC, ENERGY, fight -> {
                fight.act(() -> assertThat(cast(fight, WILD_MAGIC_SKILL)).isTrue());
                fight.act(() -> fight.reenter("hero", StatScenario::saved));

                fight.act(() -> assertThat(talisman(fight)).isNull());
            });
        }

        @Test
        void cast_shouldTakeNoItem_whenTheTalismanHasTooLittleEnergy() {
            wearing(
                    CP_POTION,
                    4,
                    fight -> fight.act(() -> {
                        fight.give(hero(fight), SOUL_ORE, 100);

                        assertThat(cast(fight, CP_POTION_SKILL)).isFalse();

                        assertThat(hero(fight).getInventory().getInventoryItemCount(SOUL_ORE, -1))
                                .isEqualTo(100);
                    }));
        }

        private void wearing(int template, int energy, Consumer<RecordedFight> scene) {
            StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.MAGE, 1_000);
                    fight.equip(hero, BRACELET);
                    fight.equip(hero, template);
                    final Item talisman = hero.getInventory().getItemByItemId(template);
                    talisman.decreaseMana(false, talisman.getMana() - energy);
                });
                fight.play(UNTIL_ITS_SKILL_IS_READY);
                scene.accept(fight);
            }));
        }

        private static Player hero(RecordedFight fight) {
            return (Player) fight.creature("hero");
        }

        private static Item talisman(RecordedFight fight) {
            return hero(fight).getInventory().getItemByItemId(WILD_MAGIC);
        }

        private static boolean cast(RecordedFight fight, int skillId) {
            return app.l2nx.highfive.skill.Casts.start(hero(fight), skill(skillId), false);
        }

        private static Skill skill(int id) {
            return SkillData.getInstance().getSkill(id, 1);
        }
    }

    @Nested
    @Order(3)
    class HitsNobody {
        private static final int BLINK = 1_448;
        private static final int BLINK_RADIUS = 400;
        private static final int VENGEANCE = 368;

        /** A bystander may not be hit: the blow finds nobody then, too. */
        @ParameterizedTest(name = "a bystander: {0}")
        @ValueSource(booleans = {false, true})
        void blink_shouldThrowItsCasterBack_whenThereIsNobodyToHit(boolean bystander) {
            StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                final int[] from = new int[2];
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.MAGE, 1_000);
                    if (bystander) {
                        fight.player("bystander", PlayerClass.WARRIOR, 1_050);
                    }
                    from[0] = hero.getX();
                    from[1] = hero.getY();
                    assertThat(app.l2nx.highfive.skill.Casts.start(
                                    hero, SkillData.getInstance().getSkill(BLINK, 1), false))
                            .isTrue();
                });
                fight.play(Duration.ofSeconds(2));

                fight.act(() -> assertThat(fight.creature("hero").calculateDistance2D(from[0], from[1], 0))
                        .isCloseTo(BLINK_RADIUS, within(2.0)));
            }));
        }

        @Test
        void vengeance_shouldProtectItsCaster_whenNobodyIsAround() {
            StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.WARRIOR, 1_000);
                    Hits.hit(hero, SkillData.getInstance().getSkill(VENGEANCE, 1), new ArrayList<>());

                    assertThat(hero.isAffectedBySkill(VENGEANCE)).isTrue();
                });
            }));
        }
    }

    /** Ninety seconds after the last player has left, a monster stops thinking, but the world goes on for it. */
    @Nested
    @Order(3)
    class AsleepRegion {
        private static final int GREYCLAW_KUTUS = 25_001;
        private static final int KNORIKS = 22_857;
        private static final String PATROL_OF_KNORIKS = "knoriks_06";
        private static final int CURSE_OF_DESTRUCTION = 4_361;
        private static final int FAR_AWAY = 60_000;
        private static final Duration UNTIL_ALL_SLEEP = Duration.ofSeconds(95);

        @Test
        void raidBoss_shouldBeAtHomeHealingAndFreeOfDebuffs_afterThePlayersLeftIt() {
            StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                final double[] hp = new double[1];
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.MAGE, 900);
                    final NpcTemplate template = NpcData.getInstance().getTemplate(GREYCLAW_KUTUS);
                    final RaidBoss boss = fight.place("boss", new RaidBoss(template), 1);
                    boss.setSpawn(spawnAt(GREYCLAW_KUTUS, boss.getLocation()));
                    boss.setXYZ(800, 1, 0);
                    Health.setHp(boss, boss.getMaxHp() / 2.0);
                    SkillData.getInstance().getSkill(CURSE_OF_DESTRUCTION, 1).applyEffects(hero, boss);
                    assertThat(boss.isAffectedBySkill(CURSE_OF_DESTRUCTION)).isTrue();

                    hero.setXYZ(FAR_AWAY, 1, 0);
                });
                fight.play(UNTIL_ALL_SLEEP);

                fight.act(() -> {
                    final Creature boss = fight.creature("boss");
                    assertThat(boss.getWorldRegion().areNeighborsActive()).isFalse();
                    assertThat(boss.calculateDistance2D(1, 1, 0)).isLessThan(NpcConfig.MAX_DRIFT_RANGE);
                    hp[0] = boss.getCurrentHp();
                });
                fight.play(Duration.ofSeconds(30));

                fight.act(() -> {
                    assertThat(fight.creature("boss").getCurrentHp()).isGreaterThan(hp[0]);
                    fight.creature("hero").setXYZ(900, 1, 0);
                });
                fight.play(Duration.ofSeconds(3));

                fight.act(() -> {
                    final Creature boss = fight.creature("boss");
                    assertThat(boss.getWorldRegion().areNeighborsActive()).isTrue();
                    assertThat(boss.isAffectedBySkill(CURSE_OF_DESTRUCTION)).isFalse();
                });
            }));
        }

        @Test
        void patrol_shouldGoOnWalking_afterThePlayersLeftIt() {
            StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                final Location[] before = new Location[1];
                fight.act(() -> {
                    final Npc knoriks = fight.monster("knoriks", KNORIKS, 1);
                    knoriks.setXYZ(146_901, 116_472, -3_703);
                    knoriks.setSpawn(spawnAt(KNORIKS, knoriks.getLocation()));
                    fight.player("hero", PlayerClass.MAGE, 1).setXYZ(146_901, 115_000, -3_703);
                    WalkingManager.getInstance().startMoving(knoriks, PATROL_OF_KNORIKS);
                });
                fight.play(Duration.ofSeconds(2));
                fight.act(() -> fight.creature("hero").setXYZ(FAR_AWAY, 1, 0));
                fight.play(UNTIL_ALL_SLEEP.plusSeconds(10));

                fight.act(() -> {
                    final Creature knoriks = fight.creature("knoriks");
                    assertThat(knoriks.getWorldRegion().areNeighborsActive()).isFalse();
                    // As the movement of the server does for everybody on the way; a scene has none.
                    knoriks.updatePosition();
                    before[0] = new Location(knoriks);
                });
                fight.play(Duration.ofSeconds(10));

                fight.act(() -> {
                    final Creature knoriks = fight.creature("knoriks");
                    knoriks.updatePosition();
                    assertThat(knoriks.calculateDistance2D(before[0])).isGreaterThan(100);
                });
            }));
        }

        private static Spawn spawnAt(int npcId, ILocational place) {
            try {
                final Spawn spawn = new Spawn(npcId);
                spawn.setXYZ(place);
                return spawn;
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    /** A skill at more than {@code CrowdHit.AT_ONCE}: some are hit at once, the turn of the others comes later. */
    @Nested
    @Order(3)
    class CrowdHits {
        private static final int CROWD = 30;
        private static final int ANTHARAS_STUN = 4_106;
        private static final int MIGHT = 1_068;
        // It does nothing but damage: what hurts later would hide a blow that never came.
        private static final int BREATH_ATTACK = 4_110;

        @Test
        void hit_shouldHurtTheLastInTheQueue_whenTheBossDiesInTheSamePass() {
            atACrowdOfPlayers((fight, boss, crowd) -> {
                fight.act(() -> {
                    hit(boss, ANTHARAS_STUN, crowd);
                    assertThat(unhurt(crowd)).isNotEmpty();
                    boss.doDie(null);
                });
                fight.play(Duration.ofSeconds(3));

                fight.act(() -> assertThat(unhurt(crowd)).isEmpty());
            });
        }

        @Test
        void hit_shouldHurtTheLastInTheQueue_whenThePlayerDiedAndWentToTheVillage() {
            stage(fight -> {
                final List<Creature> crowd = new ArrayList<>();
                fight.act(() -> {
                    fight.player("hero", PlayerClass.MAGE, 1);
                    for (int i = 0; i < CROWD; i++) {
                        final Npc monster = fight.monster("monster" + i, 20 + i);
                        monster.disableCoreAI(true);
                        crowd.add(monster);
                    }
                });
                fight.act(() -> {
                    final Player hero = fight.creature("hero");
                    hit(hero, BREATH_ATTACK, crowd);
                    assertThat(unhurt(crowd)).isNotEmpty();
                    hero.doDie(null);
                    hero.teleToLocation(83_400, 147_943, -3_404);
                });
                fight.play(Duration.ofSeconds(3));

                fight.act(() -> assertThat(unhurt(crowd)).isEmpty());
            });
        }

        @Test
        void hit_shouldSpareTheRest_whenTheBossIsGone() {
            atACrowdOfPlayers((fight, boss, crowd) -> {
                final List<Creature> spared = new ArrayList<>();
                fight.act(() -> {
                    hit(boss, ANTHARAS_STUN, crowd);
                    spared.addAll(unhurt(crowd));
                    boss.deleteMe();
                });
                fight.play(Duration.ofSeconds(3));

                fight.act(() -> assertThat(unhurt(crowd)).isNotEmpty().containsExactlyElementsOf(spared));
            });
        }

        @Test
        void hit_shouldHurtAPlayerAtOnce_whenItLeavesBeforeItsTurn() {
            atACrowdOfPlayers((fight, boss, crowd) -> fight.act(() -> {
                hit(boss, ANTHARAS_STUN, crowd);
                final Creature last = crowd.getLast();
                assertThat(unhurt(crowd)).contains(last);

                MassWork.finish(last.controller());

                assertThat(unhurt(crowd)).isNotEmpty().doesNotContain(last);
            }));
        }

        @Test
        void hit_shouldSpareAPlayer_whenItWasTeleportedBeforeItsTurn() {
            atACrowdOfPlayers((fight, boss, crowd) -> {
                fight.act(() -> {
                    hit(boss, ANTHARAS_STUN, crowd);
                    crowd.getLast().setXYZ(5_000, 1, 0);
                    crowd.get(CROWD - 2).setXYZ(500, 1, 0);
                });
                fight.play(Duration.ofSeconds(3));

                fight.act(() -> assertThat(unhurt(crowd)).containsExactly(crowd.getLast()));
            });
        }

        @Test
        void hit_shouldLeaveTheNextShotCharged_whenItIsLoadedBeforeTheLastTurn() {
            atACrowdOfPlayers((fight, boss, crowd) -> {
                fight.act(() -> {
                    boss.setChargedShot(ShotType.SOULSHOTS, true);
                    hit(boss, ANTHARAS_STUN, crowd);
                    boss.setChargedShot(ShotType.SOULSHOTS, true);
                    boss.setChargedShot(ShotType.SPIRITSHOTS, false);
                });
                fight.play(Duration.ofSeconds(3));

                fight.act(() -> {
                    assertThat(unhurt(crowd)).isEmpty();
                    assertThat(boss.isChargedShot(ShotType.SOULSHOTS)).isTrue();
                    assertThat(boss.isChargedShot(ShotType.SPIRITSHOTS)).isFalse();
                });
            });
        }

        @Test
        void hit_shouldLeaveTheKillToTheOther_whenItComesBeforeTheTurn() {
            atACrowdOfPlayers((fight, boss, crowd) -> {
                final List<Creature> killers = new ArrayList<>();
                fight.act(() -> {
                    final Player other = fight.player("other", PlayerClass.WARRIOR, 10);
                    final Creature last = crowd.getLast();
                    Unkillable.end(last);
                    last.addListener(new ConsumerEventListener(
                            last,
                            EventType.ON_CREATURE_DEATH,
                            (OnCreatureDeath death) -> killers.add(death.attacker()),
                            this));
                    hit(boss, ANTHARAS_STUN, crowd);
                    assertThat(unhurt(crowd)).contains(last);

                    last.reduceCurrentHp(1_000_000, other, null);

                    assertThat(killers).containsExactly(other);
                });
            });
        }

        @Test
        void hit_shouldKnowWhereEachStood_whenTheFirstTurnMovesTheNext() {
            atACrowdOfPlayers((fight, boss, crowd) -> {
                // The arrival of the crowd has taken the share of its moment: the first is hit at once only later.
                fight.play(Duration.ofSeconds(1));
                fight.act(() -> {
                    final Creature first = crowd.getFirst();
                    Unkillable.end(first);
                    Health.setHp(first, 1);
                    first.addListener(new ConsumerEventListener(
                            first,
                            EventType.ON_CREATURE_DEATH,
                            (OnCreatureDeath _) -> crowd.get(1).setXYZ(5_000, 1, 0),
                            this));
                    hit(boss, BREATH_ATTACK, crowd);
                    assertThat(first.isDead()).isTrue();
                });
                fight.play(Duration.ofSeconds(3));

                fight.act(() -> assertThat(unhurt(crowd)).containsExactly(crowd.get(1)));
            });
        }

        @ParameterizedTest
        @ValueSource(booleans = {false, true})
        void hit_shouldDoNothingToTheCasterItself_whenItDiedBeforeTheEnd(boolean dies) {
            atACrowdOfPlayers((fight, boss, crowd) -> {
                final List<Creature> given = new ArrayList<>();
                final Skill skill = new Skill(
                        new StatSet(Map.of("skill_id", 1_000_000, "level", 1, "operateType", SkillOperateType.A1)));
                skill.addEffect(EffectScope.SELF, new AbstractEffect(new StatSet(Map.of("name", "self")), null) {
                    @Override
                    public boolean isInstant() {
                        return true;
                    }

                    @Override
                    public void onStart(Creature effector, Creature effected, Skill skill) {
                        given.add(effected);
                    }
                });
                fight.act(() -> {
                    Hits.hit(boss, skill, new ArrayList<>(crowd));
                    assertThat(given).isEmpty();
                    if (dies) {
                        boss.doDie(null);
                    }
                });
                fight.play(Duration.ofSeconds(3));

                assertThat(given).isEqualTo(dies ? List.of() : List.of(boss));
            });
        }

        @Test
        void hit_shouldGiveTheBuffToAll_whenMoreThanThatManyAreHelped() {
            atACrowdOfPlayers((fight, _, crowd) -> {
                fight.act(() -> hit(crowd.getFirst(), MIGHT, crowd));
                fight.play(Duration.ofSeconds(3));

                fight.act(() -> assertThat(crowd).allMatch(player -> player.isAffectedBySkill(MIGHT)));
            });
        }

        private void atACrowdOfPlayers(AtACrowd scene) {
            stage(fight -> {
                final List<Creature> crowd = new ArrayList<>();
                fight.act(() -> {
                    fight.monster("boss", 1).disableCoreAI(true);
                    for (int i = 0; i < CROWD; i++) {
                        final Creature player = fight.player("player" + i, PlayerClass.WARRIOR, 20 + i);
                        Unkillable.begin(player);
                        crowd.add(player);
                    }
                });
                scene.play(fight, fight.creature("boss"), crowd);
            });
        }

        // Each piece takes half of what an interval has for all.
        private void stage(Consumer<RecordedFight> scene) {
            StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                final long[] nanos = new long[1];
                final MassWork before = MassWork.swap(new MassWork(() -> nanos[0] += 3_000_000));
                try {
                    scene.accept(fight);
                    // The rest of the queue, before it is another one again.
                    fight.play(Duration.ofSeconds(3));
                } finally {
                    MassWork.swap(before);
                }
            }));
        }

        private static void hit(Creature caster, int skillId, List<Creature> crowd) {
            Hits.hit(caster, SkillData.getInstance().getSkill(skillId, 1), new ArrayList<>(crowd));
        }

        private static List<Creature> unhurt(List<Creature> crowd) {
            return crowd.stream()
                    .filter(creature -> creature.getCurrentHp() >= creature.getMaxHp())
                    .toList();
        }

        @FunctionalInterface
        private interface AtACrowd {
            void play(RecordedFight fight, Creature boss, List<Creature> crowd);
        }
    }

    @Nested
    @Order(3)
    class ValuesOfScripts {
        /** Two scripts that share a name would overwrite what the other one has stored. */
        @ParameterizedTest(name = "{0}")
        @ValueSource(classes = {CharacterValue.class, ServerValue.class})
        void names_shouldBeThoseOfOneValueEach(Class<?> kind) {
            assertThat(names(kind)).hasSizeGreaterThan(10).doesNotHaveDuplicates();
        }

        /** The rows a new database begins with are named by hand: Hellbound is open by two of them. */
        @Test
        void storedValues_shouldAllBeOnesAScriptAsksFor() {
            final Set<ScriptValueName> stored = StatCalculation.onLoop(() -> {
                final Object values = ReflectionTestUtils.getField(ServerValues.class, "current");
                return ((ScriptValues) ReflectionTestUtils.getField(values, "values"))
                        .byName()
                        .keySet();
            });

            assertThat(stored).contains(new ScriptValueName("HellboundEngine", "level"));
            assertThat(names(ServerValue.class)).containsAll(stored);
        }

        private static List<Object> names(Class<?> kind) {
            return StatCalculation.onLoop(() -> new ClassFileImporter()
                    .importPackages("app.l2nx.highfive.scripts", "app.l2nx.highfive.hellbound").stream()
                            .filter(type -> type.getMethodCallsFromSelf().stream()
                                    .anyMatch(call -> call.getTargetOwner().isEquivalentTo(kind)
                                            && call.getName().equals("named")))
                            .flatMap(type -> Arrays.stream(type.reflect().getDeclaredFields()))
                            .filter(field -> field.accessFlags().contains(AccessFlag.STATIC))
                            .map(field -> ReflectionTestUtils.getField(field.getDeclaringClass(), field.getName()))
                            .flatMap(ValuesOfScripts::each)
                            .filter(kind::isInstance)
                            .map(value -> ReflectionTestUtils.getField(value, "name"))
                            .toList());
        }

        private static Stream<?> each(Object field) {
            return switch (field) {
                case Collection<?> several -> several.stream();
                case Map<?, ?> several -> several.values().stream();
                case null -> Stream.empty();
                default -> Stream.of(field);
            };
        }
    }

    /** What a class gives follows the level, and the client is shown all of it at once. */
    @Nested
    @Order(3)
    class SkillsOfTheClass {
        private static final int EXPERTISE = 239;
        private static final int WAR_CRY = 78;
        private static final int POWER_SMASH = 255;
        private static final int PROMINENCE = 1_230;
        private static final int CLAN_BODY = 370;
        private static final int LONG_RANGE_SHOT = 113;
        private static final int DUAL_WEAPON_MASTERY = 144;
        private static final int DIVINE_WARRIOR = 312;
        private static final int AURON = 30_010;

        private static void learn(Player player, int skill, int level) {
            LearnedSkills.learn(player, SkillData.getInstance().getSkill(skill, level));
        }

        private static int learned(RecordedFight fight, int skill) {
            final int[] level = new int[1];
            fight.act(() -> level[0] = Skills.levelFrom(fight.creature("hero"), SkillSource.LEARNED, skill));
            return level[0];
        }

        private static void goToLevel(RecordedFight fight, int level) {
            fight.act(() -> {
                final Player hero = fight.creature("hero");
                hero.getStat().addLevel((byte) (level - hero.getLevel()));
            });
        }

        /** Each skill of the last list as the client reads it: id, level, whether it is grey, whether it can be enchanted. */
        private static Map<Integer, String> shown(List<String> lines) {
            final String list = lines.stream()
                    .filter(line -> line.contains(" hero gets 5f"))
                    .map(line -> line.substring(line.indexOf(" gets 5f") + " gets 5f".length()))
                    .reduce((_, last) -> last)
                    .orElseThrow();
            final ByteBuf body = Unpooled.wrappedBuffer(ByteBufUtil.decodeHexDump(list));
            final Map<Integer, String> skills = new TreeMap<>();
            for (int left = body.readIntLE(); left > 0; left--) {
                final boolean passive = body.readIntLE() != 0;
                final int level = body.readIntLE();
                final int id = body.readIntLE();
                final boolean grey = body.readByte() != 0;
                final boolean enchantable = body.readByte() != 0;
                skills.put(
                        id,
                        level
                                + (passive ? " passive" : "")
                                + (grey ? " grey" : "")
                                + (enchantable ? " enchantable" : ""));
            }
            return skills;
        }

        private List<String> played(PlayerClass playerClass, Consumer<RecordedFight> scene) {
            return StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                fight.act(() -> fight.player("hero", playerClass, 1));
                fight.play(Duration.ofSeconds(1));
                fight.record();
                scene.accept(fight);
                fight.play(Duration.ofSeconds(1));
            }));
        }

        @Test
        void skill_shouldComeWithTheLevel_andGoWithIt() {
            played(PlayerClass.WARRIOR, fight -> {
                fight.act(() -> {
                    learn(fight.creature("hero"), WAR_CRY, 1);
                    learn(fight.creature("hero"), POWER_SMASH, 15);
                });

                goToLevel(fight, 41);
                assertThat(learned(fight, EXPERTISE)).isEqualTo(2);
                goToLevel(fight, 52);
                assertThat(learned(fight, EXPERTISE)).isEqualTo(3);

                goToLevel(fight, 39);
                assertThat(learned(fight, EXPERTISE)).isEqualTo(1);

                goToLevel(fight, 27);
                assertThat(learned(fight, POWER_SMASH)).isEqualTo(15);
                goToLevel(fight, 26);
                assertThat(learned(fight, POWER_SMASH)).isEqualTo(12);

                goToLevel(fight, 11);
                assertThat(learned(fight, WAR_CRY)).isEqualTo(1);
                goToLevel(fight, 10);
                assertThat(learned(fight, WAR_CRY)).isZero();
            });
        }

        @Test
        void automaticSkill_shouldBeOfTheHighestStep_whenSeveralAreDueAtOnce() {
            played(PlayerClass.WARRIOR, fight -> {
                fight.act(() -> LearnedSkills.forget(fight.creature("hero"), EXPERTISE));

                goToLevel(fight, 84);

                assertThat(learned(fight, EXPERTISE)).isEqualTo(7);
            });
        }

        @Test
        void list_shouldBeShownOnce_howeverManySkillsChange() {
            final List<String> lines = played(
                    PlayerClass.WARRIOR,
                    fight -> fight.act(() -> {
                        final Player hero = fight.creature("hero");
                        RankChanges.setNoble(hero, true);
                        RankChanges.setHero(hero, true);
                        RankChanges.setNoble(hero, false);
                        RankChanges.setHero(hero, false);
                    }));

            assertThat(lines).filteredOn(line -> line.contains(" hero gets 5f")).hasSize(1);
        }

        @Test
        @SuppressWarnings("unchecked")
        void list_shouldTellWhatCanBeEnchanted_andWhatTheClanHoldsBack() {
            final List<String> lines = played(
                    PlayerClass.SORCERER,
                    fight -> fight.act(() -> {
                        final Player hero = fight.creature("hero");
                        Deaths.clanOf(hero, 1_001, -1);
                        learn(hero, PROMINENCE, 28);
                        learn(hero, LONG_RANGE_SHOT, 1);
                        Skills.add(
                                hero, SkillSource.CLAN, SkillData.getInstance().getSkill(CLAN_BODY, 1));
                        ((ContextCommandHandler<Player, ShowSkills>)
                                        context.getBean(ShowSkills.class.getPackageName() + ".ShowSkillsHandler"))
                                .handle(hero, new ShowSkills());
                    }));

            assertThat(shown(lines))
                    .containsEntry(PROMINENCE, "28 enchantable")
                    .containsEntry(LONG_RANGE_SHOT, "1 passive")
                    .containsEntry(CLAN_BODY, "1 passive grey");
        }

        @Test
        void list_shouldHoldOnlyWhatWorks_inATransformation() {
            final Set<Integer> ofTheShape = new HashSet<>();
            final List<String> lines = played(
                    PlayerClass.TITAN,
                    fight -> fight.act(() -> {
                        final Player hero = fight.creature("hero");
                        learn(hero, WAR_CRY, 1);
                        learn(hero, LONG_RANGE_SHOT, 1);
                        TransformData.getInstance().transformPlayer(DIVINE_WARRIOR, hero);
                        Skills.from(hero, SkillSource.TRANSFORMATION).values().stream()
                                .filter(skill -> !skill.isPassive())
                                .forEach(skill -> ofTheShape.add(skill.getDisplayId()));
                    }));

            assertThat(ofTheShape).isNotEmpty().doesNotContain(WAR_CRY);
            final Map<Integer, String> shown = shown(lines);
            assertThat(shown).containsEntry(LONG_RANGE_SHOT, "1 passive");
            assertThat(shown.entrySet())
                    .filteredOn(skill -> !skill.getValue().contains("passive"))
                    .extracting(Map.Entry::getKey)
                    .containsExactlyInAnyOrderElementsOf(ofTheShape);
        }

        @Test
        void trainer_shouldTeachTheClassThatWasAskedFor_untilTheClassInPlayChanges() {
            final List<String> lines = played(PlayerClass.GLADIATOR, fight -> {
                fight.act(() -> {
                    final Player hero = fight.creature("hero");
                    final SkillLearning learning = SkillLearning.getInstance();
                    final Trainer auron = fight.place(
                            "auron", new Trainer(NpcData.getInstance().getTemplate(AURON)), 20);

                    Folk.showSkillList(hero, auron, PlayerClass.WARRIOR);
                    assertThat(learning.trainerOf(hero, SkillTreeKind.CLASS)).isSameAs(auron);
                    assertThat(learning.offered(hero, SkillTreeKind.CLASS, WAR_CRY, 1))
                            .isNotNull();
                    assertThat(learning.offered(hero, SkillTreeKind.CLASS, DUAL_WEAPON_MASTERY, 1))
                            .isNull();

                    Folk.showSkillList(hero, auron, PlayerClass.GLADIATOR);
                    assertThat(learning.offered(hero, SkillTreeKind.CLASS, DUAL_WEAPON_MASTERY, 1))
                            .isNotNull();

                    assertThat(Subclasses.add(hero, PlayerClass.SORCERER.getId()))
                            .isTrue();
                    assertThat(learning.trainerOf(hero, SkillTreeKind.CLASS)).isNull();
                });
            });

            assertThat(lines).filteredOn(line -> line.contains(" hero gets 90")).hasSize(2);
        }
    }

    /** A player who sits, who watches from outside, who has fallen with a charm. */
    @Nested
    @Order(3)
    class StanceOfThePlayer {
        private static final int WATCHED = 3_000;

        private List<String> played(Consumer<RecordedFight> scene) {
            return StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                fight.act(() -> fight.player("hero", PlayerClass.WARRIOR, 1));
                fight.play(Duration.ofSeconds(1));
                fight.record();
                scene.accept(fight);
            }));
        }

        private static boolean sits(RecordedFight fight) {
            final boolean[] sits = new boolean[1];
            fight.act(() -> sits[0] = Seats.isSitting(fight.<Player>creature("hero")));
            return sits[0];
        }

        private static void press(RecordedFight fight) {
            fight.act(() -> Seats.sitOrStand(fight.creature("hero")));
        }

        private static int storedX(RecordedFight fight) {
            final int[] x = new int[1];
            fight.act(() -> x[0] = fight.<Player>creature("hero").characterRow().x());
            return x[0];
        }

        @Test
        void player_shouldSitAtOnce_andStandOnlyWhenTheAnimationIsOver() {
            played(fight -> {
                press(fight);
                assertThat(sits(fight)).isTrue();
                fight.play(Duration.ofSeconds(3));

                press(fight);
                assertThat(sits(fight)).as("on the way up").isTrue();
                fight.play(Duration.ofSeconds(3));
                assertThat(sits(fight)).isFalse();
            });
        }

        @Test
        void player_shouldDoWhatWasAskedForLast_whenTheAnimationIsOver() {
            played(fight -> {
                press(fight);
                press(fight);
                assertThat(sits(fight)).isTrue();

                fight.play(Duration.ofSeconds(6));

                assertThat(sits(fight)).isFalse();
            });
        }

        @Test
        void observer_shouldBeStoredWhereTheyWere_andComeBackThere() {
            played(fight -> {
                fight.act(() -> {
                    final Player hero = fight.creature("hero");
                    Observations.begin(hero, new Location(WATCHED, 1, 0));
                    hero.onTeleported();
                    assertThat(Observers.isObserver(hero)).isTrue();
                    assertThat(hero.getX()).isGreaterThan(WATCHED - 200);
                });
                assertThat(storedX(fight)).isEqualTo(1);

                fight.act(() -> {
                    final Player hero = fight.creature("hero");
                    Observations.end(hero);
                    hero.onTeleported();
                    assertThat(Observers.isObserver(hero)).isFalse();
                    assertThat(hero.getX()).isEqualTo(1);
                });
                assertThat(storedX(fight)).isEqualTo(1);
            });
        }

        @Test
        void charmOfCourage_shouldBeSpentByTheDeath() {
            played(fight -> {
                fight.act(() -> {
                    final Player hero = fight.creature("hero");
                    Resurrections.takeCharm(hero);
                    assertThat(StatusIconsShown.of(hero).charmOfCourage()).isTrue();

                    hero.doDie(null);

                    assertThat(StatusIconsShown.of(hero).charmOfCourage()).isFalse();
                });
            });
        }

        @Test
        void fallen_shouldHaveNoWayToAVillage_whereTheirMatchBringsThemBack() {
            played(fight -> {
                fight.act(() -> RestartPoints.close(fight.<Player>creature("hero")));
                fight.act(() -> fight.<Player>creature("hero").doDie(null));
                fight.send("hero", "7d 00000000");
                fight.play(Duration.ofSeconds(1));
                fight.act(() ->
                        assertThat(fight.<Player>creature("hero").isDead()).isTrue());

                // The end of the match takes them out, and the way is offered where they arrive.
                fight.act(() -> {
                    final Player hero = fight.creature("hero");
                    hero.teleToLocation(new Location(WATCHED, 1, 0));
                    RestartPoints.reopen(hero);
                    hero.onTeleported();
                });
                fight.send("hero", "7d 00000000");
                fight.play(Duration.ofSeconds(1));
                fight.act(() -> assertThat(fight.<Player>creature("hero").isTeleporting()
                                || !fight.<Player>creature("hero").isDead())
                        .isTrue());
            });
        }
    }

    /** A character that hunts by itself, with its player and without. */
    @Nested
    @Order(3)
    class HuntOfTheCharacter {
        private static final int ATTACK = 2;

        private static boolean aimsAtTheMonster(RecordedFight fight) {
            return fight.<Player>creature("hero").getTarget() == fight.creature("monster");
        }

        /** One scene: the hunts of all players share a timer, which is of the loop it was begun on. */
        @Test
        void character_shouldHuntByItself_untilItIsToldToStop_andGoOnWithoutItsPlayer() {
            final boolean enabled = AutoPlayConfig.ENABLE_AUTO_PLAY;
            final boolean kept = OfflinePlayConfig.RESTORE_AUTO_PLAY_OFFLINERS;
            AutoPlayConfig.ENABLE_AUTO_PLAY = true;
            OfflinePlayConfig.RESTORE_AUTO_PLAY_OFFLINERS = true;
            try {
                StatCalculation.onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 1, fight -> {
                    fight.act(() -> {
                        fight.player("hero", PlayerClass.WARRIOR, 1);
                        Unkillable.begin(fight.monster("monster", 100));
                    });
                    fight.play(Duration.ofSeconds(1));
                    fight.act(() -> {
                        final Player hero = fight.creature("hero");
                        AutoPlayChoices.useOf(hero).addAutoAction(ATTACK);
                        AutoPlayTaskManager.getInstance().startAutoPlay(hero);
                        assertThat(AutoPlayers.isPlaying(hero)).isTrue();
                    });

                    fight.playUntil(() -> aimsAtTheMonster(fight)
                            && fight.<Player>creature("hero").isAttackingNow());

                    fight.act(() -> {
                        final Player hero = fight.creature("hero");
                        AutoPlayTaskManager.getInstance().stopAutoPlay(hero);
                        assertThat(AutoPlayers.isPlaying(hero)).isFalse();
                        hero.setTarget(null);
                        hero.getAI().setIntentionIdle();
                    });
                    fight.play(Duration.ofSeconds(2));
                    fight.act(() -> assertThat(aimsAtTheMonster(fight)).isFalse());

                    fight.act(() -> {
                        final Player hero = fight.creature("hero");
                        AutoPlayTaskManager.getInstance().startAutoPlay(hero);
                        assertThat(OfflinePlays.settingRowsOf(hero)).isEmpty();
                        OfflinePlays.leave(hero);
                        assertThat(hero.isInOfflineMode()).isTrue();
                        assertThat(OfflinePlays.settingRowsOf(hero)).hasSize(1);
                    });
                    fight.playUntil(() -> aimsAtTheMonster(fight)
                            && fight.<Player>creature("hero").isAttackingNow());

                    // As its owner does who selects it again.
                    fight.act(() -> OfflinePlays.end(fight.<Player>creature("hero")));
                    fight.play(Duration.ofSeconds(1));
                    fight.act(() -> {
                        final Player hero = fight.creature("hero");
                        assertThat(AutoPlayers.isPlaying(hero)).isFalse();
                        assertThat(OfflinePlays.settingRowsOf(hero)).isEmpty();
                    });
                }));
            } finally {
                AutoPlayConfig.ENABLE_AUTO_PLAY = enabled;
                OfflinePlayConfig.RESTORE_AUTO_PLAY_OFFLINERS = kept;
            }
        }
    }

    /** What of a character comes back with the next login, and what keeps them from leaving. */
    @Nested
    @Order(3)
    class ComingBack {
        private void played(Consumer<RecordedFight> scene) {
            StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                fight.act(() -> fight.player("hero", PlayerClass.WARRIOR, 1));
                fight.play(Duration.ofSeconds(1));
                scene.accept(fight);
            }));
        }

        private static Faction storedFaction(RecordedFight fight) {
            final Faction[] faction = new Faction[1];
            fight.act(() ->
                    faction[0] = fight.<Player>creature("hero").characterRow().faction());
            return faction[0];
        }

        private static boolean mayLeave(RecordedFight fight) {
            final boolean[] may = new boolean[1];
            fight.act(() -> may[0] = fight.<Player>creature("hero").canLogout());
            return may[0];
        }

        /** What is worn and the effects raise the maximums on the way in, and the values with them or not. */
        @Test
        void vitals_shouldBeThoseOfTheLogout_howeverTheyChangeOnTheWayIn() {
            played(fight -> {
                fight.act(() -> {
                    final Player hero = fight.creature("hero");
                    Health.setHp(hero, 500);
                    Health.setMp(hero, 200);
                    Health.setCp(hero, 100);
                });
                fight.act(() -> {
                    fight.reenter("hero", StatScenario::saved);
                    final Player hero = fight.creature("hero");
                    Health.setHp(hero, 1);
                    Health.setMp(hero, 1);
                    Health.setCp(hero, 1);
                    hero.onPlayerEnter();
                });

                fight.play(Duration.ofMillis(400));

                fight.act(() -> {
                    final Player hero = fight.creature("hero");
                    assertThat(hero.getCurrentHp()).isBetween(499.0, 550.0);
                    assertThat(hero.getCurrentMp()).isBetween(199.0, 230.0);
                    assertThat(hero.getCurrentCp()).isBetween(99.0, 150.0);
                });
            });
        }

        @Test
        void faction_shouldBeStoredAndComeBack() {
            played(fight -> {
                assertThat(storedFaction(fight)).isNull();

                fight.act(() -> FactionSides.join(fight.creature("hero"), Faction.GOOD));
                assertThat(storedFaction(fight)).isEqualTo(Faction.GOOD);

                fight.act(() -> FactionSides.join(fight.creature("hero"), Faction.EVIL));
                fight.act(() -> fight.reenter("hero", StatScenario::saved));
                assertThat(storedFaction(fight)).isEqualTo(Faction.EVIL);
            });
        }

        @Test
        void eventPlayer_shouldStay_untilTheEventLetsThemGo() {
            played(fight -> {
                assertThat(mayLeave(fight)).isTrue();

                fight.act(() -> EventPlayers.register(fight.creature("hero")));
                assertThat(mayLeave(fight)).as("registered").isFalse();

                fight.act(() -> EventPlayers.enter(fight.creature("hero")));
                assertThat(mayLeave(fight)).as("on the event").isFalse();

                fight.act(() -> EventPlayers.leave(fight.creature("hero")));
                assertThat(mayLeave(fight)).isTrue();
            });
        }
    }

    /** What a player is in the olympiad, from the port to the arena until they are back. */
    @Nested
    @Order(3)
    class MatchOfTheOlympiad {
        private static final int STADIUM = 0;
        private static final String OUTSIDE = "fe7c0000";
        private static final String FIGHTS = "fe7c0002";
        private static final String WATCHES = "fe7c0003";
        private static final String POINTS = "olympiad_points";
        private static final String WON = "competitions_won";
        private static final String LOST = "competitions_lost";

        private static StatSet noble(Player player) {
            final StatSet stats = new StatSet();
            stats.set("class_id", player.getPlayerClass().getId());
            stats.set(POINTS, 30);
            for (String count : List.of(
                    "competitions_done",
                    WON,
                    LOST,
                    "competitions_drawn",
                    "competitions_done_week",
                    "competitions_done_week_classed",
                    "competitions_done_week_non_classed",
                    "competitions_done_week_team")) {
                stats.set(count, 0);
            }
            ReflectionTestUtils.invokeMethod(Olympiad.getInstance(), "addNobleStats", player.getObjectId(), stats);
            return stats;
        }

        /** Two nobles are drawn for a match; the wait in the town is cut to a second. */
        @SuppressWarnings("unchecked")
        private List<String> match(BiConsumer<RecordedFight, List<StatSet>> scene) {
            final int wait = OlympiadConfig.OLYMPIAD_WAIT_TIME;
            try {
                OlympiadConfig.OLYMPIAD_WAIT_TIME = 1;
                return StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                    final List<StatSet> nobles = new ArrayList<>();
                    fight.record();
                    fight.act(() -> {
                        final Player hero = fight.player("hero", PlayerClass.DUELIST, 1);
                        final Player rival = fight.player("rival", PlayerClass.DUELIST, 40);
                        nobles.add(noble(hero));
                        nobles.add(noble(rival));
                    });
                    toTheArena(fight);
                    scene.accept(fight, nobles);
                    fight.play(Duration.ofSeconds(45));
                    fight.require("the stadium is free", () -> !task().isRunning());
                    // They are no characters of the database, so nothing of them can be stored.
                    fight.act(() -> {
                        final Map<Integer, StatSet> known = (Map<Integer, StatSet>)
                                ReflectionTestUtils.getField(Olympiad.getInstance(), "nobleStats");
                        known.values().removeAll(nobles);
                    });
                }));
            } finally {
                OlympiadConfig.OLYMPIAD_WAIT_TIME = wait;
            }
        }

        private static void toTheArena(RecordedFight fight) {
            fight.act(() -> {
                final Participant[] opponents = {
                    new Participant(fight.creature("hero"), 1), new Participant(fight.creature("rival"), 2)
                };
                task().attachGame(gameOf(opponents));
            });
            arrive(fight);
        }

        /** Both are sent somewhere, and their clients say that they are there. */
        private static void arrive(RecordedFight fight) {
            fight.playUntil(() -> fight.<Player>creature("rival").isTeleporting());
            fight.act(() -> {
                fight.<Player>creature("hero").onTeleported();
                fight.<Player>creature("rival").onTeleported();
            });
        }

        private static void strikeTheRivalDown(RecordedFight fight) {
            fight.act(() -> {
                final Player rival = fight.creature("rival");
                Health.setCp(rival, 0);
                Damage.strike(rival, rival.getMaxHp() + 1, fight.<Player>creature("hero"), null);
            });
            fight.play(Duration.ofSeconds(3));
        }

        private static int buffsLeft(RecordedFight fight) {
            final int[] left = new int[1];
            fight.act(() -> left[0] = OlympiadMatches.buffsLeft(fight.creature("hero")));
            return left[0];
        }

        private static OlympiadGameTask task() {
            return OlympiadGameManager.getInstance().getOlympiadTask(STADIUM);
        }

        private static AbstractOlympiadGame gameOf(Participant[] opponents) {
            try {
                final Constructor<OlympiadGameNonClassed> game =
                        OlympiadGameNonClassed.class.getDeclaredConstructor(int.class, Participant[].class);
                game.setAccessible(true);
                return game.newInstance(STADIUM, opponents);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        private static boolean mayStrike(RecordedFight fight) {
            final boolean[] may = new boolean[1];
            fight.act(() -> may[0] = Hostility.attacksOnClick(fight.creature("hero"), fight.<Player>creature("rival")));
            return may[0];
        }

        private static List<String> modes(List<String> lines, String name) {
            return lines.stream()
                    .filter(line -> line.contains(" " + name + " gets fe7c00"))
                    .map(line -> line.substring(line.indexOf("fe7c00")))
                    .toList();
        }

        @Test
        void rivals_shouldFightFromTheStartOn_andBeBackAfterwards() {
            final List<StatSet> results = new ArrayList<>();
            final List<String> lines = match((fight, nobles) -> {
                results.addAll(nobles);
                assertThat(mayStrike(fight)).as("before the start").isFalse();

                fight.play(Duration.ofSeconds(80));
                assertThat(mayStrike(fight)).as("after the start").isTrue();

                strikeTheRivalDown(fight);
            });

            assertThat(modes(lines, "hero")).containsExactly(FIGHTS, OUTSIDE);
            assertThat(modes(lines, "rival")).containsExactly(FIGHTS, OUTSIDE);
            assertThat(results.getFirst().getInt(WON)).isEqualTo(1);
            assertThat(results.getLast().getInt(LOST)).isEqualTo(1);
            assertThat(results.getFirst().getInt(POINTS)).isGreaterThan(30);
            assertThat(results.getLast().getInt(POINTS)).isLessThan(30);
        }

        @Test
        void nextMatch_shouldGiveAllBuffsAgain() {
            match((fight, _) -> {
                final int all = OlympiadConfig.OLYMPIAD_MAX_BUFFS;
                assertThat(buffsLeft(fight)).isEqualTo(all);
                fight.act(() -> OlympiadMatches.useBuff(fight.creature("hero")));
                assertThat(buffsLeft(fight)).isEqualTo(all - 1);
                fight.play(Duration.ofSeconds(80));
                strikeTheRivalDown(fight);
                arrive(fight);
                fight.play(Duration.ofSeconds(2));
                assertThat(buffsLeft(fight)).isZero();

                toTheArena(fight);

                assertThat(buffsLeft(fight)).isEqualTo(all);
                fight.play(Duration.ofSeconds(80));
                strikeTheRivalDown(fight);
            });
        }

        @Test
        void match_shouldBeLost_byWhoLeavesTheGame() {
            final List<StatSet> results = new ArrayList<>();
            match((fight, nobles) -> {
                results.addAll(nobles);
                fight.play(Duration.ofSeconds(80));

                fight.act(() -> OlympiadManager.getInstance().removeDisconnectedCompetitor(fight.creature("rival")));
                fight.play(Duration.ofSeconds(3));
            });

            assertThat(results.getFirst().getInt(WON)).isEqualTo(1);
            assertThat(results.getLast().getInt(LOST)).isEqualTo(1);
        }

        @Test
        void spectator_shouldWatch_untilTheyLeave() {
            final List<String> lines =
                    StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                        fight.act(() -> fight.player("hero", PlayerClass.DUELIST, 1));
                        fight.record();
                        fight.act(() -> {
                            final Player hero = fight.creature("hero");
                            Spectators.enter(hero, new Location(300, 1, 0), STADIUM, 0);
                            hero.onTeleported();
                            Spectators.leave(hero);
                            hero.onTeleported();
                            // Whoever watches nothing leaves nothing.
                            Spectators.leave(hero);
                        });
                    }));

            assertThat(modes(lines, "hero")).containsExactly(WATCHES, OUTSIDE);
        }
    }

    /** The server keeps the last place a player has come to by a free way, and leads or judges them by it. */
    @Nested
    @Order(3)
    class PlaceOfThePlayer {
        private static final int BEHIND_THE_FENCE = 120;
        private static final int AURON = 30_010;
        private static final String CORRECTED = " hero gets 79";

        private List<String> played(Consumer<RecordedFight> scene) {
            return StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                fight.act(() -> fight.player("hero", PlayerClass.WARRIOR, 1));
                fight.play(Duration.ofSeconds(1));
                fight.record();
                scene.accept(fight);
            }));
        }

        private void report(RecordedFight fight, int x) {
            fight.act(() -> handler(ReportPosition.class)
                    .handle(
                            fight.creature("hero"),
                            ReportPosition.builder().x(x).y(1).z(0).build()));
        }

        private void click(RecordedFight fight, int x) {
            fight.act(() -> {
                final Player hero = fight.creature("hero");
                handler(MoveTo.class)
                        .handle(
                                hero,
                                MoveTo.builder()
                                        .targetX(x)
                                        .targetY(1)
                                        .originX(hero.getX())
                                        .originY(hero.getY())
                                        .originZ(hero.getZ())
                                        .input(MoveInput.MOUSE)
                                        .build());
            });
        }

        @SuppressWarnings("unchecked")
        private <C extends Command> ContextCommandHandler<Player, C> handler(Class<C> command) {
            return (ContextCommandHandler<Player, C>)
                    context.getBean(command.getPackageName() + "." + command.getSimpleName() + "Handler");
        }

        private static boolean moves(RecordedFight fight) {
            final boolean[] moves = new boolean[1];
            fight.act(() -> moves[0] = fight.<Player>creature("hero").isMoving());
            return moves[0];
        }

        private static int place(RecordedFight fight) {
            final int[] x = new int[1];
            fight.act(() -> x[0] = fight.<Player>creature("hero").getX());
            return x[0];
        }

        /** Between the first place of the hero and the one behind it. */
        private static void fenced(RecordedFight fight, Runnable scene) {
            final Fence[] fence = new Fence[1];
            fight.act(() -> fence[0] = FenceData.getInstance().spawnFence(60, 1, 0, 20, 400, 1, 0, FenceState.CLOSED));
            try {
                scene.run();
            } finally {
                fight.act(() -> {
                    FenceData.getInstance().removeFence(fence[0]);
                    fence[0].decayMe();
                });
            }
        }

        @Test
        void click_shouldLeadBack_whoHasPassedAFenceSinceTheLastPlace() {
            played(fight -> {
                report(fight, 1);
                fenced(fight, () -> {
                    fight.act(() -> fight.<Player>creature("hero").setXYZ(BEHIND_THE_FENCE, 1, 0));

                    click(fight, 400);

                    assertThat(moves(fight)).isFalse();
                    assertThat(place(fight)).isEqualTo(1);

                    click(fight, -400);
                    assertThat(moves(fight)).isTrue();
                });
            });
        }

        @Test
        void click_shouldBeFollowed_whoHasComeBehindAFenceByATeleport() {
            played(fight -> {
                report(fight, 1);
                fenced(fight, () -> {
                    fight.act(() -> {
                        final Player hero = fight.creature("hero");
                        hero.teleToLocation(new Location(BEHIND_THE_FENCE, 1, 0));
                        hero.onTeleported();
                    });
                    final int arrival = place(fight);
                    assertThat(arrival).isGreaterThan(80);

                    click(fight, 400);

                    assertThat(moves(fight)).isTrue();
                    assertThat(place(fight)).isGreaterThanOrEqualTo(arrival);
                });
            });
        }

        @Test
        void whoIsOutOfTheWorld_shouldComeBackToTheLastPlace() {
            played(fight -> {
                report(fight, 1);

                fight.act(() -> {
                    final Player hero = fight.creature("hero");
                    hero.setXYZ(BEHIND_THE_FENCE, 1, 0);
                    World.disposeOutOfBoundsObject(hero);
                });

                assertThat(place(fight)).isEqualTo(1);
            });
        }

        @Test
        void report_shouldNotBeJudged_whileTheClientStillFlies() {
            final List<String> flying = played(fight -> {
                fight.act(() ->
                        Flights.show(fight.creature("hero"), new Location(BEHIND_THE_FENCE, 1, 0), FlyType.CHARGE));
                report(fight, 900);
            });
            assertThat(flying).noneMatch(line -> line.contains(CORRECTED));

            final List<String> landed = played(fight -> {
                fight.act(() ->
                        Flights.show(fight.creature("hero"), new Location(BEHIND_THE_FENCE, 1, 0), FlyType.CHARGE));
                report(fight, 900);
                fight.play(Duration.ofMillis(200));
                report(fight, 900);
            });
            assertThat(landed).anyMatch(line -> line.contains(CORRECTED));
        }

        @Test
        void report_shouldNotBeJudged_inASecondFlightRightAfterTheFirst() {
            final List<String> lines = played(fight -> {
                fight.act(() ->
                        Flights.show(fight.creature("hero"), new Location(BEHIND_THE_FENCE, 1, 0), FlyType.CHARGE));
                report(fight, 900);
                fight.play(Duration.ofMillis(50));
                fight.act(() -> Flights.show(fight.creature("hero"), new Location(300, 1, 0), FlyType.CHARGE));
                fight.play(Duration.ofMillis(50));
                report(fight, 900);
            });

            assertThat(lines).noneMatch(line -> line.contains(CORRECTED));
        }

        @Test
        void click_shouldBeRefusedForAWhile_afterAWordWithAnNpc_whenTheServerWantsIt() {
            final int asSet = PlayerConfig.PLAYER_MOVEMENT_BLOCK_TIME;
            try {
                PlayerConfig.PLAYER_MOVEMENT_BLOCK_TIME = 2_000;
                played(fight -> {
                    fight.act(() -> {
                        final Player hero = fight.creature("hero");
                        final Trainer auron = fight.place(
                                "auron", new Trainer(NpcData.getInstance().getTemplate(AURON)), 20);
                        hero.setTarget(auron);
                        ActionClickHandler.getInstance()
                                .getHandler(InstanceType.Npc)
                                .onAction(hero, auron, true);
                    });

                    click(fight, 400);
                    assertThat(moves(fight)).isFalse();

                    fight.play(Duration.ofMillis(2_100));
                    click(fight, 400);
                    assertThat(moves(fight)).isTrue();
                });
            } finally {
                PlayerConfig.PLAYER_MOVEMENT_BLOCK_TIME = asSet;
            }
        }
    }

    /** What a player carries slows them down in steps, and more than the most they can carry holds them. */
    @Nested
    @Order(3)
    class LoadCarried {
        private static final int POTION = 1_060;
        private static final int WEIGHT_OF_A_POTION = 5;

        private static void carry(RecordedFight fight, int permille) {
            fight.act(() -> {
                final Player porter = fight.creature("porter");
                final long wanted = Math.ceilDiv((long) porter.getMaxLoad() * permille, 1_000L * WEIGHT_OF_A_POTION);
                final long held = porter.getInventory().getInventoryItemCount(POTION, -1);
                if (wanted > held) {
                    fight.give(porter, POTION, wanted - held);
                } else {
                    Items.charge(ItemProcessType.DESTROY, porter, POTION, held - wanted, null);
                }
            });
        }

        private static String penalty(RecordedFight fight) {
            final String[] penalty = new String[1];
            fight.act(() -> {
                final Player porter = fight.creature("porter");
                penalty[0] = Skills.levelFrom(porter, SkillSource.WEIGHT, CommonSkill.WEIGHT_PENALTY.getId())
                        + (porter.isOverloaded() ? " held" : "");
            });
            return penalty[0];
        }

        @Test
        void penalty_shouldFollowTheLoad_upAndDown() {
            final List<String> penalties = new ArrayList<>();
            StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                fight.act(() -> fight.player("porter", PlayerClass.WARRIOR, 1));
                for (int permille : new int[] {490, 510, 660, 670, 790, 810, 990, 1_100, 990, 700, 510, 490}) {
                    carry(fight, permille);
                    penalties.add(permille + ": " + penalty(fight));
                }
            }));

            assertThat(penalties)
                    .containsExactly(
                            "490: 0",
                            "510: 1",
                            "660: 1",
                            "670: 2",
                            "790: 2",
                            "810: 3",
                            "990: 3",
                            "1100: 4 held",
                            "990: 3",
                            "700: 2",
                            "510: 1",
                            "490: 0");
        }

        @Test
        void penalty_shouldNotBeOfAGameMasterOnADiet() {
            StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                fight.act(() -> GameMasterStates.setDiet(fight.player("porter", PlayerClass.WARRIOR, 1), true));
                carry(fight, 1_100);
                assertThat(penalty(fight)).isEqualTo("0");
            }));
        }
    }

    /** Who wears what is above their grade fights worse for it. */
    @Nested
    @Order(3)
    class GradePenalty {
        private static final int FALCHION = 68;
        private static final int SWORD_OF_NIGHTMARE_C = 134;
        private static final int KRIS_B = 229;
        private static final int ZUBEIS_BREASTPLATE_B = 357;
        private static final int TALLUM_BLADE_A = 80;
        private static final int GRADE_C = 2;

        private static String afterPuttingOn(RecordedFight fight, int item) {
            final String[] penalties = new String[1];
            fight.act(() -> {
                final Player hero = fight.creature("hero");
                fight.equip(hero, item);
                hero.updateAndBroadcastStatus();
            });
            fight.play(Duration.ofMillis(200));
            fight.act(() -> {
                final Player hero = fight.creature("hero");
                penalties[0] = "weapon "
                        + Skills.levelFrom(hero, SkillSource.GRADE_PENALTY, CommonSkill.WEAPON_GRADE_PENALTY.getId())
                        + ", armour "
                        + Skills.levelFrom(hero, SkillSource.GRADE_PENALTY, CommonSkill.ARMOR_GRADE_PENALTY.getId());
            });
            return penalties[0];
        }

        @Test
        void penalty_shouldBeTheDistanceToTheGrade_apartForWeaponAndArmour() {
            StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                fight.act(() -> Skills.add(
                        fight.player("hero", PlayerClass.WARRIOR, 1),
                        SkillSource.LEARNED,
                        SkillData.getInstance().getSkill(CommonSkill.EXPERTISE.getId(), GRADE_C)));

                assertThat(afterPuttingOn(fight, FALCHION)).isEqualTo("weapon 0, armour 0");
                assertThat(afterPuttingOn(fight, SWORD_OF_NIGHTMARE_C)).isEqualTo("weapon 0, armour 0");
                assertThat(afterPuttingOn(fight, KRIS_B)).isEqualTo("weapon 1, armour 0");
                assertThat(afterPuttingOn(fight, ZUBEIS_BREASTPLATE_B)).isEqualTo("weapon 1, armour 1");
                assertThat(afterPuttingOn(fight, TALLUM_BLADE_A)).isEqualTo("weapon 2, armour 1");
                assertThat(afterPuttingOn(fight, FALCHION)).isEqualTo("weapon 0, armour 1");
            }));
        }
    }

    /** Arrows come into the hand by themselves, and shots are used up swing by swing while the player keeps them on. */
    @Nested
    @Order(3)
    class ShotsAndArrows {
        private static final int FALCHION = 68;
        private static final int BASTARD_SWORD_D = 69;
        private static final int BOW = 13;
        private static final int ARROW = 17;
        private static final int SOULSHOT = 1_835;
        private static final String SHOTS_ON = "fe0c002b07000001000000";
        private static final String SHOTS_OFF = "fe0c002b07000000000000";

        private void against(int weapon, Consumer<RecordedFight> scene) {
            StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.WARRIOR, 1);
                    hero.setInvul(true);
                    fight.equip(hero, weapon);
                    fight.monster("dummy", 40).setInvul(true);
                });
                fight.record();
                scene.accept(fight);
            }));
        }

        private static void attack(RecordedFight fight) {
            fight.send("hero", "1f <dummy> 00000000 00000000 00000000 00");
            fight.play(Duration.ofSeconds(1));
            fight.send("hero", "1f <dummy> 00000000 00000000 00000000 00");
        }

        private static long held(Player hero, int item) {
            return hero.getInventory().getInventoryItemCount(item, -1);
        }

        private static Player hero(RecordedFight fight) {
            return fight.creature("hero");
        }

        @SuppressWarnings("unchecked")
        private void switchShots(RecordedFight fight, boolean on) {
            fight.act(() -> ((ContextCommandHandler<Player, SwitchAutoShots>)
                            context.getBean(SwitchAutoShots.class.getPackageName() + ".SwitchAutoShotsHandler"))
                    .handle(hero(fight), new SwitchAutoShots(SOULSHOT, on)));
        }

        @Test
        void arrows_shouldComeIntoTheHand_andLeaveItEmptyAfterTheLast() {
            against(BOW, fight -> {
                fight.act(() -> fight.give(hero(fight), ARROW, 3));
                fight.require(
                        "the hand is empty",
                        () -> hero(fight).getInventory().getPaperdollItem(Inventory.PAPERDOLL_LHAND) == null);

                attack(fight);
                fight.playUntil(() -> held(hero(fight), ARROW) == 2);
                fight.require(
                        "the arrows are in the hand",
                        () -> hero(fight)
                                        .getInventory()
                                        .getPaperdollItem(Inventory.PAPERDOLL_LHAND)
                                        .getId()
                                == ARROW);

                fight.playUntil(() -> held(hero(fight), ARROW) == 0);
                fight.require(
                        "the hand is empty again",
                        () -> hero(fight).getInventory().getPaperdollItem(Inventory.PAPERDOLL_LHAND) == null);
            });
        }

        @Test
        void shots_shouldBeUsedUp_andSwitchThemselvesOff_whenTooFewAreLeft() {
            against(FALCHION, fight -> {
                fight.act(() -> fight.give(hero(fight), SOULSHOT, 5));
                switchShots(fight, true);
                assertThat(fight.got("hero", SHOTS_ON)).isTrue();
                fight.require("two are in the weapon", () -> held(hero(fight), SOULSHOT) == 3);

                attack(fight);
                fight.playUntil(() -> held(hero(fight), SOULSHOT) == 1);
                fight.playUntil(() -> fight.got("hero", SHOTS_OFF));
                fight.require("one is left", () -> held(hero(fight), SOULSHOT) == 1);
            });
        }

        @Test
        void shots_shouldRest_whileTheWeaponIsOfAnotherGrade() {
            against(BASTARD_SWORD_D, fight -> {
                fight.act(() -> fight.give(hero(fight), SOULSHOT, 5));
                switchShots(fight, true);
                attack(fight);
                fight.play(Duration.ofSeconds(5));
                assertThat(fight.got("hero", SHOTS_OFF)).isFalse();
                fight.require("none is used", () -> held(hero(fight), SOULSHOT) == 5);

                fight.act(() -> fight.equip(hero(fight), FALCHION));
                attack(fight);
                fight.playUntil(() -> held(hero(fight), SOULSHOT) == 3);
            });
        }

        @Test
        void shots_shouldNotBeUsed_onceThePlayerSwitchesThemOff() {
            against(FALCHION, fight -> {
                fight.act(() -> fight.give(hero(fight), SOULSHOT, 50));
                switchShots(fight, true);
                switchShots(fight, false);
                assertThat(fight.got("hero", SHOTS_OFF)).isTrue();

                attack(fight);
                fight.play(Duration.ofSeconds(5));
                fight.require("only those of the first charge are gone", () -> held(hero(fight), SOULSHOT) == 48);
            });
        }
    }

    /** The server remembers over a logout who is in a dungeon of the Seven Signs, and lets nobody without a cabal wake up in it. */
    @Nested
    @Order(3)
    class DungeonOfTheSevenSigns {
        private static final int ZIGGURAT_AT_THE_GATE = 31_095;
        private static final int ZIGGURAT_INSIDE = 31_103;

        private void withAGuest(Consumer<RecordedFight> scene) {
            StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                final boolean open = FeatureConfig.ALT_SEVENSIGNS_OPEN_NECROPOLIS;
                FeatureConfig.ALT_SEVENSIGNS_OPEN_NECROPOLIS = true;
                try {
                    fight.act(() -> fight.player("guest", PlayerClass.WARRIOR, 1));
                    fight.record();
                    scene.accept(fight);
                } finally {
                    FeatureConfig.ALT_SEVENSIGNS_OPEN_NECROPOLIS = open;
                }
            }));
        }

        private static void ask(RecordedFight fight, int ziggurat, String command) {
            fight.act(() -> {
                final Player guest = fight.creature("guest");
                new DungeonGatekeeper(NpcData.getInstance().getTemplate(ziggurat)).onBypassFeedback(guest, command);
                guest.onTeleported();
            });
        }

        private static boolean isSentToTownAtLogin(RecordedFight fight) {
            fight.act(() -> {
                fight.<Player>creature("guest").stopAllTasks();
                EntryPlace.leaveWhatHasClosedSince(fight.reenter("guest", StatScenario::saved));
            });
            return fight.read("guest", "You have been teleported to the nearest town");
        }

        @Test
        void guest_shouldBeSentToTown_whenTheyComeBackIntoTheDungeon() {
            withAGuest(fight -> {
                ask(fight, ZIGGURAT_AT_THE_GATE, "necro 0");

                assertThat(isSentToTownAtLogin(fight)).isTrue();
            });
        }

        @Test
        void guest_shouldStay_whenTheyHaveLeftTheDungeonBefore() {
            withAGuest(fight -> {
                ask(fight, ZIGGURAT_AT_THE_GATE, "necro 0");
                ask(fight, ZIGGURAT_INSIDE, "exit 0");

                assertThat(isSentToTownAtLogin(fight)).isFalse();
            });
        }
    }

    /** Small things the server knows of a player only while they are in the game. */
    @Nested
    @Order(3)
    class KnownWhileInTheGame {
        private static final int ADVICE_TO_TAKE_A_BREAK = 764;

        private void alone(Consumer<RecordedFight> scene) {
            StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                fight.act(() -> fight.player("hero", PlayerClass.WARRIOR, 1));
                fight.record();
                scene.accept(fight);
            }));
        }

        private static Player hero(RecordedFight fight) {
            return fight.creature("hero");
        }

        private static boolean isTicking(RecordedFight fight, Quest quest, String timer) {
            final boolean[] ticking = new boolean[1];
            fight.act(() -> {
                final QuestTimer found = quest.getQuestTimer(timer, null, hero(fight));
                ticking[0] = (found != null) && found.isActive();
            });
            return ticking[0];
        }

        @Test
        void timerOfAQuest_shouldEnd_whenItsPlayerLeaves() {
            alone(fight -> {
                final Quest[] script = new Quest[1];
                fight.act(() -> {
                    final Quest quest = ScriptManager.getInstance().getScript("Q00192_SevenSignsSeriesOfDoubt");
                    script[0] = quest;
                    quest.startQuestTimer("first", 60_000, null, hero(fight));
                    quest.startQuestTimer("second", 60_000, null, hero(fight), true);
                    quest.startQuestTimer("given up", 60_000, null, hero(fight));
                    quest.cancelQuestTimer("given up", null, hero(fight));
                });
                assertThat(isTicking(fight, script[0], "first")).isTrue();
                assertThat(isTicking(fight, script[0], "second")).isTrue();
                assertThat(isTicking(fight, script[0], "given up")).isFalse();

                fight.act(() -> hero(fight).stopAllTasks());
                assertThat(isTicking(fight, script[0], "first")).isFalse();
                assertThat(isTicking(fight, script[0], "second")).isFalse();
            });
        }

        @Test
        void break_shouldBeAdvised_twoHoursAfterTheEntry_unlessThePlayerHasLeft() {
            final String advice = "62%08x".formatted(Integer.reverseBytes(ADVICE_TO_TAKE_A_BREAK));
            alone(fight -> {
                fight.act(() -> hero(fight).onPlayerEnter());
                fight.skip(Duration.ofMinutes(119));
                assertThat(fight.got("hero", advice)).isFalse();
                fight.skip(Duration.ofMinutes(1));
                assertThat(fight.got("hero", advice)).isTrue();
            });
            alone(fight -> {
                fight.act(() -> hero(fight).onPlayerEnter());
                fight.act(() -> hero(fight).stopAllTimers());
                fight.skip(Duration.ofMinutes(121));
                assertThat(fight.got("hero", advice)).isFalse();
            });
        }

        @Test
        void auction_shouldNotOpenAgain_whileItsWindowAsksForNews() {
            alone(fight -> {
                final Npc auctioneer = mock(Npc.class);
                final ItemAuctionInstance auctions = mock(ItemAuctionInstance.class);
                final ItemAuction auction = mock(ItemAuction.class);
                fight.act(() -> {
                    final ItemView goods = ItemViews.of(fight.give(hero(fight), 57, 1));
                    when(auction.getItem()).thenReturn(goods);
                });
                when(auction.getAuctionState()).thenReturn(ItemAuctionState.CREATED);

                assertThat(opens(fight, auctioneer, auctions)).isTrue();

                when(auctions.getCurrentAuction()).thenReturn(auction);
                askForNews(fight, auctions);
                when(auctions.getCurrentAuction()).thenReturn(null);
                assertThat(opens(fight, auctioneer, auctions)).isFalse();

                fight.skip(Duration.ofSeconds(2));
                assertThat(opens(fight, auctioneer, auctions)).isTrue();
            });
        }

        private static void withAuctions(RecordedFight fight, ItemAuctionInstance auctions, Runnable work) {
            fight.act(() -> {
                try (MockedStatic<ItemAuctionManager> managers = mockStatic(ItemAuctionManager.class)) {
                    final ItemAuctionManager manager = mock(ItemAuctionManager.class);
                    when(manager.getManagerInstance(anyInt())).thenReturn(auctions);
                    managers.when(ItemAuctionManager::getInstance).thenReturn(manager);
                    work.run();
                }
            });
        }

        /** Between two auctions the NPC only says so. */
        private static boolean opens(RecordedFight fight, Npc auctioneer, ItemAuctionInstance auctions) {
            final boolean[] answered = new boolean[1];
            withAuctions(
                    fight,
                    auctions,
                    () -> answered[0] = BypassHandler.getInstance()
                            .getHandler("ItemAuction")
                            .onCommand("ItemAuction show", hero(fight), auctioneer));
            return answered[0];
        }

        @SuppressWarnings("unchecked")
        private void askForNews(RecordedFight fight, ItemAuctionInstance auctions) {
            withAuctions(
                    fight,
                    auctions,
                    () -> ((ContextCommandHandler<Player, ShowItemAuction>)
                                    context.getBean(ShowItemAuction.class.getPackageName() + ".ShowItemAuctionHandler"))
                            .handle(hero(fight), new ShowItemAuction(1)));
        }

        private static void goTo(RecordedFight fight, Location place) {
            fight.act(() -> {
                hero(fight).teleToLocation(place, 0, 0);
                hero(fight).onTeleported();
            });
            fight.play(Duration.ofSeconds(1));
        }

        @Test
        void mapOfHellbound_shouldBeShown_toWhoBringsItThere() {
            final Location hellbound = new Location(-11_272, 236_464, -3_248);
            final Location outside = new Location(-16_555, 209_375, -3_670);
            final List<String> lines =
                    StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                        // Nobody else may enter before the island is open.
                        fight.act(() ->
                                fight.player("hero", PlayerClass.WARRIOR, 1).setAccessLevel(100));
                        goTo(fight, hellbound);
                        fight.record();
                        fight.act(() -> hero(fight).getPort().emit(OwnStateShown.of(hero(fight))));

                        goTo(fight, outside);
                        fight.act(() -> fight.give(hero(fight), 9_994, 1));
                        goTo(fight, hellbound);
                        fight.act(() -> hero(fight).getPort().emit(OwnStateShown.of(hero(fight))));
                    }));

            final List<String> ownStates = lines.stream()
                    .filter(line -> line.contains(" hero gets 32"))
                    .map(line -> line.substring(line.indexOf(" gets ")))
                    .toList();
            final String before = ownStates.getFirst();
            final String after = ownStates.getLast();
            assertThat(after).hasSameSizeAs(before);
            assertThat(IntStream.range(0, before.length())
                            .filter(at -> before.charAt(at) != after.charAt(at))
                            .mapToObj(at -> before.charAt(at) + " to " + after.charAt(at)))
                    .containsExactly("0 to 1");
        }
    }

    /** A game master refuses whispers with one command and takes them again with the same one. */
    @Nested
    @Order(3)
    class WhispersRefused {
        private static final String ICONS_WITH_CHAT_BLOCKED = "f9000000000000000001000000";

        private void withAGameMaster(boolean answersAreTaken, Consumer<RecordedFight> scene) {
            StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                final boolean before = PlayerConfig.SILENCE_MODE_EXCLUDE;
                PlayerConfig.SILENCE_MODE_EXCLUDE = answersAreTaken;
                fight.act(() -> {
                    for (String name : List.of("master", "asker", "stranger")) {
                        CharInfoTable.getInstance().addName(fight.player(name, PlayerClass.WARRIOR, 1));
                    }
                });
                fight.record();
                try {
                    scene.accept(fight);
                } finally {
                    PlayerConfig.SILENCE_MODE_EXCLUDE = before;
                    fight.act(() -> {
                        for (String name : List.of("master", "asker", "stranger")) {
                            CharInfoTable.getInstance()
                                    .removeName(fight.creature(name).getObjectId());
                        }
                    });
                }
            }));
        }

        private static void switchSilence(RecordedFight fight) {
            fight.act(() -> AdminCommandHandler.getInstance()
                    .getHandler("admin_silence")
                    .onCommand("admin_silence", fight.creature("master")));
        }

        private boolean reaches(RecordedFight fight, String speaker, String receiver, String text) {
            fight.act(() -> context.getBean(Whispers.class)
                    .say(
                            fight.creature(speaker),
                            fight.<Player>creature(receiver).getName(),
                            text));
            return fight.read(receiver, text);
        }

        @ParameterizedTest
        @ValueSource(booleans = {true, false})
        void whisper_shouldReachTheMaster_onlyWhileTheyTakeWhispers(boolean answersAreTaken) {
            withAGameMaster(answersAreTaken, fight -> {
                assertThat(reaches(fight, "asker", "master", "before")).isTrue();

                switchSilence(fight);
                assertThat(fight.got("master", ICONS_WITH_CHAT_BLOCKED)).isTrue();
                assertThat(reaches(fight, "asker", "master", "refused")).isFalse();

                switchSilence(fight);
                assertThat(reaches(fight, "asker", "master", "after")).isTrue();
            });
        }

        @Test
        void answer_shouldReachTheMaster_onlyOfWhomTheyHaveWrittenTo_untilTheySwitchAgain() {
            withAGameMaster(true, fight -> {
                switchSilence(fight);
                assertThat(reaches(fight, "master", "asker", "question")).isTrue();
                assertThat(reaches(fight, "asker", "master", "answer")).isTrue();
                assertThat(reaches(fight, "stranger", "master", "uninvited")).isFalse();

                switchSilence(fight);
                switchSilence(fight);
                assertThat(reaches(fight, "asker", "master", "too late")).isFalse();
            });
        }

        @Test
        void answer_shouldNotReachTheMaster_whereTheServerMakesNoExceptions() {
            withAGameMaster(false, fight -> {
                switchSilence(fight);
                assertThat(reaches(fight, "master", "asker", "question")).isTrue();
                assertThat(reaches(fight, "asker", "master", "answer")).isFalse();
            });
        }
    }

    /** Who watches a movie stands still until its end, which the client reports. */
    @Nested
    @Order(3)
    class MovieWatched {
        private static final String FIRST =
                "fe9900" + "%08x".formatted(Integer.reverseBytes(Movie.SC_LINDVIOR.getClientId()));
        private static final String SECOND =
                "fe9900" + "%08x".formatted(Integer.reverseBytes(Movie.SSQ_EMBRYO.getClientId()));

        private void inFrontOfTheScreen(Consumer<RecordedFight> scene) {
            StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                fight.act(() -> fight.player("viewer", PlayerClass.WARRIOR, 1));
                fight.record();
                scene.accept(fight);
            }));
        }

        private static Player viewer(RecordedFight fight) {
            return fight.creature("viewer");
        }

        private static void play(RecordedFight fight, Movie movie) {
            fight.act(() -> ScriptManager.getInstance()
                    .getScript("Q00192_SevenSignsSeriesOfDoubt")
                    .playMovie(viewer(fight), movie));
        }

        @SuppressWarnings("unchecked")
        private void end(RecordedFight fight, Movie movie) {
            fight.act(() -> ((ContextCommandHandler<Player, EndMovie>)
                            context.getBean(EndMovie.class.getPackageName() + ".EndMovieHandler"))
                    .handle(viewer(fight), new EndMovie(movie.getClientId())));
        }

        private static boolean isHeld(RecordedFight fight) {
            final boolean[] held = new boolean[1];
            fight.act(() -> held[0] = viewer(fight).isMovementDisabled());
            return held[0];
        }

        @Test
        void movie_shouldHoldTheViewer_untilTheEndOfThatMovie() {
            inFrontOfTheScreen(fight -> {
                assertThat(isHeld(fight)).isFalse();

                play(fight, Movie.SC_LINDVIOR);
                assertThat(fight.got("viewer", FIRST)).isTrue();
                assertThat(isHeld(fight)).isTrue();

                end(fight, Movie.SSQ_EMBRYO);
                assertThat(isHeld(fight)).isTrue();

                end(fight, Movie.SC_LINDVIOR);
                assertThat(isHeld(fight)).isFalse();
            });
        }

        @Test
        void movie_shouldNotGiveWay_toASecondOne() {
            inFrontOfTheScreen(fight -> {
                play(fight, Movie.SC_LINDVIOR);
                play(fight, Movie.SSQ_EMBRYO);
                assertThat(fight.got("viewer", SECOND)).isFalse();

                end(fight, Movie.SC_LINDVIOR);
                play(fight, Movie.SSQ_EMBRYO);
                assertThat(fight.got("viewer", SECOND)).isTrue();
            });
        }

        @Test
        void movie_shouldBegin_whenTheViewerHasArrived() {
            inFrontOfTheScreen(fight -> {
                fight.act(() -> viewer(fight).setTeleporting(true, false));
                play(fight, Movie.SC_LINDVIOR);
                assertThat(fight.got("viewer", FIRST)).isFalse();

                fight.act(() -> viewer(fight).onTeleported());
                assertThat(fight.got("viewer", FIRST)).isTrue();
            });
        }
    }

    /** Whoever takes part in a siege earns fame for the time they stand in it. */
    @Nested
    @Order(3)
    class FameOfASiege {
        private static final int CASTLE = 9_001;
        private static final int EACH_TIME = 125;

        private final Siegable siege = mock(Siegable.class);

        private void inASiege(PlayerClass playerClass, Consumer<RecordedFight> scene) {
            when(siege.giveFame()).thenReturn(true);
            when(siege.getFameFrequency()).thenReturn(60);
            when(siege.getFameAmount()).thenReturn(EACH_TIME);
            when(siege.checkIsAttacker(any(Clan.class))).thenReturn(true);
            StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                fight.act(() -> {
                    final Player soldier = fight.player("soldier", playerClass, 1);
                    Deaths.clanOf(soldier, 1_001, 0);
                    SiegeSides.begun(CASTLE, siege);
                    SiegeSides.entered(soldier, CASTLE);
                });
                try {
                    scene.accept(fight);
                } finally {
                    fight.act(() -> {
                        SiegeSides.ended(CASTLE);
                        final Player soldier = fight.creature("soldier");
                        soldier.setClan(null);
                        // Out of a clan that is only a mock, so nobody else says it.
                        RelationUpdates.changedBothWays(soldier);
                    });
                }
            }));
        }

        private static int fame(RecordedFight fight) {
            final int[] fame = new int[1];
            fight.act(() -> fame[0] = new PlayerProgress(fight.creature("soldier")).fame());
            return fame[0];
        }

        @Test
        void fame_shouldGrowEachMinute_alsoForTheDead_untilTheSoldierLeaves() {
            inASiege(PlayerClass.GLADIATOR, fight -> {
                fight.play(Duration.ofSeconds(59));
                assertThat(fame(fight)).isZero();
                fight.play(Duration.ofSeconds(62));
                assertThat(fame(fight)).isEqualTo(2 * EACH_TIME);

                fight.act(() -> fight.<Player>creature("soldier").doDie(null));
                fight.play(Duration.ofMinutes(1));
                assertThat(fame(fight)).isEqualTo(3 * EACH_TIME);

                fight.act(() -> fight.<Player>creature("soldier").stopAllTimers());
                fight.play(Duration.ofMinutes(5));
                assertThat(fame(fight)).isEqualTo(3 * EACH_TIME);
            });
        }

        @Test
        void fame_shouldNotGrow_beforeTheSecondClass() {
            inASiege(PlayerClass.WARRIOR, fight -> {
                fight.play(Duration.ofMinutes(5));

                assertThat(fame(fight)).isZero();
            });
        }

        @Test
        void fame_shouldBeKept_whenThePlayerComesBack() {
            inASiege(PlayerClass.GLADIATOR, fight -> {
                fight.play(Duration.ofSeconds(61));
                fight.act(() -> {
                    final Player soldier = fight.creature("soldier");
                    soldier.stopAllTimers();
                    soldier.setClan(null);
                    RelationUpdates.changedBothWays(soldier);
                    fight.reenter("soldier", StatScenario::saved);
                });

                assertThat(fame(fight)).isEqualTo(EACH_TIME);
            });
        }
    }

    /** Whoever carries the flag of a fortress holds nothing else, and loses it with their life or their connection. */
    @Nested
    @Order(3)
    class FlagsOfAFortress {
        private static final int FORTRESS = 101;
        private static final int FLAG = 9_819;
        private static final int SWORD = 52;
        private static final Location PLACE = new Location(-53_086, 156_493, -1_896);

        private void withTheFlag(Consumer<RecordedFight> scene) {
            StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                try {
                    fight.act(() -> {
                        final Player holder = fight.player("holder", PlayerClass.WARRIOR, 1);
                        holder.teleToLocation(PLACE, 0, 0);
                        holder.onTeleported();
                        flag().activate(holder, fight.give(holder, FLAG, 1));
                    });
                    scene.accept(fight);
                } finally {
                    fight.act(() -> {
                        if (flag().getPlayerObjectId() != 0) {
                            flag().dropIt();
                        }
                    });
                }
            }));
        }

        private static CombatFlag flag() {
            return FortSiegeManager.getInstance().getFlagList(FORTRESS).getFirst();
        }

        private static Player holder(RecordedFight fight) {
            return fight.creature("holder");
        }

        /** @return what is in the hand after the player has tried to take a sword */
        @SuppressWarnings("unchecked")
        private int afterTakingASword(RecordedFight fight) {
            final int[] inHand = new int[1];
            fight.act(() -> {
                final Item sword = fight.give(holder(fight), SWORD, 1);
                ((ContextCommandHandler<Player, UseItem>)
                                context.getBean(UseItem.class.getPackageName() + ".UseItemHandler"))
                        .handle(holder(fight), new UseItem(sword.getObjectId(), false));
            });
            fight.play(Duration.ofSeconds(2));
            fight.act(() -> inHand[0] = holder(fight).getActiveWeaponInstance() == null
                    ? 0
                    : holder(fight).getActiveWeaponInstance().getId());
            return inHand[0];
        }

        private static void assertFree(RecordedFight fight) {
            fight.act(() -> {
                assertThat(flag().getPlayerObjectId()).isZero();
                assertThat(holder(fight).getInventory().getItemByItemId(FLAG)).isNull();
            });
        }

        @Test
        void flag_shouldStayInTheHand_whenTheHolderReachesForASword() {
            withTheFlag(fight -> assertThat(afterTakingASword(fight)).isEqualTo(FLAG));
        }

        @Test
        void holder_shouldTakeASwordAgain_whenTheFlagIsDropped() {
            withTheFlag(fight -> {
                fight.act(() -> FortSiegeManager.getInstance().dropCombatFlag(holder(fight), FORTRESS));

                assertFree(fight);
                assertThat(afterTakingASword(fight)).isEqualTo(SWORD);
            });
        }

        /** The flag is the whole price of such a death. */
        @Test
        void death_shouldCostTheFlagAndNoExperience() {
            withTheFlag(fight -> {
                final long[] exp = new long[2];
                fight.act(() -> {
                    exp[0] = holder(fight).getExp();
                    holder(fight).doDie(fight.player("killer", PlayerClass.WARRIOR, 2));
                    exp[1] = holder(fight).getExp();
                });
                assertThat(exp[1]).isEqualTo(exp[0]);
                assertFree(fight);

                fight.act(() -> holder(fight).doRevive());
                assertThat(afterTakingASword(fight)).isEqualTo(SWORD);
            });
        }

        @Test
        void flag_shouldBeFree_whenTheHolderLeavesTheGame() {
            withTheFlag(fight -> {
                fight.act(() -> holder(fight).deleteMe());

                assertFree(fight);
            });
        }
    }

    /** What a player has sold can be taken back until they leave the game. */
    @Nested
    @Order(3)
    class SoldThings {
        private static final int LIST = 423;
        private static final int SWORD = 52;
        private static final int GAME_MASTER = 70;
        private static final long ADENA = 1_000_000;

        private void inTheShop(Consumer<RecordedFight> scene) {
            StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                fight.act(() -> {
                    final Player seller = fight.player("seller", PlayerClass.WARRIOR, 1);
                    seller.setAccessLevel(GAME_MASTER);
                    fight.give(seller, Inventory.ADENA_ID, ADENA);
                    Shops.getInstance().openForGameMaster(seller, LIST);
                });
                scene.accept(fight);
            }));
        }

        private int sell(RecordedFight fight, int enchant) {
            final int[] handle = new int[1];
            fight.act(() -> {
                final Player seller = fight.creature("seller");
                final Item sword = fight.give(seller, SWORD, 1);
                sword.setEnchantLevel(enchant);
                handle[0] = sword.getObjectId();
                handle(seller, new SellToShop(LIST, List.of(new SellToShop.Line(handle[0], 1))), "SellToShopHandler");
            });
            fight.play(Duration.ofSeconds(10));
            return handle[0];
        }

        private void takeBack(RecordedFight fight, Integer... positions) {
            fight.act(() ->
                    handle(fight.creature("seller"), new TakeRefund(LIST, List.of(positions)), "TakeRefundHandler"));
            fight.play(Duration.ofSeconds(10));
        }

        @SuppressWarnings("unchecked")
        private <C extends Command> void handle(Player seller, C command, String handler) {
            ((ContextCommandHandler<Player, C>) context.getBean(SellToShop.class.getPackageName() + "." + handler))
                    .handle(seller, command);
        }

        /** The enchant of each sword in the bag, in their order. */
        private static List<Integer> swords(RecordedFight fight) {
            final List<Integer> swords = new ArrayList<>();
            fight.act(() -> fight.<Player>creature("seller").getInventory().getItems().stream()
                    .filter(item -> item.getId() == SWORD)
                    .map(Item::getEnchantLevel)
                    .sorted()
                    .forEach(swords::add));
            return swords;
        }

        private static long adena(RecordedFight fight) {
            final long[] adena = new long[1];
            fight.act(() -> adena[0] = fight.<Player>creature("seller").getAdena());
            return adena[0];
        }

        @Test
        void soldThing_shouldComeBackAsItWas_forThePriceItBrought() {
            inTheShop(fight -> {
                sell(fight, 4);
                assertThat(swords(fight)).isEmpty();
                assertThat(adena(fight)).isGreaterThan(ADENA);

                takeBack(fight, 0);
                assertThat(swords(fight)).containsExactly(4);
                assertThat(adena(fight)).isEqualTo(ADENA);

                SceneLoop.expectWarning("Player:seller");
                takeBack(fight, 0);
                assertThat(swords(fight)).as("not twice").containsExactly(4);
            });
        }

        @Test
        void thirteenthThing_shouldPushOutTheFirst() {
            inTheShop(fight -> {
                final List<Integer> sold = new ArrayList<>();
                for (int enchant = 1; enchant <= 13; enchant++) {
                    sold.add(sell(fight, enchant));
                }
                fight.act(() -> assertThat(LiveItems.find(sold.getFirst())).isNull());

                takeBack(fight, IntStream.range(0, 12).boxed().toArray(Integer[]::new));
                assertThat(swords(fight)).containsExactly(2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13);
            });
        }

        @Test
        void soldThing_shouldBeGone_whenThePlayerHasLeft() {
            inTheShop(fight -> {
                final int sword = sell(fight, 4);
                fight.act(() -> {
                    assertThat(LiveItems.find(sword)).isNotNull();
                    fight.<Player>creature("seller").deleteMe();
                    assertThat(LiveItems.find(sword)).isNull();
                });
            });
        }
    }

    /** Who is a murderer, who has won a fight, and who may be attacked by everybody after a blow. */
    @Nested
    @Order(3)
    class FightsOfPlayers {
        private static final int ONE_DUEL = 1;
        private static final int ANOTHER_DUEL = 2;
        private static final int BOT_PENALTY = 6_040;

        /** One fight: the first deals the blow. The words say what is unusual about the two. */
        private static final class Pair {
            private final Player first;
            private final Player second;

            private Pair(RecordedFight fight, String words) {
                first = fight.player("first", PlayerClass.WARRIOR, 1);
                second = fight.player("second", PlayerClass.WARRIOR, 20);
                for (String word : words.split(", ")) {
                    prepare(word);
                }
            }

            private void prepare(String word) {
                switch (word) {
                    case "nothing" -> {}
                    case "second flagged" -> PvpFlag.set(second, 1);
                    case "second with karma" -> Karma.set(second, 500);
                    case "first with karma" -> Karma.set(first, 500);
                    case "first in an arena" -> first.setInsideZone(ZoneId.PVP, true);
                    case "second in an arena" -> second.setInsideZone(ZoneId.PVP, true);
                    case "first in a siege" -> first.setInsideZone(ZoneId.SIEGE, true);
                    case "second in a siege" -> second.setInsideZone(ZoneId.SIEGE, true);
                    case "first in a duel" -> Duels.begin(first, ONE_DUEL);
                    case "second in the same duel" -> Duels.begin(second, ONE_DUEL);
                    case "second in another duel" -> Duels.begin(second, ANOTHER_DUEL);
                    case "war of the first" -> war(true, false);
                    case "war of the second" -> war(false, true);
                    case "war of both" -> war(true, true);
                    default -> Kills.setMurders(first, Integer.parseInt(word.replace(" murders before", "")));
                }
            }

            private void war(boolean ofTheFirst, boolean ofTheSecond) {
                final Clan one = Deaths.clanOf(first, 1_001, 0);
                final Clan other = Deaths.clanOf(second, 1_002, 0);
                when(one.isAtWarWith(1_002)).thenReturn(ofTheFirst);
                when(other.isAtWarWith(1_001)).thenReturn(ofTheSecond);
            }

            private void leave() {
                Duels.end(first, ONE_DUEL);
                Duels.end(second, ONE_DUEL);
                Duels.end(second, ANOTHER_DUEL);
                for (Player player : List.of(first, second)) {
                    if (player.getClan() != null) {
                        player.setClan(null);
                        // Out of a clan that is only a mock, so nobody else says it.
                        RelationUpdates.changedBothWays(player);
                    }
                }
            }
        }

        private String after(String words, Function<Pair, String> deed) {
            final AtomicReference<String> result = new AtomicReference<>();
            StatCalculation.onLoop(() -> RecordedFight.stage(
                    context,
                    StatScenario::player,
                    1,
                    fight -> fight.act(() -> {
                        final Pair pair = new Pair(fight, words);
                        try {
                            result.set(deed.apply(pair));
                        } finally {
                            pair.leave();
                        }
                    })));
            return result.get();
        }

        @ParameterizedTest(name = "{0}: {1}")
        @CsvSource(delimiter = '|', textBlock = """
                nothing                                          | 0 won, 1 murders, karma 720
                10 murders before                                | 0 won, 11 murders, karma 4320
                98 murders before                                | 0 won, 99 murders, karma 36000
                99 murders before                                | 0 won, 100 murders, karma 36090
                180 murders before                               | 0 won, 181 murders, karma 43200
                second flagged                                   | 1 won, 0 murders, karma 0
                second with karma                                | 0 won, 0 murders, karma 0
                second flagged, second with karma                | 0 won, 0 murders, karma 0
                first with karma                                 | 0 won, 1 murders, karma 1220
                first with karma, second flagged                 | 0 won, 0 murders, karma 500
                first in an arena                                | 0 won, 0 murders, karma 0
                second in an arena                               | 0 won, 0 murders, karma 0
                first in a siege, second in a siege              | 0 won, 0 murders, karma 0
                first in a siege                                 | 0 won, 1 murders, karma 720
                second in a siege                                | 0 won, 1 murders, karma 720
                war of both                                      | 1 won, 0 murders, karma 0
                war of both, second flagged                      | 1 won, 0 murders, karma 0
                war of the first                                 | 0 won, 1 murders, karma 720
                war of the second                                | 0 won, 1 murders, karma 720
                first in a duel, second in the same duel         | 0 won, 0 murders, karma 0
                first in a duel, second in another duel          | 0 won, 1 murders, karma 720
                first in a duel                                  | 0 won, 1 murders, karma 720
                """)
        void kill_shouldCountAsAFightOrAsAMurder(String words, String expected) {
            assertThat(after(words, pair -> {
                        pair.second.doDie(pair.first);
                        return "%d won, %d murders, karma %d"
                                .formatted(Kills.won(pair.first), Kills.murders(pair.first), Karma.of(pair.first));
                    }))
                    .isEqualTo(expected);
        }

        /** The more, the lower the level; what a little experience is worth rounds to nothing. */
        @ParameterizedTest(name = "{0} experience, {1}: {2} left")
        @CsvSource({
            "10000, first with karma, 475",
            "100, first with karma, 500",
            "10000000, first with karma, 0",
            "10000, 'first with karma, first in an arena', 500",
            "10000, nothing, 0"
        })
        void experience_shouldWorkKarmaOff(long exp, String words, String left) {
            assertThat(after(words, pair -> {
                        pair.first.getStat().addExp(exp);
                        return Integer.toString(Karma.of(pair.first));
                    }))
                    .isEqualTo(left);
        }

        /** Seconds, 0 for no flag. */
        @ParameterizedTest(name = "{0}: {1}")
        @CsvSource(delimiter = '|', textBlock = """
                nothing                                          | 120
                second flagged                                   | 60
                second with karma                                | 0
                first with karma, second flagged                 | 120
                first in an arena, second in an arena            | 0
                first in an arena                                | 120
                second in an arena                               | 120
                first in a siege, second in a siege              | 120
                war of both                                      | 120
                first in a duel, second in the same duel         | 0
                first in a duel, second in another duel          | 120
                """)
        void blow_shouldFlagWhoDealsIt(String words, long seconds) {
            assertThat(after(words, pair -> {
                        PvpFlag.raiseAgainst(pair.first, pair.second);
                        return flagOf(pair.first);
                    }))
                    .isEqualTo(Long.toString(seconds));
        }

        @ParameterizedTest(name = "{0}: {1}")
        @CsvSource(delimiter = '|', textBlock = """
                second flagged                                           | 120
                second flagged, first in an arena                        | 0
                second flagged, second in an arena                       | 120
                second flagged, first in a duel, second in the same duel | 120
                """)
        void help_shouldFlagWhoGivesIt(String words, long seconds) {
            assertThat(after(words, pair -> {
                        PvpFlag.raise(pair.first);
                        return flagOf(pair.first);
                    }))
                    .isEqualTo(Long.toString(seconds));
        }

        /** The time of the last blow counts, also when it is the shorter one. */
        @Test
        void secondBlow_shouldSetTheTimeAnew() {
            assertThat(after("nothing", pair -> {
                        PvpFlag.raiseAgainst(pair.first, pair.second);
                        PvpFlag.set(pair.second, 1);
                        PvpFlag.raiseAgainst(pair.first, pair.second);
                        return flagOf(pair.first);
                    }))
                    .isEqualTo("60");
        }

        /** Five minutes, whatever blow was dealt before; it goes on through death, and one laid over another is still one. */
        @Test
        void penaltyOfABot_shouldKeepTheFlag_asLongAsItLasts() {
            final List<String> flags = new ArrayList<>();
            StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                final Runnable punish = () -> {
                    final Player player = fight.creature("reported");
                    SkillData.getInstance().getSkill(BOT_PENALTY, 1).applyEffects(player, player);
                };
                fight.act(() -> {
                    final Player player = fight.player("reported", PlayerClass.WARRIOR, 1);
                    PvpFlag.raiseAgainst(player, fight.player("other", PlayerClass.WARRIOR, 20));
                    punish.run();
                });
                fight.play(Duration.ofMinutes(1));
                fight.act(punish);
                fight.play(Duration.ofMinutes(3));
                fight.act(() -> {
                    final Player player = fight.creature("reported");
                    flags.add("after the time of the blow " + PvpFlag.of(player));
                    player.doDie(null);
                });
                fight.play(Duration.ofMinutes(1));
                fight.act(() -> flags.add("dead " + PvpFlag.of(fight.<Player>creature("reported"))));
                fight.play(Duration.ofMinutes(2));
                fight.act(() -> flags.add("after the penalty " + PvpFlag.of(fight.<Player>creature("reported"))));
            }));

            assertThat(flags).containsExactly("after the time of the blow 1", "dead 1", "after the penalty 0");
        }

        private static String flagOf(Player player) {
            return Long.toString(
                    PvpFlag.of(player) == 0 ? 0 : (PvpFlag.until(player) - ClockBridge.gameMillis()) / 1000);
        }
    }

    /** What a game master gives or takes is written down with what was there before and after. */
    @Nested
    @Order(3)
    class ValuesOfGameMasters {
        private static final int SWORD = 52;
        private static final String END = "end of the scene";
        private static final Pattern ITEM = Pattern.compile("\\{(\\d+)}");
        /** One of each slot, in the order the client shows them. */
        private static final List<Integer> CLOTHES =
                List.of(41, 21, 28, 48, 35, 1, 102, 112, 112, 116, 116, 118, 21_580, 614, 13_526);

        /** What comes before, the command, whom the line must name and what it must say. A number in braces is an item. */
        private static final String SCENES = """
                                                           | admin_create_item 57 10          | master | item 57 #
                                                           | admin_create_item 52 1 4         | master | : - -> 1 +4
                                                           | admin_create_coin adena 10       | master | item 57 #
                                                           | admin_give_item_target 57 10     | other  | item 57 #
                admin_give_item_target 57 10               | admin_delete_item {57} 4         | other  | : 10 -> 6
                admin_give_item_target 57 10               | admin_delete_item  {57} 4        | other  | : 10 -> 6
                admin_give_item_target 1060 5              | admin_use_item {1060}            | other  | : 5 -> 4
                admin_create_item 57 10                    | admin_destroy_items              | master | : 10 -> -
                admin_create_item 57 10                    | admin_destroy_all_items          | master | : 10 -> -
                admin_create_item 57 10                    | admin_destroyitems               | master | : 10 -> -
                admin_create_item 57 10                    | admin_destroyallitems            | master | : 10 -> -
                                                           | admin_augment 1 131073                | other  | augmented 131073
                                                           | admin_seteh 5                    | other  | item 41 #
                                                           | admin_setec 5                    | other  | item 21 #
                                                           | admin_seteg 5                    | other  | item 48 #
                                                           | admin_setel 5                    | other  | item 28 #
                                                           | admin_seteb 5                    | other  | item 35 #
                                                           | admin_setew 5                    | other  | item 1 #
                                                           | admin_setes 5                    | other  | item 102 #
                                                           | admin_setle 5                    | other  | item 112 #
                                                           | admin_setre 5                    | other  | item 112 #
                                                           | admin_setlf 5                    | other  | item 116 #
                                                           | admin_setrf 5                    | other  | item 116 #
                                                           | admin_seten 5                    | other  | item 118 #
                                                           | admin_setun 5                    | other  | item 21580 #
                                                           | admin_setba 5                    | other  | item 614 #
                                                           | admin_setbe 5                    | other  | item 13526 #
                                                           | admin_setlh fire 20              | other  | elements [0, 20]
                                                           | admin_setlc fire 20              | other  | elements [0, 20]
                                                           | admin_setll fire 20              | other  | elements [0, 20]
                                                           | admin_setlg fire 20              | other  | elements [0, 20]
                                                           | admin_setlb fire 20              | other  | elements [0, 20]
                                                           | admin_setlw fire 20              | other  | elements [0, 20]
                                                           | admin_setls fire 20              | other  | elements [0, 20]
                admin_setkarma 11                          | admin_nokarma                    | other  | karma: 11 -> 0
                                                           | admin_setkarma 11                | other  | karma: 0 -> 11
                                                           | admin_setpk 3                    | other  | PK kills: 0 -> 3
                                                           | admin_setpvp 3                   | other  | PvP kills: 0 -> 3
                                                           | admin_setfame 9                  | other  | fame: 0 -> 9
                                                           | admin_rec 5                      | other  | recommendations: 0 -> 5
                                                           | admin_setclass 2                 | other  | class: WARRIOR -> GLADIATOR
                                                           | admin_setnoble                   | other  | noble:
                                                           | admin_remove_clan_penalty join other | -      | other may join a clan again
                                                           | admin_sethero                    | other  | hero:
                                                           | admin_add_exp_sp 0 5             | other  | sp:
                                                           | admin_remove_exp_sp 1 0          | other  | exp:
                                                           | admin_add_level 1                | other  | level: 40 -> 41
                                                           | admin_set_level 1                | other  | level: 40 -> 1
                                                           | admin_add_game_points 100        | other  | mall points: 0 -> 100
                                                           | admin_set_game_points 7          | other  | mall points: 0 -> 7
                admin_set_game_points 7                    | admin_subtract_game_points 3     | other  | mall points: 7 -> 4
                                                           | admin_pccafepoints set 3         | other  | PC cafe points: 0 -> 3
                                                           | admin_pccafepoints increase 3    | other  | PC cafe points: 0 -> 3
                admin_pccafepoints set 3                   | admin_pccafepoints decrease 1    | other  | PC cafe points: 3 -> 2
                                                           | admin_pccafepoints rewardOnline 5 | -      | 5 PC cafe points each, to
                                                           | admin_pccafepoints rewardOnline 5 100 | -      | other
                                                           | admin_add_skill 3 1              | other  | LEARNED skill 3: - -> 1
                admin_add_skill 3 1                        | admin_remove_skill 3             | other  | LEARNED skill 3: 1 -> -
                admin_add_skill 3 1                        | admin_remove_all_skills          | other  | LEARNED skill 3: 1 -> -
                admin_add_skill 3 1                        | admin_get_skills                 | master | LEARNED skill 3: - -> 1
                admin_add_skill 3 1; admin_get_skills      | admin_reset_skills               | master | LEARNED skill 3: 1 -> -
                                                           | admin_setskill 3 1               | master | GAME_MASTER skill 3: - -> 1
                                                           | admin_give_all_skills            | other  | LEARNED skill
                                                           | admin_give_all_skills_fs         | other  | LEARNED skill
                admin_setconfig RateSp 2                   | admin_setconfig RateSp 1         | -      | RateSp of the server: 2.0 -> 1.0
                                                           | admin_set_vitality 1000          | other  | vitality:
                                                           | admin_changelvl 10               | other  | access level: 0 -> 10
                                                           | admin_changelvl other 10         | -      | access level: 0 -> 10
                                                           | admin_buff 2586                  | other  | vitality:
                                                           | admin_kill_menu                  | other  | exp:
                admin_give_item_target 736 5               | admin_use_item {736}             | -      | works later, when its cast ends
                                                           | admin_set_vitality_level 2       | other  | vitality:
                                                           | admin_full_vitality              | other  | vitality:
                admin_full_vitality                        | admin_empty_vitality             | other  | vitality:
                admin_kill other                           | admin_res                        | other  | exp:
                                                           | admin_kill other                 | other  | exp:
                                                           | admin_kill_monster               | other  | exp:
                                                           | admin_kill 500                   | -      | killed of the players and their pets: [other]
                                                           | admin_add_game_points 0          | other  | nothing changed
                                                           | admin_give_item_target 99999999  | -      | nothing changed
                """;

        /** Of what the tests of the handlers play: it asks for a clan, a residence, a pet or the database. */
        private static final String PLAYED_ELSEWHERE = """
                switch_gm_buffs
                reload
                gm
                add_clan_skill clan_changeleader clan_force_pending clanhalldel clanhallset cw_add
                cw_remove endolympiad give_all_clan_skills give_clan_skills give_item_to_all givehero
                pledge premium_add1 premium_add2 premium_add3 premium_remove removecastle removefort
                setcastle setcharquest setfort summon_setlvl
                """;

        /** Why a command is not written down. A new one is marked, or gets its reason here. */
        private static final String WITHOUT_VALUES = """
                only shows a page or a list:
                    add_exp_sp_to_character admin admin1 admin2 admin3 admin4 admin5 admin6 admin7 announces
                    char_manage character_info character_list charquestmenu checkolympiad
                    chsiege_listAttackers chsiege_siegablehall clan_info clan_show_pending clanhall commands
                    config_server count_game_points current_player cw_info cw_info_menu debug earthquake_menu
                    edit_character effect_menu enchant event_menu fcs fight_calculator fight_calculator_show
                    find_account find_character find_dualbox find_ip forge forge_values fortsiege gamepoints
                    geo_can_move geo_can_see geo_pos geo_spawn_pos geogrid geomap get_vitality getbuffs
                    getbuffs_ps gracia_seeds grandboss hellbound help html hwid hwinfo instance_spawns
                    instancezones itemcreate list_fortsiege_clans list_pools list_positions list_siege_clans
                    list_spawns listfence listinstances loadhtml mammon_find mammon_respawn manor npc_index
                    online partyinfo path_find premium_info premium_menu punishment quest_info region regions
                    reload_menu remove_skills scan search serverinfo show_characters show_moves
                    show_moves_other show_npcs show_pet_inv show_quests show_region show_regions show_skills
                    show_spawns show_teleport showdoors showregion showregions siege skill_add_list
                    skill_class skill_index skill_list skill_race social_menu spawn_debug_menu
                    spawn_debug_print spawn_debug_print_menu spawn_index spawn_misc spawnmisc speed_menu
                    strict_find_dualbox summon_info superhaste_menu territory_war territory_wards_list
                    top_spawn_count topspawncount tracert transform_menu view_petition view_petitions
                    viewblockedeffects viewskilleffects viewskilleffects_ps zone_check zone_visual
                    zone_visual_clear
                says or shows something to players:
                    announce announce_crit announce_screen atmosphere atmosphere_menu cam cam3 camex
                    earthquake effect gmchat gmchat_menu msg msgx play_sound play_sounds snoop social
                    targetsay
                is about the game master alone, and gives nothing that can be kept:
                    clanhallteleportself cw_goto diet gmlistoff gmliston gmon gmspeed godown goeast gofence
                    gonorth gosouth goto goup gowest hide instant_move invis invis_menu invisible invul
                    move_to ride_bike ride_horse ride_strider ride_wolf ride_wyvern silence speed superhaste
                    target tele teleport_to_character teleportto teleto tradeoff unride
                    unride_strider unride_wolf unride_wyvern vis visible walk
                does nothing:
                    set_mod
                changes how somebody looks or is called:
                    ave_abnormal ave_event ave_special bighead changename clearteams set_displayeffect
                    set_displayeffect_menu setcolor setinvis setsex settcolor setteam setteam_close settitle
                    shrinkhead transform untransform
                changes a state that passes:
                    areacancel fullfood heal para para_all para_all_menu para_menu removereuse res_monster
                    set_cp set_hp set_mp set_pvp_flag setinvul skill_test stopallbuffs stopbuff unpara
                    unpara_all unpara_all_menu unpara_menu unsummon
                moves somebody:
                    goto_char_menu move_defenders recall recall_char_menu recall_clan_menu recall_party_menu
                    sendhome setinstance teleport_character teleport_character_to_menu
                runs another command, which leaves the line:
                    ban_menu summon unban_menu
                opens a shop: what is bought there is not written down:
                    buy gmshop
                starts, stops or changes something of the world, whose own rules give the rewards:
                    add_attacker add_defender add_fortattacker addfence chsiege_addAttacker
                    chsiege_clearAttackers chsiege_endsSiege chsiege_forwardSiege chsiege_removeAttacker
                    chsiege_setSiegeDate chsiege_startSiege circlespawn clanhallclosedoors clanhallopendoors
                    clear_fortsiege_list clear_siege_list close closeall createinstance destroyinstance
                    endfortsiege endsiege event_bypass event_start event_start_menu event_stop event_stop_menu
                    event_trigger grandboss_abort grandboss_minions grandboss_respawn grandboss_skip
                    hellbound_setlevel kill_tiat open openall region_clear regionclear regions_clear
                    regionsclear removefence set_sodstate set_soistage setfencestate setsiegetime spawn
                    spawn_doors spawn_fortdoors spawn_monster spawn_once spawnat spawnday spawnnight
                    startfortsiege startsiege territory_war_end territory_war_start territory_war_time
                serves the server or its data:
                    accept_petition de dn ds dw ee en es ew force_peti forge_send ge geocell geodisableeast
                    geodisablenorth geodisablesouth geodisablewest geoedit geoenableeast geoenablenorth
                    geoenablesouth geoenablewest geomap_reload geosave geosaveall reject_petition repair
                    reset_petitions restore server_abort server_all server_gm_only server_list_age
                    server_list_type server_login server_max_player server_restart server_shutdown zone_build
                    zone_build_clear zone_build_delete zone_build_save zone_build_toggle
                sends somebody out of the game:
                    kick_menu character_disconnect kick kick_non_gm
                is always written to the other audit, gmaudit:
                    ban_acc ban_char ban_chat ban_hwid instancezone instancezone_clear jail punishment_add
                    punishment_remove unban_acc unban_char unban_chat unban_hwid unjail
                """;

        /** @return the lines of one command after another, the game master aims at the other player */
        private List<String> linesOf(List<String> commands) {
            final List<String> lines = new CopyOnWriteArrayList<>();
            final Logger channel = (Logger) LogManager.getLogger("gmvalues");
            final Appender appender = new AbstractAppender("values", null, null, true, Property.EMPTY_ARRAY) {
                @Override
                public void append(LogEvent event) {
                    lines.add(event.getMessage().getFormattedMessage());
                }
            };
            appender.start();
            channel.addAppender(appender);
            try {
                StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                    fight.act(() -> {
                        final Player master = fight.player("master", PlayerClass.WARRIOR, 1);
                        final Player other = fight.player("other", PlayerClass.WARRIOR, 2);
                        // Some commands name the player.
                        CharInfoTable.getInstance().addName(other);
                        try {
                            CLOTHES.forEach(template -> fight.equip(other, template));
                            for (String command : commands) {
                                master.setTarget(other);
                                run(master, withTheItemOf(other, command));
                            }
                        } finally {
                            CharInfoTable.getInstance().removeName(other.getObjectId());
                        }
                    });
                    // What a crowd gets comes in portions.
                    fight.play(Duration.ofSeconds(1));
                }));
                // The logger writes in the background, in the order of the lines.
                channel.info(END);
                await().until(() -> lines.contains(END));
            } finally {
                channel.removeAppender(appender);
                appender.stop();
            }
            return lines.subList(0, lines.indexOf(END));
        }

        private static String withTheItemOf(Player player, String command) {
            return ITEM.matcher(command)
                    .replaceAll(item -> Integer.toString(player.getInventory()
                            .getItemByItemId(Integer.parseInt(item.group(1)))
                            .getObjectId()));
        }

        private static void run(Player master, String command) {
            final IAdminCommandHandler handler =
                    AdminCommandHandler.getInstance().getHandler(command);
            ValueDeed.run(master, command, () -> handler.onCommand(command, master));
        }

        @ParameterizedTest(name = "{1}, after {0}")
        @CsvSource(delimiter = '|', textBlock = SCENES)
        void command_shouldNameWhomItHasChanged_andWhat(String before, String command, String receiver, String change) {
            final List<String> commands = new ArrayList<>(before == null ? List.of() : List.of(before.split("; ")));
            commands.add(command);
            final String name = command.split(" ")[0];

            assertThat(linesOf(commands))
                    .filteredOn(line -> line.split("\t")[2].split(" ")[0].equals(name))
                    .anySatisfy(line -> {
                        final String[] parts = line.split("\t");
                        assertThat(parts).hasSize(4);
                        assertThat(parts[0]).startsWith("master [");
                        assertThat(parts[1]).startsWith(receiver);
                        assertThat(parts[3]).contains(change);
                    });
        }

        @Test
        void everyMarkedCommand_shouldBePlayed() {
            final Set<String> played = Stream.concat(
                            SCENES.lines()
                                    .map(scene -> scene.split("\\|")[1].strip().split(" ")[0]),
                            words(PLAYED_ELSEWHERE))
                    .collect(Collectors.toSet());

            assertThat(played).containsExactlyInAnyOrderElementsOf(commands(true));
        }

        @Test
        void everyOtherCommand_shouldHaveAReason() {
            final String withoutTheReasons =
                    WITHOUT_VALUES.lines().filter(line -> !line.endsWith(":")).collect(Collectors.joining(" "));

            assertThat(words(withoutTheReasons)).containsExactlyInAnyOrderElementsOf(commands(false));
        }

        private static Stream<String> words(String text) {
            return Stream.of(text.strip().split("\\s+")).map("admin_"::concat);
        }

        private static Set<String> commands(boolean marked) {
            return StatCalculation.onLoop(() -> {
                final Map<?, ?> handlers =
                        (Map<?, ?>) ReflectionTestUtils.getField(AdminCommandHandler.getInstance(), "datatable");
                return handlers.entrySet().stream()
                        .filter(entry -> marked
                                == ((IAdminCommandHandler) entry.getValue())
                                        .valueCommands()
                                        .contains((String) entry.getKey()))
                        .map(entry -> (String) entry.getKey())
                        .collect(Collectors.toSet());
            });
        }

        @Test
        void cursedWeapon_shouldBeInTheLines_whenItComesAndGoes() {
            final List<String> lines = linesOf(List.of("admin_cw_add 8190", "admin_cw_remove 8190"));

            assertThat(lines)
                    .anySatisfy(line -> assertThat(line)
                            .contains("\tother [", "\tadmin_cw_add 8190\t", "karma: 0 -> 9999999", "item 8190 #"))
                    .anySatisfy(line -> assertThat(line)
                            .contains("\tother [", "\tadmin_cw_remove 8190\t", "karma: 9999999 -> 0", "item 8190 #"));
        }

        @Test
        void quest_shouldBeInTheLine_whenItIsBegunAndMovedOn() {
            final List<String> lines = linesOf(List.of(
                    "admin_setcharquest other 257 state CREATE",
                    "admin_setcharquest other Q00257_TheGuardIsBusy cond 2",
                    "admin_setcharquest other Q00257_TheGuardIsBusy state DELETE"));

            assertThat(lines).hasSize(3).allMatch(line -> line.contains("Q00257_TheGuardIsBusy of other"));
            assertThat(lines.get(0)).endsWith("quest Q00257_TheGuardIsBusy of other, state: - -> Started");
            assertThat(lines.get(1)).endsWith("quest Q00257_TheGuardIsBusy of other, cond: 1 -> 2");
            assertThat(lines.get(2)).endsWith("quest Q00257_TheGuardIsBusy of other, state: Started -> -");
        }

        @Test
        void gift_shouldLeaveOneLine_forEverybodyWhoGotIt() {
            assertThat(linesOf(List.of("admin_give_item_to_all 57 5")))
                    .anySatisfy(line ->
                            assertThat(line).contains("item 57, 5 each, to ", " players, not or not all of it to ["));
        }
    }

    /** Force and souls as the client counts them. */
    @Nested
    @Order(3)
    class ChargesAndSouls {
        private static final int SONIC_FOCUS = 8;
        private static final int BREAK_DURESS = 461;
        private static final int SOUL_MASTERY = 467;
        private static final int LIFE_TO_SOUL = 502;
        private static final int CREATE_DARK_SEED = 513;
        private static final int ABYSSAL_BLAZE = 1_433;
        private static final Map<Integer, String> MESSAGES =
                Map.of(323, "force is", 324, "force is full", 2162, "souls are", 2163, "souls are full");
        private static final Pattern GOT = Pattern.compile("(\\d+) hero gets (f9|62)([0-9a-f]+)");

        @Test
        void client_shouldBeToldOfEachChange() {
            assertThat(shown(fight -> {
                        for (int i = 0; i < 4; i++) {
                            hit(fight, SONIC_FOCUS, 3);
                        }
                        cast(fight, BREAK_DURESS);
                        for (int i = 0; i < 3; i++) {
                            hit(fight, LIFE_TO_SOUL, 3);
                        }
                        cast(fight, CREATE_DARK_SEED);
                    }))
                    .extracting(Shown::what)
                    .containsExactly(
                            "force is",
                            "1 and 0",
                            "force is",
                            "2 and 0",
                            "force is full",
                            "3 and 0",
                            "force is full",
                            "1 and 0",
                            "souls are",
                            "1 and 3",
                            "souls are",
                            "1 and 5",
                            "souls are full",
                            "1 and 4");
        }

        /** Ten minutes after the last change of its own. */
        @Test
        void forceAndSouls_shouldEndEachInItsTime() {
            assertThat(shown(fight -> {
                        hit(fight, SONIC_FOCUS, 3);
                        hit(fight, LIFE_TO_SOUL, 1);
                        fight.play(Duration.ofMinutes(4));
                        hit(fight, LIFE_TO_SOUL, 1);
                        fight.play(Duration.ofMinutes(5));
                        hit(fight, SONIC_FOCUS, 3);
                        fight.play(Duration.ofMinutes(11));
                    }))
                    .filteredOn(shown -> shown.what.contains("and"))
                    .containsExactly(
                            new Shown(0, "1 and 0"),
                            new Shown(0, "1 and 1"),
                            new Shown(4, "1 and 2"),
                            new Shown(9, "2 and 2"),
                            new Shown(14, "2 and 0"),
                            new Shown(19, "0 and 0"));
        }

        /** The skill takes five at most; each it takes adds 4.8 % to its damage. */
        @ParameterizedTest(name = "{0} and {1} souls")
        @CsvSource({"1, 2, 1.144", "2, 3, 1.24", "5, 2, 1.24"})
        void souls_shouldAddToTheDamage_asManyAsTheSkillTakes(int first, int second, double expected) {
            // Force does nothing to it, and is gathered with as many rolls of the dice.
            final double without = damageAfter(SONIC_FOCUS, 1, 1);

            // Whole points of about forty.
            assertThat(damageAfter(LIFE_TO_SOUL, first, second)).isCloseTo(without * expected, within(1.0));
        }

        /** Of a blaze, after the skill was used at these two levels. */
        private double damageAfter(int skillId, int first, int second) {
            final double[] damage = new double[1];
            StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.TROOPER, 1);
                    Skills.grant(hero, SkillSource.LEARNED, List.of(skill(SOUL_MASTERY, 3), skill(ABYSSAL_BLAZE, 10)));
                    final Monster monster = fight.monster("monster", 100);
                    monster.disableCoreAI(true);
                    hero.setTarget(monster);
                });
                hit(fight, skillId, first);
                hit(fight, skillId, second);
                fight.act(() -> {
                    final Player hero = fight.creature("hero");
                    assertThat(hero.useMagic(hero.getKnownSkill(ABYSSAL_BLAZE), true, false))
                            .isTrue();
                });
                fight.playUntil(() -> {
                    final Creature monster = fight.creature("monster");
                    damage[0] = monster.getMaxHp() - monster.getCurrentHp();
                    return damage[0] > 0;
                });
                fight.act(() -> assertThat(fight.creature("monster").isDead())
                        .as("the blow is shown whole")
                        .isFalse());
            }));
            return damage[0];
        }

        private record Shown(long minute, String what) {}

        private List<Shown> shown(Consumer<RecordedFight> scene) {
            final List<Shown> shown = new ArrayList<>();
            StatCalculation.onLoop(() -> {
                final List<String> lines = RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                    fight.act(() -> Skills.grant(
                            fight.player("hero", PlayerClass.TROOPER, 1),
                            SkillSource.LEARNED,
                            List.of(skill(SOUL_MASTERY, 1), skill(BREAK_DURESS, 1), skill(CREATE_DARK_SEED, 1))));
                    fight.play(Duration.ofSeconds(1));
                    fight.record();
                    scene.accept(fight);
                });
                for (String line : lines) {
                    final Matcher got = GOT.matcher(line);
                    if (!got.matches()) {
                        continue;
                    }
                    final String body = got.group(3);
                    final String what = got.group(2).equals("f9")
                            ? number(body, 0) + " and " + number(body, 8)
                            : MESSAGES.get(number(body, 0));
                    if (what != null) {
                        shown.add(new Shown(Long.parseLong(got.group(1)) / 60_000, what));
                    }
                }
                return null;
            });
            return shown;
        }

        /** @param at which number of the packet, all of four bytes with the lowest first */
        private static int number(String hex, int at) {
            return Integer.reverseBytes(Integer.parseUnsignedInt(hex.substring(at * 8, at * 8 + 8), 16));
        }

        private static void hit(RecordedFight fight, int skillId, int level) {
            fight.act(() -> {
                final Creature hero = fight.creature("hero");
                skill(skillId, level).applyEffects(hero, hero);
            });
        }

        private static void cast(RecordedFight fight, int skillId) {
            fight.act(() -> {
                final Player hero = fight.creature("hero");
                assertThat(hero.useMagic(hero.getKnownSkill(skillId), false, false))
                        .isTrue();
            });
            fight.playUntil(() -> !fight.<Player>creature("hero").isCastingNow());
        }

        private static Skill skill(int id, int level) {
            return SkillData.getInstance().getSkill(id, level);
        }
    }

    @Nested
    @Order(3)
    class CubicsOfAPlayer {
        private static final int STORM = 10;
        private static final int VAMPIRIC = 22;
        private static final int PHANTOM = 33;
        private static final int LIFE = 67;
        private static final int CUBIC_MASTERY = 143;

        private final List<List<Integer>> shown = new ArrayList<>();

        @Test
        void summon_shouldSendTheOldestAway_whenThereAreTooMany() {
            play(fight -> {
                summon(fight, STORM);
                summon(fight, VAMPIRIC);
                fight.act(() -> Skills.add(fight.creature("hero"), SkillSource.LEARNED, skill(CUBIC_MASTERY)));
                summon(fight, PHANTOM);
                // From now on it is the younger one.
                summon(fight, VAMPIRIC);
                summon(fight, LIFE);
            });

            assertThat(shown).containsExactly(List.of(1), List.of(2), List.of(2, 5), List.of(2, 5), List.of(2, 3));
        }

        @Test
        void eachCubic_shouldLeaveAfterItsQuarterOfAnHour() {
            play(fight -> {
                fight.act(() -> Skills.add(fight.creature("hero"), SkillSource.LEARNED, skill(CUBIC_MASTERY)));
                summon(fight, STORM);
                fight.play(Duration.ofMinutes(5));
                summon(fight, VAMPIRIC);
                fight.play(Duration.ofMinutes(9));
                look(fight);
                fight.play(Duration.ofMinutes(2));
                look(fight);
                fight.play(Duration.ofMinutes(5));
                look(fight);
            });

            assertThat(shown).containsExactly(List.of(1), List.of(1, 2), List.of(1, 2), List.of(2), List.of());
        }

        @Test
        void death_shouldSendThemAway() {
            play(fight -> {
                summon(fight, STORM);
                fight.act(() -> fight.<Creature>creature("hero").doDie(null));
                look(fight);
            });

            assertThat(shown).containsExactly(List.of(1), List.of());
        }

        @Test
        void cubic_shouldStrikeTheTarget_onceItsMasterFights() {
            final double[] lowest = {Double.MAX_VALUE, Double.MAX_VALUE};
            play(fight -> {
                fight.act(() -> {
                    final Player hero = fight.creature("hero");
                    final Monster monster = fight.monster("monster", 40);
                    monster.disableCoreAI(true);
                    monster.addDamageHate(hero, 0, 1);
                    hero.setTarget(monster);
                });
                summon(fight, STORM);
                watch(fight, lowest, 0);
                fight.act(() -> AttackStanceTaskManager.getInstance().addAttackStanceTask(fight.creature("hero")));
                watch(fight, lowest, 1);
                fight.act(() -> AttackStanceTaskManager.getInstance().removeAttackStanceTask(fight.creature("hero")));
            });

            assertThat(lowest[0]).as("before the fight").isEqualTo(1);
            assertThat(lowest[1]).as("in the fight").isLessThan(1);
        }

        /** Five minutes; the share of its HP the monster has left at the worst of times. */
        private static void watch(RecordedFight fight, double[] lowest, int at) {
            for (int second = 0; second < 300; second++) {
                fight.play(Duration.ofSeconds(1));
                fight.act(() -> {
                    final Creature monster = fight.creature("monster");
                    lowest[at] = Math.min(lowest[at], monster.getCurrentHp() / monster.getMaxHp());
                });
            }
        }

        private void play(Consumer<RecordedFight> scene) {
            StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                fight.act(() -> fight.player("hero", PlayerClass.MAGE, 1));
                scene.accept(fight);
            }));
        }

        private void summon(RecordedFight fight, int skillId) {
            fight.act(() -> {
                final Creature hero = fight.creature("hero");
                skill(skillId).applyEffects(hero, hero);
            });
            look(fight);
        }

        private void look(RecordedFight fight) {
            fight.act(() -> shown.add(Arrays.stream(new PlayerLooks(fight.creature("hero")).cubicIds())
                    .boxed()
                    .toList()));
        }

        private static Skill skill(int id) {
            return SkillData.getInstance().getSkill(id, 1);
        }
    }

    @Nested
    @Order(3)
    class PerilsOfTheWay {
        /** A fall of a thousand units takes all the HP but one. */
        @ParameterizedTest(name = "from {0}, invulnerable {1}, over known ground {2}")
        @CsvSource({
            "200, false, true, 0",
            "600, false, true, 0.6",
            "2000, false, true, 1",
            "600, true, true, 0",
            "600, false, false, 0"
        })
        void fall_shouldHurtByItsHeight(int height, boolean invul, boolean known, double share) {
            assertThat(lost(fight -> {
                        if (known) {
                            fight.playOn(new Ground(1, 1, 0, List.of()));
                        }
                        fight.act(() -> {
                            final Player hero = fight.creature("hero");
                            hero.setXYZ(1, 1, height);
                            hero.setInvul(invul);
                        });
                        report(fight, 0);
                        fight.play(Duration.ofSeconds(3));
                    }))
                    .isCloseTo(share, within(0.02));
        }

        /** By what the client reports first, once it reports no other step for a second and a half. */
        @Test
        void fall_shouldHurtOnce_whenItIsReportedInSteps() {
            assertThat(lost(fight -> {
                        fight.playOn(new Ground(1, 1, 0, List.of()));
                        fight.act(() -> fight.<Player>creature("hero").setXYZ(1, 1, 1_000));
                        report(fight, 600);
                        fight.play(Duration.ofMillis(500));
                        report(fight, 300);
                        fight.play(Duration.ofMillis(700));
                        report(fight, 0);
                        fight.play(Duration.ofSeconds(3));
                    }))
                    .isCloseTo(0.4, within(0.02));
        }

        @Test
        void water_shouldTakeOnePercentASecond_onceTheMinuteOfBreathIsOver() {
            final List<Double> left = new ArrayList<>();
            lost(fight -> {
                swim(fight, true);
                for (Duration time : List.of(Duration.ofSeconds(59), Duration.ofMillis(4_500))) {
                    fight.play(time);
                    fight.act(() -> left.add(fractionOf(fight.creature("hero"))));
                }
                swim(fight, false);
                fight.play(Duration.ofSeconds(5));
                fight.act(() -> left.add(fractionOf(fight.creature("hero"))));
            });

            assertThat(left.get(0)).isEqualTo(1);
            assertThat(left.get(1)).isCloseTo(0.96, within(0.015));
            assertThat(left.get(2)).as("out of the water").isGreaterThanOrEqualTo(left.get(1));
        }

        @ParameterizedTest(name = "acts {0}: protected {1}")
        @CsvSource({"false, 'true, true, false'", "true, 'true, false, false'"})
        void arrival_shouldProtectForAWhile_orUntilThePlayerActs(boolean acts, String expected) {
            final List<Boolean> actual = new ArrayList<>();
            lost(fight -> {
                final int before = PlayerConfig.PLAYER_TELEPORT_PROTECTION;
                PlayerConfig.PLAYER_TELEPORT_PROTECTION = 10;
                try {
                    fight.act(() -> {
                        final Player hero = fight.creature("hero");
                        hero.onTeleported();
                        actual.add(hero.isInvul());
                    });
                    fight.play(Duration.ofSeconds(9));
                    fight.act(() -> {
                        final Player hero = fight.creature("hero");
                        if (acts) {
                            hero.onActionRequest();
                        }
                        actual.add(hero.isInvul());
                    });
                    fight.play(Duration.ofSeconds(2));
                    fight.act(() -> actual.add(fight.creature("hero").isInvul()));
                } finally {
                    PlayerConfig.PLAYER_TELEPORT_PROTECTION = before;
                }
            });

            assertThat(actual).hasToString("[" + expected + "]");
        }

        /** What share of its HP the hero has lost by the end. */
        private double lost(Consumer<RecordedFight> scene) {
            final double[] left = new double[1];
            StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                fight.act(() -> fight.player("hero", PlayerClass.MAGE, 1).setInvul(false));
                scene.accept(fight);
                fight.act(() -> left[0] = fractionOf(fight.creature("hero")));
            }));
            return 1 - left[0];
        }

        private static double fractionOf(Creature creature) {
            return creature.getCurrentHp() / creature.getMaxHp();
        }

        /** Where the client says it is. */
        private static void report(RecordedFight fight, int z) {
            fight.send(
                    "hero",
                    "59 01000000 01000000 " + HexFormat.of().toHexDigits(Integer.reverseBytes(z))
                            + " 00000000 00000000");
        }

        private static void swim(RecordedFight fight, boolean inside) {
            fight.act(() -> {
                final Player hero = fight.creature("hero");
                hero.setInsideZone(ZoneId.WATER, inside);
                hero.revalidateZone(true);
            });
        }
    }

    @Nested
    @Order(3)
    class Casts {
        @ParameterizedTest(name = "skill {0}")
        @CsvSource({"1171, 6, 17", "103, 10, 19"})
        void getTargetList_shouldKeepTheLimitOfTheSkill_whenMoreStandAround(int skillId, int least, int most) {
            final int[] found = new int[1];
            StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, skillId, fight -> {
                fight.act(() -> {
                    fight.player("hero", PlayerClass.MAGE, 1);
                    for (int i = 0; i < 30; i++) {
                        fight.monster("monster" + i, 20 + i).disableCoreAI(true);
                    }
                    // One of the skills needs a corpse, the other goes around the caster.
                    fight.<Creature>creature("monster0").doDie(null);
                });
                fight.act(() -> {
                    final Creature hero = fight.creature("hero");
                    hero.setTarget(fight.creature("monster0"));
                    found[0] = SkillData.getInstance()
                            .getSkill(skillId, 1)
                            .getTargetList(hero)
                            .size();
                });
            }));

            assertThat(found[0]).isBetween(least, most);
        }

        /** The share is of the maximum before the skill. */
        @ParameterizedTest(name = "level {0} at {1} % of the HP gives {2} %")
        @CsvSource({"1, 100, 10", "1, 50, 10", "6, 100, 35", "6, 50, 35", "201, 100, 35"})
        void battleRoar_shouldRestoreAsMuchAsItRaisesTheMaximumBy(int level, int fullness, int share) {
            StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, level, fight -> {
                fight.act(() -> fight.player("hero", PlayerClass.WARRIOR, 1));
                fight.act(() -> {
                    final Creature hero = fight.creature("hero");
                    final double before = hero.getMaxHp();
                    Health.setHp(hero, before * fullness / 100);

                    SkillData.getInstance().getSkill(BATTLE_ROAR, level).applyEffects(hero, hero);

                    assertThat((double) hero.getMaxHp()).isCloseTo(before * (100 + share) / 100, within(2.0));
                    assertThat(hero.getCurrentHp()).isCloseTo(before * (fullness + share) / 100, within(2.0));
                });
            }));
        }

        @ParameterizedTest(name = "skill {0}")
        @ValueSource(ints = {MANA_BURN, MANA_STORM, FIRE_VORTEX})
        void manaBurn_shouldTakeNothingFromAPeacefulNpc(int skillId) {
            StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                fight.act(() -> {
                    fight.player("hero", PlayerClass.MAGE, 1);
                    fight.monster("monster", 20).disableCoreAI(true);
                    final Merchant merchant = new Merchant(NpcData.getInstance().getTemplate(MERCHANT));
                    Health.fillHpMp(merchant);
                    fight.place("merchant", merchant, 40);
                });
                fight.act(() -> {
                    final Creature merchant = fight.creature("merchant");
                    final Creature monster = fight.creature("monster");
                    final double full = merchant.getCurrentMp();
                    assertThat(full).isPositive();

                    burn(skillId, fight.creature("hero"), merchant);
                    burn(skillId, fight.creature("hero"), monster);

                    assertThat(merchant.getCurrentMp()).isEqualTo(full);
                    assertThat(monster.getCurrentMp()).isLessThan(monster.getMaxMp());
                });
            }));
        }

        /** What the skill does to the MP of its target, once. */
        private static void burn(int skillId, Creature hero, Creature target) {
            final Skill skill = SkillData.getInstance().getSkill(skillId, 1);
            for (AbstractEffect effect : skill.getEffects(EffectScope.GENERAL)) {
                switch (effect.getClass().getSimpleName()) {
                    case "MagicalDamageMp" -> effect.onStart(hero, target, skill);
                    case "ManaDamOverTime" -> effect.onActionTime(hero, target, skill);
                    default -> {}
                }
            }
        }

        private static final int BATTLE_ROAR = 121;
        private static final int MANA_BURN = 1_398;
        private static final int MANA_STORM = 1_399;
        private static final int FIRE_VORTEX = 1_339;
        private static final int MERCHANT = 30_001;
        private static final int DAY_OF_DOOM = 1_422;
        private static final int DAY_OF_DOOM_SYMBOL = 13_028;
        private static final int ANTI_SUMMONING_FIELD = 1_424;
        private static final int ANTI_SUMMONING_SYMBOL = 13_030;
        private static final int AIR_BLINK = 885;
        private static final int STONE_OF_MANA = 2_793;
        private static final int MAGIC_SYMBOL = 8_876;

        private Player player;

        @BeforeEach
        void spawn() {
            // Not of a StatScenario: that one is in the world already, and entering twice logs a player out as a
            // duplicate.
            player = StatCalculation.onLoop(() -> StatScenario.player(PlayerClass.ARCHMAGE, 80));
            StatCalculation.onLoop(() -> {
                player.spawnMe(1, 1, 0);
                Skills.grant(player, SkillSource.LEARNED, List.of(skill(DAY_OF_DOOM), skill(ANTI_SUMMONING_FIELD)));
                Health.fillHpMp(player);
                return player.getInventory().addItem(ItemProcessType.REWARD, MAGIC_SYMBOL, 2, player, null);
            });
        }

        @AfterEach
        void leave() {
            StatCalculation.onLoop(() -> {
                World.getVisibleObjects(player, EffectPoint.class).forEach(EffectPoint::deleteMe);
                player.abortCast();
                player.getStatus().stopHpMpRegeneration();
                player.decayMe();
                World.removeObject(player);
                return null;
            });
        }

        @Test
        void groundSkill_shouldLandWhereItWasStarted_whenAnotherPointIsSentMeanwhile() {
            StatCalculation.onLoop(() -> {
                castAt(DAY_OF_DOOM, 1, 301);
                castAt(DAY_OF_DOOM, 301, 1);
                return null;
            });

            assertThat(symbolsOnceTheCastIsOver()).containsExactly(List.of(DAY_OF_DOOM_SYMBOL, 1, 301));
            // One less than a quarter of the circle, by rounding.
            assertThat(StatCalculation.onLoop(player::getHeading)).isEqualTo(16_383);
        }

        @Test
        void abortCast_shouldEndTheMainCast_whenASimultaneousOneRunsBesideIt() {
            StatCalculation.onLoop(() -> {
                castAt(DAY_OF_DOOM, 1, 301);
                player.doSimultaneousCast(skill(STONE_OF_MANA));
                // In the second phase of the simultaneous cast, on the clock of the loop.
                return WorldPartition.loop()
                        .schedule(
                                () -> {
                                    player.abortCast();
                                    castAt(ANTI_SUMMONING_FIELD, 301, 1);
                                },
                                200,
                                TimeUnit.MILLISECONDS);
            });

            assertThat(symbolsOnceTheCastIsOver()).containsExactly(List.of(ANTI_SUMMONING_SYMBOL, 301, 1));
        }

        @Test
        void airBlink_shouldLeaveThePlayerFree_whenNobodyIsAround() {
            assertThat(StatCalculation.onLoop(() -> player.useMagic(skill(AIR_BLINK), false, false)))
                    .isTrue();

            await().atMost(Duration.ofSeconds(10)).until(() -> !StatCalculation.onLoop(() -> isBusy(player)));
        }

        private static boolean isBusy(Player player) {
            return player.isAttackingNow()
                    || player.isRangeAttackingNow()
                    || player.isCastingNow()
                    || player.isCastingSimultaneouslyNow();
        }

        private void castAt(int skillId, int x, int y) {
            GroundPoint.cast(player, player.getKnownSkill(skillId), new Location(x, y, 0), false, false);
            assertThat(player.isCastingNow()).as("the cast started").isTrue();
        }

        private List<List<Integer>> symbolsOnceTheCastIsOver() {
            await().atMost(Duration.ofSeconds(30)).until(() -> !StatCalculation.onLoop(player::isCastingNow));
            return StatCalculation.onLoop(() -> World.getVisibleObjects(player, EffectPoint.class).stream()
                    .map(symbol -> List.of(symbol.getId(), symbol.getX(), symbol.getY()))
                    .toList());
        }

        private static Skill skill(int id) {
            return SkillData.getInstance().getSkill(id, 1);
        }
    }

    /** What a skill puts on the ground works by itself. The hero stands at 1 and so does the symbol; it reaches 200. */
    @Nested
    @Order(3)
    class SymbolsOnTheGround {
        private static final int DEFENSE = 454;
        private static final int MAXIMUM_DEFENSE = 5_123;
        private static final int ENERGY = 458;
        private static final int NOISE = 455;
        private static final int SONG_OF_EARTH = 264;
        private static final int DAY_OF_DOOM = 1_422;
        private static final int CURSE = 5_145;
        private static final int ANTI_SUMMONING_FIELD = 1_424;
        private static final int KAT = 14_111;
        private static final int OUTSIDE = 301;
        private static final int HALL = 9_999;

        @ParameterizedTest(name = "{0}")
        @CsvSource({"454, 5123", "456, 5125", "457, 5126", "458, 5127", "459, 5128", "460, 5129"})
        void symbol_shouldStrengthenTheOwnSideAlone(int skillId, int effect) {
            stage(fight -> {
                fight.act(() -> {
                    final Player hero = warrior(fight, "hero", 1);
                    final Party party = partyOf(hero);
                    warrior(fight, "mate", 50).joinParty(party);
                    warrior(fight, "mate outside", OUTSIDE).joinParty(party);
                    clanOf(hero, warrior(fight, "clan mate", 60));
                    warrior(fight, "stranger", 70);
                    kat(fight, "servitor", hero, 80);
                    place(hero, skillId);
                });
                fight.play(Duration.ofSeconds(1));

                fight.act(() -> assertThat(under(
                                fight, effect, "hero", "mate", "mate outside", "clan mate", "stranger", "servitor"))
                        .containsExactly("hero", "mate", "clan mate", "servitor"));
            });
        }

        @Test
        void symbol_shouldLoseWhoeverLeavesIt_andTakeWhoeverComes() {
            stage(fight -> {
                fight.act(() -> {
                    final Player hero = warrior(fight, "hero", 1);
                    final Party party = partyOf(hero);
                    warrior(fight, "leaves", 50).joinParty(party);
                    warrior(fight, "comes", OUTSIDE).joinParty(party);
                    place(hero, DEFENSE);
                });
                fight.play(Duration.ofSeconds(1));
                fight.act(() -> {
                    assertThat(under(fight, MAXIMUM_DEFENSE, "leaves", "comes")).containsExactly("leaves");
                    fight.<Player>creature("leaves").setXYZ(OUTSIDE, 1, 0);
                    fight.<Player>creature("comes").setXYZ(50, 1, 0);
                });
                fight.play(Duration.ofSeconds(8));

                fight.act(() -> assertThat(under(fight, MAXIMUM_DEFENSE, "leaves", "comes"))
                        .containsExactly("comes"));
            });
        }

        @Test
        void symbol_shouldGiveOneForceEachTime() {
            stage(fight -> {
                fight.act(() -> place(warrior(fight, "hero", 1), ENERGY));
                fight.play(Duration.ofSeconds(11));

                fight.act(() -> assertThat(Charges.of(fight.creature("hero"))).isEqualTo(3));
            });
        }

        @Test
        void curse_shouldReachWhomTheOwnerMayFight() {
            stage(fight -> {
                fight.act(() -> {
                    final Player hero = warrior(fight, "hero", 1);
                    final Player mate = warrior(fight, "mate", 50);
                    mate.joinParty(partyOf(hero));
                    PvpFlag.set(mate, 1);
                    warrior(fight, "peaceful", 60);
                    PvpFlag.set(warrior(fight, "enemy", 70), 1);
                    PvpFlag.set(warrior(fight, "enemy outside", OUTSIDE), 1);
                    fight.monster("monster", 100).disableCoreAI(true);
                    place(hero, DAY_OF_DOOM);
                });
                fight.play(Duration.ofSeconds(1));

                fight.act(() -> {
                    assertThat(under(fight, CURSE, "hero", "mate", "peaceful", "enemy", "enemy outside", "monster"))
                            .containsExactly("enemy", "monster");
                    assertThat(PvpFlag.of(fight.<Player>creature("hero"))).isPositive();
                });
            });
        }

        @Test
        void curse_shouldEnd_onceItsVictimIsOut() {
            stage(fight -> {
                fight.act(() -> {
                    place(warrior(fight, "hero", 1), DAY_OF_DOOM);
                    PvpFlag.set(warrior(fight, "enemy", 70), 1);
                });
                fight.play(Duration.ofSeconds(1));
                fight.act(() -> {
                    assertThat(under(fight, CURSE, "enemy")).containsExactly("enemy");
                    fight.<Player>creature("enemy").setXYZ(OUTSIDE, 1, 0);
                });
                fight.play(Duration.ofSeconds(8));

                fight.act(() -> assertThat(under(fight, CURSE, "enemy")).isEmpty());
            });
        }

        @Test
        void curse_shouldGoOnWithoutAFlag_onceItsOwnerIsDead() {
            stage(fight -> {
                fight.act(() -> {
                    final Player hero = warrior(fight, "hero", 1);
                    place(hero, DAY_OF_DOOM);
                    hero.doDie(null);
                });
                fight.play(Duration.ofSeconds(1));
                fight.act(() -> PvpFlag.set(warrior(fight, "enemy", 70), 1));
                fight.play(Duration.ofSeconds(3));

                fight.act(() -> {
                    assertThat(under(fight, CURSE, "enemy")).containsExactly("enemy");
                    assertThat(PvpFlag.of(fight.<Player>creature("hero"))).isZero();
                });
            });
        }

        @Test
        void curse_shouldSpareTheOwnSideOfASiege() {
            stage(fight -> {
                final Siegable siege = mock(Siegable.class);
                fight.act(() -> {
                    final Player hero = warrior(fight, "hero", 1);
                    final Player ally = warrior(fight, "ally", 50);
                    final Player defender = warrior(fight, "defender", 60);
                    final Clan attackers = clanOf(hero);
                    final Clan allies = clanOf(ally);
                    final Clan defenders = clanOf(defender);
                    when(siege.checkIsAttacker(attackers)).thenReturn(true);
                    when(siege.checkIsAttacker(allies)).thenReturn(true);
                    when(siege.checkIsDefender(defenders)).thenReturn(true);
                    SiegeSides.begun(HALL, siege);
                    for (Player player : List.of(hero, ally, defender)) {
                        player.setInsideZone(ZoneId.PVP, true);
                        player.setInsideZone(ZoneId.SIEGE, true);
                        SiegeSides.entered(player, HALL);
                    }
                    place(hero, DAY_OF_DOOM);
                });
                try {
                    fight.play(Duration.ofSeconds(1));
                    fight.act(() ->
                            assertThat(under(fight, CURSE, "ally", "defender")).containsExactly("defender"));
                } finally {
                    fight.act(() -> {
                        SiegeSides.ended(HALL);
                        SiegeSides.tell(
                                List.of(fight.creature("hero"), fight.creature("ally"), fight.creature("defender")));
                    });
                }
            });
        }

        @Test
        void noise_shouldEndTheSongsOfEnemies() {
            stage(fight -> {
                fight.act(() -> {
                    final Player hero = warrior(fight, "hero", 1);
                    final Player mate = warrior(fight, "mate", 50);
                    mate.joinParty(partyOf(hero));
                    final Player enemy = warrior(fight, "enemy", 70);
                    PvpFlag.set(enemy, 1);
                    for (Player player : List.of(mate, enemy)) {
                        SkillData.getInstance().getSkill(SONG_OF_EARTH, 1).applyEffects(player, player);
                    }
                    assertThat(under(fight, SONG_OF_EARTH, "mate", "enemy")).hasSize(2);
                    place(hero, NOISE);
                });
                fight.play(Duration.ofSeconds(1));

                fight.act(() ->
                        assertThat(under(fight, SONG_OF_EARTH, "mate", "enemy")).containsExactly("mate"));
            });
        }

        /** Four of five each time, and eight times. */
        @Test
        void antiSummoningField_shouldSendAwayEveryServitor_butNotInPeace() {
            stage(fight -> {
                fight.act(() -> {
                    final Player hero = warrior(fight, "hero", 1);
                    kat(fight, "own", hero, 50);
                    kat(fight, "of a stranger", warrior(fight, "stranger", 60), 70);
                    kat(fight, "in peace", warrior(fight, "peaceful", 80), 90).setInsideZone(ZoneId.PEACE, true);
                    place(hero, ANTI_SUMMONING_FIELD);
                });
                fight.play(Duration.ofSeconds(14));

                fight.act(() -> {
                    assertThat(fight.<Player>creature("hero").hasSummon()).isFalse();
                    assertThat(fight.<Player>creature("stranger").hasSummon()).isFalse();
                    assertThat(fight.<Player>creature("peaceful").hasSummon()).isTrue();
                    assertThat(PvpFlag.of(fight.<Player>creature("hero"))).isPositive();
                });
            });
        }

        private void stage(Consumer<RecordedFight> scene) {
            StatCalculation.onLoop(() -> RecordedFight.stage(context, StatScenario::player, 7, scene));
        }

        private static Player warrior(RecordedFight fight, String name, int x) {
            return fight.player(name, PlayerClass.WARRIOR, 80, x);
        }

        private static Servitor kat(RecordedFight fight, String name, Player owner, int x) {
            final Servitor kat = new Servitor(NpcData.getInstance().getTemplate(KAT), owner);
            kat.setLifeTime((int) Duration.ofHours(1).toMillis());
            Health.fillHpMp(kat);
            owner.setPet(kat);
            return fight.place(name, kat, x);
        }

        private static Party partyOf(Player leader) {
            final Party party = new Party(leader, PartyDistributionType.FINDERS_KEEPERS);
            leader.setParty(party);
            return party;
        }

        private static Clan clanOf(Player leader, Player... members) {
            final Clan clan = new Clan(leader.getObjectId(), EntityIds.next(), leader.getName());
            clan.addClanMember(leader, 0);
            clan.setLeader(clan.getClanMember(leader.getObjectId()));
            for (Player member : members) {
                clan.addClanMember(member, 0);
            }
            RelationUpdates.changed(clan.getOnlineMembers(0));
            return clan;
        }

        /** Without the five seconds of the cast. */
        private static EffectPoint place(Player owner, int skillId) {
            SkillData.getInstance().getSkill(skillId, 1).applyEffects(owner, owner);
            return World.getVisibleObjects(owner, EffectPoint.class).stream()
                    .filter(symbol -> symbol.controller() == owner)
                    .findFirst()
                    .orElseThrow();
        }

        private static List<String> under(RecordedFight fight, int skillId, String... names) {
            return Stream.of(names)
                    .filter(name -> fight.<Creature>creature(name).isAffectedBySkill(skillId))
                    .toList();
        }
    }

    /** After every scene: what the loop loads in play it reads from the disk while the world stands still. */
    @Nested
    @Order(Integer.MAX_VALUE - 2)
    class ClassesInPlay {
        private static final List<String> OF_THE_TESTS =
                List.of("org.assertj.", "org.junit.", "org.mockito.", "net.bytebuddy.");

        @Test
        void loop_shouldLoadNoClass_onceTheServerHasStarted(@TempDir Path directory, TestReporter reporter)
                throws IOException {
            final Path file = directory.resolve("loaded.jfr");
            try (Recording watch = LifecycleOrder.LOADED) {
                watch.dump(file);
            }

            // The file also holds the events of the other recordings of this JVM.
            final List<RecordedEvent> events = RecordingFile.readAllEvents(file).stream()
                    .filter(event -> event.getEventType().getName().equals("jdk.ClassLoad"))
                    .toList();
            assertThat(events).as("the watch has seen nothing").isNotEmpty();

            final Map<Boolean, List<String>> loaded = events.stream()
                    // A thread of the JVM itself has no name in Java.
                    .filter(event -> "l2nx-loop-world"
                            .equals(event.getThread("eventThread").getJavaName()))
                    .filter(event -> !isForTheTests(event))
                    .map(event -> event.getClass("loadedClass").getName())
                    .distinct()
                    // A lambda has an address in its name: the JVM makes it in memory.
                    .collect(Collectors.partitioningBy(name -> name.contains(".0x")));
            reporter.publishEntry(
                    "lambdas made by the loop", String.valueOf(loaded.get(true).size()));
            assertThat(loaded.get(false)).isEmpty();
        }

        /** The scenes run on the loop too: a class of the libraries they use, or one that such a library asks for. */
        private static boolean isForTheTests(RecordedEvent event) {
            return Stream.concat(
                            Stream.of(event.getClass("loadedClass")),
                            Stream.ofNullable(event.getStackTrace())
                                    .flatMap(trace -> trace.getFrames().stream())
                                    .map(frame -> frame.getMethod().getType()))
                    .map(RecordedClass::getName)
                    .anyMatch(name -> OF_THE_TESTS.stream().anyMatch(name::startsWith));
        }
    }

    @Nested
    @Order(Integer.MAX_VALUE - 1)
    class Countdown {
        @Test
        void startShutdown_shouldExitWithShutdownCode_whenCountdownEnds() {
            Shutdown.getInstance().startShutdown(null, 0, false);

            verify(serverExit, timeout(10_000)).exit(ServerExitCode.SHUTDOWN);
        }
    }

    // It ends the world of all the others: a class without an order comes before it too.
    @Nested
    @Order(Integer.MAX_VALUE)
    // A separate thread: the stop waits on the shutdown save without taking an interrupt, so only this fails it.
    @Timeout(value = 2, unit = TimeUnit.MINUTES, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
    class Stop {
        @Autowired
        NetworkProperties networkProperties;

        @Autowired
        SessionFactory sessionFactory;

        @Autowired
        LoginServerLink loginServerLink;

        // The accepting login port replaces the link only for new requests. Each failed attempt of the link to reach
        // its
        // login server still ends every login that waits for an answer, this one's too.
        @BeforeEach
        void endTheLinkThatOnlyRetries() {
            loginServerLink.shutdown(networkProperties.shutdownTimeout());
        }

        @Test
        void stop_shouldStopPortWorldRuntimeAndNetworkInOrder_withinTheShutdownTimeout_whenASessionIsAuthenticated()
                throws Exception {
            try (Socket client = authenticatedClient("stoptest")) {
                final int eventsBeforeStop = LifecycleOrder.EVENTS.size();
                final long start = System.nanoTime();

                context.stop();

                assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(networkProperties.shutdownTimeout());
                assertThat(sessionFactory.openSessions()).isZero();
                assertStoppedInOrder(eventsBeforeStop);
            }
        }

        private void assertStoppedInOrder(int eventsBeforeStop) {
            assertThat(LifecycleOrder.EVENTS.subList(eventsBeforeStop, LifecycleOrder.EVENTS.size()))
                    .containsExactly(
                            "port stopped, world running",
                            "world shutdown on l2nx-loop-world",
                            "world stopped, runtime running",
                            "runtime stopped, network running");
            assertThat(gameServer.isRunning()).isFalse();
            verifyNoInteractions(serverExit);
        }

        private Socket authenticatedClient(String login) throws IOException {
            final Socket socket = connect(openPort);
            try {
                socket.setSoTimeout(10_000);
                final OutputStream out = socket.getOutputStream();
                final DataInputStream in = new DataInputStream(socket.getInputStream());
                out.write(new byte[] {7, 0, 0x0E, 0x11, 0x01, 0, 0});
                final byte[] keyPacket = readFrame(in);
                assertThat(keyPacket[0]).isEqualTo((byte) 0x2E);
                final byte[] key = new byte[16];
                System.arraycopy(keyPacket, 2, key, 0, 8);
                System.arraycopy(XOR_KEY_TAIL, 0, key, 8, 8);
                final GameXorCipher outbound = new GameXorCipher();
                outbound.setKey(key);
                final GameXorCipher inbound = new GameXorCipher();
                inbound.setKey(key);

                out.write(encryptedFrame(outbound, authLogin(login)));

                byte[] frame;
                do {
                    frame = readFrame(in);
                    inbound.decrypt(Unpooled.wrappedBuffer(frame), 0, frame.length);
                } while (frame[0] != CHARACTER_SELECTION_INFO);
                return socket;
            } catch (IOException | RuntimeException | Error e) {
                socket.close();
                throw e;
            }
        }

        private static byte[] authLogin(String login) {
            final ByteBuf body = Unpooled.buffer();
            body.writeByte(0x2B);
            for (char c : login.toCharArray()) {
                body.writeShortLE(c);
            }
            body.writeShortLE(0);
            body.writeIntLE(2).writeIntLE(1).writeIntLE(3).writeIntLE(4);
            return ByteBufUtil.getBytes(body);
        }

        private static byte[] encryptedFrame(GameXorCipher cipher, byte[] body) {
            final ByteBuf frame = Unpooled.buffer(body.length + 2);
            frame.writeShortLE(body.length + 2);
            frame.writeBytes(body);
            cipher.encrypt(frame, 2, body.length);
            return ByteBufUtil.getBytes(frame);
        }

        private static byte[] readFrame(DataInputStream in) throws IOException {
            final int length = in.readUnsignedByte() | (in.readUnsignedByte() << 8);
            final byte[] body = new byte[length - 2];
            in.readFully(body);
            return body;
        }
    }

    /**
     * Probes look the beans up when they run: a bean they depended on would start before them.
     */
    @TestConfiguration(proxyBeanMethods = false)
    static class LifecycleOrder {
        static final List<String> EVENTS = new CopyOnWriteArrayList<>();
        /** Of classes with an object when the server has just started. */
        static final Set<String> CLASSES_IN_USE = ConcurrentHashMap.newKeySet();

        @EventListener
        void rememberTheClassesInUse(ApplicationStartedEvent started) throws JMException {
            final String histogram = (String) ManagementFactory.getPlatformMBeanServer()
                    .invoke(
                            new ObjectName("com.sun.management:type=DiagnosticCommand"),
                            "gcClassHistogram",
                            new Object[] {null},
                            new String[] {String[].class.getName()});
            // Rank, objects, bytes, class and its module.
            histogram
                    .lines()
                    .map(line -> line.trim().split("\\s+"))
                    .filter(columns -> columns.length > 3)
                    .forEach(columns -> CLASSES_IN_USE.add(columns[3]));
        }

        /** Every class the JVM loads once the server has started. */
        static final Recording LOADED = new Recording();

        @EventListener
        void watchTheClasses(ApplicationStartedEvent started) {
            LOADED.enable("jdk.ClassLoad").withoutThreshold().withStackTrace();
            LOADED.start();
        }

        @EventListener
        void rememberTheOpenPort(ApplicationStartedEvent started) {
            openPort = OpenGamePort.of(started.getApplicationContext().getBean(GameServer.class));
        }

        @Bean
        @Primary
        WorldLoader recordingWorldLoader(
                ServerExit serverExit,
                MeterRegistry meterRegistry,
                ScriptLoader scripts,
                ServerValues serverValues,
                ServerPeriods serverPeriods,
                GraciaSeeds graciaSeeds,
                SeedOfInfinity seedOfInfinity,
                TextFiles texts,
                LoginWarmUp loginWarmUp,
                GeoSettings geoSettings) {
            return new WorldLoader(
                    serverExit,
                    meterRegistry,
                    scripts,
                    serverValues,
                    serverPeriods,
                    graciaSeeds,
                    seedOfInfinity,
                    texts,
                    loginWarmUp,
                    geoSettings) {
                @Override
                public void load() {
                    super.load();
                    EVENTS.add("load on " + Thread.currentThread().getName());
                }
            };
        }

        @Bean
        @Primary
        WorldShutdown recordingWorldShutdown() {
            return new WorldShutdown() {
                @Override
                public void run() {
                    EVENTS.add("world shutdown on " + Thread.currentThread().getName());
                    super.run();
                }
            };
        }

        @Bean
        SmartLifecycle betweenWorldAndPort(ApplicationContext context) {
            return new Probe(
                    SmartLifecycle.DEFAULT_PHASE - 1,
                    () -> state(world(context), "world loaded", "world not loaded") + ", "
                            + (OpenGamePort.isOpen(context.getBean(GameServer.class)) ? "port open" : "port closed"),
                    () -> (listening() ? "port open" : "port stopped") + ", "
                            + state(world(context), "world running", "world stopped"));
        }

        @Bean
        SmartLifecycle betweenRuntimeAndWorld(ApplicationContext context) {
            return new Probe(
                    PartitionRuntime.PHASE + 1,
                    () -> null,
                    () -> state(world(context), "world running", "world stopped") + ", "
                            + state(context.getBean(PartitionRuntime.class), "runtime running", "runtime stopped"));
        }

        @Bean
        SmartLifecycle betweenNetworkAndRuntime(ApplicationContext context) {
            return new Probe(
                    PartitionRuntime.PHASE - 1,
                    () -> null,
                    () -> state(context.getBean(PartitionRuntime.class), "runtime running", "runtime stopped") + ", "
                            + state(context.getBean(GameServer.class), "network running", "network stopped"));
        }

        @Bean
        @Primary
        LoginPort acceptingLoginPort(ObjectProvider<CommandDispatcher> commands) {
            return new LoginPort() {
                @Override
                public boolean authenticate(UUID requestId, String login, SessionKey key) {
                    commands.getObject()
                            .submit(AuthenticationResult.builder()
                                    .requestId(requestId)
                                    .accountId(UUID.nameUUIDFromBytes(login.getBytes(StandardCharsets.UTF_8)))
                                    .accepted(true)
                                    .build());
                    return true;
                }

                @Override
                public void accountsEntered(List<UUID> accountIds) {}

                @Override
                public void accountLeft(UUID accountId) {}

                @Override
                public void reportRoute(UUID accountId, List<String> route) {}

                @Override
                public void sendCommand(LoginCommand command) {}

                @Override
                public void commandApplied(UUID commandId) {}

                @Override
                public boolean changePassword(
                        UUID requestId, UUID accountId, String characterName, String oldPassword, String newPassword) {
                    return false;
                }

                @Override
                public void reportCharacters(UUID accountId, int count, List<Instant> deleteTimes) {}

                @Override
                public void publishListing(Map<ListingAttribute, Integer> attributes) {}
            };
        }

        @Bean
        ApplicationListener<ApplicationReadyEvent> readyRecorder() {
            return event -> EVENTS.add("ready, " + (listening() ? "port open" : "port closed"));
        }

        @Bean
        ApplicationListener<AvailabilityChangeEvent<?>> availabilityRecorder() {
            return event -> {
                final AvailabilityState state = event.getState();
                EVENTS.add(state.getClass().getSimpleName() + " " + state);
            };
        }

        private static Lifecycle world(ApplicationContext context) {
            return context.getBean("app.l2nx.highfive.partition.WorldLifecycle", Lifecycle.class);
        }

        private static String state(Lifecycle lifecycle, String running, String stopped) {
            return lifecycle.isRunning() ? running : stopped;
        }

        private static boolean listening() {
            try (Socket socket = connect(openPort)) {
                return socket.isConnected();
            } catch (IOException e) {
                return false;
            }
        }
    }

    private static final class Probe implements SmartLifecycle {
        private final int phase;
        private final Supplier<String> onStart;
        private final Supplier<String> onStop;
        private volatile boolean running;

        Probe(int phase, Supplier<String> onStart, Supplier<String> onStop) {
            this.phase = phase;
            this.onStart = onStart;
            this.onStop = onStop;
        }

        @Override
        public void start() {
            record(onStart.get());
            running = true;
        }

        @Override
        public void stop() {
            record(onStop.get());
            running = false;
        }

        @Override
        public boolean isRunning() {
            return running;
        }

        @Override
        public int getPhase() {
            return phase;
        }

        private static void record(String event) {
            if (event != null) {
                LifecycleOrder.EVENTS.add(event);
            }
        }
    }

    private static void storeWorldState() {
        try (HikariDataSource dataSource = PostgresDatabase.migratedSuperuserSchema("game", "db/game-changelog.yaml")) {
            final JdbcClient jdbc = JdbcClient.create(dataSource);
            jdbc.sql("""
                INSERT INTO castle_states (castle_id, tax_percent, treasury, siege_at, registration_ends_at)
                VALUES (1, 10, 1000, now() + interval '7 days', now() + interval '6 days')\
                """).update();
            jdbc.sql("INSERT INTO fort_states (fort_id, siege_at) VALUES (101, now() + interval '1 day')")
                    .update();
            jdbc.sql("INSERT INTO clan_hall_states (clan_hall_id, paid_until, paid) VALUES (22, now() + interval '7"
                            + " days', true)")
                    .update();
            jdbc.sql("""
                INSERT INTO siegable_clan_hall_states (clan_hall_id, next_siege_at)
                VALUES (21, now() + interval '7 days')\
                """).update();
            jdbc.sql("""
                INSERT INTO grand_boss_states (npc_id, status, respawn_at, current_hp, current_mp)
                VALUES (29001, 3, now() + interval '1 day', 1, 1)\
                """).update();
            jdbc.sql("""
                INSERT INTO raid_boss_states (npc_id, respawn_at, current_hp, current_mp)
                VALUES (25001, now() + interval '1 day', 1, 1)\
                """).update();
            jdbc.sql("INSERT INTO territory_states (territory_id, owned_ward_territory_ids) VALUES (81, '{81}')")
                    .update();
        }
    }
}
