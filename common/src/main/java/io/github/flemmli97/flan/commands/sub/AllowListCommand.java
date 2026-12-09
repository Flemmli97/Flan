package io.github.flemmli97.flan.commands.sub;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.datafixers.util.Either;
import io.github.flemmli97.flan.api.permission.BuiltinPermission;
import io.github.flemmli97.flan.api.permission.ClaimPermission;
import io.github.flemmli97.flan.claim.Claim;
import io.github.flemmli97.flan.claim.ClaimUtils;
import io.github.flemmli97.flan.claim.attachment.ClaimAllowListKey;
import io.github.flemmli97.flan.commands.CommandClaim;
import io.github.flemmli97.flan.commands.CommandHelpers;
import io.github.flemmli97.flan.config.ConfigHandler;
import io.github.flemmli97.flan.platform.integration.permissions.PermissionNodeHandler;
import io.github.flemmli97.flan.player.PlayerClaimData;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ResourceOrTagArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.SuggestLiteralString;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;

public class AllowListCommand {

    public static <T extends ArgumentBuilder<CommandSourceStack, T>> void register(ArgumentBuilder<CommandSourceStack, T> builder, CommandClaim.Requirements<CommandSourceStack> requirements) {
        builder.then(Commands.literal("ignoreList").requires(requirements.check(PermissionNodeHandler.CMD_CLAIM_IGNORE, false))
                .then(AllowListCommand.buildClaimEntryCommand(false, requirements))
                .then(AllowListCommand.buildClaimEntryCommand(true, requirements))
                .then(AllowListCommand.listToggle(requirements)));
    }

    /**
     * Due to vanilla changes custom predicates atm are not possible so this is run during command execution.
     * This does mean the key will be available during suggestion though
     */
    private static boolean hasPermission(ClaimAllowListKey<?> key, CommandContext<CommandSourceStack> ctx) {
        return key.admin() || PermissionNodeHandler.hasPermissionOfLevel(ctx.getSource().permissions(), ConfigHandler.CONFIG.permissionLevel)
                || (!ctx.getSource().isPlayer() || PlayerClaimData.get(ctx.getSource().getPlayer()).isAdminIgnoreClaim());
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildClaimEntryCommand(boolean remove, CommandClaim.Requirements<CommandSourceStack> requirements) {
        LiteralArgumentBuilder<CommandSourceStack> base = Commands.literal(remove ? "remove" : "add");
        ClaimAllowListKey.keys().entrySet().stream().sorted(Map.Entry.comparingByKey(ClaimPermission.NAMESPACE_FIRST))
                .forEach(entry -> {
                    if (remove) {
                        base.then(Commands.literal(entry.getKey().toString())
                                .then(Commands.argument("entry", ResourceOrTagArgument.resourceOrTag(entry.getValue().registry())).suggests(CommandClaim.wrap((src, b) -> CommandHelpers.claimEntryListSuggestion(src, b, entry.getValue())))
                                        .executes(src -> removeClaimListEntries(src, entry.getValue()))));
                    } else {
                        base.then(Commands.literal(entry.getKey().toString())
                                .then(Commands.argument("entry", ResourceOrTagArgument.resourceOrTag(entry.getValue().registry()))
                                        .executes(src -> addClaimListEntries(src, entry.getValue()))));
                    }
                });
        return base;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> listToggle(CommandClaim.Requirements<CommandSourceStack> requirements) {
        LiteralArgumentBuilder<CommandSourceStack> base = Commands.literal("state");
        ClaimAllowListKey.keys().entrySet().stream().sorted(Map.Entry.comparingByKey(ClaimPermission.NAMESPACE_FIRST))
                .forEach(entry -> base.then(Commands.literal(entry.getKey().toString())
                        .then(Commands.argument("state", StringArgument.string())
                                .suggests(SuggestLiteralString.suggestLiteral("whitelist", "blacklist"))
                                .executes(src -> toggleListState(src, entry.getValue())))));
        return base;
    }

    private static int toggleListState(CommandContext<CommandSourceStack> context, ClaimAllowListKey<?> value) throws CommandSyntaxException {
        if (!hasPermission(value, context)) {
            context.getSource().sendFailure(ClaimUtils.translatedText("flan.noPermission", ChatFormatting.DARK_RED));
            return 0;
        }
        ServerPlayer player = context.getSource().getPlayerOrException();
        Claim claim = CommandClaim.getClaimFromMode(context, player, BuiltinPermission.EDITCLAIM);
        if (claim == null)
            return 0;
        String arg = StringArgument.getString(context, "state");
        switch (arg) {
            case "blacklist" -> claim.allowedEntries().get(value).setBlacklist(true);
            case "whitelist" -> claim.allowedEntries().get(value).setBlacklist(false);
            default -> {
                context.getSource().sendFailure(ClaimUtils.translatedText("flan.ignoreListState.err", arg));
                return 0;
            }
        }
        MutableComponent cmdFeed = ClaimUtils.translatedText("flan.ignoreListState", claim.allowedEntries().get(value).blacklist()).withStyle(ChatFormatting.GOLD);
        context.getSource().sendSuccess(() -> cmdFeed, false);
        return Command.SINGLE_SUCCESS;
    }

    private static int addClaimListEntries(CommandContext<CommandSourceStack> context, ClaimAllowListKey<?> key) throws CommandSyntaxException {
        if (!hasPermission(key, context)) {
            context.getSource().sendFailure(ClaimUtils.translatedText("flan.noPermission", ChatFormatting.DARK_RED));
            return 0;
        }
        ServerPlayer player = context.getSource().getPlayerOrException();
        Claim claim = CommandClaim.getClaimFromMode(context, player, BuiltinPermission.EDITCLAIM);
        if (claim == null)
            return 0;
        if (key.admin() && !claim.isAdminIgnore(player)) {
            context.getSource().sendFailure(ClaimUtils.translatedText("flan.noPermission", ChatFormatting.DARK_RED));
            return 0;
        }
        String result = addClaimListEntry(context, key, claim);
        MutableComponent cmdFeed = ClaimUtils.translatedText("flan.addIgnoreEntry", result, key.id().toString()).withStyle(ChatFormatting.GOLD);
        context.getSource().sendSuccess(() -> cmdFeed, false);
        return Command.SINGLE_SUCCESS;
    }

    private static int removeClaimListEntries(CommandContext<CommandSourceStack> context, ClaimAllowListKey<?> key) throws CommandSyntaxException {
        if (!hasPermission(key, context)) {
            context.getSource().sendFailure(ClaimUtils.translatedText("flan.noPermission", ChatFormatting.DARK_RED));
            return 0;
        }
        ServerPlayer player = context.getSource().getPlayerOrException();
        Claim claim = CommandClaim.getClaimFromMode(context, player, BuiltinPermission.EDITCLAIM);
        if (claim == null)
            return 0;
        if (key.admin() && !claim.isAdminIgnore(player)) {
            context.getSource().sendFailure(ClaimUtils.translatedText("flan.noPermission", ChatFormatting.DARK_RED));
            return 0;
        }
        String value = context.getArgument("entry", ResourceOrTagArgument.Result.class).asPrintable();
        claim.allowedEntries().get(key).removeAllowedItem(value);
        MutableComponent cmdFeed = ClaimUtils.translatedText("flan.removeIgnoreEntry", value, key.id().toString()).withStyle(ChatFormatting.GOLD);
        context.getSource().sendSuccess(() -> cmdFeed, false);
        return Command.SINGLE_SUCCESS;
    }

    private static <T> String addClaimListEntry(CommandContext<CommandSourceStack> context, ClaimAllowListKey<T> key, Claim claim) throws CommandSyntaxException {
        ResourceOrTagArgument.Result<T> value = CommandHelpers.getRegistryType(context, "entry", key.registry());
        value.unwrap().ifRight(tag -> claim.allowedEntries().get(key).addAllowedItem(Either.right(tag.key())))
                .ifLeft(ref -> claim.allowedEntries().get(key).addAllowedItem(Either.left(ref)));
        return value.asPrintable();
    }
}
