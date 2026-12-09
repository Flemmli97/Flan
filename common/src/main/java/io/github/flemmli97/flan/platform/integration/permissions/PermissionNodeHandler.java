package io.github.flemmli97.flan.platform.integration.permissions;

import dev.ftb.mods.ftbranks.api.FTBRanksAPI;
import io.github.flemmli97.flan.Flan;
import io.github.flemmli97.flan.config.ConfigHandler;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.server.permissions.PermissionSetSupplier;

import java.util.function.Predicate;


/**
 * Vanillas overhaul of command permissions now do not provide a context/player anymore
 * So its not really possible to call permission apis atm
 * Fabric has technically something setup but Neo does not.
 * To use Neos permission api a player is required.
 * {@link net.minecraft.server.network.ServerGamePacketListenerImpl#parseCommand(String)} does not provide player anymore
 * <p>
 * Additionally both ftb ranks and luckperms/permission api seemed to auto generate permission nodes for each command node (although they are kinda broken/not updated for 26.4 too)
 */
public interface PermissionNodeHandler {

    Identifier CMD_RELOAD = Identifier.fromNamespaceAndPath(Flan.MODID, "command.reload");
    Identifier CMD_GRIEF_PREVENTION = Identifier.fromNamespaceAndPath(Flan.MODID, "command.read.griefprevention");

    Identifier CLAIM_CREATE = Identifier.fromNamespaceAndPath(Flan.MODID, "claim.create");
    Identifier CLAIM_ADMIN_CREATE = Identifier.fromNamespaceAndPath(Flan.MODID, "claim.admin.create");

    Identifier CMD_MENU = Identifier.fromNamespaceAndPath(Flan.MODID, "command.menu");
    Identifier CMD_TRAPPED = Identifier.fromNamespaceAndPath(Flan.MODID, "command.trapped");
    Identifier CMD_PERSONAL = Identifier.fromNamespaceAndPath(Flan.MODID, "command.personal");
    Identifier CMD_INFO = Identifier.fromNamespaceAndPath(Flan.MODID, "command.info");
    Identifier CMD_TRANSFER = Identifier.fromNamespaceAndPath(Flan.MODID, "command.transfer");

    Identifier CMD_DELETE = Identifier.fromNamespaceAndPath(Flan.MODID, "command.delete");
    Identifier CMD_DELETE_ALL = Identifier.fromNamespaceAndPath(Flan.MODID, "command.delete.all");
    Identifier CMD_DELETE_SUB = Identifier.fromNamespaceAndPath(Flan.MODID, "command.delete.sub");
    Identifier CMD_DELETE_SUB_ALL = Identifier.fromNamespaceAndPath(Flan.MODID, "command.delete.sub.all");

    Identifier CMD_LIST = Identifier.fromNamespaceAndPath(Flan.MODID, "command.list");
    Identifier CMD_LIST_ALL = Identifier.fromNamespaceAndPath(Flan.MODID, "command.list.all");

    Identifier CMD_CLAIM_MODE = Identifier.fromNamespaceAndPath(Flan.MODID, "command.claim.mode");
    Identifier CMD_BYPASS_MODE = Identifier.fromNamespaceAndPath(Flan.MODID, "command.bypass.claim");
    Identifier CMD_ADMIN_SET = Identifier.fromNamespaceAndPath(Flan.MODID, "command.admin.claim");
    Identifier CMD_ADMIN_LIST = Identifier.fromNamespaceAndPath(Flan.MODID, "command.admin.list");
    Identifier CMD_ADMIN_DELETE = Identifier.fromNamespaceAndPath(Flan.MODID, "command.admin.delete");
    Identifier CMD_ADMIN_GIVE = Identifier.fromNamespaceAndPath(Flan.MODID, "command.admin.give");
    Identifier ADMIN_BYPASS = Identifier.fromNamespaceAndPath(Flan.MODID, "bypass.admin.mode");

    Identifier CMD_GROUP = Identifier.fromNamespaceAndPath(Flan.MODID, "command.group");
    Identifier CMD_FAKE_PLAYER = Identifier.fromNamespaceAndPath(Flan.MODID, "command.fakeplayer");
    Identifier CMD_PERMISSION = Identifier.fromNamespaceAndPath(Flan.MODID, "command.permission");
    Identifier CMD_CLAIM_IGNORE = Identifier.fromNamespaceAndPath(Flan.MODID, "command.claim.ignore");

    Identifier CMD_SELL = Identifier.fromNamespaceAndPath(Flan.MODID, "command.sell");
    Identifier CMD_BUY = Identifier.fromNamespaceAndPath(Flan.MODID, "command.buy");

    Identifier CMD_UNLOCK_ALL = Identifier.fromNamespaceAndPath(Flan.MODID, "command.unlock.all");
    Identifier CMD_NAME = Identifier.fromNamespaceAndPath(Flan.MODID, "command.name");

    Identifier CMD_HOME = Identifier.fromNamespaceAndPath(Flan.MODID, "command.home");
    Identifier CMD_TELEPORT = Identifier.fromNamespaceAndPath(Flan.MODID, "command.teleport");

    Identifier PERM_CLAIM_BLOCKS = Identifier.fromNamespaceAndPath(Flan.MODID, "claim.blocks.max");
    Identifier PERM_MAX_CLAIMS = Identifier.fromNamespaceAndPath(Flan.MODID, "claims.amount");
    Identifier PERM_CLAIM_BLOCKS_CAP = Identifier.fromNamespaceAndPath(Flan.MODID, "claim.blocks.cap");
    Identifier PERM_CLAIM_BLOCKS_BONUS = Identifier.fromNamespaceAndPath(Flan.MODID, "claim.blocks.bonus");

    PermissionNodeHandler INSTANCE = Flan.getPlatformInstance(PermissionNodeHandler.class,
            "io.github.flemmli97.flan.fabric.platform.integration.permissions.PermissionNodeHandlerImpl",
            "io.github.flemmli97.flan.neoforge.platform.integration.permissions.PermissionNodeHandlerImpl");

    static PermissionLevel permissionOfLevel(int level) {
        return PermissionLevel.byId(Math.clamp(level, 0, PermissionLevel.OWNERS.id()));
    }

    static <T extends PermissionSetSupplier> Predicate<T> adminCheck() {
        // Commands loaded and verified before datapacks and before configs so this technically also doesnt work
        return Commands.hasPermission(new PermissionCheck.Require(
                new Permission.HasCommandLevel(PermissionNodeHandler.permissionOfLevel(2))));
    }

    static boolean hasPermissionOfLevel(PermissionSet set, int level) {
        return set.hasPermission(new Permission.HasCommandLevel(permissionOfLevel(level)));
    }

    static String nodeFromId(Identifier id) {
        return id.getNamespace() + "." + id.getPath();
    }

    default boolean perm(CommandSourceStack src, Identifier perm) {
        return this.perm(src, perm, false);
    }

    default boolean perm(CommandSourceStack src, Identifier perm, boolean adminCmd) {
        if (!Flan.ftbRanks || !(src.getEntity() instanceof ServerPlayer player))
            return !adminCmd || hasPermissionOfLevel(src.permissions(), ConfigHandler.CONFIG.permissionLevel);
        return FTBRanksAPI.getPermissionValue(player, nodeFromId(perm)).asBoolean().orElse(!adminCmd || hasPermissionOfLevel(player.permissions(), ConfigHandler.CONFIG.permissionLevel));
    }

    default boolean perm(ServerPlayer src, Identifier perm, boolean adminCmd) {
        if (!Flan.ftbRanks)
            return !adminCmd || hasPermissionOfLevel(src.permissions(), ConfigHandler.CONFIG.permissionLevel);
        return FTBRanksAPI.getPermissionValue(src, nodeFromId(perm)).asBoolean().orElse(!adminCmd || hasPermissionOfLevel(src.permissions(), ConfigHandler.CONFIG.permissionLevel));
    }

    default boolean permBelowEqVal(ServerPlayer src, Identifier perm, int val, int fallback) {
        if (Flan.ftbRanks) {
            int max = FTBRanksAPI.getPermissionValue(src, nodeFromId(perm)).asInteger().orElse(fallback);
            return val <= max;
        }
        return val <= fallback;
    }

    default int permVal(ServerPlayer src, Identifier perm, int fallback) {
        if (Flan.ftbRanks) {
            return FTBRanksAPI.getPermissionValue(src, nodeFromId(perm)).asInteger().orElse(fallback);
        }
        return fallback;
    }
}