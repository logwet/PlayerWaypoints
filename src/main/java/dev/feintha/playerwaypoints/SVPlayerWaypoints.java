package dev.feintha.playerwaypoints;

import dev.feintha.playerwaypoints.commands.AbstractCommandRegistrar;
import eu.pb4.polymer.virtualentity.api.ElementHolder;
import eu.pb4.polymer.virtualentity.api.attachment.HolderAttachment;
import eu.pb4.polymer.virtualentity.api.attachment.ManualAttachment;
import eu.pb4.polymer.virtualentity.api.elements.VirtualElement;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerWorldEvents;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.entity.Display;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.util.CommonColors;
import net.minecraft.ChatFormatting;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Tuple;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.waypoints.WaypointStyleAsset;
import net.minecraft.world.waypoints.WaypointStyleAssets;
import org.jetbrains.annotations.Nullable;

import java.awt.*;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;



/// All classes in this are internal, don't use unless you know what you're doing (i don't)
public class SVPlayerWaypoints implements ModInitializer {
    public static HashMap<Level, Set<WaypointElement>> GlobalWaypoints = new HashMap<>();
    public static HashMap<ServerGamePacketListenerImpl, HashMap<Level, Tuple<ElementHolder, Set<WaypointElement>>>> PlayerWaypoints = new HashMap<>();

    public static final GameRules.Key<GameRules.BooleanValue> SEND_LOCATOR_BAR_UPDATES_FROM_PLAYERS_GAMERULE =
            GameRuleRegistry.register("emitLocatorBarLocationAtPlayer", GameRules.Category.PLAYER, GameRuleFactory.createBooleanRule(false));
    public static ElementHolder _sEH = new ElementHolder();
    public static HashMap<Level, ManualAttachment> _waMap = new HashMap<>();
    public static Vec3 ORIGIN_GETTER() {return Vec3.ZERO;}
    public static Set<ManualAttachment> attachmentsToTick = new HashSet<>();
    public static @Nullable ElementHolder getHolderForWorld(ServerLevel world) {
        return ensureHolder(world);
    }
    public static class Config {
        boolean addNorthWaypoint = false;
        public boolean addNorthWaypointEnabled() {
            return addNorthWaypoint;
        }
    }
    public static ElementHolder ensureHolder(ServerLevel world) {
        var h = new ElementHolder();
        ManualAttachment a = null;
        if (!_waMap.containsKey(world)) {
            a = new ManualAttachment(h, world, SVPlayerWaypoints::ORIGIN_GETTER);
            _waMap.put(world, a);
            attachmentsToTick.add(a);
        } else {
            a = _waMap.get(world);
            h = a.holder();
            if (a.holder() == null) {
                h = new ElementHolder();
                a = new ManualAttachment(h, world, SVPlayerWaypoints::ORIGIN_GETTER);
                _waMap.put(world, a);
                attachmentsToTick.add(a);
            }
        }
        return h;
    }
    public static Config CONFIG = new Config();
    @Override
    public void onInitialize() {
        try {
            AbstractCommandRegistrar.getImplsForPackage("dev.feintha");
        } catch (Exception e) {
            throw new RuntimeException(e);
        }

        WaypointEvents.ADDED_GLOBAL.register((waypoint, world) -> world.players().forEach(playerEntity ->
                waypoint.startWatching(playerEntity, playerEntity.connection::send))
        );
        WaypointEvents.ADDED_PLAYER.register((waypoint, playerEntity, world) ->
                waypoint.startWatching(playerEntity, playerEntity.connection::send)
        );

        // TODO: ensure this is removed once the wwp command is finished!
        if (FabricLoader.getInstance().isDevelopmentEnvironment()) CommandRegistrationCallback.EVENT.register(AbstractCommandRegistrar::registerAll);
        ServerWorldEvents.LOAD.register((minecraftServer, serverWorld) -> {
            if (CONFIG.addNorthWaypointEnabled()) {
                var e = PlayerWaypointManager.addGlobalWaypoint(serverWorld, new WaypointElement(serverWorld, ResourceLocation.parse("north")) {
                    @Override
                    public float getAzimuth(ServerPlayer player) {
                        return 180 * Mth.DEG_TO_RAD;
                    }
                });
                e.setWaypointColor(0xff0000);
                e.setWaypointStyle(WaypointStyleAssets.createId("north"));
            }
        });
        ServerWorldEvents.UNLOAD.register((minecraftServer, serverWorld) -> {
        });
        ServerPlayerEvents.JOIN.register(serverPlayerEntity -> {
            _sEH.startWatching(serverPlayerEntity.connection);
            for (VirtualElement element : _sEH.getElements()) {
                element.startWatching(serverPlayerEntity, serverPlayerEntity.connection::send);
            }
            PlayerWaypointManager.consumeGlobalWaypoints(serverPlayerEntity.level(), waypointElements -> waypointElements.forEach(waypointElement -> waypointElement.startWatching(serverPlayerEntity, serverPlayerEntity.connection::send)));
            PlayerWaypointManager.consumePlayerWaypoints(serverPlayerEntity, serverPlayerEntity.level(), waypointElements -> waypointElements.forEach(waypointElement -> waypointElement.startWatching(serverPlayerEntity, serverPlayerEntity.connection::send)));
        });
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((serverPlayerEntity, old_world, new_world) -> {
            // remove old waypoints
            PlayerWaypointManager.consumeGlobalWaypoints(old_world, waypointElements -> waypointElements.forEach(waypointElement -> waypointElement.stopWatching(serverPlayerEntity, serverPlayerEntity.connection::send)));
            PlayerWaypointManager.consumePlayerWaypoints(serverPlayerEntity, old_world, waypointElements -> waypointElements.forEach(waypointElement -> waypointElement.stopWatching(serverPlayerEntity, serverPlayerEntity.connection::send)));
            // add new waypoints
            PlayerWaypointManager.consumeGlobalWaypoints(new_world, waypointElements -> waypointElements.forEach(waypointElement -> waypointElement.startWatching(serverPlayerEntity, serverPlayerEntity.connection::send)));
            PlayerWaypointManager.consumePlayerWaypoints(serverPlayerEntity, old_world, waypointElements -> waypointElements.forEach(waypointElement -> waypointElement.stopWatching(serverPlayerEntity, serverPlayerEntity.connection::send)));
        });
        ServerPlayConnectionEvents.DISCONNECT.register((serverPlayNetworkHandler, minecraftServer) -> {
//            _sEH.stopWatching(serverPlayNetworkHandler);
            PlayerWaypoints.remove(serverPlayNetworkHandler);
            var wm = _waMap.get(serverPlayNetworkHandler.getPlayer().level());
            if (wm != null) {
//                wm.startWatching(serverPlayNetworkHandler);
            }
        });
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {

            for (ServerLevel serverWorld : server.getAllLevels()) {
                var a = new ManualAttachment(new ElementHolder(), serverWorld, SVPlayerWaypoints::ORIGIN_GETTER);

                _waMap.put(serverWorld, a);
                attachmentsToTick.add(a);
            }
        });
        ServerTickEvents.START_SERVER_TICK.register(minecraftServer -> {
            _sEH.tick();
            _waMap.values().forEach(HolderAttachment::tick);
            attachmentsToTick.forEach(HolderAttachment::tick);
        });
    }
}
