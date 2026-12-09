package io.github.flemmli97.flan.commands.sub;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.flemmli97.flan.commands.CommandClaim;
import io.github.flemmli97.flan.config.ConfigHandler;
import io.github.flemmli97.flan.platform.integration.permissions.PermissionNodeHandler;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IntegerArgument;

public class BlockPurchaseCommand {

    public static <T extends ArgumentBuilder<CommandSourceStack, T>> void register(ArgumentBuilder<CommandSourceStack, T> builder, CommandClaim.Requirements<CommandSourceStack> requirements) {
        builder.then(Commands.literal("buy").requires(requirements.check(PermissionNodeHandler.CMD_BUY, false))
                        .then(Commands.argument("amount", IntegerArgument.integer()).executes(BlockPurchaseCommand::buyClaimBlocks)))
                .then(Commands.literal("sell").requires(requirements.check(PermissionNodeHandler.CMD_SELL, false))
                        .then(Commands.argument("amount", IntegerArgument.integer()).executes(BlockPurchaseCommand::sellClaimBlocks)));
    }

    private static int sellClaimBlocks(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        boolean result = ConfigHandler.CONFIG.buySellHandler.sell(context.getSource().getPlayerOrException(), Math.max(0, IntegerArgument.getInteger(context, "amount")), m -> context.getSource().sendSuccess(() -> m, false));
        return result ? Command.SINGLE_SUCCESS : 0;
    }

    private static int buyClaimBlocks(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        boolean result = ConfigHandler.CONFIG.buySellHandler.buy(context.getSource().getPlayerOrException(), Math.max(0, IntegerArgument.getInteger(context, "amount")), m -> context.getSource().sendSuccess(() -> m, false));
        return result ? Command.SINGLE_SUCCESS : 0;
    }
}
