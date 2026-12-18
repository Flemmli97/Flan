package io.github.flemmli97.flan.fabric.platform.integration.permissions;

import io.github.flemmli97.flan.fabric.FlanFabric;
import io.github.flemmli97.flan.platform.integration.permissions.PermissionNodeHandler;
import net.fabricmc.fabric.api.permission.v1.PermissionNode;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

public class PermissionNodeHandlerImpl implements PermissionNodeHandler {

    @Override
    public boolean perm(CommandSourceStack src, Identifier perm, boolean adminCmd) {
        return FlanFabric.CHECK.check(perm, adminCmd).test(src);
    }

    @Override
    public boolean perm(ServerPlayer src, Identifier perm, boolean adminCmd) {
        return FlanFabric.CHECK.check(perm, adminCmd).test(src);
    }

    @Override
    public boolean permBelowEqVal(ServerPlayer src, Identifier perm, int val, int fallback) {
        return val <= src.checkPermission(PermissionNode.ofInteger(perm), fallback);
    }

    @Override
    public int permVal(ServerPlayer src, Identifier perm, int fallback) {
        return src.checkPermission(PermissionNode.ofInteger(perm), fallback);
    }
}
