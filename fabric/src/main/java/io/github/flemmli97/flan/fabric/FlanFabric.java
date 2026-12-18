package io.github.flemmli97.flan.fabric;

import io.github.flemmli97.flan.Flan;
import io.github.flemmli97.flan.api.fabric.ItemUseBlockFlags;
import io.github.flemmli97.flan.api.permission.InteractionOverrideManager;
import io.github.flemmli97.flan.api.permission.PermissionManager;
import io.github.flemmli97.flan.commands.CommandClaim;
import io.github.flemmli97.flan.config.ConfigHandler;
import io.github.flemmli97.flan.event.BlockInteractEvents;
import io.github.flemmli97.flan.event.EntityInteractEvents;
import io.github.flemmli97.flan.event.ItemInteractEvents;
import io.github.flemmli97.flan.event.PlayerEvents;
import io.github.flemmli97.flan.event.WorldEvents;
import io.github.flemmli97.flan.fabric.integration.HarvestWithEase;
import io.github.flemmli97.flan.fabric.platform.integration.claiming.FlanProtectionProvider;
import io.github.flemmli97.flan.fabric.platform.integration.currency.BeconomyImpl;
import io.github.flemmli97.flan.fabric.platform.integration.currency.DiamondCurrencyImpl;
import io.github.flemmli97.flan.fabric.platform.integration.currency.OctoEconomyImpl;
import io.github.flemmli97.flan.fabric.platform.integration.playerability.PlayerAbilityEvents;
import io.github.flemmli97.flan.platform.integration.currency.ImpactorImpl;
import io.github.flemmli97.flan.platform.integration.maps.BluemapIntegration;
import io.github.flemmli97.flan.platform.integration.maps.DynmapIntegration;
import io.github.flemmli97.flan.player.PlayerDataHandler;
import io.github.flemmli97.flan.scoreboard.ClaimCriterias;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.permission.v1.PermissionContextOwner;
import net.fabricmc.fabric.api.permission.v1.PermissionPredicates;
import net.fabricmc.fabric.api.resource.v1.DataResourceLoader;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

public class FlanFabric implements ModInitializer {

    public static final Identifier EVENT_PHASE = Identifier.fromNamespaceAndPath("flan", "events");

    public static final CommandClaim.Requirements<PermissionContextOwner> CHECK = (node, admin) ->
            admin ? PermissionPredicates.require(node, PermissionLevel.GAMEMASTERS) : PermissionPredicates.require(node);

    @Override
    public void onInitialize() {
        applyPriorityListener(PlayerBlockBreakEvents.BEFORE, BlockInteractEvents::breakBlocks);
        applyPriorityListener(AttackBlockCallback.EVENT, BlockInteractEvents::startBreakBlocks);
        applyPriorityListener(UseBlockCallback.EVENT, FlanFabric::useBlocks);

        // Fabric now added these events but this mods mixin (wraps those methods) already works
        // No real benefit in using the event actually as #useBlocks (below) still needs to stay
        // Here for explanation purposes cause I'll definitely question this later
//        applyPriorityListener(BlockEvents.USE_ITEM_ON, ...);
//        applyPriorityListener(BlockEvents.USE_WITHOUT_ITEM, ...);
//        applyPriorityListener(ItemEvents.USE_ON, ...);
        applyPriorityListener(UseEntityCallback.EVENT, ((player, world, hand, entity, _) -> EntityInteractEvents.useEntity(player, world, hand, entity)));
        applyPriorityListener(UseItemCallback.EVENT, ItemInteractEvents::useItem);

        ServerLifecycleEvents.SERVER_STARTING.register(FlanFabric::serverLoad);
        ServerLifecycleEvents.SERVER_STARTED.register(FlanFabric::serverFinishLoad);
        ServerTickEvents.START_SERVER_TICK.register(WorldEvents::serverTick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> PlayerEvents.onLogout(handler.player));
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof ServerPlayer player) {
                PlayerEvents.onJoinLevel(player);
            }
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, reg, env) -> CommandClaim.register(dispatcher, CHECK.cast()));

        DataResourceLoader.get().registerReloadListener(PermissionManager.ID.identifier(), PermissionManager::create);
        DataResourceLoader.get().registerReloadListener(InteractionOverrideManager.ID.identifier(), InteractionOverrideManager::create);

        Flan.playerAbilityLib = FabricLoader.getInstance().isModLoaded("playerabilitylib");
        Flan.ftbRanks = FabricLoader.getInstance().isModLoaded("ftbranks");
        Flan.ftbChunks = FabricLoader.getInstance().isModLoaded("ftbchunks");
        Flan.gomlServer = FabricLoader.getInstance().isModLoaded("goml");
        Flan.commonProtApi = FabricLoader.getInstance().isModLoaded("common-protection-api");
        Flan.create = FabricLoader.getInstance().isModLoaded("create");

        if (FabricLoader.getInstance().isModLoaded("impactor")) {
            ImpactorImpl.register();
        }
        if (FabricLoader.getInstance().isModLoaded("octo-economy-api")) {
            OctoEconomyImpl.register();
        }
        if (FabricLoader.getInstance().isModLoaded("diamondeconomy")) {
            DiamondCurrencyImpl.register();
        }
        if (FabricLoader.getInstance().isModLoaded("beconomy")) {
            BeconomyImpl.register();
        }

        if (Flan.playerAbilityLib) {
            PlayerAbilityEvents.register();
        }
        if (FabricLoader.getInstance().isModLoaded("dynmap")) {
            DynmapIntegration.reg();
        }
        if (FabricLoader.getInstance().isModLoaded("harvestwithease")) {
            HarvestWithEase.init();
        }
        if (Flan.commonProtApi) {
            FlanProtectionProvider.register();
        }
        ClaimCriterias.init();
    }

    private static <T> void applyPriorityListener(Event<T> event, T listener) {
        event.addPhaseOrdering(EVENT_PHASE, Event.DEFAULT_PHASE);
        event.register(EVENT_PHASE, listener);
    }

    public static void serverLoad(MinecraftServer server) {
        ConfigHandler.reloadConfigs(server);
        if (FabricLoader.getInstance().isModLoaded("bluemap"))
            BluemapIntegration.reg(server);
    }

    public static void serverFinishLoad(MinecraftServer server) {
        PlayerDataHandler.deleteInactivePlayerData(server);
    }

    public static InteractionResult useBlocks(Player p, Level level, InteractionHand hand, BlockHitResult hitResult) {
        if (p instanceof ServerPlayer serverPlayer) {
            ItemUseBlockFlags flags = ItemUseBlockFlags.fromPlayer(serverPlayer);
            InteractionResult res = BlockInteractEvents.useBlocks(p, level, hand, hitResult);
            if (res == InteractionResult.SUCCESS)
                return res;
            flags.flan$stopCanUseBlocks(res == InteractionResult.FAIL);
            flags.flan$stopCanUseItems(ItemInteractEvents.onItemUseBlock(new UseOnContext(p, hand, hitResult), res != InteractionResult.FAIL) == InteractionResult.FAIL);
            if (!flags.flan$allowUseBlocks() && !flags.flan$allowUseItems())
                return InteractionResult.FAIL;
        }
        return InteractionResult.PASS;
    }
}
