package io.github.flemmli97.flan.mixin;

import io.github.flemmli97.flan.api.permission.BuiltinPermission;
import io.github.flemmli97.flan.claim.Claim;
import io.github.flemmli97.flan.claim.ClaimStorage;
import io.github.flemmli97.flan.claim.attachment.ClaimAllowListKey;
import io.github.flemmli97.flan.event.PlayerEvents;
import io.github.flemmli97.flan.utils.IOwnedItem;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.animal.allay.AllayAi;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;
import java.util.UUID;

@Mixin(Allay.class)
public abstract class AllayMixin {

    @Inject(method = "wantsToPickUp", at = @At("HEAD"), cancellable = true)
    private void onWantingPickup(ServerLevel level, ItemStack stack, CallbackInfoReturnable<Boolean> info) {
        Allay allay = (Allay) (Object) this;
        if (AllayAi.getLikedPlayer(allay).map(p -> {
            Claim claim = ClaimStorage.get(p.level()).getClaimAt(allay.blockPosition());
            if (claim != null) {
                if (claim instanceof Claim real && real.allowedEntries().isAllowed(ClaimAllowListKey.ITEM_PICKUP, stack::is, stack::is)) {
                    return false;
                }
                return !claim.canInteract(p, BuiltinPermission.PICKUP, allay.blockPosition(), false);
            }
            return false;
        }).orElse(false))
            info.setReturnValue(false);
    }

    @Inject(method = "pickUpItem", at = @At("HEAD"), cancellable = true)
    private void onPickupItem(ServerLevel level, ItemEntity itemEntity, CallbackInfo info) {
        Optional<ServerPlayer> likedPlayer = AllayAi.getLikedPlayer((Allay) (Object) this);
        if (PlayerEvents.isDeathItemLocked(itemEntity)) {
            UUID deathPlayer = ((IOwnedItem) itemEntity).flan$getDeathPlayer();
            if (likedPlayer.map(p -> !p.getUUID().equals(deathPlayer)).orElse(true)) {
                info.cancel();
            }
            return;
        }
        if (likedPlayer.map(p -> {
            IOwnedItem ownedItem = (IOwnedItem) itemEntity;
            if (p.getUUID().equals(ownedItem.flan$getPlayerOrigin()))
                return false;
            Claim claim = ClaimStorage.get(p.level()).getClaimAt(itemEntity.blockPosition());
            if (claim != null) {
                if (claim instanceof Claim real && real.allowedEntries().isAllowed(ClaimAllowListKey.ITEM_PICKUP, itemEntity.getItem()::is, itemEntity.getItem()::is)) {
                    return false;
                }
                return !claim.canInteract(p, BuiltinPermission.PICKUP, itemEntity.blockPosition(), false);
            }
            return false;
        }).orElse(false))
            info.cancel();
    }
}
