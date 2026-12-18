package io.github.flemmli97.flan.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import io.github.flemmli97.flan.claim.Claim;
import io.github.flemmli97.flan.claim.ClaimStorage;
import io.github.flemmli97.flan.claim.ClaimUtils;
import io.github.flemmli97.flan.commands.sub.AddClaimCommand;
import io.github.flemmli97.flan.commands.sub.AdminModeCommand;
import io.github.flemmli97.flan.commands.sub.AllowListCommand;
import io.github.flemmli97.flan.commands.sub.BlockPurchaseCommand;
import io.github.flemmli97.flan.commands.sub.ClaimBlocksCommand;
import io.github.flemmli97.flan.commands.sub.ClaimGroupCommand;
import io.github.flemmli97.flan.commands.sub.ClaimHomeCommand;
import io.github.flemmli97.flan.commands.sub.ClaimInfoCommand;
import io.github.flemmli97.flan.commands.sub.ClaimMessageCommand;
import io.github.flemmli97.flan.commands.sub.ClaimModeCommand;
import io.github.flemmli97.flan.commands.sub.ClaimPermissionCommand;
import io.github.flemmli97.flan.commands.sub.ConfirmCommand;
import io.github.flemmli97.flan.commands.sub.DeleteClaimCommand;
import io.github.flemmli97.flan.commands.sub.ExpandCommand;
import io.github.flemmli97.flan.commands.sub.FakePlayerCommand;
import io.github.flemmli97.flan.commands.sub.GriefPreventionCommand;
import io.github.flemmli97.flan.commands.sub.ListClaimCommand;
import io.github.flemmli97.flan.commands.sub.NameClaimCommand;
import io.github.flemmli97.flan.commands.sub.OpenMenuCommand;
import io.github.flemmli97.flan.commands.sub.PersonalGroupCommand;
import io.github.flemmli97.flan.commands.sub.ReloadCommand;
import io.github.flemmli97.flan.commands.sub.SetAdminClaimCommand;
import io.github.flemmli97.flan.commands.sub.TeleportCommand;
import io.github.flemmli97.flan.commands.sub.TransferClaimCommand;
import io.github.flemmli97.flan.commands.sub.TrappedCommand;
import io.github.flemmli97.flan.commands.sub.UnlockDropsCommand;
import io.github.flemmli97.flan.platform.integration.permissions.PermissionNodeHandler;
import io.github.flemmli97.flan.player.ClaimMode;
import io.github.flemmli97.flan.player.PlayerClaimData;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionProviderCheck;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Predicate;

public class CommandClaim {

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, Requirements<CommandSourceStack> requirements) {
        LiteralArgumentBuilder<CommandSourceStack> builder = Commands.literal("flan");
        AddClaimCommand.register(builder, requirements);
        AdminModeCommand.register(builder, requirements);
        AllowListCommand.register(builder, requirements);
        BlockPurchaseCommand.register(builder, requirements);
        ClaimBlocksCommand.register(builder, requirements);
        ClaimGroupCommand.register(builder, requirements);
        ClaimHomeCommand.register(builder, requirements);
        ClaimInfoCommand.register(builder, requirements);
        ClaimMessageCommand.register(builder, requirements);
        ClaimModeCommand.register(builder, requirements);
        ClaimPermissionCommand.register(builder, requirements);
        ConfirmCommand.register(builder, requirements);
        DeleteClaimCommand.register(builder, requirements);
        ExpandCommand.register(builder, requirements);
        FakePlayerCommand.register(builder, requirements);
        GriefPreventionCommand.register(builder, requirements);
        ListClaimCommand.register(builder, requirements);
        NameClaimCommand.register(builder, requirements);
        OpenMenuCommand.register(builder, requirements);
        PersonalGroupCommand.register(builder, requirements);
        ReloadCommand.register(builder, requirements);
        SetAdminClaimCommand.register(builder, requirements);
        TeleportCommand.register(builder, requirements);
        TransferClaimCommand.register(builder, requirements);
        TrappedCommand.register(builder, requirements);
        UnlockDropsCommand.register(builder, requirements);
        builder.then(Commands.literal("help").executes(ctx -> CommandHelp.helpMessage(ctx, 0, builder.getArguments()))
                .then(Commands.argument("page", IntegerArgument.integer()).executes(ctx -> CommandHelp.helpMessage(ctx, builder.getArguments())))
                .then(Commands.literal("cmd").then(Commands.argument("command", StringArgument.word()).suggests(wrap((ctx, sb) -> SuggestionContext.suggest(CommandHelp.registeredCommands(ctx, builder.getArguments()), sb))).executes(CommandHelp::helpCmd))));
        builder.then(Commands.literal("?").executes(ctx -> CommandHelp.helpCmd(ctx, "help")));
        dispatcher.register(builder);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static SuggestionProvider<CommandSourceStack> wrap(SuggestionProvider<CommandSourceStack> provider) {
        return SuggestionProviders.serverOnly(((_, ctx, builder) -> {
            if (!(ctx.getSource() instanceof CommandSourceStack)) {
                throw new IllegalStateException("Command not supported in this context");
            }
            return provider.getSuggestions((CommandContext) ctx, builder);
        }));
    }

    @Nullable
    public static Claim fromContext(CommandContext<CommandSourceStack> context) {
        return ClaimStorage.get(context.getSource().getLevel()).getClaimAt(pos(context));
    }

    public static BlockPos pos(CommandContext<CommandSourceStack> context) {
        return BlockPos.containing(context.getSource().getPosition());
    }

    @Nullable
    public static Claim getClaimFromMode(CommandContext<CommandSourceStack> context, ServerPlayer player, Identifier perm) {
        PlayerClaimData data = PlayerClaimData.get(player);
        return getClaim(context, player, perm, data.getClaimMode(), false, genericNoPermMessage(context.getSource()));
    }

    @Nullable
    public static Claim getClaim(CommandContext<CommandSourceStack> context, ServerPlayer player, Identifier perm, ClaimMode mode, boolean fallbackMain, Consumer<Optional<Boolean>> cons) {
        BlockPos pos = pos(context);
        Claim claim = ClaimStorage.get(context.getSource().getLevel()).getClaimAt(pos);
        if (claim != null && mode.isSubclaim) {
            Claim sub = claim.getSubClaim(pos);
            if (sub != null) {
                if (sub.canInteract(player, perm, pos))
                    return sub;
                player.sendSystemMessage(ClaimUtils.translatedText("flan.noPermission", ChatFormatting.DARK_RED), false);
                return null;
            }
            if (!fallbackMain) {
                player.sendSystemMessage(ClaimUtils.translatedText("flan.noSubClaim", ChatFormatting.RED), false);
                return null;
            }
        }
        return check(player, pos, claim, perm, cons) ? claim : null;
    }

    public static boolean check(ServerPlayer player, BlockPos pos, @Nullable Claim claim, Identifier perm, Consumer<Optional<Boolean>> cons) {
        if (claim == null) {
            cons.accept(Optional.empty());
            return false;
        }
        boolean hasPerm = claim.canInteract(player, perm, pos);
        cons.accept(Optional.of(hasPerm));
        return hasPerm;
    }

    public static Consumer<Optional<Boolean>> genericNoPermMessage(CommandSourceStack source) {
        return (b -> {
            if (b.isEmpty())
                source.sendFailure(ClaimUtils.translatedText("flan.noClaim", ChatFormatting.DARK_RED));
            else if (!b.get())
                source.sendFailure(ClaimUtils.translatedText("flan.noPermission", ChatFormatting.DARK_RED));
        });
    }

    /**
     * See {@link PermissionNodeHandler}
     * <p>
     * For now only {@link Requirements#VANILLA} is used because of that
     */
    public interface Requirements<T> {

        Requirements<CommandSourceStack> VANILLA = (_, admin) -> admin ? PermissionNodeHandler.adminCheck() : PermissionProviderCheck.ALWAYS_PASS.cast();

        default Predicate<T> check(Identifier node) {
            return this.check(node, false);
        }

        Predicate<T> check(Identifier node, boolean admin);

        @SuppressWarnings("unchecked")
        default <S> Requirements<S> cast() {
            return (Requirements<S>) this;
        }
    }
}
