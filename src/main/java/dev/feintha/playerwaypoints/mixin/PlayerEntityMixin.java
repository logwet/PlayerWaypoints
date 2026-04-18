package dev.feintha.playerwaypoints.mixin;

import com.mojang.authlib.GameProfile;
import dev.feintha.playerwaypoints.SVPlayerWaypoints;
import dev.feintha.playerwaypoints.WaypointElement;
import eu.pb4.polymer.virtualentity.api.ElementHolder;
import eu.pb4.polymer.virtualentity.api.attachment.EntityAttachment;
import eu.pb4.polymer.virtualentity.api.attachment.ManualAttachment;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.core.Holder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Objects;

@Mixin(ServerPlayer.class)
public abstract class PlayerEntityMixin extends Player {
    @Shadow public abstract ServerLevel level();

    @Unique private ManualAttachment attachment;
    public PlayerEntityMixin(Level world, GameProfile profile) {
        super(world, profile);
    }

    @Override
    public double getAttributeBaseValue(Holder<Attribute> attribute) {
        if (attribute == Attributes.WAYPOINT_TRANSMIT_RANGE) {
            if (!level().getGameRules().getBoolean(SVPlayerWaypoints.SEND_LOCATOR_BAR_UPDATES_FROM_PLAYERS_GAMERULE)) {
                return -1;
            }
        }
        return super.getAttributeBaseValue(attribute);
    }
}
