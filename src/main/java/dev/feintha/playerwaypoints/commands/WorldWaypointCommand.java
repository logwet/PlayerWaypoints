package dev.feintha.playerwaypoints.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.feintha.playerwaypoints.PlayerWaypointManager;
import dev.feintha.playerwaypoints.compat.polymer_rp.DefaultRPBuilderInstance;
import eu.pb4.polymer.resourcepack.api.PolymerResourcePackUtils;
import eu.pb4.polymer.resourcepack.api.ResourcePackBuilder;
import eu.pb4.polymer.resourcepack.impl.PolymerResourcePackImpl;
import eu.pb4.polymer.resourcepack.impl.PolymerResourcePackMod;
import eu.pb4.polymer.resourcepack.impl.client.rendering.PolymerResourcePack;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.resources.server.DownloadedPackSource;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.arguments.DimensionArgument;
import net.minecraft.commands.arguments.HexColorArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.resources.ResourceKey;
import net.minecraft.commands.Commands;
import net.minecraft.server.commands.ExecuteCommand;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.waypoints.WaypointStyleAsset;
import net.minecraft.world.waypoints.WaypointStyleAssets;

import java.util.Collection;
import java.util.concurrent.CompletableFuture;

public class WorldWaypointCommand extends AbstractCommandRegistrar {
    static int globalWaypointExecutor(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        try {
            int color = 0xffdb7991;
            ResourceKey<WaypointStyleAsset> style = WaypointStyleAssets.DEFAULT;
            ServerLevel world = DimensionArgument.getDimension(context, "world");
            Vec3 pos = Vec3Argument.getVec3(context, "pos");
            ResourceLocation id = ResourceLocationArgument.getId(context, "id");
            double range = 6e7;
            try {
                color = HexColorArgument.getHexColor(context, "color");
            } catch (IllegalArgumentException ignored) {
            }
            try {
                style = WaypointStyleAssets.createId(StringArgumentType.getString(context, "style"));
            } catch (IllegalArgumentException ignored) {
            }
            try {
                range = DoubleArgumentType.getDouble(context, "range");
            } catch (IllegalArgumentException ignored) {
            }
            var wp = PlayerWaypointManager.addGlobalWaypoint(world, pos, id);
            wp.setWaypointColor(color);
            wp.setWaypointStyle(style);
            wp.setPosition(pos);
            for (ServerPlayer worldPlayer : world.players()) {
                wp.startWatching(worldPlayer, worldPlayer.connection::send);
            }
        } catch (RuntimeException e) {
            e.printStackTrace();
            throw new RuntimeException(e);
        }
        return 0;
    }
    public static class WaypointStyleArgumentType implements ArgumentType<ResourceLocation> {


        public static ResourceLocationArgument identifier() {
            return new ResourceLocationArgument();
        }

        public static ResourceLocation getIdentifier(CommandContext<CommandSourceStack> context, String name) {
            return (ResourceLocation)context.getArgument(name, ResourceLocation.class);
        }

        public ResourceLocation parse(StringReader stringReader) throws CommandSyntaxException {
            return ResourceLocation.read(stringReader);
        }

        @Override
        public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
            builder.suggest("default");
            builder.suggest("bowtie");
            return builder.buildFuture();
        }
    }
    static LiteralArgumentBuilder<CommandSourceStack> cmd_Create() {
        return Commands.literal("create")
                .then(Commands.argument("id", ResourceLocationArgument.id())
                    .then(Commands.argument("world", DimensionArgument.dimension())
                        // global waypoint
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                    .executes(WorldWaypointCommand::globalWaypointExecutor) // global, pos, id
                                        .then(Commands.argument("color", HexColorArgument.hexColor())
                                            .executes(WorldWaypointCommand::globalWaypointExecutor)  // global, pos, id, color
                                                .then(Commands.argument("style", WaypointStyleArgumentType.identifier())
                                                    .executes(WorldWaypointCommand::globalWaypointExecutor)  // global, pos, id, color, style
                )))));
    }
    @Override
    public void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext registryAccess, Commands.CommandSelection environment) {
        dispatcher.register(Commands.literal("world-waypoint").then(cmd_Create()));
    }
}
