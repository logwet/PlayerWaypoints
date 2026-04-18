package dev.feintha.playerwaypoints;

import com.google.common.collect.ImmutableSet;
import eu.pb4.polymer.virtualentity.api.elements.*;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundTrackedWaypointPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.waypoints.Waypoint;
import net.minecraft.world.waypoints.WaypointStyleAsset;
import net.minecraft.world.waypoints.WaypointStyleAssets;
import org.jetbrains.annotations.NotNull;

import java.sql.Array;
import java.util.*;
import java.util.List;
import java.util.function.Consumer;


public class WaypointElement extends AbstractElement implements StringRepresentable {

    public WaypointElement(@NotNull ServerLevel world, ResourceLocation id) {
        super();
        this.serverWorld = world;
        this.identifier = id;
        lastSyncedPos = Vec3.ZERO;
    }
    UUID uuid = UUID.randomUUID();
    ResourceLocation identifier;
    Set<ServerPlayer> observers = new HashSet<>();

    public Set<ServerPlayer> getObservers() {
        return ImmutableSet.copyOf(observers);
    }

    double maxDistance = 6e7;
    public ResourceLocation getWaypointId() {
        return identifier;
    }
    ServerLevel serverWorld;

    public ServerLevel getWorld() {
        return serverWorld;
    }
    ResourceKey<WaypointStyleAsset> waypointStyle= WaypointStyleAssets.BOWTIE;
    int color = 0xffdb7991;
    Vec3 waypointPos = Vec3.ZERO;

    ArrayList<HologramData<?, ?>> hologramDataList = new ArrayList<>();
    ArrayList<HologramData<?, ?>> hologram_titles_last = new ArrayList<>();
    public void setHologram(List<Component> hologram) {
        stopWatchingHolograms();
        this.hologramDataList = new ArrayList<>(hologram.stream().map(HologramData.MarkerHologramData::new).toList());
        startWatchingHolograms();
    }
    public void setHologram(HologramData<?, ?>... hologramData) {
        stopWatchingHolograms();
        this.hologramDataList = new ArrayList<>(List.of(hologramData));
        startWatchingHolograms();
    }
    public Vec3 getHologramElementPosition(Vec3 origin, int line, HologramData<?,?> data) {
        return data.getPosition(origin, line);
    }
    public void startWatchingHolograms() {
        for (HologramData<?, ?> d : hologramDataList) {
            observers.forEach(player -> {
                d.element.startWatching(player, player.connection::send);
            });
        }
    }
    public void stopWatchingHolograms() {
        for (HologramData<?, ?> d : hologramDataList) {
            observers.forEach(player -> {
                d.element.stopWatching(player, player.connection::send);
            });
        }
    }
    public void updateHologram() {
        for (HologramData<?, ?> hologramData : hologramDataList) {
            hologramData.updateElement();
        }
        for (int i = hologramDataList.size() - 1; i >= 0; i--) {
            var hologram = hologramDataList.get(i);
            hologram.element.setOffset(getHologramElementPosition(getCurrentPos(), i, hologram));
        }
    }

    public void removeHologram(HologramData<?, ?> hologramData) {
        stopWatchingHolograms();
        hologramDataList.remove(hologramData);
        startWatchingHolograms();
    }
    public void removeHolograms() {
        stopWatchingHolograms();
        hologramDataList = new ArrayList<>();
    }
    @Override
    public Vec3 getCurrentPos() {
        return waypointPos;
    }
    void sendUpdate() {
        assert getHolder() != null;
        observers.forEach(spe -> {
            spe.connection.send(ClientboundTrackedWaypointPacket.removeWaypoint(uuid));
            if (shouldTransmit(spe)) {
                spe.connection.send(ClientboundTrackedWaypointPacket.addWaypointAzimuth(this.uuid, getConfig(spe), getAzimuth(spe)));
            }
        });

        updateHologram();
    }
    public void setPosition(Vec3 waypointPos) {
        this.waypointPos = waypointPos;
    }

    @Override
    public IntList getEntityIds() {
        return IntList.of();
    }

    @Override
    public void setOffset(Vec3 offset) {
        setPosition(offset);
    }
    public Vec3 getPosition() {
        return waypointPos;
    }

    public ResourceKey<WaypointStyleAsset> getWaypointStyle() { return waypointStyle; }
    public void setWaypointStyle(ResourceKey<WaypointStyleAsset> waypointStyle) { this.waypointStyle = waypointStyle; }

    public void setWaypointColor(int color) { this.color = color; }
    public int getWaypointColor() { return color; }

    public Waypoint.Icon getConfig(ServerPlayer player) {
        var c = new Waypoint.Icon();
        c.color = Optional.of(this.color);
        c.style = waypointStyle == null ? WaypointStyleAssets.BOWTIE : waypointStyle;
        return c;
    }
    public void setWaypointTransmitRange(double range) {
        this.maxDistance = range;
    }
    public boolean isPlayerInRange(ServerPlayer player) {
        return player.distanceToSqr(getCurrentPos()) <= maxDistance * maxDistance;
    }
    public boolean shouldTransmit(ServerPlayer player) {
        return true;
    }
    @Override
    public void startWatching(ServerPlayer player, Consumer<Packet<ClientGamePacketListener>> packetConsumer) {
        observers.add(player);
        if (shouldTransmit(player)) {
            packetConsumer.accept(ClientboundTrackedWaypointPacket.addWaypointAzimuth(this.uuid, getConfig(player), getAzimuth(player)));
        }

        for (HologramData<?, ?> hologramElement : hologramDataList) {
            hologramElement.element.startWatching(player,packetConsumer);
        }
    }
    public float getAzimuth(ServerPlayer player) {
        Vec3 vec3d = player.position().subtract(getPosition()).rotateClockwise90();
        return (float) Mth.atan2(vec3d.z(), vec3d.x());
    }
    @Override
    public void stopWatching(ServerPlayer player, Consumer<Packet<ClientGamePacketListener>> packetConsumer) {
        packetConsumer.accept(ClientboundTrackedWaypointPacket.removeWaypoint(this.getUuid()));
        observers.remove(player);

        for (HologramData<?, ?> hologramElement : hologramDataList) {
            hologramElement.element.stopWatching(player,packetConsumer);
        }
    }

    public UUID getUuid() {
        return uuid;
    }

    @Override
    public void notifyMove(Vec3 oldPos, Vec3 currentPos, Vec3 delta) {

    }

    @Override
    public void tick() {
        if (getHolder() == null) {
            var h = SVPlayerWaypoints.ensureHolder(getWorld());
            setHolder(h);
            h.addElement(this);
        }
        assert lastSyncedPos != null;
        assert getHolder() != null;
        updateLastSyncedPos();
        sendUpdate();

    }

    @Override
    public String getSerializedName() {
        return this.getUuid().toString();
    }
    public double getDistanceTo(ServerPlayer player) {
        return player.position().distanceTo(getCurrentPos());
    }
    public double getSquaredDistanceTo(ServerPlayer player) {
        return player.position().distanceToSqr(getCurrentPos());
    }
}
